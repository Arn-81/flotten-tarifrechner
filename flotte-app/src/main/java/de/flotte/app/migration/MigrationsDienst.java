package de.flotte.app.migration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Ablauf eines Migrationslaufs (Variante C): Schutzpruefungen, Kern in einer Transaktion, Archiv, Abgleich, Bericht.
 * Die Access-Dateien werden nur gelesen. Ein Lauf ist wiederholbar: mit {@code neu-aufbauen} wird zuerst alles
 * entfernt, was fruehere Laeufe angelegt haben (Protokoll {@code mig.schluessel}).
 */
@Service
public class MigrationsDienst {

    private static final Logger LOG = LoggerFactory.getLogger(MigrationsDienst.class);

    /** Tabellen, die vor dem ersten Lauf keine fremden Saetze enthalten duerfen (Schutz der Produktivdaten). */
    static final List<String> NUR_MIGRATION = List.of("anfrage", "angebot", "massnahme", "vermittler", "rahmenvertrag",
            "hostauftrag", "vertriebsbudget");

    public record Ergebnis(String laufId, boolean abweichung, Path bericht, Map<String, Integer> befunde) {
    }

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;

    public MigrationsDienst(JdbcTemplate jdbc, PlatformTransactionManager tm) {
        this.jdbc = jdbc;
        this.tx = new TransactionTemplate(tm);
    }

    public Ergebnis ausfuehren(MigrationEigenschaften e) throws IOException {
        Instant start = Instant.now();
        pflicht(e.anbahnung(), "flotte.migration.anbahnung");
        pflicht(e.sanierung(), "flotte.migration.sanierung");
        Anonymisierer anonym = e.anonymisieren() ? new Anonymisierer(e.schluessel()) : null;
        if (!e.anonymisieren() && !"PRODUKTION".equals(e.modus()) && !"GENERALPROBE".equals(e.modus())) {
            LOG.warn("Migration im Modus {} ohne Anonymisierung: die Zieldatenbank enthält Echtdaten.", e.modus());
        }

        Protokoll.schemaAnlegen(jdbc);
        Long erfolgreich = jdbc.queryForObject("select count(*) from mig.lauf where ergebnis in ('OK', "
                + "'ABWEICHUNG')", Long.class);
        if (erfolgreich != null && erfolgreich > 0) {
            if (!e.neuAufbauen()) {
                throw new IllegalStateException("In dieser Datenbank gibt es schon einen Migrationslauf. Für einen "
                        + "neuen Lauf flotte.migration.neu-aufbauen=true setzen (entfernt alle migrierten Daten).");
            }
            LOG.info("Migration: entferne die Daten früherer Läufe …");
            tx.executeWithoutResult(s -> Protokoll.zuruecksetzen(jdbc));
        }
        for (String t : NUR_MIGRATION) {
            Long fremd = jdbc.queryForObject("select count(*) from " + t + " where id not in (select ziel_id from "
                    + "mig.schluessel where ziel_tabelle = ? and art = 'ANGELEGT')", Long.class, t);
            if (fremd != null && fremd > 0) {
                throw new IllegalStateException("Tabelle " + t + " enthält " + fremd + " Sätze, die nicht aus der "
                        + "Migration stammen. Die Migration läuft nur in eine leere, eigene Datenbank.");
            }
        }

        try (AccessQuelle anb = new AccessQuelle("ANB", e.anbahnung(), anonym);
             AccessQuelle bap = new AccessQuelle("BAP", e.sanierung(), anonym)) {
            List<ExcelQuelle.Datei> excel = e.excelOrdner() == null || !Files.isDirectory(e.excelOrdner())
                    ? List.of() : ExcelQuelle.lesen(e.excelOrdner(), anonym);
            Protokoll p = new Protokoll(jdbc, UUID.randomUUID().toString());
            p.start(e.modus(), anonym != null, anb.sha256(), bap.sha256(),
                    String.join(",", excel.stream().map(ExcelQuelle.Datei::sha256).toList()));
            KernMigration kern = new KernMigration(jdbc, p, anb, bap);
            try {
                LOG.info("Migration {}: Kern (Stammdaten, Anfragen, Maßnahmen) …", p.laufId());
                tx.executeWithoutResult(s -> {
                    try {
                        kern.ausfuehren();
                    } catch (IOException ex) {
                        throw new IllegalStateException(ex);
                    }
                    p.zwischenspeichern();
                });
                identitaetenNeuStarten();
                LOG.info("Migration {}: Archiv (alle Tabellen 1:1) …", p.laufId());
                ArchivLader archiv = new ArchivLader(jdbc);
                archiv.schemaAnlegen();
                archiv.access(anb);
                archiv.access(bap);
                archiv.excel(excel);

                Abgleich a = new Abgleich(jdbc, p);
                a.mengen(kern);
                a.existenz();
                a.summen(kern);
                a.archiv(archiv, List.of(anb, bap), excel.stream().mapToInt(d -> d.zeilen().size()).sum());
                p.schreiben();
                long dauer = Duration.between(start, Instant.now()).toSeconds();
                Path bericht = a.bericht(e.berichtOrdner(), e.modus(), anonym != null, List.of(anb, bap), excel,
                        dauer);
                boolean rot = a.rot();
                p.ende(rot ? "ABWEICHUNG" : "OK", "Bericht: " + bericht);
                LOG.info("Migration {} beendet nach {} s: {}. Bericht: {}", p.laufId(), dauer,
                        rot ? "ABWEICHUNG im Abgleich" : "Abgleich ohne Abweichung", bericht.toAbsolutePath());
                return new Ergebnis(p.laufId(), rot, bericht, p.befundZaehler());
            } catch (RuntimeException | IOException ex) {
                p.ende("FEHLER", ex.toString());
                throw ex;
            }
        }
    }

    /** Nach Inserts mit expliziten IDs muss die Identity-Spalte hinter der hoechsten ID weiterzaehlen. */
    private void identitaetenNeuStarten() {
        List<String> tabellen = new ArrayList<>(Protokoll.ZIELTABELLEN);
        for (String t : tabellen) {
            Long max = jdbc.queryForObject("select coalesce(max(id), 0) from " + t, Long.class);
            jdbc.execute("alter table " + t + " alter column id restart with " + (max == null ? 1 : max + 1));
        }
    }

    private static void pflicht(Path p, String name) {
        if (p == null || !Files.isRegularFile(p)) {
            throw new IllegalArgumentException(name + " fehlt oder ist keine Datei: " + p);
        }
    }
}

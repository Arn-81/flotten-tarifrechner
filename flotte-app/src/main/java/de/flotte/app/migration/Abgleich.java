package de.flotte.app.migration;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Abgleich Soll (Quelle) gegen Ist (Ziel) nach dem Lauf: Mengen je Zieltabelle, Summen der wichtigsten Betraege,
 * Existenz aller registrierten Saetze und Zeilenzahl jeder Archivtabelle. Ergebnis je Kennzahl GRUEN (stimmt), GELB
 * (stimmt, aber Saetze wurden mit Befund uebersprungen) oder ROT (Abweichung ohne Erklaerung). Der Bericht enthaelt
 * nur Zahlen, keine Inhalte.
 */
final class Abgleich {

    static final String GRUEN = "GRUEN";
    static final String GELB = "GELB";
    static final String ROT = "ROT";

    private final JdbcTemplate jdbc;
    private final Protokoll p;

    Abgleich(JdbcTemplate jdbc, Protokoll p) {
        this.jdbc = jdbc;
        this.p = p;
    }

    void mengen(KernMigration k) {
        for (Map.Entry<String, KernMigration.Zahl> e : k.zahlen.entrySet()) {
            KernMigration.Zahl z = e.getValue();
            if (z.gelesen == 0) {
                p.abgleich(new Protokoll.Abgleich("Kern", "Angelegt: " + e.getKey(), "–", String.valueOf(z.geladen),
                        "–", GRUEN, "zusätzlich erzeugt (Platzhalter, Vermerk oder abgeleiteter Satz)"));
                continue;
            }
            long ist = z.geladen + z.uebersprungen + z.zusammengefuehrt;
            String ergebnis = ist != z.gelesen ? ROT : z.uebersprungen > 0 ? GELB : GRUEN;
            String hinweis = "geladen " + z.geladen + ", übersprungen " + z.uebersprungen
                    + (z.zusammengefuehrt > 0 ? ", zusammengeführt " + z.zusammengefuehrt : "");
            p.abgleich(new Protokoll.Abgleich("Kern", "Anzahl: " + e.getKey(), String.valueOf(z.gelesen),
                    String.valueOf(ist), String.valueOf(ist - z.gelesen), ergebnis, hinweis));
        }
    }

    /** Jeder registrierte Satz muss in seiner Zieltabelle stehen. */
    void existenz() {
        for (String t : Protokoll.ZIELTABELLEN) {
            Long registriert = jdbc.queryForObject("select count(*) from mig.schluessel where ziel_tabelle = ? "
                    + "and art = 'ANGELEGT' and lauf_id = ?", Long.class, t, p.laufId());
            if (registriert == null || registriert == 0) {
                continue;
            }
            Long vorhanden = jdbc.queryForObject("select count(*) from " + t + " where id in (select ziel_id from "
                    + "mig.schluessel where ziel_tabelle = ? and art = 'ANGELEGT' and lauf_id = ?)", Long.class, t,
                    p.laufId());
            long v = Objects.requireNonNullElse(vorhanden, 0L);
            p.abgleich(new Protokoll.Abgleich("Ziel", "Registrierte Sätze vorhanden: " + t, registriert.toString(),
                    String.valueOf(v), String.valueOf(v - registriert), v == registriert ? GRUEN : ROT, null));
        }
    }

    void summen(KernMigration k) {
        Map<String, String> sql = Map.of(
                "anfrage.angebotspreis", "select sum(angebotspreis) from anfrage where id in (%s)",
                "massnahme.gesamtergebnis", "select sum(gesamtergebnis) from massnahme where id in (%s)",
                "massnahme.san_mehrbeitrag", "select sum(san_mehrbeitrag) from massnahme where id in (%s)",
                "massnahme.ibapu_mehrbeitrag", "select sum(ibapu_mehrbeitrag) from massnahme where id in (%s)",
                "massnahme_abweichung.betrag (Datenlage)", "select sum(betrag) from massnahme_abweichung where grund "
                        + "not in ('EINMALZAHLUNG', 'BEITRAGSABSENKUNG') and id in (%s)",
                "massnahme_budget.betrag", "select sum(betrag) from massnahme_budget where id in (%s)",
                "vertriebsbudget.betrag", "select sum(betrag) from vertriebsbudget where id in (%s)");
        for (Map.Entry<String, KernMigration.Summe> e : k.summen.entrySet()) {
            String tabelle = e.getKey().substring(0, e.getKey().indexOf('.'));
            String abfrage = sql.get(e.getKey());
            if (abfrage == null) {
                continue;
            }
            String ids = "select ziel_id from mig.schluessel where ziel_tabelle = '" + tabelle + "' and art = "
                    + "'ANGELEGT' and lauf_id = '" + p.laufId() + "'";
            BigDecimal ist = Objects.requireNonNullElse(jdbc.queryForObject(abfrage.formatted(ids), BigDecimal.class),
                    BigDecimal.ZERO);
            KernMigration.Summe s = e.getValue();
            BigDecimal erwartet = s.soll.subtract(s.uebersprungen);
            BigDecimal diff = ist.subtract(erwartet);
            String ergebnis = diff.abs().compareTo(new BigDecimal("0.01")) > 0 ? ROT
                    : s.uebersprungen.signum() != 0 ? GELB : GRUEN;
            p.abgleich(new Protokoll.Abgleich("Summe", e.getKey() + " (Euro)", fmt(s.soll), fmt(ist), fmt(diff),
                    ergebnis, s.anzahl + " Werte in der Quelle"
                            + (s.uebersprungen.signum() != 0 ? ", davon nicht übernommen " + fmt(s.uebersprungen)
                            + " (Befund UEBERLAUF/DQ-S18)" : "")));
        }
    }

    void archiv(ArchivLader archiv, List<AccessQuelle> quellen, int excelZeilen) throws IOException {
        for (Map.Entry<String, String> e : archiv.herkunft().entrySet()) {
            String[] h = e.getValue().split(":", 2);
            long soll;
            if (h[0].equals("EXCEL")) {
                soll = excelZeilen;
            } else {
                AccessQuelle q = quellen.stream().filter(x -> x.system().equals(h[0])).findFirst().orElseThrow();
                soll = q.anzahl(h[1]);
            }
            Long ist = jdbc.queryForObject("select count(*) from archiv.\"" + e.getKey() + "\"", Long.class);
            long i = Objects.requireNonNullElse(ist, 0L);
            p.abgleich(new Protokoll.Abgleich("Archiv", "Zeilen archiv." + e.getKey(), String.valueOf(soll),
                    String.valueOf(i), String.valueOf(i - soll), i == soll ? GRUEN : ROT, e.getValue()));
        }
    }

    boolean rot() {
        return p.abgleiche().stream().anyMatch(a -> ROT.equals(a.ergebnis()));
    }

    /** Markdown-Bericht nur mit Zahlen (keine Inhalte, keine Namen). */
    Path bericht(Path ordner, String modus, boolean anonym, List<AccessQuelle> quellen, List<ExcelQuelle.Datei> excel,
                 long dauerSekunden) throws IOException {
        Files.createDirectories(ordner);
        StringBuilder b = new StringBuilder();
        b.append("# Migrationslauf ").append(p.laufId()).append("\n\n");
        b.append("- Modus: ").append(modus).append(anonym ? " (anonymisiert)" : "").append('\n');
        b.append("- Dauer: ").append(dauerSekunden).append(" s\n");
        for (AccessQuelle q : quellen) {
            b.append("- Quelle ").append(q.system()).append(": SHA-256 ").append(q.sha256()).append('\n');
        }
        for (ExcelQuelle.Datei d : excel) {
            b.append("- Excel: SHA-256 ").append(d.sha256()).append(", ").append(d.zeilen().size())
                    .append(" Zeilen\n");
        }
        long rot = p.abgleiche().stream().filter(a -> ROT.equals(a.ergebnis())).count();
        long gelb = p.abgleiche().stream().filter(a -> GELB.equals(a.ergebnis())).count();
        b.append("- Ergebnis: ").append(rot > 0 ? "**ROT** (" + rot + " Abweichungen)" : gelb > 0
                ? "GELB (" + gelb + " Kennzahlen mit Befunden)" : "GRUEN").append("\n\n");
        b.append("## Abgleich\n\n| Bereich | Kennzahl | Soll | Ist | Differenz | Ergebnis | Hinweis |\n");
        b.append("|---|---|---:|---:|---:|---|---|\n");
        for (Protokoll.Abgleich a : p.abgleiche()) {
            b.append("| ").append(a.bereich()).append(" | ").append(a.kennzahl()).append(" | ").append(a.soll())
                    .append(" | ").append(a.ist()).append(" | ").append(a.differenz()).append(" | ")
                    .append(a.ergebnis()).append(" | ").append(a.hinweis() == null ? "" : a.hinweis()).append(" |\n");
        }
        b.append("\n## Befunde je Regel\n\nEinzelheiten mit Alt-ID: `select * from mig.befund where lauf_id = '")
                .append(p.laufId()).append("'`\n\n| Regel | Anzahl |\n|---|---:|\n");
        p.befundZaehler().entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEach(e -> b.append("| ").append(e.getKey()).append(" | ").append(e.getValue()).append(" |\n"));
        Path datei = ordner.resolve("migration-" + p.laufId() + ".md");
        Files.writeString(datei, b, StandardCharsets.UTF_8);
        return datei;
    }

    private static String fmt(BigDecimal b) {
        return b.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
    }
}

package de.flotte.app.migration;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Schema {@code mig}: Laeufe, Schluesseltabelle Alt-ID → Neu-ID, Befunde (Datenqualitaet) und Abgleich. Gehoert nicht
 * zu den Flyway-Skripten der Anwendung; das Migrationswerkzeug legt es selbst an. Damit bleibt das Fachschema der
 * Anwendung unveraendert.
 */
final class Protokoll {

    /** Zieltabellen in Loeschreihenfolge (Kinder vor Eltern) fuer „neu aufbauen“. */
    static final List<String> ZIELTABELLEN = List.of("hostauftrag", "massnahme_mail", "nachricht",
            "massnahme_abweichung", "massnahme_budget", "massnahme_bemerkung", "massnahme_status_historie",
            "massnahme_variante", "massnahme", "vertriebsbudget", "grund", "aktionsrunde", "audit_eintrag",
            "anfrage_status_historie", "anfrage", "rahmenvertrag", "vermittler", "werteliste", "benutzer");

    record Befund(String regel, char schwere, String quelleTabelle, String quelleId, String text) {
    }

    record Abgleich(String bereich, String kennzahl, String soll, String ist, String differenz, String ergebnis,
                    String hinweis) {
    }

    private final JdbcTemplate jdbc;
    private final String laufId;
    private final List<Object[]> schluessel = new ArrayList<>();
    private final List<Befund> befunde = new ArrayList<>();
    private final List<Abgleich> abgleich = new ArrayList<>();
    private final Map<String, Integer> befundZaehler = new LinkedHashMap<>();

    Protokoll(JdbcTemplate jdbc, String laufId) {
        this.jdbc = jdbc;
        this.laufId = laufId;
    }

    String laufId() { return laufId; }

    static void schemaAnlegen(JdbcTemplate jdbc) {
        jdbc.execute("create schema if not exists mig");
        jdbc.execute("""
                create table if not exists mig.lauf (
                    lauf_id varchar(36) primary key, gestartet_am timestamp not null, beendet_am timestamp,
                    modus varchar(20) not null, anonymisiert boolean not null, quelle_anbahnung varchar(64),
                    quelle_sanierung varchar(64), quelle_excel varchar(2000), ergebnis varchar(20),
                    meldung varchar(4000))""");
        jdbc.execute("""
                create table if not exists mig.schluessel (
                    lauf_id varchar(36) not null, quelle_system varchar(10) not null, quelle_tabelle varchar(80) not null,
                    quelle_id varchar(120) not null, ziel_tabelle varchar(60) not null, ziel_id bigint not null,
                    art varchar(12) not null,
                    primary key (quelle_system, quelle_tabelle, quelle_id, ziel_tabelle))""");
        jdbc.execute("create index if not exists ix_mig_schluessel_ziel on mig.schluessel (ziel_tabelle, ziel_id)");
        jdbc.execute("""
                create table if not exists mig.befund (
                    lauf_id varchar(36) not null, regel varchar(20) not null, schwere char(1) not null,
                    quelle_tabelle varchar(80), quelle_id varchar(120), text varchar(1000))""");
        jdbc.execute("""
                create table if not exists mig.abgleich (
                    lauf_id varchar(36) not null, nr int not null, bereich varchar(60) not null,
                    kennzahl varchar(200) not null, soll varchar(60), ist varchar(60), differenz varchar(60),
                    ergebnis varchar(20) not null, hinweis varchar(1000))""");
    }

    void start(String modus, boolean anonym, String shaAnb, String shaSan, String excel) {
        jdbc.update("insert into mig.lauf (lauf_id, gestartet_am, modus, anonymisiert, quelle_anbahnung, "
                        + "quelle_sanierung, quelle_excel, ergebnis) values (?, ?, ?, ?, ?, ?, ?, 'LAEUFT')",
                laufId, Timestamp.valueOf(LocalDateTime.now()), modus, anonym, shaAnb, shaSan, excel);
    }

    void ende(String ergebnis, String meldung) {
        jdbc.update("update mig.lauf set beendet_am = ?, ergebnis = ?, meldung = ? where lauf_id = ?",
                Timestamp.valueOf(LocalDateTime.now()), ergebnis,
                meldung == null ? null : meldung.substring(0, Math.min(4000, meldung.length())), laufId);
    }

    /** Neu angelegter Zieldatensatz. */
    void angelegt(String system, String tabelle, Object altId, String ziel, long zielId) {
        schluessel.add(new Object[] {laufId, system, tabelle, String.valueOf(altId), ziel, zielId, "ANGELEGT"});
        if (schluessel.size() >= 5000) {
            schluesselSchreiben();
        }
    }

    /** Altdatensatz einem schon vorhandenen Zieldatensatz zugeordnet (z. B. Gruende-Katalog 2026, Administrator). */
    void zugeordnet(String system, String tabelle, Object altId, String ziel, long zielId) {
        schluessel.add(new Object[] {laufId, system, tabelle, String.valueOf(altId), ziel, zielId, "ZUGEORDNET"});
    }

    void befund(String regel, char schwere, String tabelle, Object altId, String text) {
        befunde.add(new Befund(regel, schwere, tabelle, altId == null ? null : String.valueOf(altId), text));
        befundZaehler.merge(regel, 1, Integer::sum);
        if (befunde.size() >= 5000) {
            befundeSchreiben();
        }
    }

    Map<String, Integer> befundZaehler() { return befundZaehler; }

    void abgleich(Abgleich a) {
        abgleich.add(a);
    }

    List<Abgleich> abgleiche() { return abgleich; }

    /** Schluessel und Befunde schreiben (innerhalb der Transaktion des Kernlaufs). */
    void zwischenspeichern() {
        schluesselSchreiben();
        befundeSchreiben();
    }

    void schreiben() {
        schluesselSchreiben();
        befundeSchreiben();
        List<Object[]> zeilen = new ArrayList<>();
        int nr = 1;
        for (Abgleich a : abgleich) {
            zeilen.add(new Object[] {laufId, nr++, a.bereich(), a.kennzahl(), a.soll(), a.ist(), a.differenz(),
                    a.ergebnis(), a.hinweis()});
        }
        jdbc.batchUpdate("insert into mig.abgleich values (?, ?, ?, ?, ?, ?, ?, ?, ?)", zeilen);
    }

    private void schluesselSchreiben() {
        if (!schluessel.isEmpty()) {
            jdbc.batchUpdate("insert into mig.schluessel values (?, ?, ?, ?, ?, ?, ?)", schluessel);
            schluessel.clear();
        }
    }

    private void befundeSchreiben() {
        if (!befunde.isEmpty()) {
            List<Object[]> z = new ArrayList<>();
            for (Befund b : befunde) {
                z.add(new Object[] {laufId, b.regel(), String.valueOf(b.schwere()), b.quelleTabelle(), b.quelleId(),
                        b.text() == null ? null : b.text().substring(0, Math.min(1000, b.text().length()))});
            }
            jdbc.batchUpdate("insert into mig.befund values (?, ?, ?, ?, ?, ?)", z);
            befunde.clear();
        }
    }

    /**
     * Entfernt alles, was frühere Läufe angelegt haben, und löst Zuordnungen. Danach ist die Datenbank wieder auf dem
     * Stand nach dem ersten Start der Anwendung (Administrator, Wertelisten der Tarifversion, Gruende 2026).
     */
    static void zuruecksetzen(JdbcTemplate jdbc) {
        jdbc.update("update grund set altsystem_id = null where id in (select ziel_id from mig.schluessel "
                + "where ziel_tabelle = 'grund' and art = 'ZUGEORDNET')");
        jdbc.update("delete from hostauftrag where massnahme_id in (select ziel_id from mig.schluessel "
                + "where ziel_tabelle = 'massnahme' and art = 'ANGELEGT')");
        jdbc.update("delete from benutzer_rolle where benutzer_id in (select ziel_id from mig.schluessel "
                + "where ziel_tabelle = 'benutzer' and art = 'ANGELEGT')");
        jdbc.update("update benutzer set vermittler_id = null where vermittler_id in (select ziel_id from "
                + "mig.schluessel where ziel_tabelle = 'vermittler' and art = 'ANGELEGT')");
        for (String t : ZIELTABELLEN) {
            jdbc.update("delete from " + t + " where id in (select ziel_id from mig.schluessel where ziel_tabelle = ? "
                    + "and art = 'ANGELEGT')", t);
        }
        jdbc.execute("drop schema if exists archiv cascade");
        jdbc.update("delete from mig.schluessel");
        jdbc.update("delete from mig.befund");
        jdbc.update("delete from mig.abgleich");
        jdbc.update("update mig.lauf set ergebnis = 'ZURUECKGESETZT' where ergebnis <> 'ZURUECKGESETZT'");
    }
}

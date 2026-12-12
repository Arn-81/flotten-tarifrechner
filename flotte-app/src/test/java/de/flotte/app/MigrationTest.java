package de.flotte.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import com.healthmarketscience.jackcess.ColumnBuilder;
import com.healthmarketscience.jackcess.DataType;
import com.healthmarketscience.jackcess.Database;
import com.healthmarketscience.jackcess.DatabaseBuilder;
import com.healthmarketscience.jackcess.Table;
import com.healthmarketscience.jackcess.TableBuilder;

import de.flotte.app.migration.MigrationEigenschaften;
import de.flotte.app.migration.MigrationsDienst;
import de.flotte.app.stammdaten.Nummern;

/**
 * Migration Variante C gegen zwei kleine, erfundene Access-Dateien (mit Jackcess erzeugt, keine Echtdaten): Regeln,
 * Abgleich, Wiederholbarkeit (neu aufbauen) und Anonymisierung.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:migration;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1",
        "flotte.mail.modus=DATEI", "flotte.mail.postausgang=target/migration-test/postausgang",
        "flotte.start.admin-passwort=admin-test-123", "flotte.start.demo-daten=false",
        "flotte.reporting.demo-daten=false", "flotte.migration.automatisch=false"})
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class MigrationTest {

    private static final Path ORDNER = Path.of("target", "migration-test");
    private static final LocalDateTime T = LocalDateTime.of(2025, 3, 1, 9, 0);
    private static final String RP1 = Nummern.rahmenpolice(1234567);
    private static final String RP2 = Nummern.rahmenpolice(7654321);

    @Autowired
    MigrationsDienst dienst;
    @Autowired
    JdbcTemplate jdbc;

    @BeforeAll
    static void dateienAnlegen() throws Exception {
        Files.createDirectories(ORDNER);
        Files.deleteIfExists(ORDNER.resolve("anb.accdb"));
        Files.deleteIfExists(ORDNER.resolve("bap.accdb"));
        try (Database db = neu(ORDNER.resolve("anb.accdb"))) {
            tabelle(db, "tbl_Person", zeile("PersonID", 1, "UserID", "UTEST1", "Name", "Muster", "Vorname", "Erika",
                    "EmailAdresse", "erika@flotte.test", "Orgeinheit", "KB", "GueltigBis",
                    LocalDateTime.of(1900, 1, 1, 0, 0)));
            tabelle(db, "tbl_Branche", zeile("BrancheID", 3, "BrancheName", "Transport"));
            tabelle(db, "tbl_Vorversicherung", zeile("VorversicherungID", 1, "VorversicherungName", "Testversicherer"));
            tabelle(db, "tbl_Vermittler",
                    zeile("VermittlerID", 10, "VermittlerNr", "1111-2222-3", "Name", "Agentur Alt", "Vertriebsweg",
                            "WV Stamm-Orga", "EMail", "alt@flotte.test", "GeaendertAm", T.minusYears(1)),
                    zeile("VermittlerID", 11, "VermittlerNr", "5555-6666-7", "Name", null, "Vertriebsweg", "Bako",
                            "EMail", null, "GeaendertAm", T));
            tabelle(db, "tbl_Angebot",
                    zeile("AngebotID", 501, "RahmenpolicenNr", RP1, "VermittlerID", 10, "Flottenname", "Flotte Eins",
                            "BrancheID", 3, "BrancheInfo", "x".repeat(210), "AktuellerStatusID", 3,
                            "NachlassProzent", 0.05, "Angebotspreis", new BigDecimal("1234.5678"),
                            "VorversicherungID", 1, "ZustaendigePersonID", 1, "ErstelltAm", T,
                            "ErstelltVonPersonID", 1),
                    zeile("AngebotID", 502, "RahmenpolicenNr", null, "VermittlerID", null, "Flottenname", null,
                            "BrancheID", null, "BrancheInfo", null, "AktuellerStatusID", 5,
                            "NachlassProzent", null, "Angebotspreis", new BigDecimal("100"),
                            "VorversicherungID", null, "ZustaendigePersonID", null, "ErstelltAm", T.plusDays(1),
                            "ErstelltVonPersonID", null));
            tabelle(db, "tbl_AngebotStatusHistorie",
                    zeile("AngebotStatusHistorieID", 1, "AngebotID", 501, "StatusID", 1, "StatusAm", T.minusDays(7),
                            "StatusVonPersonID", 1, "Notiz", null),
                    zeile("AngebotStatusHistorieID", 2, "AngebotID", 501, "StatusID", 3, "StatusAm", T.plusDays(3),
                            "StatusVonPersonID", 1, "Notiz", "abgegeben"));
            tabelle(db, "tbl_Aenderungsprotokoll",
                    zeile("AenderungsprotokollID", 1, "TabelleName", "tbl_Angebot", "DatensatzID", 501, "FeldName",
                            "Angebotspreis", "AlterWert", "1000", "NeuerWert", "1234.57", "GeaendertAm", T.plusDays(2),
                            "GeaendertVonPersonID", 1, "Aenderungsquelle", "FORMULAR"),
                    zeile("AenderungsprotokollID", 2, "TabelleName", "tbl_AngebotStatusHistorie", "DatensatzID", 2,
                            "FeldName", "Status", "AlterWert", "1", "NeuerWert", "3", "GeaendertAm", T.plusDays(3),
                            "GeaendertVonPersonID", 1, "Aenderungsquelle", null));
        }
        try (Database db = neu(ORDNER.resolve("bap.accdb"))) {
            tabelle(db, "AdminJahr", zeile("AdminJahrID", 3, "Jahr", 2025), zeile("AdminJahrID", 4, "Jahr", 2026));
            tabelle(db, "Benutzer", zeile("BenutzerID", 1, "UserID", "utest2", "Name", "Beispiel", "Vorname", "Bernd",
                    "SanierungRW", "RW", "AdminRW", null, "EmailAdresse", "bernd@flotte.test"));
            tabelle(db, "Vertreterstammdaten",
                    zeile("VertreterstammdatenId", 1, "VermittlerNummer", "1111-2222-3", "VermittlerName", "Agentur Neu",
                            "Vertriebsweg", "WV Stamm-Orga", "VermittlerMailAdresse", "neu@flotte.test", "RDVD",
                            "WV RD Test", "GeaendertAm", T));
            tabelle(db, "VertreterMailZusatz", zeile("VertreterMailZusatzID", 1, "VermittlerNummer", "1111-2222-3",
                    "VermittlerAbweichendeAnrede", "Hallo Team", "VermittlerAbweichendeMailAdresse", null,
                    "VermittlerCcMailAdresse", "cc@flotte.test"));
            tabelle(db, "Rahmenpolicen", zeile("RahmenpolicenID", 1, "Rahmenpolice", RP1, "Status", 0, "Beginn",
                    T.minusYears(3), "Hauptfaelligkeit", "01.01.", "IbapKlausel", 1, "VnKdNr", "70000001", "VnName",
                    "Kunde Eins GmbH", "Rahmennr", "40907 Flottentarif 2023", "Branche", "Handwerk", "VermittlerNummer",
                    "1111-2222-3", "LebendeRisiken", 25, "GeaendertAm", T));
            tabelle(db, "AdminSanierungBapGruende",
                    zeile("AdminSanierungBapGruendeID", 7, "SanierungBapGruende", "Zuschlag alle Sparten (KH, Kasko)",
                            "JahrId", 4, "AktionId", 2),
                    zeile("AdminSanierungBapGruendeID", 8, "SanierungBapGruende", "Alter Grund 2025", "JahrId", 3,
                            "AktionId", 2));
            tabelle(db, "AdminSanierungBapNeinGruende", zeile("AdminSanierungBapNeinGruendeID", 3,
                    "SanierungBapNeinGruende", "keine Relevanz", "JahrId", 3, "AktionId", 7));
            tabelle(db, "tbl_AktionswechselMapping", zeile("MappingID", 1, "Aktion", 7, "Jahr", 3, "FachlicherName",
                    "SanierungBapNeinGruende", "DefaultID", 3, "Aktiv", 1));
            tabelle(db, "Massnahme",
                    zeile("MassnahmeID", 9001, "Aktion", 2, "ZusaetzlicheMassnahme", 0, "Jahr", 4, "Status", 4,
                            "Rahmenpolice", RP1, "SachbearbeiterUserId", "UTEST2", "UwOrgEinheit", "KB UW-Makler",
                            "UmsetzungZum", LocalDateTime.of(2026, 1, 1, 0, 0), "Gesamtergebnis",
                            new BigDecimal("2500.0049"), "Kuendigung", 0, "SanierungBapGruende", 7,
                            "SanierungBapNeinGruende", null, "SanierungBapZuschlagProzent", 15.0,
                            "SanierungBapMehrbeitragEuro", new BigDecimal("2500"), "ErledigtTimeStamp", T,
                            "ErgebnisbeeinflussungEinmalzahlungEuro", new BigDecimal("300"),
                            "ErgebnisbeeinflussungEinmalzahlungBemerkung", "einmalig"),
                    zeile("MassnahmeID", 9002, "Aktion", 7, "ZusaetzlicheMassnahme", 0, "Jahr", 3, "Status", 4,
                            "Rahmenpolice", RP2 + " ", "SachbearbeiterUserId", "unbekannt9", "UwOrgEinheit", "KB UW-AO",
                            "UmsetzungZum", null, "Gesamtergebnis", BigDecimal.ZERO, "Kuendigung", 0,
                            "SanierungBapGruende", null, "SanierungBapNeinGruende", 3, "SanierungBapZuschlagProzent",
                            null, "SanierungBapMehrbeitragEuro", null, "ErledigtTimeStamp", null,
                            "ErgebnisbeeinflussungEinmalzahlungEuro", null,
                            "ErgebnisbeeinflussungEinmalzahlungBemerkung", null));
            tabelle(db, "MassnahmeRenta", zeile("MassnahmeRentaID", 1, "MassnahmeID", 9001,
                    "SchadenquoteMehrereJahreProzent", 123456.0, "SchadenquoteEinJahrProzent", 98.5, "JbbEinJahrEuro",
                    new BigDecimal("50000"), "SchadenquoteEinJahreszahl", 2025));
            tabelle(db, "MassnahmeMailEinstellung", zeile("MassnahmeMailEinstellungID", 1, "MassnahmeID", 9001,
                    "MailRueckmeldeDatum", T.plusDays(28), "MailAnsprechpartnerSignatur", "TaskForce"));
            tabelle(db, "MassnahmeStatusHistorie",
                    zeile("MassnahmeStatusHistorieID", 1, "MassnahmeID", 9001, "StatusID", 1, "StatusAm",
                            T.minusDays(30), "StatusVon", "utest2", "StatusQuelle", "INITIALISIERUNG"),
                    zeile("MassnahmeStatusHistorieID", 2, "MassnahmeID", 9001, "StatusID", 4, "StatusAm", T,
                            "StatusVon", "utest2", "StatusQuelle", "FORMULAR"),
                    zeile("MassnahmeStatusHistorieID", 3, "MassnahmeID", 9002, "StatusID", 4, "StatusAm",
                            T.minusDays(400), "StatusVon", "utest2", "StatusQuelle", "SYSTEM"));
            tabelle(db, "MassnahmeBemerkung",
                    zeile("MassnahmeBemerkungID", 1, "MassnahmeID", 9001, "InterneBemerkung", "Kunde informiert",
                            "TimeStamp", T, "UserId", "utest2"),
                    zeile("MassnahmeBemerkungID", 2, "MassnahmeID", null, "InterneBemerkung", "verwaist",
                            "TimeStamp", T, "UserId", "utest2"));
            tabelle(db, "MassnahmeMailVersand", zeile("MassnahmeMailVersandID", 1, "MassnahmeID", 9001, "MailName",
                    "VermittlerMail 2026: Erinnerungsmail", "MailVersandTimeStamp", T.minusDays(5),
                    "MailVonMailAdresse", "team@flotte.test", "MailAnMailAdresse", "neu@flotte.test",
                    "MailRueckmeldeDatum", T.plusDays(9)));
            tabelle(db, "AdminErgebnisbeeinflussungVertriebsbudgetGruende",
                    zeile("AdminErgebnisbeeinflussungVertriebsbudgetGruendeID", 14,
                            "ErgebnisbeeinflussungVertriebsbudgetGrund", "VD/RD-Budget", "JahrId", 4, "AktionId", 2));
            tabelle(db, "MassnahmeErgebnisbeeinflussungVertriebsbudget",
                    zeile("MassnahmeErgebnisbeeinflussungVertriebsbudgetID", 1, "MassnahmeID", 9001,
                            "AdminErgebnisbeeinflussungVertriebsbudgetGruendeID", 14,
                            "ErgebnisbeeinflussungVertriebsbudgetEuro", new BigDecimal("400"),
                            "ErgebnisbeeinflussungVertriebsbudgetBemerkung", "RD gibt Budget"));
            tabelle(db, "AdminVertriebsbudget",
                    zeile("AdminVertriebsbudgetID", 1, "JahrID", 4, "AdminErgebnisbeeinflussungVertriebsbudgetGruende",
                            "VD/RD-Budget", "RDVD", "WV RD Test", "BudgetEuro", new BigDecimal("1000")),
                    zeile("AdminVertriebsbudgetID", 2, "JahrID", 4, "AdminErgebnisbeeinflussungVertriebsbudgetGruende",
                            "Direktionsbeauftragter-Budget", "RDVD", "Makler", "BudgetEuro", new BigDecimal("500")));
            tabelle(db, "BotLog",
                    zeile("BotLogID", 1, "BotVorgangGuid", "guid-1", "MassnahmeID", 9001, "BotUserId", "G26BOT",
                            "ExportTimeStamp", T.plusDays(1), "ExportStatus", "EXPORTIERT", "ExportJson", "{}",
                            "RueckmeldungTimeStamp", T.plusDays(2), "ImportStatus", "IMPORT_OK", "BotStatus",
                            "Erledigt"),
                    zeile("BotLogID", 2, "BotVorgangGuid", "guid-2", "MassnahmeID", null, "BotUserId", "G26BOT",
                            "ExportTimeStamp", T.plusDays(1), "ExportStatus", "EXPORTIERT", "ExportJson", "{}",
                            "RueckmeldungTimeStamp", null, "ImportStatus", "OFFEN", "BotStatus", null));
            tabelle(db, "AdminAktiveSessions", zeile("SessionID", 1, "UserID", "utest2"));
        }
    }

    private MigrationEigenschaften eigenschaften(boolean neu, boolean anonym) {
        return new MigrationEigenschaften(ORDNER.resolve("anb.accdb"), ORDNER.resolve("bap.accdb"), null,
                ORDNER.resolve("berichte"), "TEST", anonym, anonym ? "test-schluessel-123" : null, neu, false, false);
    }

    private long anzahl(String sql) {
        return jdbc.queryForObject(sql, Long.class);
    }

    @Test
    @Order(1)
    void ersterLaufUebernimmtKernUndArchiv() throws Exception {
        MigrationsDienst.Ergebnis e = dienst.ausfuehren(eigenschaften(false, false));
        assertThat(e.abweichung()).as("Abgleich ohne ROT").isFalse();
        assertThat(Files.readString(e.bericht())).contains("## Abgleich").doesNotContain("Erika");

        // Anfragen: Alt-IDs bleiben, Platzhalter, Eingangsdatum aus Status 1, Historie
        assertThat(anzahl("select count(*) from anfrage")).isEqualTo(2);
        Map<String, Object> a = jdbc.queryForMap("select * from anfrage where id = 501");
        assertThat(a.get("eingangsdatum").toString()).isEqualTo("2025-02-22");
        assertThat(a.get("quelle")).isEqualTo("IMPORT");
        assertThat(a.get("status")).isEqualTo("ANGEBOT_ABGEGEBEN");
        assertThat((BigDecimal) a.get("angebotspreis")).isEqualByComparingTo("1234.57");
        assertThat(a.get("branche_info").toString()).hasSize(200);
        assertThat(a.get("zustaendig_id")).isNotNull();
        Map<String, Object> b = jdbc.queryForMap("select * from anfrage where id = 502");
        assertThat(b.get("rahmenpolice")).isEqualTo("UNBEKANNT-502");
        assertThat(b.get("flottenname")).isEqualTo("(ohne Namen)");
        assertThat(anzahl("select count(*) from anfrage_status_historie where anfrage_id = 502 and benutzer = "
                + "'MIGRATION'")).isEqualTo(1);
        assertThat(anzahl("select count(*) from audit_eintrag where objekt_typ = 'ANFRAGE' and objekt_id = 501"))
                .isEqualTo(3);

        // Vermittler zusammengefuehrt, juengerer Stand gewinnt, Zusatz uebernommen
        Map<String, Object> v = jdbc.queryForMap("select * from vermittler where vermittler_nr = '1111-2222-3'");
        assertThat(v.get("name")).isEqualTo("Agentur Neu");
        assertThat(v.get("vertriebsweg")).isEqualTo("AUSSENDIENST");
        assertThat(v.get("anrede")).isEqualTo("Hallo Team");
        assertThat(jdbc.queryForObject("select name from vermittler where vermittler_nr = '5555-6666-7'",
                String.class)).isEqualTo("(ohne Namen)");

        // Massnahmen: ID bleibt, Grund 2026 zugeordnet, Platzhalter-Rahmenvertrag, Renta-Ueberlauf leer
        Map<String, Object> m = jdbc.queryForMap("select * from massnahme where id = 9001");
        assertThat(m.get("aktionstyp")).isEqualTo("SANIERUNG");
        assertThat(m.get("signatur")).isEqualTo("TEAM");
        assertThat((BigDecimal) m.get("gesamtergebnis")).isEqualByComparingTo("2500.00");
        assertThat(m.get("renta_sq_mehrjahre")).isNull();
        assertThat(m.get("sachbearbeiter_id")).isNotNull();
        assertThat(anzahl("select count(*) from grund g join massnahme m on m.san_grund_id = g.id where m.id = 9001 "
                + "and g.jahr = 2026 and g.altsystem_id = 7")).isEqualTo(1);
        Map<String, Object> m2 = jdbc.queryForMap("select * from massnahme where id = 9002");
        assertThat(m2.get("gesamtergebnis")).isNull();
        assertThat(jdbc.queryForObject("select status from rahmenvertrag where id = ?", String.class,
                m2.get("rahmenvertrag_id"))).isEqualTo("UNBEKANNT");
        assertThat(jdbc.queryForObject("select fachlich_leer from grund where id = ?", Boolean.class,
                m2.get("san_nein_grund_id"))).isTrue();

        // Fachtabellen
        assertThat(anzahl("select count(*) from massnahme_status_historie")).isEqualTo(3);
        assertThat(anzahl("select count(*) from massnahme_bemerkung")).isEqualTo(1);
        assertThat(anzahl("select count(*) from massnahme_mail where art = 'ERINNERUNG'")).isEqualTo(1);
        assertThat(anzahl("select count(*) from massnahme_abweichung where grund = 'EINMALZAHLUNG'")).isEqualTo(1);
        assertThat(anzahl("select count(*) from massnahme_budget where art = 'RD_VD'")).isEqualTo(1);
        assertThat(anzahl("select count(*) from vertriebsbudget where vertriebsweg = 'MAKLER'")).isEqualTo(1);
        assertThat(jdbc.queryForObject("select status from hostauftrag where vorgang_guid = 'guid-1'", String.class))
                .isEqualTo("IMPORT_OK");
        assertThat(anzahl("select count(*) from hostauftrag")).isEqualTo(1);
        assertThat(anzahl("select count(*) from aktionsrunde where jahr = 2025")).isEqualTo(1);

        // Archiv 1:1, Laufzeittabellen nicht
        assertThat(anzahl("select count(*) from archiv.\"bap_botlog\"")).isEqualTo(2);
        assertThat(anzahl("select count(*) from archiv.\"anb_tbl_angebot\"")).isEqualTo(2);
        assertThat(anzahl("select count(*) from information_schema.tables where table_schema = 'archiv' "
                + "and table_name = 'bap_adminaktivesessions'")).isZero();

        // Identity laeuft hinter den Alt-IDs weiter
        jdbc.update("insert into massnahme_bemerkung (massnahme_id, text, zeitpunkt, benutzer) values (9001, 'neu', "
                + "current_timestamp, 'x')");
        jdbc.update("delete from massnahme_bemerkung where text = 'neu'");
        assertThat(anzahl("select count(*) from mig.befund where regel = 'UEBERLAUF'")).isEqualTo(1);
    }

    @Test
    @Order(2)
    void zweiterLaufNurMitNeuAufbauen() throws Exception {
        assertThatThrownBy(() -> dienst.ausfuehren(eigenschaften(false, false)))
                .hasMessageContaining("neu-aufbauen");
        List<Long> vorher = zaehlen();
        long gruende2026 = anzahl("select count(*) from grund where jahr = 2026");
        MigrationsDienst.Ergebnis e = dienst.ausfuehren(eigenschaften(true, false));
        assertThat(e.abweichung()).isFalse();
        assertThat(zaehlen()).isEqualTo(vorher);
        assertThat(anzahl("select count(*) from grund where jahr = 2026")).isEqualTo(gruende2026);
        assertThat(anzahl("select count(*) from mig.lauf where ergebnis = 'ZURUECKGESETZT'")).isEqualTo(1);
    }

    @Test
    @Order(3)
    void anonymisiertBleibtKonsistent() throws Exception {
        MigrationsDienst.Ergebnis e = dienst.ausfuehren(eigenschaften(true, true));
        assertThat(e.abweichung()).isFalse();
        assertThat(anzahl("select count(*) from vermittler where name like '%Agentur%'")).isZero();
        assertThat(anzahl("select count(*) from benutzer where email like '%erika%'")).isZero();
        String rp = jdbc.queryForObject("select rahmenpolice from anfrage where id = 501", String.class);
        assertThat(rp).isNotEqualTo(RP1);
        assertThat(Nummern.rahmenpoliceGueltig(rp)).isTrue();
        // Joins bleiben erhalten: Anfrage und Massnahme zeigen auf denselben Rahmenvertrag
        assertThat(jdbc.queryForObject("select rahmenvertrag_id from anfrage where id = 501", Long.class))
                .isEqualTo(jdbc.queryForObject("select rahmenvertrag_id from massnahme where id = 9001", Long.class));
        assertThat((BigDecimal) jdbc.queryForObject("select angebotspreis from anfrage where id = 501",
                BigDecimal.class)).isEqualByComparingTo("1234.57");
    }

    private List<Long> zaehlen() {
        List<Long> l = new ArrayList<>();
        for (String t : List.of("benutzer", "vermittler", "rahmenvertrag", "anfrage", "anfrage_status_historie",
                "audit_eintrag", "grund", "massnahme", "massnahme_status_historie", "hostauftrag", "nachricht",
                "vertriebsbudget")) {
            l.add(anzahl("select count(*) from " + t));
        }
        return l;
    }

    // ------------------------------------------------------------------ Hilfen zum Erzeugen der Access-Dateien

    private static Database neu(Path p) throws Exception {
        return new DatabaseBuilder(p.toFile()).setFileFormat(Database.FileFormat.V2010).create();
    }

    private static Map<String, Object> zeile(Object... paare) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < paare.length; i += 2) {
            m.put((String) paare[i], paare[i + 1]);
        }
        return m;
    }

    @SafeVarargs
    private static void tabelle(Database db, String name, Map<String, Object>... zeilen) throws Exception {
        TableBuilder tb = new TableBuilder(name);
        for (String spalte : zeilen[0].keySet()) {
            Object probe = null;
            for (Map<String, Object> z : zeilen) {
                probe = probe != null ? probe : z.get(spalte);
            }
            DataType typ = probe instanceof Integer ? DataType.LONG : probe instanceof BigDecimal ? DataType.MONEY
                    : probe instanceof Double ? DataType.DOUBLE : probe instanceof LocalDateTime
                    ? DataType.SHORT_DATE_TIME : DataType.MEMO;
            tb.addColumn(new ColumnBuilder(spalte, typ));
        }
        Table t = tb.toTable(db);
        for (Map<String, Object> z : zeilen) {
            t.addRow(z.values().toArray());
        }
    }
}

package de.flotte.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reporting und Dashboards (REP-01, REP-02) auf den erfundenen Demo-Daten: jede Zahl passt zu ihren Vorgaengen
 * (Drilldown), Rollen sehen nur ihren Bereich, Agenturen ohne Betraege und Quoten, Excel-Export im Layout der
 * bisherigen Auswertung, Budgetpflege und Absagegrund.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:reporting;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1",
        "flotte.mail.modus=DATEI", "flotte.mail.postausgang=target/reporting-test/postausgang",
        "flotte.start.admin-passwort=admin-test-123", "flotte.start.demo-daten=true",
        "flotte.sanierung.anlagen=target/reporting-test/keine-anlagen",
        "flotte.sanierung.bot.export-ordner=target/reporting-test/bot/export",
        "flotte.sanierung.bot.rueckmeldung-ordner=target/reporting-test/bot/rueckmeldung",
        "flotte.sanierung.bot.historie-ordner=target/reporting-test/bot/historie"})
@AutoConfigureMockMvc
class ReportingTest {

    static final RequestPostProcessor UW = user("uw1").authorities(() -> "SACHBEARBEITUNG", () -> "SANIERUNG", () -> "LESEN");
    static final RequestPostProcessor LESER = user("lese1").authorities(() -> "LESEN");
    static final RequestPostProcessor RD = user("rd1").authorities(() -> "FUEHRUNG");
    static final RequestPostProcessor AGENTUR = user("ag1").authorities(() -> "AGENTUR");

    @Autowired
    MockMvc mvc;
    @Autowired
    JsonMapper json;

    private JsonNode aufruf(MockHttpServletRequestBuilder r, RequestPostProcessor wer, String body, int erwartet)
            throws Exception {
        r.with(wer).with(csrf()).contentType(MediaType.APPLICATION_JSON);
        if (body != null) {
            r.content(body);
        }
        String antwort = mvc.perform(r).andExpect(status().is(erwartet)).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        return antwort.isEmpty() ? null : json.readTree(antwort);
    }

    private JsonNode holen(String pfad, RequestPostProcessor wer) throws Exception {
        return aufruf(get(pfad), wer, null, 200);
    }

    private static String q(JsonNode auswahl) {
        StringBuilder sb = new StringBuilder();
        auswahl.properties().forEach(e -> sb.append('&').append(e.getKey()).append('=')
                .append(e.getValue().asString()));
        return sb.toString();
    }

    @Test
    void matrixPasstZuDenVorgaengen() throws Exception {
        JsonNode b = holen("/api/dashboard/anbahnung?jahr=0", UW).get("bericht");
        JsonNode m = b.get("matrix");
        assertThat(m.get("spalten").size()).isEqualTo(6);
        assertThat(m.get("zeilen").size()).isEqualTo(7);
        for (JsonNode z : m.get("zeilen")) {
            JsonNode c = z.get("zellen");
            // Gesamt = unterjaehrig + Jahresbeginn, je Segment (wie Spalte G/M in der Access-Auswertung)
            assertThat(c.get(2).get("anzahl").asLong()).isEqualTo(c.get(0).get("anzahl").asLong() + c.get(1).get("anzahl").asLong());
            assertThat(c.get(5).get("anzahl").asLong()).isEqualTo(c.get(3).get("anzahl").asLong() + c.get(4).get("anzahl").asLong());
            for (JsonNode zelle : c) {
                JsonNode v = holen("/api/dashboard/anbahnung/vorgaenge?jahr=0" + q(zelle.get("auswahl")), UW);
                assertThat(v.size()).as(z.get("titel").asString()).isEqualTo(zelle.get("anzahl").asInt());
            }
        }
        // Kacheln: jede verlinkte Zahl liefert genauso viele Vorgaenge
        for (JsonNode k : b.get("kacheln")) {
            if (k.get("einheit").asString().equals("anzahl") && !k.get("auswahl").isEmpty()) {
                JsonNode v = holen("/api/dashboard/anbahnung/vorgaenge?jahr=0" + q(k.get("auswahl")), UW);
                assertThat(v.size()).as(k.get("titel").asString()).isEqualTo(k.get("wert").asInt());
            }
        }
        assertThat(b.get("gewinnVerlust").size()).isGreaterThanOrEqualTo(5);
        assertThat(b.get("gruende").size()).isGreaterThan(0);
    }

    @Test
    void sanierungKennzahlenPassenZuDenVorgaengen() throws Exception {
        JsonNode b = holen("/api/dashboard/sanierung?jahr=2026", UW).get("bericht");
        for (JsonNode k : b.get("kacheln")) {
            if (k.get("einheit").asString().equals("anzahl") && !k.get("auswahl").isEmpty()) {
                JsonNode v = holen("/api/dashboard/sanierung/vorgaenge?jahr=2026" + q(k.get("auswahl")), UW);
                assertThat(v.size()).as(k.get("titel").asString()).isEqualTo(k.get("wert").asInt());
            }
        }
        for (JsonNode a : b.get("jeAktion")) {
            JsonNode v = holen("/api/dashboard/sanierung/vorgaenge?jahr=2026" + q(a.get("auswahl")), UW);
            assertThat(v.size()).isEqualTo(a.get("anzahl").asInt());
        }
        assertThat(b.get("zeitreihe").size()).isGreaterThan(1);
        assertThat(b.get("budget").size()).isGreaterThan(0);
        assertThat(b.get("bot")).isNotNull();
    }

    @Test
    void fuehrungskraftSiehtNurEigeneRdVd() throws Exception {
        JsonNode a = holen("/api/dashboard/anbahnung?jahr=0&rdvd=WV RD Nord&ansichtAls=orga:WV RD Nord", RD);
        assertThat(a.get("sicht").get("art").asString()).isEqualTo("ORGANISATION");
        assertThat(a.get("sicht").get("organisationseinheit").asString()).isEqualTo("WV RD Süd");
        JsonNode v = holen("/api/dashboard/anbahnung/vorgaenge?jahr=0&ergebnis=entschieden", RD);
        assertThat(v.size()).isGreaterThan(0);
        assertThat(organisationen(v)).containsOnly("WV RD Süd");
        JsonNode s = holen("/api/dashboard/sanierung/vorgaenge?jahr=0", RD);
        assertThat(organisationen(s)).containsOnly("WV RD Süd");
        JsonNode budget = holen("/api/dashboard/sanierung?jahr=2026", RD).get("bericht").get("budget");
        budget.forEach(z -> assertThat(z.get("einheit").asString()).isEqualTo("WV RD Süd"));

        // Keine Bearbeitung: alle anderen Schnittstellen sind gesperrt
        aufruf(get("/api/anfragen"), RD, null, 403);
        aufruf(get("/api/sanierung/uebersicht"), RD, null, 403);
        aufruf(get("/api/benutzer"), RD, null, 403);
    }

    @Test
    void agenturSiehtNurEigeneVorgaengeOhneBetraege() throws Exception {
        JsonNode a = holen("/api/dashboard/anbahnung?jahr=0", AGENTUR);
        JsonNode sicht = a.get("sicht");
        assertThat(sicht.get("art").asString()).isEqualTo("AGENTUR");
        assertThat(sicht.get("betraege").asBoolean()).isFalse();
        assertThat(sicht.get("quoten").asBoolean()).isFalse();
        JsonNode b = a.get("bericht");
        assertThat(b.get("kacheln").toString()).doesNotContain("\"quote\"", "\"durchlauf\"");
        b.get("kacheln").forEach(k -> assertThat(k.get("betrag").isNull()).isTrue());
        b.get("matrix").get("zeilen").forEach(z -> z.get("zellen").forEach(c -> assertThat(c.get("summe").isNull()).isTrue()));
        assertThat(b.get("gruende").size()).isZero();
        assertThat(b.get("gewinnVerlust").toString()).doesNotContain("\"preis\"");

        JsonNode v = holen("/api/dashboard/anbahnung/vorgaenge?jahr=0", AGENTUR);
        assertThat(v.size()).isGreaterThan(0);
        Set<String> vermittler = new HashSet<>();
        v.forEach(x -> {
            vermittler.add(x.get("vermittler").asString());
            assertThat(x.get("angebotspreis").isNull()).isTrue();
            assertThat(x.get("grund").isNull()).isTrue();
        });
        assertThat(vermittler).containsOnly("Demo Agentur Sonnenberg (9999-0101-8)");

        JsonNode s = holen("/api/dashboard/sanierung?jahr=0", AGENTUR).get("bericht");
        assertThat(s.get("budget").size()).isZero();
        assertThat(s.get("abweichungen").size()).isZero();
        assertThat(s.get("bot").isNull()).isTrue();

        aufruf(get("/api/anfragen"), AGENTUR, null, 403);
        aufruf(get("/api/stammdaten/vermittler"), AGENTUR, null, 403);
        aufruf(post("/api/sanierung/budget"), AGENTUR, "{}", 403);
    }

    @Test
    void testansichtGibtKeineSanierungOhneRecht() throws Exception {
        JsonNode s = holen("/api/dashboard/sicht", LESER);
        assertThat(s.get("sicht").get("sanierung").asBoolean()).isFalse();
        aufruf(get("/api/dashboard/sanierung?ansichtAls=orga:WV RD Süd"),
                LESER, null, 403);
        aufruf(get("/api/dashboard/sanierung"), LESER, null, 403);
        // Testansicht als Agentur zeigt auch dem Underwriter nur die Agenturzahlen
        // Agenturen stehen nicht in der Auswahlliste, sie werden ueber das Suchfeld gefunden
        JsonNode v = holen("/api/dashboard/sicht", UW).get("ansichtAls");
        for (JsonNode o : v) {
            assertThat(o.get("wert").asString()).doesNotStartWith("agentur:");
        }
        JsonNode treffer = holen("/api/stammdaten/vermittler/auswahl?suche=Sonnenberg", UW);
        assertThat(treffer.size()).isEqualTo(1);
        String agentur = "agentur:" + treffer.get(0).get("id").asLong();
        assertThat(holen("/api/dashboard/sicht?ansichtAls=" + agentur, UW).get("ansichtAls").toString())
                .contains("Sonnenberg");
        JsonNode a = holen("/api/dashboard/anbahnung?jahr=0&ansichtAls=" + agentur, UW);
        assertThat(a.get("sicht").get("vorschau").asBoolean()).isTrue();
        assertThat(a.get("bericht").get("gruende").size()).isZero();
    }

    @Test
    void excelImLayoutDerAuswertung() throws Exception {
        JsonNode b = holen("/api/dashboard/anbahnung?jahr=0", UW).get("bericht");
        byte[] x = mvc.perform(get("/api/dashboard/anbahnung/excel?jahr=0").with(UW)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(x))) {
            Sheet s = wb.getSheet("Auswertung");
            assertThat(s).isNotNull();
            assertThat(s.getRow(0).getCell(0).getStringCellValue()).isEqualTo("Flottenberechnungen - Auswertung");
            assertThat(s.getRow(1).getCell(1).getStringCellValue()).isEqualTo("Neugeschäft");
            JsonNode erste = b.get("matrix").get("zeilen").get(0).get("zellen");
            for (int i = 0; i < 6; i++) {
                assertThat((long) s.getRow(4).getCell(1 + i * 2).getNumericCellValue())
                        .isEqualTo(erste.get(i).get("anzahl").asLong());
            }
            assertThat(wb.getSheet("Daten")).isNotNull();
        }
        byte[] y = mvc.perform(get("/api/dashboard/sanierung/excel?jahr=2026").with(UW)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(y))) {
            for (String blatt : new String[] {"Übersicht", "Datenbasis", "Statuszeitreihe", "Budget", "Abweichungsanalyse", "BOT"}) {
                assertThat(wb.getSheet(blatt)).as(blatt).isNotNull();
            }
        }
        // Agentur: Datenblatt ohne Angebotspreis
        byte[] z = mvc.perform(get("/api/dashboard/anbahnung/excel?jahr=0").with(AGENTUR)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(z))) {
            StringBuilder kopf = new StringBuilder();
            wb.getSheet("Daten").forEach(r -> r.forEach(c -> kopf.append(c.toString()).append('|')));
            assertThat(kopf.toString()).doesNotContain("Angebotspreis");
        }
    }

    @Test
    void budgetPflegenUndVerwenden() throws Exception {
        JsonNode neu = aufruf(post("/api/sanierung/budget"), UW,
                "{\"jahr\":2031,\"art\":\"RD_VD\",\"organisationseinheit\":\"WV RD Süd\",\"betrag\":12000}", 200);
        aufruf(post("/api/sanierung/budget"), UW,
                "{\"jahr\":2031,\"art\":\"RD_VD\",\"organisationseinheit\":\"WV RD Süd\",\"betrag\":1}", 409);
        aufruf(post("/api/sanierung/budget"), UW, "{\"jahr\":2031,\"art\":\"RD_VD\",\"betrag\":1}", 400);
        JsonNode liste = holen("/api/sanierung/budget?jahr=2031", UW);
        assertThat(liste.get("budgets").size()).isEqualTo(1);
        aufruf(delete("/api/sanierung/budget/" + neu.get("id").asLong()), UW, null, 200);
        assertThat(holen("/api/sanierung/budget?jahr=2031", UW).get("budgets").size()).isZero();

        long id = holen("/api/dashboard/sanierung/vorgaenge?jahr=2026", UW).get(0).get("id").asLong();
        int vorher = holen("/api/sanierung/massnahmen/" + id + "/budget", UW).get("verwendungen").size();
        aufruf(post("/api/sanierung/massnahmen/" + id + "/budget"), UW, "{\"art\":\"RD_VD\",\"betrag\":250}", 200);
        aufruf(post("/api/sanierung/massnahmen/" + id + "/abweichungen"), UW,
                "{\"grund\":\"EINMALZAHLUNG\",\"betrag\":100,\"bemerkung\":\"Test\"}", 200);
        JsonNode m = holen("/api/sanierung/massnahmen/" + id + "/budget", UW);
        assertThat(m.get("verwendungen").size()).isEqualTo(vorher + 1);
        assertThat(m.get("abweichungen").toString()).contains("EINMALZAHLUNG");
        aufruf(post("/api/sanierung/massnahmen/" + id + "/budget"), LESER, "{\"art\":\"RD_VD\",\"betrag\":1}", 403);
    }

    @Test
    void absagegrundWirdErfasstUndAusgewertet() throws Exception {
        JsonNode offen = holen("/api/dashboard/anbahnung/vorgaenge?jahr=0&status=ANGEBOT_ABGEGEBEN", UW);
        assertThat(offen.size()).isGreaterThan(1);
        long id = offen.get(0).get("id").asLong();
        JsonNode a = holen("/api/anfragen/" + id, UW);
        // Grund passt nicht zum Zielstatus
        aufruf(post("/api/anfragen/" + id + "/status"), UW, "{\"status\":\"NICHT_ANGENOMMEN\",\"ergebnisGrund\":\"DATEN_FEHLEN\",\"version\":"
                + a.get("version").asLong() + "}", 400);
        aufruf(post("/api/anfragen/" + id + "/status"), UW, "{\"status\":\"NICHT_ANGENOMMEN\",\"ergebnisGrund\":\"WETTBEWERBER\",\"version\":"
                + a.get("version").asLong() + "}", 200);
        a = holen("/api/anfragen/" + id, UW);
        assertThat(a.get("ergebnisGrund").asString()).isEqualTo("WETTBEWERBER");
        JsonNode v = holen("/api/dashboard/anbahnung/vorgaenge?jahr=0&grund=WETTBEWERBER&status=NICHT_ANGENOMMEN", UW);
        assertThat(v.valueStream().map(x -> x.get("id").asLong()).collect(Collectors.toSet())).contains(id);
        JsonNode gruende = holen("/api/ergebnisgruende", UW);
        assertThat(gruende.toString()).contains("PREIS", "DATEN_FEHLEN");
    }

    private static Set<String> organisationen(JsonNode liste) {
        Set<String> s = new HashSet<>();
        liste.forEach(x -> s.add(x.get("organisation").asString()));
        return s;
    }

    @SuppressWarnings("unused")
    private static Map<String, String> leer() {
        return Map.of();
    }
}

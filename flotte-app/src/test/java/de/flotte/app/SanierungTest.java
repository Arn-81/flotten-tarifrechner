package de.flotte.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import de.flotte.app.sanierung.MassnahmeRepository;
import de.flotte.app.stammdaten.VermittlerRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Ende-zu-Ende durch das Modul Sanierung: AKK-Import (Pruefen ohne Wirkung, Uebernehmen), Aktionsmail als .eml,
 * Rueckmeldung des Vermittlers ueber den Link, Uebernahme, Fristen mit Erinnerung und Kuendigung nach Fristablauf,
 * Export an Bot Sandra (Datei und REST) im bisherigen Format und Rueckmeldung vom Host. Nur erfundene Daten.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:sanierung;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1",
        "flotte.mail.modus=DATEI", "flotte.mail.postausgang=target/sanierung-test/postausgang",
        "flotte.start.admin-passwort=admin-test-123", "flotte.start.demo-daten=true", "flotte.reporting.demo-daten=false",
        "flotte.sanierung.anlagen=target/sanierung-test/keine-anlagen",
        "flotte.sanierung.bot.export-ordner=target/sanierung-test/bot/export",
        "flotte.sanierung.bot.rueckmeldung-ordner=target/sanierung-test/bot/rueckmeldung",
        "flotte.sanierung.bot.historie-ordner=target/sanierung-test/bot/historie"})
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class SanierungTest {

    static final Path BASIS = Path.of("target", "sanierung-test");
    static final RequestPostProcessor UW = user("uw1").authorities(() -> "SANIERUNG", () -> "SACHBEARBEITUNG");
    static final RequestPostProcessor LESER = user("lese1").authorities(() -> "LESEN");
    static final RequestPostProcessor NIEMAND = r -> r;

    @Autowired
    MockMvc mvc;
    @Autowired
    JsonMapper json;
    @Autowired
    MassnahmeRepository massnahmen;
    @Autowired
    VermittlerRepository vermittler;

    static Long logistik;
    static Long gartenbau;
    static String token;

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

    private Long id(String kunde) {
        return massnahmen.findByJahrOrderByIdAsc(2026).stream()
                .filter(m -> m.getRahmenvertrag().getKundeName().equals(kunde)).findFirst().orElseThrow().getId();
    }

    @Test
    @Order(1)
    void uebersichtUndRechte() throws Exception {
        Files.createDirectories(BASIS);
        try (Stream<Path> s = Files.walk(BASIS)) {
            s.sorted((a, b) -> b.compareTo(a)).filter(p -> !p.equals(BASIS)).forEach(p -> p.toFile().delete());
        }
        aufruf(get("/api/sanierung/uebersicht"), LESER, null, 403);
        JsonNode u = aufruf(get("/api/sanierung/uebersicht"), UW, null, 200);
        assertThat(u.get("jahr").asInt()).isEqualTo(2026);
        assertThat(u.get("gesamt").asInt()).isEqualTo(5);
        logistik = id("Demo Logistik GmbH");
        gartenbau = id("Demo Gartenbau Beispiel KG");
        // Bot-Vorlauf grosszuegig, damit der Test nicht vom Kalender abhaengt
        aufruf(put("/api/sanierung/einstellungen/regeln"), UW,
                "[{\"aktion\":\"SANIERUNG\",\"tageVorUmsetzung\":400,\"aktiv\":true},"
                        + "{\"aktion\":\"SANIERUNG_MIT_IBAP\",\"tageVorUmsetzung\":400,\"aktiv\":true}]", 200);
    }

    @Test
    @Order(2)
    void akkImportPruefenUndUebernehmen() throws Exception {
        byte[] vorlage = mvc.perform(get("/api/sanierung/import/vorlage").with(UW)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(vorlage))) {
            assertThat(wb.getSheet("01_Importdaten").getRow(0).getCell(0).getStringCellValue()).isEqualTo("Rahmenpolice");
            assertThat(wb.getSheet("90_Lookups").getLastRowNum()).isGreaterThan(20);
        }
        String vnr = vermittler.findAll().stream().filter(v -> v.getName().startsWith("Demo Makler")).findFirst()
                .orElseThrow().getVermittlerNr();
        byte[] datei = importdatei(vnr);
        MockMultipartFile f = new MockMultipartFile("datei", "akk.xlsx", "application/octet-stream", datei);
        long vorher = massnahmen.count();

        JsonNode p = json.readTree(mvc.perform(multipart("/api/sanierung/import/pruefen").file(f).with(UW).with(csrf()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(massnahmen.count()).isEqualTo(vorher);
        assertThat(p.get("uebernommen").asBoolean()).isFalse();
        List<String> st = new ArrayList<>();
        p.get("zeilen").forEach(z -> st.add(z.get("rahmenpolice").asString() + "=" + z.get("status").asString()));
        assertThat(st).containsExactly("40-9999921-" + pz(9999921) + "=NEU", "40-9999915-" + pz(9999915) + "=UMSTELLEN",
                "40-9999911-" + pz(9999911) + "=KONFLIKT", "40-8888888-" + pz(8888888) + "=FEHLER",
                "40-9999914-" + pz(9999914) + "=FEHLER");
        JsonNode neu = p.get("zeilen").get(0);
        assertThat(neu.get("aenderungen").toString()).contains("Zuschlag Sanierung/BAP %: leer → 20");
        assertThat(p.get("zeilen").get(1).get("aenderungen").toString()).contains("als Bruch gelesen = 7.5 %");

        JsonNode u = json.readTree(mvc.perform(multipart("/api/sanierung/import/uebernehmen").file(f).with(UW)
                .with(csrf())).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8));
        assertThat(u.get("uebernommen").asBoolean()).isTrue();
        assertThat(massnahmen.count()).isEqualTo(vorher + 1);
        Long neuId = id("Demo Importkunde GmbH");
        JsonNode d = aufruf(get("/api/sanierung/massnahmen/" + neuId), UW, null, 200);
        assertThat(d.get("werte").get("sanZuschlag").decimalValue()).isEqualByComparingTo("20");
        assertThat(d.get("kopf").get("aktion").asString()).isEqualTo("Sanierung (iBAP bereits vereinbart)");
        assertThat(d.get("gesamtergebnis").decimalValue()).isEqualByComparingTo("10000");
        Long backstube = id("Demo Backstube Beispiel GmbH");
        assertThat(aufruf(get("/api/sanierung/massnahmen/" + backstube), UW, null, 200).get("kopf").get("aktion")
                .asString()).isEqualTo("Beitragsanpassung (BAP)");
    }

    private static int pz(long nr) {
        String rp = de.flotte.app.stammdaten.Nummern.rahmenpolice(nr);
        return Integer.parseInt(rp.substring(rp.lastIndexOf('-') + 1));
    }

    private static byte[] importdatei(String vermittlerNr) throws Exception {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet h = wb.createSheet("00_Hinweise");
            h.createRow(0).createCell(0).setCellValue("ImportModus");
            h.getRow(0).createCell(1).setCellValue("ERSTIMPORT_AKTIONSSTART");
            h.createRow(1).createCell(0).setCellValue("ImportJahr");
            h.getRow(1).createCell(1).setCellValue(2026);
            Sheet d = wb.createSheet("01_Importdaten");
            String[] kopf = {"Rahmenpolice", "ZielAktion", "VnName", "VermittlerNummer", "Hauptfaelligkeit", "Zuschlag",
                    "JbbEinJahrEuro", "ErgebnisStornoEuro", "SanierungBapGruende"};
            Row k = d.createRow(0);
            for (int i = 0; i < kopf.length; i++) {
                k.createCell(i).setCellValue(kopf[i]);
            }
            CellStyle prozent = wb.createCellStyle();
            prozent.setDataFormat(wb.createDataFormat().getFormat("0%"));
            Row a = d.createRow(1);
            a.createCell(0).setCellValue(de.flotte.app.stammdaten.Nummern.rahmenpolice(9999921));
            a.createCell(1).setCellValue("Sanierung (IBAP bereits vereinbart)");
            a.createCell(2).setCellValue("Demo Importkunde GmbH");
            a.createCell(3).setCellValue(vermittlerNr);
            a.createCell(4).setCellValue("01.01.");
            a.createCell(5).setCellValue(0.2);
            a.getCell(5).setCellStyle(prozent);
            a.createCell(6).setCellValue(50000);
            a.createCell(7).setCellValue(5000);
            Row b = d.createRow(2);
            b.createCell(0).setCellValue(de.flotte.app.stammdaten.Nummern.rahmenpolice(9999915));
            b.createCell(1).setCellValue(4);
            b.createCell(5).setCellValue(0.075); // Bruch ohne Prozentformat wie in Altdaten
            Row c = d.createRow(3);
            c.createCell(0).setCellValue(de.flotte.app.stammdaten.Nummern.rahmenpolice(9999911));
            c.createCell(1).setCellValue(3);
            Row e = d.createRow(4);
            e.createCell(0).setCellValue(de.flotte.app.stammdaten.Nummern.rahmenpolice(8888888));
            e.createCell(1).setCellValue(2);
            Row g = d.createRow(5);
            g.createCell(0).setCellValue(de.flotte.app.stammdaten.Nummern.rahmenpolice(9999914));
            g.createCell(1).setCellValue(5);
            g.createCell(8).setCellValue("gibt es nicht");
            wb.write(out);
            return out.toByteArray();
        }
    }

    @Test
    @Order(3)
    void aktionsmailUndRueckmeldungUeberLink() throws Exception {
        JsonNode k = aufruf(get("/api/sanierung/mails/kandidaten?art=AKTIONSMAIL"), UW, null, 200);
        assertThat(k.toString()).contains("Demo Logistik GmbH");
        JsonNode v = aufruf(post("/api/sanierung/mails/vorschau"), UW,
                "{\"art\":\"AKTIONSMAIL\",\"ids\":[" + logistik + "]}", 200);
        String html = v.get(0).get("html").asString();
        assertThat(html).contains("Anbei erhalten Sie unser Angebot sowie mögliche Alternativen")
                .contains("Alternativ kann die Unterzeichnung im Rahmen des bestehenden Maklermandats erfolgen.")
                .contains("kündigen.").contains("Alternative 1");
        assertThat(v.get(0).get("betreff").asString()).startsWith("Sanierung Kfz-Flotten-Rahmenvertrag Nr. ")
                .endsWith(" zum 01.01.2027");
        assertThat(v.get(0).get("warnungen").toString()).contains("Nachtrag-zur-Unterschrift-ohne-Gewinnbeteiligung");

        JsonNode s = aufruf(post("/api/sanierung/mails/senden"), UW,
                "{\"art\":\"AKTIONSMAIL\",\"ids\":[" + logistik + "]}", 200);
        assertThat(s.get(0).get("ok").asBoolean()).isTrue();
        Path eml = Path.of(s.get(0).get("ablage").asString());
        assertThat(eml).exists();
        assertThat(Files.readString(eml, StandardCharsets.ISO_8859_1)).contains("Schadenverlauf_");

        JsonNode d = aufruf(get("/api/sanierung/massnahmen/" + logistik), UW, null, 200);
        assertThat(d.get("statusCode").asString()).isEqualTo("WEITERGABE_VERTRIEB");
        token = d.get("rueckmeldeLink").asString().replace("#/rueckmeldung/", "");

        // Vermittler ohne Anmeldung ueber den Link
        aufruf(get("/api/oeffentlich/rueckmeldung/" + "0".repeat(48)), NIEMAND, null, 404);
        JsonNode o = aufruf(get("/api/oeffentlich/rueckmeldung/" + token), NIEMAND, null, 200);
        assertThat(o.get("offen").asBoolean()).isTrue();
        assertThat(o.get("angebot")).hasSize(2);
        aufruf(post("/api/oeffentlich/rueckmeldung/" + token), NIEMAND,
                "{\"antwort\":\"ALTERNATIVE\",\"variante\":1,\"text\":\"Kunde nimmt höhere SB\"}", 200);

        d = aufruf(post("/api/sanierung/massnahmen/" + logistik + "/uebernehmen"), UW, null, 200);
        assertThat(d.get("statusCode").asString()).isEqualTo("ERLEDIGT");
        assertThat(d.get("werte").get("sanZuschlag").decimalValue()).isEqualByComparingTo("10");
        assertThat(d.get("werte").get("sanVkSb").decimalValue()).isEqualByComparingTo("1000");
        assertThat(aufruf(get("/api/oeffentlich/rueckmeldung/" + token), NIEMAND, null, 200).get("offen").asBoolean())
                .isFalse();
    }

    @Test
    @Order(4)
    void fristErinnerungUndKuendigung() throws Exception {
        aufruf(post("/api/sanierung/mails/senden"), UW, "{\"art\":\"AKTIONSMAIL\",\"ids\":[" + gartenbau + "]}", 200);
        var m = massnahmen.findById(gartenbau).orElseThrow();
        m.setRueckmeldeDatum(LocalDate.now().minusDays(1));
        massnahmen.save(m);
        JsonNode f = aufruf(get("/api/sanierung/fristen"), UW, null, 200);
        assertThat(f.toString()).contains("ERINNERUNG_FAELLIG");
        // Folge ist noch nicht faellig
        JsonNode a = aufruf(post("/api/sanierung/fristen/ausfuehren"), UW, "{\"ids\":[" + gartenbau + "]}", 200);
        assertThat(a.get(0).get("ok").asBoolean()).isFalse();

        JsonNode e = aufruf(post("/api/sanierung/mails/vorschau"), UW,
                "{\"art\":\"ERINNERUNG\",\"ids\":[" + gartenbau + "]}", 200);
        assertThat(e.get(0).get("html").asString()).contains("Mit E-Mail vom " + LocalDate.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")));
        aufruf(post("/api/sanierung/mails/senden"), UW, "{\"art\":\"ERINNERUNG\",\"ids\":[" + gartenbau + "]}", 200);
        m = massnahmen.findById(gartenbau).orElseThrow();
        m.setErinnerungDatum(LocalDate.now().minusDays(1));
        massnahmen.save(m);
        f = aufruf(get("/api/sanierung/fristen"), UW, null, 200);
        assertThat(f.toString()).contains("FOLGE_FAELLIG").contains("Kündigung (keine Rückmeldung)");
        a = aufruf(post("/api/sanierung/fristen/ausfuehren"), UW, "{\"ids\":[" + gartenbau + "]}", 200);
        assertThat(a.get(0).get("ok").asBoolean()).as(a.toString()).isTrue();
        JsonNode d = aufruf(get("/api/sanierung/massnahmen/" + gartenbau), UW, null, 200);
        assertThat(d.get("statusCode").asString()).isEqualTo("ERLEDIGT");
        assertThat(d.get("kopf").get("kuendigung").asBoolean()).isTrue();
        assertThat(d.get("bereiche").get(0).get("ja").toString()).contains("keine Rückmeldung");
    }

    @Test
    @Order(5)
    void exportAnBotSandraUndRueckmeldung() throws Exception {
        JsonNode h = aufruf(get("/api/sanierung/host"), UW, null, 200);
        List<Long> bereit = new ArrayList<>();
        h.get("kandidaten").forEach(k -> {
            if (k.get("bereit").asBoolean()) {
                bereit.add(k.get("massnahme").get("id").asLong());
            }
        });
        // Kuendigung durch die Wuerttembergische zuerst
        assertThat(bereit).containsExactly(gartenbau, logistik);

        // 1. Weg: Datei wie bisher
        aufruf(post("/api/sanierung/host/naechster"), UW, null, 200);
        Path datei = BASIS.resolve("bot/export/BotExport_SANDRA.json");
        byte[] roh = Files.readAllBytes(datei);
        assertThat(roh[0] & 0xff).isEqualTo(0xEF);
        String text = new String(roh, StandardCharsets.UTF_8).substring(1);
        assertThat(text).contains("\r\n");
        JsonNode x = json.readTree(text);
        assertThat(x.get("BotUserId").asString()).isEqualTo("SANDRA");
        assertThat(x.get("BotVorgangGuid").asString()).matches("\\{[0-9A-F-]{36}}");
        assertThat(x.get("MassnahmeID").asLong()).isEqualTo(gartenbau);
        JsonNode daten = x.get("Daten");
        assertThat(daten.get("Aktion").asString()).isEqualTo("Sanierung mit Einführung IBAP");
        assertThat(daten.get("MassnahmeBapSanierung").asString())
                .isEqualTo("Kündigung durch Württembergische - keine Rückmeldung");
        assertThat(daten.get("Hauptfaelligkeit").asString()).isEqualTo("01.01.");
        assertThat(daten.get("UmsetzungZum").asString()).isEqualTo("2027-01-01");
        assertThat(daten.get("Vertriebsweg").asString()).isEqualTo("WV Stamm-Orga");
        assertThat(daten.has("BotErledigungTeil1")).isTrue();
        // solange die Datei nicht abgeholt ist, kein zweiter Export ueber den Dateiweg
        aufruf(post("/api/sanierung/host/naechster"), UW, null, 409);

        // Rueckmeldung als Datei im Rueckmeldeordner
        Path rm = BASIS.resolve("bot/rueckmeldung");
        Files.createDirectories(rm);
        Files.writeString(rm.resolve("Rueckmeldung1.json"), "﻿{\"BotVorgangGuid\":\"" + x.get("BotVorgangGuid")
                .asString() + "\",\"BotUserId\":\"SANDRA\",\"MassnahmeID\":" + gartenbau
                + ",\"BotStatus\":\"ERFOLGREICH\",\"RueckmeldungHost\":\"Kündigung erfasst\"}", StandardCharsets.UTF_8);
        JsonNode e = aufruf(post("/api/sanierung/host/rueckmeldungen-einlesen"), UW, null, 200);
        assertThat(e.get(0).get("ok").asBoolean()).as(e.toString()).isTrue();
        assertThat(rm.resolve("Rueckmeldung1.json")).doesNotExist();
        assertThat(aufruf(get("/api/sanierung/massnahmen/" + gartenbau), UW, null, 200).get("statusCode").asString())
                .isEqualTo("GESCHLOSSEN");

        // 2. Weg: REST fuer den Bot (HTTP Basic, Rolle BOT)
        mvc.perform(get("/api/bot/naechster").with(httpBasic("uw1", "flotte123"))).andExpect(status().isForbidden());
        String r = mvc.perform(get("/api/bot/naechster").with(httpBasic("sandra", "flotte123")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode y = json.readTree(r);
        assertThat(y.get("MassnahmeID").asLong()).isEqualTo(logistik);
        assertThat(y.get("Daten").get("ZuschlagBapSanierungProzent").toString()).isEqualTo("10");
        assertThat(y.get("Daten").get("VollkaskoSB").toString()).isEqualTo("1000");
        assertThat(y.get("Daten").get("Vertriebsweg").asString()).isEqualTo("Makler");
        mvc.perform(get("/api/bot/naechster").with(httpBasic("sandra", "flotte123"))).andExpect(status().isNoContent());

        String falsch = "{\"BotVorgangGuid\":\"" + y.get("BotVorgangGuid").asString()
                + "\",\"BotUserId\":\"ANDERER\",\"BotStatus\":\"ERFOLGREICH\"}";
        mvc.perform(post("/api/bot/rueckmeldung").with(httpBasic("sandra", "flotte123"))
                .contentType(MediaType.APPLICATION_JSON).content(falsch)).andExpect(status().isBadRequest());
        String fehler = "{\"BotVorgangGuid\":\"" + y.get("BotVorgangGuid").asString()
                + "\",\"BotUserId\":\"SANDRA\",\"BotStatus\":\"FEHLER\",\"BotRueckmeldung\":\"Vertrag gesperrt\"}";
        mvc.perform(post("/api/bot/rueckmeldung").with(httpBasic("sandra", "flotte123"))
                .contentType(MediaType.APPLICATION_JSON).content(fehler)).andExpect(status().isOk());
        h = aufruf(get("/api/sanierung/host"), UW, null, 200);
        assertThat(h.toString()).contains("Letzte Umsetzung fehlgeschlagen").contains("Vertrag gesperrt");
    }
}

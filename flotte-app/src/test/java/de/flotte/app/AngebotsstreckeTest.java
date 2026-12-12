package de.flotte.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.icegreen.greenmail.configuration.GreenMailConfiguration;
import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetupTest;

import jakarta.mail.Multipart;
import jakarta.mail.internet.MimeMessage;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Ende-zu-Ende durch die Angebotsstrecke: Anmeldung, Rollen, Anfrage anlegen, Haupt- und Alternativangebot mit
 * dem Tarifkern rechnen, Dokumente erzeugen, Angebotsmail an das Test-Postfach (GreenMail) senden, Status und
 * Versandnachweis pruefen.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:flotte;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1",
        "spring.mail.host=localhost", "spring.mail.port=3025",
        "flotte.mail.modus=TEST", "flotte.mail.testpostfach=postfach@test.local",
        "flotte.start.admin-passwort=admin-test-123", "flotte.start.demo-daten=true", "flotte.reporting.demo-daten=false",
        "flotte.angebot.anlagen=target/keine-anlagen"})
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class AngebotsstreckeTest {

    @RegisterExtension
    static GreenMailExtension mailserver = new GreenMailExtension(ServerSetupTest.SMTP)
            .withConfiguration(GreenMailConfiguration.aConfig().withDisabledAuthentication())
            .withPerMethodLifecycle(false);

    @Autowired
    MockMvc mvc;
    @Autowired
    JsonMapper json;

    /** Golden-Master-Fall f01 (anonymisiert), wie im Tarifkern-Service-Test. */
    static final String F01 = """
            {
              "gesamtFlotte":{"flottenname":"Testflotte A","rahmenpolice":"40-1234567-81","benutzerId":"TEST01",
                "flottengroesse":"Mittel","branche":"Handwerk","plz":1067,"zahlungsart":"Lastschrift",
                "gewinnbeteiligung":"ja","nachlass":0.05,"agenturRabatt":0,"honorarmaklerNachlass":0,
                "dauerJahre":4.75,"juengstesJahr":2026,"aufwandKH":20000,"aufwandKasko":15000,"anzahlKH":6,
                "anzahlKasko":10,"grossschadenAufwandKH":0,"grossschadenAufwandKasko":0,"grossschadenAnzahlKH":0,
                "grossschadenAnzahlKasko":0,"bestandsstrukturKonstant":"ja","wachstumsrate":0,
                "selbstbehalteKonstant":"ja","versicherungsbeginn":"2027-01-01","vorversicherer":"Testversicherer",
                "vermittlerNr":"1234-5678-5","vdRd":"VD Test","servicebereich":"Test","status":"Angebot",
                "zustaendigUserId":"TEST01","eingangsdatum":"2026-12-04","sammelabrechnung":"nein"},
              "fahrzeuge":[
                {"anzahl":6,"segment":"112","hersteller":"7656","typ":"AAV","sbKH":0,"sbKV":500,"sbKT":150,"schutzbrief":true},
                {"anzahl":3,"segment":"PKW","leistung":90,"sbKH":500,"sbKV":1000,"sbKT":150,"fahrerschutz":true},
                {"anzahl":2,"segment":"251","leistung":70,"sbKH":0,"sbKV":500,"sbKT":150},
                {"anzahl":1,"segment":"361","leistung":200,"sbKH":0,"sbKT":500}]}""";

    static final RequestPostProcessor UW = user("uw1").authorities(() -> "SACHBEARBEITUNG", () -> "LESEN");
    static final RequestPostProcessor AO = user("ao1").authorities(() -> "SACHBEARBEITUNG", () -> "LESEN");
    static final RequestPostProcessor SV = user("sv1").authorities(() -> "SACHBEARBEITUNG", () -> "LESEN");
    static final RequestPostProcessor LESER = user("lese1").authorities(() -> "LESEN");
    static final String BEST = "{\"rahmenpoliceAbweichungUebernehmen\":true,\"plausibilitaetsHinweiseBestaetigen\":true,"
            + "\"volumenKontrolleBestaetigt\":true}";

    static Long anfrageId;
    static Long makler;

    private JsonNode aufruf(MockHttpServletRequestBuilder r, RequestPostProcessor wer, String body, int erwartet)
            throws Exception {
        r.with(wer).with(csrf()).contentType(MediaType.APPLICATION_JSON);
        if (body != null) {
            r.content(body);
        }
        String antwort = mvc.perform(r).andExpect(status().is(erwartet)).andReturn().getResponse()
                .getContentAsString();
        return antwort.isEmpty() ? null : json.readTree(antwort);
    }

    private static String auftrag(String bezeichnung, String anfrage) {
        return "{\"bezeichnung\":" + (bezeichnung == null ? "null" : "\"" + bezeichnung + "\"") + ",\"anfrage\":"
                + anfrage + ",\"bestaetigungen\":" + BEST + ",\"stichtag\":\"2026-12-07\"}";
    }

    @Test
    @Order(1)
    void anmeldungUndSitzung() throws Exception {
        mvc.perform(get("/api/anfragen")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/anmeldung").with(csrf()).param("kennung", "uw1").param("passwort", "falsch"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/anmeldung").with(csrf()).param("kennung", "uw1").param("passwort", "flotte123"))
                .andExpect(status().isNoContent());
        JsonNode s = aufruf(get("/api/sitzung"), UW, null, 200);
        assertThat(s.get("angemeldet").asBoolean()).isTrue();
        assertThat(s.get("tarifrolle").asString()).isEqualTo("underwriter");
        // Im Rechner zaehlt die Tarifrolle des Benutzers, nicht die Auswahl der Oberflaeche
        assertThat(aufruf(get("/api/rollen"), UW, null, 200)).hasSize(1);
        assertThat(aufruf(get("/api/stammdaten/wertelisten/VORVERSICHERER"), UW, null, 200).size()).isGreaterThan(50);
    }

    @Test
    @Order(2)
    void anfrageAnlegenMitRegeln() throws Exception {
        JsonNode seite = aufruf(get("/api/stammdaten/vermittler?suche=makler&groesse=1"), UW, null, 200);
        assertThat(seite.get("groesse").asInt()).isEqualTo(1);
        assertThat(seite.get("eintraege")).hasSize(1);
        makler = seite.get("eintraege").get(0).get("id").asLong();
        // Vorschlaege fuer das Suchfeld und Einzelabruf
        JsonNode vorschlaege = aufruf(get("/api/stammdaten/vermittler/auswahl?suche=MAKLER&anzahl=5"), UW, null, 200);
        assertThat(vorschlaege.size()).isBetween(1, 5);
        assertThat(aufruf(get("/api/stammdaten/vermittler/" + makler), UW, null, 200).get("id").asLong())
                .isEqualTo(makler);
        aufruf(post("/api/anfragen"), LESER, "{\"rahmenpolice\":\"40-9999901-10\",\"flottenname\":\"X\"}", 403);

        JsonNode f = aufruf(post("/api/anfragen"), UW, "{\"rahmenpolice\":\"40-99\",\"flottenname\":\"\"}", 400);
        assertThat(f.get("meldungen").toString()).contains("Flottenname fehlt", "Rahmenpolice");

        String neu = """
                {"rahmenpolice":"40-9999901-10","flottenname":"Testflotte A","vermittlerId":%d,"branche":"Handwerk",
                 "vorversicherer":"Sonstige","anzahlFlottenrisiken":12,"versicherungsbeginn":"2027-01-01",
                 "eingangsdatum":"2026-12-04"}""".formatted(makler);
        JsonNode a = aufruf(post("/api/anfragen"), UW, neu, 200);
        anfrageId = a.get("id").asLong();
        assertThat(a.get("status").get("name").asString()).isEqualTo("EINGEGANGEN");
        assertThat(a.get("rahmenvertragId").isNull()).isFalse();
        // ANB-09: gleiche Rahmenpolice + Vermittler + Jahr
        aufruf(post("/api/anfragen"), UW, neu, 409);
        // Rueckmeldung erst nach einem abgegebenen Angebot (G-02)
        JsonNode r = aufruf(post("/api/anfragen/" + anfrageId + "/status"), UW, "{\"status\":\"ANGENOMMEN\"}", 400);
        assertThat(r.toString()).contains("noch kein Angebot abgegeben");
        assertThat(a.get("folgestatus").toString()).contains("DATEN_ANGEFORDERT", "ANGEBOT_ABGEGEBEN")
                .doesNotContain("ANGENOMMEN", "DATENSATZ_ANGELEGT");
        // Fehlende Angaben werden je moeglichem Wechsel vorab gemeldet
        JsonNode abgabe = a.get("folgestatus").valueStream()
                .filter(w -> w.get("status").get("name").asString().equals("ANGEBOT_ABGEGEBEN")).findFirst().orElseThrow();
        assertThat(abgabe.get("fehlt").toString()).contains("Angebotspreis");
        assertThat(a.get("status").get("bezeichnung").asString()).isEqualTo("Eingegangen");
        assertThat(a.get("status").get("amZug").asString()).isEqualTo("WIR");
        // Abgabe ohne Angebotspreis nicht moeglich (ANB-04)
        JsonNode p = aufruf(post("/api/anfragen/" + anfrageId + "/status"), UW, "{\"status\":\"ANGEBOT_ABGEGEBEN\"}", 400);
        assertThat(p.get("meldungen").toString()).contains("Angebotspreis fehlt");
    }

    @Test
    @Order(2)
    void beendenNurMitRecht() throws Exception {
        // Skript-Weg ohne oder mit falschem Schluessel: abgelehnt (die Anwendung laeuft weiter)
        mvc.perform(post("/api/betrieb/beenden-lokal")).andExpect(status().isForbidden());
        mvc.perform(post("/api/betrieb/beenden-lokal").header("X-Beenden-Schluessel", "falsch"))
                .andExpect(status().isForbidden());
        // Knopf unter „Betrieb“: nur Administratoren
        aufruf(post("/api/betrieb/beenden"), UW, null, 403);
    }

    @Test
    @Order(3)
    void angeboteRechnen() throws Exception {
        JsonNode vorlage = aufruf(get("/api/anfragen/" + anfrageId + "/rechner-vorlage"), UW, null, 200);
        assertThat(vorlage.get("gesamtFlotte").get("flottenname").asString()).isEqualTo("Testflotte A");
        assertThat(vorlage.get("gesamtFlotte").get("vdRd").asString()).isEqualTo("Makler VD Nord");

        // Vorlage aus einer Proberechnung: Eingaben bleiben, Kopfdaten kommen aus der Anfrage
        String probe = """
                {"gesamtFlotte":{"flottenname":"Probe","rahmenpolice":"40-0000000-00","nachlass":0.07},
                 "fahrzeuge":[{"anzahl":2,"segment":"PKW"}],"bestandsstrukturJeJahr":[],"migrationsnachlaesse":[]}""";
        JsonNode ausProbe = aufruf(post("/api/anfragen/" + anfrageId + "/rechner-vorlage"), UW, probe, 200);
        assertThat(ausProbe.get("gesamtFlotte").get("flottenname").asString()).isEqualTo("Testflotte A");
        assertThat(ausProbe.get("gesamtFlotte").get("rahmenpolice").asString())
                .isEqualTo(vorlage.get("gesamtFlotte").get("rahmenpolice").asString());
        assertThat(ausProbe.get("gesamtFlotte").get("nachlass").asDouble()).isEqualTo(0.07);
        assertThat(ausProbe.get("fahrzeuge")).hasSize(1);

        JsonNode r = aufruf(post("/api/anfragen/" + anfrageId + "/angebote"), UW, auftrag(null, F01), 200);
        assertThat(r.get("gespeichert").asBoolean()).as(r.toString()).isTrue();
        assertThat(r.get("ergebnis").get("summen").get("gesamt").asDouble()).isEqualTo(20671.0);
        assertThat(r.get("angebot").get("hauptangebot").asBoolean()).isTrue();
        assertThat(r.get("angebot").get("beitragNetto").decimalValue()).isEqualByComparingTo("20671.00");
        assertThat(r.get("angebot").get("tarifrolle").asString()).isEqualTo("underwriter");

        // Alternative mit 8 % Nachlass statt 5 %
        JsonNode r2 = aufruf(post("/api/anfragen/" + anfrageId + "/angebote"), UW,
                auftrag("Alternative 8 % Nachlass", F01.replace("\"nachlass\":0.05", "\"nachlass\":0.08")), 200);
        assertThat(r2.get("gespeichert").asBoolean()).isTrue();
        assertThat(r2.get("angebot").get("hauptangebot").asBoolean()).isFalse();
        assertThat(r2.get("angebot").get("nummer").asInt()).isEqualTo(2);
        assertThat(r2.get("angebot").get("beitragNetto").asDouble()).isLessThan(20671.0);

        // Vertrieb darf nur bis 10 % Nachlass: Ergebnis kommt zurueck, wird aber nicht gespeichert
        JsonNode r3 = aufruf(post("/api/anfragen/" + anfrageId + "/angebote"), AO,
                auftrag(null, F01.replace("\"nachlass\":0.05", "\"nachlass\":0.15")), 200);
        assertThat(r3.get("gespeichert").asBoolean()).isFalse();
        assertThat(r3.get("ergebnis").get("status").asString()).isNotEqualTo("FERTIG");

        JsonNode d = aufruf(get("/api/anfragen/" + anfrageId), UW, null, 200);
        assertThat(d.get("angebote")).hasSize(2);
    }

    @Test
    @Order(4)
    void dokumenteErzeugen() throws Exception {
        JsonNode d = aufruf(post("/api/anfragen/" + anfrageId + "/dokumente"), UW, "{}", 200);
        assertThat(d).hasSize(2);
        for (JsonNode x : d) {
            byte[] pdf = mvc.perform(get("/api/dokumente/" + x.get("id").asLong()).with(UW))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
            assertThat(new String(pdf, 0, 5)).isEqualTo("%PDF-");
            assertThat(pdf.length).isGreaterThan(3000);
            // zum Ansehen: target/dokumente/
            java.nio.file.Files.createDirectories(java.nio.file.Path.of("target", "dokumente"));
            java.nio.file.Files.write(java.nio.file.Path.of("target", "dokumente", x.get("art").asString() + ".pdf"), pdf);
        }
    }

    @Test
    @Order(5)
    void angebotsmailAnTestpostfach() throws Exception {
        JsonNode e = aufruf(post("/api/anfragen/" + anfrageId + "/mail/entwurf"), UW, "{}", 200);
        assertThat(e.get("vorlage").asString()).isEqualTo("ANGEBOT_MAKLER");
        assertThat(e.get("an").get(0).asString()).isEqualTo("makler@demo.test");
        assertThat(e.get("tatsaechlichAn").get(0).asString()).isEqualTo("postfach@test.local");
        assertThat(e.get("fehlendeAngaben")).isEmpty();
        assertThat(e.get("html").asString()).contains("Testflotte A", "Vermittlernummer", "01.01.2027");
        // Makler: Beitragsblatt wird nicht angehaengt (ANG-01); feste Anlagen fehlen im Test -> Warnung
        assertThat(e.get("anlagen").toString()).contains("Angebot_").doesNotContain("Beitragsblatt_");
        assertThat(e.get("warnungen").toString()).contains("Anlage fehlt");

        JsonNode v = aufruf(post("/api/anfragen/" + anfrageId + "/mail"), UW, "{\"zusatztext\":\"Testversand\"}", 200);
        assertThat(v.get("versendet").asBoolean()).as(v.toString()).isTrue();

        MimeMessage[] eingang = mailserver.getReceivedMessages();
        assertThat(eingang).hasSize(1);
        assertThat(eingang[0].getAllRecipients()[0].toString()).isEqualTo("postfach@test.local");
        assertThat(eingang[0].getSubject()).startsWith("[TEST] Flottenangebot Kraftfahrt");
        assertThat(eingang[0].getHeader("X-Flotte-Empfaenger-fachlich")[0]).isEqualTo("makler@demo.test");
        Multipart teile = (Multipart) eingang[0].getContent();
        assertThat(teile.getCount()).isEqualTo(2); // Text + Angebots-PDF

        JsonNode d = aufruf(get("/api/anfragen/" + anfrageId), UW, null, 200);
        assertThat(d.get("status").get("name").asString()).isEqualTo("ANGEBOT_ABGEGEBEN");
        assertThat(d.get("angebotspreis").decimalValue()).isEqualByComparingTo("20671.00");
        assertThat(d.get("nachlass").decimalValue()).isEqualByComparingTo("0.05");
        assertThat(d.get("nachrichten").get(0).get("status").asString()).isEqualTo("VERSENDET");
        assertThat(d.get("angebote").get(0).get("status").asString()).isEqualTo("VERSENDET");
        assertThat(d.get("dokumente")).hasSize(4);

        // Versendete Angebote sind unveraenderlich
        long angebot = d.get("angebote").get(0).get("id").asLong();
        aufruf(delete("/api/angebote/" + angebot), UW, null, 400);
    }

    @Test
    @Order(6)
    void gleichzeitigeAenderungUndAudit() throws Exception {
        JsonNode d = aufruf(get("/api/anfragen/" + anfrageId), UW, null, 200);
        long version = d.get("version").asLong();
        String aenderung = """
                {"rahmenpolice":"40-9999901-10","flottenname":"Testflotte A","vermittlerId":%d,"branche":"Handwerk",
                 "vorversicherer":"Sonstige","anzahlFlottenrisiken":12,"versicherungsbeginn":"2027-01-01",
                 "angebotspreis":20671.00,"nachlass":0.05,"bemerkungIntern":"%s","version":%d}""";
        aufruf(put("/api/anfragen/" + anfrageId), UW, aenderung.formatted(makler, "erste", version), 200);
        aufruf(put("/api/anfragen/" + anfrageId), AO, aenderung.formatted(makler, "zweite", version), 409);

        aufruf(post("/api/anfragen/" + anfrageId + "/status"), UW, "{\"status\":\"ANGENOMMEN\"}", 200);
        JsonNode audit = aufruf(get("/api/anfragen/" + anfrageId + "/audit"), UW, null, 200);
        List<String> aktionen = audit.valueStream().map(x -> x.get("aktion").asString()).toList();
        assertThat(aktionen).contains("ANGELEGT", "BERECHNET", "VERSENDET", "GEAENDERT");
        assertThat(audit.toString()).contains("bemerkungIntern", "ANGENOMMEN");

        // Abgeschlossen: nur Supervisor/Admin oeffnet wieder, mit Begruendung (G-02)
        assertThat(aufruf(get("/api/anfragen/" + anfrageId), UW, null, 200).get("folgestatus").size()).isZero();
        aufruf(post("/api/anfragen/" + anfrageId + "/status"), UW, "{\"status\":\"NICHT_ANGENOMMEN\"}", 400);
        aufruf(post("/api/anfragen/" + anfrageId + "/status"), SV, "{\"status\":\"NICHT_ANGENOMMEN\"}", 400);
        JsonNode korrigiert = aufruf(post("/api/anfragen/" + anfrageId + "/status"), SV,
                "{\"status\":\"NICHT_ANGENOMMEN\",\"bemerkung\":\"Fehlklick korrigiert\"}", 200);
        assertThat(korrigiert.get("status").get("name").asString()).isEqualTo("NICHT_ANGENOMMEN");
    }

    @Test
    @Order(99)
    void uebersichtGegliedertUndSeitenweise() throws Exception {
        String phase = aufruf(get("/api/anfragen/" + anfrageId), UW, null, 200).get("status").get("phase").asString();
        String bereich = switch (phase) {
            case "EINGANG", "KLAEREN" -> "ARBEIT";
            case "ABGEGEBEN" -> "WARTEN";
            default -> "ABGESCHLOSSEN";
        };
        // Die Testanfrage steht genau in dem Bereich, der zu ihrem Status passt, auch bei „Nur meine“ (uw1)
        JsonNode u = aufruf(get("/api/anfragen/uebersicht?bereich=" + bereich + "&nurMeine=true&suche=Testflotte A"),
                UW, null, 200);
        assertThat(u.get("bereiche").get(bereich).asLong()).isEqualTo(1);
        assertThat(u.get("bereiche").get("ALLE").asLong()).isEqualTo(1);
        assertThat(u.get("zeilen").get(0).get("id").asLong()).isEqualTo(anfrageId);
        assertThat(u.get("unter").valueStream().mapToLong(JsonNode::asLong).sum()).isEqualTo(1);
        // Fuer einen anderen Bearbeiter ist sie nicht „seine“
        JsonNode andere = aufruf(get("/api/anfragen/uebersicht?nurMeine=true&suche=Testflotte A"), AO, null, 200);
        assertThat(andere.get("bereiche").get("ALLE").asLong()).isZero();
        // „Alle“ liefert seitenweise; die Seitengroesse ist begrenzt
        JsonNode alle = aufruf(get("/api/anfragen/uebersicht?bereich=ALLE&groesse=1&seite=0"), UW, null, 200);
        assertThat(alle.get("zeilen")).hasSize(1);
        assertThat(alle.get("gesamt").asLong()).isEqualTo(alle.get("bereiche").get("ALLE").asLong());
        assertThat(alle.get("jahre").size()).isGreaterThanOrEqualTo(1);
        assertThat(aufruf(get("/api/anfragen/uebersicht?bereich=ALLE&groesse=100000"), UW, null, 200)
                .get("groesse").asInt()).isEqualTo(200);
    }
}

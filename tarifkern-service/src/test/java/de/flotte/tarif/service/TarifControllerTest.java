package de.flotte.tarif.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Ende-zu-Ende ueber HTTP: Katalog, Rollen und eine Berechnung (Golden-Master-Fall f01, typisiert). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TarifControllerTest {

    @LocalServerPort
    int port;

    private final HttpClient http = HttpClient.newHttpClient();

    private HttpResponse<String> get(String pfad) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + pfad)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String pfad, String body) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + pfad))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void katalogUndRollen() throws Exception {
        HttpResponse<String> k = get("/api/tarifversionen/FT2026-V01/katalog");
        assertEquals(200, k.statusCode(), k.body());
        assertTrue(k.body().contains("\"Branche des VN\""));
        HttpResponse<String> r = get("/api/rollen");
        assertTrue(r.body().contains("\"supervisor\""));
        assertEquals(404, get("/api/tarifversionen/GIBTSNICHT/katalog").statusCode());
    }

    @Test
    void eingabehilfen() throws Exception {
        // Segmente in Klartext aus dem Blatt „Segmente“
        String k = get("/api/tarifversionen/FT2026-V01/katalog").body();
        assertTrue(k.contains("{\"kuerzel\":\"W-Lkw\",\"wkz\":\"351\",\"bezeichnung\":\"Lkw im Werkverkehr\"}"), k);
        assertTrue(k.contains("\"wkz\":\"720-3\""), k);
        // Typklassenverzeichnis: HSN 7656 / TSN AAV wie im Golden Master f01
        HttpResponse<String> t = get("/api/tarifversionen/FT2026-V01/typklassen?hsn=7656&tsn=AAV");
        assertEquals(200, t.statusCode(), t.body());
        assertTrue(t.body().startsWith("[{\"hsn\":\"7656\",\"tsn\":\"AAV\",\"kw\":373"), t.body());
        assertEquals("[]", get("/api/tarifversionen/FT2026-V01/typklassen?hsn=99999").body());
    }

    static final String F01 = """
            {"rolle":"vertrieb","benutzerId":"TEST01","stichtag":"2026-12-07",
             "bestaetigungen":{"rahmenpoliceAbweichungUebernehmen":%s,"plausibilitaetsHinweiseBestaetigen":true,
                               "volumenKontrolleBestaetigt":true},
             "anfrage":{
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
                {"anzahl":1,"segment":"361","leistung":200,"sbKH":0,"sbKT":500}]}}
            """;

    @Test
    void berechnungWieOriginal() throws Exception {
        HttpResponse<String> e = post("/api/tarifversionen/FT2026-V01/berechnungen", F01.formatted("true"));
        assertEquals(200, e.statusCode(), e.body());
        assertTrue(e.body().contains("\"status\":\"FERTIG\""), e.body());
        assertTrue(e.body().contains("\"gesamt\":20671.0"), e.body());
        assertEquals(4, e.body().split("\"beitragKH\"").length - 1, "nur die erfassten Fahrzeugzeilen");
    }

    @Test
    void volumenKontrolleOhneBestaetigung() throws Exception {
        HttpResponse<String> e = post("/api/tarifversionen/FT2026-V01/berechnungen",
                F01.formatted("true").replace("\"volumenKontrolleBestaetigt\":true", "\"volumenKontrolleBestaetigt\":false"));
        assertTrue(e.body().contains("\"status\":\"VOLUMENKONTROLLE\""), e.body());
        assertTrue(e.body().contains("\"segment\":\"Pkw\""), e.body());
    }

    @Test
    void unbekannteRolle() throws Exception {
        HttpResponse<String> e = post("/api/tarifversionen/FT2026-V01/berechnungen",
                F01.formatted("true").replace("\"vertrieb\"", "\"gast\""));
        assertEquals(400, e.statusCode());
    }
}

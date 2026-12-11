package de.flotte.tarif.kern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import de.flotte.tarif.kern.api.Befund;
import de.flotte.tarif.kern.api.Berechtigung;
import de.flotte.tarif.kern.api.Bestaetigungen;
import de.flotte.tarif.kern.api.Ergebnis;
import de.flotte.tarif.kern.api.Fahrzeugergebnis;
import de.flotte.tarif.kern.api.ZellEingabe;
import de.flotte.tarif.kern.daten.Tarifdaten;

/**
 * Golden-Master-Vergleich: Fuer jeden Fall unter {@code src/test/resources/golden} liegen die Eingaben
 * ({@code <fall>.json}) und das Ergebnis der Original-Makros ({@code <fall>.erwartet.json}, erzeugt mit
 * tools/golden/golden.py in LibreOffice). Verglichen wird auf den Cent genau.
 */
class GoldenMasterTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Tarifkern KERN = new Tarifkern(Tarifdaten.ausKlassenpfad("FT2026-V01"));
    private static final double CENT = 0.005;

    @TestFactory
    Stream<DynamicTest> faelle() throws IOException, URISyntaxException {
        Path dir = Path.of(GoldenMasterTest.class.getResource("/golden").toURI());
        List<Path> faelle;
        try (Stream<Path> s = Files.list(dir)) {
            faelle = s.filter(p -> p.toString().endsWith(".json") && !p.toString().endsWith(".erwartet.json"))
                    .sorted().toList();
        }
        return faelle.stream().map(p -> DynamicTest.dynamicTest(p.getFileName().toString(), () -> pruefe(p)));
    }

    static ZellEingabe eingabe(JsonNode fall) {
        Map<String, Object> gesamt = map(fall.path("gesamt"));
        List<List<Object>> flotte = new ArrayList<>();
        for (JsonNode z : fall.path("flotte")) {
            List<Object> zeile = new ArrayList<>();
            z.forEach(v -> zeile.add(wert(v)));
            flotte.add(zeile);
        }
        return new ZellEingabe(gesamt, flotte, map(fall.path("migration")), map(fall.path("tableau")),
                map(fall.path("tableaus")));
    }

    private static Map<String, Object> map(JsonNode n) {
        Map<String, Object> m = new LinkedHashMap<>();
        n.fields().forEachRemaining(e -> m.put(e.getKey(), wert(e.getValue())));
        return m;
    }

    private static Object wert(JsonNode v) {
        if (v == null || v.isNull()) {
            return null;
        }
        if (v.isNumber()) {
            return v.asDouble();
        }
        return v.asText();
    }

    private void pruefe(Path fallDatei) throws IOException {
        JsonNode fall = JSON.readTree(fallDatei.toFile());
        JsonNode erwartet;
        try (InputStream in = Files.newInputStream(
                Path.of(fallDatei.toString().replace(".json", ".erwartet.json")))) {
            erwartet = JSON.readTree(in);
        }
        String benutzer = fall.path("gesamt").path("B8").asText("TEST01");
        Berechtigung b = berechtigung(fall.path("berechtigung"), benutzer);
        LocalDate heute = LocalDate.of(1899, 12, 30).plusDays(fall.path("gesamt").path("B7").asLong(46363));
        Ergebnis e = KERN.berechne(eingabe(fall), b, Bestaetigungen.standard(), heute);

        List<String> abweichungen = new ArrayList<>();
        String ergebnisZeile = null;
        for (JsonNode l : erwartet.path("log")) {
            if (l.asText().startsWith("ERGEBNIS|")) {
                ergebnisZeile = l.asText();
            }
            if (l.asText().contains("FATAL")) {
                assertEquals("FATALER_FEHLER", e.status(), "Original endet mit fatalem Fehler");
                return;
            }
        }

        // Dialogtexte (MsgBox) in Reihenfolge
        List<String> msgErw = new ArrayList<>();
        boolean gesamtOk = false;
        boolean strukturGeprueft = false;
        boolean strukturOk = false;
        for (JsonNode l : erwartet.path("log")) {
            if (l.asText().startsWith("MSG: ")) {
                msgErw.add(norm(l.asText().substring(5)));
            }
            if (l.asText().equals("GESAMT_OK")) {
                gesamtOk = true;
            }
            if (l.asText().startsWith("startTableau")) {
                strukturGeprueft = true;
            }
            if (l.asText().equals("STRUKTUR_OK")) {
                strukturOk = true;
            }
        }
        List<String> msgIst = e.meldungen().stream().map(m -> norm(m.text())).toList();
        if (!msgErw.equals(msgIst)) {
            abweichungen.add("Meldungen:\n  erwartet " + msgErw + "\n  ist      " + msgIst);
        }
        if (!gesamtOk) {
            assertEquals("GESAMTFLOTTE_UNVOLLSTAENDIG", e.status(), "Pruefung Gesamt-Flotte schlaegt im Original fehl");
        }
        if (strukturGeprueft && !strukturOk) {
            assertEquals("BESTANDSSTRUKTUR_FEHLT", e.status(), "Pruefung Bestands-Struktur schlaegt im Original fehl");
        }

        // Fahrzeugzeilen A..V
        JsonNode fz = erwartet.path("flotte");
        for (int r = 0; r < fz.size(); r++) {
            Fahrzeugergebnis ist = r < e.fahrzeuge().size() ? e.fahrzeuge().get(r) : null;
            for (int s = 0; s < 22; s++) {
                Object w = ist == null ? null : s < 17 ? ist.eingabe().get(s)
                        : switch (s) {
                            case 17 -> ist.beitragKH();
                            case 18 -> ist.beitragKasko();
                            case 19 -> ist.schutzbrief();
                            case 20 -> ist.gesamt();
                            default -> ist.saison();
                        };
                vergleiche("Flotte " + Tarifkern.adresse(6 + r, s + 1), fz.path(r).path(s), w, abweichungen);
            }
        }

        if (ergebnisZeile == null) {
            // Original hat nicht bis zum Ende gerechnet: nur Status pruefen
            assertTrue(!"FERTIG".equals(e.status()), "Original endet vorzeitig, Port meldet FERTIG");
        } else {
            assertEquals("FERTIG", e.status(), () -> "Status; Meldungen: " + e.meldungen());
            String[] t = ergebnisZeile.split("\\|");
            Ergebnis.Summen su = e.summen();
            vergleiche("Summe KH", num(t[1]), su.kh(), abweichungen);
            vergleiche("Summe Kasko", num(t[2]), su.kasko(), abweichungen);
            vergleiche("Summe Schutzbrief", num(t[3]), su.schutzbrief(), abweichungen);
            vergleiche("Summe Gesamt", num(t[4]), su.gesamt(), abweichungen);
            vergleiche("Summe Saison", num(t[5]), su.saison(), abweichungen);
            if (Math.abs(num(t[6]) - e.istNachlass()) > 1e-9) {
                abweichungen.add("Istgroesse: erwartet " + t[6] + ", ist " + e.istNachlass());
            }
            if (Boolean.parseBoolean(t[7]) != e.rahmenpoliceKonform()) {
                abweichungen.add("Rahmenpolice: erwartet " + t[7]);
            }
            vergleiche("DSB KH", num(t[8]), e.spezifikationen().get(31), abweichungen);
            vergleiche("DSB KV", num(t[9]), e.spezifikationen().get(32), abweichungen);
            vergleiche("DSB KT", num(t[10]), e.spezifikationen().get(33), abweichungen);
            String stempelErw = t[11].replaceAll("(\\d{2})/(\\d{2})/(\\d{4})$", "$2.$1.$3");
            if (!stempelErw.equals(e.stempel())) {
                abweichungen.add("Stempel: erwartet '" + stempelErw + "', ist '" + e.stempel() + "'");
            }
            JsonNode cred = erwartet.path("cred");
            vergleicheGenau("Cred KH", cred.path("KH").asDouble(), e.credibility()[0], abweichungen);
            vergleicheGenau("Cred KV", cred.path("KV").asDouble(), e.credibility()[1], abweichungen);
            vergleicheGenau("Cred KT", cred.path("KT").asDouble(), e.credibility()[2], abweichungen);

            // Angebotstabelle ab Zeile 14, Spalten A..Q
            JsonNode an = erwartet.path("angebote");
            for (int r = 0; r < an.size() && r < e.angebote().size(); r++) {
                for (int s = 0; s < 17; s++) {
                    vergleiche("Angebote " + Tarifkern.adresse(14 + r, s + 1), an.path(r).path(s),
                            e.angebote().get(r).get(s), abweichungen);
                }
            }
        }
        // Zellfarben (Prüfbefunde): wo der Port eine Farbe setzt, muss sie dem Original entsprechen;
        // Warnfarben des Originals muessen im Port vorkommen.
        Map<String, String> istFarben = new LinkedHashMap<>();
        for (Befund bf : e.befunde()) {
            istFarben.put(bf.bereich() + "!" + bf.feld(), bf.farbe().name());
        }
        erwartet.path("farben").fields().forEachRemaining(blatt -> blatt.getValue().fields().forEachRemaining(z -> {
            if (z.getValue().isNull()) {
                return;
            }
            String wo = blatt.getKey() + "!" + z.getKey();
            String erw = z.getValue().asText();
            String ist = istFarben.get(wo);
            boolean warnung = !erw.equals("NORMAL") && !erw.equals("KEINE_EINGABE");
            if (ist != null ? !ist.equals(erw) : warnung) {
                abweichungen.add("Farbe " + wo + ": erwartet " + erw + ", ist " + ist);
            }
        }));
        if (!abweichungen.isEmpty()) {
            fail(abweichungen.size() + " Abweichungen:\n" + String.join("\n",
                    abweichungen.subList(0, Math.min(40, abweichungen.size()))));
        }
    }

    static Berechtigung berechtigung(JsonNode n, String benutzer) {
        if (n.isMissingNode()) {
            return Berechtigung.standard(benutzer);
        }
        return new Berechtigung(benutzer, n.path("underwriter").asBoolean(), n.path("underwriterEng").asBoolean(),
                n.path("erweiterteVersion").asBoolean(), n.path("supervisor").asBoolean(),
                n.path("aoBerechtigt").asBoolean());
    }

    private static String norm(String s) {
        return s == null ? "" : s.replaceAll("\\s+", " ").trim();
    }

    private static double num(String s) {
        return Double.parseDouble(s.trim());
    }

    private static void vergleiche(String wo, JsonNode erw, Object ist, List<String> abw) {
        Object e = wert(erw);
        vergleiche(wo, e, ist, abw);
    }

    private static void vergleiche(String wo, Object erw, Object ist, List<String> abw) {
        boolean erwLeer = erw == null || "".equals(erw);
        boolean istLeer = ist == null || "".equals(ist);
        if (erwLeer && istLeer) {
            return;
        }
        if (erw instanceof Double x && ist instanceof Double y) {
            if (Math.abs(x - y) > CENT) {
                abw.add(wo + ": erwartet " + x + ", ist " + y);
            }
            return;
        }
        if (erw != null && ist != null && erw.toString().equals(ist.toString())) {
            return;
        }
        abw.add(wo + ": erwartet " + erw + ", ist " + ist);
    }

    private static void vergleicheGenau(String wo, double erw, double ist, List<String> abw) {
        if (Math.abs(erw - ist) > 1e-9) {
            abw.add(wo + ": erwartet " + erw + ", ist " + ist);
        }
    }
}

package de.flotte.app.reporting;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import de.flotte.app.plattform.Audit;
import de.flotte.app.sanierung.Aktionstyp;
import de.flotte.app.stammdaten.Vermittler;
import de.flotte.app.stammdaten.VermittlerRepository;
import de.flotte.app.stammdaten.Vertriebsweg;

/**
 * Dashboards mit rollenbasierter Sicht (Idee 10). Jede Ansicht laesst sich als Excel herunterladen; jede Zahl
 * fuehrt per {@code /vorgaenge} zu den Anfragen bzw. Massnahmen dahinter. Die Sicht bestimmt immer der Server
 * ({@link SichtDienst}); Filter koennen sie nur weiter einschraenken.
 */
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    /** Parameter, die Filter oder Sicht sind; alle anderen bilden die Auswahl fuer den Drilldown. */
    private static final Set<String> FILTER = Set.of("jahr", "rdvd", "weg", "aktion", "ansichtAls", "titel", "_");

    private final SichtDienst sichten;
    private final AnbahnungAuswertung anbahnung;
    private final SanierungAuswertung sanierung;
    private final ExcelBerichte excel;
    private final VermittlerRepository vermittler;
    private final Audit audit;

    public DashboardController(SichtDienst sichten, AnbahnungAuswertung anbahnung, SanierungAuswertung sanierung,
                               ExcelBerichte excel, VermittlerRepository vermittler, Audit audit) {
        this.sichten = sichten;
        this.anbahnung = anbahnung;
        this.sanierung = sanierung;
        this.excel = excel;
        this.vermittler = vermittler;
        this.audit = audit;
    }

    public record Option(String wert, String text) {
    }

    /** @param ansichtAls Auswahl „Ansicht testen als“ (nur interne Benutzer, sonst leer) */
    public record SichtInfo(Sicht sicht, Map<String, List<String>> anbahnung, Map<String, List<String>> sanierung,
                            List<Option> ansichtAls, int standardJahrAnbahnung, int standardJahrSanierung) {
    }

    static String agenturText(Vermittler v) {
        return "Agentur " + v.getName() + " (" + v.getVermittlerNr() + ")";
    }

    @GetMapping("/sicht")
    public SichtInfo sicht(@RequestParam(required = false) String ansichtAls) {
        Sicht s = sichten.ermitteln(ansichtAls);
        boolean intern = sichten.ermitteln(null).zentrale();
        List<Option> optionen = new java.util.ArrayList<>();
        if (intern) {
            // Agenturen (rund 130.000) stehen nicht in der Liste, sondern werden ueber das Suchfeld gewaehlt
            // (/api/stammdaten/vermittler/auswahl); nur die gewaehlte kommt als Eintrag dazu.
            optionen.add(new Option("", "Gesamtsicht (Zentrale)"));
            for (String o : vermittler.organisationseinheiten()) {
                optionen.add(new Option("orga:" + o, "Führungskraft " + o));
            }
            if (ansichtAls != null && ansichtAls.startsWith("agentur:")) {
                try {
                    vermittler.findById(Long.parseLong(ansichtAls.substring("agentur:".length()))).ifPresent(v ->
                            optionen.add(new Option(ansichtAls, agenturText(v))));
                } catch (NumberFormatException e) {
                    // ungueltige Auswahl: Sicht oben hat bereits abgelehnt oder Gesamtsicht geliefert
                }
            }
        }
        var fa = anbahnung.filterwerte(s);
        var fs = s.sanierung() ? sanierung.filterwerte(s) : Map.<String, List<String>>of();
        int jahr = LocalDate.now().getYear();
        return new SichtInfo(s, fa, fs, optionen,
                fa.get("jahre").isEmpty() || fa.get("jahre").contains(String.valueOf(jahr)) ? jahr
                        : Integer.parseInt(fa.get("jahre").get(0)),
                fs.getOrDefault("jahre", List.of()).isEmpty() || fs.get("jahre").contains(String.valueOf(jahr)) ? jahr
                        : Integer.parseInt(fs.get("jahre").get(0)));
    }

    // ------------------------------------------------------------------ Antragsstrecke

    public record AnbahnungAntwort(Sicht sicht, AnbahnungAuswertung.Bericht bericht) {
    }

    @GetMapping("/anbahnung")
    public AnbahnungAntwort anbahnung(@RequestParam Map<String, String> p) {
        Sicht s = sichten.ermitteln(p.get("ansichtAls"));
        return new AnbahnungAntwort(s, anbahnung.bericht(s, anbahnungFilter(p), LocalDate.now()));
    }

    @GetMapping("/anbahnung/vorgaenge")
    public List<AnbahnungAuswertung.Vorgang> anbahnungVorgaenge(@RequestParam Map<String, String> p) {
        Sicht s = sichten.ermitteln(p.get("ansichtAls"));
        return anbahnung.vorgaenge(s, anbahnungFilter(p), auswahl(p), LocalDate.now());
    }

    @GetMapping("/anbahnung/excel")
    public ResponseEntity<byte[]> anbahnungExcel(@RequestParam Map<String, String> p) {
        Sicht s = sichten.ermitteln(p.get("ansichtAls"));
        var f = anbahnungFilter(p);
        var b = anbahnung.bericht(s, f, LocalDate.now());
        var faelle = anbahnung.faelle(s, f).stream().filter(f::imZeitraum)
                .sorted(Comparator.comparing(AnbahnungAuswertung.Fall::eingang,
                        Comparator.nullsLast(Comparator.naturalOrder()))).toList();
        protokoll("ANBAHNUNG", s);
        return datei(excel.anbahnung(b, faelle, s, filterText(p, s)), "Auswertung_Anbahnung");
    }

    @GetMapping("/anbahnung/vorgaenge/excel")
    public ResponseEntity<byte[]> anbahnungVorgaengeExcel(@RequestParam Map<String, String> p) {
        Sicht s = sichten.ermitteln(p.get("ansichtAls"));
        var l = anbahnung.vorgaenge(s, anbahnungFilter(p), auswahl(p), LocalDate.now());
        protokoll("ANBAHNUNG_LISTE", s);
        return datei(excel.anbahnungListe(l, s, p.getOrDefault("titel", "Anfragen"), filterText(p, s)),
                "Anfragen");
    }

    // ------------------------------------------------------------------ Sanierung

    public record SanierungAntwort(Sicht sicht, SanierungAuswertung.Bericht bericht) {
    }

    @GetMapping("/sanierung")
    public SanierungAntwort sanierung(@RequestParam Map<String, String> p) {
        Sicht s = sanierungSicht(p);
        return new SanierungAntwort(s, sanierung.bericht(s, sanierungFilter(p), LocalDate.now()));
    }

    @GetMapping("/sanierung/vorgaenge")
    public List<SanierungAuswertung.Vorgang> sanierungVorgaenge(@RequestParam Map<String, String> p) {
        Sicht s = sanierungSicht(p);
        return sanierung.vorgaenge(s, sanierungFilter(p), auswahl(p), LocalDate.now());
    }

    @GetMapping("/sanierung/excel")
    public ResponseEntity<byte[]> sanierungExcel(@RequestParam Map<String, String> p) {
        Sicht s = sanierungSicht(p);
        var f = sanierungFilter(p);
        var b = sanierung.bericht(s, f, LocalDate.now());
        var alle = sanierung.vorgaenge(s, f, Map.of(), LocalDate.now());
        protokoll("SANIERUNG", s);
        return datei(excel.sanierung(b, alle, s, filterText(p, s)), "Reporting_Sanierung_iBAP");
    }

    @GetMapping("/sanierung/vorgaenge/excel")
    public ResponseEntity<byte[]> sanierungVorgaengeExcel(@RequestParam Map<String, String> p) {
        Sicht s = sanierungSicht(p);
        var l = sanierung.vorgaenge(s, sanierungFilter(p), auswahl(p), LocalDate.now());
        protokoll("SANIERUNG_LISTE", s);
        return datei(excel.sanierungListe(l, s, p.getOrDefault("titel", "Maßnahmen"), filterText(p, s)),
                "Massnahmen");
    }

    // ------------------------------------------------------------------ Hilfen

    private Sicht sanierungSicht(Map<String, String> p) {
        Sicht s = sichten.ermitteln(p.get("ansichtAls"));
        if (!s.sanierung()) {
            throw new AccessDeniedException("Für die Kennzahlen der Sanierung fehlt die Berechtigung.");
        }
        return s;
    }

    static int jahr(Map<String, String> p) {
        String j = p.get("jahr");
        if (j == null || j.isBlank()) {
            return LocalDate.now().getYear();
        }
        try {
            return Integer.parseInt(j.trim());
        } catch (NumberFormatException e) {
            throw new de.flotte.app.plattform.Fehler.Unzulaessig("Ungültiges Jahr: " + j);
        }
    }

    private static Vertriebsweg weg(Map<String, String> p) {
        String w = p.get("weg");
        if (w == null || w.isBlank()) {
            return null;
        }
        try {
            return Vertriebsweg.valueOf(w);
        } catch (IllegalArgumentException e) {
            throw new de.flotte.app.plattform.Fehler.Unzulaessig("Unbekannter Vertriebsweg: " + w);
        }
    }

    private static String leer(String s) {
        return s == null || s.isBlank() ? null : s;
    }

    static AnbahnungAuswertung.Filter anbahnungFilter(Map<String, String> p) {
        return new AnbahnungAuswertung.Filter(jahr(p), leer(p.get("rdvd")), weg(p));
    }

    static SanierungAuswertung.Filter sanierungFilter(Map<String, String> p) {
        return new SanierungAuswertung.Filter(jahr(p), leer(p.get("rdvd")), weg(p), aktion(p));
    }

    private static Aktionstyp aktion(Map<String, String> p) {
        String a = leer(p.get("aktion"));
        try {
            return a == null ? null : Aktionstyp.valueOf(a);
        } catch (IllegalArgumentException e) {
            throw new de.flotte.app.plattform.Fehler.Unzulaessig("Unbekannte Aktion: " + a);
        }
    }

    static Map<String, String> auswahl(Map<String, String> p) {
        Map<String, String> a = new HashMap<>();
        p.forEach((k, v) -> {
            if (!FILTER.contains(k) && v != null && !v.isBlank()) {
                a.put(k, v);
            }
        });
        return a;
    }

    private static String filterText(Map<String, String> p, Sicht s) {
        Map<String, String> f = new LinkedHashMap<>();
        String j = p.get("jahr");
        f.put("Jahr", j == null || j.isBlank() ? String.valueOf(LocalDate.now().getYear()) : "0".equals(j) ? "alle" : j);
        f.put("RD/VD", p.get("rdvd"));
        Vertriebsweg w = weg(p);
        f.put("Vertriebsweg", w == null ? null : w.bezeichnung());
        Aktionstyp a = aktion(p);
        f.put("Aktion", a == null ? null : a.bezeichnung());
        f.put("Sicht", s.bezeichnung());
        return ExcelBerichte.text(f);
    }

    private void protokoll(String was, Sicht s) {
        audit.ereignis("DASHBOARD", 0L, "EXPORT", was + " · " + s.bezeichnung());
    }

    private static ResponseEntity<byte[]> datei(byte[] inhalt, String name) {
        String dateiname = name + "_" + java.time.LocalDateTime.now()
                .format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".xlsx";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(dateiname, java.nio.charset.StandardCharsets.UTF_8)
                                .build().toString())
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(inhalt);
    }
}

package de.flotte.app.reporting;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.flotte.app.angebot.Anfrage;
import de.flotte.app.angebot.AnfrageRepository;
import de.flotte.app.angebot.AnfrageStatus;
import de.flotte.app.angebot.Ergebnisgrund;
import de.flotte.app.angebot.StatusEintrag;
import de.flotte.app.angebot.StatusEintragRepository;
import de.flotte.app.reporting.Merkmale.Beginn;
import de.flotte.app.reporting.Merkmale.Segment;
import de.flotte.app.stammdaten.Vermittler;
import de.flotte.app.stammdaten.Vertriebsweg;

/**
 * Kennzahlen der Antragsstrecke (Anbahnung). Grundlage ist {@code modAuswertung.GetKennzahlen} der AnbahnungsDB
 * (REP-01): Anzahl und Summe der Angebotspreise je Status, Segment (Neugeschaeft/Umstellung, ANB-10) und Beginn
 * (unterjaehrig/Jahresbeginn). Neu dazu: Trefferquote, Durchlaufzeit, offene Anfragen mit Faelligkeit und die
 * Gewinn- und Verlustanalyse (Idee 5).
 */
@Service
public class AnbahnungAuswertung {

    private final AnfrageRepository anfragen;
    private final StatusEintragRepository historie;

    public AnbahnungAuswertung(AnfrageRepository anfragen, StatusEintragRepository historie) {
        this.anfragen = anfragen;
        this.historie = historie;
    }

    // ------------------------------------------------------------------ Eingabe und Ausgabe

    /** Filter der Ansicht. {@code jahr} = Jahr des Anfrageeingangs, 0 = alle Jahre. */
    public record Filter(int jahr, String organisation, Vertriebsweg vertriebsweg) {
        boolean imZeitraum(Fall f) {
            return jahr == 0 || (f.eingang() != null && f.eingang().getYear() == jahr);
        }
    }

    /** Ein Wert mit der Auswahl, die beim Anklicken die zugehoerigen Anfragen zeigt. */
    public record Zelle(long anzahl, BigDecimal summe, Map<String, String> auswahl) {
    }

    /** @param betrag zweiter Wert in Euro (z. B. Volumen); fuer Agenturen ohne Freigabe leer */
    public record Kachel(String schluessel, String titel, BigDecimal wert, String einheit, BigDecimal betrag,
                         String unterzeile, Map<String, String> auswahl) {
    }

    public record Spalte(String segment, String segmentText, String beginn, String beginnText) {
    }

    public record MatrixZeile(String titel, boolean summe, boolean davon, List<Zelle> zellen) {
    }

    /** REP-01 im Layout von modAuswertung: Zeilen nach Status, Spalten Segment × Beginn. */
    public record Matrix(List<Spalte> spalten, List<MatrixZeile> zeilen, Zelle ohneZuordnung) {
    }

    public record GvZeile(String merkmal, long entschieden, long gewonnen, long verloren, long keineRueckmeldung,
                          BigDecimal trefferquote, BigDecimal volumenGewonnen, BigDecimal volumenVerloren,
                          Map<String, String> auswahlGewonnen, Map<String, String> auswahlVerloren) {
    }

    public record Dimension(String schluessel, String titel, List<GvZeile> zeilen) {
    }

    public record GrundZeile(String grund, String seite, long anzahl, BigDecimal volumen, Map<String, String> auswahl) {
    }

    public record Monat(String monat, long eingegangen, long abgegeben, long angenommen, long verloren) {
    }

    public record Vorgang(Long id, String rahmenpolice, String flottenname, String vermittler, String organisation,
                          String vertriebsweg, String status, String statusName, String amZug, LocalDate eingang,
                          LocalDate beginn, BigDecimal angebotspreis, String segment, String beginnklasse,
                          String branche, Integer fahrzeuge, String grund, Long wartetTage, Long tageBisBeginn,
                          String naechsterSchritt, LocalDate abgegebenAm, LocalDate ergebnisAm,
                          String faelligkeit) {
    }

    public record Bericht(Filter filter, List<Kachel> kacheln, Matrix matrix, List<Vorgang> faellig,
                          List<Dimension> gewinnVerlust, List<GrundZeile> gruende, List<Monat> verlauf,
                          long anzahlImZeitraum) {
    }

    // ------------------------------------------------------------------ Datengrundlage

    /** Eine Anfrage mit allen abgeleiteten Merkmalen (entspricht qryAuswertungBasis / qryExportListe). */
    record Fall(Anfrage a, Vermittler v, Segment segment, Beginn beginn, LocalDate eingang, LocalDate abgegebenAm,
                LocalDate ergebnisAm, LocalDateTime statusSeit, Merkmale.Band preisband, Merkmale.Band groesse,
                Map<AnfrageStatus, LocalDateTime> erstmals, Map<AnfrageStatus, String> erstmalsVon) {
        AnfrageStatus status() { return a.getStatus(); }

        BigDecimal preis() { return a.getAngebotspreis(); }

        boolean offen() { return !status().abschliessend(); }

        boolean warAbgegeben() { return abgegebenAm != null || status().rueckmeldung(); }
    }

    @Transactional(readOnly = true)
    public List<Fall> faelle(Sicht sicht, Filter filter) {
        List<Anfrage> alle = anfragen.findAll().stream()
                .filter(a -> sicht.umfasst(a.getVermittler()))
                .filter(a -> filter.organisation() == null
                        || filter.organisation().equals(Merkmale.organisation(a.getVermittler())))
                .filter(a -> filter.vertriebsweg() == null
                        || filter.vertriebsweg() == Merkmale.vertriebswegWert(a.getVermittler()))
                .toList();
        Set<Long> ids = alle.stream().map(Anfrage::getId).collect(Collectors.toSet());
        Map<Long, List<StatusEintrag>> verlauf = historie.findAll().stream()
                .filter(h -> ids.contains(h.getAnfrageId()))
                .sorted(Comparator.comparing(StatusEintrag::getId))
                .collect(Collectors.groupingBy(StatusEintrag::getAnfrageId));
        List<Fall> faelle = new ArrayList<>();
        for (Anfrage a : alle) {
            List<StatusEintrag> h = verlauf.getOrDefault(a.getId(), List.of());
            Map<AnfrageStatus, LocalDateTime> erstmals = new HashMap<>();
            Map<AnfrageStatus, String> von = new HashMap<>();
            for (StatusEintrag e : h) {
                if (!erstmals.containsKey(e.getStatus())) {
                    erstmals.put(e.getStatus(), e.getZeitpunkt());
                    von.put(e.getStatus(), e.getBenutzer());
                }
            }
            LocalDateTime abgabe = erstmals.get(AnfrageStatus.ANGEBOT_ABGEGEBEN);
            LocalDateTime ergebnis = a.getStatus() == AnfrageStatus.ANGENOMMEN
                    || a.getStatus() == AnfrageStatus.NICHT_ANGENOMMEN ? erstmals.get(a.getStatus()) : null;
            LocalDateTime seit = h.isEmpty() ? a.getGeaendertAm() : h.get(h.size() - 1).getZeitpunkt();
            faelle.add(new Fall(a, a.getVermittler(), Merkmale.segment(a.getVorversicherer()),
                    Merkmale.beginn(a.getVersicherungsbeginn()), a.getEingangsdatum(),
                    abgabe == null ? null : abgabe.toLocalDate(), ergebnis == null ? null : ergebnis.toLocalDate(),
                    seit, Merkmale.band(Merkmale.PREISBAENDER, a.getAngebotspreis()),
                    Merkmale.band(Merkmale.GROESSEN, a.getAnzahlFlottenrisiken() == null ? null
                            : BigDecimal.valueOf(a.getAnzahlFlottenrisiken())), erstmals, von));
        }
        return faelle;
    }

    // ------------------------------------------------------------------ Bericht

    private static final List<AnfrageStatus> REP01_STATUS = Arrays.stream(AnfrageStatus.values())
            .filter(s -> s.code() >= 1 && s.code() <= 7).toList();

    @Transactional(readOnly = true)
    public Bericht bericht(Sicht sicht, Filter filter, LocalDate heute) {
        List<Fall> alle = faelle(sicht, filter);
        List<Fall> zeitraum = alle.stream().filter(filter::imZeitraum).toList();
        Bericht b = new Bericht(filter, kacheln(zeitraum, alle, heute), matrix(zeitraum), faellig(alle, heute),
                gewinnVerlust(zeitraum), gruende(zeitraum), verlauf(zeitraum, filter), zeitraum.size());
        return Maskierung.anbahnung(b, sicht);
    }

    private List<Kachel> kacheln(List<Fall> z, List<Fall> alle, LocalDate heute) {
        List<Kachel> k = new ArrayList<>();
        k.add(new Kachel("eingang", "Anfragen eingegangen", BigDecimal.valueOf(z.size()), "anzahl", null,
                "im gewählten Zeitraum", Map.of()));
        List<Fall> offen = alle.stream().filter(Fall::offen).toList();
        long ueberfaellig = offen.stream().filter(f -> faelligkeit(f, heute).equals("ueberfaellig")).count();
        k.add(new Kachel("offen", "Offene Anfragen", BigDecimal.valueOf(offen.size()), "anzahl", null,
                ueberfaellig == 0 ? "keine überfällig" : ueberfaellig + " überfällig", Map.of("offen", "ja")));
        List<Fall> abgegeben = z.stream().filter(Fall::warAbgegeben).toList();
        k.add(new Kachel("abgegeben", "Angebote abgegeben", BigDecimal.valueOf(abgegeben.size()), "anzahl",
                summe(abgegeben), "Summe der Angebotspreise", Map.of("abgegeben", "ja")));
        List<Fall> gewonnen = z.stream().filter(f -> f.status() == AnfrageStatus.ANGENOMMEN).toList();
        long verloren = z.stream().filter(f -> f.status() == AnfrageStatus.NICHT_ANGENOMMEN).count();
        k.add(new Kachel("gewonnen", "Angenommen", BigDecimal.valueOf(gewonnen.size()), "anzahl",
                summe(gewonnen), "angenommenes Volumen", Map.of("ergebnis", "gewonnen")));
        k.add(new Kachel("quote", "Trefferquote", Merkmale.quote(gewonnen.size(), gewonnen.size() + verloren),
                "prozent", null, "angenommen von " + (gewonnen.size() + verloren) + " beantworteten Angeboten",
                Map.of("ergebnis", "entschieden")));
        List<Long> tage = z.stream().filter(f -> f.abgegebenAm() != null && f.eingang() != null)
                .map(f -> Math.max(0, ChronoUnit.DAYS.between(f.eingang(), f.abgegebenAm()))).toList();
        k.add(new Kachel("durchlauf", "Durchlaufzeit bis Angebot", Merkmale.median(tage), "tage", null,
                "Median vom Eingang bis zur ersten Abgabe (" + tage.size() + " Anfragen)", Map.of("abgegeben", "ja")));
        return k;
    }

    private static BigDecimal summe(List<Fall> f) {
        return f.stream().map(Fall::preis).filter(java.util.Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private Matrix matrix(List<Fall> z) {
        List<Spalte> spalten = new ArrayList<>();
        for (Segment s : List.of(Segment.NEU, Segment.UMSTELLUNG)) {
            for (Beginn b : List.of(Beginn.UNTERJAEHRIG, Beginn.JAHRESBEGINN)) {
                spalten.add(new Spalte(s.name(), s.bezeichnung(), b.name(), b.bezeichnung()));
            }
            spalten.add(new Spalte(s.name(), s.bezeichnung(), null, "Gesamt"));
        }
        record Zeilendef(String titel, boolean summe, boolean davon, Set<AnfrageStatus> status) {
        }
        List<Zeilendef> defs = List.of(
                new Zeilendef("Eingegangene Anfragen gesamt", true, false, EnumSet.copyOf(REP01_STATUS)),
                new Zeilendef("Fehlende Daten angefordert / keine Rückmeldung", false, false,
                        EnumSet.of(AnfrageStatus.DATEN_ANGEFORDERT, AnfrageStatus.KEINE_RUECKMELDUNG)),
                new Zeilendef("Abgabe Angebot abgelehnt", false, false, EnumSet.of(AnfrageStatus.ABGABE_ABGELEHNT)),
                new Zeilendef("Angebot abgegeben (ohne Rücklauf)", false, false,
                        EnumSet.of(AnfrageStatus.ANGEBOT_ABGEGEBEN)),
                new Zeilendef("Abgegebene Angebote mit Rücklauf", true, false,
                        EnumSet.of(AnfrageStatus.ANGENOMMEN, AnfrageStatus.NICHT_ANGENOMMEN)),
                new Zeilendef("davon Angebot angenommen", false, true, EnumSet.of(AnfrageStatus.ANGENOMMEN)),
                new Zeilendef("davon Angebot nicht angenommen", false, true,
                        EnumSet.of(AnfrageStatus.NICHT_ANGENOMMEN)));
        List<MatrixZeile> zeilen = new ArrayList<>();
        for (Zeilendef d : defs) {
            List<Zelle> zellen = new ArrayList<>();
            for (Spalte sp : spalten) {
                Map<String, String> auswahl = new LinkedHashMap<>();
                auswahl.put("status", d.status().stream().map(Enum::name).sorted().collect(Collectors.joining(",")));
                auswahl.put("segment", sp.segment());
                auswahl.put("beginn", sp.beginn() == null ? "ZUGEORDNET" : sp.beginn());
                zellen.add(zelle(z, auswahl));
            }
            zeilen.add(new MatrixZeile(d.titel(), d.summe(), d.davon(), zellen));
        }
        // Access zaehlt Anfragen ohne Segment oder ohne Beginn nicht mit; hier werden sie sichtbar ausgewiesen.
        Zelle ohne = zelle(z, Map.of("status",
                REP01_STATUS.stream().map(Enum::name).sorted().collect(Collectors.joining(",")),
                "ohneZuordnung", "ja"));
        return new Matrix(spalten, zeilen, ohne);
    }

    private Zelle zelle(List<Fall> z, Map<String, String> auswahl) {
        Predicate<Fall> p = auswahl(auswahl, LocalDate.now());
        List<Fall> treffer = z.stream().filter(p).toList();
        return new Zelle(treffer.size(), summe(treffer), auswahl);
    }

    /**
     * Ueberfaellig: Beginn erreicht und noch kein Angebot; vorbei: Beginn erreicht, Angebot liegt beim Kunden;
     * bald: Beginn in den naechsten 30 Tagen.
     */
    static String faelligkeit(Fall f, LocalDate heute) {
        if (!f.offen()) {
            return "";
        }
        LocalDate b = f.a().getVersicherungsbeginn();
        if (b == null) {
            return "ohne";
        }
        if (!b.isAfter(heute)) {
            return f.status().vorAbgabe() ? "ueberfaellig" : "vorbei";
        }
        return ChronoUnit.DAYS.between(heute, b) <= 30 ? "bald" : "spaeter";
    }

    private List<Vorgang> faellig(List<Fall> alle, LocalDate heute) {
        return alle.stream().filter(Fall::offen)
                .sorted(Comparator.comparing((Fall f) -> f.a().getVersicherungsbeginn(),
                        Comparator.nullsLast(Comparator.naturalOrder())).thenComparing(f -> f.a().getId()))
                .map(f -> vorgang(f, heute)).toList();
    }

    private List<Dimension> gewinnVerlust(List<Fall> z) {
        List<Fall> relevant = z.stream().filter(Fall::warAbgegeben).toList();
        List<Dimension> d = new ArrayList<>();
        d.add(dimension("segment", "Segment", relevant, f -> f.segment().name(),
                Arrays.stream(Segment.values()).collect(Collectors.toMap(Enum::name, Segment::bezeichnung,
                        (a, b) -> a, LinkedHashMap::new))));
        d.add(dimension("weg", "Vertriebsweg", relevant,
                f -> f.v() == null || f.v().getVertriebsweg() == null ? "OHNE" : f.v().getVertriebsweg().name(),
                vertriebswege()));
        d.add(dimension("preis", "Angebotspreis", relevant,
                f -> f.preisband() == null ? "OHNE" : f.preisband().schluessel(), baender(Merkmale.PREISBAENDER)));
        d.add(dimension("groesse", "Flottengröße", relevant,
                f -> f.groesse() == null ? "OHNE" : f.groesse().schluessel(), baender(Merkmale.GROESSEN)));
        d.add(dimension("beginn", "Versicherungsbeginn", relevant, f -> f.beginn().name(),
                Arrays.stream(Beginn.values()).collect(Collectors.toMap(Enum::name, Beginn::bezeichnung,
                        (a, b) -> a, LinkedHashMap::new))));
        Map<String, String> branchen = new TreeMap<>();
        relevant.forEach(f -> branchen.put(branche(f), branche(f)));
        d.add(dimension("branche", "Branche", relevant, AnbahnungAuswertung::branche, branchen));
        return d;
    }

    private static String branche(Fall f) {
        return f.a().getBranche() == null || f.a().getBranche().isBlank() ? "ohne Branche" : f.a().getBranche();
    }

    private static Map<String, String> vertriebswege() {
        Map<String, String> m = new LinkedHashMap<>();
        for (Vertriebsweg w : Vertriebsweg.values()) {
            m.put(w.name(), w.bezeichnung());
        }
        m.put("OHNE", "ohne Vermittler");
        return m;
    }

    private static Map<String, String> baender(List<Merkmale.Band> b) {
        Map<String, String> m = new LinkedHashMap<>();
        b.forEach(x -> m.put(x.schluessel(), x.bezeichnung()));
        m.put("OHNE", "ohne Angabe");
        return m;
    }

    private Dimension dimension(String schluessel, String titel, List<Fall> faelle, Function<Fall, String> merkmal,
                                Map<String, String> texte) {
        Map<String, List<Fall>> gruppen = faelle.stream().collect(Collectors.groupingBy(merkmal));
        List<GvZeile> zeilen = new ArrayList<>();
        for (var e : texte.entrySet()) {
            List<Fall> g = gruppen.getOrDefault(e.getKey(), List.of());
            if (g.isEmpty()) {
                continue;
            }
            List<Fall> gew = g.stream().filter(f -> f.status() == AnfrageStatus.ANGENOMMEN).toList();
            List<Fall> verl = g.stream().filter(f -> f.status() == AnfrageStatus.NICHT_ANGENOMMEN).toList();
            long keine = g.stream().filter(f -> f.status() == AnfrageStatus.KEINE_RUECKMELDUNG).count();
            String dim = schluessel + ":" + e.getKey();
            zeilen.add(new GvZeile(e.getValue(), gew.size() + verl.size(), gew.size(), verl.size(), keine,
                    Merkmale.quote(gew.size(), gew.size() + verl.size()), summe(gew), summe(verl),
                    Map.of("dim", dim, "ergebnis", "gewonnen"), Map.of("dim", dim, "ergebnis", "verloren")));
        }
        return new Dimension(schluessel, titel, zeilen);
    }

    private List<GrundZeile> gruende(List<Fall> z) {
        List<GrundZeile> l = new ArrayList<>();
        for (AnfrageStatus s : List.of(AnfrageStatus.NICHT_ANGENOMMEN, AnfrageStatus.ABGABE_ABGELEHNT)) {
            List<Fall> betroffen = z.stream().filter(f -> f.status() == s).toList();
            String seite = s == AnfrageStatus.NICHT_ANGENOMMEN ? "Vom Kunden abgelehnt" : "Von uns abgelehnt";
            for (Ergebnisgrund g : Ergebnisgrund.fuer(s)) {
                List<Fall> t = betroffen.stream().filter(f -> f.a().getErgebnisGrund() == g).toList();
                if (!t.isEmpty()) {
                    l.add(new GrundZeile(g.bezeichnung(), seite, t.size(), summe(t),
                            Map.of("status", s.name(), "grund", g.name())));
                }
            }
            List<Fall> ohne = betroffen.stream().filter(f -> f.a().getErgebnisGrund() == null).toList();
            if (!ohne.isEmpty()) {
                l.add(new GrundZeile("ohne Angabe", seite, ohne.size(), summe(ohne),
                        Map.of("status", s.name(), "grund", "OHNE")));
            }
        }
        return l;
    }

    private List<Monat> verlauf(List<Fall> z, Filter filter) {
        Map<YearMonth, long[]> m = new TreeMap<>();
        if (filter.jahr() > 0) {
            for (int i = 1; i <= 12; i++) {
                m.put(YearMonth.of(filter.jahr(), i), new long[4]);
            }
        }
        for (Fall f : z) {
            if (f.eingang() != null) {
                m.computeIfAbsent(YearMonth.from(f.eingang()), k -> new long[4])[0]++;
            }
            if (f.abgegebenAm() != null) {
                m.computeIfAbsent(YearMonth.from(f.abgegebenAm()), k -> new long[4])[1]++;
            }
            if (f.ergebnisAm() != null) {
                m.computeIfAbsent(YearMonth.from(f.ergebnisAm()), k -> new long[4])
                        [f.status() == AnfrageStatus.ANGENOMMEN ? 2 : 3]++;
            }
        }
        if (filter.jahr() > 0) {
            m.keySet().removeIf(k -> k.getYear() != filter.jahr());
        }
        return m.entrySet().stream()
                .map(e -> new Monat(e.getKey().toString(), e.getValue()[0], e.getValue()[1], e.getValue()[2],
                        e.getValue()[3])).toList();
    }

    // ------------------------------------------------------------------ Drilldown

    /** Anfragen hinter einer Zahl. Die Auswahl kommt aus dem Bericht ({@code auswahl} einer Zelle oder Kachel). */
    @Transactional(readOnly = true)
    public List<Vorgang> vorgaenge(Sicht sicht, Filter filter, Map<String, String> auswahl, LocalDate heute) {
        boolean alleJahre = "ja".equals(auswahl.get("offen"));
        Predicate<Fall> p = auswahl(auswahl, heute);
        return Maskierung.vorgaenge(faelle(sicht, filter).stream()
                .filter(f -> alleJahre || filter.imZeitraum(f))
                .filter(p)
                .sorted(Comparator.comparing(Fall::eingang, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(f -> vorgang(f, heute)).toList(), sicht);
    }

    static Predicate<Fall> auswahl(Map<String, String> a, LocalDate heute) {
        Predicate<Fall> p = f -> true;
        String status = a.get("status");
        if (status != null && !status.isBlank()) {
            Set<String> s = Set.of(status.split(","));
            p = p.and(f -> s.contains(f.status().name()));
        }
        if (a.get("segment") != null) {
            p = p.and(f -> f.segment().name().equals(a.get("segment")));
        }
        String beginn = a.get("beginn");
        if (beginn != null) {
            p = p.and("ZUGEORDNET".equals(beginn) ? f -> f.beginn() != Beginn.OFFEN : f -> f.beginn().name().equals(beginn));
        }
        if ("ja".equals(a.get("ohneZuordnung"))) {
            p = p.and(f -> f.segment() == Segment.OFFEN || f.beginn() == Beginn.OFFEN);
        }
        if ("ja".equals(a.get("offen"))) {
            p = p.and(Fall::offen);
        }
        if ("ja".equals(a.get("abgegeben"))) {
            p = p.and(Fall::warAbgegeben);
        }
        String faellig = a.get("faellig");
        if (faellig != null) {
            p = p.and(f -> faellig.equals(faelligkeit(f, heute)));
        }
        String ergebnis = a.get("ergebnis");
        if ("gewonnen".equals(ergebnis)) {
            p = p.and(f -> f.status() == AnfrageStatus.ANGENOMMEN);
        } else if ("verloren".equals(ergebnis)) {
            p = p.and(f -> f.status() == AnfrageStatus.NICHT_ANGENOMMEN);
        } else if ("entschieden".equals(ergebnis)) {
            p = p.and(f -> f.status() == AnfrageStatus.ANGENOMMEN || f.status() == AnfrageStatus.NICHT_ANGENOMMEN);
        }
        String grund = a.get("grund");
        if (grund != null) {
            p = p.and(f -> "OHNE".equals(grund) ? f.a().getErgebnisGrund() == null
                    : f.a().getErgebnisGrund() != null && f.a().getErgebnisGrund().name().equals(grund));
        }
        String dim = a.get("dim");
        if (dim != null && dim.contains(":")) {
            String art = dim.substring(0, dim.indexOf(':'));
            String wert = dim.substring(dim.indexOf(':') + 1);
            p = p.and(Fall::warAbgegeben).and(f -> wert.equals(switch (art) {
                case "segment" -> f.segment().name();
                case "weg" -> f.v() == null || f.v().getVertriebsweg() == null ? "OHNE" : f.v().getVertriebsweg().name();
                case "preis" -> f.preisband() == null ? "OHNE" : f.preisband().schluessel();
                case "groesse" -> f.groesse() == null ? "OHNE" : f.groesse().schluessel();
                case "beginn" -> f.beginn().name();
                case "branche" -> branche(f);
                default -> "";
            }));
        }
        String monat = a.get("monat");
        if (monat != null) {
            String art = a.getOrDefault("monatArt", "eingang");
            p = p.and(f -> {
                LocalDate d = switch (art) {
                    case "abgabe" -> f.abgegebenAm();
                    case "ergebnis" -> f.ergebnisAm();
                    default -> f.eingang();
                };
                return d != null && YearMonth.from(d).toString().equals(monat);
            });
        }
        return p;
    }

    static Vorgang vorgang(Fall f, LocalDate heute) {
        Anfrage a = f.a();
        AnfrageStatus s = a.getStatus();
        String naechster = switch (s) {
            case EINGEGANGEN, DATENSATZ_ANGELEGT -> "Angebot erstellen";
            case DATEN_ANGEFORDERT -> "Fehlende Daten nachfassen";
            case ANGEBOT_ABGEGEBEN, KEINE_RUECKMELDUNG -> "Rückmeldung einholen";
            default -> "";
        };
        return new Vorgang(a.getId(), a.getRahmenpolice(), a.getFlottenname(),
                f.v() == null ? null : f.v().getName() + " (" + f.v().getVermittlerNr() + ")",
                Merkmale.organisation(f.v()), Merkmale.vertriebsweg(f.v()), s.bezeichnung(), s.name(),
                s.amZug().name(), f.eingang(), a.getVersicherungsbeginn(), a.getAngebotspreis(),
                f.segment().bezeichnung(), f.beginn().bezeichnung(), a.getBranche(), a.getAnzahlFlottenrisiken(),
                a.getErgebnisGrund() == null ? null : a.getErgebnisGrund().bezeichnung(),
                f.statusSeit() == null || !f.offen() ? null
                        : ChronoUnit.DAYS.between(f.statusSeit().toLocalDate(), heute),
                a.getVersicherungsbeginn() == null || !f.offen() ? null
                        : ChronoUnit.DAYS.between(heute, a.getVersicherungsbeginn()),
                naechster, f.abgegebenAm(), f.ergebnisAm(), faelligkeit(f, heute));
    }

    /** Werte fuer die Filterleiste: RD/VD und Jahre, die in der Sicht vorkommen. */
    @Transactional(readOnly = true)
    public Map<String, List<String>> filterwerte(Sicht sicht) {
        List<Anfrage> a = anfragen.findAll().stream().filter(x -> sicht.umfasst(x.getVermittler())).toList();
        return Map.of(
                "organisationen", a.stream().map(x -> Merkmale.organisation(x.getVermittler())).distinct().sorted().toList(),
                "jahre", a.stream().filter(x -> x.getEingangsdatum() != null)
                        .map(x -> String.valueOf(x.getEingangsdatum().getYear())).distinct()
                        .sorted(Comparator.reverseOrder()).toList());
    }
}

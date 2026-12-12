package de.flotte.app.reporting;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.flotte.app.sanierung.Aktionstyp;
import de.flotte.app.sanierung.Bereich;
import de.flotte.app.sanierung.Grund;
import de.flotte.app.sanierung.Historie;
import de.flotte.app.sanierung.HistorieRepository;
import de.flotte.app.sanierung.Hostauftrag;
import de.flotte.app.sanierung.HostauftragRepository;
import de.flotte.app.sanierung.Massnahme;
import de.flotte.app.sanierung.MassnahmeMail;
import de.flotte.app.sanierung.MassnahmeMailRepository;
import de.flotte.app.sanierung.MassnahmeRepository;
import de.flotte.app.sanierung.MassnahmeStatus;
import de.flotte.app.sanierung.Rueckmeldung;
import de.flotte.app.stammdaten.Vermittler;
import de.flotte.app.stammdaten.Vertriebsweg;

/**
 * Kennzahlen der Sanierung und Beitragsanpassung nach REP-02 ({@code modReporting} der BAP-Datenbank): Status-
 * Zeitreihe, offene Vorgaenge, Budget gegenueber Verwendung je Vertriebsweg und RD/VD, Abweichungsanalyse,
 * Rueckmeldequote, Kuendigungen und Bot-Status.
 */
@Service
public class SanierungAuswertung {

    private final MassnahmeRepository massnahmen;
    private final HistorieRepository historie;
    private final MassnahmeMailRepository mails;
    private final HostauftragRepository host;
    private final VertriebsbudgetRepository budgets;
    private final MassnahmeBudgetRepository verwendungen;
    private final MassnahmeAbweichungRepository abweichungen;

    public SanierungAuswertung(MassnahmeRepository massnahmen, HistorieRepository historie,
                               MassnahmeMailRepository mails, HostauftragRepository host,
                               VertriebsbudgetRepository budgets, MassnahmeBudgetRepository verwendungen,
                               MassnahmeAbweichungRepository abweichungen) {
        this.massnahmen = massnahmen;
        this.historie = historie;
        this.mails = mails;
        this.host = host;
        this.budgets = budgets;
        this.verwendungen = verwendungen;
        this.abweichungen = abweichungen;
    }

    // ------------------------------------------------------------------ Ausgabe

    public record Filter(int jahr, String organisation, Vertriebsweg vertriebsweg, Aktionstyp aktion) {
    }

    public record Kachel(String schluessel, String titel, BigDecimal wert, String einheit, BigDecimal betrag,
                         String unterzeile, Map<String, String> auswahl) {
    }

    /** Stand der Massnahmen zum Ende einer Woche (Status-Zeitreihe). */
    public record Zeitpunkt(LocalDate datum, Map<String, Long> jeStatus) {
    }

    public record AktionZeile(String aktion, String aktionName, long anzahl, long offen, long beimVermittler,
                              long entschieden, long kuendigungen, BigDecimal jbb, BigDecimal mehrbeitrag,
                              BigDecimal gesamtergebnis, Map<String, String> auswahl) {
    }

    public record BudgetZeile(String vertriebsweg, String einheit, String art, BigDecimal rahmen, BigDecimal verbrauch,
                              BigDecimal rest, BigDecimal quote, long massnahmen, Map<String, String> auswahl) {
    }

    public record AbweichungZeile(Long id, String rahmenpolice, String kunde, String sachbearbeiter,
                                  BigDecimal erwartung, BigDecimal gesamtergebnis, BigDecimal abweichung,
                                  String richtung, List<String> gruende) {
    }

    public record GrundSumme(String grund, long anzahl, BigDecimal betrag, Map<String, String> auswahl) {
    }

    public record Anteil(String schluessel, String text, long anzahl, Map<String, String> auswahl) {
    }

    public record Rueckmeldequote(long angeschrieben, long mitAntwort, BigDecimal quote, long ueberfaellig,
                                  List<Anteil> jeAntwort, List<Anteil> jeWeg) {
    }

    public record BotStand(List<Anteil> jeStatus, long wartend, long fehler, LocalDateTime letzteRueckmeldung) {
    }

    public record Vorgang(Long id, String rahmenpolice, String kunde, String vermittler, String organisation,
                          String vertriebsweg, String aktion, String status, String statusName, LocalDate frist,
                          Long tageBisFrist, String antwort, boolean kuendigung, String kuendigungsart,
                          BigDecimal jbb, BigDecimal gesamtergebnis, BigDecimal erwartung, BigDecimal budget,
                          String sachbearbeiter, LocalDate umsetzungZum) {
    }

    public record Bericht(Filter filter, List<Kachel> kacheln, List<String> statusReihenfolge,
                          List<Zeitpunkt> zeitreihe, List<Vorgang> offen, List<AktionZeile> jeAktion,
                          List<BudgetZeile> budget, List<AbweichungZeile> abweichungen,
                          List<GrundSumme> abweichungsgruende, Rueckmeldequote rueckmeldungen,
                          List<Anteil> kuendigungen, BotStand bot) {
    }

    // ------------------------------------------------------------------ Datengrundlage

    record Fall(Massnahme m, Vermittler v, List<Historie> historie, List<MassnahmeMail> mails,
                List<MassnahmeBudget> budget, List<MassnahmeAbweichung> abweichungen, List<Hostauftrag> host) {
        MassnahmeStatus status() { return m.getStatus(); }

        boolean offen() { return status().bearbeitbar(); }

        boolean entschieden() { return !offen(); }

        boolean angeschrieben() {
            return m.getAktionstyp().zustimmungNoetig() && (m.getWeitergabeVertriebAm() != null
                    || mails.stream().anyMatch(x -> x.getArt() == MassnahmeMail.Art.AKTIONSMAIL)
                    || m.getRueckmeldung() != null);
        }

        LocalDate frist() {
            return m.getErinnerungDatum() != null ? m.getErinnerungDatum() : m.getRueckmeldeDatum();
        }

        Grund.Kuendigung kuendigungsart() {
            if (!m.isKuendigung()) {
                return null;
            }
            for (Bereich b : Bereich.values()) {
                Grund g = m.jaGrund(b);
                if (g != null && g.getKuendigung() != null && g.getKuendigung() != Grund.Kuendigung.KEINE) {
                    return g.getKuendigung();
                }
            }
            return Grund.Kuendigung.KEINE;
        }

        BigDecimal budgetSumme() {
            return budget.stream().map(MassnahmeBudget::getBetrag).filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        BigDecimal mehrbeitrag() {
            return Merkmale.summe(m.getSanMehrbeitrag(), m.getIbapuMehrbeitrag());
        }
    }

    @Transactional(readOnly = true)
    public List<Fall> faelle(Sicht sicht, Filter f) {
        List<Massnahme> l = (f.jahr() == 0 ? massnahmen.findAll() : massnahmen.findByJahrOrderByIdAsc(f.jahr())).stream()
                .filter(m -> sicht.umfasst(vermittler(m)))
                .filter(m -> f.organisation() == null || f.organisation().equals(Merkmale.organisation(vermittler(m))))
                .filter(m -> f.vertriebsweg() == null || f.vertriebsweg() == Merkmale.vertriebswegWert(vermittler(m)))
                .filter(m -> f.aktion() == null || f.aktion() == m.getAktionstyp())
                .toList();
        Set<Long> ids = l.stream().map(Massnahme::getId).collect(Collectors.toSet());
        Map<Long, List<Historie>> h = historie.findAll().stream().filter(x -> ids.contains(x.getMassnahmeId()))
                .sorted(Comparator.comparing(Historie::getId)).collect(Collectors.groupingBy(Historie::getMassnahmeId));
        Map<Long, List<MassnahmeMail>> ml = mails.findByMassnahmeIdIn(ids).stream()
                .collect(Collectors.groupingBy(MassnahmeMail::getMassnahmeId));
        Map<Long, List<MassnahmeBudget>> b = verwendungen.findByMassnahmeIdIn(ids).stream()
                .collect(Collectors.groupingBy(MassnahmeBudget::getMassnahmeId));
        Map<Long, List<MassnahmeAbweichung>> a = abweichungen.findByMassnahmeIdIn(ids).stream()
                .collect(Collectors.groupingBy(MassnahmeAbweichung::getMassnahmeId));
        Map<Long, List<Hostauftrag>> ho = host.findAll().stream().filter(x -> ids.contains(x.getMassnahmeId()))
                .collect(Collectors.groupingBy(Hostauftrag::getMassnahmeId));
        return l.stream().map(m -> new Fall(m, vermittler(m), h.getOrDefault(m.getId(), List.of()),
                ml.getOrDefault(m.getId(), List.of()), b.getOrDefault(m.getId(), List.of()),
                a.getOrDefault(m.getId(), List.of()), ho.getOrDefault(m.getId(), List.of()))).toList();
    }

    private static Vermittler vermittler(Massnahme m) {
        return m.getRahmenvertrag() == null ? null : m.getRahmenvertrag().getVermittler();
    }

    // ------------------------------------------------------------------ Bericht

    @Transactional(readOnly = true)
    public Bericht bericht(Sicht sicht, Filter filter, LocalDate heute) {
        List<Fall> f = faelle(sicht, filter);
        boolean euro = sicht.betraege();
        boolean quote = sicht.quoten();
        boolean intern = sicht.art() != Sicht.Art.AGENTUR;
        List<BudgetZeile> budget = intern ? budget(f, sicht, filter) : List.of();
        List<Kachel> kacheln = kacheln(f, budget, heute, euro, quote);
        List<String> reihenfolge = List.of(MassnahmeStatus.values()).stream().map(MassnahmeStatus::bezeichnung).toList();
        return new Bericht(filter, kacheln, reihenfolge, zeitreihe(f, filter.jahr(), heute),
                offen(f, heute, euro), jeAktion(f, euro), budget,
                intern ? abweichungen(f) : List.of(), intern ? abweichungsgruende(f) : List.of(),
                rueckmeldungen(f, heute, quote), kuendigungen(f), intern ? bot(f) : null);
    }

    private List<Kachel> kacheln(List<Fall> f, List<BudgetZeile> budget, LocalDate heute, boolean euro,
                                 boolean quote) {
        List<Kachel> k = new ArrayList<>();
        k.add(new Kachel("gesamt", "Maßnahmen", BigDecimal.valueOf(f.size()), "anzahl",
                euro ? summe(f, x -> x.m().getRentaJbbEinjahr()) : null, euro ? "Jahresbeitrag im Bestand" : null,
                Map.of()));
        long vorbereiten = f.stream().filter(x -> x.status() == MassnahmeStatus.OFFEN
                || x.status() == MassnahmeStatus.IN_BEARBEITUNG).count();
        k.add(new Kachel("vorbereiten", "In Vorbereitung", BigDecimal.valueOf(vorbereiten), "anzahl", null,
                "noch nicht an den Vermittler", Map.of("stand", "vorbereiten")));
        long beim = f.stream().filter(x -> x.status() == MassnahmeStatus.WEITERGABE_VERTRIEB).count();
        long ueber = f.stream().filter(x -> x.offen() && x.frist() != null && x.frist().isBefore(heute)
                && x.m().getRueckmeldung() == null).count();
        k.add(new Kachel("vermittler", "Beim Vermittler", BigDecimal.valueOf(beim), "anzahl", null,
                ueber == 0 ? "keine Frist abgelaufen" : ueber + " mit abgelaufener Frist",
                Map.of("stand", "vermittler")));
        long ent = f.stream().filter(Fall::entschieden).count();
        k.add(new Kachel("entschieden", "Entschieden", BigDecimal.valueOf(ent), "anzahl", null,
                "erledigt oder geschlossen", Map.of("stand", "entschieden")));
        if (quote) {
            List<Fall> ang = f.stream().filter(Fall::angeschrieben).toList();
            long antwort = ang.stream().filter(x -> x.m().getRueckmeldung() != null).count();
            k.add(new Kachel("rueckmeldequote", "Rückmeldequote", Merkmale.quote(antwort, ang.size()), "prozent",
                    null, antwort + " von " + ang.size() + " angeschriebenen Vermittlern",
                    Map.of("angeschrieben", "ja")));
        }
        long kuend = f.stream().filter(x -> x.m().isKuendigung()).count();
        k.add(new Kachel("kuendigungen", "Kündigungen", BigDecimal.valueOf(kuend), "anzahl", null,
                quote && !f.isEmpty() ? "Quote " + Merkmale.quote(kuend, f.size()).toPlainString().replace('.', ',') + " %"
                        : null, Map.of("kuendigung", "ja")));
        if (euro) {
            k.add(new Kachel("ergebnis", "Gesamtergebnis", summe(f, x -> x.m().getGesamtergebnis()), "euro", null,
                    "Mehrbeitrag " + format(summe(f, Fall::mehrbeitrag)), Map.of("ergebnis", "ja")));
        }
        if (!budget.isEmpty()) {
            BigDecimal rahmen = budget.stream().map(BudgetZeile::rahmen).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal verbrauch = budget.stream().map(BudgetZeile::verbrauch).reduce(BigDecimal.ZERO, BigDecimal::add);
            k.add(new Kachel("budget", "Budget verwendet", verbrauch, "euro", null,
                    "von " + format(rahmen) + (rahmen.signum() > 0 ? " (" + Merkmale.quote(
                            verbrauch.longValue(), rahmen.longValue()).toPlainString().replace('.', ',') + " %)" : ""),
                    Map.of("budget", "ja")));
        }
        return k;
    }

    private static String format(BigDecimal b) {
        java.text.NumberFormat nf = java.text.NumberFormat.getCurrencyInstance(java.util.Locale.GERMANY);
        nf.setMaximumFractionDigits(0);
        return nf.format(b == null ? BigDecimal.ZERO : b);
    }

    private static BigDecimal summe(List<Fall> f, java.util.function.Function<Fall, BigDecimal> w) {
        return f.stream().map(w).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Status je Wochenende (Sonntag): letzter Historieneintrag bis dahin; vor dem ersten Eintrag „Offen“. */
    private List<Zeitpunkt> zeitreihe(List<Fall> f, int jahr, LocalDate heute) {
        LocalDate start = f.stream().map(x -> x.m().getAngelegtAm()).filter(Objects::nonNull)
                .map(LocalDateTime::toLocalDate).min(Comparator.naturalOrder()).orElse(null);
        if (start == null) {
            return List.of();
        }
        LocalDate ende = jahr != 0 && heute.getYear() > jahr ? LocalDate.of(jahr, 12, 31) : heute;
        LocalDate t = start.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
        List<LocalDate> punkte = new ArrayList<>();
        while (!t.isAfter(ende.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)))) {
            punkte.add(t);
            t = t.plusWeeks(1);
        }
        // hoechstens etwa 60 Punkte: bei langen Zeitraeumen jede n-te Woche
        int schritt = Math.max(1, (int) Math.ceil(punkte.size() / 60.0));
        List<Zeitpunkt> reihe = new ArrayList<>();
        for (int i = 0; i < punkte.size(); i++) {
            if (i % schritt != 0 && i != punkte.size() - 1) {
                continue;
            }
            LocalDateTime grenze = punkte.get(i).atTime(23, 59, 59);
            Map<String, Long> je = new LinkedHashMap<>();
            for (MassnahmeStatus s : MassnahmeStatus.values()) {
                je.put(s.bezeichnung(), 0L);
            }
            for (Fall x : f) {
                if (x.m().getAngelegtAm() != null && x.m().getAngelegtAm().isAfter(grenze)) {
                    continue;
                }
                MassnahmeStatus s = MassnahmeStatus.OFFEN;
                for (Historie e : x.historie()) {
                    if (!e.getZeitpunkt().isAfter(grenze)) {
                        s = e.getStatus();
                    }
                }
                je.merge(s.bezeichnung(), 1L, Long::sum);
            }
            reihe.add(new Zeitpunkt(punkte.get(i), je));
        }
        return reihe;
    }

    private List<Vorgang> offen(List<Fall> f, LocalDate heute, boolean euro) {
        return f.stream().filter(Fall::offen)
                .sorted(Comparator.comparing(Fall::frist, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(x -> x.m().getId()))
                .map(x -> vorgang(x, heute, euro)).toList();
    }

    private List<AktionZeile> jeAktion(List<Fall> f, boolean euro) {
        List<AktionZeile> l = new ArrayList<>();
        for (Aktionstyp a : Aktionstyp.values()) {
            List<Fall> g = f.stream().filter(x -> x.m().getAktionstyp() == a).toList();
            if (g.isEmpty()) {
                continue;
            }
            l.add(new AktionZeile(a.bezeichnung(), a.name(), g.size(),
                    g.stream().filter(x -> x.status() == MassnahmeStatus.OFFEN
                            || x.status() == MassnahmeStatus.IN_BEARBEITUNG).count(),
                    g.stream().filter(x -> x.status() == MassnahmeStatus.WEITERGABE_VERTRIEB).count(),
                    g.stream().filter(Fall::entschieden).count(),
                    g.stream().filter(x -> x.m().isKuendigung()).count(),
                    euro ? summe(g, x -> x.m().getRentaJbbEinjahr()) : null,
                    euro ? summe(g, Fall::mehrbeitrag) : null,
                    euro ? summe(g, x -> x.m().getGesamtergebnis()) : null, Map.of("aktion", a.name())));
        }
        return l;
    }

    /**
     * Budget gegenueber Verwendung (AbfVertriebsbudgetSollIst): RD-/VD-Budget je Organisationseinheit,
     * Direktionsbeauftragter je Vertriebsweg. Eine RD/VD sieht nur das eigene RD-/VD-Budget und dessen Verbrauch
     * (wie die Einzeldateien des heutigen Reportings).
     */
    private List<BudgetZeile> budget(List<Fall> f, Sicht sicht, Filter filter) {
        boolean nurEigenes = sicht.art() == Sicht.Art.ORGANISATION;
        Map<String, BudgetZeileBau> zeilen = new LinkedHashMap<>();
        for (Vertriebsbudget b : filter.jahr() == 0 ? budgets.findAll()
                : budgets.findByJahrOrderByArtAscOrganisationseinheitAscVertriebswegAsc(filter.jahr())) {
            if (b.getArt() == Budgetart.RD_VD) {
                if (nurEigenes && !sicht.organisationseinheit().equalsIgnoreCase(b.getOrganisationseinheit())) {
                    continue;
                }
                if (filter.organisation() != null && !filter.organisation().equals(b.getOrganisationseinheit())) {
                    continue;
                }
            } else if (nurEigenes || filter.organisation() != null) {
                continue;
            }
            BudgetZeileBau z = zeilen.computeIfAbsent(schluessel(b.getArt(), b.getOrganisationseinheit(),
                    b.getVertriebsweg()), k -> new BudgetZeileBau(b.getArt(), b.getOrganisationseinheit(),
                    b.getVertriebsweg()));
            z.rahmen = z.rahmen.add(Merkmale.null0(b.getBetrag()));
        }
        for (Fall x : f) {
            for (MassnahmeBudget u : x.budget()) {
                if (nurEigenes && u.getArt() != Budgetart.RD_VD) {
                    continue;
                }
                String oe = u.getArt() == Budgetart.RD_VD ? Merkmale.organisation(x.v()) : null;
                Vertriebsweg weg = Merkmale.vertriebswegWert(x.v());
                BudgetZeileBau z = zeilen.computeIfAbsent(schluessel(u.getArt(), oe,
                                u.getArt() == Budgetart.RD_VD ? null : weg),
                        k -> new BudgetZeileBau(u.getArt(), oe, u.getArt() == Budgetart.RD_VD ? null : weg));
                if (z.weg == null) {
                    z.weg = weg;
                }
                z.verbrauch = z.verbrauch.add(Merkmale.null0(u.getBetrag()));
                z.massnahmen.add(x.m().getId());
            }
        }
        if (filter.vertriebsweg() != null) {
            zeilen.values().removeIf(z -> z.weg != null && z.weg != filter.vertriebsweg());
        }
        return zeilen.values().stream()
                .sorted(Comparator.comparing((BudgetZeileBau z) -> z.weg == null ? "" : z.weg.name())
                        .thenComparing(z -> z.art).thenComparing(z -> z.oe == null ? "" : z.oe))
                .map(BudgetZeileBau::zeile).toList();
    }

    private static String schluessel(Budgetart art, String oe, Vertriebsweg weg) {
        return art + "|" + (oe == null ? "" : oe.toUpperCase(java.util.Locale.ROOT)) + "|" + (weg == null ? "" : weg);
    }

    private static final class BudgetZeileBau {
        final Budgetart art;
        final String oe;
        Vertriebsweg weg;
        BigDecimal rahmen = BigDecimal.ZERO;
        BigDecimal verbrauch = BigDecimal.ZERO;
        final Set<Long> massnahmen = new java.util.TreeSet<>();

        BudgetZeileBau(Budgetart art, String oe, Vertriebsweg weg) {
            this.art = art;
            this.oe = oe;
            this.weg = weg;
        }

        BudgetZeile zeile() {
            String einheit = art == Budgetart.RD_VD ? oe : "Direktionsbeauftragter";
            Map<String, String> auswahl = new LinkedHashMap<>();
            auswahl.put("budgetart", art.name());
            if (oe != null) {
                auswahl.put("budgetOe", oe);
            }
            if (weg != null && art == Budgetart.DIREKTIONSBEAUFTRAGTER) {
                auswahl.put("budgetWeg", weg.name());
            }
            return new BudgetZeile(weg == null ? "ohne Vertriebsweg" : weg.bezeichnung(), einheit, art.bezeichnung(),
                    rahmen, verbrauch, rahmen.subtract(verbrauch),
                    rahmen.signum() == 0 ? null : verbrauch.multiply(BigDecimal.valueOf(100))
                            .divide(rahmen, 1, RoundingMode.HALF_UP), massnahmen.size(), auswahl);
        }
    }

    /** Abweichung des Gesamtergebnisses von der urspruenglichen Erwartung der Sparte (AbfReportingAbweichungsanalyse). */
    private List<AbweichungZeile> abweichungen(List<Fall> f) {
        List<AbweichungZeile> l = new ArrayList<>();
        for (Fall x : f) {
            BigDecimal erw = x.m().getRentaErwartungEuro();
            if (erw == null) {
                continue;
            }
            BigDecimal erg = Merkmale.null0(x.m().getGesamtergebnis());
            BigDecimal ab = erg.subtract(erw).setScale(2, RoundingMode.HALF_UP);
            if (ab.abs().compareTo(new BigDecimal("0.01")) <= 0) {
                continue;
            }
            List<String> gruende = new ArrayList<>();
            x.abweichungen().forEach(a -> gruende.add(a.getGrund().bezeichnung()
                    + (a.getBetrag() == null ? "" : " " + format(a.getBetrag()))));
            x.budget().forEach(b -> gruende.add(b.getArt().bezeichnung() + " " + format(b.getBetrag())));
            l.add(new AbweichungZeile(x.m().getId(), x.m().getRahmenvertrag().getRahmenpolice(),
                    x.m().getRahmenvertrag().getKundeName(),
                    x.m().getSachbearbeiter() == null ? null : x.m().getSachbearbeiter().getName(), erw,
                    x.m().getGesamtergebnis(), ab, ab.signum() > 0 ? "Höher" : "Niedriger", gruende));
        }
        l.sort(Comparator.comparing((AbweichungZeile z) -> z.abweichung().abs()).reversed());
        return l;
    }

    private List<GrundSumme> abweichungsgruende(List<Fall> f) {
        List<GrundSumme> l = new ArrayList<>();
        for (Abweichungsgrund g : Abweichungsgrund.values()) {
            List<MassnahmeAbweichung> t = f.stream().flatMap(x -> x.abweichungen().stream())
                    .filter(a -> a.getGrund() == g).toList();
            if (!t.isEmpty()) {
                l.add(new GrundSumme(g.bezeichnung(), t.size(), t.stream().map(MassnahmeAbweichung::getBetrag)
                        .filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add),
                        Map.of("abweichung", g.name())));
            }
        }
        for (Budgetart b : Budgetart.values()) {
            List<MassnahmeBudget> t = f.stream().flatMap(x -> x.budget().stream()).filter(u -> u.getArt() == b).toList();
            if (!t.isEmpty()) {
                l.add(new GrundSumme(b.bezeichnung(), t.size(), t.stream().map(MassnahmeBudget::getBetrag)
                        .filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add),
                        Map.of("budgetart", b.name())));
            }
        }
        return l;
    }

    private Rueckmeldequote rueckmeldungen(List<Fall> f, LocalDate heute, boolean quote) {
        List<Fall> ang = f.stream().filter(Fall::angeschrieben).toList();
        long mit = ang.stream().filter(x -> x.m().getRueckmeldung() != null).count();
        long ueber = ang.stream().filter(x -> x.m().getRueckmeldung() == null && x.offen() && x.frist() != null
                && x.frist().isBefore(heute)).count();
        List<Anteil> jeAntwort = new ArrayList<>();
        for (Rueckmeldung r : Rueckmeldung.values()) {
            long n = ang.stream().filter(x -> x.m().getRueckmeldung() == r).count();
            if (n > 0) {
                jeAntwort.add(new Anteil(r.name(), r.bezeichnung(), n, Map.of("antwort", r.name())));
            }
        }
        long ohne = ang.size() - mit;
        if (ohne > 0) {
            jeAntwort.add(new Anteil("OHNE", "noch keine Antwort", ohne, Map.of("antwort", "OHNE")));
        }
        List<Anteil> jeWeg = new ArrayList<>();
        for (Massnahme.Quelle q : Massnahme.Quelle.values()) {
            long n = ang.stream().filter(x -> x.m().getRueckmeldungQuelle() == q).count();
            if (n > 0) {
                jeWeg.add(new Anteil(q.name(), q == Massnahme.Quelle.VERMITTLER ? "über den Link in der Mail"
                        : "von der Sachbearbeitung erfasst", n, Map.of("antwortWeg", q.name())));
            }
        }
        return new Rueckmeldequote(ang.size(), mit, quote ? Merkmale.quote(mit, ang.size()) : null, ueber,
                jeAntwort, jeWeg);
    }

    private List<Anteil> kuendigungen(List<Fall> f) {
        Map<Grund.Kuendigung, Long> je = new EnumMap<>(Grund.Kuendigung.class);
        f.stream().filter(x -> x.m().isKuendigung()).forEach(x -> je.merge(x.kuendigungsart(), 1L, Long::sum));
        Map<Grund.Kuendigung, String> texte = Map.of(
                Grund.Kuendigung.KUNDE, "durch den Kunden",
                Grund.Kuendigung.WUERTT_KEINE_RUECKMELDUNG, "durch uns: keine Rückmeldung",
                Grund.Kuendigung.WUERTT_WIDERSPRUCH, "durch uns: Widerspruch",
                Grund.Kuendigung.WUERTT_OHNE_ANGEBOT, "durch uns: ohne Angebot",
                Grund.Kuendigung.VORHERIGE_AKTION, "bereits vorher gekündigt",
                Grund.Kuendigung.KEINE, "ohne Angabe der Art");
        return je.entrySet().stream().map(e -> new Anteil(e.getKey().name(), texte.get(e.getKey()), e.getValue(),
                Map.of("kuendigung", e.getKey().name()))).toList();
    }

    private BotStand bot(List<Fall> f) {
        List<Hostauftrag> alle = f.stream().flatMap(x -> x.host().stream()).toList();
        Map<Hostauftrag.Status, String> texte = Map.of(
                Hostauftrag.Status.EXPORTIERT, "an den Bot übergeben, Antwort offen",
                Hostauftrag.Status.IMPORT_OK, "im Host umgesetzt",
                Hostauftrag.Status.IMPORT_FEHLER, "Fehler beim Umsetzen",
                Hostauftrag.Status.MANUELL_ERLEDIGT, "manuell erledigt",
                Hostauftrag.Status.VERWORFEN, "verworfen");
        List<Anteil> je = new ArrayList<>();
        for (Hostauftrag.Status s : Hostauftrag.Status.values()) {
            long n = alle.stream().filter(h -> h.getStatus() == s).count();
            if (n > 0) {
                je.add(new Anteil(s.name(), texte.get(s), n, Map.of("bot", s.name())));
            }
        }
        long wartend = f.stream().filter(x -> x.entschieden() && x.m().getErledigtAm() != null
                && x.host().stream().noneMatch(h -> h.getStatus() == Hostauftrag.Status.IMPORT_OK
                || h.getStatus() == Hostauftrag.Status.MANUELL_ERLEDIGT)).count();
        return new BotStand(je, wartend, alle.stream().filter(h -> h.getStatus() == Hostauftrag.Status.IMPORT_FEHLER)
                .count(), alle.stream().map(Hostauftrag::getRueckmeldungZeit).filter(Objects::nonNull)
                .max(Comparator.naturalOrder()).orElse(null));
    }

    // ------------------------------------------------------------------ Drilldown

    @Transactional(readOnly = true)
    public List<Vorgang> vorgaenge(Sicht sicht, Filter filter, Map<String, String> auswahl, LocalDate heute) {
        Predicate<Fall> p = auswahl(auswahl, heute);
        boolean intern = sicht.art() != Sicht.Art.AGENTUR;
        if (!intern && (auswahl.containsKey("budgetart") || auswahl.containsKey("abweichung")
                || auswahl.containsKey("bot"))) {
            return List.of();
        }
        boolean nurEigenesBudget = sicht.art() == Sicht.Art.ORGANISATION;
        return faelle(sicht, filter).stream().filter(p)
                .filter(x -> !nurEigenesBudget || !"DIREKTIONSBEAUFTRAGTER".equals(auswahl.get("budgetart")))
                .map(x -> vorgang(x, heute, sicht.betraege())).toList();
    }

    static Predicate<Fall> auswahl(Map<String, String> a, LocalDate heute) {
        Predicate<Fall> p = x -> true;
        String stand = a.get("stand");
        if (stand != null) {
            p = p.and(x -> switch (stand) {
                case "vorbereiten" -> x.status() == MassnahmeStatus.OFFEN || x.status() == MassnahmeStatus.IN_BEARBEITUNG;
                case "vermittler" -> x.status() == MassnahmeStatus.WEITERGABE_VERTRIEB;
                case "entschieden" -> x.entschieden();
                case "offen" -> x.offen();
                default -> true;
            });
        }
        String status = a.get("status");
        if (status != null) {
            p = p.and(x -> x.status().bezeichnung().equals(status) || x.status().name().equals(status));
        }
        if (a.get("aktion") != null) {
            p = p.and(x -> x.m().getAktionstyp().name().equals(a.get("aktion")));
        }
        String k = a.get("kuendigung");
        if (k != null) {
            p = p.and(x -> x.m().isKuendigung() && ("ja".equals(k) || x.kuendigungsart().name().equals(k)));
        }
        if ("ja".equals(a.get("angeschrieben"))) {
            p = p.and(Fall::angeschrieben);
        }
        String antwort = a.get("antwort");
        if (antwort != null) {
            p = p.and(Fall::angeschrieben).and(x -> "OHNE".equals(antwort) ? x.m().getRueckmeldung() == null
                    : x.m().getRueckmeldung() != null && x.m().getRueckmeldung().name().equals(antwort));
        }
        String weg = a.get("antwortWeg");
        if (weg != null) {
            p = p.and(Fall::angeschrieben).and(x -> x.m().getRueckmeldungQuelle() != null
                    && x.m().getRueckmeldungQuelle().name().equals(weg));
        }
        if ("ja".equals(a.get("fristAbgelaufen"))) {
            p = p.and(x -> x.offen() && x.frist() != null && x.frist().isBefore(heute)
                    && x.m().getRueckmeldung() == null);
        }
        if ("ja".equals(a.get("ergebnis"))) {
            p = p.and(x -> x.m().getGesamtergebnis() != null);
        }
        if ("ja".equals(a.get("budget"))) {
            p = p.and(x -> !x.budget().isEmpty());
        }
        String budgetart = a.get("budgetart");
        if (budgetart != null) {
            String oe = a.get("budgetOe");
            String bweg = a.get("budgetWeg");
            p = p.and(x -> x.budget().stream().anyMatch(u -> u.getArt().name().equals(budgetart)))
                    .and(x -> oe == null || oe.equalsIgnoreCase(Merkmale.organisation(x.v())))
                    .and(x -> bweg == null || (x.v() != null && x.v().getVertriebsweg() != null
                            && x.v().getVertriebsweg().name().equals(bweg)));
        }
        String abw = a.get("abweichung");
        if (abw != null) {
            p = p.and(x -> x.abweichungen().stream().anyMatch(u -> u.getGrund().name().equals(abw)));
        }
        String bot = a.get("bot");
        if (bot != null) {
            p = p.and(x -> x.host().stream().anyMatch(h -> h.getStatus().name().equals(bot)));
        }
        String woche = a.get("woche");
        if (woche != null) {
            LocalDateTime grenze = LocalDate.parse(woche).atTime(23, 59, 59);
            String ws = a.get("wocheStatus");
            p = p.and(x -> {
                if (x.m().getAngelegtAm() != null && x.m().getAngelegtAm().isAfter(grenze)) {
                    return false;
                }
                MassnahmeStatus s = MassnahmeStatus.OFFEN;
                for (Historie e : x.historie()) {
                    if (!e.getZeitpunkt().isAfter(grenze)) {
                        s = e.getStatus();
                    }
                }
                return ws == null || s.bezeichnung().equals(ws);
            });
        }
        return p;
    }

    static Vorgang vorgang(Fall x, LocalDate heute, boolean euro) {
        Massnahme m = x.m();
        LocalDate frist = x.frist();
        Grund.Kuendigung art = x.kuendigungsart();
        return new Vorgang(m.getId(), m.getRahmenvertrag().getRahmenpolice(), m.getRahmenvertrag().getKundeName(),
                x.v() == null ? null : x.v().getName() + " (" + x.v().getVermittlerNr() + ")",
                Merkmale.organisation(x.v()), Merkmale.vertriebsweg(x.v()), m.getAktionstyp().bezeichnung(),
                m.getStatus().bezeichnung(), m.getStatus().name(), frist,
                frist == null || !x.offen() ? null : java.time.temporal.ChronoUnit.DAYS.between(heute, frist),
                m.getRueckmeldung() == null ? null : m.getRueckmeldung().bezeichnung(), m.isKuendigung(),
                art == null ? null : art.name(), euro ? m.getRentaJbbEinjahr() : null,
                euro ? m.getGesamtergebnis() : null, euro ? m.getRentaErwartungEuro() : null,
                euro && !x.budget().isEmpty() ? x.budgetSumme() : null,
                m.getSachbearbeiter() == null ? null : m.getSachbearbeiter().getName(), m.getUmsetzungZum());
    }

    /** RD/VD und Jahre fuer die Filterleiste. */
    @Transactional(readOnly = true)
    public Map<String, List<String>> filterwerte(Sicht sicht) {
        List<Massnahme> l = massnahmen.findAll().stream().filter(m -> sicht.umfasst(vermittler(m))).toList();
        return Map.of(
                "organisationen", l.stream().map(m -> Merkmale.organisation(vermittler(m))).distinct().sorted().toList(),
                "jahre", l.stream().map(m -> String.valueOf(m.getJahr())).distinct()
                        .sorted(Comparator.reverseOrder()).toList(),
                "aktionen", List.of(Aktionstyp.values()).stream().map(a -> a.name() + "|" + a.bezeichnung()).toList());
    }
}

package de.flotte.app.reporting;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import de.flotte.app.angebot.Anfrage;
import de.flotte.app.angebot.AnfrageRepository;
import de.flotte.app.angebot.AnfrageStatus;
import de.flotte.app.angebot.Ergebnisgrund;
import de.flotte.app.angebot.StatusEintrag;
import de.flotte.app.angebot.StatusEintragRepository;
import de.flotte.app.plattform.AppRolle;
import de.flotte.app.plattform.Benutzer;
import de.flotte.app.plattform.BenutzerRepository;
import de.flotte.app.plattform.FlotteEigenschaften;
import de.flotte.app.sanierung.Aktionsrunde;
import de.flotte.app.sanierung.AktionsrundeRepository;
import de.flotte.app.sanierung.Aktionstyp;
import de.flotte.app.sanierung.Bereich;
import de.flotte.app.sanierung.Ergebnisrechner;
import de.flotte.app.sanierung.Grund;
import de.flotte.app.sanierung.GrundRepository;
import de.flotte.app.sanierung.Historie;
import de.flotte.app.sanierung.HistorieRepository;
import de.flotte.app.sanierung.Hostauftrag;
import de.flotte.app.sanierung.HostauftragRepository;
import de.flotte.app.sanierung.Massnahme;
import de.flotte.app.sanierung.MassnahmeRepository;
import de.flotte.app.sanierung.MassnahmeStatus;
import de.flotte.app.sanierung.Rueckmeldung;
import de.flotte.app.stammdaten.Nummern;
import de.flotte.app.stammdaten.Rahmenvertrag;
import de.flotte.app.stammdaten.RahmenvertragRepository;
import de.flotte.app.stammdaten.Vermittler;
import de.flotte.app.stammdaten.VermittlerRepository;
import de.flotte.app.stammdaten.Vertriebsweg;

/**
 * Erfundene Daten zum Ausprobieren der Dashboards: sechs Demo-Vermittler in vier RD/VD, rund 90 Anfragen ueber zwei
 * Jahre mit Statusverlauf, 30 Massnahmen 2026 mit Rueckmeldungen, Kuendigungen, Budget, Abweichungen und Bot-Stand,
 * dazu die Test-Benutzer {@code rd1}/{@code vd1} (Fuehrung) und {@code ag1} (Agentur). Laeuft einmal, nur mit
 * eingeschalteten Demo-Daten, auch in einer schon benutzten lokalen Datenbank. Keine Daten aus den Access-DBs.
 */
@Component
@Order(3)
public class ReportingDemo implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(ReportingDemo.class);
    private static final String MARKE = "9999-0101";
    static final int JAHR = 2026;

    private final FlotteEigenschaften eigenschaften;
    private final VermittlerRepository vermittler;
    private final RahmenvertragRepository vertraege;
    private final AnfrageRepository anfragen;
    private final StatusEintragRepository statusHistorie;
    private final BenutzerRepository benutzer;
    private final MassnahmeRepository massnahmen;
    private final HistorieRepository historie;
    private final GrundRepository gruende;
    private final AktionsrundeRepository runden;
    private final HostauftragRepository host;
    private final VertriebsbudgetRepository budgets;
    private final MassnahmeBudgetRepository verwendungen;
    private final MassnahmeAbweichungRepository abweichungen;
    private final PasswordEncoder verschluesselung;
    private final JdbcTemplate jdbc;
    private final ReportingEigenschaften reporting;

    public ReportingDemo(FlotteEigenschaften eigenschaften, VermittlerRepository vermittler,
                         RahmenvertragRepository vertraege, AnfrageRepository anfragen,
                         StatusEintragRepository statusHistorie, BenutzerRepository benutzer,
                         MassnahmeRepository massnahmen, HistorieRepository historie, GrundRepository gruende,
                         AktionsrundeRepository runden, HostauftragRepository host, VertriebsbudgetRepository budgets,
                         MassnahmeBudgetRepository verwendungen, MassnahmeAbweichungRepository abweichungen,
                         PasswordEncoder verschluesselung, JdbcTemplate jdbc, ReportingEigenschaften reporting) {
        this.eigenschaften = eigenschaften;
        this.vermittler = vermittler;
        this.vertraege = vertraege;
        this.anfragen = anfragen;
        this.statusHistorie = statusHistorie;
        this.benutzer = benutzer;
        this.massnahmen = massnahmen;
        this.historie = historie;
        this.gruende = gruende;
        this.runden = runden;
        this.host = host;
        this.budgets = budgets;
        this.verwendungen = verwendungen;
        this.abweichungen = abweichungen;
        this.verschluesselung = verschluesselung;
        this.jdbc = jdbc;
        this.reporting = reporting;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!eigenschaften.start().demoDaten() || !reporting.demoDaten()
                || vermittler.findAll().stream().anyMatch(v -> v.getVermittlerNr().startsWith(MARKE))) {
            return;
        }
        Random z = new Random(2026);
        List<Vermittler> vm = List.of(
                vermittler("9999-0101", "Demo Agentur Sonnenberg", Vertriebsweg.AUSSENDIENST, "WV RD Süd"),
                vermittler("9999-0102", "Demo Agentur Talblick", Vertriebsweg.AUSSENDIENST, "WV RD Süd"),
                vermittler("9999-0103", "Demo Versicherungsbüro Nordlicht", Vertriebsweg.AUSSENDIENST, "WV RD Nord"),
                vermittler("9999-0104", "Demo Assekuranzmakler Mitte GmbH", Vertriebsweg.MAKLER, "Makler VD Mitte"),
                vermittler("9999-0105", "Demo Flottenmakler West AG", Vertriebsweg.MAKLER, "Makler VD West"),
                vermittler("9999-0106", "Demo Kooperationspartner Finanz", Vertriebsweg.SONSTIGE, null));
        nutzer("rd1", "Regionaldirektion Süd (Test)", AppRolle.FUEHRUNG, "WV RD Süd", null);
        nutzer("vd1", "Maklerdirektion Mitte (Test)", AppRolle.FUEHRUNG, "Makler VD Mitte", null);
        nutzer("ag1", "Agentur Sonnenberg (Test)", AppRolle.AGENTUR, null, vm.get(0).getId());
        int n = anfragen(vm, z);
        int m = massnahmen(vm, z);
        LOG.info("Reporting: erfundene Demo-Daten angelegt ({} Anfragen, {} Maßnahmen, Benutzer rd1, vd1, ag1 mit "
                + "Passwort flotte123).", n, m);
    }

    private Vermittler vermittler(String acht, String name, Vertriebsweg weg, String oe) {
        Vermittler v = new Vermittler();
        v.setVermittlerNr(acht + "-" + Nummern.pruefziffer(acht.replace("-", "")));
        v.setName(name);
        v.setVertriebsweg(weg);
        v.setOrganisationseinheit(oe);
        v.setEmail(name.toLowerCase().replaceAll("[^a-z]", "") + "@demo.test");
        v.setGueltigVon(LocalDate.of(2020, 1, 1));
        return vermittler.save(v);
    }

    private void nutzer(String kennung, String name, AppRolle rolle, String oe, Long vermittlerId) {
        if (benutzer.findByKennungIgnoreCase(kennung).isPresent()) {
            return;
        }
        Benutzer b = new Benutzer(kennung, name, "vertrieb");
        b.setPasswortHash(verschluesselung.encode("flotte123"));
        b.setEmail(kennung + "@flotte.test");
        b.setRollen(EnumSet.of(rolle));
        b.setOrganisationseinheit(oe);
        b.setVermittlerId(vermittlerId);
        benutzer.save(b);
    }

    // ------------------------------------------------------------------ Anfragen

    private static final String[] NAMEN = {"Kurierdienst Blitz", "Gartenbau Grünzeug", "Pflegedienst Lindenhof",
            "Elektro Funke", "Bäckerei Morgenrot", "Spedition Fernweh", "Taxi Stadtmitte", "Bau Fundament",
            "Getränke Quelle", "Umzüge Leichtgemacht", "Sanitär Tropfen", "Reinigung Glanz", "Catering Tafel",
            "Autovermietung Kilometer", "Landtechnik Acker", "Malerbetrieb Pinsel", "Dachdecker First",
            "Schreinerei Holzwurm", "Fahrschule Spur", "Sicherheitsdienst Wache"};
    private static final String[] BRANCHEN = {"Handwerk", "Transport / Logistik", "Bau", "Handel", "Dienstleistung",
            "Gesundheitswesen"};
    private static final String[] VORVERSICHERER = {"Württembergische Versicherung AG", "Allianz", "AXA", "HUK-COBURG",
            "R+V", "Sonstige"};

    private int anfragen(List<Vermittler> vm, Random z) {
        LocalDate heute = LocalDate.now();
        Benutzer uw = benutzer.findByKennungIgnoreCase("uw1").orElse(null);
        int anzahl = 0;
        for (int i = 0; i < 92; i++) {
            LocalDate eingang = heute.minusDays(3 + z.nextInt(690));
            Vermittler v = vm.get(z.nextInt(vm.size()));
            Anfrage a = new Anfrage();
            a.setRahmenpolice(Nummern.rahmenpolice(9_998_001L + i));
            a.setFlottenname("Demo " + NAMEN[i % NAMEN.length] + (i >= NAMEN.length ? " " + (i / NAMEN.length + 1) : ""));
            a.setVermittler(v);
            a.setBranche(BRANCHEN[z.nextInt(BRANCHEN.length)]);
            int fahrzeuge = 10 + (int) Math.round(Math.pow(z.nextDouble(), 2) * 140);
            a.setAnzahlFlottenrisiken(fahrzeuge);
            a.setEingangsdatum(eingang);
            a.setQuelle(Anfrage.Quelle.MANUELL);
            a.setZustaendig(uw);
            LocalDate beginn = z.nextInt(100) < 50 ? LocalDate.of(eingang.getYear() + 1, 1, 1)
                    : eingang.plusMonths(1 + z.nextInt(4)).withDayOfMonth(1);
            a.setVersicherungsbeginn(beginn);
            int vv = z.nextInt(100);
            a.setVorversicherer(vv < 35 ? VORVERSICHERER[0] : vv < 92 ? VORVERSICHERER[1 + z.nextInt(5)] : null);
            BigDecimal preis = BigDecimal.valueOf(fahrzeuge * (550 + z.nextInt(900))).setScale(2, RoundingMode.HALF_UP);

            // Statusverlauf je nach Alter der Anfrage
            long alter = java.time.temporal.ChronoUnit.DAYS.between(eingang, heute);
            List<AnfrageStatus> weg = new ArrayList<>(List.of(AnfrageStatus.EINGEGANGEN));
            List<LocalDateTime> zeiten = new ArrayList<>(List.of(eingang.atTime(9, 0)));
            LocalDateTime t = eingang.atTime(9, 0);
            int r = z.nextInt(100);
            if (z.nextInt(100) < 30 || (alter < 10 && r < 40)) {
                t = t.plusDays(1 + z.nextInt(4));
                weg.add(AnfrageStatus.DATEN_ANGEFORDERT);
                zeiten.add(t);
            }
            boolean abgabe = alter > 12 ? r >= 12 : r >= 70;
            if (alter > 12 && r < 12) {
                t = t.plusDays(2 + z.nextInt(5));
                weg.add(AnfrageStatus.ABGABE_ABGELEHNT);
                zeiten.add(t);
            } else if (abgabe) {
                t = t.plusDays(2 + z.nextInt(Math.max(3, (int) Math.min(18, alter - 1))));
                if (t.toLocalDate().isAfter(heute)) {
                    t = heute.minusDays(1).atTime(14, 0);
                }
                weg.add(AnfrageStatus.ANGEBOT_ABGEGEBEN);
                zeiten.add(t);
                LocalDateTime ergebnis = t.plusDays(10 + z.nextInt(35));
                if (!ergebnis.toLocalDate().isAfter(heute)) {
                    int e = z.nextInt(100);
                    boolean umstellung = Merkmale.segment(a.getVorversicherer()) == Merkmale.Segment.UMSTELLUNG;
                    int schwelle = umstellung ? 58 : preis.compareTo(new BigDecimal("50000")) > 0 ? 30 : 42;
                    AnfrageStatus ziel = e < schwelle ? AnfrageStatus.ANGENOMMEN
                            : e < 85 ? AnfrageStatus.NICHT_ANGENOMMEN : AnfrageStatus.KEINE_RUECKMELDUNG;
                    weg.add(ziel);
                    zeiten.add(ergebnis);
                }
            }
            AnfrageStatus status = weg.get(weg.size() - 1);
            a.setStatus(status);
            if (status != AnfrageStatus.EINGEGANGEN && a.getVorversicherer() == null) {
                a.setVorversicherer("Sonstige");
            }
            if (weg.contains(AnfrageStatus.ANGEBOT_ABGEGEBEN)) {
                a.setAngebotspreis(preis);
            }
            if (status == AnfrageStatus.NICHT_ANGENOMMEN && z.nextInt(100) < 85) {
                List<Ergebnisgrund> g = Ergebnisgrund.fuer(status);
                a.setErgebnisGrund(preis.compareTo(new BigDecimal("40000")) > 0 && z.nextBoolean()
                        ? Ergebnisgrund.PREIS : g.get(z.nextInt(g.size())));
            }
            if (status == AnfrageStatus.ABGABE_ABGELEHNT) {
                List<Ergebnisgrund> g = Ergebnisgrund.fuer(status);
                a.setErgebnisGrund(g.get(z.nextInt(g.size())));
            }
            if (status == AnfrageStatus.ANGENOMMEN) {
                a.setWeiterleitungKuAm(zeiten.get(zeiten.size() - 1).toLocalDate().plusDays(2));
            }
            a.gestempelt("demo");
            a.setBemerkungIntern("Erfundener Demo-Datensatz für das Reporting");
            a = anfragen.save(a);
            jdbc.update("update anfrage set angelegt_am = ?, geaendert_am = ? where id = ?", eingang.atTime(9, 0),
                    zeiten.get(zeiten.size() - 1), a.getId());
            for (int k = 0; k < weg.size(); k++) {
                StatusEintrag e = statusHistorie.save(new StatusEintrag(a.getId(), weg.get(k), "uw1",
                        k == 0 ? "Neuanlage (Demo)" : null));
                jdbc.update("update anfrage_status_historie set zeitpunkt = ? where id = ?", zeiten.get(k), e.getId());
            }
            anzahl++;
        }
        return anzahl;
    }

    // ------------------------------------------------------------------ Sanierung

    private int massnahmen(List<Vermittler> vm, Random z) {
        Aktionsrunde runde = runden.findByJahr(JAHR).orElse(null);
        if (runde == null) {
            return 0;
        }
        List<Grund> katalog = gruende.findByJahrOrderByAktionstypAscBereichAscNeinAscSortierungAscTextAsc(JAHR);
        Benutzer sb = benutzer.findByKennungIgnoreCase("uw1").orElse(null);
        LocalDateTime start = LocalDate.of(JAHR, 9, 1).atTime(8, 0);
        LocalDate heute = LocalDate.now();
        Aktionstyp[] aktionen = {Aktionstyp.SANIERUNG, Aktionstyp.SANIERUNG, Aktionstyp.SANIERUNG_MIT_IBAP,
                Aktionstyp.IBAP_EINFUEHRUNG, Aktionstyp.BAP, Aktionstyp.IBAP_ANKUENDIGUNG, Aktionstyp.KEINE_AKTION};
        int anzahl = 0;
        for (int i = 0; i < 30; i++) {
            Vermittler v = vm.get(i % vm.size());
            Rahmenvertrag rv = new Rahmenvertrag();
            rv.setRahmenpolice(Nummern.rahmenpolice(9_997_001L + i));
            rv.setKundeName("Demo " + NAMEN[(i * 7) % NAMEN.length] + " Bestand " + (i + 1));
            rv.setKundenNr(String.valueOf(71_000_000L + i));
            rv.setVermittler(v);
            rv.setStatus("AKTIV");
            rv.setHauptfaelligkeit("01.01");
            rv.setBeginn(LocalDate.of(2018 + i % 5, 1, 1));
            rv.setTarifart("40907 Flottentarif 2023");
            rv = vertraege.save(rv);
            Aktionstyp a = aktionen[z.nextInt(aktionen.length)];
            Massnahme m = new Massnahme(JAHR, rv, a, "demo");
            m.setSachbearbeiter(sb);
            m.setMitwirkerNr(v.getVermittlerNr());
            m.setUmsetzungZum(LocalDate.of(JAHR + 1, 1, 1));
            standardgruende(m, katalog);
            BigDecimal jbb = BigDecimal.valueOf(25_000 + z.nextInt(260_000));
            int sq = 70 + z.nextInt(60);
            m.setRentaJbbEinjahr(jbb);
            m.setRentaVbEinjahr(jbb.multiply(new BigDecimal("0.95")).setScale(2, RoundingMode.HALF_UP));
            m.setRentaVbMehrjahre(jbb.multiply(new BigDecimal("2.8")).setScale(2, RoundingMode.HALF_UP));
            m.setRentaSqEinjahr(BigDecimal.valueOf(sq));
            m.setRentaSqMehrjahre(BigDecimal.valueOf(sq - 5 + z.nextInt(10)));
            m.setRentaSqMehrjahreJahre("2023–2025");
            m.setRentaBezugsjahr(2025);
            m.setRentaErgebnisStorno(jbb.multiply(BigDecimal.valueOf(sq - 100)).movePointLeft(2)
                    .setScale(2, RoundingMode.HALF_UP));
            if (a.sanierung()) {
                m.setSanZuschlag(BigDecimal.valueOf(10 + 5 * z.nextInt(3)));
            }
            if (a.ibapUmsetzung()) {
                m.setIbapuZuschlag(BigDecimal.valueOf(8 + z.nextInt(5)));
            }
            Ergebnisrechner.rechnen(m, runde);
            if (m.getGesamtergebnis() != null) {
                // urspruengliche Erwartung der Sparte, etwas ueber oder unter dem gerechneten Ergebnis
                m.setRentaErwartungEuro(m.getGesamtergebnis().multiply(BigDecimal.valueOf(0.85 + z.nextInt(35) / 100.0))
                        .setScale(0, RoundingMode.HALF_UP));
            }
            LocalDateTime angelegt = start.plusDays(z.nextInt(10));
            List<MassnahmeStatus> weg = new ArrayList<>(List.of(MassnahmeStatus.OFFEN));
            List<LocalDateTime> zeiten = new ArrayList<>(List.of(angelegt));
            if (a != Aktionstyp.KEINE_AKTION) {
                LocalDateTime t = angelegt.plusDays(5 + z.nextInt(15));
                weg.add(MassnahmeStatus.IN_BEARBEITUNG);
                zeiten.add(t);
                if (z.nextInt(100) < 85) {
                    t = t.plusDays(3 + z.nextInt(14));
                    weg.add(MassnahmeStatus.WEITERGABE_VERTRIEB);
                    zeiten.add(t);
                    m.setWeitergabeVertriebAm(t);
                    m.setRueckmeldeDatum(t.toLocalDate().plusDays(28));
                    int r = z.nextInt(100);
                    LocalDateTime antwort = t.plusDays(4 + z.nextInt(30));
                    if (r < 72 && !antwort.toLocalDate().isAfter(heute)) {
                        Rueckmeldung rm = r < 38 ? Rueckmeldung.ZUSTIMMUNG : r < 50 ? Rueckmeldung.ALTERNATIVE
                                : r < 60 ? Rueckmeldung.ABLEHNUNG : r < 67 ? Rueckmeldung.KUENDIGUNG_KUNDE
                                : Rueckmeldung.RUECKFRAGE;
                        m.setRueckmeldung(rm);
                        m.setRueckmeldungAm(antwort);
                        m.setRueckmeldungQuelle(z.nextInt(100) < 35 ? Massnahme.Quelle.VERMITTLER
                                : Massnahme.Quelle.SACHBEARBEITUNG);
                        if (rm.entscheidend() && antwort.plusDays(5).toLocalDate().isBefore(heute)) {
                            if (rm == Rueckmeldung.KUENDIGUNG_KUNDE || rm == Rueckmeldung.ABLEHNUNG) {
                                kuendigen(m, katalog, rm == Rueckmeldung.KUENDIGUNG_KUNDE ? Grund.Kuendigung.KUNDE
                                        : Grund.Kuendigung.WUERTT_WIDERSPRUCH);
                                Ergebnisrechner.rechnen(m, runde);
                            }
                            m.setRueckmeldungUebernommen(true);
                            weg.add(MassnahmeStatus.ERLEDIGT);
                            zeiten.add(antwort.plusDays(3));
                            m.setErledigtAm(antwort.plusDays(3));
                            if (z.nextInt(100) < 60 && antwort.plusDays(10).toLocalDate().isBefore(heute)) {
                                weg.add(MassnahmeStatus.GESCHLOSSEN);
                                zeiten.add(antwort.plusDays(10));
                            }
                        }
                    }
                }
            }
            m.setStatus(weg.get(weg.size() - 1));
            m = massnahmen.save(m);
            jdbc.update("update massnahme set angelegt_am = ?, geaendert_am = ? where id = ?", angelegt,
                    zeiten.get(zeiten.size() - 1), m.getId());
            for (int k = 0; k < weg.size(); k++) {
                Historie h = historie.save(new Historie(m.getId(), weg.get(k), "uw1", k == 0 ? "IMPORT" : "UI",
                        k == 0 ? "angelegt (Demo)" : null));
                jdbc.update("update massnahme_status_historie set zeitpunkt = ? where id = ?", zeiten.get(k), h.getId());
            }
            // Budget, Abweichungen und Bot
            if (m.getGesamtergebnis() != null && z.nextInt(100) < 35) {
                verwendungen.save(new MassnahmeBudget(m.getId(), Budgetart.RD_VD,
                        BigDecimal.valueOf(1_000 + 500L * z.nextInt(12)), "Entgegenkommen beim Zuschlag (Demo)", "uw1"));
                if (z.nextInt(100) < 30) {
                    verwendungen.save(new MassnahmeBudget(m.getId(), Budgetart.DIREKTIONSBEAUFTRAGTER,
                            BigDecimal.valueOf(2_000 + 500L * z.nextInt(8)), "Freigabe Direktionsbeauftragter (Demo)",
                            "uw1"));
                }
            }
            if (m.getRentaErwartungEuro() != null && z.nextInt(100) < 45) {
                Abweichungsgrund[] g = Abweichungsgrund.values();
                abweichungen.save(new MassnahmeAbweichung(m.getId(), g[z.nextInt(g.length)],
                        BigDecimal.valueOf(500L * (1 + z.nextInt(10))), "Erläuterung (Demo)", "uw1"));
            }
            if (m.getStatus() == MassnahmeStatus.GESCHLOSSEN || m.getStatus() == MassnahmeStatus.ERLEDIGT) {
                int b = z.nextInt(100);
                if (b < 75) {
                    LocalDateTime exp = m.getErledigtAm().plusDays(1);
                    Hostauftrag h = new Hostauftrag(m.getId(), java.util.UUID.randomUUID().toString(), "SANDRA", exp,
                            "{}");
                    h.setStatus(m.getStatus() == MassnahmeStatus.GESCHLOSSEN ? Hostauftrag.Status.IMPORT_OK
                            : b < 15 ? Hostauftrag.Status.IMPORT_FEHLER : Hostauftrag.Status.EXPORTIERT);
                    if (h.getStatus() != Hostauftrag.Status.EXPORTIERT) {
                        h.setRueckmeldungZeit(exp.plusHours(3));
                    }
                    host.save(h);
                }
            }
            anzahl++;
        }
        for (String oe : List.of("WV RD Süd", "WV RD Nord", "Makler VD Mitte", "Makler VD West")) {
            Vertriebsbudget b = new Vertriebsbudget(JAHR, Budgetart.RD_VD);
            b.setOrganisationseinheit(oe);
            b.setBetrag(BigDecimal.valueOf(oe.startsWith("WV") ? 15_000 : 20_000));
            b.setGeaendertVon("demo");
            budgets.save(b);
        }
        for (Vertriebsweg w : List.of(Vertriebsweg.MAKLER, Vertriebsweg.AUSSENDIENST)) {
            Vertriebsbudget b = new Vertriebsbudget(JAHR, Budgetart.DIREKTIONSBEAUFTRAGTER);
            b.setVertriebsweg(w);
            b.setBetrag(BigDecimal.valueOf(10_000));
            b.setGeaendertVon("demo");
            budgets.save(b);
        }
        return anzahl;
    }

    /** Standard-Ja-Gruende je aktivem Bereich, wie beim Anlegen im Modul Sanierung. */
    private static void standardgruende(Massnahme m, List<Grund> katalog) {
        for (Bereich b : Bereich.values()) {
            if (!m.getAktionstyp().aktiv(b)) {
                continue;
            }
            katalog.stream().filter(g -> g.getAktionstyp() == m.getAktionstyp() && g.getBereich() == b && !g.isNein()
                            && g.isStandard() && !g.istKuendigung()).findFirst()
                    .or(() -> katalog.stream().filter(g -> g.getAktionstyp() == m.getAktionstyp()
                            && g.getBereich() == b && !g.isNein() && !g.istKuendigung() && !g.isFachlichLeer()).findFirst())
                    .ifPresent(g -> setzen(m, b, g));
        }
    }

    private static void kuendigen(Massnahme m, List<Grund> katalog, Grund.Kuendigung art) {
        for (Bereich b : Bereich.values()) {
            if (!m.getAktionstyp().aktiv(b)) {
                continue;
            }
            var g = katalog.stream().filter(x -> x.getAktionstyp() == m.getAktionstyp() && x.getBereich() == b
                    && !x.isNein() && x.getKuendigung() == art).findFirst()
                    .or(() -> katalog.stream().filter(x -> x.getAktionstyp() == m.getAktionstyp() && x.getBereich() == b
                            && !x.isNein() && x.istKuendigung()).findFirst());
            if (g.isPresent()) {
                setzen(m, b, g.get());
                return;
            }
        }
    }

    private static void setzen(Massnahme m, Bereich b, Grund g) {
        switch (b) {
            case SANIERUNG -> m.setSanGrund(g);
            case IBAP_KLAUSEL -> m.setIbapkGrund(g);
            case IBAP_UMSETZUNG -> m.setIbapuGrund(g);
        }
    }
}

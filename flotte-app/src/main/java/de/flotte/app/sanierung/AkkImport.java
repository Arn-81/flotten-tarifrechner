package de.flotte.app.sanierung;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Function;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import de.flotte.app.plattform.AktuellerBenutzer;
import de.flotte.app.plattform.Audit;
import de.flotte.app.plattform.Fehler;
import de.flotte.app.stammdaten.Rahmenvertrag;
import de.flotte.app.stammdaten.RahmenvertragRepository;
import de.flotte.app.stammdaten.Vermittler;
import de.flotte.app.stammdaten.VermittlerRepository;

/**
 * Jaehrlicher Aktionsimport aus der AKK-Excel (bisher modAktionsimportExcel). Spalten werden ueber ihre Ueberschrift
 * erkannt – sowohl die Namen der bisherigen Importdatei (tblImportdaten, tblMailtermineHauptfaelligkeit) als auch die
 * des Konzepts „Excel-Aktionsimport“ (01_Importdaten, 02_Renta, 03_MailEinstellung). Alle Blaetter mit einer Spalte
 * „Rahmenpolice“ werden je Rahmenpolice zusammengefuehrt.
 *
 * <p>Regeln: leere Zelle = keine Aenderung, {@code #NULL#} = Wert loeschen. Keine Massnahme im Jahr → anlegen;
 * vorhandene Massnahme „keine Aktion“ oder „Sammelabrechnung“ → auf die Zielaktion umstellen; gleiche Aktion →
 * aktualisieren; andere Aktion oder bereits entschieden → Konflikt (bleibt unveraendert).
 *
 * <p>Pruefen und Uebernehmen laufen durch denselben Code; die Pruefung wird am Ende zurueckgerollt. Die Vorschau zeigt
 * daher genau das, was die Uebernahme tun wuerde.
 */
@Service
public class AkkImport {

    public static final String NULL = "#NULL#";
    private static final DateTimeFormatter DE = DateTimeFormatter.ofPattern("d.M.yyyy");

    public enum Modus { ERSTIMPORT_AKTIONSSTART, NACHPFLEGE_BESTEHENDER_MASSNAHMEN }

    public enum ZeilenStatus {
        NEU("Neue Maßnahme"), UMSTELLEN("Aktion wird umgestellt"), AKTUALISIEREN("Werte werden aktualisiert"),
        UNVERAENDERT("Keine Änderung"), KONFLIKT("Konflikt – bleibt unverändert"), FEHLER("Fehler – wird nicht übernommen");

        private final String bezeichnung;

        ZeilenStatus(String bezeichnung) {
            this.bezeichnung = bezeichnung;
        }

        public String bezeichnung() {
            return bezeichnung;
        }

        boolean wirdUebernommen() {
            return this == NEU || this == UMSTELLEN || this == AKTUALISIEREN;
        }
    }

    public record Zeile(String blatt, int zeile, String rahmenpolice, String kunde, ZeilenStatus status, String aktion,
                        List<String> aenderungen, List<String> meldungen) {
    }

    public record Ergebnis(boolean uebernommen, String datei, int jahr, Modus modus, Map<ZeilenStatus, Integer> anzahl,
                           List<Zeile> zeilen, List<String> hinweise, List<String> unbekannteSpalten) {
    }

    /** Erkannte Spalte. */
    enum Typ { TEXT, ZAHL, PROZENT, DATUM, JANEIN }

    /**
     * Spalten, die in eine Massnahme geschrieben werden. Die erste Bezeichnung ist der Name der bisherigen Importdatei
     * bzw. des Access-Felds, danach Klartext-Varianten.
     */
    enum Feld {
        UMSETZUNG_ZUM(Typ.DATUM, Massnahme::getUmsetzungZum, (m, v) -> m.setUmsetzungZum((LocalDate) v),
                "Umsetzung zum", "UmsetzungZum"),
        SAN_ZUSCHLAG(Typ.PROZENT, Massnahme::getSanZuschlag, (m, v) -> m.setSanZuschlag((BigDecimal) v),
                "Zuschlag Sanierung/BAP %", "SanierungBapZuschlagProzent", "Zuschlag Sanierung"),
        IBAPU_ZUSCHLAG(Typ.PROZENT, Massnahme::getIbapuZuschlag, (m, v) -> m.setIbapuZuschlag((BigDecimal) v),
                "Zuschlag iBAP-Umsetzung %", "IbapUmsetzungZuschlagProzent", "Zuschlag iBAP"),
        SAN_KH_SB(Typ.ZAHL, Massnahme::getSanKhSb, (m, v) -> m.setSanKhSb((BigDecimal) v),
                "SB KH €", "SanierungBapKhSbEuro", "KH SB"),
        SAN_VK_SB(Typ.ZAHL, Massnahme::getSanVkSb, (m, v) -> m.setSanVkSb((BigDecimal) v),
                "SB Vollkasko €", "SanierungBapVkSbEuro", "VK SB", "Vollkasko SB"),
        SAN_TK_SB(Typ.ZAHL, Massnahme::getSanTkSb, (m, v) -> m.setSanTkSb((BigDecimal) v),
                "SB Teilkasko €", "SanierungBapTkSbEuro", "TK SB", "Teilkasko SB"),
        SAN_SCHADENRUECKKAUF(Typ.ZAHL, Massnahme::getSanSchadenrueckkauf,
                (m, v) -> m.setSanSchadenrueckkauf((BigDecimal) v), "Schadenrückkauf €",
                "SanierungBapSchadenrueckkaufEuro", "Schadenrueckkauf"),
        SAN_ERSPARNIS_KH(Typ.ZAHL, Massnahme::getSanErsparnisKhSb, (m, v) -> m.setSanErsparnisKhSb((BigDecimal) v),
                "Ersparnis SB KH €", "SanierungBapErsparnisKhSbEuro"),
        SAN_ERSPARNIS_KASKO(Typ.ZAHL, Massnahme::getSanErsparnisKaskoSb,
                (m, v) -> m.setSanErsparnisKaskoSb((BigDecimal) v), "Ersparnis SB Kasko €",
                "SanierungBapErsparnisKaskoSbEuro"),
        SAN_GEWINNBETEILIGUNG(Typ.JANEIN, Massnahme::isSanGewinnbeteiligung,
                (m, v) -> m.setSanGewinnbeteiligung(Boolean.TRUE.equals(v)), "Gewinnbeteiligung",
                "SanierungBapGewinnbeteiligung"),
        SAMMELABRECHNUNG(Typ.JANEIN, Massnahme::isSammelabrechnung,
                (m, v) -> m.setSammelabrechnung(Boolean.TRUE.equals(v)), "Sammelabrechnung",
                "SammelabrechnungVereinbaren"),
        RENTA_JBB(Typ.ZAHL, Massnahme::getRentaJbbEinjahr, (m, v) -> m.setRentaJbbEinjahr((BigDecimal) v),
                "JBB €", "JbbEinJahrEuro", "JBB"),
        RENTA_VB_EIN(Typ.ZAHL, Massnahme::getRentaVbEinjahr, (m, v) -> m.setRentaVbEinjahr((BigDecimal) v),
                "Verdienter Beitrag 1 Jahr €", "VerdienterBeitragEinJahrEuro"),
        RENTA_VB_MEHR(Typ.ZAHL, Massnahme::getRentaVbMehrjahre, (m, v) -> m.setRentaVbMehrjahre((BigDecimal) v),
                "Verdienter Beitrag mehrere Jahre €", "VerdienterBeitragMehrereJahreEuro"),
        RENTA_SQ_EIN(Typ.PROZENT, Massnahme::getRentaSqEinjahr, (m, v) -> m.setRentaSqEinjahr((BigDecimal) v),
                "Schadenquote 1 Jahr %", "SchadenquoteEinJahrProzent"),
        RENTA_SQ_MEHR(Typ.PROZENT, Massnahme::getRentaSqMehrjahre, (m, v) -> m.setRentaSqMehrjahre((BigDecimal) v),
                "Schadenquote mehrere Jahre %", "SchadenquoteMehrereJahreProzent"),
        RENTA_SQ_MEHR_JAHRE(Typ.TEXT, Massnahme::getRentaSqMehrjahreJahre,
                (m, v) -> m.setRentaSqMehrjahreJahre((String) v), "Schadenquote mehrere Jahre (Zeitraum)",
                "SchadenquoteMehrereJahreszahlen"),
        RENTA_AUFWAND_EIN(Typ.ZAHL, Massnahme::getRentaAufwandEinjahr,
                (m, v) -> m.setRentaAufwandEinjahr((BigDecimal) v), "Schadenaufwand 1 Jahr €",
                "SchadenaufwendungenEinJahrEuro"),
        RENTA_AUFWAND_MEHR(Typ.ZAHL, Massnahme::getRentaAufwandMehrjahre,
                (m, v) -> m.setRentaAufwandMehrjahre((BigDecimal) v), "Schadenaufwand mehrere Jahre €",
                "SchadenaufwendungenMehrereJahreEuro"),
        RENTA_ERWARTUNG_PROZENT(Typ.PROZENT, Massnahme::getRentaErwartungProzent,
                (m, v) -> m.setRentaErwartungProzent((BigDecimal) v), "Erwartung Sparte %",
                "ErwartungSparteinProzentUrspruenglich", "ErwartungSparteInProzentUrspruenglich"),
        RENTA_ERWARTUNG_EURO(Typ.ZAHL, Massnahme::getRentaErwartungEuro,
                (m, v) -> m.setRentaErwartungEuro((BigDecimal) v), "Erwartung Sparte €",
                "ErwartungSparteinEuroUrspruenglich", "ErwartungSparteInEuroUrspruenglich"),
        RENTA_STORNO(Typ.ZAHL, Massnahme::getRentaErgebnisStorno, (m, v) -> m.setRentaErgebnisStorno((BigDecimal) v),
                "Ergebnis bei Storno €", "ErgebnisStornoEuro"),
        RUECKMELDE_DATUM(Typ.DATUM, Massnahme::getRueckmeldeDatum, (m, v) -> m.setRueckmeldeDatum((LocalDate) v),
                "Rückmeldung bis", "MailRueckmeldeDatum"),
        ERINNERUNG_DATUM(Typ.DATUM, Massnahme::getErinnerungDatum, (m, v) -> m.setErinnerungDatum((LocalDate) v),
                "Rückmeldung nach Erinnerung bis", "MailRueckmeldeErinnerungDatum");

        final Typ typ;
        final Function<Massnahme, Object> lesen;
        final BiConsumer<Massnahme, Object> schreiben;
        final String[] namen;

        Feld(Typ typ, Function<Massnahme, Object> lesen, BiConsumer<Massnahme, Object> schreiben, String... namen) {
            this.typ = typ;
            this.lesen = lesen;
            this.schreiben = schreiben;
            this.namen = namen;
        }
    }

    /** Gruende-Spalten: Text wie im Gruende-Katalog des Jahres und der Aktion. */
    private static final Map<String, Object[]> GRUND_SPALTEN = new LinkedHashMap<>();
    /** Uebrige erkannte Spalten (Schluessel und Kontext). */
    private static final Map<String, String> SONDER_SPALTEN = new HashMap<>();
    private static final Map<String, Feld> FELD_SPALTEN = new HashMap<>();

    static {
        grundSpalte(Bereich.SANIERUNG, false, "SanierungBapGruende", "Grund Sanierung/BAP");
        grundSpalte(Bereich.SANIERUNG, true, "SanierungBapNeinGruende", "Nein-Grund Sanierung/BAP");
        grundSpalte(Bereich.IBAP_KLAUSEL, false, "IbapKlauselGruende", "Grund iBAP-Klausel");
        grundSpalte(Bereich.IBAP_KLAUSEL, true, "IbapKlauselNeinGruende", "Nein-Grund iBAP-Klausel");
        grundSpalte(Bereich.IBAP_UMSETZUNG, false, "IbapUmsetzungGruende", "Grund iBAP-Umsetzung");
        grundSpalte(Bereich.IBAP_UMSETZUNG, true, "IbapUmsetzungNeinGruende", "Nein-Grund iBAP-Umsetzung");
        sonder("RAHMENPOLICE", "Rahmenpolice", "Rahmenpolicen-Nr", "RahmenpoliceNr", "Rahmenvertrag");
        sonder("MASSNAHME_ID", "MassnahmeID", "Maßnahme-Nr");
        sonder("AKTION", "ZielAktion", "ZielAktionID", "Aktion", "AktionID", "AdminAktion");
        sonder("ZUSCHLAG", "Zuschlag");
        sonder("BEMERKUNG", "Bemerkung", "DatensatzBemerkung", "InterneBemerkung");
        sonder("SIGNATUR", "MailAnsprechpartnerSignatur", "Signatur");
        sonder("KUNDEN_NR", "VnKdNr", "Kunden-Nr.", "KundenNr");
        sonder("KUNDE", "VnName", "Kunde", "VN-Name");
        sonder("VERMITTLER", "VermittlerNummer", "Vermittler-Nr.", "VermittlerNr");
        sonder("HF", "Hauptfaelligkeit", "Hauptfälligkeit");
        sonder("ZUSAETZLICH", "ZusaetzlicheMassnahme", "Zusätzliche Maßnahme");
        sonder("BEZUGSJAHR", "JbbEinJahreszahl", "Bezugsjahr");
        for (Feld f : Feld.values()) {
            for (String n : f.namen) {
                FELD_SPALTEN.put(norm(n), f);
            }
        }
    }

    private static void grundSpalte(Bereich b, boolean nein, String... namen) {
        for (String n : namen) {
            GRUND_SPALTEN.put(norm(n), new Object[] {b, nein, namen[1]});
        }
    }

    private static void sonder(String schluessel, String... namen) {
        for (String n : namen) {
            SONDER_SPALTEN.put(norm(n), schluessel);
        }
    }

    private final MassnahmeRepository massnahmen;
    private final MassnahmeDienst dienst;
    private final RahmenvertragRepository vertraege;
    private final VermittlerRepository vermittler;
    private final AktuellerBenutzer aktuell;
    private final Audit audit;
    private final TransactionTemplate tx;

    public AkkImport(MassnahmeRepository massnahmen, MassnahmeDienst dienst, RahmenvertragRepository vertraege,
                     VermittlerRepository vermittler, AktuellerBenutzer aktuell, Audit audit, TransactionTemplate tx) {
        this.massnahmen = massnahmen;
        this.dienst = dienst;
        this.vertraege = vertraege;
        this.vermittler = vermittler;
        this.aktuell = aktuell;
        this.audit = audit;
        this.tx = tx;
    }

    // ------------------------------------------------------------------ Pruefen / Uebernehmen

    public Ergebnis pruefen(byte[] datei, String name, int standardJahr) {
        return tx.execute(s -> {
            Ergebnis e = verarbeiten(datei, name, standardJahr, false);
            s.setRollbackOnly();
            return e;
        });
    }

    public Ergebnis uebernehmen(byte[] datei, String name, int standardJahr) {
        return tx.execute(s -> {
            Ergebnis e = verarbeiten(datei, name, standardJahr, true);
            audit.ereignis("AKK_IMPORT", 0L, "UEBERNOMMEN", name + ": " + e.anzahl());
            return e;
        });
    }

    private Ergebnis verarbeiten(byte[] datei, String name, int standardJahr, boolean echt) {
        Mappe mappe = lesen(datei);
        int jahr = mappe.parameter.containsKey("importjahr") || mappe.parameter.containsKey("aktionsjahr")
                ? ganzzahl(Optional.ofNullable(mappe.parameter.get("importjahr")).orElse(mappe.parameter.get("aktionsjahr")))
                : standardJahr;
        dienst.runde(jahr);
        Modus modus = Optional.ofNullable(mappe.parameter.get("importmodus")).map(String::trim).filter(x -> !x.isEmpty())
                .map(x -> {
                    try {
                        return Modus.valueOf(x.toUpperCase(Locale.ROOT));
                    } catch (IllegalArgumentException ex) {
                        throw new Fehler.Unzulaessig("ImportModus „" + x + "“ ist unbekannt. Erlaubt: "
                                + List.of(Modus.values()));
                    }
                }).orElse(Modus.ERSTIMPORT_AKTIONSSTART);
        String allgemein = mappe.parameter.get("allgemeineimportbemerkung");
        Integer bezugsjahr = mappe.parameter.containsKey("jbbeinjahreszahl")
                ? ganzzahl(mappe.parameter.get("jbbeinjahreszahl")) : null;
        if (mappe.zeilen.isEmpty()) {
            throw new Fehler.Unzulaessig("In der Datei wurde keine Tabelle mit einer Spalte „Rahmenpolice“ gefunden.");
        }
        List<Zeile> ergebnis = new ArrayList<>();
        Map<ZeilenStatus, Integer> anzahl = new EnumMap<>(ZeilenStatus.class);
        for (Datensatz d : mappe.zeilen.values()) {
            Zeile z = zeile(d, jahr, modus, allgemein, bezugsjahr, mappe.mailtermine, echt);
            ergebnis.add(z);
            anzahl.merge(z.status(), 1, Integer::sum);
        }
        List<String> hinweise = new ArrayList<>();
        hinweise.add("Jahr " + jahr + ", Modus " + (modus == Modus.ERSTIMPORT_AKTIONSSTART
                ? "Erstimport (Aktionsstart)" : "Nachpflege bestehender Maßnahmen") + ".");
        if (!mappe.mailtermine.isEmpty()) {
            hinweise.add("Rückmeldetermine je Hauptfälligkeit: " + mappe.mailtermine.size() + " Einträge erkannt.");
        }
        return new Ergebnis(echt, name, jahr, modus, anzahl, ergebnis, hinweise, mappe.unbekannt);
    }

    private Zeile zeile(Datensatz d, int jahr, Modus modus, String allgemein, Integer bezugsjahr,
                        Map<String, LocalDate[]> mailtermine, boolean echt) {
        List<String> meldungen = new ArrayList<>();
        List<String> aenderungen = new ArrayList<>();
        String rp = d.text("RAHMENPOLICE");
        if (rp == null) {
            return new Zeile(d.blatt, d.zeile, "", "", ZeilenStatus.FEHLER, "", List.of(),
                    List.of("Rahmenpolice fehlt"));
        }
        // Zielaktion
        Aktionstyp ziel = null;
        String aktionText = d.text("AKTION");
        if (aktionText != null && !NULL.equals(aktionText)) {
            ziel = Aktionstyp.erkennen(aktionText).orElse(null);
            if (ziel == null) {
                meldungen.add("Aktion „" + aktionText + "“ ist unbekannt");
            }
        } else if (modus == Modus.ERSTIMPORT_AKTIONSSTART) {
            meldungen.add("Zielaktion fehlt (Pflicht beim Erstimport)");
        }
        // Rahmenvertrag
        Rahmenvertrag rv = vertraege.findByRahmenpolice(rp).orElse(null);
        if (rv == null) {
            rv = rahmenvertragAusKontext(d, rp, meldungen);
        }
        String kunde = rv != null ? rv.getKundeName() : Objects.toString(d.text("KUNDE"), "");
        if (!meldungen.isEmpty()) {
            return new Zeile(d.blatt, d.zeile, rp, kunde, ZeilenStatus.FEHLER, ziel == null ? "" : ziel.bezeichnung(),
                    List.of(), meldungen);
        }
        // Massnahme suchen
        boolean zusaetzlich = Boolean.TRUE.equals(janein(d.zelle("ZUSAETZLICH"), meldungen, "Zusätzliche Maßnahme"));
        Massnahme m = null;
        String idText = d.text("MASSNAHME_ID");
        if (idText != null) {
            m = massnahmen.findById((long) ganzzahl(idText)).orElse(null);
            if (m == null || m.getJahr() != jahr || !m.getRahmenvertrag().getRahmenpolice().equals(rp)) {
                meldungen.add("Maßnahme " + idText + " gehört nicht zu Rahmenpolice " + rp + " im Jahr " + jahr);
            }
        } else if (rv.getId() != null) {
            // Eindeutig ist eine Maßnahme erst über Rahmenpolice + Jahr + Aktion (Altdaten kennen mehrere je Jahr).
            List<Massnahme> vorhanden = massnahmen.findByJahrAndRahmenvertragIdOrderByIdAsc(jahr, rv.getId());
            final Aktionstyp gesucht = ziel;
            List<Massnahme> gleicheAktion = gesucht == null ? List.of()
                    : vorhanden.stream().filter(x -> x.getAktionstyp() == gesucht).toList();
            List<Massnahme> haupt = vorhanden.stream().filter(x -> !x.isZusaetzlich()).toList();
            if (gleicheAktion.size() > 1) {
                meldungen.add("Für " + rp + " gibt es " + jahr + " mehrere Maßnahmen „" + gesucht.bezeichnung()
                        + "“. Bitte die Spalte MassnahmeID füllen.");
            } else if (gleicheAktion.size() == 1) {
                m = gleicheAktion.get(0);
            } else if (zusaetzlich) {
                m = null;
            } else if (haupt.size() > 1) {
                meldungen.add("Für " + rp + " gibt es " + jahr + " mehrere Maßnahmen. Bitte die Spalte MassnahmeID füllen.");
            } else if (haupt.size() == 1) {
                m = haupt.get(0);
            }
        }
        ZeilenStatus status;
        if (m == null) {
            if (modus == Modus.NACHPFLEGE_BESTEHENDER_MASSNAHMEN) {
                meldungen.add("Nachpflege: Für " + rp + " gibt es im Jahr " + jahr + " keine Maßnahme");
            }
            status = ZeilenStatus.NEU;
        } else if (!m.getStatus().bearbeitbar()) {
            return new Zeile(d.blatt, d.zeile, rp, kunde, ZeilenStatus.KONFLIKT, m.getAktionstyp().bezeichnung(),
                    List.of(), List.of("Maßnahme ist bereits " + m.getStatus().bezeichnung()));
        } else if (ziel != null && ziel != m.getAktionstyp()) {
            if (m.getAktionstyp() == Aktionstyp.KEINE_AKTION || m.getAktionstyp() == Aktionstyp.SAMMELABRECHNUNG) {
                status = ZeilenStatus.UMSTELLEN;
            } else {
                return new Zeile(d.blatt, d.zeile, rp, kunde, ZeilenStatus.KONFLIKT, m.getAktionstyp().bezeichnung(),
                        List.of(), List.of("Vorhanden ist bereits „" + m.getAktionstyp().bezeichnung()
                        + "“, die Datei möchte „" + ziel.bezeichnung() + "“"));
            }
        } else {
            status = ZeilenStatus.AKTUALISIEREN;
        }
        if (!meldungen.isEmpty()) {
            return fehler(d, rp, kunde, ziel, meldungen);
        }
        Aktionstyp aktion = ziel != null ? ziel : m.getAktionstyp();

        // Werte lesen (ohne zu schreiben), damit Fehler die Zeile vollstaendig zurueckweisen
        List<String> hinweiseZeile = new ArrayList<>();
        Map<Feld, Object> werte = new LinkedHashMap<>();
        for (Map.Entry<Feld, Zelle> e : d.felder.entrySet()) {
            Object w = wert(e.getKey().typ, e.getValue(), meldungen, hinweiseZeile, e.getKey().namen[0]);
            if (w != Zelle.LEER) {
                werte.put(e.getKey(), w == NULL ? null : w);
            }
        }
        Zelle zuschlag = d.zelle("ZUSCHLAG");
        if (zuschlag != null) {
            Object w = wert(Typ.PROZENT, zuschlag, meldungen, hinweiseZeile, "Zuschlag");
            if (w != Zelle.LEER) {
                werte.put(aktion.sanierung() ? Feld.SAN_ZUSCHLAG : Feld.IBAPU_ZUSCHLAG, w == NULL ? null : w);
            }
        }
        LocalDate[] termine = rv.getHauptfaelligkeit() == null ? null : mailtermine.get(hfSchluessel(rv.getHauptfaelligkeit()));
        if (termine != null) {
            werte.putIfAbsent(Feld.RUECKMELDE_DATUM, termine[0]);
            if (termine[1] != null) {
                werte.putIfAbsent(Feld.ERINNERUNG_DATUM, termine[1]);
            }
        }
        List<Grund> katalog = dienst.gruende(jahr, aktion);
        Map<Bereich, Grund[]> gruende = new EnumMap<>(Bereich.class);
        for (Map.Entry<Object[], Zelle> e : d.gruende.entrySet()) {
            Bereich b = (Bereich) e.getKey()[0];
            boolean nein = (boolean) e.getKey()[1];
            String text = e.getValue().text;
            if (text == null) {
                continue;
            }
            Grund g = NULL.equals(text) ? null : katalog.stream().filter(x -> x.getBereich() == b && x.isNein() == nein
                    && norm(x.getText()).equals(norm(text))).findFirst().orElse(null);
            if (g == null && !NULL.equals(text)) {
                meldungen.add(e.getKey()[2] + ": „" + text + "“ gibt es für „" + aktion.bezeichnung() + "“ "
                        + jahr + " nicht");
                continue;
            }
            gruende.computeIfAbsent(b, x -> new Grund[2])[nein ? 1 : 0] = g;
            if (g == null) {
                gruende.get(b)[nein ? 1 : 0] = LOESCHEN;
            }
        }
        String signaturText = d.text("SIGNATUR");
        Massnahme.Signatur signatur = null;
        if (signaturText != null) {
            signatur = norm(signaturText).startsWith("team") ? Massnahme.Signatur.TEAM : Massnahme.Signatur.SACHBEARBEITUNG;
        }
        if (!meldungen.isEmpty()) {
            return fehler(d, rp, kunde, ziel, meldungen);
        }

        // Schreiben
        if (rv.getId() == null) {
            rv = vertraege.save(rv);
            aenderungen.add("Rahmenvertrag neu angelegt (" + rv.getKundeName() + ")");
        }
        if (m == null) {
            m = dienst.anlegen(jahr, rv, aktion, "AKK_IMPORT");
            m.setZusaetzlich(zusaetzlich);
            aenderungen.add("Maßnahme „" + aktion.bezeichnung() + "“ mit Standardgründen angelegt");
        } else if (status == ZeilenStatus.UMSTELLEN) {
            aenderungen.add("Aktion „" + m.getAktionstyp().bezeichnung() + "“ → „" + aktion.bezeichnung() + "“");
            dienst.aktionSetzen(m, aktion);
        }
        for (Map.Entry<Bereich, Grund[]> e : gruende.entrySet()) {
            for (int i = 0; i < 2; i++) {
                Grund g = e.getValue()[i];
                if (g == null) {
                    continue;
                }
                Grund neu = g == LOESCHEN ? null : g;
                if (!Objects.equals(m.grund(e.getKey(), i == 1), neu)) {
                    aenderungen.add(e.getKey().bezeichnung() + (i == 1 ? " (nein)" : "") + ": "
                            + (neu == null ? "leer" : neu.getText()));
                    m.setGrund(e.getKey(), i == 1, neu);
                }
            }
        }
        for (Map.Entry<Feld, Object> e : werte.entrySet()) {
            Object alt = e.getKey().lesen.apply(m);
            Object neu = e.getKey().typ == Typ.JANEIN && e.getValue() == null ? Boolean.FALSE : e.getValue();
            if (!gleich(alt, neu)) {
                aenderungen.add(e.getKey().namen[0] + ": " + anzeigen(alt) + " → " + anzeigen(neu));
                e.getKey().schreiben.accept(m, neu);
            }
        }
        if (bezugsjahr != null && !Objects.equals(m.getRentaBezugsjahr(), bezugsjahr)) {
            m.setRentaBezugsjahr(bezugsjahr);
        }
        if (signatur != null && signatur != m.getSignatur()) {
            aenderungen.add("Signatur: " + (signatur == Massnahme.Signatur.TEAM ? "Team" : "Sachbearbeitung"));
            m.setSignatur(signatur);
        }
        String bemerkung = d.text("BEMERKUNG");
        if (bemerkung != null && !NULL.equals(bemerkung)) {
            dienst.bemerken(m.getId(), "Import: " + bemerkung);
            aenderungen.add("Bemerkung: " + bemerkung);
        }
        if (allgemein != null && !allgemein.isBlank() && status == ZeilenStatus.NEU) {
            dienst.bemerken(m.getId(), "Import: " + allgemein.trim());
        }
        Ergebnisrechner.rechnen(m, dienst.runde(jahr));
        m.geaendert(aktuell.kennung());
        massnahmen.save(m);
        if (status == ZeilenStatus.AKTUALISIEREN && aenderungen.isEmpty()) {
            status = ZeilenStatus.UNVERAENDERT;
        }
        aenderungen.addAll(hinweiseZeile);
        if (echt && status.wirdUebernommen() && status != ZeilenStatus.NEU) {
            audit.ereignis(MassnahmeDienst.OBJEKT, m.getId(), "AKK_IMPORT", String.join("; ", aenderungen));
        }
        return new Zeile(d.blatt, d.zeile, rp, kunde, status, aktion.bezeichnung(), aenderungen, meldungen);
    }

    /** Markiert „Grund loeschen“ in der Gruende-Tabelle der Zeile. */
    private static final Grund LOESCHEN = new Grund();

    private static Zeile fehler(Datensatz d, String rp, String kunde, Aktionstyp ziel, List<String> meldungen) {
        return new Zeile(d.blatt, d.zeile, rp, kunde, ZeilenStatus.FEHLER, ziel == null ? "" : ziel.bezeichnung(),
                List.of(), meldungen);
    }

    private Rahmenvertrag rahmenvertragAusKontext(Datensatz d, String rp, List<String> meldungen) {
        String kunde = d.text("KUNDE");
        String vnr = d.text("VERMITTLER");
        if (kunde == null || vnr == null) {
            meldungen.add("Rahmenpolice " + rp + " ist nicht im Bestand (für die Neuanlage fehlen VnName und "
                    + "VermittlerNummer)");
            return null;
        }
        Vermittler v = vermittler.findByVermittlerNr(vnr.trim()).orElse(null);
        if (v == null) {
            meldungen.add("Rahmenpolice " + rp + " ist nicht im Bestand und Vermittler " + vnr + " ist unbekannt");
            return null;
        }
        Rahmenvertrag r = new Rahmenvertrag();
        r.setRahmenpolice(rp);
        r.setKundeName(kunde);
        r.setKundenNr(d.text("KUNDEN_NR"));
        r.setVermittler(v);
        r.setStatus("AKTIV");
        String hf = d.text("HF");
        if (hf != null) {
            r.setHauptfaelligkeit(hfSchluessel(hf));
        }
        return r;
    }

    // ------------------------------------------------------------------ Jahresanlage „keine Aktion“ (SAN-01)

    /** Legt fuer alle aktiven Rahmenvertraege ohne Massnahme im Jahr eine Massnahme „keine Aktion“ an. */
    public int jahresanlage(int jahr) {
        return tx.execute(s -> {
            dienst.runde(jahr);
            int n = 0;
            for (Rahmenvertrag rv : vertraege.findAll()) {
                if (!"AKTIV".equals(rv.getStatus())
                        || !massnahmen.findByJahrAndRahmenvertragIdAndZusaetzlichFalse(jahr, rv.getId()).isEmpty()) {
                    continue;
                }
                dienst.anlegen(jahr, rv, Aktionstyp.KEINE_AKTION, "JAHRESANLAGE");
                n++;
            }
            audit.ereignis("AKK_IMPORT", 0L, "JAHRESANLAGE", jahr + ": " + n + " Maßnahmen „keine Aktion“");
            return n;
        });
    }

    // ------------------------------------------------------------------ Vorlage

    /** Leere bzw. mit dem Bestand vorbelegte Importvorlage (Blaetter wie im Konzept). */
    public byte[] vorlage(int jahr) {
        return tx.execute(s -> {
            try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                CellStyle fett = wb.createCellStyle();
                Font f = wb.createFont();
                f.setBold(true);
                fett.setFont(f);
                Sheet h = wb.createSheet("00_Hinweise");
                String[][] hinweise = {
                        {"Parameter", "Wert", "Erläuterung"},
                        {"ImportModus", "ERSTIMPORT_AKTIONSSTART", "oder NACHPFLEGE_BESTEHENDER_MASSNAHMEN"},
                        {"ImportJahr", String.valueOf(jahr), "Aktionsjahr"},
                        {"AllgemeineImportBemerkung", "", "wird bei neuen Maßnahmen als Bemerkung gespeichert"},
                        {"", "", ""},
                        {"Regeln", "", "Leere Zelle = keine Änderung. #NULL# = Wert löschen. Prozent als Zahl (10 = 10 %)"
                                + " oder als Prozentformat."}};
                for (int i = 0; i < hinweise.length; i++) {
                    Row r = h.createRow(i);
                    for (int j = 0; j < 3; j++) {
                        r.createCell(j).setCellValue(hinweise[i][j]);
                    }
                }
                Sheet d = wb.createSheet("01_Importdaten");
                List<String> kopf = new ArrayList<>(List.of("Rahmenpolice", "ZielAktion", "VnKdNr", "VnName",
                        "VermittlerNummer", "Hauptfaelligkeit", "UmsetzungZum", "Zuschlag", "DatensatzBemerkung",
                        "SanierungBapGruende", "SanierungBapNeinGruende", "IbapKlauselGruende", "IbapKlauselNeinGruende",
                        "IbapUmsetzungGruende", "IbapUmsetzungNeinGruende", "SanierungBapKhSbEuro", "SanierungBapVkSbEuro",
                        "SanierungBapTkSbEuro", "SanierungBapSchadenrueckkaufEuro", "SanierungBapGewinnbeteiligung",
                        "Sammelabrechnung", "JbbEinJahrEuro", "VerdienterBeitragEinJahrEuro",
                        "VerdienterBeitragMehrereJahreEuro", "SchadenquoteEinJahrProzent",
                        "SchadenquoteMehrereJahreProzent", "SchadenquoteMehrereJahreszahlen",
                        "SchadenaufwendungenEinJahrEuro", "SchadenaufwendungenMehrereJahreEuro", "ErgebnisStornoEuro",
                        "MailRueckmeldeDatum", "MailRueckmeldeErinnerungDatum", "MailAnsprechpartnerSignatur"));
                Row k = d.createRow(0);
                for (int i = 0; i < kopf.size(); i++) {
                    Cell c = k.createCell(i);
                    c.setCellValue(kopf.get(i));
                    c.setCellStyle(fett);
                }
                int z = 1;
                for (Rahmenvertrag rv : vertraege.findAll()) {
                    if (!"AKTIV".equals(rv.getStatus())) {
                        continue;
                    }
                    Row r = d.createRow(z++);
                    r.createCell(0).setCellValue(rv.getRahmenpolice());
                    massnahmen.findByJahrAndRahmenvertragIdAndZusaetzlichFalse(jahr, rv.getId()).stream().findFirst()
                            .ifPresent(m -> r.createCell(1).setCellValue(m.getAktionstyp().bezeichnung()));
                    r.createCell(2).setCellValue(Objects.toString(rv.getKundenNr(), ""));
                    r.createCell(3).setCellValue(Objects.toString(rv.getKundeName(), ""));
                    r.createCell(4).setCellValue(rv.getVermittler() == null ? "" : rv.getVermittler().getVermittlerNr());
                    r.createCell(5).setCellValue(Objects.toString(rv.getHauptfaelligkeit(), ""));
                }
                d.createFreezePane(1, 1);
                Sheet l = wb.createSheet("90_Lookups");
                Row lk = l.createRow(0);
                String[] lkopf = {"Aktion", "Bereich", "Ja/Nein", "Grund", "Standard"};
                for (int i = 0; i < lkopf.length; i++) {
                    lk.createCell(i).setCellValue(lkopf[i]);
                }
                int lz = 1;
                for (Aktionstyp a : Aktionstyp.values()) {
                    for (Grund g : dienst.gruende(jahr, a)) {
                        Row r = l.createRow(lz++);
                        r.createCell(0).setCellValue(a.bezeichnung());
                        r.createCell(1).setCellValue(g.getBereich().bezeichnung());
                        r.createCell(2).setCellValue(g.isNein() ? "Nein" : "Ja");
                        r.createCell(3).setCellValue(g.getText());
                        r.createCell(4).setCellValue(g.isStandard() ? "Standard" : "");
                    }
                }
                for (int i = 0; i < 5; i++) {
                    l.autoSizeColumn(i);
                }
                wb.write(out);
                return out.toByteArray();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }

    // ------------------------------------------------------------------ Excel lesen

    /** Zellinhalt: Text, Zahl (bei Prozentformat bereits in Prozentpunkten), Datum. */
    record Zelle(String text, BigDecimal zahl, LocalDate datum) {
        static final Object LEER = new Object();
    }


    static final class Datensatz {
        final String blatt;
        final int zeile;
        final Map<String, Zelle> sonder = new HashMap<>();
        final Map<Feld, Zelle> felder = new EnumMap<>(Feld.class);
        final Map<Object[], Zelle> gruende = new LinkedHashMap<>();

        Datensatz(String blatt, int zeile) {
            this.blatt = blatt;
            this.zeile = zeile;
        }

        Zelle zelle(String schluessel) {
            return sonder.get(schluessel);
        }

        String text(String schluessel) {
            Zelle z = sonder.get(schluessel);
            return z == null ? null : z.text;
        }
    }

    static final class Mappe {
        final Map<String, String> parameter = new HashMap<>();
        final Map<String, Datensatz> zeilen = new LinkedHashMap<>();
        final Map<String, LocalDate[]> mailtermine = new HashMap<>();
        final List<String> unbekannt = new ArrayList<>();
    }

    static Mappe lesen(byte[] datei) {
        Mappe mappe = new Mappe();
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(datei))) {
            DataFormatter fmt = new DataFormatter(Locale.GERMANY);
            for (Sheet s : wb) {
                parameterLesen(s, fmt, mappe);
                int kopfZeile = kopfzeile(s, fmt);
                if (kopfZeile < 0) {
                    mailtermineLesen(s, fmt, mappe);
                    continue;
                }
                Row kopf = s.getRow(kopfZeile);
                Map<Integer, Object> spalten = new HashMap<>();
                for (Cell c : kopf) {
                    String n = norm(fmt.formatCellValue(c));
                    if (n.isEmpty()) {
                        continue;
                    }
                    if (SONDER_SPALTEN.containsKey(n)) {
                        spalten.put(c.getColumnIndex(), SONDER_SPALTEN.get(n));
                    } else if (FELD_SPALTEN.containsKey(n)) {
                        spalten.put(c.getColumnIndex(), FELD_SPALTEN.get(n));
                    } else if (GRUND_SPALTEN.containsKey(n)) {
                        spalten.put(c.getColumnIndex(), GRUND_SPALTEN.get(n));
                    } else {
                        String original = s.getSheetName() + ": " + fmt.formatCellValue(c).trim();
                        if (!mappe.unbekannt.contains(original)) {
                            mappe.unbekannt.add(original);
                        }
                    }
                }
                int rpSpalte = spalten.entrySet().stream().filter(e -> "RAHMENPOLICE".equals(e.getValue()))
                        .map(Map.Entry::getKey).findFirst().orElse(-1);
                for (int i = kopfZeile + 1; i <= s.getLastRowNum(); i++) {
                    Row r = s.getRow(i);
                    if (r == null) {
                        continue;
                    }
                    Zelle rpZelle = zelle(r.getCell(rpSpalte), fmt);
                    if (rpZelle.text == null) {
                        continue;
                    }
                    Datensatz d = mappe.zeilen.computeIfAbsent(rpZelle.text,
                            x -> new Datensatz(s.getSheetName(), r.getRowNum() + 1));
                    for (Map.Entry<Integer, Object> e : spalten.entrySet()) {
                        Zelle z = zelle(r.getCell(e.getKey()), fmt);
                        if (z.text == null) {
                            continue;
                        }
                        if (e.getValue() instanceof String k) {
                            d.sonder.put(k, z);
                        } else if (e.getValue() instanceof Feld f) {
                            d.felder.put(f, z);
                        } else {
                            d.gruende.put((Object[]) e.getValue(), z);
                        }
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            if (e instanceof Fehler.Unzulaessig u) {
                throw u;
            }
            throw new Fehler.Unzulaessig("Die Datei kann nicht als Excel gelesen werden: " + e.getMessage());
        }
        return mappe;
    }

    private static int kopfzeile(Sheet s, DataFormatter fmt) {
        for (int i = s.getFirstRowNum(); i <= Math.min(s.getLastRowNum(), s.getFirstRowNum() + 15); i++) {
            Row r = s.getRow(i);
            if (r == null) {
                continue;
            }
            for (Cell c : r) {
                if ("RAHMENPOLICE".equals(SONDER_SPALTEN.get(norm(fmt.formatCellValue(c))))) {
                    return i;
                }
            }
        }
        return -1;
    }

    /** Parameter als Paare „Name | Wert“ in den ersten Spalten (00_Hinweise bzw. tblImportParameter). */
    private static void parameterLesen(Sheet s, DataFormatter fmt, Mappe mappe) {
        for (Row r : s) {
            if (r.getRowNum() > 60) {
                break;
            }
            for (int i = 0; i < 4; i++) {
                String n = norm(fmt.formatCellValue(r.getCell(i)));
                if (List.of("importmodus", "importjahr", "aktionsjahr", "allgemeineimportbemerkung", "jbbeinjahreszahl")
                        .contains(n)) {
                    String w = fmt.formatCellValue(r.getCell(i + 1)).trim();
                    if (!w.isEmpty()) {
                        mappe.parameter.putIfAbsent(n, w);
                    }
                }
            }
        }
    }

    /** tblMailtermineHauptfaelligkeit: Rueckmeldetermine je Hauptfaelligkeit. */
    private static void mailtermineLesen(Sheet s, DataFormatter fmt, Mappe mappe) {
        for (int i = s.getFirstRowNum(); i <= Math.min(s.getLastRowNum(), s.getFirstRowNum() + 15); i++) {
            Row k = s.getRow(i);
            if (k == null) {
                continue;
            }
            int hf = -1;
            int rd = -1;
            int ed = -1;
            for (Cell c : k) {
                String n = norm(fmt.formatCellValue(c));
                if (n.equals("hauptfaelligkeit")) {
                    hf = c.getColumnIndex();
                } else if (n.equals("mailrueckmeldedatum")) {
                    rd = c.getColumnIndex();
                } else if (n.equals("mailrueckmeldeerinnerungdatum")) {
                    ed = c.getColumnIndex();
                }
            }
            if (hf >= 0 && rd >= 0) {
                for (int j = i + 1; j <= s.getLastRowNum(); j++) {
                    Row r = s.getRow(j);
                    if (r == null) {
                        continue;
                    }
                    Zelle h = zelle(r.getCell(hf), fmt);
                    Zelle a = zelle(r.getCell(rd), fmt);
                    Zelle b = ed >= 0 ? zelle(r.getCell(ed), fmt) : new Zelle(null, null, null);
                    if (h.text != null && a.datum != null) {
                        mappe.mailtermine.put(hfSchluessel(h.text), new LocalDate[] {a.datum, b.datum});
                    }
                }
                return;
            }
        }
    }

    static Zelle zelle(Cell c, DataFormatter fmt) {
        if (c == null) {
            return new Zelle(null, null, null);
        }
        CellType t = c.getCellType() == CellType.FORMULA ? c.getCachedFormulaResultType() : c.getCellType();
        String text = fmt.formatCellValue(c).trim();
        if (t == CellType.NUMERIC) {
            if (DateUtil.isCellDateFormatted(c)) {
                LocalDate d = c.getLocalDateTimeCellValue().toLocalDate();
                return new Zelle(text.isEmpty() ? DE.format(d) : text, null, d);
            }
            BigDecimal z = BigDecimal.valueOf(c.getNumericCellValue());
            String format = c.getCellStyle() == null ? "" : c.getCellStyle().getDataFormatString();
            if (format != null && format.contains("%")) {
                z = z.movePointRight(2);
            }
            z = z.stripTrailingZeros();
            if (z.scale() < 0) {
                z = z.setScale(0);
            }
            return new Zelle(z.scale() == 0 && !text.contains("%") ? z.toPlainString() : text, z, null);
        }
        if (t == CellType.BOOLEAN) {
            return new Zelle(c.getBooleanCellValue() ? "Ja" : "Nein", null, null);
        }
        if (text.isEmpty()) {
            return new Zelle(null, null, null);
        }
        return new Zelle(text, null, null);
    }

    /** Wert einer Zelle fuer den Typ; {@link Zelle#LEER} = nicht aendern, {@link #NULL} = loeschen. */
    private static Object wert(Typ typ, Zelle z, List<String> meldungen, List<String> hinweise, String spalte) {
        if (z == null || z.text == null) {
            return Zelle.LEER;
        }
        if (NULL.equalsIgnoreCase(z.text)) {
            return NULL;
        }
        switch (typ) {
            case TEXT:
                return z.text;
            case ZAHL:
            case PROZENT:
                BigDecimal b = z.zahl != null ? z.zahl : zahlAusText(z.text);
                if (b == null) {
                    meldungen.add(spalte + ": „" + z.text + "“ ist keine Zahl");
                    return Zelle.LEER;
                }
                if (typ == Typ.PROZENT && !z.text.contains("%") && b.signum() != 0 && b.abs().compareTo(BigDecimal.ONE) < 0) {
                    // Altdaten speichern Prozente teils als Bruch (0,15) statt in Prozentpunkten (15).
                    BigDecimal p = b.movePointRight(2).stripTrailingZeros();
                    if (p.scale() < 0) {
                        p = p.setScale(0);
                    }
                    hinweise.add("Hinweis: " + spalte + " „" + z.text + "“ als Bruch gelesen = " + p.toPlainString() + " %");
                    return p;
                }
                return b;
            case DATUM:
                LocalDate d = z.datum != null ? z.datum : datumAusText(z.text);
                if (d == null) {
                    meldungen.add(spalte + ": „" + z.text + "“ ist kein Datum");
                    return Zelle.LEER;
                }
                return d;
            case JANEIN:
                Boolean j = janein(z, meldungen, spalte);
                return j == null ? Zelle.LEER : j;
            default:
                throw new IllegalStateException();
        }
    }

    private static Boolean janein(Zelle z, List<String> meldungen, String spalte) {
        if (z == null || z.text == null) {
            return null;
        }
        String n = norm(z.text);
        if (List.of("ja", "j", "x", "1", "wahr", "true", "yes").contains(n)) {
            return true;
        }
        if (List.of("nein", "n", "0", "falsch", "false", "no", "").contains(n)) {
            return false;
        }
        meldungen.add(spalte + ": „" + z.text + "“ ist weder Ja noch Nein");
        return null;
    }

    static BigDecimal zahlAusText(String t) {
        String s = t.replace("€", "").replace("%", "").replace(" ", "").replace(" ", "").trim();
        if (s.contains(",")) {
            s = s.replace(".", "").replace(',', '.');
        }
        try {
            return new BigDecimal(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static LocalDate datumAusText(String t) {
        try {
            return t.contains("-") ? LocalDate.parse(t.trim()) : LocalDate.parse(t.trim(), DE);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** „1.1.“, „01.01.“, „01.01.2027“ → „01.01“ (wie am Rahmenvertrag gespeichert) */
    static String hfSchluessel(String hf) {
        String[] t = hf.trim().split("\\.");
        if (t.length < 2) {
            return hf.trim();
        }
        try {
            return String.format("%02d.%02d", Integer.parseInt(t[0].trim()), Integer.parseInt(t[1].trim()));
        } catch (NumberFormatException e) {
            return hf.trim();
        }
    }

    private static int ganzzahl(String s) {
        BigDecimal b = zahlAusText(s);
        if (b == null) {
            throw new Fehler.Unzulaessig("„" + s + "“ ist keine ganze Zahl.");
        }
        return b.intValue();
    }

    static String norm(String s) {
        if (s == null) {
            return "";
        }
        return s.toLowerCase(Locale.ROOT).replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss")
                .replaceAll("[^a-z0-9]", "");
    }

    private static boolean gleich(Object a, Object b) {
        if (a instanceof BigDecimal x && b instanceof BigDecimal y) {
            return x.compareTo(y) == 0;
        }
        return Objects.equals(a, b);
    }

    private static String anzeigen(Object o) {
        if (o == null) {
            return "leer";
        }
        if (o instanceof BigDecimal b) {
            return b.stripTrailingZeros().toPlainString().replace('.', ',');
        }
        if (o instanceof LocalDate d) {
            return SanierungsTexte.datum(d);
        }
        if (o instanceof Boolean b) {
            return b ? "ja" : "nein";
        }
        return o.toString();
    }
}

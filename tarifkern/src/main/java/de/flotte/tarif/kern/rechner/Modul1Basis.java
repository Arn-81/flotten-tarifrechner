package de.flotte.tarif.kern.rechner;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import de.flotte.tarif.kern.api.Berechtigung;
import de.flotte.tarif.kern.api.Farbe;
import de.flotte.tarif.kern.api.Meldung;
import de.flotte.tarif.kern.daten.TarifParameter;
import de.flotte.tarif.kern.mappe.Arbeitsmappe;
import de.flotte.tarif.kern.mappe.Blatt;
import de.flotte.tarif.kern.vba.Vba;
import de.flotte.tarif.kern.vba.VbaLaufzeitfehler;

/**
 * Port von "Modul1" des Excel-Flottenrechners, Teil 1: Modul-Variablen, Konstanten und die kleinen Hilfsprozeduren
 * ({@code holfaktor}, {@code get_Zeile_typkl}, {@code Code_SBKasko}, ...).
 *
 * <p>Der Port ist bewusst woertlich: Bezeichner, Reihenfolge der Abfragen und Typumwandlungen entsprechen dem
 * VBA-Code, damit Abweichungen per Golden-Master-Test eindeutig zuordenbar sind. Die Tabellenblaetter liegen in
 * einer {@link Arbeitsmappe}; deren Formeln (Rechen-Tableau, Kupierung, ...) rechnet die Formel-Engine.
 *
 * <p>Ersetzungen gegenueber dem Original (fachlich neutral, siehe docs/abweichungen.md):
 * <ul>
 * <li>Benutzer-ID-Listen, Kennwoerter und Namenspruefung (AON) werden durch {@link Berechtigung} ersetzt.</li>
 * <li>Dialoge ({@code MsgBox}) werden als {@link Meldung} protokolliert, Ja/Nein-Fragen beantwortet der
 * {@link Antwortgeber}.</li>
 * <li>Zellfaerbungen werden je Zelle protokolliert (letzte Farbe gilt), Blattschutz/Sichtbarkeit/Formate
 * entfallen.</li>
 * </ul>
 */
abstract class Modul1Basis {

    // ---- Konstanten des Originals (Spalten/Zeilen der Blaetter) ----
    static final int erste_Zeile_Flotte = 6;
    static final int Spalte_NLFzg = 17;
    static final String Zelle_Art = "B9";
    static final int Zeile_schv_anzahl_KF = 36;
    static final int Zeile_schv_anzahl_Groß_KF = 44;
    static final int Startspalte_Angebote = 3;
    static final int Spalte_Rissegg_Angebote = 18;
    static final int Spalte_WkzGruppe_Angebote = 19;
    static final int Spalte_WKZ_Angebote = 20;
    static final int Spalte_Aufbau_Angebote = 21;
    static final int Spalte_Sfv_Angebote = 22;
    static final int Spalte_Neuwert_Angebote = 23;
    static final int Spalte_StaerkeKH_Angebote = 24;
    static final int Spalte_SBProduktKH_Angebote = 25;
    static final int Spalte_MindestKH_Angebote = 26;
    static final int Spalten_Sparte_Angebote = 3;
    static final int erste_Zeile_Angebote = 15;
    static final String Schutzbrief_mittel_Pkw = "C260";
    static final String Schutzbrief_mittel_Lfw = "C261";
    static final String Schutzbrief_groß_Pkw = "C76";
    static final String Schutzbrief_groß_Lfw = "C77";
    static final int Tableau_oben_links_Zeile = 9;
    static final int Tableau_oben_links_Spalte = 2;
    static final int Spalte_Liste_kW = 3;
    static final int Spalte_Liste_ccm = 4;
    static final int Spalte_Liste_typklKH = 5;
    static final int Spalte_Liste_typklKV = 6;
    static final int Spalte_Liste_typklKT = 7;
    static final int erste_Zeile_Rechentableau = 16;
    static final int Spalte_ÜbMerkmal = 32;
    static final String Zelle_VolFaktor = "R1";
    static final String Zelle_KHje = "E7";
    static final int Zeile_Cred_Faktor = 13;
    static final int Spalte_SB_Quotient_KH = 12;
    static final int Spalte_SB_Quotient_KV = 22;
    static final int Spalte_SB_Quotient_KT = 22;
    static final int letzte_Zeile_VBA_Fuellung = 41;
    static final String PlausiCheck1 = "H47";
    static final int erste_Zeile_Migration = 4;
    static final int erste_Spalte_Migration = 3;
    static final String Migration_verwendet = "B49";
    static final String Zelle_intDatenfeld = "B16";
    static final int Zeile_DSBKH_Spez = 31;
    static final String Zelle_KVSumme = "C31";
    static final String Zelle_KTSumme = "D31";
    static final int AnzFaktoren = 3;
    static final String Zweck = "Flottenrechner";

    // VBA-Konstanten fuer MsgBox
    static final int vbOKOnly = 0;
    static final int vbYesNo = 4;
    static final int vbCritical = 16;
    static final int vbQuestion = 32;
    static final int vbExclamation = 48;
    static final int vbInformation = 64;
    static final int vbYes = 6;
    static final int vbNo = 7;

    // ---- Tarif-Parameter (im Original: Konstanten, hier versionierte Tarifdaten) ----
    final double GrundbeitragKH, GrundbeitragKV, GrundbeitragKT;
    final double SummandKH, SummandKV, SummandKT;
    final double Mindest_Anh_KH, Mindest_Son_KH, Mindest_Anh_KV, Mindest_Son_KV, Mindest_Anh_KT, Mindest_Son_KT;
    final double Schutzbrief_Pkw, Schutzbrief_Lfw;
    final String Version;
    final double Maximal_Nachlass, Maximal_Nachlass_AON, Maximal_Nachlass_UWKB, Maximal_Nachlass_Supervisor;
    final double Maximal_Nachlass_Fzg;
    final double MietPkwNeugr;
    final double Steuer;

    // ---- Modul-Variablen ----
    String Flottenname = "";
    double Datum; // Excel-Seriennummer
    String UserID = "";
    String Art = "";
    final double[] Faktor = new double[4];
    double Faktor_P_Gross;
    double Faktor_SD_Exzess;
    long Branche;
    final double[][] Faktor_Branche = new double[4][4];
    final double[][] Faktor_LSV = new double[4][4];
    final double[] Faktor_deckkh = new double[4];
    final double[][] Faktor_PenZeitr = new double[4][4];
    final double[][][] Faktor_Geo_Regio_Mix = new double[7][4][4];
    double Faktor_schvQ_auf;
    double Faktor_schvQ_anz;
    String KHDeck = "";
    boolean GB;
    final double[][] Migra_Nachlass = new double[4][10];
    boolean Underwriter_eng;
    boolean Zweck_Migration;
    double Paket;
    double AFR;
    double HMNL;
    String Kennwort = "";
    double schv_Dauer;
    boolean Konstanz;
    boolean SBKonstanz;
    double DSBKH, DSBKV, DSBKT;
    boolean SBMehrheit;
    boolean UWKBVersion;
    boolean SupervisorVersion;
    boolean Underwriter;
    boolean TAN_OK;
    /**
     * Modulweite Variable des Originals. Achtung: {@code Gesamtflotte_einlesen} deklariert lokal eine gleichnamige
     * Variable ({@code Dim AONuser}), daher wird diese modulweite Variable nie gesetzt und ist in
     * {@code Ergänzen_Prüfen} immer False. Der Port bildet das 1:1 nach (siehe docs/abweichungen.md, A-01).
     */
    boolean AONuser;
    String VSNR_Output = "", Branche_Output = "", LSV_Output = "", Agentur_Output = "", Strasse_Output = "",
            Stadt_Output = "", Tel_Output = "", Email_Output = "";
    boolean FS_Angebot, GAP_Angebot, Gefgut_Angebot;
    final double[][][] SBStufe = new double[4][4][5];
    double Zähler_Segmente;
    double Preis_Brutto_OP;

    // ---- Laufzeitumgebung ----
    final Arbeitsmappe mappe;
    final Berechtigung berechtigung;
    final Antwortgeber antwortgeber;
    /** Name des aktiven Tabellenblatts ({@code ActiveSheet}); unqualifizierte {@code Cells} beziehen sich darauf. */
    String aktiv = "Gesamt-Flotte";
    final List<Meldung> meldungen = new ArrayList<>();
    /** Zellfaerbungen je Blatt (Zellschluessel -> Farbe), letzte Faerbung gilt. */
    final Map<String, Map<Long, Farbe>> farben = new LinkedHashMap<>();

    Modul1Basis(Arbeitsmappe mappe, TarifParameter p, Berechtigung berechtigung, Antwortgeber antwortgeber) {
        this.mappe = mappe;
        this.berechtigung = berechtigung;
        this.antwortgeber = antwortgeber;
        GrundbeitragKH = p.grundbeitrag()[1];
        GrundbeitragKV = p.grundbeitrag()[2];
        GrundbeitragKT = p.grundbeitrag()[3];
        SummandKH = p.summand()[1];
        SummandKV = p.summand()[2];
        SummandKT = p.summand()[3];
        Mindest_Anh_KH = p.mindestAnhaenger()[1];
        Mindest_Anh_KV = p.mindestAnhaenger()[2];
        Mindest_Anh_KT = p.mindestAnhaenger()[3];
        Mindest_Son_KH = p.mindestSonstige()[1];
        Mindest_Son_KV = p.mindestSonstige()[2];
        Mindest_Son_KT = p.mindestSonstige()[3];
        Schutzbrief_Pkw = p.schutzbriefPkw();
        Schutzbrief_Lfw = p.schutzbriefLfw();
        Version = p.versionsname();
        Maximal_Nachlass = p.maximalNachlassStandard();
        Maximal_Nachlass_AON = p.maximalNachlassAo();
        Maximal_Nachlass_UWKB = p.maximalNachlassUnderwriter();
        Maximal_Nachlass_Supervisor = p.maximalNachlassSupervisor();
        Maximal_Nachlass_Fzg = p.maximalNachlassFahrzeug();
        MietPkwNeugr = p.zuschlagMietPkwNeugruendung();
        Steuer = p.versicherungsteuer();
    }

    // =====================================================================================================
    // Zellzugriff (VBA: Cells / Range / Sheets(...).Cells)
    // =====================================================================================================

    /** {@code Cells(z, s).Value} auf dem aktiven Blatt. */
    Object Cells(int z, int s) {
        return mappe.wert(aktiv, z, s);
    }

    Object Cells(String blatt, int z, int s) {
        return mappe.wert(blatt, z, s);
    }

    Object Range(String a1) {
        int[] zs = a1(a1);
        return Cells(zs[0], zs[1]);
    }

    Object Range(String blatt, String a1) {
        int[] zs = a1(a1);
        return Cells(blatt, zs[0], zs[1]);
    }

    void setze(int z, int s, Object v) {
        mappe.setze(aktiv, z, s, normiere(v));
    }

    void setze(String blatt, int z, int s, Object v) {
        mappe.setze(blatt, z, s, normiere(v));
    }

    void setzeRange(String a1, Object v) {
        int[] zs = a1(a1);
        setze(zs[0], zs[1], v);
    }

    void setzeRange(String blatt, String a1, Object v) {
        int[] zs = a1(a1);
        setze(blatt, zs[0], zs[1], v);
    }

    private static Object normiere(Object v) {
        if (v instanceof Integer i) {
            return i.doubleValue();
        }
        if (v instanceof Long l) {
            return l.doubleValue();
        }
        if (v instanceof Float f) {
            return f.doubleValue();
        }
        return v;
    }

    /** {@code ClearContents} */
    void leere(int z, int s) {
        mappe.leere(aktiv, z, s);
    }

    void leereBereich(int z1, int s1, int z2, int s2) {
        leereBereich(aktiv, z1, s1, z2, s2);
    }

    void leereBereich(String blatt, int z1, int s1, int z2, int s2) {
        for (int z = z1; z <= z2; z++) {
            for (int s = s1; s <= s2; s++) {
                if (mappe.hatInhalt(blatt, z, s)) {
                    mappe.leere(blatt, z, s);
                }
            }
        }
    }

    /** {@code Cells(z, s).End(xlDown).Row} */
    int endeNachUnten(String blatt, int z, int s) {
        return mappe.endeNachUnten(blatt, z, s);
    }

    /** {@code Trim$(Cells(z, s).Value)} */
    String T(int z, int s) {
        return Vba.trim(Cells(z, s));
    }

    String T(String blatt, int z, int s) {
        return Vba.trim(Cells(blatt, z, s));
    }

    /** {@code IsNumeric(Cells(z, s).Value)} */
    boolean IsNumeric(int z, int s) {
        return Vba.isNumeric(Cells(z, s));
    }

    /** Zellwert als Double (implizite Umwandlung, Laufzeitfehler 13 bei Text). */
    double D(int z, int s) {
        return Vba.dbl(Cells(z, s));
    }

    double D(String blatt, int z, int s) {
        return Vba.dbl(Cells(blatt, z, s));
    }

    /** Zuweisung eines Zellwerts an eine Long/Integer-Variable (CLng, Banker's Rounding). */
    long L(int z, int s) {
        return CLng(D(z, s));
    }

    long L(String blatt, int z, int s) {
        return CLng(D(blatt, z, s));
    }

    static long CLng(double x) {
        return Vba.clng(x);
    }

    static double Int(double x) {
        return Vba.vbaInt(x);
    }

    static double Round(double x, int n) {
        return Vba.round(x, n);
    }

    static double Round(double x) {
        return Vba.round(x, 0);
    }

    static String LCase(String s) {
        return Vba.lcase(s);
    }

    static String UCase(String s) {
        return Vba.ucase(s);
    }

    static String Trim(Object v) {
        return Vba.trim(v);
    }

    static String CStr(Object v) {
        return Vba.cstr(v);
    }

    static boolean IsNumeric(Object v) {
        return Vba.isNumeric(v);
    }

    static double CDbl(Object v) {
        return Vba.dbl(v);
    }

    /** {@code Variant = Zahl} (Zahl mit festem Datentyp): numerischer Vergleich, Text muss umwandelbar sein. */
    static boolean gleichZahl(Object variant, double zahl) {
        if (variant instanceof String s) {
            Double d = Vba.parseZahl(s);
            if (d == null) {
                throw new VbaLaufzeitfehler("Typen unvertraeglich: '" + s + "' = " + zahl);
            }
            return d == zahl;
        }
        return Vba.dbl(variant) == zahl;
    }

    /** {@code Variant = String} (String mit festem Datentyp): Textvergleich. */
    static boolean gleichText(Object variant, String text) {
        return Vba.cstr(variant).equals(text);
    }

    /** {@code Variant = Variant} */
    static boolean gleich(Object a, Object b) {
        return Vba.gleich(a, b);
    }

    static int[] a1(String ref) {
        String r = ref.replace("$", "").toUpperCase();
        int i = 0;
        int s = 0;
        while (i < r.length() && Character.isLetter(r.charAt(i))) {
            s = s * 26 + (r.charAt(i) - 'A' + 1);
            i++;
        }
        return new int[] {Integer.parseInt(r.substring(i)), s};
    }

    // =====================================================================================================
    // Faerbungen, Dialoge, Fehler
    // =====================================================================================================

    void farbe(int z, int s, Farbe f) {
        farbe(aktiv, z, s, f);
    }

    void farbe(String blatt, int z, int s, Farbe f) {
        farben.computeIfAbsent(blatt, k -> new LinkedHashMap<>()).put(Blatt.zellschluessel(z, s), f);
    }

    /** {@code Range(Cells(z1, s1), Cells(z2, s2)).Interior.Color = ...} */
    void farbeBereich(int z1, int s1, int z2, int s2, Farbe f) {
        for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
            for (int s = Math.min(s1, s2); s <= Math.max(s1, s2); s++) {
                farbe(z, s, f);
            }
        }
    }

    void farbeRange(String a1, Farbe f) {
        int[] zs = a1(a1);
        farbe(zs[0], zs[1], f);
    }

    /** {@code MsgBox} ohne Rueckfrage. */
    void MsgBox(String text, int buttons, String titel) {
        Meldung.Art art = (buttons & 0xF0) == vbCritical ? Meldung.Art.FEHLER : Meldung.Art.INFO;
        meldungen.add(new Meldung(art, text, null));
    }

    /** {@code MsgBox(..., vbYesNo)}: Antwort kommt vom {@link Antwortgeber}. */
    int Frage(Antwortgeber.Rueckfrage frage, String text, String titel) {
        boolean ja = antwortgeber.antwort(frage, text);
        meldungen.add(new Meldung(Meldung.Art.FRAGE, text, ja));
        return ja ? vbYes : vbNo;
    }

    /** {@code Fatal_Error}: das Original beendet das Makro ({@code End}). */
    RuntimeException Fatal_Error(String stelle) {
        throw new FatalerFehler(stelle);
    }

    /** {@code Sheets(name).Activate} */
    void Activate(String blatt) {
        if (!mappe.hatBlatt(blatt)) {
            throw new IllegalArgumentException("Blatt fehlt in den Tarifdaten: " + blatt);
        }
        aktiv = blatt;
    }

    // =====================================================================================================
    // Hilfsprozeduren des Originals
    // =====================================================================================================

    /** {@code Sub holfaktor(Sparte As Byte, Merkmal As String, Ausprägung_num As Long, Ausprägung_char As String)} */
    void holfaktor(int Sparte, String Merkmal, long Ausprägung_num, String Ausprägung_char) {
        int Startzeile;
        final int Spalte_Merkmal = 1;
        final int Spalte_Ausprägung = 2;
        final int Spalte_SH_Basis = 5;
        final int Spalte_SD_Basis = 6;
        final int Spalte_Tariffaktor = 7;
        final int Max_Zeile = 2000;
        String blatt;
        switch (Sparte) {
            case 1 -> {
                blatt = "PHBA";
                Startzeile = switch (Merkmal) {
                    case "Groesse" -> 4;
                    case "Branche" -> 10;
                    case "lsv" -> 16;
                    case "deckkh" -> 18;
                    case "wkz" -> 47;
                    case "sfv" -> 81;
                    case "Staerke" -> 90;
                    case "gefgut" -> 170;
                    case "LinFernVK" -> 172;
                    case "sbkomp" -> 174;
                    case "fschutz" -> 273;
                    case "kW" -> 275;
                    case "PenZeitr" -> 282;
                    case "Anpassung_GF" -> 287;
                    default -> Max_Zeile;
                };
            }
            case 2 -> {
                blatt = "PVBA";
                Startzeile = switch (Merkmal) {
                    case "Groesse" -> 4;
                    case "Branche" -> 10;
                    case "lsv" -> 16;
                    case "wkz" -> 47;
                    case "sfv" -> 82;
                    case "Staerke" -> 91;
                    case "LinFernVK" -> 201;
                    case "neuwert" -> 203;
                    case "sbkomp" -> 213;
                    case "gap" -> 1005;
                    case "kW" -> 1007;
                    case "PenZeitr" -> 1014;
                    case "Anpassung_GF" -> 1019;
                    default -> Max_Zeile;
                };
            }
            case 3 -> {
                blatt = "PTBA";
                Startzeile = switch (Merkmal) {
                    case "Groesse" -> 4;
                    case "Branche" -> 10;
                    case "lsv" -> 16;
                    case "wkz" -> 47;
                    case "sfv" -> 82;
                    case "Staerke" -> 91;
                    case "LinFernVK" -> 201;
                    case "neuwert" -> 203;
                    case "sbkomp" -> 213;
                    case "kW" -> 357;
                    case "PenZeitr" -> 364;
                    case "Anpassung_GF" -> 369;
                    default -> Max_Zeile;
                };
            }
            default -> throw Fatal_Error("holfaktor: Sparte");
        }
        int Zeile = Startzeile - 1;
        boolean gefunden = false;
        do {
            Zeile = Zeile + 1;
            if (Merkmal.equals("sbkomp")) {
                if (T(blatt, Zeile, Spalte_Ausprägung).equals(Ausprägung_char)) {
                    if (T(blatt, Zeile, Spalte_Merkmal).equals(Merkmal)) {
                        gefunden = true;
                    }
                }
            } else {
                if (gleichZahl(Cells(blatt, Zeile, Spalte_Ausprägung), Ausprägung_num)) {
                    if (T(blatt, Zeile, Spalte_Merkmal).equals(Merkmal)) {
                        gefunden = true;
                    }
                }
            }
        } while (!(gefunden || Zeile >= Max_Zeile));

        Faktor[3] = -1;
        if (gefunden) {
            Faktor[1] = D(blatt, Zeile, Spalte_SH_Basis);
            Faktor[2] = D(blatt, Zeile, Spalte_SD_Basis);
            Faktor[3] = D(blatt, Zeile, Spalte_Tariffaktor);
            if (Merkmal.equals("sbkomp")) {
                Faktor_P_Gross = D(blatt, Zeile, Spalte_Tariffaktor + 1);
                Faktor_SD_Exzess = D(blatt, Zeile, Spalte_Tariffaktor + 2);
            } else {
                Faktor_P_Gross = 1;
                Faktor_SD_Exzess = 1;
            }
        }
        for (int j = 1; j <= 3; j++) {
            if (Faktor[j] <= 0 || Faktor_P_Gross <= 0 || Faktor_SD_Exzess <= 0) {
                throw Fatal_Error("holfaktor(" + Sparte + ", " + Merkmal + ", " + Ausprägung_num + ", "
                        + Ausprägung_char + ")");
            }
        }
    }

    /** {@code Function get_Zeile_typkl(HSN As Integer, TSN As String) As Long} */
    long get_Zeile_typkl(long HSN, String TSN) {
        final int Spalte_HSN = 1;
        final int Spalte_TSN = 2;
        int erste_Zeile = 1;
        do {
            erste_Zeile = erste_Zeile + 1;
        } while (!(T("typkl", erste_Zeile - 1, Spalte_HSN).equals("HSN") || erste_Zeile == 100));
        if (erste_Zeile == 100) {
            throw Fatal_Error("get_Zeile_typkl");
        }
        long letzte_Zeile = endeNachUnten("typkl", erste_Zeile, Spalte_HSN);
        String tsn = Trim(UCase(TSN));
        long z = erste_Zeile - 1;
        do {
            z = z + 1;
        } while (!((gleichZahl(Cells("typkl", (int) z, Spalte_HSN), HSN)
                & gleichText(Cells("typkl", (int) z, Spalte_TSN), tsn)) || z > letzte_Zeile));
        if (z > letzte_Zeile) {
            z = 0;
        }
        return z;
    }

    /** {@code Function get_Zeile_PLZ(PLZ As Long) As Integer} */
    int get_Zeile_PLZ(long PLZ) {
        final int Spalte_PLZ = 1;
        int erste_Zeile = 1;
        do {
            erste_Zeile = erste_Zeile + 1;
        } while (!(T("PLZ", erste_Zeile - 1, Spalte_PLZ).equals("PLZ") || erste_Zeile == 100));
        if (erste_Zeile == 100) {
            throw Fatal_Error("get_Zeile_PLZ");
        }
        int letzte_Zeile = endeNachUnten("PLZ", erste_Zeile, Spalte_PLZ);
        int z = erste_Zeile - 1;
        do {
            z = z + 1;
        } while (!(gleichZahl(Cells("PLZ", z, Spalte_PLZ), PLZ) || z > letzte_Zeile));
        if (z > letzte_Zeile) {
            z = 0;
        }
        return z;
    }

    /** {@code Sub get_Faktor_PLZ(PLZ_Zeile As Integer)} */
    void get_Faktor_PLZ(int PLZ_Zeile) {
        for (int RisSeg = 1; RisSeg <= 6; RisSeg++) {
            for (int Sparte = 1; Sparte <= 3; Sparte++) {
                for (int zw = 1; zw <= 3; zw++) {
                    Faktor_Geo_Regio_Mix[RisSeg][Sparte][zw] =
                            D("PLZ", PLZ_Zeile, 18 * zw + 3 * RisSeg + Sparte - 20);
                }
            }
        }
    }

    /** {@code Sub Schreib_schv(...)}: Vertragszaehler im Rechen-Tableau. */
    void Schreib_schv(boolean KH, boolean KV, boolean KT, long wkzmix, long Anzahl_Verträge, boolean Initialisierung) {
        final String b = "Rechen-Tableau";
        final int Spalte_wkzmix = 1;
        final int Spalte_Verträge_KH = 3;
        final int Spalte_Verträge_KV = 13;
        final int Spalte_Verträge_KT = 23;
        int letzte_Zeile = endeNachUnten(b, erste_Zeile_Rechentableau, Spalte_wkzmix);
        if (Initialisierung) {
            for (int Zeile = erste_Zeile_Rechentableau; Zeile <= letzte_Zeile; Zeile++) {
                if (KH) {
                    setze(b, Zeile, Spalte_Verträge_KH, 0.0);
                }
                if (KV) {
                    setze(b, Zeile, Spalte_Verträge_KV, 0.0);
                }
                if (KT) {
                    setze(b, Zeile, Spalte_Verträge_KT, 0.0);
                }
            }
        } else {
            int Zeile = erste_Zeile_Rechentableau - 1;
            boolean gefunden = false;
            do {
                Zeile = Zeile + 1;
                if (gleichZahl(Cells(b, Zeile, Spalte_wkzmix), wkzmix)) {
                    gefunden = true;
                }
            } while (!(gefunden || Zeile >= letzte_Zeile));
            if (gefunden) {
                if (KH) {
                    setze(b, Zeile, Spalte_Verträge_KH, D(b, Zeile, Spalte_Verträge_KH) + Anzahl_Verträge);
                }
                if (KV) {
                    setze(b, Zeile, Spalte_Verträge_KV, D(b, Zeile, Spalte_Verträge_KV) + Anzahl_Verträge);
                }
                if (KT) {
                    setze(b, Zeile, Spalte_Verträge_KT, D(b, Zeile, Spalte_Verträge_KT) + Anzahl_Verträge);
                }
            } else {
                throw Fatal_Error("Schreib_schv(" + wkzmix + ")");
            }
        }
    }

    /** {@code Function Code_SBKasko(sbkv As Double, sbkt As Double) As Byte} */
    static int Code_SBKasko(double sbkv, double sbkt) {
        double[] kt = {0, 150, 200, 300, 400, 500, 750, 1000, 1500, 2500, 5000, 10000};
        if (sbkv == 0) {
            for (int k = 0; k < kt.length; k++) {
                if (sbkt == kt[k]) {
                    return k + 1;
                }
            }
            return 0;
        }
        // Fuer sbkv > 0: Code-Basis und zulaessige KT-SB (bis einschliesslich sbkv)
        double[] kv = {150, 200, 300, 400, 500, 750, 1000, 1500, 2500, 5000, 10000};
        int[] basis = {2, 4, 7, 11, 16, 22, 29, 37, 46, 56, 67};
        for (int v = 0; v < kv.length; v++) {
            if (sbkv == kv[v]) {
                for (int k = 0; k < kt.length && kt[k] <= sbkv; k++) {
                    if (sbkt == kt[k]) {
                        return basis[v] + k;
                    }
                }
                return 0;
            }
        }
        return 0;
    }

    /** {@code Function RückKV_SBKasko(Sparte As Byte, Code As Long) As Double} */
    static double RückKV_SBKasko(int Sparte, long Code) {
        if (Sparte == 2) {
            if (Code == 1) {
                return 0;
            } else if (Code >= 2 && Code <= 3) {
                return 150;
            } else if (Code >= 4 && Code <= 6) {
                return 200;
            } else if (Code >= 7 && Code <= 10) {
                return 300;
            } else if (Code >= 11 && Code <= 15) {
                return 400;
            } else if (Code >= 16 && Code <= 21) {
                return 500;
            } else if (Code >= 22 && Code <= 28) {
                return 750;
            } else if (Code >= 29 && Code <= 36) {
                return 1000;
            } else if (Code >= 37 && Code <= 45) {
                return 1500;
            } else if (Code >= 46 && Code <= 55) {
                return 2500;
            } else if (Code >= 56 && Code <= 66) {
                return 5000;
            } else if (Code >= 67 && Code <= 78) {
                return 10000;
            }
        }
        return 0;
    }

    /** {@code Function RückKT_SBKasko(Sparte As Byte, Code As Long) As Double} */
    static double RückKT_SBKasko(int Sparte, long Code) {
        if (Sparte == 2) {
            int c = (int) Code;
            if (in(c, 1, 2, 4, 7, 11, 16, 22, 29, 37, 46, 56, 67)) {
                return 0;
            } else if (in(c, 3, 5, 8, 12, 17, 23, 30, 38, 47, 57, 68)) {
                return 150;
            } else if (in(c, 6, 9, 13, 18, 24, 31, 39, 48, 58, 69)) {
                return 200;
            } else if (in(c, 10, 14, 19, 25, 32, 40, 49, 59, 70)) {
                return 300;
            } else if (in(c, 15, 20, 26, 33, 41, 50, 60, 71)) {
                return 400;
            } else if (in(c, 21, 27, 34, 42, 51, 61, 72)) {
                return 500;
            } else if (in(c, 28, 35, 43, 52, 62, 73)) {
                return 750;
            } else if (in(c, 36, 44, 53, 63, 74)) {
                return 1000;
            } else if (in(c, 45, 54, 64, 75)) {
                return 1500;
            } else if (in(c, 55, 65, 76)) {
                return 2500;
            } else if (in(c, 66, 77)) {
                return 5000;
            } else if (c == 78) {
                return 10000;
            }
            return 0;
        } else if (Sparte == 1 || Sparte == 3) {
            double[] w = {0, 150, 200, 300, 400, 500, 750, 1000, 1500, 2500, 5000, 10000};
            if (Code >= 1 && Code <= 12) {
                return w[(int) Code - 1];
            }
            return -1;
        }
        return 0;
    }

    static boolean in(long x, long... werte) {
        for (long w : werte) {
            if (x == w) {
                return true;
            }
        }
        return false;
    }

    /** {@code Function SB_Rundung(sb As Double) As Double} */
    static double SB_Rundung(double sb) {
        if (sb < 75) {
            return 0;
        } else if (sb < 175) {
            return 150;
        } else if (sb < 250) {
            return 200;
        } else if (sb < 350) {
            return 300;
        } else if (sb < 450) {
            return 400;
        } else if (sb < 625) {
            return 500;
        } else if (sb < 875) {
            return 750;
        } else if (sb < 1250) {
            return 1000;
        } else if (sb < 2000) {
            return 1500;
        } else if (sb < 3750) {
            return 2500;
        } else if (sb < 7500) {
            return 5000;
        }
        return 10000;
    }

    static long Minimum(long a, long b) {
        return a < b ? a : b;
    }

    /** {@code Function Convt(inp As Long) As Double} */
    static double Convt(long inp) {
        return switch ((int) inp) {
            case 11 -> 1;
            case 15 -> 2;
            case 20 -> 3;
            case 30 -> 4;
            case 40 -> 5;
            case 45 -> 6;
            case 50 -> 7;
            case 60 -> 8;
            case 77 -> 9;
            default -> 0;
        };
    }

    /** {@code Sub Migration_lesen()} */
    void Migration_lesen() {
        for (int Ris_Nr = 1; Ris_Nr <= 9; Ris_Nr++) {
            for (int Sparte = 1; Sparte <= 2; Sparte++) {
                Migra_Nachlass[Sparte][Ris_Nr] = D("Migration", erste_Zeile_Migration + Ris_Nr - 1,
                        erste_Spalte_Migration + Sparte - 1);
                if (Sparte == 2) {
                    Migra_Nachlass[3][Ris_Nr] = Migra_Nachlass[2][Ris_Nr];
                }
            }
        }
        Zweck_Migration = gleichText(Range("Migration", Migration_verwendet), "j");
    }

    /** {@code Function bestimme_WKZ(segment As String) As Long} */
    static long bestimme_WKZ(String segment) {
        return switch (segment) {
            case "PKW" -> 112;
            case "M-PKW" -> 140;
            case "TAXI" -> 150;
            case "W-LFW" -> 251;
            case "G-LFW" -> 261;
            case "W-LKW" -> 351;
            case "L-LKW" -> 359;
            case "G-LKW" -> 361;
            case "U-LKW" -> 382;
            case "W-ZUG" -> 401;
            case "G-ZUG" -> 411;
            case "SCHL" -> 451;
            case "U-ANH" -> 532;
            case "S-ANH" -> 542;
            case "L-ANH" -> 551;
            case "R-ANH" -> 561;
            case "W-AUF" -> 571;
            case "W-ANH" -> 581;
            case "G-ANH" -> 591;
            case "W-BUS" -> 621;
            case "L-BUS" -> 651;
            case "G-BUS" -> 661;
            case "720-1" -> 721;
            case "720-2" -> 722;
            case "720-3" -> 723;
            default -> -1;
        };
    }

    /** {@code Function Grenze_Berechnen(WKZGruppe As Integer, KW As Long, WKZ As Long)} */
    long Grenze_Berechnen(long WKZGruppe, long KW, long WKZ) {
        long Grenze = 0; // im Original undeklarierte lokale Variable (Empty)
        boolean gross = Art.equals("Groß");
        if (WKZGruppe == 200) {
            if (KW <= 51 || gross) {
                Grenze = 51;
            } else if (KW <= 62) {
                Grenze = 62;
            } else if (KW <= 75) {
                Grenze = 75;
            } else if (KW <= 84) {
                Grenze = 84;
            } else if (KW <= 96) {
                Grenze = 96;
            } else if (KW <= 149) {
                Grenze = 149;
            } else {
                Grenze = 999;
            }
        } else if (WKZGruppe == 300 || WKZGruppe == 400) {
            if (WKZGruppe == 300 && (KW <= 96 || gross)) {
                Grenze = 96;
            } else if (WKZ == 401 && (KW <= 96 || gross)) {
                Grenze = 96;
            } else if (WKZ == 411 && (KW <= 212 || gross)) {
                Grenze = 212;
            } else if (KW <= 75) {
                Grenze = 75;
            } else if (KW <= 96) {
                Grenze = 96;
            } else if (KW <= 149) {
                Grenze = 149;
            } else if (KW <= 212) {
                Grenze = 212;
            } else if (KW <= 266) {
                Grenze = 266;
            } else if (KW <= 290) {
                Grenze = 290;
            } else if (KW <= 317) {
                Grenze = 317;
            } else if (WKZ == 411 && KW <= 374) {
                Grenze = 374;
            } else {
                Grenze = 999;
            }
        } else if (WKZGruppe == 451) {
            if (KW <= 12 || gross) {
                Grenze = 12;
            } else if (KW <= 18) {
                Grenze = 18;
            } else if (KW <= 26) {
                Grenze = 26;
            } else if (KW <= 33) {
                Grenze = 33;
            } else if (KW <= 44) {
                Grenze = 44;
            } else if (KW <= 55) {
                Grenze = 55;
            } else if (KW <= 74) {
                Grenze = 74;
            } else if (KW <= 95) {
                Grenze = 95;
            } else if (KW <= 158) {
                Grenze = 158;
            } else {
                Grenze = 999;
            }
        }
        return Grenze;
    }

    /** {@code Function Rahmenpolice_prüfen(Prüf_Rahm2, WKZGruppe, WKZGruppe2, i)} (aktives Blatt: Flotte) */
    boolean Rahmenpolice_prüfen(boolean Prüf_Rahm2, long WKZGruppe, long WKZGruppe2, int i) {
        final int Spalte_WKZ = 4;
        final int Spalte_Sfv = 5;
        final int Spalte_SBKH = 11;
        final int Spalte_SBKV = 12;
        final int Spalte_SBKT = 13;
        final int Spalte_Brief = 14;
        final int Spalte_FS = 15;
        final int Spalte_GAP = 16;
        boolean leerSBKV = gleichText(Cells(i, Spalte_SBKV), "");
        boolean leerSBKVvor = gleichText(Cells(i - 1, Spalte_SBKV), "");
        boolean gleicheKaskoArt = (!leerSBKV && !leerSBKVvor) || (leerSBKV && leerSBKVvor);
        if (Prüf_Rahm2 && (gleichText(Cells(i, Spalte_Sfv), "") || WKZGruppe == 700)) {
            if (gleich(Cells(i, Spalte_WKZ), Cells(i - 1, Spalte_WKZ))
                    && gleich(Cells(i, Spalte_Sfv), Cells(i - 1, Spalte_Sfv)) && gleicheKaskoArt) {
                if (abweichung(i)) {
                    Prüf_Rahm2 = false;
                    for (int y = Spalte_SBKH; y <= Spalte_GAP; y++) {
                        farbe(i, y, Farbe.RAHMENPOLICE_ABWEICHUNG);
                    }
                }
            }
        } else if (Prüf_Rahm2 && (gleichText(Cells(i, Spalte_Sfv), "x") && WKZGruppe != 700)) {
            if (WKZGruppe == WKZGruppe2 && gleicheKaskoArt) {
                if (abweichung(i)) {
                    Prüf_Rahm2 = false;
                    for (int y = Spalte_SBKH; y <= Spalte_GAP; y++) {
                        farbe(i, y, Farbe.RAHMENPOLICE_ABWEICHUNG);
                    }
                }
            }
        }
        return Prüf_Rahm2;
    }

    private boolean abweichung(int i) {
        final int Spalte_SBKH = 11;
        final int Spalte_SBKV = 12;
        final int Spalte_SBKT = 13;
        final int Spalte_Brief = 14;
        final int Spalte_FS = 15;
        final int Spalte_GAP = 16;
        return !gleich(Cells(i, Spalte_Brief), Cells(i - 1, Spalte_Brief))
                | !gleich(Cells(i, Spalte_GAP), Cells(i - 1, Spalte_GAP))
                | !gleich(Cells(i, Spalte_SBKH), Cells(i - 1, Spalte_SBKH))
                | !gleich(Cells(i, Spalte_FS), Cells(i - 1, Spalte_FS))
                | !gleich(Cells(i, Spalte_SBKV), Cells(i - 1, Spalte_SBKV))
                | (!gleich(Cells(i, Spalte_SBKT), Cells(i - 1, Spalte_SBKT))
                        & !gleichText(Cells(i, Spalte_SBKT), ""));
    }

    /**
     * {@code Sub SortierenWKZ()}: Excel-Sortierung von Flotte!A6:Q3005 nach D aufsteigend, E absteigend,
     * F aufsteigend, L absteigend, M absteigend. Excel-Regeln: Zahlen vor Text, Text ohne Gross-/Kleinschreibung,
     * leere Zellen immer am Ende, stabile Sortierung. {@code Header:=xlGuess} wird als "keine Kopfzeile" behandelt
     * (siehe docs/abweichungen.md).
     */
    void SortierenWKZ() {
        final String b = "Flotte";
        final int von = 6;
        final int bis = 3005;
        final int spalten = 17;
        List<Object[]> zeilen = new ArrayList<>();
        for (int z = von; z <= bis; z++) {
            Object[] r = new Object[spalten + 1];
            for (int s = 1; s <= spalten; s++) {
                r[s] = mappe.hatInhalt(b, z, s) ? mappe.wert(b, z, s) : null;
            }
            zeilen.add(r);
        }
        int[][] schluessel = {{4, 0}, {5, 1}, {6, 0}, {12, 1}, {13, 1}};
        zeilen.sort((x, y) -> {
            for (int[] k : schluessel) {
                int c = excelVergleich(x[k[0]], y[k[0]], k[1] == 1);
                if (c != 0) {
                    return c;
                }
            }
            return 0;
        });
        for (int z = von; z <= bis; z++) {
            Object[] r = zeilen.get(z - von);
            for (int s = 1; s <= spalten; s++) {
                Object alt = mappe.hatInhalt(b, z, s) ? mappe.wert(b, z, s) : null;
                if (r[s] != alt) {
                    mappe.setze(b, z, s, r[s]);
                }
            }
        }
    }

    private static int excelVergleich(Object a, Object b, boolean absteigend) {
        boolean la = a == null || (a instanceof String s && s.isEmpty());
        boolean lb = b == null || (b instanceof String s && s.isEmpty());
        if (la || lb) {
            return la == lb ? 0 : (la ? 1 : -1); // leer immer zuletzt
        }
        int ra = rang(a);
        int rb = rang(b);
        int c;
        if (ra != rb) {
            c = Integer.compare(ra, rb);
        } else if (a instanceof Double x && b instanceof Double y) {
            c = Double.compare(x, y);
        } else if (a instanceof Boolean x && b instanceof Boolean y) {
            c = Boolean.compare(x, y);
        } else {
            c = Vba.lcase(a.toString()).compareTo(Vba.lcase(b.toString()));
        }
        return absteigend ? -c : c;
    }

    private static int rang(Object v) {
        if (v instanceof Double) {
            return 0;
        }
        if (v instanceof String) {
            return 1;
        }
        if (v instanceof Boolean) {
            return 2;
        }
        return 3;
    }
}

package de.flotte.tarif.kern.rechner;

import de.flotte.tarif.kern.api.Berechtigung;
import de.flotte.tarif.kern.api.Farbe;
import de.flotte.tarif.kern.daten.TarifParameter;
import de.flotte.tarif.kern.mappe.Arbeitsmappe;
import de.flotte.tarif.kern.vba.Vba;

/**
 * Port von "Modul1", Teil 3: {@code Ergänzen_Prüfen} (Fahrzeugpruefung, Faktoren, Beitraege, Angebotstabelle),
 * {@code VolumenKontrolle} sowie die Pruefung der manuell eingegebenen Bestandsstruktur
 * ({@code schv_Einzeljahre_prüfen}, {@code schv_Gesamtjahre_prüfen}).
 *
 * <p>Nicht portiert (Phase 2, siehe docs/offene-punkte.md): Befüllung der Kunden-Output-Blaetter
 * ({@code Befüllung_Output_Mittel/Groß}, {@code Rechne*_Groß}) und das Kopieren in eine neue Arbeitsmappe. Die dort
 * berechneten Endergebnisse (Summen, Stempel, Spezifikationen, Nettoisiert) werden hier direkt ermittelt.
 */
public final class Modul1 extends Modul1Gesamtflotte {

    // Spalten des Blatts Flotte
    static final int Spalte_Anzahl = 1;
    static final int Spalte_SaisonKZ = 2;
    static final int Spalte_AKZ = 3;
    static final int Spalte_WKZ = 4;
    static final int Spalte_Sfv = 5;
    static final int Spalte_GefGut = 6;
    static final int Spalte_Herst = 7;
    static final int Spalte_Typ = 8;
    static final int Spalte_kW = 9;
    static final int Spalte_AnzPl = 10;
    static final int Spalte_SBKH = 11;
    static final int Spalte_SBKV = 12;
    static final int Spalte_SBKT = 13;
    static final int Spalte_Brief = 14;
    static final int Spalte_FS = 15;
    static final int Spalte_GAP = 16;
    static final int Spalte_JBBKH = 18;
    static final int Spalte_JBBKasko = 19;
    static final int Spalte_JBBBrief = 20;
    static final int Spalte_JBBGesamt = 21;
    static final int Spalte_SaisonBTG = 22;

    /** Wie {@code Ergänzen_Prüfen} zuletzt geendet hat. */
    public enum Ausgang {
        /** Berechnung vollstaendig (Original: Kunden-Datei erzeugt) */
        FERTIG,
        /** Weiterleitung zur Volumen-Kontrolle (erster Durchlauf) */
        VOLUMENKONTROLLE,
        /** Fehlende oder widerspruechliche Fahrzeugangaben (Faerbungen beachten) */
        EINGABEFEHLER,
        /** Migrationsnachlaesse ohne Berechtigung */
        MIGRATION_OHNE_BERECHTIGUNG,
        /** Kasko-Schaeden ohne Kasko-Bestand */
        KASKO_WIDERSPRUCH,
        /** Anzahl KH-Vertraege passt nicht (Flottenkriterium bzw. Mittel/Gross) */
        ANZAHL_KH_VERTRAEGE,
        /** Anwender moechte Eingaben aendern (violette Zeilen) */
        RAHMENPOLICE_AENDERN,
        /** Anwender verneint Plausibilitaetsrueckfrage Werk-/Gueterverkehr */
        PLAUSIBILITAET_VERNEINT,
        /** Gesamtnachlass (Istgroesse) ueber der zulaessigen Grenze */
        NACHLASS_ZU_HOCH
    }

    /** Ergebnisse des letzten vollstaendigen Laufs (im Original: Kunden-Datei). */
    public static final class Endergebnis {
        public double[] credFaktor = new double[4];
        public double istgroesse;
        public double summeKH, summeKasko, summeSchutzbrief, summeGesamt, summeSaison;
        public double bruttoKH, bruttoKasko, bruttoSchutzbrief, bruttoGesamt, bruttoSaison;
        public String stempel;
        public boolean rahmenpoliceKonform;
        public double summeFahrzeugNachlaesseAbs;
        /** Spezifikationen der Kunden-Datei: Wert in Zeile 1..60 (Spalte B), wie in der Kopie ersetzt. */
        public Object[] spezifikationenB = new Object[61];
        /** Nettoisierte Darstellung (nur bei Honorarmakler-Nachlass > 0): [Zeile][Spalte R..V], Summen netto/brutto. */
        public double[][] nettoisiert;
        public double[] nettoisiertSummeNetto;
        public double[] nettoisiertSummeBrutto;
        public int letzteZeile;
    }

    Ausgang ausgang;
    Endergebnis endergebnis;
    /** Ergebnis der letzten Pruefung von schv_Einzeljahre/Gesamtjahre. */
    boolean letzteStrukturpruefungOk;

    public Modul1(Arbeitsmappe mappe, TarifParameter p, Berechtigung b, Antwortgeber a) {
        super(mappe, p, b, a);
    }

    public Ausgang ausgang() {
        return ausgang;
    }

    public Endergebnis endergebnis() {
        return endergebnis;
    }

    public java.util.Map<String, java.util.Map<Long, Farbe>> farben() {
        return farben;
    }

    public java.util.List<de.flotte.tarif.kern.api.Meldung> meldungen() {
        return meldungen;
    }

    public String art() {
        return Art;
    }

    public double hmnl() {
        return HMNL;
    }

    /** Letzte belegte Zeile im Blatt Flotte (Spalte D), mindestens 5. */
    int letzteFahrzeugzeileBelegt() {
        int z = 5;
        for (int r = 6; r <= 3005; r++) {
            if (mappe.hatInhalt("Flotte", r, Spalte_WKZ) || mappe.hatInhalt("Flotte", r, Spalte_Anzahl)) {
                z = r;
            }
        }
        return z;
    }

    /** Ausnahme fuer {@code Exit Sub} aus tief verschachtelten Teilen von Ergänzen_Prüfen. */
    private static final class SubEnde extends RuntimeException {
        final Ausgang ausgang;

        SubEnde(Ausgang ausgang) {
            super(null, null, false, false);
            this.ausgang = ausgang;
        }
    }

    public void Ergänzen_Prüfen() {
        ErgaenzenPruefen ep = new ErgaenzenPruefen();
        try {
            ep.ausfuehren();
            ausgang = ep.ausgang;
        } catch (SubEnde e) {
            ausgang = e.ausgang;
        }
    }

    /** Lokale Variablen und Ablauf von {@code Ergänzen_Prüfen}. */
    private final class ErgaenzenPruefen {
        static final int N = 3006;
        Ausgang ausgang;
        boolean Alles_OK;
        int letzte_Zeile;
        boolean Alles_OK_Zeile;
        long Ende;
        long erledigt;
        String Hilfe = "";
        final long[] Anzahl_Fzg = new long[N];
        long WKZ;
        final long[] WKZGruppe = new long[N];
        final long[] WKZGruppe_sbkomp = new long[N];
        String segment = "";
        boolean Sfv;
        boolean GefGut;
        boolean Fernverkehr;
        long Größe;
        long Zeile_Liste;
        long HSN;
        String TSN = "";
        long typklKH, typklKV, typklKT;
        long KW;
        long Neuwert;
        double t;
        long AnzPl;
        long KH, KV, KT;
        double sbkh, sbkv, sbkt;
        boolean Classic;
        boolean FS;
        boolean GAP;
        final double[] NLFzg = new double[N];
        final long[][] schv_Tableau = new long[10][4];
        boolean Kasko_Existenz;
        boolean schreib_KH, schreib_KV, schreib_KT;
        long wkzmix, wkzmix_KH, wkzmix_KV, wkzmix_KT;
        long RisSegg, RisSegf;
        long Staerke;
        long Grenze;
        long Staerke_KH, Staerke_KV;
        long Gruppe_Sfv;
        String sbkomp_KH = "", sbkomp_Kasko = "";
        final double[][] SBZähler = new double[10][4];
        final long[][] SBZählerAnz = new long[17][4];
        final long[][][] SfvZähler = new long[10][4][2];
        final long[][] FernVKZähler = new long[4][2];
        final long[] Neuwertzähler = new long[4];
        final long[] NeuwertAnzzähler = new long[4];
        /** Im Original {@code As Single}: einfache Genauigkeit. */
        final float[][] SBCode = new float[4][79];
        final double[][][] Faktor_Größe = new double[4][3][4];
        final double[][] faktor_Typklassenmodul = new double[3][4];
        long KHVerträge;
        final double[] Cred_Faktor = new double[4];
        final double[][] Vor_Faktoren = new double[3][N];
        final double[][] Nach_Faktoren = new double[3][N];
        final double[] VSV_Btg = new double[N];
        double Summand, Mindest, Beitrag;
        double BeitragGesamt_KH, BeitragGesamt_Kasko, BeitragGesamt_VSV, BeitragGesamt_Gesamt, BeitragGesamt_Saison;
        String Hilfe_string = "";
        long Hilfe_num, Hilfe_num2, Hilfe_num3;
        double Hilfe_Double, Hilfe_Double2;
        final double[][][] Modul = new double[3][3][4];
        final double[][][] Modul_kumuliert = new double[3][3][4];
        double btgevwf, btgo3;
        double Istgröße;
        double Summe_abs_FzgNachlass;
        long Werk_Zähler, Güter_Zähler, WLfw_Zähler, GLfw_Zähler;
        String TextBaustein = "", TextBaustein2 = "";
        double Volumen_Faktor;
        final double[] SBZählerGes = new double[4];
        final double[] SBZählerGesAnz = new double[4];
        final long[] Max_Stelle = new long[5];
        boolean durchlassen;
        double sbkv_save, sbkt_save;
        int letzte_Zeile_Angebote;
        double Faktor_fschutz_Angebote, Faktor_GAP_Angebote, Faktor_Gefgut_Angebote;
        final double[] Angebot = new double[16];
        String sbkomp = "";
        final String[] sbkomp_Rumpf_last = new String[3];
        final String[] sbkomp_Rumpf_jetzt = new String[3];
        final double[][] faktor_sbkomp_Angebote = new double[4][5];
        final double[][] faktor_sbkomp_last = new double[4][5];
        String Stempel = "";
        boolean SfvFSGAP;
        boolean Prüf_Rahm;
        double Monate;
        final double[] Saisonmonate = new double[N];
        String TextFragment = "";
        long NeuwertGrenze;
        long Ris; // im Original undeklariert (Variant)
        long Ris_Nr;
        double Maximum;
        long Anzahl_Angebot_SB;

        void ausfuehren() {
            Gesamtflotte_einlesen(false);
            Migration_lesen();
            if (!Underwriter_eng && Zweck_Migration) {
                MsgBox("Du hast mit Migrationsnachlässen oder -zuschlägen gearbeitet, obwohl du dazu nicht "
                        + "berechtigt bist.", vbCritical + vbOKOnly, "Flottenrechner-Navigator");
                throw new SubEnde(Ausgang.MIGRATION_OHNE_BERECHTIGUNG);
            }
            Activate("Flotte");
            if (T(erste_Zeile_Flotte + 1, Spalte_WKZ).isEmpty()) {
                letzte_Zeile = erste_Zeile_Flotte;
            } else {
                letzte_Zeile = (int) Minimum(endeNachUnten("Flotte", erste_Zeile_Flotte, Spalte_WKZ),
                        3000 + erste_Zeile_Flotte - 1);
            }
            Alles_OK = true;
            leereBereich("Flotte", erste_Zeile_Flotte, Spalte_JBBKH, 3005, Spalte_SaisonBTG);

            initialisierung();
            Schreib_schv(true, true, true, 0, 0, true);
            Summe_abs_FzgNachlass = 0;
            SortierenWKZ();

            for (int i = erste_Zeile_Flotte; i <= letzte_Zeile; i++) {
                Alles_OK_Zeile = true;
                zeilePruefen(i);
                if (!Alles_OK_Zeile) {
                    Alles_OK = false;
                }
                if (Alles_OK) {
                    zeileFaktoren(i);
                }
            }

            if (Alles_OK && Konstanz) {
                Kasko_Existenz = false;
                for (int j = 1; j <= 9; j++) {
                    if (schv_Tableau[j][2] + schv_Tableau[j][3] > 0) {
                        Kasko_Existenz = true;
                    }
                }
                if (D("Gesamt-Flotte", Zeile_schv_anzahl_KF, 2) > 0 && !Kasko_Existenz) {
                    Alles_OK = false;
                    MsgBox("Widerspruch: In der Schadenvergangenheit sind Kasko-Schäden, aber es gibt dort keinen "
                            + "Kasko-Bestand. ", vbCritical, "Flottenrechner-Navigator");
                    throw new SubEnde(Ausgang.KASKO_WIDERSPRUCH);
                }
            }

            if (Alles_OK) {
                anzahlKhVertraege();
            }

            if (Alles_OK) {
                tableauUndPlausibilitaet();
                sbUndGroesse();
                rechentableau();
                if (!gleichText(Range("VolumenKontrolle", "B100"), "ja")
                        || CDbl(Range("VolumenKontrolle", "B101")) > 0) {
                    if (!Underwriter) {
                        MsgBox("Du wirst zur Kontrolle der Angaben über Volumen und Struktur der "
                                + "Schadenvergangenheit weitergeleitet.", vbInformation + vbOKOnly,
                                "Flottenrechner-Navigator");
                    }
                    Activate("VolumenKontrolle");
                    throw new SubEnde(Ausgang.VOLUMENKONTROLLE);
                }
                Activate("Flotte");
                beitraege();
                angebote();
                abschluss();
                ausgang = Ausgang.FERTIG;
            } else {
                MsgBox("Du hast widersprüchliche oder unvollständige Angaben gemacht. "
                        + "Bitte beachte die roten bzw. goldenen Färbungen.", vbCritical + vbOKOnly,
                        "Flottenrechner-Navigator");
                ausgang = Ausgang.EINGABEFEHLER;
            }
        }

        private void initialisierung() {
            for (int i = 1; i <= 9; i++) {
                for (int Sparte = 1; Sparte <= 3; Sparte++) {
                    schv_Tableau[i][Sparte] = 0;
                    SfvZähler[i][Sparte][0] = 0;
                    SfvZähler[i][Sparte][1] = 0;
                    FernVKZähler[Sparte][0] = 0;
                    FernVKZähler[Sparte][1] = 0;
                    Neuwertzähler[Sparte] = 0;
                    NeuwertAnzzähler[Sparte] = 0;
                }
            }
            if (SBMehrheit) {
                for (int j = 1; j <= 3; j++) {
                    if (j == 2) {
                        Ende = 78;
                    } else {
                        Ende = 12;
                    }
                    for (int i = 1; i <= Ende; i++) {
                        SBCode[j][i] = 0;
                        if (j == 1) {
                            if (RückKT_SBKasko(j, i) == 500) {
                                SBCode[j][i] = 0.1f;
                            }
                        } else if (j == 2 && RückKT_SBKasko(j, i) == 150) {
                            double kv = RückKV_SBKasko(j, i);
                            if (kv == 300) {
                                SBCode[j][i] = 0.2f;
                            } else if (kv == 500) {
                                SBCode[j][i] = 0.4f;
                            } else if (kv == 1000) {
                                SBCode[j][i] = 0.3f;
                            } else if (kv == 2500) {
                                SBCode[j][i] = 0.1f;
                            }
                        } else if (j == 3) {
                            double kt = RückKT_SBKasko(j, i);
                            if (kt == 0) {
                                SBCode[j][i] = 0.2f;
                            } else if (kt == 150) {
                                SBCode[j][i] = 0.3f;
                            } else if (kt == 500) {
                                SBCode[j][i] = 0.1f;
                            }
                        }
                    }
                }
            }
            for (int j = 1; j <= 9; j++) {
                for (int Sparte = 1; Sparte <= 3; Sparte++) {
                    SBZähler[j][Sparte] = 0;
                    SBZählerAnz[j][Sparte] = 0;
                }
            }
            Werk_Zähler = 0;
            Güter_Zähler = 0;
            WLfw_Zähler = 0;
            GLfw_Zähler = 0;
            for (int i = 1; i <= 2; i++) {
                for (int j = 1; j <= 2; j++) {
                    for (int Sparte = 1; Sparte <= 3; Sparte++) {
                        Modul_kumuliert[i][j][Sparte] = 0;
                    }
                }
            }
        }

        // ------------------------------------------------------------------------------------------------
        // Zeilenpruefung (Original Zeilen 2748-3279)
        // ------------------------------------------------------------------------------------------------

        private void zeilePruefen(int i) {
            farbeBereich(i, 1, i, Spalte_NLFzg, Farbe.NORMAL);
            farbeBereich(i, Spalte_JBBKH, i, Spalte_SaisonBTG, Farbe.KEINE_EINGABE);

            Anzahl_Fzg[i] = 0;
            if (IsNumeric(i, Spalte_Anzahl)) {
                Anzahl_Fzg[i] = L(i, Spalte_Anzahl);
            }
            if (Anzahl_Fzg[i] <= 0 || Anzahl_Fzg[i] != Int(Anzahl_Fzg[i])) {
                Alles_OK_Zeile = false;
                farbe(i, Spalte_Anzahl, Farbe.WIDERSPRUCH);
            }

            if (!T(i, Spalte_AKZ).isEmpty() & D(i, Spalte_Anzahl) > 1) {
                Alles_OK_Zeile = false;
                farbe(i, Spalte_AKZ, Farbe.WIDERSPRUCH);
            }

            WKZ = 0;
            if (IsNumeric(i, Spalte_WKZ)) {
                WKZ = L(i, Spalte_WKZ);
            } else {
                segment = UCase(T(i, Spalte_WKZ));
                WKZ = bestimme_WKZ(segment);
            }
            if (in(WKZ, 112, 140, 150, 251, 261, 351, 359, 361, 382, 401, 411, 451, 532, 542, 551, 561, 571, 581,
                    591, 621, 651, 661, 701, 702, 703, 705, 707, 708, 709, 710, 712, 713)) {
                setze(i, Spalte_WKZ, WKZ);
            } else if (in(WKZ, 721, 722, 723)) {
                // keine Aktion (wie im Original)
            } else {
                Alles_OK_Zeile = false;
                farbe(i, Spalte_WKZ, Farbe.WIDERSPRUCH);
            }

            if (WKZ == 112) {
                WKZGruppe[i] = 112;
            } else if (WKZ == 140 || WKZ == 150) {
                WKZGruppe[i] = 150;
            } else if (WKZ == 251 || WKZ == 261) {
                WKZGruppe[i] = 200;
            } else if (WKZ >= 351 && WKZ <= 382) {
                WKZGruppe[i] = 300;
            } else if (WKZ == 401 || WKZ == 411) {
                WKZGruppe[i] = 400;
            } else if (WKZ == 451) {
                WKZGruppe[i] = 451;
            } else if (WKZ >= 532 && WKZ <= 591) {
                WKZGruppe[i] = 500;
            } else if (WKZ >= 621 && WKZ <= 661) {
                WKZGruppe[i] = 600;
            } else if (WKZ >= 701 && WKZ <= 723) {
                WKZGruppe[i] = 700;
            }

            if (!Alles_OK_Zeile) {
                return;
            }

            // Sonderfahrzeug-Vermietung
            Sfv = false;
            if (LCase(T(i, Spalte_Sfv)).equals("x")) {
                Sfv = true;
                if (WKZGruppe[i] == 200) {
                    WKZ = 261;
                }
                if (WKZGruppe[i] == 300) {
                    WKZ = 361;
                }
                if (WKZGruppe[i] == 400) {
                    WKZ = 411;
                }
                if (WKZGruppe[i] == 500) {
                    WKZ = 591;
                }
                if (WKZGruppe[i] == 600) {
                    WKZ = 661;
                }
            } else {
                leere(i, Spalte_Sfv);
            }
            if (WKZGruppe[i] == 150) {
                if (Sfv) {
                    Alles_OK_Zeile = false;
                    farbe(i, Spalte_Sfv, Farbe.WIDERSPRUCH);
                } else {
                    farbe(i, Spalte_Sfv, Farbe.KEINE_EINGABE);
                }
            }

            if (WKZGruppe[i] == 300) {
                WKZGruppe_sbkomp[i] = WKZ == 351 ? 301 : 302;
            } else if (WKZGruppe[i] == 400) {
                WKZGruppe_sbkomp[i] = WKZ == 401 ? 401 : 402;
            } else if (WKZGruppe[i] == 500) {
                WKZGruppe_sbkomp[i] = (WKZ == 542 || WKZ == 551 || WKZ == 561 || WKZ == 571 || WKZ == 581) ? 501 : 502;
            } else {
                WKZGruppe_sbkomp[i] = WKZGruppe[i];
            }

            if (!Sfv) {
                if (WKZ == 351 || WKZ == 401 || WKZ == 581) {
                    Werk_Zähler = Werk_Zähler + Anzahl_Fzg[i];
                } else if (WKZ == 361 || WKZ == 411 || WKZ == 591) {
                    Güter_Zähler = Güter_Zähler + Anzahl_Fzg[i];
                } else if (WKZ == 251) {
                    WLfw_Zähler = WLfw_Zähler + Anzahl_Fzg[i];
                } else if (WKZ == 261) {
                    GLfw_Zähler = GLfw_Zähler + Anzahl_Fzg[i];
                }
            }

            // Gefahrgut / Fernverkehr
            String gg = LCase(T(i, Spalte_GefGut));
            if (gg.equals("x")) {
                GefGut = true;
                Fernverkehr = false;
            } else if (gg.equals("f")) {
                GefGut = false;
                Fernverkehr = true;
            } else {
                GefGut = false;
                Fernverkehr = false;
            }
            if ((WKZGruppe[i] < 200 || WKZGruppe[i] == 600 || WKZ == 571) && GefGut) {
                farbe(i, Spalte_GefGut, Farbe.WIDERSPRUCH);
                Alles_OK_Zeile = false;
            } else if (WKZ != 651 && (Fernverkehr || gg.equals("n"))) {
                farbe(i, Spalte_GefGut, Farbe.WIDERSPRUCH);
                Alles_OK_Zeile = false;
            } else if (WKZ == 651 && (!gg.equals("f") && !gg.equals("n"))) {
                farbe(i, Spalte_GefGut, Farbe.WIDERSPRUCH);
                Alles_OK_Zeile = false;
            } else {
                farbe(i, Spalte_GefGut, Farbe.NORMAL);
            }

            if (Art.equals("Groß")) {
                farbeBereich(i, Spalte_Herst, i, Spalte_AnzPl, Farbe.KEINE_EINGABE);
            } else {
                mittelflotteFelder(i);
            }

            sparteUndSb(i);
        }

        /** Nur Mittelflotten: Leistung/Wert, HSN/TSN, Tonnage, Saison, Plaetze (Original 2901-3082). */
        private void mittelflotteFelder(int i) {
            if (IsNumeric(i, Spalte_kW)) {
                KW = (long) Int(D(i, Spalte_kW));
                if (WKZGruppe[i] == 600) {
                    Neuwert = KW;
                }
            } else {
                leere(i, Spalte_kW);
                KW = 0;
                Neuwert = 0;
            }
            if (IsNumeric(i, Spalte_AnzPl) && WKZGruppe[i] == 600) {
                AnzPl = (long) Int(D(i, Spalte_AnzPl));
            } else {
                leere(i, Spalte_AnzPl);
            }

            if (WKZGruppe[i] == 112 || WKZGruppe[i] == 150) {
                Zeile_Liste = 0;
                HSN = 0;
                TSN = "";
                if (IsNumeric(i, Spalte_Herst)) {
                    HSN = L(i, Spalte_Herst);
                }
                TSN = T(i, Spalte_Typ);
                if (HSN > 0) {
                    Zeile_Liste = get_Zeile_typkl(HSN, TSN);
                }
                if (Zeile_Liste > 0) {
                    int zl = (int) Zeile_Liste;
                    typklKH = L("typkl", zl, Spalte_Liste_typklKH);
                    typklKV = L("typkl", zl, Spalte_Liste_typklKV);
                    typklKT = L("typkl", zl, Spalte_Liste_typklKT);
                    KW = L("typkl", zl, Spalte_Liste_kW);
                    farbeBereich(i, Spalte_kW, i, Spalte_AnzPl, Farbe.KEINE_EINGABE);
                    setze(i, Spalte_kW, KW);
                } else if (HSN > 0) {
                    Alles_OK_Zeile = false;
                    farbeBereich(i, Spalte_Herst, i, Spalte_Typ, Farbe.WIDERSPRUCH);
                }

                if (HSN == 0 && TSN.isEmpty()) {
                    if (KW == 0) {
                        Alles_OK_Zeile = false;
                        farbe(i, Spalte_kW, Farbe.KEINE_EINGABE);
                        farbeBereich(i, Spalte_Herst, i, Spalte_Typ, Farbe.ERGAENZEN);
                    } else if (KW < 0 || KW > 1500) {
                        Alles_OK_Zeile = false;
                        farbe(i, Spalte_kW, Farbe.WIDERSPRUCH);
                    } else {
                        if (WKZGruppe[i] == 112) {
                            if (KW <= 60) {
                                typklKH = 16;
                                typklKV = 14;
                                typklKT = 14;
                            } else if (KW <= 77) {
                                typklKH = 16;
                                typklKV = 19;
                                typklKT = 16;
                            } else if (KW <= 99) {
                                typklKH = 16;
                                typklKV = 19;
                                typklKT = 19;
                            } else if (KW <= 125) {
                                typklKH = 16;
                                typklKV = 19;
                                typklKT = 21;
                            } else if (KW <= 190) {
                                typklKH = 18;
                                typklKV = 23;
                                typklKT = 23;
                            } else {
                                typklKH = 19;
                                typklKV = 27;
                                typklKT = 26;
                            }
                        } else if (WKZGruppe[i] == 150) {
                            typklKH = 0;
                            typklKV = 21;
                            typklKT = 22;
                        } else {
                            throw Fatal_Error("Ergänzen_Prüfen: Typklassen");
                        }
                    }
                } else if (Zeile_Liste == 0) {
                    Alles_OK_Zeile = false;
                    farbeBereich(i, Spalte_Herst, i, Spalte_Typ, Farbe.WIDERSPRUCH);
                    farbe(i, Spalte_kW, Farbe.GGF_EINGEBEN);
                }
            } else if (WKZ == 532 || WKZ == 581 || WKZ == 591) {
                t = 0;
                if (IsNumeric(i, Spalte_Typ)) {
                    t = D(i, Spalte_Typ);
                } else {
                    leere(i, Spalte_Typ);
                }
                if (t <= 0 || t > 60) {
                    Alles_OK_Zeile = false;
                    farbe(i, Spalte_Typ, T(i, Spalte_Typ).isEmpty() ? Farbe.ERGAENZEN : Farbe.WIDERSPRUCH);
                }
            } else {
                leereBereich(i, Spalte_Herst, i, Spalte_Typ);
                farbeBereich(i, Spalte_Herst, i, Spalte_Typ, Farbe.KEINE_EINGABE);
            }

            if (((WKZGruppe[i] >= 200 && WKZGruppe[i] <= 451) && (KW <= 0 || KW > 1200))
                    || (WKZGruppe[i] == 600 && (KW <= 0 || KW >= 1000000))) {
                Alles_OK_Zeile = false;
                if (KW == 0) {
                    leere(i, Spalte_kW);
                    farbe(i, Spalte_kW, Farbe.ERGAENZEN);
                } else {
                    farbe(i, Spalte_kW, Farbe.WIDERSPRUCH);
                }
            } else if (WKZGruppe[i] == 500 || WKZGruppe[i] == 700) {
                leere(i, Spalte_kW);
                farbe(i, Spalte_kW, Farbe.KEINE_EINGABE);
            }

            // Saison-Kennzeichen
            if (IsNumeric(i, Spalte_SaisonKZ)) {
                if (T(i, Spalte_SaisonKZ).isEmpty()) {
                    Monate = 0;
                } else {
                    Monate = D(i, Spalte_SaisonKZ);
                    if (Monate > 12 || Monate <= 0) {
                        Alles_OK_Zeile = false;
                        farbe(i, Spalte_SaisonKZ, Farbe.WIDERSPRUCH);
                    }
                }
            } else {
                leere(i, Spalte_SaisonKZ);
            }

            // Plaetze (Busse)
            Hilfe_num = 0;
            if (T(i, Spalte_AnzPl).isEmpty()) {
                if (WKZGruppe[i] == 600) {
                    Alles_OK_Zeile = false;
                    farbe(i, Spalte_AnzPl, Farbe.ERGAENZEN);
                    Hilfe_num = 1;
                } else {
                    farbe(i, Spalte_AnzPl, Farbe.KEINE_EINGABE);
                    leere(i, Spalte_AnzPl);
                }
            } else if (!IsNumeric(i, Spalte_AnzPl)) {
                AnzPl = 0;
            }
            if (WKZGruppe[i] == 600 && (AnzPl < 9 || AnzPl > 999) && Hilfe_num == 0) {
                Alles_OK_Zeile = false;
                farbe(i, Spalte_AnzPl, Farbe.WIDERSPRUCH);
            } else if (WKZGruppe[i] != 112 && WKZGruppe[i] != 600) {
                farbe(i, Spalte_AnzPl, Farbe.KEINE_EINGABE);
            }
        }

        /** Sparten, Selbstbehalte, Schutzbrief, Fahrerschutz, GAP, Fahrzeug-Nachlass (Original 3086-3275). */
        private void sparteUndSb(int i) {
            KH = 0;
            KV = 0;
            KT = 0;
            sbkh = -1;
            sbkv = -1;
            sbkt = -1;
            if (T(i, Spalte_SBKH).isEmpty()) {
                leere(i, Spalte_SBKH);
            } else if (IsNumeric(i, Spalte_SBKH)) {
                KH = 1;
                sbkh = D(i, Spalte_SBKH);
            } else {
                Alles_OK_Zeile = false;
                farbe(i, Spalte_SBKH, Farbe.WIDERSPRUCH);
            }
            if (T(i, Spalte_SBKV).isEmpty()) {
                leere(i, Spalte_SBKV);
            } else if (IsNumeric(i, Spalte_SBKV)) {
                KV = 1;
                sbkv = D(i, Spalte_SBKV);
            } else {
                Alles_OK_Zeile = false;
                farbe(i, Spalte_SBKV, Farbe.WIDERSPRUCH);
            }
            if (T(i, Spalte_SBKT).isEmpty()) {
                leere(i, Spalte_SBKT);
            } else if (IsNumeric(i, Spalte_SBKT)) {
                if (KV == 0) {
                    KT = 1;
                    sbkv = 0;
                }
                sbkt = D(i, Spalte_SBKT);
            } else {
                Alles_OK_Zeile = false;
                farbe(i, Spalte_SBKT, Farbe.WIDERSPRUCH);
            }

            if (WKZ == 571) {
                if (KH == 1) {
                    Alles_OK_Zeile = false;
                    farbe(i, Spalte_SBKH, Farbe.ERGAENZEN);
                } else {
                    farbe(i, Spalte_SBKH, Farbe.KEINE_EINGABE);
                }
            } else {
                if (KH == 0) {
                    Alles_OK_Zeile = false;
                    farbe(i, Spalte_SBKH, Farbe.ERGAENZEN);
                } else if (!inD(sbkh, 0, 150, 200, 300, 400, 500, 750, 1000, 1500, 2500)) {
                    Alles_OK_Zeile = false;
                    farbe(i, Spalte_SBKH, Farbe.WIDERSPRUCH);
                }
            }

            if (KV == 1) {
                if (inD(sbkv, 0, 150, 200, 300, 400, 500, 750, 1000, 1500, 2500, 5000, 10000)) {
                    if (sbkv < sbkt || (sbkv >= 5000 && sbkt < 500) || (sbkv >= 10000 && sbkt < 1000)
                            || WKZ == 112 && Sfv && (sbkv == 200 || sbkv == 400 || sbkv == 750 || sbkv == 1500)) {
                        Alles_OK_Zeile = false;
                        farbe(i, Spalte_SBKV, Farbe.WIDERSPRUCH);
                    }
                } else {
                    Alles_OK_Zeile = false;
                    farbe(i, Spalte_SBKV, Farbe.WIDERSPRUCH);
                }
            }

            if (KV + KT == 1) {
                if (inD(sbkt, 0, 150, 200, 300, 400, 500, 750, 1000, 1500, 2500, 5000, 10000)) {
                    if (WKZ == 112 && Sfv && (sbkt == 200 || sbkt == 400 || sbkt == 750 || sbkt == 1500)) {
                        Alles_OK_Zeile = false;
                        farbe(i, Spalte_SBKT, Farbe.WIDERSPRUCH);
                    }
                } else {
                    Alles_OK_Zeile = false;
                    farbe(i, Spalte_SBKT, Farbe.WIDERSPRUCH);
                }
            }

            if (SBMehrheit && Alles_OK_Zeile) {
                if (WKZ != 571) {
                    int c = Code_SBKasko(0, sbkh);
                    SBCode[1][c] = (float) (SBCode[1][c] + Anzahl_Fzg[i]);
                }
                if (KV == 1) {
                    int c = Code_SBKasko(sbkv, sbkt);
                    SBCode[2][c] = (float) (SBCode[2][c] + Anzahl_Fzg[i]);
                } else if (KT == 1) {
                    int c = Code_SBKasko(sbkv, sbkt);
                    SBCode[3][c] = (float) (SBCode[3][c] + Anzahl_Fzg[i]);
                }
            }

            // Schutzbrief (Classic)
            if (LCase(T(i, Spalte_Brief)).equals("x")) {
                setze(i, Spalte_Brief, "x");
                Classic = true;
                if ((WKZ != 112 && WKZ != 251) || Sfv) {
                    Alles_OK_Zeile = false;
                    farbe(i, Spalte_Brief, Farbe.WIDERSPRUCH);
                }
            } else {
                leere(i, Spalte_Brief);
                Classic = false;
                if ((WKZ != 112 && WKZ != 251) || Sfv) {
                    farbe(i, Spalte_Brief, Farbe.KEINE_EINGABE);
                }
            }

            // Fahrerschutz
            if (LCase(T(i, Spalte_FS)).equals("x")) {
                setze(i, Spalte_FS, "x");
                FS = true;
                if ((WKZGruppe[i] != 112 && WKZ != 251) || Sfv) {
                    Alles_OK_Zeile = false;
                    farbe(i, Spalte_FS, Farbe.WIDERSPRUCH);
                }
            } else {
                leere(i, Spalte_FS);
                FS = false;
                if ((WKZGruppe[i] != 112 && WKZ != 251) || Sfv) {
                    farbe(i, Spalte_FS, Farbe.KEINE_EINGABE);
                }
            }

            // GAP
            if (KV == 1 && WKZGruppe[i] == 112 && !Sfv) {
                Hilfe_string = "x";
            } else {
                Hilfe_string = LCase(T(i, Spalte_GAP));
            }
            if (WKZGruppe[i] == 112 && KV == 0 && Hilfe_string.equals("x")) {
                Hilfe_string = "Pkw ohne KV";
            }
            if (Hilfe_string.equals("x")) {
                if (WKZGruppe[i] == 112 && !Sfv) {
                    GAP = false;
                    if (KV == 1 && WKZGruppe[i] == 112) {
                        setze(i, Spalte_GAP, "x");
                    }
                    farbe(i, Spalte_GAP, Farbe.KEINE_EINGABE);
                } else if (KV == 1 && WKZGruppe[i] >= 150 && WKZGruppe[i] <= 600) {
                    GAP = true;
                } else {
                    Alles_OK_Zeile = false;
                    farbe(i, Spalte_GAP, Farbe.WIDERSPRUCH);
                }
            } else if (Hilfe_string.isEmpty()) {
                GAP = false;
                if (KV == 0 || WKZGruppe[i] < 150 || WKZGruppe[i] > 600) {
                    farbe(i, Spalte_GAP, Farbe.KEINE_EINGABE);
                }
            } else {
                Alles_OK_Zeile = false;
                farbe(i, Spalte_GAP, Farbe.WIDERSPRUCH);
            }

            // Fahrzeug-spezifischer Nachlass
            NLFzg[i] = 0;
            if (IsNumeric(i, Spalte_NLFzg)) {
                NLFzg[i] = D(i, Spalte_NLFzg);
            } else {
                leere(i, Spalte_NLFzg);
            }
            if (NLFzg[i] > Maximal_Nachlass_Fzg || (NLFzg[i] != 0 && WKZGruppe[i] != 112) || NLFzg[i] < -1) {
                Alles_OK_Zeile = false;
                farbe(i, Spalte_NLFzg, Farbe.WIDERSPRUCH);
            }
            if (NLFzg[i] != 0 && !UWKBVersion) {
                MsgBox("Du hast einen Fahrzeug-spezifischen Nachlass oder Zuschlag eingegeben, "
                        + "obwohl du nicht die Berechtigung dazu hast.", vbOKOnly + vbCritical, "Fehler");
                Alles_OK_Zeile = false;
                farbe(i, Spalte_NLFzg, Farbe.WIDERSPRUCH);
            }
            Summe_abs_FzgNachlass = Summe_abs_FzgNachlass + Math.abs(NLFzg[i]);
        }

        // ------------------------------------------------------------------------------------------------
        // Merkmale, Faktoren, Vertragszaehler (Original 3283-3833)
        // ------------------------------------------------------------------------------------------------

        private void zeileFaktoren(int i) {
            Grenze = -1;
            long g = WKZGruppe[i];
            if (g == 112 || g == 150) {
                if (Art.equals("Mittel")) {
                    if (g == 112) {
                        wkzmix_KH = WKZ * 1000 + typklKH;
                    } else {
                        wkzmix_KH = WKZ * 1000 + 10;
                    }
                    wkzmix_KV = WKZ * 1000 + typklKV;
                    wkzmix_KT = WKZ * 1000 + typklKT;
                } else {
                    wkzmix_KH = WKZ * 1000 + 10;
                    wkzmix_KV = wkzmix_KH;
                    wkzmix_KT = wkzmix_KH;
                }
            } else if (g == 200 || g == 300 || g == 400 || g == 451) {
                Grenze = Grenze_Berechnen(g, KW, WKZ);
            } else if (g == 500) {
                if (WKZ == 532 || WKZ == 581 || WKZ == 591) {
                    if (t <= 0.8 || Art.equals("Groß")) {
                        Grenze = 8;
                    } else if (t <= 3.5) {
                        Grenze = 35;
                    } else if (t <= 10) {
                        Grenze = 100;
                    } else if (t <= 24) {
                        Grenze = 240;
                    } else {
                        Grenze = 999;
                    }
                } else {
                    Grenze = 0;
                }
            } else if (g == 600) {
                if (AnzPl <= 29 || Art.equals("Groß")) {
                    AnzPl = 29;
                } else if (AnzPl <= 39) {
                    AnzPl = 39;
                } else if (AnzPl <= 69) {
                    AnzPl = 69;
                } else if (AnzPl <= 89) {
                    AnzPl = 89;
                } else {
                    AnzPl = 999;
                }
                Grenze = AnzPl;
                NeuwertGrenze = CLng((Int(Neuwert / 25000.0) + 1) * 25 - 1);
                if (NeuwertGrenze <= 49 || Art.equals("Groß")) {
                    NeuwertGrenze = 49;
                } else if (NeuwertGrenze > 299) {
                    NeuwertGrenze = 999;
                }
                if (NeuwertGrenze == 124 || NeuwertGrenze == 149) {
                    NeuwertGrenze = 60149;
                } else if (NeuwertGrenze == 249 || NeuwertGrenze == 274 || NeuwertGrenze == 299) {
                    NeuwertGrenze = 60299;
                } else {
                    NeuwertGrenze = 60000 + NeuwertGrenze;
                }
            } else if (g == 700) {
                Grenze = 0;
            }
            if (Grenze < 0 && g != 112 && g != 150) {
                throw Fatal_Error("Ergänzen_Prüfen: Grenze");
            }
            wkzmix = WKZ * 1000 + Grenze;

            if (g == 112 || g == 150) {
                if (KH == 1) {
                    Schreib_schv(true, false, false, wkzmix_KH, Anzahl_Fzg[i], false);
                }
                if (KV == 1) {
                    Schreib_schv(false, true, false, wkzmix_KV, Anzahl_Fzg[i], false);
                }
                if (KT == 1) {
                    Schreib_schv(false, false, true, wkzmix_KT, Anzahl_Fzg[i], false);
                }
            } else {
                schreib_KH = KH == 1;
                schreib_KV = KV == 1;
                schreib_KT = KT == 1;
                Schreib_schv(schreib_KH, schreib_KV, schreib_KT, wkzmix, Anzahl_Fzg[i], false);
            }

            // Risikosegmente und Staerke-Merkmal
            if (g == 112) {
                RisSegg = 11;
                RisSegf = 11;
                WKZ = 11000;
                if (KW <= 60) {
                    KW = 11060;
                } else if (KW <= 77) {
                    KW = 11077;
                } else if (KW <= 99) {
                    KW = 11099;
                } else if (KW <= 125) {
                    KW = 11125;
                } else if (KW <= 190) {
                    KW = 11190;
                } else {
                    KW = 11999;
                }
            } else if (g == 150) {
                RisSegg = 15;
                RisSegf = WKZ == 140 ? 14 : 15;
                WKZ = RisSegf * 1000;
            } else if (g == 200 || g == 300 || g == 400 || g == 451) {
                RisSegg = (long) Int(g / 10.0);
                if (WKZ == 359 || WKZ == 382) {
                    RisSegf = 36;
                } else {
                    RisSegf = (long) Int(WKZ / 10.0);
                }
                if (RisSegf == 25 || RisSegf == 26) {
                    Staerke = 200000 + Grenze;
                } else if (in(RisSegf, 35, 36, 40, 41, 45)) {
                    Staerke = (RisSegf * 10 + 1) * 1000 + Grenze;
                }
                if (RisSegf == 36) {
                    WKZ = RisSegf * 1000 + WKZ;
                } else {
                    WKZ = RisSegf * 1000;
                }
            } else if (g == 500) {
                RisSegg = 50;
                if (WKZ == 542 || WKZ == 561 || WKZ == 571) {
                    RisSegf = 54;
                } else if (WKZ == 551) {
                    RisSegf = 55;
                } else if (WKZ == 581) {
                    RisSegf = 58;
                } else if (WKZ == 532 || WKZ == 591) {
                    RisSegf = 59;
                }
                if (RisSegf == 58 || RisSegf == 59) {
                    Staerke = (RisSegf * 10 + 1) * 1000 + Grenze;
                } else if (RisSegf == 54) {
                    Staerke = 542000;
                } else if (RisSegf == 55) {
                    Staerke = 551000;
                }
                if (RisSegf == 55 || RisSegf == 58) {
                    WKZ = RisSegf * 1000;
                } else if (RisSegf == 54 || RisSegf == 59) {
                    WKZ = RisSegf * 1000 + WKZ;
                }
            } else if (g == 600) {
                RisSegg = 60;
                RisSegf = 60;
                Staerke_KH = RisSegf * 10000 + AnzPl;
                Staerke_KV = RisSegf * 10000;
                WKZ = RisSegf * 1000 + WKZ;
            } else if (g == 700) {
                RisSegg = 77;
                if (WKZ == 702 || WKZ == 710 || WKZ == 713) {
                    RisSegf = 72;
                } else if (WKZ == 707 || WKZ == 709) {
                    RisSegf = 77;
                } else {
                    RisSegf = 71;
                }
                Staerke = 700000;
                WKZ = RisSegf * 1000 + WKZ;
            }

            Gruppe_Sfv = Sfv ? RisSegg : 0;

            sbkomp_KH = Vba.formatNullen(g, 3) + ",00000," + Vba.formatNullen(sbkh, 5);
            sbkomp_Kasko = Vba.formatNullen(WKZGruppe_sbkomp[i], 3) + "," + Vba.formatNullen(sbkv, 5) + ","
                    + Vba.formatNullen(sbkt, 5);

            for (int s = 1; s <= 2; s++) {
                int Sparte;
                if (s == 1 && KH == 1) {
                    Sparte = 1;
                } else if (s == 2 && KV == 1) {
                    Sparte = 2;
                } else if (s == 2 && KT == 1) {
                    Sparte = 3;
                } else {
                    Sparte = 9;
                }
                Vor_Faktoren[s][i] = 1;
                Nach_Faktoren[s][i] = 1;
                if (Sparte <= 3) {
                    faktorenSparte(i, s, Sparte);
                }
            }

            // Vertragszaehler je Produktgruppe
            int j = 0;
            do {
                j = j + 1;
                if (j > 9) {
                    throw Fatal_Error("Ergänzen_Prüfen: Produktgruppe");
                }
            } while (!((j == 1 && g == 112) || (j == 2 && g == 150) || (j == 3 && g == 200) || (j == 4 && g == 300)
                    || (j == 5 && g == 400) || (j == 6 && g == 451) || (j == 7 && g == 500) || (j == 8 && g == 600)
                    || (j == 9 && g == 700)));

            for (int Sparte = 1; Sparte <= 3; Sparte++) {
                if ((KH == 1 && Sparte == 1) || (KV == 1 && Sparte == 2) || (KT == 1 && Sparte == 3)) {
                    schv_Tableau[j][Sparte] = schv_Tableau[j][Sparte] + Anzahl_Fzg[i];
                    if (g == 112 || g == 451 || g == 700 || WKZ == 26000 || WKZ == 36361 || WKZ == 41000
                            || WKZ == 59591 || WKZ == 60661) {
                        if (Sfv) {
                            SfvZähler[j][Sparte][1] = SfvZähler[j][Sparte][1] + Anzahl_Fzg[i];
                        } else {
                            SfvZähler[j][Sparte][0] = SfvZähler[j][Sparte][0] + Anzahl_Fzg[i];
                        }
                    } else {
                        if (Sfv) {
                            throw Fatal_Error("Ergänzen_Prüfen: Sfv");
                        }
                    }
                    if (WKZ == 60651) {
                        if (Fernverkehr) {
                            FernVKZähler[Sparte][1] = FernVKZähler[Sparte][1] + Anzahl_Fzg[i];
                        } else {
                            FernVKZähler[Sparte][0] = FernVKZähler[Sparte][0] + Anzahl_Fzg[i];
                        }
                    } else {
                        if (Fernverkehr) {
                            throw Fatal_Error("Ergänzen_Prüfen: Fernverkehr");
                        }
                    }
                    if (g == 600 && Art.equals("Mittel")) {
                        Neuwertzähler[Sparte] = Neuwertzähler[Sparte] + Neuwert * Anzahl_Fzg[i];
                        NeuwertAnzzähler[Sparte] = NeuwertAnzzähler[Sparte] + Anzahl_Fzg[i];
                    }
                }
            }

            if (!((j == 1 && RisSegg == 11) || (j == 2 && RisSegg == 15) || (j == 3 && RisSegg == 20)
                    || (j == 4 && RisSegg == 30) || (j == 5 && RisSegg == 40) || (j == 6 && RisSegg == 45)
                    || (j == 7 && RisSegg == 50) || (j == 8 && RisSegg == 60) || (j == 9 && RisSegg == 77))) {
                throw Fatal_Error("Ergänzen_Prüfen: RisSegg");
            }

            for (int Sparte = 1; Sparte <= 3; Sparte++) {
                if ((KH == 1 && Sparte == 1) || (KV == 1 && Sparte == 2) || (KV + KT == 1 && Sparte == 3)) {
                    if (Sparte == 1) {
                        Hilfe_num = CLng(sbkh);
                    } else if (Sparte == 2) {
                        Hilfe_num = CLng(sbkv);
                    } else {
                        Hilfe_num = CLng(sbkt);
                    }
                    SBZählerAnz[j][Sparte] = SBZählerAnz[j][Sparte] + Anzahl_Fzg[i];
                    SBZähler[j][Sparte] = SBZähler[j][Sparte] + Anzahl_Fzg[i] * Hilfe_num;
                }
            }

            VSV_Btg[i] = 0;
            if (Classic) {
                if (g == 112) {
                    VSV_Btg[i] = Schutzbrief_Pkw;
                } else if (g == 200) {
                    VSV_Btg[i] = Schutzbrief_Lfw;
                } else {
                    throw Fatal_Error("Ergänzen_Prüfen: Schutzbrief");
                }
                VSV_Btg[i] = Round(VSV_Btg[i] * (1 - AFR), 0);
            }

            if (i == erste_Zeile_Flotte) {
                Prüf_Rahm = true;
            } else {
                Prüf_Rahm = Rahmenpolice_prüfen(Prüf_Rahm, g, WKZGruppe[i - 1], i);
            }
        }

        private void faktorenSparte(int i, int s, int Sparte) {
            long g = WKZGruppe[i];
            Modul[1][1][Sparte] = 0;
            Modul[1][2][Sparte] = 0;
            Modul[2][1][Sparte] = 0;
            Modul[2][2][Sparte] = 0;

            holfaktor(Sparte, "wkz", WKZ, "");
            Vor_Faktoren[s][i] = Vor_Faktoren[s][i] * Faktor[3];
            if (s == 2 && g == 150) {
                Modul[1][2][Sparte] = Faktor[3];
            }

            if (Art.equals("Mittel")) {
                if (g == 112 || g == 150) {
                    if (g == 112) {
                        holfaktor(Sparte, "kW", KW, "");
                        Modul[1][1][Sparte] = Faktor[3];
                    } else {
                        Faktor[3] = 1;
                    }
                } else if (g == 600) {
                    if (Sparte == 1) {
                        holfaktor(Sparte, "Staerke", Staerke_KH, "");
                    } else {
                        holfaktor(Sparte, "Staerke", Staerke_KV, "");
                    }
                } else {
                    holfaktor(Sparte, "Staerke", Staerke, "");
                }
                Vor_Faktoren[s][i] = Vor_Faktoren[s][i] * Faktor[3];

                if (g == 112) {
                    if (Sparte == 1) {
                        Staerke = 112000 + typklKH;
                    }
                    if (Sparte == 2) {
                        Staerke = 112000 + typklKV;
                    }
                    if (Sparte == 3) {
                        Staerke = 112000 + typklKT;
                    }
                    holfaktor(Sparte, "Staerke", Staerke, "");
                    Modul[2][1][Sparte] = Faktor[3];
                } else if (g == 150) {
                    if (s == 2) {
                        if (Sparte == 2) {
                            Staerke = 150000 + typklKV;
                        }
                        if (Sparte == 3) {
                            Staerke = 150000 + typklKT;
                        }
                        holfaktor(Sparte, "Staerke", Staerke, "");
                        Modul[2][2][Sparte] = Modul[1][2][Sparte] * Faktor[3];
                    }
                }

                if (g == 600 && s == 2) {
                    holfaktor(Sparte, "neuwert", NeuwertGrenze, "");
                    Vor_Faktoren[s][i] = Vor_Faktoren[s][i] * Faktor[3];
                }
            } else if (Art.equals("Groß")) {
                holfaktor(Sparte, "Anpassung_GF", RisSegf, "");
                Vor_Faktoren[s][i] = Vor_Faktoren[s][i] * Faktor[3];
            }

            // SB-Komposition
            if (Sparte == 1) {
                holfaktor(Sparte, "sbkomp", 0, sbkomp_KH);
            } else {
                holfaktor(Sparte, "sbkomp", 0, sbkomp_Kasko);
            }
            Vor_Faktoren[s][i] = Vor_Faktoren[s][i] * Faktor[3];

            if (Art.equals("Mittel")) {
                for (int j = 1; j <= 2; j++) {
                    if (g == 112) {
                        Modul[j][1][Sparte] = Modul[j][1][Sparte] * Faktor[3];
                        Modul_kumuliert[j][1][Sparte] = Modul_kumuliert[j][1][Sparte]
                                + Modul[j][1][Sparte] * Anzahl_Fzg[i];
                    } else if (g == 150) {
                        Modul[j][2][Sparte] = Modul[j][2][Sparte] * Faktor[3];
                        Modul_kumuliert[j][2][Sparte] = Modul_kumuliert[j][2][Sparte]
                                + Modul[j][2][Sparte] * Anzahl_Fzg[i];
                    } else {
                        if (Modul[j][1][Sparte] != 0 || Modul[j][2][Sparte] != 0) {
                            throw Fatal_Error("Ergänzen_Prüfen: Modul");
                        }
                    }
                }
            }

            holfaktor(Sparte, "sfv", Gruppe_Sfv, "");
            Vor_Faktoren[s][i] = Vor_Faktoren[s][i] * Faktor[3];

            if (Sparte == 1 && GefGut) {
                holfaktor(1, "gefgut", 1, "");
                Vor_Faktoren[s][i] = Vor_Faktoren[s][i] * Faktor[3];
            }

            if (WKZ == 60651) {
                if (Fernverkehr) {
                    holfaktor(Sparte, "LinFernVK", 65101, "");
                } else {
                    holfaktor(Sparte, "LinFernVK", 65100, "");
                }
                Vor_Faktoren[s][i] = Vor_Faktoren[s][i] * Faktor[3];
            }

            if (Sparte == 1) {
                Vor_Faktoren[s][i] = Vor_Faktoren[s][i] * Faktor_deckkh[3];
            }
            Vor_Faktoren[s][i] = Vor_Faktoren[s][i] * Faktor_Branche[Sparte][3];

            if (g == 112) {
                Ris = 1;
            } else if (g == 150) {
                Ris = 2;
            } else if (g == 200) {
                Ris = 3;
            } else if (g == 300) {
                Ris = 4;
            } else if (g == 400) {
                Ris = 5;
            } else if (g == 451) {
                Ris = 6;
            } else {
                Ris = 0;
                if (g != 500 && g != 600 && g != 700) {
                    throw Fatal_Error("Ergänzen_Prüfen: Ris");
                }
            }
            if (Ris > 0) {
                Vor_Faktoren[s][i] = Vor_Faktoren[s][i] * Faktor_Geo_Regio_Mix[(int) Ris][Sparte][1];
            }

            Nach_Faktoren[s][i] = Nach_Faktoren[s][i] * Faktor_LSV[Sparte][3];
            Nach_Faktoren[s][i] = Nach_Faktoren[s][i] * Faktor_PenZeitr[Sparte][3];
            if (Sparte == 1 && FS) {
                holfaktor(Sparte, "fschutz", 1, "");
                Nach_Faktoren[s][i] = Nach_Faktoren[s][i] * Faktor[3];
            }
            if (Sparte == 2 && GAP) {
                holfaktor(Sparte, "gap", 1, "");
                Nach_Faktoren[s][i] = Nach_Faktoren[s][i] * Faktor[3];
            }
            Nach_Faktoren[s][i] = Nach_Faktoren[s][i] * (1 - Paket);
            if (WKZ == 14000 && schv_Dauer == 0) {
                Nach_Faktoren[s][i] = Nach_Faktoren[s][i] * (1 + MietPkwNeugr);
            }
            if (g == 500) {
                Ris_Nr = 7;
            } else if (g == 600) {
                Ris_Nr = 8;
            } else if (g == 700) {
                Ris_Nr = 9;
            } else {
                Ris_Nr = Ris;
            }
            Nach_Faktoren[s][i] = Nach_Faktoren[s][i] * (1 - Migra_Nachlass[s][(int) Ris_Nr]);
            Nach_Faktoren[s][i] = Nach_Faktoren[s][i] * (1 - AFR);
            Nach_Faktoren[s][i] = Nach_Faktoren[s][i] * (1 - NLFzg[i]);
        }

        // ------------------------------------------------------------------------------------------------
        // Nach der Fahrzeugschleife (Original 3852-4059)
        // ------------------------------------------------------------------------------------------------

        private void anzahlKhVertraege() {
            KHVerträge = 0;
            for (int i = 1; i <= 9; i++) {
                KHVerträge = KHVerträge + schv_Tableau[i][1];
            }
            if (((KHVerträge < 10 && !Zweck_Migration) || KHVerträge < 8) || (Art.equals("Mittel") && KHVerträge > 25)
                    || (Art.equals("Groß") && KHVerträge <= 25)) {
                Alles_OK = false;
                if ((KHVerträge < 10 && !Zweck_Migration) || KHVerträge < 8) {
                    if (Zweck_Migration) {
                        TextFragment = "8 KH-Verträge benötigt, um das Migrationstool benutzen zu können. ";
                    } else {
                        TextFragment = "10 KH-Verträge benötigt, um das Flotten-Kriterium zu erreichen. ";
                    }
                    MsgBox("Die bisher eingegebene Flotte beinhaltet " + Vba.str(KHVerträge)
                            + " KH-Verträge. Es werden aber mindestens " + TextFragment
                            + "Bitte gib weitere Fahrzeuge ein!", vbOKOnly + vbCritical, "Flottenrechner-Navigator");
                } else if (Art.equals("Mittel")) {
                    MsgBox("Die bisher eingegebene Flotte beinhaltet " + Vba.str(KHVerträge) + " KH-Verträge. "
                            + "Dies passt nicht zu deiner Angabe, dass es sich um eine Mittelflotte handeln würde. "
                            + "Du wirst zu den Eingaben für die Gesamt-Flotte weitergeleitet, um Ihre Angabe zur "
                            + "Flottengröße zu korrigieren!", vbOKOnly + vbCritical, "Flottenrechner-Navigator");
                    farbe("Gesamt-Flotte", 9, 2, Farbe.WIDERSPRUCH);
                } else if (Art.equals("Groß")) {
                    MsgBox("Die bisher eingegebene Flotte beinhaltet " + Vba.str(KHVerträge) + " KH-Verträge. "
                            + "Dies passt nicht zu deiner Angabe, dass es sich um eine Großflotte handeln würde.  "
                            + "Bitte gib weitere Fahrzeuge ein oder korrigiere deine Angabe zur Flotten-Größe.",
                            vbOKOnly + vbCritical, "Flottenrechner-Navigator");
                }
                throw new SubEnde(Ausgang.ANZAHL_KH_VERTRAEGE);
            }
        }

        private void tableauUndPlausibilitaet() {
            if (!Prüf_Rahm && !gleichText(Range("VolumenKontrolle", "B99"), "ja")) {
                int antwort = Frage(Antwortgeber.Rueckfrage.RAHMENPOLICE_EINGABEN_AENDERN,
                        "Die violett eingefärbten Zellen passen nicht in dieselbe Rahmenpolice wie die Zeile darüber. "
                                + "Möchtest du deine Eingaben nochmal ändern? Dann klicke auf 'Ja'. "
                                + "Bei 'Nein' verzichtet der Flottenrechner auf die Erstellung eines "
                                + "Rahmenpolicen-konformen Outputblatts für den Kunden.", "Flottenrechner-Navigator");
                if (antwort == vbYes) {
                    throw new SubEnde(Ausgang.RAHMENPOLICE_AENDERN);
                }
            }
            Volumen_Faktor = CDbl(Range("Rechen-Tableau", Zelle_VolFaktor));

            for (int i = 1; i <= 9; i++) {
                for (int j = 1; j <= 3; j++) {
                    int z = Tableau_oben_links_Zeile + i - 1;
                    int sp = Tableau_oben_links_Spalte + j - 1;
                    if (Konstanz && schv_Dauer > 0) {
                        if (schv_Tableau[i][j] == 0) {
                            mappe.leere("Tableau", z, sp);
                        } else {
                            setze("Tableau", z, sp, Round(schv_Tableau[i][j] * Volumen_Faktor / schv_Dauer, 4));
                        }
                    } else if (schv_Dauer > 0) {
                        setze("Tableau", z, sp, Round(D("Tableau", z, sp), 4));
                    } else if (schv_Dauer == 0) {
                        mappe.leere("Tableau", z, sp);
                    } else {
                        throw Fatal_Error("Ergänzen_Prüfen: Tableau");
                    }
                }
            }
            Activate("Flotte");

            if (WLfw_Zähler + Werk_Zähler > 0 && Branche == 1
                    && gleichText(Range("VolumenKontrolle", "B100"), "ja")
                    && gleichZahl(Range("VolumenKontrolle", "B101"), 0)) {
                TextBaustein = "Kurierdienst";
                TextBaustein2 = Underwriter ? ""
                        : "(Bei 'nein' werden Sie zur Flotten-Eingabe zurücknavigiert und können Korrekturen vornehmen.)";
                int a = Frage(Antwortgeber.Rueckfrage.PLAUSIBILITAET_BRANCHE,
                        "Auffälligkeit: Es gibt in dieser Flotte Fahrzeuge im Werksverkehr, obwohl die Flotte zur "
                                + "Branche " + TextBaustein + " gehört. Das könnte inplausibel sein. Bist du sicher, "
                                + "dass deine Angaben korrekt sind? " + TextBaustein2, "Flottenrechner-Navigator");
                if (a == vbNo) {
                    throw new SubEnde(Ausgang.PLAUSIBILITAET_VERNEINT);
                }
            }

            if (!gleichText(Range("VolumenKontrolle", "B99"), "ja")
                    || !gleichZahl(Range("VolumenKontrolle", "B101"), 0)) {
                if (GLfw_Zähler + Güter_Zähler > 0 && (Branche == 3 || Branche == 6)) {
                    TextBaustein = Branche == 3 ? "Handwerk" : "Agrar";
                    TextBaustein2 = Underwriter ? ""
                            : "(Bei 'Nein' werden Sie zur Flotten-Eingabe zurücknavigiert und können Korrekturen "
                                    + "vornehmen.)";
                    int a = Frage(Antwortgeber.Rueckfrage.PLAUSIBILITAET_BRANCHE,
                            "Auffälligkeit: Es gibt in dieser Flotte Fahrzeuge im Güterverkehr, obwohl die Flotte "
                                    + "zur Branche " + TextBaustein + " gehört. Das könnte inplausibel sein. Bist du "
                                    + "sicher, dass deine Angaben korrekt sind? " + TextBaustein2,
                            "Flottenrechner-Navigator");
                    if (a == vbNo) {
                        throw new SubEnde(Ausgang.PLAUSIBILITAET_VERNEINT);
                    }
                } else if (WLfw_Zähler > 0 && (Branche == 4 || Güter_Zähler > Werk_Zähler)) {
                    TextBaustein = Branche == 4 ? "die Flotte zur Branche Transportgewerbe gehört."
                            : "in anderen Segmenten relativ viele Güterfahrzeuge vorkommen.";
                    TextBaustein2 = Underwriter ? ""
                            : "(Bei 'Nein' werden Sie zur Flotten-Eingabe zurücknavigiert und durch "
                                    + "entsprechende Färbung unterstützt, um ggf. bestimmte Werk- [WKZ 251] zu "
                                    + "Güter-Lieferwagen [WKZ 261] umzudeklarieren.)";
                    int a = Frage(Antwortgeber.Rueckfrage.PLAUSIBILITAET_BRANCHE,
                            "In der Flotte befinden sich Werk-Lieferwagen (WKZ 251), obgleich " + TextBaustein
                                    + " Bist du sicher, dass diese Lieferwagen nicht im Güterverkehr eingesetzt "
                                    + "werden? " + TextBaustein2, "Flottenrechner-Navigator");
                    if (a == vbNo) {
                        for (int i = erste_Zeile_Flotte; i <= letzte_Zeile; i++) {
                            if (gleichZahl(Cells(i, Spalte_WKZ), 251) && !mappe.hatInhalt("Flotte", i, Spalte_Sfv)) {
                                farbe(i, Spalte_WKZ, Farbe.GGF_EINGEBEN);
                            }
                        }
                        throw new SubEnde(Ausgang.PLAUSIBILITAET_VERNEINT);
                    }
                }
            }
        }

        // ------------------------------------------------------------------------------------------------
        // SB-Durchschnitte, Typklassenmodul, Groesse (Original 4062-4185)
        // ------------------------------------------------------------------------------------------------

        private void sbUndGroesse() {
            for (int Sparte = 1; Sparte <= 3; Sparte++) {
                SBZählerGes[Sparte] = 0;
                SBZählerGesAnz[Sparte] = 0;
            }
            for (int j = 1; j <= 9; j++) {
                for (int Sparte = 1; Sparte <= 3; Sparte++) {
                    if (!SBKonstanz) {
                        SBZähler[j][Sparte] = Sparte == 1 ? DSBKH : Sparte == 2 ? DSBKV : DSBKT;
                    } else if (SBZählerAnz[j][Sparte] == 0) {
                        SBZähler[j][Sparte] = Sparte == 1 ? 0 : Sparte == 2 ? 500 : 150;
                    } else {
                        SBZählerGes[Sparte] = SBZählerGes[Sparte] + SBZähler[j][Sparte];
                        SBZählerGesAnz[Sparte] = SBZählerGesAnz[Sparte] + SBZählerAnz[j][Sparte];
                        SBZähler[j][Sparte] = SBZähler[j][Sparte] / SBZählerAnz[j][Sparte];
                    }
                    SBZähler[j][Sparte] = SB_Rundung(SBZähler[j][Sparte]);
                }
                SBZähler[j][3] = Math.min(SBZähler[j][2], SBZähler[j][3]);
                if (SBZähler[j][2] >= 5000) {
                    SBZähler[j][3] = Math.max(SBZähler[j][3], 500);
                }
                if (SBZähler[j][2] >= 10000) {
                    SBZähler[j][3] = Math.max(SBZähler[j][3], 1000);
                }
            }
            if (SBKonstanz) {
                DSBKH = SB_Rundung(SBZählerGes[1] / SBZählerGesAnz[1]);
                DSBKV = SBZählerGesAnz[2] > 0 ? SB_Rundung(SBZählerGes[2] / SBZählerGesAnz[2]) : 500;
                DSBKT = SBZählerGesAnz[3] > 0 ? SB_Rundung(SBZählerGes[3] / SBZählerGesAnz[3]) : 150;
            }

            for (int j = 1; j <= 2; j++) {
                for (int Sparte = 1; Sparte <= 3; Sparte++) {
                    if (schv_Tableau[j][Sparte] > 0 && Art.equals("Mittel") && (j != 2 || Sparte != 1)) {
                        faktor_Typklassenmodul[j][Sparte] = Modul_kumuliert[2][j][Sparte] / Modul_kumuliert[1][j][Sparte];
                    } else {
                        faktor_Typklassenmodul[j][Sparte] = 1;
                    }
                }
            }

            for (int s = 1; s <= 2; s++) {
                Größe = 0;
                if (s == 1) {
                    for (int j = 1; j <= 9; j++) {
                        Größe = Größe + schv_Tableau[j][1];
                    }
                    if (Größe != KHVerträge) {
                        throw Fatal_Error("Ergänzen_Prüfen: Größe");
                    }
                } else {
                    if (schv_Dauer > 0) {
                        Größe = CLng(CDbl(Range("Rechen-Tableau", Zelle_KHje)) / schv_Dauer);
                    } else {
                        Größe = 1;
                    }
                }
                if (Größe < 14.5) {
                    Größe = 1;
                } else if (Größe < 19.5) {
                    Größe = 2;
                } else if (Größe < 25.5) {
                    Größe = 3;
                } else if (Größe < 52.5) {
                    Größe = 4;
                } else if (Größe < 177.5) {
                    Größe = 5;
                } else {
                    Größe = 6;
                }
                for (int Sparte = 1; Sparte <= 3; Sparte++) {
                    holfaktor(Sparte, "Groesse", Größe, "");
                    for (int j = 1; j <= 3; j++) {
                        Faktor_Größe[Sparte][s][j] = Faktor[j];
                    }
                }
            }
        }

        // ------------------------------------------------------------------------------------------------
        // Faktoren ins Rechen-Tableau (Original 4189-4378)
        // ------------------------------------------------------------------------------------------------

        private void rechentableau() {
            final String rt = "Rechen-Tableau";
            final int sp = Spalte_ÜbMerkmal;
            erledigt = 0;
            for (int i = 1; i <= letzte_Zeile_VBA_Fuellung; i++) {
                String merkmal = T(rt, i, sp);
                if (merkmal.equals("Branche")) {
                    erledigt = erledigt + 1;
                    for (int s = 1; s <= 3; s++) {
                        setze(rt, i, sp + 1 + s, Faktor_Branche[s][1]);
                        setze(rt, i, sp + 4 + s, Faktor_Branche[s][2]);
                    }
                } else if (merkmal.equals("Größe")) {
                    erledigt = erledigt + 1;
                    for (int s = 1; s <= 3; s++) {
                        setze(rt, i, sp + 1 + s, Faktor_Größe[s][1][1]);
                        setze(rt, i, sp + 4 + s, Faktor_Größe[s][1][2]);
                    }
                } else if (merkmal.equals("PLZ")) {
                    Ris = L(rt, i, sp + 1);
                    erledigt = erledigt + 1;
                    for (int s = 1; s <= 3; s++) {
                        setze(rt, i, sp + 1 + s, Faktor_Geo_Regio_Mix[(int) Ris][s][2]);
                        setze(rt, i, sp + 4 + s, Faktor_Geo_Regio_Mix[(int) Ris][s][3]);
                    }
                } else if (merkmal.equals("LinFernVK")) {
                    erledigt = erledigt + 1;
                    for (int Sparte = 1; Sparte <= 3; Sparte++) {
                        holfaktor(Sparte, "LinFernVK", 65100, "");
                        double Hilfe_FernVK = Faktor[1];
                        double Hilfe_FernVK2 = Faktor[2];
                        if (FernVKZähler[Sparte][1] > 0) {
                            holfaktor(Sparte, "LinFernVK", 65101, "");
                            Hilfe_FernVK = (FernVKZähler[Sparte][1] * Faktor[1] + FernVKZähler[Sparte][0] * Hilfe_FernVK)
                                    / (FernVKZähler[Sparte][1] + FernVKZähler[Sparte][0]);
                            Hilfe_FernVK2 = (FernVKZähler[Sparte][1] * Faktor[2]
                                    + FernVKZähler[Sparte][0] * Hilfe_FernVK2)
                                    / (FernVKZähler[Sparte][1] + FernVKZähler[Sparte][0]);
                        }
                        setze(rt, i, sp + 1 + Sparte, Hilfe_FernVK);
                        setze(rt, i, sp + 4 + Sparte, Hilfe_FernVK2);
                    }
                } else if (merkmal.equals("Neuwert")) {
                    erledigt = erledigt + 1;
                    for (int Sparte = 2; Sparte <= 3; Sparte++) {
                        double Neuwertdurchschnitt;
                        if (Art.equals("Mittel") && NeuwertAnzzähler[Sparte] > 0) {
                            Neuwertdurchschnitt = (double) Neuwertzähler[Sparte] / NeuwertAnzzähler[Sparte];
                        } else {
                            Neuwertdurchschnitt = 0;
                        }
                        long Neuwertschnitt = CLng((Int(Neuwertdurchschnitt / 25000) + 1) * 25 - 1);
                        if (Neuwertschnitt == 24) {
                            Neuwertschnitt = 49;
                        } else if (Neuwertschnitt == 124) {
                            Neuwertschnitt = 149;
                        } else if (Neuwertschnitt == 249) {
                            Neuwertschnitt = 299;
                        } else if (Neuwertschnitt == 274) {
                            Neuwertschnitt = 299;
                        } else if (Neuwertschnitt >= 324) {
                            Neuwertschnitt = 999;
                        }
                        Neuwertschnitt = 60000 + Neuwertschnitt;
                        holfaktor(Sparte, "neuwert", Neuwertschnitt, "");
                        setze(rt, i, sp + 1 + Sparte, Faktor[1]);
                        setze(rt, i, sp + 4 + Sparte, Faktor[2]);
                    }
                } else if (merkmal.equals("sb") || merkmal.equals("sfv")) {
                    Hilfe_num = L(rt, i, sp + 1);
                    int j = 0;
                    Hilfe_num2 = Hilfe_num * 10;
                    Hilfe_num3 = Hilfe_num2;
                    if (Hilfe_num == 11) {
                        j = 1;
                        Hilfe_num2 = 112;
                        Hilfe_num3 = 112;
                    } else if (Hilfe_num == 15) {
                        j = 2;
                    } else if (Hilfe_num == 20) {
                        j = 3;
                    } else if (Hilfe_num == 30) {
                        j = 4;
                    } else if (Hilfe_num == 31) {
                        j = 4;
                        Hilfe_num2 = 300;
                        Hilfe_num3 = 301;
                    } else if (Hilfe_num == 32) {
                        j = 4;
                        Hilfe_num2 = 300;
                        Hilfe_num3 = 302;
                    } else if (Hilfe_num == 40) {
                        j = 5;
                    } else if (Hilfe_num == 41) {
                        j = 5;
                        Hilfe_num2 = 400;
                        Hilfe_num3 = 401;
                    } else if (Hilfe_num == 42) {
                        j = 5;
                        Hilfe_num2 = 400;
                        Hilfe_num3 = 402;
                    } else if (Hilfe_num == 45) {
                        j = 6;
                        Hilfe_num2 = 451;
                        Hilfe_num3 = 451;
                    } else if (Hilfe_num == 50) {
                        j = 7;
                    } else if (Hilfe_num == 51) {
                        j = 7;
                        Hilfe_num2 = 500;
                        Hilfe_num3 = 501;
                    } else if (Hilfe_num == 52) {
                        j = 7;
                        Hilfe_num2 = 500;
                        Hilfe_num3 = 502;
                    } else if (Hilfe_num == 60) {
                        j = 8;
                    } else if (Hilfe_num == 77) {
                        j = 9;
                        Hilfe_num2 = 700;
                        Hilfe_num3 = 700;
                    }
                    if (j == 0) {
                        throw Fatal_Error("Ergänzen_Prüfen: Rechen-Tableau sb/sfv");
                    }
                    if (merkmal.equals("sb")) {
                        erledigt = erledigt + 1;
                        for (int Sparte = 1; Sparte <= 3; Sparte++) {
                            if (Sparte == 2) {
                                sbkomp = Vba.formatNullen(Hilfe_num3, 3) + "," + Vba.formatNullen(SBZähler[j][2], 5)
                                        + "," + Vba.formatNullen(SBZähler[j][3], 5);
                            } else if (Sparte == 3) {
                                sbkomp = Vba.formatNullen(Hilfe_num3, 3) + ",00000,"
                                        + Vba.formatNullen(SBZähler[j][Sparte], 5);
                            } else {
                                sbkomp = Vba.formatNullen(Hilfe_num2, 3) + ",00000,"
                                        + Vba.formatNullen(SBZähler[j][Sparte], 5);
                            }
                            holfaktor(Sparte, "sbkomp", 0, sbkomp);
                            setze(rt, i, sp + 1 + Sparte, Faktor[1]);
                            setze(rt, i, sp + 4 + Sparte, Faktor[2]);
                            setze(rt, i, sp + 7 + Sparte, Faktor_P_Gross);
                            setze(rt, i, sp + 10 + Sparte, Faktor_SD_Exzess);
                        }
                    } else {
                        erledigt = erledigt + 1;
                        for (int Sparte = 1; Sparte <= 3; Sparte++) {
                            if (schv_Tableau[j][Sparte] < SfvZähler[j][Sparte][0] + SfvZähler[j][Sparte][1]) {
                                throw Fatal_Error("Ergänzen_Prüfen: SfvZähler");
                            }
                            holfaktor(Sparte, "sfv", 0, "");
                            Hilfe_Double = Faktor[1];
                            Hilfe_Double2 = Faktor[2];
                            if (SfvZähler[j][Sparte][1] > 0) {
                                holfaktor(Sparte, "sfv", Hilfe_num, "");
                                Hilfe_Double = (SfvZähler[j][Sparte][1] * Faktor[1]
                                        + SfvZähler[j][Sparte][0] * Hilfe_Double)
                                        / (SfvZähler[j][Sparte][1] + SfvZähler[j][Sparte][0]);
                                Hilfe_Double2 = (SfvZähler[j][Sparte][1] * Faktor[2]
                                        + SfvZähler[j][Sparte][0] * Hilfe_Double2)
                                        / (SfvZähler[j][Sparte][1] + SfvZähler[j][Sparte][0]);
                            }
                            setze(rt, i, sp + 1 + Sparte, Hilfe_Double);
                            setze(rt, i, sp + 4 + Sparte, Hilfe_Double2);
                        }
                    }
                }
            }
            if (erledigt != 31) {
                throw Fatal_Error("Ergänzen_Prüfen: erledigt = " + erledigt);
            }
            if (schv_Dauer > 0) {
                if (!gleichText(Range("Kupierung", PlausiCheck1), "ja")) {
                    throw Fatal_Error("Ergänzen_Prüfen: Plausi-Check Kupierung");
                }
            }
        }

        // ------------------------------------------------------------------------------------------------
        // Beitraege je Fahrzeug (Original 4402-4564)
        // ------------------------------------------------------------------------------------------------

        private void beitraege() {
            for (int Sparte = 1; Sparte <= 3; Sparte++) {
                int Spalte = Sparte == 1 ? Spalte_SB_Quotient_KH : Sparte == 2 ? Spalte_SB_Quotient_KV
                        : Spalte_SB_Quotient_KT;
                Cred_Faktor[Sparte] = D("Rechen-Tableau", Zeile_Cred_Faktor, Spalte);
                if (Cred_Faktor[Sparte] <= 0) {
                    throw Fatal_Error("Ergänzen_Prüfen: Cred_Faktor");
                }
            }
            btgo3 = 0;
            btgevwf = 0;
            BeitragGesamt_KH = 0;
            BeitragGesamt_Kasko = 0;
            BeitragGesamt_VSV = 0;
            BeitragGesamt_Gesamt = 0;
            BeitragGesamt_Saison = 0;
            for (int i = erste_Zeile_Flotte; i <= letzte_Zeile; i++) {
                for (int s = 1; s <= 2; s++) {
                    KH = 0;
                    KV = 0;
                    KT = 0;
                    int Sparte = 0;
                    if (s == 1 && !gleichText(Cells(i, Spalte_SBKH), "")) {
                        KH = 1;
                        Sparte = 1;
                    } else if (s == 2) {
                        if (!gleichText(Cells(i, Spalte_SBKV), "")) {
                            KV = 1;
                            Sparte = 2;
                        } else if (!gleichText(Cells(i, Spalte_SBKT), "")) {
                            KT = 1;
                            Sparte = 3;
                        }
                    }
                    if (Sparte >= 1) {
                        Vor_Faktoren[s][i] = Vor_Faktoren[s][i] * Faktor_Größe[Sparte][1][3];
                        if (Art.equals("Mittel")) {
                            if (WKZGruppe[i] == 112) {
                                Vor_Faktoren[s][i] = Vor_Faktoren[s][i] * faktor_Typklassenmodul[1][Sparte];
                            } else if (WKZGruppe[i] == 150) {
                                Vor_Faktoren[s][i] = Vor_Faktoren[s][i] * faktor_Typklassenmodul[2][Sparte];
                            }
                        }
                        Vor_Faktoren[s][i] = Vor_Faktoren[s][i] * Cred_Faktor[Sparte];
                        if (!(Vor_Faktoren[s][i] > 0 && Nach_Faktoren[s][i] > 0)) {
                            throw Fatal_Error("Ergänzen_Prüfen: Faktoren <= 0");
                        }
                        if (Sparte == 1) {
                            Beitrag = GrundbeitragKH;
                            Summand = SummandKH;
                            Mindest = WKZGruppe[i] == 500 ? Mindest_Anh_KH : Mindest_Son_KH;
                        } else if (Sparte == 2) {
                            Beitrag = GrundbeitragKV;
                            Summand = SummandKV;
                            Mindest = WKZGruppe[i] == 500 ? Mindest_Anh_KV : Mindest_Son_KV;
                        } else {
                            Beitrag = GrundbeitragKT;
                            Summand = SummandKT;
                            Mindest = WKZGruppe[i] == 500 ? Mindest_Anh_KT : Mindest_Son_KT;
                        }
                        // Tarifformel (TAR-01)
                        Beitrag = Math.max(Beitrag * Vor_Faktoren[s][i] + Summand, Mindest) * Nach_Faktoren[s][i];
                        Beitrag = Round(Beitrag, 0);

                        btgevwf = btgevwf + Anzahl_Fzg[i] * Beitrag;
                        btgo3 = btgo3 + Anzahl_Fzg[i] * Beitrag / (1 - NLFzg[i]);
                        if (s == 1) {
                            BeitragGesamt_KH = BeitragGesamt_KH + Anzahl_Fzg[i] * Beitrag;
                            setze(i, Spalte_JBBKH, Beitrag);
                        } else {
                            BeitragGesamt_Kasko = BeitragGesamt_Kasko + Anzahl_Fzg[i] * Beitrag;
                            setze(i, Spalte_JBBKasko, Beitrag);
                        }
                        BeitragGesamt_Gesamt = BeitragGesamt_Gesamt + Anzahl_Fzg[i] * Beitrag;
                    }
                }
                if (VSV_Btg[i] > 0) {
                    BeitragGesamt_VSV = BeitragGesamt_VSV + Anzahl_Fzg[i] * VSV_Btg[i];
                    BeitragGesamt_Gesamt = BeitragGesamt_Gesamt + Anzahl_Fzg[i] * VSV_Btg[i];
                    setze(i, Spalte_JBBBrief, VSV_Btg[i]);
                }
                setze(i, Spalte_JBBGesamt, D(i, Spalte_JBBKH) + D(i, Spalte_JBBKasko) + VSV_Btg[i]);

                if (gleichText(Cells(i, Spalte_SaisonKZ), "")) {
                    Saisonmonate[i] = 0;
                } else {
                    Saisonmonate[i] = D(i, Spalte_SaisonKZ);
                }
                if (Saisonmonate[i] > 0) {
                    setze(i, Spalte_SaisonBTG, Round((D(i, Spalte_JBBKH) + D(i, Spalte_JBBKasko) + VSV_Btg[i])
                            * (Saisonmonate[i] / 12), 0));
                } else {
                    setze(i, Spalte_SaisonBTG, D(i, Spalte_JBBKH) + D(i, Spalte_JBBKasko) + VSV_Btg[i]);
                }
                BeitragGesamt_Saison = BeitragGesamt_Saison + Anzahl_Fzg[i] * D(i, Spalte_SaisonBTG);
            }

            // Istgroesse des Gesamtnachlasses (TAR: Nachlassgrenzen)
            Istgröße = 1 - (1 - Paket) * btgevwf / btgo3;
            if ((Istgröße > Maximal_Nachlass && !UWKBVersion && !AONuser)
                    || (Istgröße > Maximal_Nachlass_AON && !UWKBVersion)
                    || (Istgröße > Maximal_Nachlass_UWKB && !SupervisorVersion)
                    || Istgröße > Maximal_Nachlass_Supervisor) {
                Hilfe_string = "Der Gesamt-Nachlass auf KH + Kasko beträgt " + prozent(Istgröße)
                        + " und ist also höher als der zulässige Maximal-Nachlass von ";
                if (AONuser) {
                    Hilfe_string = Hilfe_string + prozent(Maximal_Nachlass_AON);
                    MsgBox(Hilfe_string + ". Bitte reduziere die Fahrzeug-spezifischen Nachlässe oder den "
                            + "Gesamt-Nachlass.", vbOKOnly + vbCritical, "Flottenrechner-Navigator");
                } else if (UWKBVersion) {
                    Hilfe_string = Hilfe_string
                            + prozent(SupervisorVersion ? Maximal_Nachlass_Supervisor : Maximal_Nachlass_UWKB);
                    MsgBox(Hilfe_string + ". Bitte reduziere die Fahrzeug-spezifischen Nachlässe oder den "
                            + "Gesamt-Nachlass.", vbOKOnly + vbCritical, "Flottenrechner-Navigator");
                } else {
                    MsgBox(Hilfe_string + prozent(Maximal_Nachlass) + ". Bitte reduziere den Nachlass.",
                            vbOKOnly + vbCritical, "Flottenrechner-Navigator");
                }
                throw new SubEnde(Ausgang.NACHLASS_ZU_HOCH);
            }
        }

        // ------------------------------------------------------------------------------------------------
        // Angebotstabelle (Original 4568-4955)
        // ------------------------------------------------------------------------------------------------

        private void angebote() {
            String blatt = "Angebote " + Art;
            Activate(blatt);
            letzte_Zeile_Angebote = endeNachUnten(blatt, erste_Zeile_Angebote, Spalte_Rissegg_Angebote);

            if (SBMehrheit) {
                for (int j = 1; j <= 3; j++) {
                    Ende = j == 2 ? 78 : 12;
                    for (int Position = 1; Position <= 4; Position++) {
                        Max_Stelle[Position] = 0;
                        Maximum = 0;
                        for (int i = 1; i <= Ende; i++) {
                            durchlassen = true;
                            if (SBCode[j][i] > Maximum) {
                                if (Position >= 2 && Max_Stelle[1] == i) {
                                    durchlassen = false;
                                }
                                if (Position >= 3 && Max_Stelle[2] == i) {
                                    durchlassen = false;
                                }
                                if (Position >= 4 && Max_Stelle[3] == i) {
                                    durchlassen = false;
                                }
                                if (durchlassen) {
                                    Max_Stelle[Position] = i;
                                    Maximum = SBCode[j][i];
                                }
                            }
                        }
                        if (Maximum < 1) {
                            SBStufe[j][2][Position] = -10000;
                            SBStufe[j][3][Position] = -10000;
                        } else {
                            SBStufe[j][2][Position] = RückKV_SBKasko(j, Max_Stelle[Position]);
                            SBStufe[j][3][Position] = RückKT_SBKasko(j, Max_Stelle[Position]);
                        }
                    }
                }
                if (SBStufe[1][3][1] > 0 && SBStufe[1][3][2] == 0) {
                    SBStufe[1][3][2] = SBStufe[1][3][1];
                    SBStufe[1][3][1] = 0;
                }
                for (int j = 2; j <= 3; j++) {
                    Anzahl_Angebot_SB = j == 2 ? 4 : 3;
                    for (int i = 1; i <= 3; i++) {
                        for (int Position = 1; Position <= Anzahl_Angebot_SB - 1; Position++) {
                            if (Math.abs(SBStufe[j][2][Position] + SBStufe[j][3][Position])
                                    > Math.abs(SBStufe[j][2][Position + 1] + SBStufe[j][3][Position + 1])) {
                                sbkv_save = SBStufe[j][2][Position];
                                sbkt_save = SBStufe[j][3][Position];
                                SBStufe[j][2][Position] = SBStufe[j][2][Position + 1];
                                SBStufe[j][3][Position] = SBStufe[j][3][Position + 1];
                                SBStufe[j][2][Position + 1] = sbkv_save;
                                SBStufe[j][3][Position + 1] = sbkt_save;
                            }
                        }
                    }
                }
                if (SBStufe[3][3][1] < 0) {
                    for (int j = 1; j <= 3; j++) {
                        if (SBStufe[2][3][j] >= 0) {
                            SBStufe[3][3][j] = SBStufe[2][3][j];
                        }
                        if (j == 2) {
                            if (SBStufe[3][3][j] == SBStufe[3][3][j - 1]) {
                                SBStufe[3][3][j] = -10000;
                            }
                        }
                        if (j == 3) {
                            if (SBStufe[3][3][j] == SBStufe[3][3][j - 1] || SBStufe[3][3][j] == SBStufe[3][3][j - 2]) {
                                SBStufe[3][3][j] = -10000;
                            }
                        }
                    }
                }
            }

            // Spaltenueberschriften (SB-Stufen)
            for (int j = 1; j <= 2; j++) {
                Hilfe_string = SBStufe[1][3][j] >= 0 ? Vba.str(SBStufe[1][3][j]) + " €" : "";
                setze(14, Startspalte_Angebote + j - 1, Hilfe_string);
                setze(14, Startspalte_Angebote + j + 1, Hilfe_string);
            }
            for (int j = 1; j <= 4; j++) {
                Hilfe_string = SBStufe[2][3][j] >= 0
                        ? Vba.str(SBStufe[2][2][j]) + " € / " + Vba.str(SBStufe[2][3][j]) + " €" : "";
                setze(14, Startspalte_Angebote + j + 3, Hilfe_string);
                setze(14, Startspalte_Angebote + j + 7, Hilfe_string);
            }
            for (int j = 1; j <= 3; j++) {
                Hilfe_string = SBStufe[3][3][j] >= 0 ? Vba.str(SBStufe[3][3][j]) + " €" : "";
                setze(14, Startspalte_Angebote + j + 11, Hilfe_string);
            }

            sbkomp_Rumpf_last[1] = "dummy";
            sbkomp_Rumpf_jetzt[1] = "dummy";
            sbkomp_Rumpf_last[2] = "dummy";
            sbkomp_Rumpf_jetzt[2] = "dummy";
            for (int Sparte = 1; Sparte <= 3; Sparte++) {
                for (int j = 1; j <= 4; j++) {
                    faktor_sbkomp_last[Sparte][j] = -123;
                }
            }
            holfaktor(1, "gefgut", 1, "");
            Faktor_Gefgut_Angebote = Faktor[3];
            holfaktor(1, "fschutz", 1, "");
            Faktor_fschutz_Angebote = Faktor[3];
            holfaktor(2, "gap", 1, "");
            Faktor_GAP_Angebote = Faktor[3];

            for (int i = erste_Zeile_Angebote; i <= letzte_Zeile_Angebote; i++) {
                angebotsZeile(i);
            }
        }

        private void angebotsZeile(int i) {
            RisSegg = L(i, Spalte_Rissegg_Angebote);
            double Wkz_Gruppe = D(i, Spalte_WkzGruppe_Angebote);
            SfvFSGAP = Wkz_Gruppe == 112 & gleichZahl(Cells(i, Spalte_Sfv_Angebote), 11);
            double Wkz_gruppe_Kasko;
            if (Wkz_Gruppe == 300 || Wkz_Gruppe == 400 || Wkz_Gruppe == 500) {
                Wkz_gruppe_Kasko = Wkz_Gruppe + (D(i, Spalte_Aufbau_Angebote) / 10);
            } else {
                Wkz_gruppe_Kasko = Wkz_Gruppe;
            }
            sbkomp_Rumpf_jetzt[1] = Trim(Wkz_Gruppe) + ",";
            sbkomp_Rumpf_jetzt[2] = Trim(Wkz_gruppe_Kasko) + ",";

            for (int j = 1; j <= 2; j++) {
                if (sbkomp_Rumpf_last[1].equals(sbkomp_Rumpf_jetzt[1])) {
                    faktor_sbkomp_Angebote[1][j] = faktor_sbkomp_last[1][j];
                } else {
                    if (SBStufe[1][3][j] >= 0) {
                        sbkomp = sbkomp_Rumpf_jetzt[1] + "00000," + Vba.formatNullen(SBStufe[1][3][j], 5);
                        holfaktor(1, "sbkomp", 0, sbkomp);
                        faktor_sbkomp_Angebote[1][j] = Faktor[3];
                        faktor_sbkomp_last[1][j] = faktor_sbkomp_Angebote[1][j];
                    }
                    if (j == 2) {
                        sbkomp_Rumpf_last[1] = sbkomp_Rumpf_jetzt[1];
                    }
                }
            }
            for (int j = 1; j <= 4; j++) {
                if (sbkomp_Rumpf_last[2].equals(sbkomp_Rumpf_jetzt[2])) {
                    faktor_sbkomp_Angebote[2][j] = faktor_sbkomp_last[2][j];
                } else {
                    if (SBStufe[2][3][j] >= 0) {
                        sbkomp = sbkomp_Rumpf_jetzt[2] + Vba.formatNullen(SBStufe[2][2][j], 5) + ","
                                + Vba.formatNullen(SBStufe[2][3][j], 5);
                        holfaktor(2, "sbkomp", 0, sbkomp);
                        faktor_sbkomp_Angebote[2][j] = Faktor[3];
                        faktor_sbkomp_last[2][j] = faktor_sbkomp_Angebote[2][j];
                    }
                }
            }
            for (int j = 1; j <= 3; j++) {
                if (sbkomp_Rumpf_last[2].equals(sbkomp_Rumpf_jetzt[2])) {
                    faktor_sbkomp_Angebote[3][j] = faktor_sbkomp_last[3][j];
                } else {
                    if (SBStufe[3][3][j] >= 0) {
                        sbkomp = sbkomp_Rumpf_jetzt[2] + "00000," + Vba.formatNullen(SBStufe[3][3][j], 5);
                        holfaktor(3, "sbkomp", 0, sbkomp);
                        faktor_sbkomp_Angebote[3][j] = Faktor[3];
                        faktor_sbkomp_last[3][j] = faktor_sbkomp_Angebote[3][j];
                    }
                    if (j == 3) {
                        sbkomp_Rumpf_last[2] = sbkomp_Rumpf_jetzt[2];
                    }
                }
            }

            for (int j = 1; j <= 15; j++) {
                leere(i, Startspalte_Angebote + j - 1);
                int Sparte = j <= 4 ? 1 : j <= 12 ? 2 : 3;
                if (Sparte == 1) {
                    if (j == 1 || j == 2) {
                        if (SBStufe[1][3][j] >= 0) {
                            Angebot[j] = GrundbeitragKH;
                            Angebot[j] = Angebot[j] * faktor_sbkomp_Angebote[1][j];
                        } else {
                            Angebot[j] = -1;
                        }
                    }
                    if (j == 3 || j == 4) {
                        if (SBStufe[1][3][j - 2] >= 0 && RisSegg != 15 && RisSegg != 60 && !SfvFSGAP) {
                            Angebot[j] = GrundbeitragKH;
                            Angebot[j] = Angebot[j] * faktor_sbkomp_Angebote[1][j - 2];
                            if (RisSegg != 11) {
                                Angebot[j] = Angebot[j] * Faktor_Gefgut_Angebote;
                            }
                        } else {
                            Angebot[j] = -1;
                        }
                    }
                } else if (Sparte == 2) {
                    if (j >= 5 && j <= 8) {
                        if (SBStufe[2][3][j - 4] >= 0 && (RisSegg >= 15 || SfvFSGAP)) {
                            Angebot[j] = GrundbeitragKV;
                            Angebot[j] = Angebot[j] * faktor_sbkomp_Angebote[2][j - 4];
                        } else {
                            Angebot[j] = -1;
                        }
                    }
                    if (j >= 9 && j <= 12) {
                        if (SBStufe[2][3][j - 8] >= 0 && RisSegg <= 60 && !SfvFSGAP) {
                            Angebot[j] = GrundbeitragKV;
                            Angebot[j] = Angebot[j] * faktor_sbkomp_Angebote[2][j - 8];
                        } else {
                            Angebot[j] = -1;
                        }
                    }
                } else {
                    if (SBStufe[3][3][j - 12] >= 0) {
                        Angebot[j] = GrundbeitragKT;
                        Angebot[j] = Angebot[j] * faktor_sbkomp_Angebote[3][j - 12];
                    } else {
                        Angebot[j] = -1;
                    }
                }
                if (Angebot[j] >= 0) {
                    if (RisSegg == 11) {
                        Ris = 1;
                    } else if (RisSegg == 14) {
                        throw Fatal_Error("Ergänzen_Prüfen: Angebote RisSegg 14");
                    } else if (RisSegg == 15) {
                        Ris = 2;
                    } else if (RisSegg == 20) {
                        Ris = 3;
                    } else if (RisSegg == 30) {
                        Ris = 4;
                    } else if (RisSegg == 40) {
                        Ris = 5;
                    } else if (RisSegg == 45) {
                        Ris = 6;
                    } else {
                        Ris = 0;
                    }
                    if (Ris > 0) {
                        Angebot[j] = Angebot[j] * Faktor_Geo_Regio_Mix[(int) Ris][Sparte][1];
                    }
                    if (Art.equals("Mittel") && (Ris == 1 || Ris == 2)) {
                        Angebot[j] = Angebot[j] * faktor_Typklassenmodul[(int) Ris][Sparte];
                    }
                    int off = (Sparte - 1) * Spalten_Sparte_Angebote;
                    Angebot[j] = Angebot[j] * D(i, Spalte_SBProduktKH_Angebote + off);
                    Angebot[j] = Angebot[j] * Faktor_Branche[Sparte][3];
                    Angebot[j] = Angebot[j] * Faktor_Größe[Sparte][1][3];
                    Angebot[j] = Angebot[j] * Cred_Faktor[Sparte];
                    if (Sparte == 1) {
                        Angebot[j] = Angebot[j] * Faktor_deckkh[3];
                    }
                    Angebot[j] = Angebot[j] + (Sparte == 1 ? SummandKH : Sparte == 2 ? SummandKV : SummandKT);
                    Angebot[j] = Math.max(Angebot[j], D(i, Spalte_MindestKH_Angebote + off));
                    Angebot[j] = Angebot[j] * Faktor_LSV[Sparte][3] * Faktor_PenZeitr[Sparte][3];
                    if (gleichZahl(Cells(i, Spalte_WKZ_Angebote), 14000) & schv_Dauer == 0) {
                        Angebot[j] = Angebot[j] * (1 + MietPkwNeugr);
                    }
                    if (Sparte == 1 && RisSegg == 11 && (j == 3 || j == 4)) {
                        Angebot[j] = Angebot[j] * Faktor_fschutz_Angebote;
                    } else if (Sparte == 1 && gleichZahl(Cells(i, Spalte_Neuwert_Angebote), 0.5)) {
                        Angebot[j] = Angebot[j] * Faktor_fschutz_Angebote;
                    } else if (Sparte == 2 && RisSegg >= 15 && RisSegg <= 60 && j >= 9 && j <= 12) {
                        Angebot[j] = Angebot[j] * Faktor_GAP_Angebote;
                    }
                    Angebot[j] = Angebot[j] * (1 - Paket);
                    Angebot[j] = Angebot[j] * (1 - Migra_Nachlass[Sparte][(int) Convt(RisSegg)]);
                    Angebot[j] = Angebot[j] * (1 - AFR);
                    Angebot[j] = Round(Angebot[j], 0);
                    if (mappe.hatInhalt(aktiv, i, Spalte_StaerkeKH_Angebote + off)) {
                        if (Angebot[j] <= 0) {
                            throw Fatal_Error("Ergänzen_Prüfen: Angebot <= 0");
                        }
                        setze(i, Startspalte_Angebote + j - 1, Angebot[j]);
                    }
                }
            }
        }

        // ------------------------------------------------------------------------------------------------
        // Abschluss: Stempel, Schutzbrief, Spezifikationen, Summen, Nettoisiert (Original 4968-5300)
        // ------------------------------------------------------------------------------------------------

        private void abschluss() {
            Activate("Flotte");
            Stempel = Version + " " + Flottenname + " " + UserID + " ";
            Stempel = Stempel + (GB ? "a " : "z ");
            Hilfe_num = (long) Int(Round((1 - Paket) * 1000, 0));
            if (Hilfe_num < 1000) {
                Hilfe_num = Hilfe_num + 4000;
            }
            Stempel = Stempel + Vba.formatNullen(Hilfe_num, 4);
            Hilfe_num = (long) Int(Round((1 - AFR) * 100, 0));
            Stempel = Stempel + Vba.formatNullen(Hilfe_num, 2);
            Stempel = Stempel + " " + datumText(Datum);

            if (Art.equals("Mittel")) {
                setzeRange("Angebote Mittel", Schutzbrief_mittel_Pkw, Round(Schutzbrief_Pkw * (1 - AFR), 0));
                setzeRange("Angebote Mittel", Schutzbrief_mittel_Lfw, Round(Schutzbrief_Lfw * (1 - AFR), 0));
            } else if (Art.equals("Groß")) {
                setzeRange("Angebote Groß", Schutzbrief_groß_Pkw, Round(Schutzbrief_Pkw * (1 - AFR), 0));
                setzeRange("Angebote Groß", Schutzbrief_groß_Lfw, Round(Schutzbrief_Lfw * (1 - AFR), 0));
            }

            Endergebnis e = new Endergebnis();
            e.letzteZeile = letzte_Zeile;
            e.stempel = Stempel;
            e.istgroesse = Istgröße;
            e.rahmenpoliceKonform = Prüf_Rahm;
            e.summeFahrzeugNachlaesseAbs = Summe_abs_FzgNachlass;
            System.arraycopy(Cred_Faktor, 0, e.credFaktor, 0, 4);

            // Spezifikationen der Kunden-Datei (Spalte B als Werte, B16 und B31-B33 ersetzt)
            for (int z = 1; z <= 60; z++) {
                e.spezifikationenB[z] = Cells("Spezifikationen", z, 2);
            }
            int[] zi = a1(Zelle_intDatenfeld);
            e.spezifikationenB[zi[0]] = (51 + val(rechts(Version, 2))) * 100000
                    + CDbl(e.spezifikationenB[zi[0]]);
            e.spezifikationenB[Zeile_DSBKH_Spez] = DSBKH;
            e.spezifikationenB[Zeile_DSBKH_Spez + 1] = DSBKV;
            e.spezifikationenB[Zeile_DSBKH_Spez + 2] = DSBKT;

            // Summenzeilen der Kunden-Datei
            e.summeKH = BeitragGesamt_KH;
            e.summeKasko = BeitragGesamt_Kasko;
            e.summeSchutzbrief = BeitragGesamt_VSV;
            e.summeGesamt = BeitragGesamt_Gesamt;
            e.summeSaison = BeitragGesamt_Saison;
            e.bruttoKH = Round(BeitragGesamt_KH * (1 + Steuer), 2);
            e.bruttoKasko = Round(BeitragGesamt_Kasko * (1 + Steuer), 2);
            e.bruttoSchutzbrief = Round(BeitragGesamt_VSV * (1 + Steuer), 2);
            e.bruttoGesamt = Round(BeitragGesamt_Gesamt * (1 + Steuer), 2);
            e.bruttoSaison = Round(BeitragGesamt_Saison * (1 + Steuer), 2);

            // Nettoisierte Darstellung (Honorarmakler-Nachlass)
            if (HMNL > 0) {
                double[] summeZeile = {e.summeKH, e.summeKasko, e.summeSchutzbrief, e.summeGesamt, e.summeSaison};
                double[] Hilfsvar = new double[6];
                e.nettoisiert = new double[letzte_Zeile + 1][6];
                for (int i = erste_Zeile_Flotte; i <= letzte_Zeile; i++) {
                    for (int j = 1; j <= 5; j++) {
                        double wert = D(i, Spalte_JBBKH - 1 + j); // Kopie ohne Spalte Q: R..V
                        Hilfsvar[0] = Round(wert * (1 - HMNL), 2);
                        Hilfsvar[j] = Hilfsvar[j] + Hilfsvar[0] * Anzahl_Fzg[i];
                        e.nettoisiert[i][j] = wert > 0 ? Hilfsvar[0] : wert;
                    }
                }
                e.nettoisiertSummeNetto = new double[6];
                e.nettoisiertSummeBrutto = new double[6];
                for (int j = 1; j <= 5; j++) {
                    e.nettoisiertSummeNetto[j] = summeZeile[j - 1] > 0 ? Hilfsvar[j] : summeZeile[j - 1];
                    Hilfsvar[j] = Round(Hilfsvar[j] * (1 + Steuer), 2);
                    e.nettoisiertSummeBrutto[j] = Hilfsvar[j];
                }
            }

            if (Summe_abs_FzgNachlass > 0) {
                MsgBox("Du hast Fahrzeug-spezifische Nachlässe oder Zuschläge verwendet. "
                        + "Beachte, dass diese im Angebots-Blatt der Excel-Datei für den Kunden "
                        + "noch nicht (!) enthalten sind (sondern lediglich der Nachlass bzw. Zuschlag für die "
                        + "Gesamt-Flotte wird berücksichtigt). Du musst also das Angebots-Blatt ggf. manuell "
                        + "überarbeiten. ", vbInformation + vbOKOnly, "Flottenrechner-Navigator");
            }
            if (Underwriter) {
                MsgBox("Die Flotten-Berechnung ist erfolgreich beendet.", vbOKOnly + vbInformation,
                        "Flottenrechner-Navigator");
            } else {
                MsgBox("Die Flotten-Berechnung ist erfolgreich beendet. Du erhältst eine separate Excel-Datei "
                        + "für den Kunden. Diese Datei musst du bitte selbst abspeichern. "
                        + "Der Flottenrechner steht als noch geöffnetes Fenster weiterhin zur Verfügung; "
                        + "die Einträge können noch verändert oder ergänzt werden.", vbOKOnly + vbInformation,
                        "Flottenrechner-Navigator");
            }
            endergebnis = e;
        }
    }

    static boolean inD(double x, double... werte) {
        for (double w : werte) {
            if (x == w) {
                return true;
            }
        }
        return false;
    }

    /** {@code Format(x, "0.00%")} */
    static String prozent(double x) {
        return String.format(java.util.Locale.GERMANY, "%.2f%%", x * 100);
    }

    // =====================================================================================================
    // VolumenKontrolle und Pruefung der manuell eingegebenen Bestandsstruktur
    // =====================================================================================================

    /** {@code Sub VolumenKontrolle()}: bestaetigt die Volumen-Kontrolle und rechnet erneut. */
    public void VolumenKontrolle() {
        Activate("VolumenKontrolle");
        if (D("Gesamt-Flotte", Zeile_schv_anzahl_KF, 2) + D("Gesamt-Flotte", Zeile_schv_anzahl_Groß_KF, 2) > 0
                && CDbl(Range(Zelle_KVSumme)) + CDbl(Range(Zelle_KTSumme)) == 0) {
            MsgBox("Du hast angegeben, dass es in der Flotten-Vergangenheit mindestens einen Kasko-Schaden, "
                    + "aber keinen Kasko-Bestand gab. Bitte korrigiere das.", vbCritical + vbOKOnly,
                    "Flottenrechner-Navigator");
            ausgang = Ausgang.KASKO_WIDERSPRUCH;
            return;
        }
        setzeRange("B99", "ja");
        setzeRange("B100", "ja");
        // Range("B22:D30").Copy -> B104 (nur Werte)
        Object[][] werte = new Object[9][3];
        for (int z = 0; z < 9; z++) {
            for (int s = 0; s < 3; s++) {
                werte[z][s] = Cells(22 + z, 2 + s);
            }
        }
        for (int z = 0; z < 9; z++) {
            for (int s = 0; s < 3; s++) {
                setze(104 + z, 2 + s, werte[z][s]);
            }
        }
        Activate("Flotte");
        Ergänzen_Prüfen();
    }

    /** {@code Sub schv_Einzeljahre_prüfen()}: Bestandsstruktur je Jahr (Blatt Tableaus) pruefen und mitteln. */
    public void schv_Einzeljahre_prüfen() {
        Gesamtflotte_einlesen(false);
        Activate("Tableaus");
        boolean Alles_OK = true;
        final int z0 = Tableau_oben_links_Zeile;
        final int s0 = Tableau_oben_links_Spalte;
        farbeBereich(z0, s0, z0 + 44, s0 + 2, Farbe.GGF_EINGEBEN);
        long Jahre;
        double Gewicht_jüngstesJahr;
        if (schv_Dauer == Int(schv_Dauer)) {
            Jahre = (long) Int(schv_Dauer);
            Gewicht_jüngstesJahr = 1;
        } else {
            Jahre = (long) Int(schv_Dauer) + 1;
            Gewicht_jüngstesJahr = schv_Dauer - Int(schv_Dauer);
        }
        if (Jahre < 5) {
            int Zeile = (int) (z0 + Jahre * 9);
            leereBereich(Zeile, s0, z0 + 44, s0 + 2);
            farbeBereich(Zeile, s0, z0 + 44, s0 + 2, Farbe.KEINE_EINGABE);
        }
        double[][][] Einträge = new double[6][10][4];
        double Summe = 0;
        for (int Jahr = 1; Jahr <= Jahre; Jahr++) {
            for (int i = 1; i <= 9; i++) {
                int Zeile = z0 + (Jahr - 1) * 9 + i - 1;
                for (int j = 1; j <= 3; j++) {
                    int Spalte = s0 + j - 1;
                    if (T(Zeile, Spalte).isEmpty()) {
                        leere(Zeile, Spalte);
                        Einträge[Jahr][i][j] = 0;
                    } else if (IsNumeric(Zeile, Spalte)) {
                        Einträge[Jahr][i][j] = D(Zeile, Spalte);
                        Summe = Summe + Einträge[Jahr][i][j];
                        if (Einträge[Jahr][i][j] < 0) {
                            Alles_OK = false;
                            farbe(Zeile, Spalte, Farbe.WIDERSPRUCH);
                        }
                    } else {
                        Alles_OK = false;
                        farbe(Zeile, Spalte, Farbe.WIDERSPRUCH);
                    }
                }
                if (Einträge[Jahr][i][1] < Einträge[Jahr][i][2] + Einträge[Jahr][i][3] - 0.000001 && i != 7) {
                    Alles_OK = false;
                    farbe(Zeile, s0, Farbe.WIDERSPRUCH);
                }
            }
        }
        if (Summe <= 0) {
            Alles_OK = false;
        }
        double SummeKF = 0;
        if (Alles_OK) {
            for (int i = 1; i <= 9; i++) {
                for (int j = 1; j <= 3; j++) {
                    Summe = 0;
                    for (int Jahr = 1; Jahr <= Jahre; Jahr++) {
                        if (Jahr == 1) {
                            Summe = Summe + Einträge[Jahr][i][j] * Gewicht_jüngstesJahr;
                        } else {
                            Summe = Summe + Einträge[Jahr][i][j];
                        }
                        if (j != 1) {
                            SummeKF = SummeKF + Einträge[Jahr][i][j];
                        }
                    }
                    setze("Tableau", z0 + i - 1, s0 + j - 1, Summe / schv_Dauer);
                }
            }
        }
        String Text;
        if (D("Gesamt-Flotte", Zeile_schv_anzahl_KF, 2) > 0 && SummeKF == 0) {
            Text = "Widerspruch: Es gibt keinen Kasko-Bestand, aber Kasko-Schäden. ";
            Alles_OK = false;
        } else {
            Text = "";
        }
        if (Alles_OK) {
            farbeBereich(z0, s0, z0 + 44, s0 + 2, Farbe.NORMAL);
        }
        letzteStrukturpruefungOk = Alles_OK;
        if (Alles_OK) {
            Navigator_schv_manuell();
        } else {
            MsgBox("Hier stimmt etwas nicht. " + Text + "Bitte korrigiere oder vervollständige die Angaben.",
                    vbCritical, "Flottenrechner-Navigator");
        }
    }

    /** {@code Sub schv_Gesamtjahre_prüfen()}: Bestandsstruktur als Durchschnitt (Blatt Tableau) pruefen. */
    public void schv_Gesamtjahre_prüfen() {
        Gesamtflotte_einlesen(false);
        Activate("Tableau");
        boolean Alles_OK = true;
        final int z0 = Tableau_oben_links_Zeile;
        final int s0 = Tableau_oben_links_Spalte;
        farbeBereich(z0, s0, z0 + 8, s0 + 2, Farbe.GGF_EINGEBEN);
        double[][] Einträge = new double[10][4];
        double Summe = 0;
        double SummeKF = 0;
        for (int i = 1; i <= 9; i++) {
            int Zeile = z0 + i - 1;
            for (int j = 1; j <= 3; j++) {
                int Spalte = s0 + j - 1;
                if (T(Zeile, Spalte).isEmpty()) {
                    leere(Zeile, Spalte);
                    Einträge[i][j] = 0;
                } else if (IsNumeric(Zeile, Spalte)) {
                    Einträge[i][j] = D(Zeile, Spalte);
                    Summe = Summe + Einträge[i][j];
                    if (j != 1) {
                        SummeKF = SummeKF + Einträge[i][j];
                    }
                    if (Einträge[i][j] < 0) {
                        Alles_OK = false;
                        farbe(Zeile, Spalte, Farbe.WIDERSPRUCH);
                    }
                } else {
                    Alles_OK = false;
                    farbe(Zeile, Spalte, Farbe.WIDERSPRUCH);
                }
            }
            if (Einträge[i][1] < Einträge[i][2] + Einträge[i][3] - 0.000001 && i != 7) {
                Alles_OK = false;
                farbe(Zeile, s0, Farbe.WIDERSPRUCH);
            }
        }
        String Text;
        if (D("Gesamt-Flotte", Zeile_schv_anzahl_KF, 2) > 0 && SummeKF == 0) {
            Text = "Widerspruch: Es gibt keinen Kasko-Bestand, aber Kasko-Schäden. ";
            Alles_OK = false;
        } else {
            Text = "";
        }
        if (Summe <= 0) {
            Alles_OK = false;
        }
        if (Alles_OK) {
            farbeBereich(z0, s0, z0 + 8, s0 + 2, Farbe.NORMAL);
        }
        letzteStrukturpruefungOk = Alles_OK;
        if (Alles_OK) {
            Navigator_schv_manuell();
        } else {
            MsgBox("Hier stimmt etwas nicht. " + Text + "Bitte korrigiere oder vervollständige die Angaben.",
                    vbCritical, "Flottenrechner-Navigator");
        }
    }

    /** {@code Sub Navigator_schv_manuell(Blatt As String)} */
    void Navigator_schv_manuell() {
        Underwriter_schreibenlesen();
        if (!Underwriter) {
            MsgBox("Danke, du wirst jetzt weitergeleitet auf das Eingabeblatt für die Einzelfahrzeuge.",
                    vbOKOnly + vbInformation, "Flottenrechner-Navigation");
        }
        Activate("Flotte");
    }
}

package de.flotte.tarif.kern.rechner;

import de.flotte.tarif.kern.api.Berechtigung;
import de.flotte.tarif.kern.api.Farbe;
import de.flotte.tarif.kern.daten.TarifParameter;
import de.flotte.tarif.kern.mappe.Arbeitsmappe;
import de.flotte.tarif.kern.vba.Vba;

/** Port von "Modul1", Teil 2: {@code Sub Gesamtflotte_einlesen(mitPrüfung As Boolean)}. */
abstract class Modul1Gesamtflotte extends Modul1Basis {

    /** Ergebnis der letzten Pruefung (Gesamt_OK) im Modus mitPrüfung = True. */
    boolean letzteGesamtpruefungOk;

    Modul1Gesamtflotte(Arbeitsmappe mappe, TarifParameter p, Berechtigung b, Antwortgeber a) {
        super(mappe, p, b, a);
    }

    void Gesamtflotte_einlesen(boolean mitPrüfung) {
        new GesamtflotteEinlesen(mitPrüfung).ausfuehren();
    }

    /** Lokale Variablen und Ablauf von {@code Gesamtflotte_einlesen}. */
    private final class GesamtflotteEinlesen {
        static final int Spalte = 2;
        static final int Zeile_Flottenname = 5;
        static final int Zeile_Rahmen = 6;
        static final int Zeile_Datum = 7;
        static final int Zeile_UserId = 8;
        static final int Zeile_Branche = 11;
        static final int Zeile_Brancheninfo = 12;
        static final int Zeile_PLZ = 14;
        static final int Zeile_LSV = 15;
        static final int Zeile_KHDeck = 16;
        static final int Zeile_GB = 17;
        static final int Zeile_Paket = 18;
        static final int Zeile_AFR = 20;
        static final int Zeile_hmnl = 21;
        static final int Zeile_Kennwort = 22;
        static final int Zeile_schv_Dauer = 25;
        static final int Zeile_schv_jüngstes_Jahr = 28;
        static final int Zeile_schv_aufwand_KH = 30;
        static final int Zeile_schv_aufwand_KF = 31;
        static final int Zeile_schv_aufwand_KHKF = 32;
        static final int Zeile_schv_anzahl_KH = 35;
        static final int Zeile_schv_anzahl_KHKF = 37;
        static final int Zeile_schv_aufwand_Groß_KH = 39;
        static final int Zeile_schv_aufwand_Groß_KF = 40;
        static final int Zeile_schv_anzahl_Groß_KH = 43;
        static final int Zeile_Konstanz = 46;
        static final int Zeile_Wachstum = 48;
        static final int Zeile_Lücke = 50;
        static final int Zeile_schv_Fzge = 52;
        static final int Zeile_sbKonstanz = 54;
        static final int Zeile_DSBKH = 56;
        static final int Zeile_DSBKV = 57;
        static final int Zeile_DSBKT = 58;
        static final int Zeile_SBDarstellung = 61;
        static final int Zeile_SBKH1 = 64;
        static final int Zeile_Agtdaten = 80;
        static final int Zeile_Agentur = 81;
        static final int Zeile_Strasse = 82;
        static final int Zeile_Stadt = 83;
        static final int Zeile_Tel = 84;
        static final int Zeile_Email = 85;
        static final int Zeile_VersBeginn = 89;
        static final int Zeile_Vorvers = 90;
        static final int Zeile_VermittlerNr = 91;
        static final int Zeile_VDRD = 92;
        static final int Zeile_DBV = 93;
        static final int Zeile_ServiceBer = 94;
        static final int Zeile_Status = 95;
        static final int Zeile_UserID_zust_Person = 98;
        static final int Zeile_Datum_Anfrage = 100;
        static final int Zeile_Sammelabrechnung = 101;

        final boolean mitPrüfung;
        String Hilfe = "";
        long Hilfe2;
        long Hilfe_last;
        boolean Gesamt_OK;
        boolean Agtdaten;
        int PLZ_Zeile;
        long PLZ;
        long deckKH;
        long LSV;
        long Zeitraum;
        long schv_jüngstes_Jahr;
        double schv_Aufwand_KH, schv_Aufwand_KF, schv_Aufwand_KHKF, schv_Aufwand_Groß_KH, schv_Aufwand_Groß_KF;
        long schv_Anzahl_KH, schv_Anzahl_KF, schv_Anzahl_KHKF, schv_Anzahl_Groß_KH, schv_Anzahl_Groß_KF;
        /** Lokale Variable, verdeckt die gleichnamige Modul-Variable (Original-Verhalten, siehe A-01). */
        boolean AONuser;
        double Wachstum;
        long schv_Fzge;

        GesamtflotteEinlesen(boolean mitPrüfung) {
            this.mitPrüfung = mitPrüfung;
        }

        void f(int zeile, Farbe farbe) {
            farbe(zeile, Spalte, farbe);
        }

        /** Farbe nur im Pruefmodus (VBA: {@code If mitPrüfung = True Then Cells(...).Interior.Color = ...}). */
        void fp(int zeile, Farbe farbe) {
            if (mitPrüfung) {
                farbe(zeile, Spalte, farbe);
            }
        }

        String t(int zeile) {
            return T(zeile, Spalte);
        }

        void ausfuehren() {
            Activate("Gesamt-Flotte");
            if (mitPrüfung) {
                setze("VolumenKontrolle", 99, 2, "nein");
                setze("VolumenKontrolle", 100, 2, "nein");
            }
            Activate("Gesamt-Flotte");
            Gesamt_OK = true;

            stammdaten();
            agenturUndDatenbank();
            schadenvergangenheit();
            konstanzUndSb();
            abschluss();
        }

        private void stammdaten() {
            // Flottenname
            Flottenname = CStr(Cells(Zeile_Flottenname, Spalte));
            if (mitPrüfung) {
                if (Trim(Flottenname).isEmpty()) {
                    Gesamt_OK = false;
                    f(Zeile_Flottenname, Farbe.ERGAENZEN);
                } else {
                    f(Zeile_Flottenname, Farbe.NORMAL);
                }
            }

            // Rahmenpolice
            VSNR_Output = CStr(Cells(Zeile_Rahmen, Spalte));
            AONuser = UCase(Trim(VSNR_Output)).equals("AON");
            if (mitPrüfung) {
                Hilfe = t(Zeile_Rahmen);
                long Teil1 = (long) Int(val(links(Hilfe, 2)));
                long Teil2 = (long) Int(val(rechts(links(Hilfe, 10), 7)));
                long Teil3 = (long) Int(val(rechts(Hilfe, 2)));
                if (Hilfe.isEmpty()) {
                    Gesamt_OK = false;
                    f(Zeile_Rahmen, Farbe.ERGAENZEN);
                } else if (Hilfe.equals("AON")) {
                    AONuser = true;
                    f(Zeile_Rahmen, Farbe.NORMAL);
                } else if (Hilfe.length() != 13 || Teil1 != 40
                        || (Teil3 < (Teil1 * 10000000 + Teil2) % 97 || Teil3 > 1 + (Teil1 * 10000000 + Teil2) % 97)) {
                    Gesamt_OK = false;
                    f(Zeile_Rahmen, Farbe.WIDERSPRUCH);
                } else {
                    f(Zeile_Rahmen, Farbe.NORMAL);
                }
            }

            // Datum
            if (mitPrüfung) {
                Datum = 25319; // "26.04.1968"
                if (t(Zeile_Datum).isEmpty()) {
                    Gesamt_OK = false;
                    f(Zeile_Datum, Farbe.ERGAENZEN);
                } else if (istDatum(Cells(Zeile_Datum, Spalte))) {
                    Datum = datumWert(Cells(Zeile_Datum, Spalte));
                    f(Zeile_Datum, Farbe.NORMAL);
                } else {
                    Gesamt_OK = false;
                    f(Zeile_Datum, Farbe.WIDERSPRUCH);
                }
            } else {
                Datum = datumWert(Cells(Zeile_Datum, Spalte));
            }

            // User-ID: im Original Windows-Benutzername bzw. bei AON zwei fest hinterlegte Namen;
            // hier aus der Berechtigung (Regel TAR-19).
            if (mitPrüfung) {
                if (AONuser) {
                    UserID = CStr(Cells(Zeile_UserId, Spalte));
                    if (UserID.length() <= 0) {
                        Gesamt_OK = false;
                        f(Zeile_UserId, Farbe.ERGAENZEN);
                    } else if (berechtigung.aoBerechtigt()) {
                        f(Zeile_UserId, Farbe.NORMAL);
                    } else {
                        Gesamt_OK = false;
                        f(Zeile_UserId, Farbe.WIDERSPRUCH);
                    }
                } else {
                    UserID = Trim(berechtigung.benutzerId() == null ? "" : berechtigung.benutzerId());
                    if (UserID.length() <= 0) {
                        Gesamt_OK = false;
                        f(Zeile_UserId, Farbe.ERGAENZEN);
                    } else {
                        f(Zeile_UserId, Farbe.KEINE_EINGABE);
                        setze(Zeile_UserId, Spalte, UserID);
                    }
                    Underwriter_schreibenlesen();
                }
            } else {
                UserID = CStr(Cells(Zeile_UserId, Spalte));
                Underwriter_schreibenlesen();
            }

            // Art der Flotte
            Art = Trim(Range(Zelle_Art));
            if (mitPrüfung) {
                farbeRange(Zelle_Art, Farbe.NORMAL);
                if (Art.isEmpty()) {
                    Gesamt_OK = false;
                    farbeRange(Zelle_Art, Farbe.ERGAENZEN);
                } else if (LCase(Art).equals("mittel")) {
                    Art = "Mittel";
                } else if (LCase(Art).equals("groß")) {
                    Art = "Groß";
                } else {
                    Gesamt_OK = false;
                    farbeRange(Zelle_Art, Farbe.WIDERSPRUCH);
                }
            }

            // Branche
            Branche_Output = CStr(Cells(Zeile_Branche, Spalte));
            Hilfe = LCase(t(Zeile_Branche));
            Branche = switch (Hilfe) {
                case "kurier" -> 1;
                case "transport" -> 4;
                case "agrar" -> 6;
                case "handwerk" -> 3;
                case "leasing" -> 7;
                case "sonstige" -> 5;
                default -> -1;
            };
            if (mitPrüfung) {
                if (Branche != -1) {
                    f(Zeile_Branche, Farbe.NORMAL);
                } else {
                    Gesamt_OK = false;
                    f(Zeile_Branche, Hilfe.isEmpty() ? Farbe.ERGAENZEN : Farbe.WIDERSPRUCH);
                }
            }
            fp(Zeile_Brancheninfo, Farbe.NORMAL);

            // PLZ
            if (t(Zeile_PLZ).isEmpty()) {
                Gesamt_OK = false;
                fp(Zeile_PLZ, Farbe.ERGAENZEN);
            } else if (IsNumeric(Zeile_PLZ, Spalte)) {
                PLZ = L(Zeile_PLZ, Spalte);
                fp(Zeile_PLZ, Farbe.NORMAL);
            } else {
                Gesamt_OK = false;
                fp(Zeile_PLZ, Farbe.WIDERSPRUCH);
            }
            if (!mitPrüfung && PLZ == 0) {
                PLZ_Zeile = 100;
            } else {
                PLZ_Zeile = get_Zeile_PLZ(PLZ);
            }
            if (PLZ_Zeile == 0) {
                Gesamt_OK = false;
                fp(Zeile_PLZ, Farbe.WIDERSPRUCH);
            }

            // Zahlungsweise (LSV)
            fp(Zeile_LSV, Farbe.NORMAL);
            Hilfe = LCase(t(Zeile_LSV));
            if (Hilfe.isEmpty()) {
                Gesamt_OK = false;
                fp(Zeile_LSV, Farbe.ERGAENZEN);
            } else if (Hilfe.equals("lastschrift")) {
                LSV = 1;
                LSV_Output = "Ja";
            } else if (Hilfe.equals("sonstige")) {
                LSV = 0;
                LSV_Output = "Nein";
            } else {
                Gesamt_OK = false;
                fp(Zeile_LSV, Farbe.WIDERSPRUCH);
            }

            // KH-Deckung
            fp(Zeile_KHDeck, Farbe.NORMAL);
            KHDeck = LCase(t(Zeile_KHDeck));
            deckKH = 13;
            if (KHDeck.isEmpty()) {
                Gesamt_OK = false;
                fp(Zeile_KHDeck, Farbe.ERGAENZEN);
            } else if (KHDeck.equals("100 mio. €")) {
                KHDeck = "100 Mio. €";
                deckKH = 11;
            } else if (!KHDeck.equals("gesetzlich")) {
                Gesamt_OK = false;
                fp(Zeile_KHDeck, Farbe.WIDERSPRUCH);
            }

            // GB
            fp(Zeile_GB, Farbe.NORMAL);
            if (LCase(t(Zeile_GB)).equals("ja")) {
                GB = true;
            } else if (LCase(t(Zeile_GB)).equals("nein")) {
                GB = false;
            } else {
                Gesamt_OK = false;
                fp(Zeile_GB, Farbe.WIDERSPRUCH);
            }

            // Kennwort -> Berechtigung (Regel TAR-19): erweiterte Version / Supervisor
            UWKBVersion = berechtigung.erweiterteVersion() || berechtigung.supervisor();
            SupervisorVersion = berechtigung.supervisor();
            Kennwort = "";
            if (mitPrüfung) {
                f(Zeile_Kennwort, Farbe.NORMAL);
            }

            // Paket-Nachlass / -Zuschlag
            double Nachlass;
            double Zuschlag;
            if (IsNumeric(Zeile_Paket, Spalte)) {
                Nachlass = D(Zeile_Paket, Spalte);
            } else {
                Nachlass = 0;
                leere(Zeile_Paket, Spalte);
            }
            if (IsNumeric(Zeile_Paket + 1, Spalte)) {
                Zuschlag = D(Zeile_Paket + 1, Spalte);
            } else {
                Zuschlag = 0;
                leere(Zeile_Paket + 1, Spalte);
            }
            Paket = Nachlass - Zuschlag;
            if (mitPrüfung) {
                farbeBereich(Zeile_Paket, Spalte, Zeile_Paket + 1, Spalte, Farbe.NORMAL);
                if (Nachlass < 0
                        || (Nachlass > Maximal_Nachlass && !UWKBVersion && !AONuser)
                        || (Nachlass > Maximal_Nachlass_AON && !UWKBVersion)
                        || (Nachlass > Maximal_Nachlass_UWKB && !SupervisorVersion)
                        || Nachlass > Maximal_Nachlass_Supervisor) {
                    Gesamt_OK = false;
                    f(Zeile_Paket, Farbe.WIDERSPRUCH);
                }
                if (Zuschlag < 0 || Zuschlag > 1) {
                    Gesamt_OK = false;
                    f(Zeile_Paket + 1, Farbe.WIDERSPRUCH);
                }
                if (Zuschlag > 0 && Nachlass > 0) {
                    Gesamt_OK = false;
                    farbeBereich(Zeile_Paket, Spalte, Zeile_Paket + 1, Spalte, Farbe.WIDERSPRUCH);
                }
            }

            // AFR
            if (!AONuser && IsNumeric(Zeile_AFR, Spalte)) {
                AFR = D(Zeile_AFR, Spalte);
            } else {
                AFR = 0;
                leere(Zeile_AFR, Spalte);
            }
            if (mitPrüfung) {
                if (!AONuser) {
                    f(Zeile_AFR, Farbe.NORMAL);
                }
                if (AFR < 0 || AFR > 0.15 || (AFR > 0.1 && !UWKBVersion)) {
                    Gesamt_OK = false;
                    f(Zeile_AFR, Farbe.WIDERSPRUCH);
                }
            }

            // Honorarmakler-Nachlass
            HMNL = -1;
            if (IsNumeric(Zeile_hmnl, Spalte)) {
                HMNL = D(Zeile_hmnl, Spalte);
            }
            if (mitPrüfung) {
                if ((HMNL < 0 || HMNL > 0.25) || (HMNL != 0 && !UWKBVersion)) {
                    Gesamt_OK = false;
                    f(Zeile_hmnl, Farbe.WIDERSPRUCH);
                } else if (!UWKBVersion) {
                    f(Zeile_hmnl, Farbe.KEINE_EINGABE);
                } else {
                    f(Zeile_hmnl, Farbe.NORMAL);
                }
            }

            // Dauer der Schadenvergangenheit
            schv_Dauer = -1;
            if (IsNumeric(Zeile_schv_Dauer, Spalte)) {
                schv_Dauer = D(Zeile_schv_Dauer, Spalte);
            }
            if (mitPrüfung) {
                if (t(Zeile_schv_Dauer).isEmpty()) {
                    Gesamt_OK = false;
                    f(Zeile_schv_Dauer, Farbe.ERGAENZEN);
                } else if (schv_Dauer < 0 || schv_Dauer > 5) {
                    Gesamt_OK = false;
                    f(Zeile_schv_Dauer, Farbe.WIDERSPRUCH);
                } else {
                    f(Zeile_schv_Dauer, Farbe.NORMAL);
                }
            }
        }

        private void agenturfeld(int zeile, String wert) {
            if (mitPrüfung) {
                if (!Agtdaten) {
                    f(zeile, Farbe.KEINE_EINGABE);
                } else if (Trim(wert).isEmpty()) {
                    Gesamt_OK = false;
                    f(zeile, Farbe.ERGAENZEN);
                } else {
                    f(zeile, Farbe.NORMAL);
                }
            }
        }

        private void agenturUndDatenbank() {
            fp(Zeile_Agtdaten, Farbe.NORMAL);
            if (LCase(t(Zeile_Agtdaten)).equals("ja")) {
                Agtdaten = true;
            } else if (LCase(t(Zeile_Agtdaten)).equals("nein")) {
                Agtdaten = false;
            } else {
                Gesamt_OK = false;
                fp(Zeile_Agtdaten, Farbe.WIDERSPRUCH);
            }
            Agentur_Output = CStr(Cells(Zeile_Agentur, Spalte));
            agenturfeld(Zeile_Agentur, Agentur_Output);
            Strasse_Output = CStr(Cells(Zeile_Strasse, Spalte));
            agenturfeld(Zeile_Strasse, Strasse_Output);
            Stadt_Output = CStr(Cells(Zeile_Stadt, Spalte));
            agenturfeld(Zeile_Stadt, Stadt_Output);
            Tel_Output = CStr(Cells(Zeile_Tel, Spalte));
            agenturfeld(Zeile_Tel, Tel_Output);
            Email_Output = CStr(Cells(Zeile_Email, Spalte));
            agenturfeld(Zeile_Email, Email_Output);

            if (!mitPrüfung) {
                return;
            }
            // Angaben fuer die Angebotsdatenbank
            if (t(Zeile_VersBeginn).isEmpty() && Underwriter_eng) {
                f(Zeile_VersBeginn, Farbe.KEINE_EINGABE);
            } else if (t(Zeile_VersBeginn).isEmpty()) {
                Gesamt_OK = false;
                f(Zeile_VersBeginn, Farbe.ERGAENZEN);
            } else if (istDatum(Cells(Zeile_VersBeginn, Spalte))) {
                f(Zeile_VersBeginn, Farbe.NORMAL);
            } else {
                Gesamt_OK = false;
                f(Zeile_VersBeginn, Farbe.WIDERSPRUCH);
            }

            if (schv_Dauer == 0 && t(Zeile_Vorvers).isEmpty()) {
                f(Zeile_Vorvers, Farbe.KEINE_EINGABE);
            } else if (t(Zeile_Vorvers).isEmpty() && !Underwriter_eng) {
                Gesamt_OK = false;
                f(Zeile_Vorvers, Farbe.ERGAENZEN);
            } else if ((t(Zeile_Vorvers).equals("Neugründung") && schv_Dauer > 0)
                    || (!t(Zeile_Vorvers).equals("Neugründung") && schv_Dauer == 0)) {
                Gesamt_OK = false;
                f(Zeile_Vorvers, Farbe.WIDERSPRUCH);
                MsgBox("Neugründungen müssen als Länge de Vergangenheitszeitraums 0 Jahre haben. Bei Flotten mit "
                        + "Vorversicherer muss diese Länge größer als 0 Jahre sein.", vbOKOnly + vbCritical,
                        "Flottenrechner-Navigator");
            } else {
                f(Zeile_Vorvers, Farbe.NORMAL);
            }

            // Vermittlernummer mit Pruefziffer
            Hilfe = Trim(Cells(Zeile_VermittlerNr, Spalte));
            long Ziffer1 = ziffer(Hilfe, 1);
            long Ziffer2 = ziffer(Hilfe, 2);
            long Ziffer3 = ziffer(Hilfe, 3);
            long Ziffer4 = ziffer(Hilfe, 4);
            long Ziffer5 = ziffer(Hilfe, 6);
            long Ziffer6 = ziffer(Hilfe, 7);
            long Ziffer7 = ziffer(Hilfe, 8);
            long Ziffer8 = ziffer(Hilfe, 9);
            long Ziffer9 = ziffer(Hilfe, 11);
            String Zeichen1 = rechts(links(t(Zeile_VermittlerNr), 5), 1);
            String Zeichen2 = rechts(links(t(Zeile_VermittlerNr), 10), 1);
            long Prüfziffer = 8 * Ziffer1 + 9 * Ziffer2 + 4 * Ziffer3 + 5 * Ziffer4 + 6 * Ziffer5 + 7 * Ziffer6
                    + 8 * Ziffer7 + 9 * Ziffer8;
            Prüfziffer = (Prüfziffer % 11) % 10;
            if (Hilfe.isEmpty() && Underwriter_eng) {
                f(Zeile_VermittlerNr, Farbe.KEINE_EINGABE);
            } else if (Hilfe.isEmpty()) {
                Gesamt_OK = false;
                f(Zeile_VermittlerNr, Farbe.ERGAENZEN);
            } else if (!Zeichen1.equals("-") || !Zeichen2.equals("-") || Prüfziffer != Ziffer9
                    || t(Zeile_VermittlerNr).length() != 11) {
                Gesamt_OK = false;
                f(Zeile_VermittlerNr, Farbe.WIDERSPRUCH);
            } else {
                f(Zeile_VermittlerNr, Farbe.NORMAL);
            }

            if (t(Zeile_VDRD).isEmpty() && Underwriter_eng) {
                f(Zeile_VDRD, Farbe.KEINE_EINGABE);
            } else if (t(Zeile_VDRD).isEmpty()) {
                Gesamt_OK = false;
                f(Zeile_VDRD, Farbe.ERGAENZEN);
            } else {
                f(Zeile_VDRD, Farbe.NORMAL);
            }

            f(Zeile_DBV, t(Zeile_DBV).isEmpty() ? Farbe.KEINE_EINGABE : Farbe.NORMAL);

            if (t(Zeile_ServiceBer).isEmpty() && Underwriter_eng) {
                f(Zeile_ServiceBer, Farbe.KEINE_EINGABE);
            } else if (t(Zeile_ServiceBer).isEmpty()) {
                Gesamt_OK = false;
                f(Zeile_ServiceBer, Farbe.ERGAENZEN);
            } else {
                f(Zeile_ServiceBer, Farbe.NORMAL);
            }

            if (t(Zeile_Status).isEmpty()) {
                f(Zeile_Status, Farbe.ERGAENZEN);
                Gesamt_OK = false;
            } else {
                f(Zeile_Status, Farbe.NORMAL);
            }

            if (t(Zeile_UserID_zust_Person).isEmpty()) {
                f(Zeile_UserID_zust_Person, Farbe.ERGAENZEN);
                Gesamt_OK = false;
            } else if (t(Zeile_UserID_zust_Person).length() != 6) {
                Gesamt_OK = false;
                f(Zeile_UserID_zust_Person, Farbe.WIDERSPRUCH);
            } else {
                f(Zeile_UserID_zust_Person, Farbe.NORMAL);
            }

            if (t(Zeile_Datum_Anfrage).isEmpty()) {
                f(Zeile_Datum_Anfrage, Farbe.ERGAENZEN);
                Gesamt_OK = false;
            } else if (istDatum(Cells(Zeile_Datum_Anfrage, Spalte))) {
                f(Zeile_Datum_Anfrage, Farbe.NORMAL);
            } else {
                Gesamt_OK = false;
                f(Zeile_Datum_Anfrage, Farbe.WIDERSPRUCH);
            }

            if (t(Zeile_Sammelabrechnung).isEmpty()) {
                f(Zeile_Sammelabrechnung, Farbe.ERGAENZEN);
                Gesamt_OK = false;
            } else {
                f(Zeile_Sammelabrechnung, Farbe.NORMAL);
            }
        }

        private double num(int zeile) {
            return IsNumeric(zeile, Spalte) ? D(zeile, Spalte) : -1;
        }

        private long numL(int zeile) {
            return IsNumeric(zeile, Spalte) ? L(zeile, Spalte) : -1;
        }

        private void schadenvergangenheit() {
            schv_jüngstes_Jahr = -1;
            if (IsNumeric(Zeile_schv_jüngstes_Jahr, Spalte)) {
                schv_jüngstes_Jahr = L(Zeile_schv_jüngstes_Jahr, Spalte);
            }
            if (mitPrüfung) {
                if (t(Zeile_schv_jüngstes_Jahr).isEmpty() && schv_Dauer > 0) {
                    Gesamt_OK = false;
                    f(Zeile_schv_jüngstes_Jahr, Farbe.ERGAENZEN);
                } else if ((schv_jüngstes_Jahr < 2024 || schv_jüngstes_Jahr > 2030
                        || schv_jüngstes_Jahr > jahr(Datum)) && schv_Dauer > 0) {
                    Gesamt_OK = false;
                    f(Zeile_schv_jüngstes_Jahr, Farbe.WIDERSPRUCH);
                } else {
                    f(Zeile_schv_jüngstes_Jahr, Farbe.NORMAL);
                }
            }

            if (mitPrüfung) {
                schv_Aufwand_KH = num(Zeile_schv_aufwand_KH);
                schv_Aufwand_KF = num(Zeile_schv_aufwand_KF);
                schv_Aufwand_KHKF = num(Zeile_schv_aufwand_KHKF);
                schv_Aufwand_Groß_KH = num(Zeile_schv_aufwand_Groß_KH);
                schv_Aufwand_Groß_KF = num(Zeile_schv_aufwand_Groß_KF);
                schv_Anzahl_KH = numL(Zeile_schv_anzahl_KH);
                schv_Anzahl_KF = numL(Zeile_schv_anzahl_KF);
                schv_Anzahl_KHKF = numL(Zeile_schv_anzahl_KHKF);
                schv_Anzahl_Groß_KH = numL(Zeile_schv_anzahl_Groß_KH);
                schv_Anzahl_Groß_KF = numL(Zeile_schv_anzahl_Groß_KF);
                pruefeAufwand();
                pruefeAnzahl();
            }
            if (!mitPrüfung) {
                schv_Anzahl_KHKF = L(Zeile_schv_anzahl_KHKF, Spalte);
            }
        }

        private void pruefeAufwand() {
            // Aufwand KH
            if (schv_Dauer == 0 && schv_Aufwand_KH == 0) {
                f(Zeile_schv_aufwand_KH, Farbe.NORMAL);
            } else if (t(Zeile_schv_aufwand_KH).isEmpty()
                    && (!t(Zeile_schv_aufwand_KF).isEmpty() || t(Zeile_schv_aufwand_KHKF).isEmpty())) {
                Gesamt_OK = false;
                f(Zeile_schv_aufwand_KH, Farbe.ERGAENZEN);
            } else if (schv_Aufwand_KH < 0 || schv_Aufwand_KH < schv_Anzahl_KH
                    || (schv_Dauer == 0 && schv_Aufwand_KH > 0)
                    || (schv_Dauer > 0 && schv_Aufwand_KH < schv_Aufwand_Groß_KH && schv_Aufwand_KHKF == 0)
                    || (schv_Aufwand_KH != schv_Aufwand_Groß_KH && schv_Anzahl_KH == schv_Anzahl_Groß_KH)) {
                Gesamt_OK = false;
                f(Zeile_schv_aufwand_KH, Farbe.WIDERSPRUCH);
            } else if (!t(Zeile_schv_aufwand_KH).isEmpty()) {
                f(Zeile_schv_aufwand_KH, Farbe.NORMAL);
            } else if (schv_Aufwand_KHKF >= 0 && !t(Zeile_schv_aufwand_KHKF).isEmpty()) {
                f(Zeile_schv_aufwand_KH, Farbe.KEINE_EINGABE);
            } else {
                f(Zeile_schv_aufwand_KH, Farbe.ERGAENZEN);
            }

            // Aufwand Kasko
            if (schv_Dauer == 0 && schv_Aufwand_KF == 0) {
                f(Zeile_schv_aufwand_KF, Farbe.NORMAL);
            } else if (t(Zeile_schv_aufwand_KF).isEmpty()
                    && (!t(Zeile_schv_aufwand_KH).isEmpty() || t(Zeile_schv_aufwand_KHKF).isEmpty())) {
                Gesamt_OK = false;
                f(Zeile_schv_aufwand_KF, Farbe.ERGAENZEN);
            } else if (schv_Aufwand_KF < 0 || schv_Aufwand_KF < schv_Anzahl_KF
                    || (schv_Dauer == 0 && schv_Aufwand_KF > 0)
                    || (schv_Dauer > 0 && schv_Aufwand_KF < schv_Aufwand_Groß_KF && schv_Aufwand_KHKF == 0)
                    || (schv_Aufwand_KF != schv_Aufwand_Groß_KF && schv_Anzahl_KF == schv_Anzahl_Groß_KF)) {
                Gesamt_OK = false;
                f(Zeile_schv_aufwand_KF, Farbe.WIDERSPRUCH);
            } else if (!t(Zeile_schv_aufwand_KF).isEmpty()) {
                f(Zeile_schv_aufwand_KF, Farbe.NORMAL);
            } else if (schv_Aufwand_KHKF >= 0 && !t(Zeile_schv_aufwand_KHKF).isEmpty()) {
                f(Zeile_schv_aufwand_KF, Farbe.KEINE_EINGABE);
            } else {
                f(Zeile_schv_aufwand_KF, Farbe.ERGAENZEN);
            }

            // Aufwand KH+Kasko gemeinsam
            if (schv_Dauer == 0 && schv_Aufwand_KHKF > 0) {
                Gesamt_OK = false;
                f(Zeile_schv_aufwand_KHKF, Farbe.WIDERSPRUCH);
            } else if (t(Zeile_schv_aufwand_KHKF).isEmpty()) {
                f(Zeile_schv_aufwand_KHKF, Farbe.KEINE_EINGABE);
            } else if (schv_Aufwand_KHKF < 0 || schv_Aufwand_KHKF < schv_Anzahl_KHKF
                    || (schv_Dauer == 0 && schv_Aufwand_KHKF > 0)
                    || (schv_Aufwand_KHKF > 0 && (schv_Aufwand_KH > 0 || schv_Aufwand_KF > 0))) {
                Gesamt_OK = false;
                f(Zeile_schv_aufwand_KHKF, Farbe.WIDERSPRUCH);
            } else {
                f(Zeile_schv_aufwand_KHKF, Farbe.NORMAL);
            }

            // Grossschaden-Aufwand KH
            if (schv_Dauer == 0 && schv_Aufwand_Groß_KH == 0) {
                f(Zeile_schv_aufwand_Groß_KH, Farbe.NORMAL);
            } else if (t(Zeile_schv_aufwand_Groß_KH).isEmpty()) {
                Gesamt_OK = false;
                f(Zeile_schv_aufwand_Groß_KH, Farbe.ERGAENZEN);
            } else if (schv_Anzahl_Groß_KH > 100) {
                Gesamt_OK = false;
            } else if (schv_Aufwand_Groß_KH < 0 || schv_Aufwand_Groß_KH < schv_Anzahl_Groß_KH * 50000
                    || (schv_Aufwand_Groß_KH > schv_Aufwand_KH && schv_Aufwand_KHKF == 0)
                    || (schv_Aufwand_Groß_KH + schv_Aufwand_Groß_KF > schv_Aufwand_KHKF && schv_Aufwand_KHKF > 0)
                    || (schv_Aufwand_Groß_KH > 0 && schv_Anzahl_Groß_KH <= 0)
                    || (schv_Dauer == 0 && schv_Aufwand_Groß_KH > 0)
                    || (schv_Aufwand_KH != schv_Aufwand_Groß_KH && schv_Anzahl_KH == schv_Anzahl_Groß_KH
                            && schv_Aufwand_KHKF == 0)
                    || (schv_Aufwand_KHKF != schv_Aufwand_Groß_KH + schv_Aufwand_Groß_KF
                            && schv_Anzahl_KHKF == schv_Anzahl_Groß_KH + schv_Anzahl_Groß_KF
                            && schv_Aufwand_KHKF > 0)
                    || (schv_Aufwand_KHKF < schv_Aufwand_Groß_KH + schv_Aufwand_Groß_KF && schv_Aufwand_KHKF > 0)) {
                Gesamt_OK = false;
                f(Zeile_schv_aufwand_Groß_KH, Farbe.WIDERSPRUCH);
            } else {
                f(Zeile_schv_aufwand_Groß_KH, Farbe.NORMAL);
                if (schv_Anzahl_KH > schv_Anzahl_Groß_KH && schv_Anzahl_Groß_KH >= 0) {
                    if ((schv_Aufwand_KH - schv_Aufwand_Groß_KH) / (schv_Anzahl_KH - schv_Anzahl_Groß_KH) > 50000) {
                        Gesamt_OK = false;
                        f(Zeile_schv_aufwand_Groß_KH, Farbe.WIDERSPRUCH);
                    }
                }
            }

            // Grossschaden-Aufwand Kasko
            if (schv_Dauer == 0 && schv_Aufwand_Groß_KF == 0) {
                f(Zeile_schv_aufwand_Groß_KF, Farbe.NORMAL);
            } else if (t(Zeile_schv_aufwand_Groß_KF).isEmpty()) {
                Gesamt_OK = false;
                f(Zeile_schv_aufwand_Groß_KF, Farbe.ERGAENZEN);
            } else if (schv_Anzahl_Groß_KF > 100) {
                Gesamt_OK = false;
            } else if (schv_Aufwand_Groß_KF < 0 || schv_Aufwand_Groß_KF < schv_Anzahl_Groß_KF * 50000
                    || (schv_Aufwand_Groß_KF > schv_Aufwand_KF && schv_Aufwand_KHKF == 0)
                    || (schv_Aufwand_Groß_KF > 0 && schv_Anzahl_Groß_KF <= 0)
                    || (schv_Dauer == 0 && schv_Aufwand_Groß_KF > 0)
                    || (schv_Aufwand_KF != schv_Aufwand_Groß_KF && schv_Anzahl_KF == schv_Anzahl_Groß_KF
                            && schv_Aufwand_KHKF == 0)
                    || (schv_Aufwand_KHKF != schv_Aufwand_Groß_KH + schv_Aufwand_Groß_KF
                            && schv_Anzahl_KHKF == schv_Anzahl_Groß_KH + schv_Anzahl_Groß_KF
                            && schv_Aufwand_KHKF > 0)
                    || (schv_Aufwand_KHKF < schv_Aufwand_Groß_KH + schv_Aufwand_Groß_KF && schv_Aufwand_KHKF > 0)) {
                Gesamt_OK = false;
                f(Zeile_schv_aufwand_Groß_KF, Farbe.WIDERSPRUCH);
            } else {
                f(Zeile_schv_aufwand_Groß_KF, Farbe.NORMAL);
                if (schv_Anzahl_KF > schv_Anzahl_Groß_KF && schv_Anzahl_Groß_KF >= 0) {
                    if ((schv_Aufwand_KF - schv_Aufwand_Groß_KF) / (schv_Anzahl_KF - schv_Anzahl_Groß_KF) > 50000) {
                        Gesamt_OK = false;
                        f(Zeile_schv_aufwand_Groß_KF, Farbe.WIDERSPRUCH);
                    }
                }
            }
        }

        private void pruefeAnzahl() {
            // Anzahl KH
            if (schv_Dauer == 0 && schv_Anzahl_KH == 0) {
                f(Zeile_schv_anzahl_KH, Farbe.NORMAL);
            } else if (t(Zeile_schv_anzahl_KH).isEmpty()
                    && (!t(Zeile_schv_anzahl_KF).isEmpty() || t(Zeile_schv_anzahl_KHKF).isEmpty())) {
                Gesamt_OK = false;
                f(Zeile_schv_anzahl_KH, Farbe.ERGAENZEN);
            } else if (schv_Anzahl_KH < 0 || schv_Anzahl_KH > schv_Aufwand_KH
                    || (schv_Dauer == 0 && schv_Anzahl_KH > 0) || (schv_Anzahl_KH == 0 && schv_Aufwand_KH > 0)) {
                Gesamt_OK = false;
                f(Zeile_schv_anzahl_KH, Farbe.WIDERSPRUCH);
            } else if (!t(Zeile_schv_anzahl_KH).isEmpty()) {
                f(Zeile_schv_anzahl_KH, Farbe.NORMAL);
            } else if (schv_Anzahl_KHKF >= 0 && !t(Zeile_schv_anzahl_KHKF).isEmpty()) {
                f(Zeile_schv_anzahl_KH, Farbe.KEINE_EINGABE);
            } else {
                f(Zeile_schv_anzahl_KH, Farbe.ERGAENZEN);
            }

            // Anzahl Kasko
            if (schv_Dauer == 0 && schv_Anzahl_KF == 0) {
                f(Zeile_schv_anzahl_KF, Farbe.NORMAL);
            } else if (t(Zeile_schv_anzahl_KF).isEmpty()
                    && (!t(Zeile_schv_anzahl_KH).isEmpty() || t(Zeile_schv_anzahl_KHKF).isEmpty())) {
                Gesamt_OK = false;
                f(Zeile_schv_anzahl_KF, Farbe.ERGAENZEN);
            } else if (schv_Anzahl_KF < 0 || schv_Anzahl_KF > schv_Aufwand_KF
                    || (schv_Dauer == 0 && schv_Anzahl_KF > 0) || (schv_Anzahl_KF == 0 && schv_Aufwand_KF > 0)) {
                Gesamt_OK = false;
                f(Zeile_schv_anzahl_KF, Farbe.WIDERSPRUCH);
            } else if (!t(Zeile_schv_anzahl_KF).isEmpty()) {
                f(Zeile_schv_anzahl_KF, Farbe.NORMAL);
            } else if (schv_Anzahl_KHKF >= 0 && !t(Zeile_schv_anzahl_KHKF).isEmpty()) {
                f(Zeile_schv_anzahl_KF, Farbe.KEINE_EINGABE);
            } else {
                f(Zeile_schv_anzahl_KF, Farbe.ERGAENZEN);
            }

            // Anzahl KH+Kasko gemeinsam
            if (schv_Dauer == 0 && schv_Anzahl_KHKF > 0) {
                Gesamt_OK = false;
                f(Zeile_schv_anzahl_KHKF, Farbe.WIDERSPRUCH);
            } else if (t(Zeile_schv_anzahl_KHKF).isEmpty()) {
                f(Zeile_schv_anzahl_KHKF, Farbe.KEINE_EINGABE);
            } else if (schv_Anzahl_KHKF < 0 || schv_Anzahl_KHKF > schv_Aufwand_KHKF
                    || (schv_Dauer == 0 && schv_Anzahl_KHKF > 0) || (schv_Anzahl_KHKF == 0 && schv_Aufwand_KHKF > 0)
                    || (schv_Anzahl_KHKF > 0 && (schv_Anzahl_KH > 0 || schv_Anzahl_KF > 0))) {
                Gesamt_OK = false;
                f(Zeile_schv_anzahl_KHKF, Farbe.WIDERSPRUCH);
            } else {
                f(Zeile_schv_anzahl_KHKF, Farbe.NORMAL);
            }

            // Anzahl Grossschaeden KH
            if (schv_Dauer == 0 && schv_Anzahl_Groß_KH == 0) {
                f(Zeile_schv_anzahl_Groß_KH, Farbe.NORMAL);
            } else if (t(Zeile_schv_anzahl_Groß_KH).isEmpty()) {
                Gesamt_OK = false;
                f(Zeile_schv_anzahl_Groß_KH, Farbe.ERGAENZEN);
            } else if (schv_Anzahl_Groß_KH > 100) {
                Gesamt_OK = false;
                f(Zeile_schv_anzahl_Groß_KH, Farbe.WIDERSPRUCH);
            } else if (schv_Anzahl_Groß_KH < 0 || schv_Anzahl_Groß_KH * 50000 > schv_Aufwand_Groß_KH
                    || (schv_Anzahl_Groß_KH > schv_Anzahl_KH && schv_Anzahl_KHKF == 0)
                    || (schv_Aufwand_Groß_KH > 0 && schv_Anzahl_Groß_KH <= 0)
                    || (schv_Dauer == 0 && schv_Anzahl_Groß_KH > 0)
                    || (schv_Anzahl_KH > 0 && schv_Aufwand_KH / (schv_Anzahl_KH + 0.000000001) > 50000
                            && schv_Anzahl_Groß_KH == 0)
                    || (schv_Anzahl_Groß_KH + schv_Anzahl_Groß_KF > schv_Anzahl_KHKF && schv_Anzahl_KHKF > 0)) {
                Gesamt_OK = false;
                f(Zeile_schv_anzahl_Groß_KH, Farbe.WIDERSPRUCH);
            } else {
                f(Zeile_schv_anzahl_Groß_KH, Farbe.NORMAL);
            }

            // Anzahl Grossschaeden Kasko
            if (schv_Dauer == 0 && schv_Anzahl_Groß_KF == 0) {
                f(Zeile_schv_anzahl_Groß_KF, Farbe.NORMAL);
            } else if (t(Zeile_schv_anzahl_Groß_KF).isEmpty()) {
                Gesamt_OK = false;
                f(Zeile_schv_anzahl_Groß_KF, Farbe.ERGAENZEN);
            } else if (schv_Anzahl_Groß_KF > 100) {
                Gesamt_OK = false;
                f(Zeile_schv_anzahl_Groß_KF, Farbe.WIDERSPRUCH);
            } else if (schv_Anzahl_Groß_KF < 0 || schv_Anzahl_Groß_KF * 50000 > schv_Aufwand_Groß_KF
                    || (schv_Anzahl_Groß_KF > schv_Anzahl_KF && schv_Anzahl_KHKF == 0)
                    || (schv_Aufwand_Groß_KF > 0 && schv_Anzahl_Groß_KF <= 0)
                    || (schv_Dauer == 0 && schv_Anzahl_Groß_KF > 0)
                    || (schv_Anzahl_KF > 0 && schv_Aufwand_KF / (schv_Anzahl_KF + 0.000000001) > 50000
                            && schv_Anzahl_Groß_KF == 0)
                    || (schv_Anzahl_Groß_KH + schv_Anzahl_Groß_KF > schv_Anzahl_KHKF && schv_Anzahl_KHKF > 0)) {
                Gesamt_OK = false;
                f(Zeile_schv_anzahl_Groß_KF, Farbe.WIDERSPRUCH);
            } else {
                f(Zeile_schv_anzahl_Groß_KF, Farbe.NORMAL);
            }
        }

        private void konstanzUndSb() {
            // Konstanz von Struktur und Volumen
            fp(Zeile_Konstanz, Farbe.NORMAL);
            Hilfe = Trim(LCase(CStr(Cells(Zeile_Konstanz, Spalte))));
            setze(Zeile_Konstanz, Spalte, Hilfe);
            if (Hilfe.equals("ja") || schv_Dauer == 0) {
                Konstanz = true;
            } else if (Hilfe.equals("nein")) {
                Konstanz = false;
            } else {
                Gesamt_OK = false;
                if (mitPrüfung) {
                    f(Zeile_Konstanz, Hilfe.isEmpty() ? Farbe.ERGAENZEN : Farbe.WIDERSPRUCH);
                }
            }

            // Wachstum bzw. Anzahl Fahrzeuge im Vergangenheitszeitraum
            if (mitPrüfung) {
                String Hilfe_Wachstum = t(Zeile_Wachstum);
                String Hilfe_schv_Fzge = t(Zeile_schv_Fzge);
                if (CStr(Cells(Zeile_Wachstum, Spalte)).startsWith(" ")) {
                    leere(Zeile_Wachstum, Spalte);
                }
                if (CStr(Cells(Zeile_schv_Fzge, Spalte)).startsWith(" ")) {
                    leere(Zeile_schv_Fzge, Spalte);
                }
                if (schv_Dauer == 0) {
                    f(Zeile_Wachstum, Farbe.KEINE_EINGABE);
                    f(Zeile_schv_Fzge, Farbe.KEINE_EINGABE);
                } else if (Konstanz) {
                    Wachstum = IsNumeric(Zeile_Wachstum, Spalte) ? D(Zeile_Wachstum, Spalte) : -1;
                    schv_Fzge = IsNumeric(Zeile_schv_Fzge, Spalte) ? L(Zeile_schv_Fzge, Spalte) : -1;
                    if (!Hilfe_Wachstum.isEmpty() && !Hilfe_schv_Fzge.isEmpty()) {
                        Gesamt_OK = false;
                        f(Zeile_Wachstum, Farbe.WIDERSPRUCH);
                        f(Zeile_schv_Fzge, Farbe.WIDERSPRUCH);
                    } else if (Hilfe_Wachstum.isEmpty() && Hilfe_schv_Fzge.isEmpty()) {
                        Gesamt_OK = false;
                        f(Zeile_Wachstum, Farbe.ERGAENZEN);
                        f(Zeile_schv_Fzge, Farbe.GGF_EINGEBEN);
                    } else if ((Wachstum <= -1 || Wachstum > 10) && Hilfe_schv_Fzge.isEmpty()) {
                        Gesamt_OK = false;
                        f(Zeile_Wachstum, Farbe.WIDERSPRUCH);
                        f(Zeile_schv_Fzge, Farbe.GGF_EINGEBEN);
                    } else if (Hilfe_Wachstum.isEmpty() && schv_Fzge < 4) {
                        Gesamt_OK = false;
                        f(Zeile_Wachstum, Farbe.GGF_EINGEBEN);
                        f(Zeile_schv_Fzge, Farbe.WIDERSPRUCH);
                    } else if (!Hilfe_Wachstum.isEmpty()) {
                        f(Zeile_Wachstum, Farbe.NORMAL);
                        f(Zeile_schv_Fzge, Farbe.KEINE_EINGABE);
                    } else if (schv_Fzge > 0) {
                        f(Zeile_Wachstum, Farbe.KEINE_EINGABE);
                        f(Zeile_schv_Fzge, Farbe.NORMAL);
                    } else {
                        throw Fatal_Error("Gesamtflotte_einlesen: Wachstum");
                    }
                } else {
                    f(Zeile_Wachstum, Farbe.KEINE_EINGABE);
                    f(Zeile_schv_Fzge, Farbe.KEINE_EINGABE);
                    if (!Hilfe_Wachstum.isEmpty()) {
                        Gesamt_OK = false;
                        f(Zeile_Wachstum, Farbe.WIDERSPRUCH);
                    }
                    if (!Hilfe_schv_Fzge.isEmpty()) {
                        Gesamt_OK = false;
                        f(Zeile_schv_Fzge, Farbe.WIDERSPRUCH);
                    }
                }
            }

            // Luecke
            if (mitPrüfung) {
                Hilfe = t(Zeile_Lücke);
                double Lücke = IsNumeric(Zeile_Lücke, Spalte) ? D(Zeile_Lücke, Spalte) : -1;
                if (schv_Dauer == 0 || (Konstanz && (Wachstum == 0 || schv_Fzge > 0))) {
                    f(Zeile_Lücke, Farbe.KEINE_EINGABE);
                } else if (Konstanz && Hilfe.isEmpty()) {
                    Gesamt_OK = false;
                    f(Zeile_Lücke, Farbe.ERGAENZEN);
                } else if (Konstanz && (Lücke < 0 || Lücke > 24)) {
                    Gesamt_OK = false;
                    f(Zeile_Lücke, Farbe.WIDERSPRUCH);
                } else if (Konstanz && Wachstum > -1) {
                    f(Zeile_Lücke, Farbe.NORMAL);
                } else if (!Konstanz && Lücke == 0) {
                    f(Zeile_Lücke, Farbe.KEINE_EINGABE);
                } else if (!Konstanz && Lücke != 0) {
                    Gesamt_OK = false;
                    f(Zeile_Lücke, Farbe.WIDERSPRUCH);
                }
            }

            // Konstanz der Selbstbeteiligungen
            fp(Zeile_sbKonstanz, Farbe.NORMAL);
            Hilfe = Trim(LCase(CStr(Cells(Zeile_sbKonstanz, Spalte))));
            setze(Zeile_sbKonstanz, Spalte, Hilfe);
            if (Hilfe.equals("ja") || schv_Dauer == 0) {
                SBKonstanz = true;
            } else if (Hilfe.equals("nein")) {
                SBKonstanz = false;
            } else {
                Gesamt_OK = false;
                if (mitPrüfung) {
                    f(Zeile_sbKonstanz, Hilfe.isEmpty() ? Farbe.ERGAENZEN : Farbe.WIDERSPRUCH);
                }
            }

            DSBKH = durchschnittsSb(Zeile_DSBKH);
            DSBKV = durchschnittsSb(Zeile_DSBKV);
            DSBKT = durchschnittsSb(Zeile_DSBKT);

            // Darstellung der Selbstbeteiligungen
            if (T(Zeile_SBDarstellung, Spalte).equals("automatisch")) {
                SBMehrheit = true;
                if (mitPrüfung) {
                    f(Zeile_SBDarstellung, Farbe.NORMAL);
                    farbeBereich(Zeile_SBKH1, Spalte, Zeile_SBKH1 + 12, Spalte, Farbe.KEINE_EINGABE);
                }
            } else if (T(Zeile_SBDarstellung, Spalte).equals("manuell")) {
                SBMehrheit = false;
                fp(Zeile_SBDarstellung, Farbe.NORMAL);
                for (int j = 1; j <= 13; j++) {
                    if (j > 1) {
                        Hilfe_last = Hilfe2;
                    }
                    int z = Zeile_SBKH1 - 1 + j;
                    fp(z, Farbe.NORMAL);
                    if (T(z, Spalte).isEmpty()) {
                        Hilfe2 = -1;
                    } else if (!IsNumeric(z, Spalte)) {
                        if (mitPrüfung) {
                            f(z, Farbe.WIDERSPRUCH);
                            Gesamt_OK = false;
                        } else {
                            throw Fatal_Error("Gesamtflotte_einlesen: SB manuell");
                        }
                    } else {
                        Hilfe2 = L(z, Spalte);
                        if (Hilfe2 <= 0) {
                            Hilfe2 = 0;
                        } else if (Hilfe2 <= 150) {
                            Hilfe2 = 150;
                        } else if (Hilfe2 <= 200) {
                            Hilfe2 = 200;
                        } else if (Hilfe2 <= 300) {
                            Hilfe2 = 300;
                        } else if (Hilfe2 <= 400) {
                            Hilfe2 = 400;
                        } else if (Hilfe2 <= 500) {
                            Hilfe2 = 500;
                        } else if (Hilfe2 <= 750) {
                            Hilfe2 = 750;
                        } else if (Hilfe2 <= 1000) {
                            Hilfe2 = 1000;
                        } else if (Hilfe2 <= 1500) {
                            Hilfe2 = 1500;
                        } else if (Hilfe2 <= 2500) {
                            Hilfe2 = 2500;
                        } else if (Hilfe2 <= 5000) {
                            Hilfe2 = 5000;
                        } else {
                            Hilfe2 = 10000;
                        }
                    }
                    if (j <= 2) {
                        Hilfe2 = Math.min(Hilfe2, 2500);
                    }
                    if (j == 4 || j == 6 || j == 8 || j == 10) {
                        if ((Hilfe2 == -1 && Hilfe_last >= 0) || (Hilfe_last == -1 && Hilfe2 >= 0)) {
                            if (mitPrüfung) {
                                Gesamt_OK = false;
                                farbeBereich(Zeile_SBKH1 - 2 + j, Spalte, Zeile_SBKH1 - 1 + j, Spalte,
                                        Farbe.WIDERSPRUCH);
                            } else {
                                throw Fatal_Error("Gesamtflotte_einlesen: SB manuell KV/KT");
                            }
                        }
                        if (Hilfe_last >= 0) {
                            Hilfe2 = Math.min(Hilfe2, Hilfe_last);
                        }
                    }
                    if (Hilfe2 >= 0) {
                        setze(z, Spalte, Hilfe2);
                    }
                    if (j <= 2) {
                        SBStufe[1][3][j] = Hilfe2;
                    } else if (j <= 10) {
                        if (j == 3 || j == 5 || j == 7 || j == 9) {
                            SBStufe[2][2][(int) Int((j - 1) / 2.0)] = Hilfe2;
                        } else {
                            SBStufe[2][3][(int) Int(j / 2.0) - 1] = Hilfe2;
                        }
                    } else {
                        SBStufe[3][3][j - 10] = Hilfe2;
                    }
                }
            } else {
                if (mitPrüfung) {
                    f(Zeile_SBDarstellung, Farbe.WIDERSPRUCH);
                } else {
                    throw Fatal_Error("Gesamtflotte_einlesen: SB-Darstellung");
                }
            }
        }

        /** Durchschnittliche SB (Zeilen 56-58); nutzt wie das Original die Variable Hilfe (SB-Konstanz-Eingabe). */
        private double durchschnittsSb(int zeile) {
            double wert = D(zeile, Spalte);
            if (mitPrüfung) {
                if (t(zeile).isEmpty()) {
                    if (SBKonstanz) {
                        f(zeile, Farbe.KEINE_EINGABE);
                    } else {
                        Gesamt_OK = false;
                        f(zeile, Hilfe.isEmpty() ? Farbe.GGF_EINGEBEN : Farbe.ERGAENZEN);
                    }
                } else if (!IsNumeric(zeile, Spalte) || wert < 0 || wert > 10000) {
                    Gesamt_OK = false;
                    f(zeile, Farbe.WIDERSPRUCH);
                } else {
                    f(zeile, Farbe.NORMAL);
                }
            }
            return wert;
        }

        private void abschluss() {
            if (Gesamt_OK) {
                get_Faktor_PLZ(PLZ_Zeile);
                for (int Sparte = 1; Sparte <= 3; Sparte++) {
                    holfaktor(Sparte, "Branche", Branche, "");
                    for (int j = 1; j <= AnzFaktoren; j++) {
                        Faktor_Branche[Sparte][j] = Faktor[j];
                    }
                    holfaktor(Sparte, "lsv", LSV, "");
                    for (int j = 1; j <= AnzFaktoren; j++) {
                        Faktor_LSV[Sparte][j] = Faktor[j];
                    }
                    if (Sparte == 1) {
                        holfaktor(1, "deckkh", deckKH, "");
                        for (int j = 1; j <= AnzFaktoren; j++) {
                            Faktor_deckkh[j] = Faktor[j];
                        }
                    }
                    if (schv_Dauer == 5) {
                        Zeitraum = 5;
                    } else if (schv_Dauer < 5) {
                        Zeitraum = (long) Int(schv_Dauer) + 1;
                    } else {
                        throw Fatal_Error("Gesamtflotte_einlesen: Zeitraum");
                    }
                    holfaktor(Sparte, "PenZeitr", Zeitraum, "");
                    for (int j = 1; j <= AnzFaktoren; j++) {
                        Faktor_PenZeitr[Sparte][j] = Faktor[j];
                    }
                }
            }
            if (mitPrüfung) {
                letzteGesamtpruefungOk = Gesamt_OK;
                if (Gesamt_OK) {
                    if (Konstanz) {
                        if (!Underwriter) {
                            MsgBox("Deine Angaben zur Gesamt-Flotte sind vollständig und widerspruchsfrei. "
                                    + "Du wirst weitergeleitet zur Eingabe der Einzelfahrzeuge.",
                                    vbInformation + vbOKOnly, "Flottenrechner-Navigator");
                        }
                    } else {
                        MsgBox("Deine Angaben zur Gesamt-Flotte sind bis jetzt widerspruchsfrei. "
                                + "Du wirst nun weitergeleitet zum Eingabe-Blatt über Bestands-Struktur "
                                + "und -Volumen im Vergangengheits-Zeitraum.", vbInformation + vbOKOnly,
                                "Flottenrechner-Navigator");
                    }
                } else {
                    MsgBox("Deine Angaben zur Gesamt-Flotte sind unvollständig oder widersprüchlich. "
                            + "Bitte ergänze oder korrigiere sie (Tipp: Färbungen beachten).",
                            vbCritical + vbOKOnly, "Flottenrechner-Navigator");
                }
            }
            if (!mitPrüfung && !Gesamt_OK) {
                throw Fatal_Error("Gesamtflotte_einlesen: Gesamt_OK = False");
            }
        }
    }

    /** {@code Underwriter_schreibenlesen}: im Original User-ID-Listen, hier aus der Berechtigung (TAR-19). */
    void Underwriter_schreibenlesen() {
        Underwriter_eng = berechtigung.underwriterEng();
        Underwriter = berechtigung.underwriter();
    }

    // ---- VBA-Textfunktionen ----

    static String links(String s, int n) {
        return s.length() <= n ? s : s.substring(0, n);
    }

    static String rechts(String s, int n) {
        return s.length() <= n ? s : s.substring(s.length() - n);
    }

    /** {@code Int(Val(Right$(Left$(Hilfe, pos), 1)))} */
    static long ziffer(String s, int pos) {
        return (long) Int(val(rechts(links(s, pos), 1)));
    }

    /** VBA {@code Val}: fuehrende Zahl (Dezimalpunkt), Leerzeichen werden ignoriert. */
    static double val(String s) {
        String t = s.replace(" ", "").replace("\t", "");
        int i = 0;
        if (i < t.length() && (t.charAt(i) == '+' || t.charAt(i) == '-')) {
            i++;
        }
        while (i < t.length() && (Character.isDigit(t.charAt(i)) || t.charAt(i) == '.')) {
            i++;
        }
        String z = t.substring(0, i);
        int p = z.indexOf('.');
        if (p >= 0 && z.indexOf('.', p + 1) >= 0) {
            z = z.substring(0, z.indexOf('.', p + 1));
        }
        try {
            return z.isEmpty() || z.equals("+") || z.equals("-") || z.equals(".") ? 0 : Double.parseDouble(z);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** {@code IsDate(Zellwert)}: Datumszellen liefern im Port eine Seriennummer oder Text "TT.MM.JJJJ". */
    static boolean istDatum(Object v) {
        if (v instanceof Double d) {
            return d >= 1 && d < 2958466; // Excel-Datumszellen sind Seriennummern
        }
        if (v instanceof String s) {
            return s.trim().matches("\\d{1,2}\\.\\d{1,2}\\.\\d{2,4}");
        }
        return false;
    }

    static double datumWert(Object v) {
        if (v instanceof Double d) {
            return d;
        }
        if (v instanceof String s && istDatum(s)) {
            String[] t = s.trim().split("\\.");
            int jahr = Integer.parseInt(t[2]);
            if (jahr < 100) {
                jahr += jahr < 30 ? 2000 : 1900;
            }
            return java.time.LocalDate.of(jahr, Integer.parseInt(t[1]), Integer.parseInt(t[0])).toEpochDay()
                    - java.time.LocalDate.of(1899, 12, 30).toEpochDay();
        }
        if (v == null) {
            return 0;
        }
        return Vba.dbl(v);
    }

    /** {@code Year(Datum)} */
    static int jahr(double serial) {
        return java.time.LocalDate.of(1899, 12, 30).plusDays((long) Math.floor(serial)).getYear();
    }

    /** {@code Format(Datum, "dd.mm.yyyy")} bzw. {@code CStr(Datum)} */
    static String datumText(double serial) {
        java.time.LocalDate d = java.time.LocalDate.of(1899, 12, 30).plusDays((long) Math.floor(serial));
        return String.format("%02d.%02d.%04d", d.getDayOfMonth(), d.getMonthValue(), d.getYear());
    }
}

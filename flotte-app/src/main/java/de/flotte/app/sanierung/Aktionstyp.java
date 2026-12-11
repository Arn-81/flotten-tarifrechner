package de.flotte.app.sanierung;

import java.util.Arrays;
import java.util.Optional;

/**
 * Aktionstyp einer Massnahme (bisher AdminAktion 1 bis 8). Die fachliche Wirkung haengt an Eigenschaften statt an
 * Aktionsnamen oder IDs im Code (Analyse 4.5 und 7.1, Regeln SAN-02, MAIL-01, MAIL-03).
 *
 * <p>{@code folgeOhneRueckmeldung}: was nach Ablauf der Frist ohne Rueckmeldung vorgeschlagen wird. Annahme A-SAN-01
 * (siehe docs/sanierung.md): wie im Access per Massenkuendigung bzw. Erledigen mit den Standardgruenden, jetzt als
 * Vorschlag mit Sammelbestaetigung.
 */
public enum Aktionstyp {
    IBAP_EINFUEHRUNG(1, "IBAP-Ankündigung mit Einführung IBAP", "Einführung iBAP-Klausel",
            false, true, true, Mailart.EINFUEHRUNG_IBAP, "Aktion2_Teil1_Einführung_IBap", Folge.KUENDIGUNG),
    SANIERUNG(2, "Sanierung (IBAP bereits vereinbart)", "Sanierung (iBAP bereits vereinbart)",
            true, false, false, Mailart.NUR_SANIERUNG, "Aktion2_Teil2_Nur_Sanierung_IBAP-vorhanden", Folge.KUENDIGUNG),
    SANIERUNG_MIT_IBAP(3, "Sanierung mit Einführung IBAP", "Sanierung mit Einführung iBAP",
            true, true, false, Mailart.SANIERUNG_MIT_IBAP, "Aktion2_Teil2_Sanierung_mit_Einführung_IBAP",
            Folge.KUENDIGUNG),
    BAP(4, "BAP", "Beitragsanpassung (BAP)", true, false, false, null, null, Folge.UMSETZUNG),
    IBAP_ANKUENDIGUNG(5, "IBAP-Ankündigung (IBAP bereits vereinbart)", "Beitragsanpassung nach iBAP (Klausel vorhanden)",
            false, false, true, null, null, Folge.UMSETZUNG),
    SANIERUNG_2023(6, "Sanierung nur 2023", "Sanierung (nur 2023)", true, false, false, null, null, Folge.KEINE),
    KEINE_AKTION(7, "keine Aktion", "Keine Aktion", false, false, false, null, null, Folge.KEINE),
    SAMMELABRECHNUNG(8, "Sammelabrechnung", "Umstellung auf Sammelabrechnung", false, false, false, null, null,
            Folge.KEINE);

    /** Folge nach Fristablauf ohne Rueckmeldung. */
    public enum Folge { KUENDIGUNG, UMSETZUNG, KEINE }

    /** Mailvorlage der aktionsspezifischen Vermittler-Mail (MAIL-01). */
    public enum Mailart { EINFUEHRUNG_IBAP, NUR_SANIERUNG, SANIERUNG_MIT_IBAP }

    private final int code;
    private final String altsystemText;
    private final String bezeichnung;
    private final boolean sanierung;
    private final boolean ibapKlausel;
    private final boolean ibapUmsetzung;
    private final Mailart mailart;
    private final String anlagenOrdner;
    private final Folge folge;

    Aktionstyp(int code, String altsystemText, String bezeichnung, boolean sanierung, boolean ibapKlausel,
               boolean ibapUmsetzung, Mailart mailart, String anlagenOrdner, Folge folge) {
        this.code = code;
        this.altsystemText = altsystemText;
        this.bezeichnung = bezeichnung;
        this.sanierung = sanierung;
        this.ibapKlausel = ibapKlausel;
        this.ibapUmsetzung = ibapUmsetzung;
        this.mailart = mailart;
        this.anlagenOrdner = anlagenOrdner;
        this.folge = folge;
    }

    /** Nummer im Altsystem (AdminAktionId). */
    public int code() { return code; }

    /** Text wie im Altsystem; so erwartet ihn Bot Sandra im Feld „Aktion“. */
    public String altsystemText() { return altsystemText; }

    /** Klartext fuer die Oberflaeche. */
    public String bezeichnung() { return bezeichnung; }

    /** Bereich Sanierung/BAP ist fachlich aktiv (SAN-02). */
    public boolean sanierung() { return sanierung; }

    /** Bereich iBAP-Klausel ist fachlich aktiv („mit Einfuehrung iBAP“). */
    public boolean ibapKlausel() { return ibapKlausel; }

    /** Bereich iBAP-Umsetzung ist fachlich aktiv. */
    public boolean ibapUmsetzung() { return ibapUmsetzung; }

    public boolean aktiv(Bereich b) {
        return switch (b) {
            case SANIERUNG -> sanierung;
            case IBAP_KLAUSEL -> ibapKlausel;
            case IBAP_UMSETZUNG -> ibapUmsetzung;
        };
    }

    /** Vorlage der aktionsspezifischen Mail; null = keine Einzelmail (nur Erstinformation). */
    public Mailart mailart() { return mailart; }

    /** Unterordner der Mailanlagen je Jahr (MAIL-03). */
    public String anlagenOrdner() { return anlagenOrdner; }

    public Folge folge() { return folge; }

    /** Der Kunde muss zustimmen (Nachtrag zur Unterschrift), d. h. es gibt eine Rueckmeldefrist. */
    public boolean zustimmungNoetig() { return mailart != null; }

    public static Optional<Aktionstyp> ausCode(int code) {
        return Arrays.stream(values()).filter(a -> a.code == code).findFirst();
    }

    /** Erkennt Code, Namen, Altsystem-Text oder Klartext (fuer den AKK-Import). */
    public static Optional<Aktionstyp> erkennen(String s) {
        if (s == null || s.isBlank()) {
            return Optional.empty();
        }
        String t = s.trim();
        if (t.matches("\\d+(\\.0+)?")) {
            return ausCode((int) Double.parseDouble(t));
        }
        return Arrays.stream(values()).filter(a -> a.name().equalsIgnoreCase(t)
                || a.altsystemText.equalsIgnoreCase(t) || a.bezeichnung.equalsIgnoreCase(t)).findFirst();
    }
}

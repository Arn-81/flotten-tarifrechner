package de.flotte.app.angebot;

/**
 * Status einer Anfrage (Werteliste tbl_Status der AnbahnungsDB, Nummern in {@link #code()}). Uebergaenge haengen
 * an den Pflichtdaten des Zielstatus, nicht an einer festen Reihenfolge (G-02, siehe {@link #erreichbar}).
 */
public enum AnfrageStatus {
    EINGEGANGEN(1, "Eingegangen", "Angebotsanfrage eingegangen", false, Phase.EINGANG, AmZug.WIR),
    DATEN_ANGEFORDERT(2, "Daten angefordert", "fehlende Daten angefordert", false, Phase.KLAEREN, AmZug.WARTEN),
    ANGEBOT_ABGEGEBEN(3, "Angebot abgegeben", "Angebot abgegeben", false, Phase.ABGEGEBEN, AmZug.WARTEN),
    ABGABE_ABGELEHNT(4, "Kein Angebot (von uns abgelehnt)", "Abgabe Angebot abgelehnt", true, Phase.ERGEBNIS, AmZug.NEUTRAL),
    ANGENOMMEN(5, "Angenommen", "Angebot angenommen", true, Phase.ERGEBNIS, AmZug.GEWONNEN),
    NICHT_ANGENOMMEN(6, "Vom Kunden abgelehnt", "Angebot nicht angenommen", true, Phase.ERGEBNIS, AmZug.VERLOREN),
    KEINE_RUECKMELDUNG(7, "Keine Rückmeldung", "keine Rückmeldung", false, Phase.ABGEGEBEN, AmZug.WARTEN),
    DATENSATZ_ANGELEGT(8, "Importiert", " Datensatz angelegt", false, Phase.EINGANG, AmZug.NEUTRAL);

    /** Phase im Ablauf (fuer die Phasenleiste). */
    public enum Phase { EINGANG, KLAEREN, ABGEGEBEN, ERGEBNIS }

    /** Wer am Zug ist (Farbe in der Oberflaeche). */
    public enum AmZug { WIR, WARTEN, GEWONNEN, VERLOREN, NEUTRAL }

    private final int code;
    private final String bezeichnung;
    private final String excelText;
    private final boolean abschliessend;
    private final Phase phase;
    private final AmZug amZug;

    AnfrageStatus(int code, String bezeichnung, String excelText, boolean abschliessend, Phase phase, AmZug amZug) {
        this.code = code;
        this.bezeichnung = bezeichnung;
        this.excelText = excelText;
        this.abschliessend = abschliessend;
        this.phase = phase;
        this.amZug = amZug;
    }

    /** Text wie in der Auswahlliste des Excel-Rechners (Zelle B95) und der AnbahnungsDB. */
    public String excelText() { return excelText; }
    public Phase phase() { return phase; }
    public AmZug amZug() { return amZug; }

    public int code() { return code; }
    public String bezeichnung() { return bezeichnung; }
    public boolean abschliessend() { return abschliessend; }

    /**
     * Ob von hier nach {@code ziel} gewechselt werden darf (G-02). Es gibt keine feste Reihenfolge: ob die Daten fuer
     * den Zielstatus reichen, pruefen die Regeln ANB-01 bis ANB-08. Fest sind nur diese Punkte:
     * <ul>
     *   <li>„Datensatz angelegt“ ist nur Anfangsstatus (Altdatenimport), kein Ziel.</li>
     *   <li>Gleicher Status nur bei „Angebot abgegeben“ (ueberarbeitetes Angebot erneut abgegeben).</li>
     *   <li>Rueckmeldungsstatus (angenommen, nicht angenommen, keine Rueckmeldung) erst, wenn die Anfrage
     *       schon einmal „Angebot abgegeben“ war.</li>
     * </ul>
     * Das Verlassen eines abschliessenden Status (Wiedereroeffnen) regelt {@code AnfrageDienst}.
     */
    public boolean erreichbar(AnfrageStatus ziel, boolean warAbgegeben) {
        if (ziel == DATENSATZ_ANGELEGT) {
            return false;
        }
        if (ziel == this) {
            return this == ANGEBOT_ABGEGEBEN;
        }
        return !ziel.rueckmeldung() || warAbgegeben;
    }

    /** Status, der eine Rueckmeldung auf ein abgegebenes Angebot beschreibt. */
    public boolean rueckmeldung() {
        return this == ANGENOMMEN || this == NICHT_ANGENOMMEN || this == KEINE_RUECKMELDUNG;
    }

    /** Status vor Abgabe eines Angebots (Regeln ANB-03, ANB-08). */
    public boolean vorAbgabe() {
        return this == EINGEGANGEN || this == DATEN_ANGEFORDERT || this == DATENSATZ_ANGELEGT;
    }
}

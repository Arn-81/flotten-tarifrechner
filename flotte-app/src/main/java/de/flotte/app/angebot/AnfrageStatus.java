package de.flotte.app.angebot;

/**
 * Status einer Anfrage (Werteliste tbl_Status der AnbahnungsDB, Nummern in {@link #code()}). Uebergaenge haengen
 * an den Pflichtdaten des Zielstatus, nicht an einer festen Reihenfolge (G-02, siehe {@link #erreichbar}).
 */
public enum AnfrageStatus {
    EINGEGANGEN(1, "Angebotsanfrage eingegangen", false),
    DATEN_ANGEFORDERT(2, "fehlende Daten angefordert", false),
    ANGEBOT_ABGEGEBEN(3, "Angebot abgegeben", false),
    ABGABE_ABGELEHNT(4, "Abgabe Angebot abgelehnt", true),
    ANGENOMMEN(5, "Angebot angenommen", true),
    NICHT_ANGENOMMEN(6, "Angebot nicht angenommen", true),
    KEINE_RUECKMELDUNG(7, "keine Rückmeldung", false),
    DATENSATZ_ANGELEGT(8, "Datensatz angelegt", false);

    private final int code;
    private final String bezeichnung;
    private final boolean abschliessend;

    AnfrageStatus(int code, String bezeichnung, boolean abschliessend) {
        this.code = code;
        this.bezeichnung = bezeichnung;
        this.abschliessend = abschliessend;
    }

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

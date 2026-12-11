package de.flotte.app.sanierung;

/**
 * Status einer Massnahme (bisher AdminStatus 1 bis 5). Die Anzeige nennt, wer am Zug ist; in der Datenbank steht
 * der Name.
 */
public enum MassnahmeStatus {
    OFFEN(1, "Offen", "Vorbereiten"),
    IN_BEARBEITUNG(2, "In Bearbeitung", "Vorbereiten"),
    WEITERGABE_VERTRIEB(3, "Beim Vermittler", "Vermittler informiert"),
    ERLEDIGT(4, "Erledigt", "Entschieden"),
    GESCHLOSSEN(5, "Geschlossen", "Abgeschlossen");

    private final int code;
    private final String bezeichnung;
    private final String phase;

    MassnahmeStatus(int code, String bezeichnung, String phase) {
        this.code = code;
        this.bezeichnung = bezeichnung;
        this.phase = phase;
    }

    public int code() { return code; }

    public String bezeichnung() { return bezeichnung; }

    public String phase() { return phase; }

    /** Status, in denen fachliche Werte noch geaendert werden duerfen (SAN-07: keine Neuberechnung bei Erledigt). */
    public boolean bearbeitbar() {
        return this == OFFEN || this == IN_BEARBEITUNG || this == WEITERGABE_VERTRIEB;
    }
}

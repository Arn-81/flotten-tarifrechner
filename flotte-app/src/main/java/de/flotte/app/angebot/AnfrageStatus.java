package de.flotte.app.angebot;

import java.util.EnumSet;
import java.util.Set;

/**
 * Status einer Anfrage (Werteliste tbl_Status der AnbahnungsDB, Nummern in {@link #code()}). Die erlaubten
 * Uebergaenge folgen dem Statusmodell der Analyse (Kap. 5.1); im Altsystem waren sie nicht erzwungen.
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

    /** Status, in die von hier aus gewechselt werden darf. */
    public Set<AnfrageStatus> nachfolger() {
        return switch (this) {
            case DATENSATZ_ANGELEGT -> EnumSet.of(EINGEGANGEN, DATEN_ANGEFORDERT, ANGEBOT_ABGEGEBEN, ABGABE_ABGELEHNT);
            case EINGEGANGEN -> EnumSet.of(DATEN_ANGEFORDERT, ANGEBOT_ABGEGEBEN, ABGABE_ABGELEHNT);
            case DATEN_ANGEFORDERT -> EnumSet.of(EINGEGANGEN, ANGEBOT_ABGEGEBEN, ABGABE_ABGELEHNT);
            // Ein ueberarbeitetes Angebot kann erneut abgegeben werden
            case ANGEBOT_ABGEGEBEN -> EnumSet.of(ANGEBOT_ABGEGEBEN, ANGENOMMEN, NICHT_ANGENOMMEN, KEINE_RUECKMELDUNG);
            case KEINE_RUECKMELDUNG -> EnumSet.of(ANGEBOT_ABGEGEBEN, ANGENOMMEN, NICHT_ANGENOMMEN);
            case ABGABE_ABGELEHNT, ANGENOMMEN, NICHT_ANGENOMMEN -> EnumSet.noneOf(AnfrageStatus.class);
        };
    }

    /** Status vor Abgabe eines Angebots (Regeln ANB-03, ANB-08). */
    public boolean vorAbgabe() {
        return this == EINGEGANGEN || this == DATEN_ANGEFORDERT || this == DATENSATZ_ANGELEGT;
    }
}

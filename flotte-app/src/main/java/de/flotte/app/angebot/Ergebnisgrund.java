package de.flotte.app.angebot;

import java.util.Arrays;
import java.util.List;

/**
 * Grund fuer ein verlorenes oder nicht abgegebenes Angebot als feste Auswahl statt Freitext (Idee 5 der Analyse,
 * Gewinn- und Verlustanalyse). Optional beim Statuswechsel nach „Vom Kunden abgelehnt“ bzw. „Kein Angebot“.
 */
public enum Ergebnisgrund {
    PREIS(AnfrageStatus.NICHT_ANGENOMMEN, "Preis zu hoch"),
    WETTBEWERBER(AnfrageStatus.NICHT_ANGENOMMEN, "Wettbewerber bevorzugt"),
    DECKUNG(AnfrageStatus.NICHT_ANGENOMMEN, "Deckung oder Bedingungen passen nicht"),
    BLEIBT_BEIM_VORVERSICHERER(AnfrageStatus.NICHT_ANGENOMMEN, "Kunde bleibt beim Vorversicherer"),
    KEINE_ENTSCHEIDUNG(AnfrageStatus.NICHT_ANGENOMMEN, "Kunde hat sich nicht entschieden"),
    RISIKO(AnfrageStatus.ABGABE_ABGELEHNT, "Risiko nicht zeichenbar"),
    SCHADENVERLAUF(AnfrageStatus.ABGABE_ABGELEHNT, "Schadenverlauf zu schlecht"),
    DATEN_FEHLEN(AnfrageStatus.ABGABE_ABGELEHNT, "Daten nicht vollständig geliefert"),
    SONSTIGES(null, "Sonstiges");

    private final AnfrageStatus status;
    private final String bezeichnung;

    Ergebnisgrund(AnfrageStatus status, String bezeichnung) {
        this.status = status;
        this.bezeichnung = bezeichnung;
    }

    public String bezeichnung() { return bezeichnung; }

    /** Status, zu dem der Grund passt; null = zu beiden. */
    public AnfrageStatus status() { return status; }

    /** Status, bei denen ein Grund erfasst wird. */
    public static boolean brauchtGrund(AnfrageStatus s) {
        return s == AnfrageStatus.NICHT_ANGENOMMEN || s == AnfrageStatus.ABGABE_ABGELEHNT;
    }

    public static List<Ergebnisgrund> fuer(AnfrageStatus s) {
        return Arrays.stream(values()).filter(g -> g.status == null || g.status == s).toList();
    }
}

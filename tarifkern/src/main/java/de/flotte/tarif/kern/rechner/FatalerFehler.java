package de.flotte.tarif.kern.rechner;

/**
 * Entspricht {@code Fatal_Error} im Original: ein Zustand, der laut Entwicklern "niemals passieren sollte". Das
 * Original beendet das Makro sofort ({@code End}); der Port bricht die Berechnung mit dieser Ausnahme ab.
 */
public class FatalerFehler extends RuntimeException {

    private final String stelle;

    public FatalerFehler(String stelle) {
        super("Fataler Fehler im Rechenkern (Stelle im Original: " + stelle + ")");
        this.stelle = stelle;
    }

    /** Prozedur/Abschnitt des Originals, in dem der Fehler ausgeloest wurde. */
    public String stelle() {
        return stelle;
    }
}

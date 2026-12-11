package de.flotte.tarif.kern.rechner;

/**
 * Beantwortet die Ja/Nein-Rueckfragen ({@code MsgBox ... vbYesNo}) des Originals. Der Rechenkern zeigt keine
 * Dialoge; die Antworten kommen aus der Anfrage (siehe {@code Bestaetigungen}).
 */
@FunctionalInterface
public interface Antwortgeber {

    /**
     * @param frage Kennung der Rueckfrage (stabil, siehe {@link Rueckfrage})
     * @param text  Text der Rueckfrage wie im Original
     * @return true = "Ja", false = "Nein"
     */
    boolean antwort(Rueckfrage frage, String text);

    /** Alle Rueckfragen des Originals, die eine Ja/Nein-Antwort erwarten. */
    enum Rueckfrage {
        /** Violette Zeilen (Rahmenpolice): "Moechtest du deine Eingaben nochmal aendern?" */
        RAHMENPOLICE_EINGABEN_AENDERN,
        /** Plausibilitaet Werk-/Gueterverkehr bzw. Lfw-Arten im Verhaeltnis zur Branche */
        PLAUSIBILITAET_BRANCHE,
        /** Einverstaendnis zur Datenuebertragung in den Host (Original verlangt "Ja") */
        DATENUEBERTRAGUNG,
        /** Sonstige Ja/Nein-Fragen */
        SONSTIGE
    }
}

package de.flotte.tarif.kern.api;

/**
 * Antworten auf die Rueckfragen des Originals, die dort per Dialog gestellt werden.
 *
 * @param rahmenpoliceAbweichungUebernehmen Frage "Moechtest du deine Eingaben nochmal aendern?" bei violetten
 *        Zeilen: true = weiterrechnen ohne Rahmenpolicen-konformes Output-Blatt (Antwort "Nein" im Original)
 * @param plausibilitaetsHinweiseBestaetigen Rueckfragen zu Werk-/Gueterverkehr je Branche: true = "Ja, Angaben
 *        sind korrekt"
 * @param volumenKontrolleBestaetigt Kontrolle von Volumen und Struktur der Schadenvergangenheit (Blatt
 *        VolumenKontrolle) als bestaetigt behandeln
 */
public record Bestaetigungen(boolean rahmenpoliceAbweichungUebernehmen, boolean plausibilitaetsHinweiseBestaetigen,
                             boolean volumenKontrolleBestaetigt) {

    public static Bestaetigungen standard() {
        return new Bestaetigungen(true, true, true);
    }
}

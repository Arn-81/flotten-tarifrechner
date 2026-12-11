package de.flotte.tarif.kern.api;

/**
 * Rechte des Anwenders fuer eine Berechnung. Ersetzt die im Original fest codierten User-ID-Listen und das
 * Kennwort der Backoffice-Version (Regel TAR-19). Welche Rolle welche Rechte bekommt, ist Konfiguration
 * (siehe {@code RollenKonfiguration}).
 *
 * @param benutzerId          wird wie im Original als "User-ID des Angebots-Erstellers" eingetragen
 * @param underwriter         verschlankte Navigation (im Original: Underwriter-Liste); beeinflusst nur Meldungen
 * @param underwriterEng      Underwriter im engeren Sinne: darf Migrationsnachlaesse verwenden; einige
 *                            Angaben fuer die Angebotsdatenbank sind dann keine Pflichtfelder
 * @param erweiterteVersion   "UWKB-Version" (Kennwort Backoffice): hoehere Nachlassgrenzen, Fahrzeug-Nachlass,
 *                            Honorarmakler-Nachlass
 * @param supervisor          "Supervisor-Version": hoechste Nachlassgrenze (impliziert erweiterteVersion)
 * @param aoBerechtigt        darf mit Rahmenpolice "AON" rechnen (im Original: zwei fest hinterlegte Namen)
 */
public record Berechtigung(String benutzerId, boolean underwriter, boolean underwriterEng, boolean erweiterteVersion,
                           boolean supervisor, boolean aoBerechtigt) {

    public static Berechtigung standard(String benutzerId) {
        return new Berechtigung(benutzerId, false, false, false, false, false);
    }
}

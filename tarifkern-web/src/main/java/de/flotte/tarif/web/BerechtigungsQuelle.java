package de.flotte.tarif.web;

import de.flotte.tarif.kern.api.Berechtigung;

/**
 * Liefert die Rechte fuer eine Berechnung. Die Gesamtanwendung stellt eine eigene Implementierung bereit, die den
 * angemeldeten Benutzer auswertet; ohne eine solche Bean gilt {@link KonfigurierteRollen}.
 */
public interface BerechtigungsQuelle {

    /**
     * @param rolle      vom Aufrufer gewuenschte Rolle (kann ignoriert werden)
     * @param benutzerId vom Aufrufer genannte Benutzerkennung (kann ignoriert werden)
     * @throws IllegalArgumentException wenn die Rolle unbekannt oder nicht erlaubt ist
     */
    Berechtigung berechtigung(String rolle, String benutzerId);

    /** Ob die Rolle in {@code GET /api/rollen} erscheint. */
    default boolean rolleSichtbar(String rolle) {
        return true;
    }
}

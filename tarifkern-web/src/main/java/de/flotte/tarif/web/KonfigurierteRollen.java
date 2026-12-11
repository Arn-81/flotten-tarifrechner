package de.flotte.tarif.web;

import de.flotte.tarif.kern.api.Berechtigung;

/** Rolle aus der Anfrage, Rechte aus {@code tarifrechner.rollen}. Nur fuer den eigenstaendigen Rechner (Test/Abnahme). */
public class KonfigurierteRollen implements BerechtigungsQuelle {

    private final TarifrechnerEigenschaften eigenschaften;

    public KonfigurierteRollen(TarifrechnerEigenschaften eigenschaften) {
        this.eigenschaften = eigenschaften;
    }

    @Override
    public Berechtigung berechtigung(String rolle, String benutzerId) {
        return berechtigung(eigenschaften, rolle, benutzerId);
    }

    /** Uebersetzt eine konfigurierte Rolle in die Berechtigung des Rechenkerns. */
    public static Berechtigung berechtigung(TarifrechnerEigenschaften eigenschaften, String rolle, String benutzerId) {
        TarifrechnerEigenschaften.Rolle r = eigenschaften.rollen().get(rolle);
        if (r == null) {
            throw new IllegalArgumentException("Unbekannte Rolle: " + rolle);
        }
        return new Berechtigung(benutzerId, r.underwriter(), r.underwriterEng(), r.erweiterteVersion(),
                r.supervisor(), r.aoBerechtigt());
    }
}

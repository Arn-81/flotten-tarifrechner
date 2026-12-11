package de.flotte.app.angebot;

import org.springframework.stereotype.Component;

import de.flotte.app.plattform.AktuellerBenutzer;
import de.flotte.app.plattform.Benutzer;
import de.flotte.tarif.kern.api.Berechtigung;
import de.flotte.tarif.web.BerechtigungsQuelle;
import de.flotte.tarif.web.KonfigurierteRollen;
import de.flotte.tarif.web.TarifrechnerEigenschaften;

/**
 * In der Gesamtanwendung bestimmt der angemeldete Benutzer die Rechte im Rechner, nicht die Oberflaeche. Die vom
 * Aufrufer genannte Rolle und Benutzer-ID werden ignoriert (ersetzt die fest codierten User-ID-Listen, TAR-19).
 */
@Component
public class BenutzerBerechtigung implements BerechtigungsQuelle {

    private final AktuellerBenutzer aktuell;
    private final TarifrechnerEigenschaften tarif;

    public BenutzerBerechtigung(AktuellerBenutzer aktuell, TarifrechnerEigenschaften tarif) {
        this.aktuell = aktuell;
        this.tarif = tarif;
    }

    @Override
    public Berechtigung berechtigung(String rolle, String benutzerId) {
        Benutzer b = aktuell.benutzer();
        return KonfigurierteRollen.berechtigung(tarif, b.getTarifrolle(), b.getKennung());
    }

    @Override
    public boolean rolleSichtbar(String rolle) {
        return rolle.equals(aktuell.benutzer().getTarifrolle());
    }
}

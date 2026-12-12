package de.flotte.app.reporting;

import java.util.Set;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import de.flotte.app.plattform.AktuellerBenutzer;
import de.flotte.app.plattform.AppRolle;
import de.flotte.app.plattform.Benutzer;
import de.flotte.app.plattform.Fehler;
import de.flotte.app.stammdaten.VermittlerRepository;

/**
 * Ermittelt die Sicht des angemeldeten Benutzers. Die Einschraenkung kommt immer vom Server: Fuehrungskraefte und
 * Agenturen koennen keine andere Sicht anfordern. Interne Benutzer duerfen zum Testen eine eingeschraenkte Sicht
 * waehlen („Ansicht als“), bis der Firmen-Login die Zuordnung liefert.
 */
@Component
public class SichtDienst {

    private final AktuellerBenutzer aktuell;
    private final VermittlerRepository vermittler;
    private final ReportingEigenschaften eigenschaften;

    public SichtDienst(AktuellerBenutzer aktuell, VermittlerRepository vermittler,
                       ReportingEigenschaften eigenschaften) {
        this.aktuell = aktuell;
        this.vermittler = vermittler;
        this.eigenschaften = eigenschaften;
    }

    /** @param ansichtAls nur fuer interne Benutzer: {@code orga:<RD/VD>} oder {@code agentur:<Vermittler-ID>} */
    public Sicht ermitteln(String ansichtAls) {
        Benutzer b = aktuell.benutzer();
        Set<AppRolle> r = b.getRollen();
        if (r.contains(AppRolle.AGENTUR)) {
            return agentur(b.getVermittlerId(), false);
        }
        if (r.contains(AppRolle.FUEHRUNG)) {
            if (b.getOrganisationseinheit() == null) {
                throw new AccessDeniedException("Dem Benutzer ist keine RD/VD zugeordnet.");
            }
            return organisation(b.getOrganisationseinheit(), false);
        }
        boolean sanierung = r.contains(AppRolle.SANIERUNG) || r.contains(AppRolle.ADMIN);
        if (ansichtAls != null && !ansichtAls.isBlank()) {
            // Die Testansicht zeigt nie mehr, als der Benutzer selbst sehen darf (Sanierung nur mit Recht).
            if (ansichtAls.startsWith("orga:")) {
                return organisation(ansichtAls.substring(5).trim(), true).mitSanierung(sanierung);
            }
            if (ansichtAls.startsWith("agentur:")) {
                try {
                    return agentur(Long.valueOf(ansichtAls.substring(8).trim()), true).mitSanierung(sanierung);
                } catch (NumberFormatException e) {
                    throw new Fehler.Unzulaessig("Unbekannte Agentur: " + ansichtAls);
                }
            }
            throw new Fehler.Unzulaessig("Unbekannte Ansicht: " + ansichtAls);
        }
        return new Sicht(Sicht.Art.ZENTRALE, null, null, "Gesamtsicht", false, true, true, sanierung, true);
    }

    private Sicht organisation(String oe, boolean vorschau) {
        return new Sicht(Sicht.Art.ORGANISATION, oe, null, oe, vorschau, true, true, true, vorschau);
    }

    private Sicht agentur(Long vermittlerId, boolean vorschau) {
        var v = vermittlerId == null ? null : vermittler.findById(vermittlerId).orElse(null);
        if (v == null) {
            throw vorschau ? new Fehler.Unzulaessig("Unbekannte Agentur") :
                    new AccessDeniedException("Dem Benutzer ist kein Vermittler zugeordnet.");
        }
        var f = eigenschaften.agentur();
        return new Sicht(Sicht.Art.AGENTUR, v.getOrganisationseinheit(), v.getId(),
                v.getName() + " (" + v.getVermittlerNr() + ")", vorschau, f.betraege(), f.quoten(), true, vorschau);
    }
}

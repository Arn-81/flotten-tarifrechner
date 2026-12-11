package de.flotte.app.plattform;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import de.flotte.tarif.web.TarifrechnerEigenschaften;

/**
 * Wer ist angemeldet? Die Oberflaeche erkennt hieran auch, dass sie in der Gesamtanwendung laeuft (im
 * eigenstaendigen Tarifkern-Service gibt es diesen Endpunkt nicht).
 */
@RestController
@RequestMapping("/api")
public class SitzungController {

    private final AktuellerBenutzer aktuell;
    private final BenutzerRepository benutzer;
    private final TarifrechnerEigenschaften tarif;
    private final FlotteEigenschaften flotte;

    public SitzungController(AktuellerBenutzer aktuell, BenutzerRepository benutzer, TarifrechnerEigenschaften tarif,
                             FlotteEigenschaften flotte) {
        this.aktuell = aktuell;
        this.benutzer = benutzer;
        this.tarif = tarif;
        this.flotte = flotte;
    }

    public record Sitzung(boolean gesamtanwendung, boolean angemeldet, String kennung, String name,
                          List<String> rollen, String tarifrolle, String tarifrolleBezeichnung,
                          String mailVersandmodus) {
    }

    public record TarifrolleInfo(String name, TarifrechnerEigenschaften.Rolle rolle) {
    }

    /** Alle Rollen des Tarifrechners (fuer die Benutzerverwaltung). */
    @GetMapping("/tarifrollen")
    public List<TarifrolleInfo> tarifrollen() {
        return tarif.rollen().entrySet().stream().map(e -> new TarifrolleInfo(e.getKey(), e.getValue())).toList();
    }

    @GetMapping("/sitzung")
    public Sitzung sitzung() {
        String modus = flotte.mail().modus().name();
        return benutzer.findByKennungIgnoreCase(aktuell.kennung())
                .map(b -> new Sitzung(true, true, b.getKennung(), b.getName(),
                        b.getRollen().stream().map(Enum::name).sorted().toList(), b.getTarifrolle(),
                        tarif.rollen().containsKey(b.getTarifrolle())
                                ? tarif.rollen().get(b.getTarifrolle()).bezeichnung() : b.getTarifrolle(),
                        modus))
                .orElse(new Sitzung(true, false, null, null, List.of(), null, null, modus));
    }
}

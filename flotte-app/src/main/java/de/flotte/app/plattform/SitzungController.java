package de.flotte.app.plattform;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.boot.info.GitProperties;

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
    private final Version version;

    public SitzungController(AktuellerBenutzer aktuell, BenutzerRepository benutzer, TarifrechnerEigenschaften tarif,
                             FlotteEigenschaften flotte, ObjectProvider<BuildProperties> build,
                             ObjectProvider<GitProperties> git) {
        this.aktuell = aktuell;
        this.benutzer = benutzer;
        this.tarif = tarif;
        this.flotte = flotte;
        this.version = Version.von(build.getIfAvailable(), git.getIfAvailable(), tarif.tarifversionen());
    }

    /**
     * Welche Fassung laeuft? Aus META-INF/build-info.properties und git.properties (beim Bauen mit Maven erzeugt);
     * fehlt eine Datei (z. B. Start aus der IDE), bleiben die Felder leer.
     */
    public record Version(String version, String buildZeit, String commit, String branch, String commitZeit,
                          boolean geaendert, List<String> tarifversionen) {
        static Version von(BuildProperties b, GitProperties g, List<String> tarifversionen) {
            return new Version(b == null ? null : b.getVersion(),
                    b == null ? null : Optional.ofNullable(b.getTime()).map(Instant::toString).orElse(null),
                    g == null ? null : g.getShortCommitId(), g == null ? null : g.getBranch(),
                    g == null ? null : Optional.ofNullable(g.getCommitTime()).map(Instant::toString).orElse(null),
                    g != null && "true".equals(g.get("dirty")), tarifversionen);
        }
    }

    public record Sitzung(boolean gesamtanwendung, boolean angemeldet, String kennung, String name,
                          List<String> rollen, String tarifrolle, String tarifrolleBezeichnung,
                          String mailVersandmodus, Version version) {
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
                        modus, version))
                .orElse(new Sitzung(true, false, null, null, List.of(), null, null, modus, version));
    }
}

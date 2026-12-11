package de.flotte.app.plattform;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import de.flotte.tarif.web.TarifrechnerEigenschaften;

/** Benutzerverwaltung (Rolle ADMIN). Benutzerliste fuer Auswahlfelder (z. B. Zustaendiger) fuer alle Angemeldeten. */
@RestController
@RequestMapping("/api/benutzer")
public class BenutzerController {

    private final BenutzerRepository repo;
    private final PasswordEncoder verschluesselung;
    private final TarifrechnerEigenschaften tarif;
    private final Audit audit;

    public BenutzerController(BenutzerRepository repo, PasswordEncoder verschluesselung,
                              TarifrechnerEigenschaften tarif, Audit audit) {
        this.repo = repo;
        this.verschluesselung = verschluesselung;
        this.tarif = tarif;
        this.audit = audit;
    }

    public record BenutzerSicht(Long id, String kennung, String name, String email, String telefon,
                                String tarifrolle, String organisationseinheit, boolean aktiv, Set<AppRolle> rollen,
                                long version) {
        static BenutzerSicht von(Benutzer b) {
            return new BenutzerSicht(b.getId(), b.getKennung(), b.getName(), b.getEmail(), b.getTelefon(),
                    b.getTarifrolle(), b.getOrganisationseinheit(), b.isAktiv(), b.getRollen(), b.getVersion());
        }
    }

    /** @param passwort nur beim Anlegen oder zum Zuruecksetzen; leer = unveraendert */
    public record BenutzerDaten(String kennung, String name, String email, String telefon, String tarifrolle,
                                String organisationseinheit, Boolean aktiv, Set<AppRolle> rollen, String passwort,
                                Long version) {
    }

    public record RolleInfo(String name, String beschreibung) {
    }

    @GetMapping
    public List<BenutzerSicht> liste() {
        return repo.findAll().stream().map(BenutzerSicht::von)
                .sorted((a, b) -> a.kennung().compareToIgnoreCase(b.kennung())).toList();
    }

    @GetMapping("/rollen")
    public List<RolleInfo> rollen() {
        return Arrays.stream(AppRolle.values()).map(r -> new RolleInfo(r.name(), r.beschreibung())).toList();
    }

    @PostMapping
    @PreAuthorize("hasAuthority('ADMIN')")
    @Transactional
    public BenutzerSicht anlegen(@RequestBody BenutzerDaten d) {
        if (d.kennung() == null || d.kennung().isBlank()) {
            throw new Fehler.Unzulaessig("Kennung fehlt");
        }
        if (repo.findByKennungIgnoreCase(d.kennung().trim()).isPresent()) {
            throw new Fehler.Konflikt("Kennung ist bereits vergeben: " + d.kennung());
        }
        Benutzer b = new Benutzer(d.kennung().trim(), "", "vertrieb");
        uebernehmen(b, d);
        b = repo.save(b);
        audit.ereignis("BENUTZER", b.getId(), "ANGELEGT", b.getKennung());
        return BenutzerSicht.von(b);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('ADMIN')")
    @Transactional
    public BenutzerSicht aendern(@PathVariable Long id, @RequestBody BenutzerDaten d) {
        Benutzer b = repo.findById(id).orElseThrow(() -> new Fehler.NichtGefunden("Benutzer nicht vorhanden"));
        if (d.version() != null && d.version() != b.getVersion()) {
            throw new Fehler.Konflikt("Der Benutzer wurde inzwischen geändert. Bitte neu laden.");
        }
        uebernehmen(b, d);
        audit.ereignis("BENUTZER", b.getId(), "GEAENDERT", b.getKennung());
        return BenutzerSicht.von(repo.saveAndFlush(b));
    }

    private void uebernehmen(Benutzer b, BenutzerDaten d) {
        if (d.name() == null || d.name().isBlank()) {
            throw new Fehler.Unzulaessig("Name fehlt");
        }
        if (d.tarifrolle() == null || !tarif.rollen().containsKey(d.tarifrolle())) {
            throw new Fehler.Unzulaessig("Unbekannte Tarifrolle: " + d.tarifrolle());
        }
        b.setName(d.name().trim());
        b.setEmail(leer(d.email()));
        b.setTelefon(leer(d.telefon()));
        b.setTarifrolle(d.tarifrolle());
        b.setOrganisationseinheit(leer(d.organisationseinheit()));
        b.setAktiv(d.aktiv() == null || d.aktiv());
        b.setRollen(d.rollen() == null ? Set.of() : d.rollen());
        if (d.passwort() != null && !d.passwort().isBlank()) {
            if (d.passwort().length() < 8) {
                throw new Fehler.Unzulaessig("Das Passwort muss mindestens 8 Zeichen haben.");
            }
            b.setPasswortHash(verschluesselung.encode(d.passwort()));
        } else if (b.getPasswortHash() == null) {
            throw new Fehler.Unzulaessig("Passwort fehlt");
        }
    }

    static String leer(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}

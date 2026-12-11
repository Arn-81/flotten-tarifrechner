package de.flotte.app.kommunikation;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Angebotsmail: Entwurf ansehen, dann versenden (die Mail geht nie ungesehen raus, ANG-05). */
@RestController
@RequestMapping("/api/anfragen/{id}/mail")
public class MailController {

    private final AngebotsVersand versand;

    public MailController(AngebotsVersand versand) {
        this.versand = versand;
    }

    @PostMapping("/entwurf")
    @PreAuthorize("hasAuthority('SACHBEARBEITUNG')")
    public AngebotsVersand.EntwurfSicht entwurf(@PathVariable Long id,
                                                @RequestBody(required = false) AngebotsVersand.Auftrag auftrag) {
        return versand.entwurf(id, auftrag);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('SACHBEARBEITUNG')")
    public AngebotsVersand.Ergebnis senden(@PathVariable Long id,
                                           @RequestBody(required = false) AngebotsVersand.Auftrag auftrag) {
        return versand.versenden(id, auftrag);
    }
}

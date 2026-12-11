package de.flotte.app.plattform;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** Zugriff auf den angemeldeten Benutzer. */
@Component
public class AktuellerBenutzer {

    private final BenutzerRepository benutzer;

    public AktuellerBenutzer(BenutzerRepository benutzer) {
        this.benutzer = benutzer;
    }

    /** Kennung des angemeldeten Benutzers; „SYSTEM“ ausserhalb einer Anfrage. */
    public String kennung() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        return a == null || !a.isAuthenticated() ? "SYSTEM" : a.getName();
    }

    public Benutzer benutzer() {
        return benutzer.findByKennungIgnoreCase(kennung())
                .orElseThrow(() -> new IllegalStateException("Kein angemeldeter Benutzer"));
    }
}

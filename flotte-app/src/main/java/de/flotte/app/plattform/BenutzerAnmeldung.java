package de.flotte.app.plattform;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Anmeldung gegen die Benutzertabelle. Fuer den Firmen-Login (SSO, z. B. Entra ID ueber OIDC) wird spaeter nur die
 * Anmeldung ausgetauscht; Rollen und Tarifrolle bleiben in der Anwendung.
 */
@Service
public class BenutzerAnmeldung implements UserDetailsService {

    private final BenutzerRepository benutzer;

    public BenutzerAnmeldung(BenutzerRepository benutzer) {
        this.benutzer = benutzer;
    }

    @Override
    public UserDetails loadUserByUsername(String kennung) {
        Benutzer b = benutzer.findByKennungIgnoreCase(kennung)
                .filter(x -> x.getPasswortHash() != null)
                .orElseThrow(() -> new UsernameNotFoundException("Unbekannter Benutzer"));
        return User.withUsername(b.getKennung())
                .password(b.getPasswortHash())
                .disabled(!b.isAktiv())
                .authorities(b.getRollen().stream().map(r -> new SimpleGrantedAuthority(r.authority())).toList())
                .build();
    }
}

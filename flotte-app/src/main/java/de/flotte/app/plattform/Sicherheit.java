package de.flotte.app.plattform;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

/**
 * Anmeldung mit Kennung und Passwort (Sitzungs-Cookie), CSRF-Schutz fuer die Web-Oberflaeche, Rechte je Rolle
 * ueber {@code @PreAuthorize} an den Controllern. Die REST-Schnittstelle antwortet ohne Anmeldung mit 401.
 */
@Configuration
@EnableMethodSecurity
public class Sicherheit {

    @Bean
    SecurityFilterChain sicherheitsKette(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(a -> a
                        .requestMatchers("/api/sitzung", "/api/anmeldung").permitAll()
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().permitAll())
                .csrf(c -> c.spa())
                .formLogin(f -> f.loginProcessingUrl("/api/anmeldung")
                        .usernameParameter("kennung").passwordParameter("passwort")
                        .successHandler((req, res, auth) -> res.setStatus(HttpStatus.NO_CONTENT.value()))
                        .failureHandler((req, res, ex) -> res.sendError(HttpStatus.UNAUTHORIZED.value(),
                                "Anmeldung fehlgeschlagen")))
                .logout(l -> l.logoutUrl("/api/abmeldung")
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
                .exceptionHandling(e -> e.defaultAuthenticationEntryPointFor(
                        new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                        PathPatternRequestMatcher.withDefaults().matcher("/api/**")))
                .headers(h -> h.frameOptions(f -> f.sameOrigin()));
        return http.build();
    }

    @Bean
    PasswordEncoder passwortVerschluesselung() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}

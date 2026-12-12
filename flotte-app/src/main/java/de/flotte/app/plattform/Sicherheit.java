package de.flotte.app.plattform;

import org.springframework.security.authorization.AuthenticatedAuthorizationManager;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationManagers;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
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

    /**
     * Technischer Zugang fuer Bot Sandra unter /api/bot/**: HTTP Basic, ohne Sitzung und ohne CSRF (kein Browser),
     * nur Rolle BOT.
     */
    @Bean
    @Order(1)
    SecurityFilterChain botKette(HttpSecurity http) throws Exception {
        http.securityMatcher("/api/bot/**")
                .authorizeHttpRequests(a -> a.anyRequest().hasAuthority(AppRolle.BOT.authority()))
                .httpBasic(Customizer.withDefaults())
                .csrf(c -> c.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        return http.build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain sicherheitsKette(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(a -> a
                        .requestMatchers("/api/sitzung", "/api/anmeldung").permitAll()
                        // Sauberes Beenden per Skript: prueft selbst Schluessel und Herkunft (siehe Beenden)
                        .requestMatchers(Beenden.PFAD_LOKAL).permitAll()
                        // Rueckmelde-Link fuer Vermittler (Zugang nur ueber den nicht erratbaren Schluessel)
                        .requestMatchers("/api/oeffentlich/**").permitAll()
                        // Fuehrung und Agentur sehen nur die Dashboards (rollenbasierte Sicht, siehe docs/reporting.md)
                        .requestMatchers("/api/dashboard/**").authenticated()
                        .requestMatchers("/api/**").access(AuthorizationManagers.allOf(
                                AuthenticatedAuthorizationManager.authenticated(), ohneNurDashboardRolle()))
                        .anyRequest().permitAll())
                .csrf(c -> c.spa().ignoringRequestMatchers(Beenden.PFAD_LOKAL))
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

    /** Verweigert alle Schnittstellen ausser den Dashboards fuer Benutzer mit Rolle FUEHRUNG oder AGENTUR. */
    static AuthorizationManager<RequestAuthorizationContext> ohneNurDashboardRolle() {
        return (authentication, kontext) -> {
            Authentication a = authentication.get();
            boolean eingeschraenkt = a != null && a.getAuthorities().stream().anyMatch(g ->
                    AppRolle.FUEHRUNG.authority().equals(g.getAuthority())
                            || AppRolle.AGENTUR.authority().equals(g.getAuthority()));
            return new AuthorizationDecision(!eingeschraenkt);
        };
    }

    @Bean
    PasswordEncoder passwortVerschluesselung() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}

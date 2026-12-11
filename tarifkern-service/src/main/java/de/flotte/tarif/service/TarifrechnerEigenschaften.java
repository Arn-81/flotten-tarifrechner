package de.flotte.tarif.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Konfiguration ({@code tarifrechner.*} in application.yml).
 *
 * @param tarifversionen Tarifversionen, die geladen werden (Dateien unter /tarifdaten im Klassenpfad); die erste
 *                       ist die Standardversion
 * @param rollen         Rollen und ihre Berechtigungen. Ersetzt die Benutzer-ID-Listen und das Kennwort des
 *                       Excel-Rechners (TAR-19). Welche Rolle ein Benutzer hat, kommt spaeter aus dem
 *                       Identitaetsdienst (SSO); bis dahin waehlt die Oberflaeche die Rolle.
 */
@ConfigurationProperties("tarifrechner")
public record TarifrechnerEigenschaften(List<String> tarifversionen, Map<String, Rolle> rollen) {

    public TarifrechnerEigenschaften {
        tarifversionen = tarifversionen == null || tarifversionen.isEmpty() ? List.of("FT2026-V01")
                : List.copyOf(tarifversionen);
        rollen = rollen == null ? Map.of() : new LinkedHashMap<>(rollen);
    }

    /**
     * Berechtigungen einer Rolle (Bedeutung wie im Original):
     *
     * @param bezeichnung       Anzeigename
     * @param underwriter       Underwriter-Fassung (verkuerzte Hinweise)
     * @param underwriterEng    Underwriter im engeren Sinne (Migrationsnachlaesse)
     * @param erweiterteVersion Backoffice-Version (Zusatz-Tools: Fahrzeugnachlass, Honorarmakler-Nachlass,
     *                          hoehere Grenzen); im Original per Kennwort
     * @param supervisor        Supervisor-Version (Kennwort mit Supervisor-Rechten)
     * @param aoBerechtigt      erweiterte Nachlassgrenze fuer AO-Anwender
     */
    public record Rolle(String bezeichnung, boolean underwriter, boolean underwriterEng, boolean erweiterteVersion,
                        boolean supervisor, boolean aoBerechtigt) {
    }
}

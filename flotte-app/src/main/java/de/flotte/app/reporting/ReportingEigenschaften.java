package de.flotte.app.reporting;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Einstellungen der Dashboards. Was Agenturen sehen duerfen, ist fachlich noch offen (Q-A8). Bis zur Entscheidung
 * gilt die konservative Annahme A-REP-01: Agenturen sehen nur ihre eigenen Vorgaenge und Mengen, keine Betraege und
 * keine Quoten. Beides laesst sich hier einschalten, ohne Code zu aendern.
 *
 * @param agentur    Freigaben fuer die Sicht einer Agentur
 * @param demoDaten Reporting-Demodaten anlegen, wenn auch die allgemeinen Demo-Daten an sind (Standard: ja)
 */
@ConfigurationProperties("flotte.reporting")
public record ReportingEigenschaften(Agentur agentur, Boolean demoDaten) {

    public ReportingEigenschaften {
        agentur = agentur == null ? new Agentur(false, false) : agentur;
        demoDaten = demoDaten == null || demoDaten;
    }

    /**
     * @param betraege Angebotspreise, Beitraege und Ergebnisse in Euro anzeigen
     * @param quoten   Treffer-, Rueckmelde- und Kuendigungsquoten anzeigen
     */
    public record Agentur(boolean betraege, boolean quoten) {
    }
}

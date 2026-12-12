package de.flotte.app.reporting;

/**
 * Gruende, warum das Ergebnis einer Massnahme von der urspruenglichen Erwartung der Sparte abweicht (bisher
 * Datenlage-Felder der Massnahme, Abfrage AbfReportingAbweichungsgruende). Budgetverwendungen kommen als eigene
 * Gruende aus {@link MassnahmeBudget} dazu.
 */
public enum Abweichungsgrund {
    RESERVEAUFLOESUNG("Reserveauflösung"),
    DATENLAGE("Datenlage"),
    BEITRAGSABSENKUNG("Beitragsabsenkung"),
    EINMALZAHLUNG("Einmalzahlung"),
    MEHRBEITRAEGE("Mehrbeiträge"),
    PORTFOLIOSANIERUNG("Portfoliosanierung"),
    VERSCHIEBUNG("Verschiebung");

    private final String bezeichnung;

    Abweichungsgrund(String bezeichnung) {
        this.bezeichnung = bezeichnung;
    }

    public String bezeichnung() { return bezeichnung; }
}

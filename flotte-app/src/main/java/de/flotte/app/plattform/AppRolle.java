package de.flotte.app.plattform;

/**
 * Fachliche Rollen der Gesamtanwendung (Analyse Kap. 10.1, vereinfacht fuer den Start). Die Rechte im
 * Tarifrechner (Nachlassgrenzen, Migrations-/Honorarmakler-Nachlass) haengen nicht hieran, sondern an der
 * {@code tarifrolle} des Benutzers.
 */
public enum AppRolle {
    LESEN("Lesend: Anfragen, Angebote und Stammdaten ansehen"),
    SACHBEARBEITUNG("Anfragen und Angebote bearbeiten, rechnen, Dokumente erzeugen und versenden"),
    STAMMDATEN("Vermittler, Rahmenverträge und Wertelisten pflegen"),
    SANIERUNG("Sanierung und Beitragsanpassung: Aktionen importieren, Vermittler anschreiben, entscheiden, an den Host übergeben"),
    BOT("Technischer Zugang für Bot Sandra (Vorgänge abholen, Rückmeldungen liefern)"),
    ADMIN("Benutzer und Rollen verwalten"),
    FUEHRUNG("Kennzahlen der eigenen RD/VD ansehen (Führungskraft). Nur Dashboards, keine Bearbeitung"),
    AGENTUR("Kennzahlen der eigenen Agentur ansehen: nur eigene Anfragen, Sanierungsfälle und Mengen. Nur Dashboards");

    private final String beschreibung;

    AppRolle(String beschreibung) {
        this.beschreibung = beschreibung;
    }

    public String beschreibung() {
        return beschreibung;
    }

    /**
     * Rollen, die nur die Dashboards sehen und auf alle anderen Schnittstellen keinen Zugriff haben. Sie lassen sich
     * nicht mit anderen Rollen kombinieren (Benutzerverwaltung).
     */
    public boolean nurDashboard() {
        return this == FUEHRUNG || this == AGENTUR;
    }

    /** Name als Spring-Security-Authority. */
    public String authority() {
        return name();
    }
}

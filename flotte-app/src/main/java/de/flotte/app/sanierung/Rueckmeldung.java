package de.flotte.app.sanierung;

/** Antwort des Vermittlers bzw. Kunden auf die Aktionsmail – statt Freitext eine feste Auswahl. */
public enum Rueckmeldung {
    ZUSTIMMUNG("Kunde stimmt dem Angebot zu (Nachtrag unterschrieben)"),
    ALTERNATIVE("Kunde wählt eine Alternative"),
    ABLEHNUNG("Kunde lehnt ab"),
    KUENDIGUNG_KUNDE("Kunde kündigt selbst"),
    RUECKFRAGE("Rückfrage / Gesprächsbedarf");

    private final String bezeichnung;

    Rueckmeldung(String bezeichnung) {
        this.bezeichnung = bezeichnung;
    }

    public String bezeichnung() {
        return bezeichnung;
    }

    /** Fuehrt diese Antwort zu einer Entscheidung (sonst bleibt die Massnahme offen)? */
    public boolean entscheidend() {
        return this != RUECKFRAGE;
    }
}

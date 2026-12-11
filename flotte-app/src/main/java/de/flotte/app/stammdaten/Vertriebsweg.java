package de.flotte.app.stammdaten;

/** Vertriebsweg des Vermittlers; steuert Mailvorlage und Anlagen (ANG-01, ANG-02). */
public enum Vertriebsweg {
    MAKLER("Makler"), AUSSENDIENST("Außendienst / Agentur (AO)"), SONSTIGE("Sonstige");

    private final String bezeichnung;

    Vertriebsweg(String bezeichnung) {
        this.bezeichnung = bezeichnung;
    }

    public String bezeichnung() {
        return bezeichnung;
    }
}

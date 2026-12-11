package de.flotte.app.sanierung;

/** Fachbereiche einer Massnahme; je Bereich gibt es einen Ja- und einen Nein-Grund (SAN-10). */
public enum Bereich {
    SANIERUNG("Sanierung / BAP"), IBAP_KLAUSEL("iBAP-Klausel"), IBAP_UMSETZUNG("iBAP-Umsetzung");

    private final String bezeichnung;

    Bereich(String bezeichnung) {
        this.bezeichnung = bezeichnung;
    }

    public String bezeichnung() {
        return bezeichnung;
    }
}

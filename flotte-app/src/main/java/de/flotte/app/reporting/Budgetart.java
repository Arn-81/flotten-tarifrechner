package de.flotte.app.reporting;

/** Art eines Vertriebsbudgets (bisher Gruende „VD/RD-Budget“ und „Direktionsbeauftragter-Budget“). */
public enum Budgetart {
    RD_VD("RD-/VD-Budget"),
    DIREKTIONSBEAUFTRAGTER("Budget Direktionsbeauftragter");

    private final String bezeichnung;

    Budgetart(String bezeichnung) {
        this.bezeichnung = bezeichnung;
    }

    public String bezeichnung() { return bezeichnung; }
}

package de.flotte.tarif.kern.formel;

/** Excel-Fehlerwert (#DIV/0!, #VALUE!, ...). Unveraenderlich. */
public enum Fehler {
    DIV0("#DIV/0!"), WERT("#VALUE!"), NV("#N/A"), NUM("#NUM!"), BEZUG("#REF!"), NAME("#NAME?");

    public final String text;

    Fehler(String text) {
        this.text = text;
    }

    @Override
    public String toString() {
        return text;
    }
}

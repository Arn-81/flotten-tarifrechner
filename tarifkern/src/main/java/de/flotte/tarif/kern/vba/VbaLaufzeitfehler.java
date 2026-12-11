package de.flotte.tarif.kern.vba;

/** Laufzeitfehler, den das VBA-Original an derselben Stelle als Fehlerdialog gezeigt haette. */
public class VbaLaufzeitfehler extends RuntimeException {
    public VbaLaufzeitfehler(String text) {
        super(text);
    }
}

package de.flotte.app.plattform;

import java.util.List;

/** Fehlerantwort der REST-Schnittstelle (gleiches Feld „fehler“ wie im Tarifkern-Service). */
public record Fehler(String fehler, List<String> meldungen) {

    /** Fachliche Pruefung nicht bestanden (400). */
    public static class Unzulaessig extends RuntimeException {
        private final List<String> meldungen;

        public Unzulaessig(String text, List<String> meldungen) {
            super(text);
            this.meldungen = List.copyOf(meldungen);
        }

        public Unzulaessig(String text) {
            this(text, List.of());
        }

        public List<String> meldungen() {
            return meldungen;
        }
    }

    /** Objekt nicht vorhanden (404). */
    public static class NichtGefunden extends RuntimeException {
        public NichtGefunden(String text) {
            super(text);
        }
    }

    /** Gleichzeitige Aenderung oder Dublette (409). */
    public static class Konflikt extends RuntimeException {
        public Konflikt(String text) {
            super(text);
        }
    }
}

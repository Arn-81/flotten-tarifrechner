package de.flotte.tarif.kern.api;

/**
 * Meldung, die das Original als Dialog angezeigt haette. Bei Fragen ist {@code antwortJa} die automatisch
 * gegebene Antwort (gesteuert ueber {@link Bestaetigungen}).
 */
public record Meldung(Art art, String text, Boolean antwortJa) {
    public enum Art { INFO, FEHLER, FRAGE }
}

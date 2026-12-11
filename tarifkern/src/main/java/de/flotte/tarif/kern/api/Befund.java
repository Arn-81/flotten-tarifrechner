package de.flotte.tarif.kern.api;

/**
 * Rueckmeldung zu einer Eingabezelle. {@code bereich} ist GESAMT_FLOTTE (Feld = Zeile im Blatt Gesamt-Flotte),
 * FAHRZEUG (Index der Fahrzeugzeile nach Sortierung, 0-basiert, und Spalte) oder TABLEAU.
 */
public record Befund(String bereich, String feld, int zeile, int spalte, Farbe farbe) {
}

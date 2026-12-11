package de.flotte.tarif.kern.api;

import java.util.List;

/**
 * Eine Zeile des Blatts "Flotte" nach der Berechnung (sortiert wie im Original).
 *
 * @param zeile        Zeile im Blatt Flotte (ab 6)
 * @param eingabe      Spalten A..Q nach Pruefung/Normalisierung durch den Rechner
 * @param beitragKH    Jahresbeitrag KH je Fahrzeug (netto), null wenn keine KH
 * @param beitragKasko Jahresbeitrag Kasko je Fahrzeug (netto)
 * @param schutzbrief  Schutzbrief-Beitrag je Fahrzeug
 * @param gesamt       Summe je Fahrzeug
 * @param saison       Beitrag unter Beruecksichtigung des Saisonkennzeichens
 */
public record Fahrzeugergebnis(int zeile, List<Object> eingabe, Double beitragKH, Double beitragKasko,
                               Double schutzbrief, Double gesamt, Double saison) {
}

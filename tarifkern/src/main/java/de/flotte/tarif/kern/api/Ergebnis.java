package de.flotte.tarif.kern.api;

import java.util.List;
import java.util.Map;

/**
 * Ergebnis einer Berechnung.
 *
 * @param status          Stand der Berechnung (FERTIG oder der Grund des Abbruchs, wie im Original)
 * @param tarifdatenId    verwendete Tarifversion (z. B. "FT2026-V01")
 * @param befunde         Zellfaerbungen (Pruefergebnisse) aller Eingabeblaetter
 * @param meldungen       Hinweise und Rueckfragen in der Reihenfolge des Originals
 * @param fahrzeuge       Fahrzeugzeilen mit Beitraegen (leer, wenn nicht gerechnet)
 * @param summen          Summen netto/brutto (nur bei Status FERTIG), Schluessel siehe {@link Summen}
 * @param credibility     Credibility-Faktoren KH, KV, KT (Rechen-Tableau L13, V13, V13)
 * @param istNachlass     Istgroesse des Gesamtnachlasses
 * @param angebote        Angebotstabelle (Blatt "Angebote Mittel/Groß"): Zeile 14 (Ueberschriften) und ab 15
 * @param spezifikationen Spalte B des Blatts Spezifikationen in der Kunden-Datei (Zeile -> Wert)
 * @param stempel         Stempel des Angebots
 * @param rahmenpoliceKonform true, wenn alle Zeilen in dieselbe Rahmenpolice passen
 * @param nettoisiert     Darstellung nach Honorarmakler-Nachlass (nur wenn vorhanden)
 */
public record Ergebnis(String status, String tarifdatenId, List<Befund> befunde, List<Meldung> meldungen,
                       List<Fahrzeugergebnis> fahrzeuge, Summen summen, double[] credibility, Double istNachlass,
                       List<List<Object>> angebote, Map<Integer, Object> spezifikationen, String stempel,
                       Boolean rahmenpoliceKonform, Nettoisiert nettoisiert, List<Object> angeboteKopf,
                       List<VolumenZeile> volumenKontrolle) {

    /** Zeile der Volumen-Kontrolle: durchschnittliche Anzahl Vertraege im Vergangenheitszeitraum je Segment. */
    public record VolumenZeile(String segment, Double kh, Double kv, Double kt) {
    }

    /** Summenzeilen der Kunden-Datei. */
    public record Summen(double kh, double kasko, double schutzbrief, double gesamt, double saison, double bruttoKh,
                         double bruttoKasko, double bruttoSchutzbrief, double bruttoGesamt, double bruttoSaison) {
    }

    /**
     * Nettoisierte Darstellung (Blatt "Nettoisiert" im Original).
     *
     * @param hmnl      Honorarmakler-Nachlass
     * @param zeilen    je Fahrzeugzeile die Werte R..V nach Abzug
     * @param netto     Summen netto R..V
     * @param brutto    Summen brutto R..V
     */
    public record Nettoisiert(double hmnl, List<double[]> zeilen, double[] netto, double[] brutto) {
    }
}

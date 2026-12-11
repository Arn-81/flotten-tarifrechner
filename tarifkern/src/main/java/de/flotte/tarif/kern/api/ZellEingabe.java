package de.flotte.tarif.kern.api;

import java.util.List;
import java.util.Map;

/**
 * Eingaben auf Zellebene, genau wie im Excel-Original erfasst. Grundlage fuer Golden-Master-Tests und fuer die
 * typisierte {@link Flottenanfrage}.
 *
 * @param gesamtFlotte Blatt "Gesamt-Flotte": Zelladresse (z. B. "B5") -> Wert (Text, Zahl oder null)
 * @param flotte       Blatt "Flotte" ab Zeile 6: je Fahrzeugzeile die Spalten A..Q (Index 0 = Spalte A)
 * @param migration    Blatt "Migration": Zelladresse -> Wert (optional)
 * @param tableau      Blatt "Tableau" (Bestandsstruktur Durchschnitt, nur bei Konstanz = nein): Adresse -> Wert
 * @param tableaus     Blatt "Tableaus" (Bestandsstruktur je Jahr, nur bei Konstanz = nein): Adresse -> Wert
 */
public record ZellEingabe(Map<String, Object> gesamtFlotte, List<List<Object>> flotte, Map<String, Object> migration,
                          Map<String, Object> tableau, Map<String, Object> tableaus) {

    public ZellEingabe {
        gesamtFlotte = gesamtFlotte == null ? Map.of() : gesamtFlotte;
        flotte = flotte == null ? List.of() : flotte;
        migration = migration == null ? Map.of() : migration;
        tableau = tableau == null ? Map.of() : tableau;
        tableaus = tableaus == null ? Map.of() : tableaus;
    }
}

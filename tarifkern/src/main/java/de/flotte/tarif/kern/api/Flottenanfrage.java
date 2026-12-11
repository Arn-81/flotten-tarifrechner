package de.flotte.tarif.kern.api;

import java.util.List;

/**
 * Fachliche Eingabe fuer eine Tarifberechnung, typisiert und ohne Zellbezug. Entspricht den Eingabeblaettern
 * des Excel-Rechners: Gesamt-Flotte, Flotte (Fahrzeuge), Tableau/Tableaus (Bestands-Struktur der
 * Schadenvergangenheit) und Migration.
 *
 * <p>Die Abbildung auf Zellen steht in {@link FeldKatalog}. Ein Feld mit Wert {@code null} bleibt so, wie es im
 * Excel-Rechner vorbelegt ist (z. B. Angebotsdatum = heute, KH-Deckung = "100 Mio. €").
 *
 * @param gesamtFlotte             Blatt Gesamt-Flotte
 * @param fahrzeuge                Blatt Flotte, eine Zeile je Fahrzeuggruppe
 * @param bestandsstruktur         Blatt Tableau (Durchschnitt ueber den Vergangenheitszeitraum); nur bei nicht
 *                                 konstanter Bestands-Struktur
 * @param bestandsstrukturJeJahr   Blatt Tableaus (ein Eintrag je Jahr, juengstes Jahr zuerst); alternativ zu
 *                                 {@code bestandsstruktur}
 * @param migrationsnachlaesse     Blatt Migration, je Risikosegment (nur mit Berechtigung underwriterEng)
 */
public record Flottenanfrage(GesamtFlotte gesamtFlotte, List<Fahrzeug> fahrzeuge, Bestandsstruktur bestandsstruktur,
                             List<Bestandsstruktur> bestandsstrukturJeJahr,
                             List<Migrationsnachlass> migrationsnachlaesse) {

    public Flottenanfrage {
        fahrzeuge = fahrzeuge == null ? List.of() : List.copyOf(fahrzeuge);
        bestandsstrukturJeJahr = bestandsstrukturJeJahr == null ? List.of() : List.copyOf(bestandsstrukturJeJahr);
        migrationsnachlaesse = migrationsnachlaesse == null ? List.of() : List.copyOf(migrationsnachlaesse);
    }

    /** Die 9 Risikosegmente der Tableaus und der Migration, in Blattreihenfolge. */
    public enum Risikosegment {
        PKW("Pkw"), MIET_PKW_TAXEN("Miet-Pkw & Taxen"), LIEFERWAGEN("Lieferwagen"), LKW("Lkw"),
        ZUGMASCHINEN("Zugmaschinen (ohne landwirtschaftliche)"), SCHLEPPER("Schlepper"),
        ANHAENGER("Anhänger & Auflieger"), OMNIBUSSE("Omnibusse"), SONDERFAHRZEUGE("Sonderfahrzeuge (700-er WKZ)");

        private final String bezeichnung;

        Risikosegment(String bezeichnung) {
            this.bezeichnung = bezeichnung;
        }

        public String bezeichnung() {
            return bezeichnung;
        }
    }

    /**
     * Eine Fahrzeuggruppe (Zeile im Blatt Flotte, Spalten A bis Q).
     *
     * @param anzahl       A: Anzahl Fahrzeuge
     * @param saisonMonate B: Saisonkennzeichen in Monaten 1..12 (nur Mittelflotten)
     * @param akz          C: amtliches Kennzeichen (nur bei Anzahl 1)
     * @param segment      D: Segment, als WKZ ("112") oder Kuerzel ("PKW", "W-LFW", ...)
     * @param sfv          E: Selbstfahrervermiet-Fahrzeug
     * @param gefahrgut    F: "x" Gefahrgut, "f" Fernverkehr, "n" Nahverkehr (Omnibus 651)
     * @param hersteller   G: Herstellerschluessel (HSN)
     * @param typ          H: Typschluessel (TSN) bzw. Masse
     * @param leistung     I: Leistung in kW bzw. Neuwert
     * @param plaetze      J: Plaetze (Omnibusse)
     * @param sbKH         K: KH-Selbstbehalt; null = keine KH
     * @param sbKV         L: KV-Selbstbehalt; null = keine KV
     * @param sbKT         M: KT-Selbstbehalt; null = keine KT
     * @param schutzbrief  N: Schutzbrief
     * @param fahrerschutz O: Fahrerschutz
     * @param gap          P: GAP-Deckung
     * @param nachlass     Q: fahrzeugspezifischer Nachlass (negativ) bzw. Zuschlag (nur erweiterte Version)
     */
    public record Fahrzeug(Double anzahl, Double saisonMonate, String akz, String segment, Boolean sfv,
                           String gefahrgut, String hersteller, String typ, Double leistung, Double plaetze,
                           Double sbKH, Double sbKV, Double sbKT, Boolean schutzbrief, Boolean fahrerschutz,
                           Boolean gap, Double nachlass) {
    }

    /** Anzahl Vertraege je Risikosegment und Sparte (9 Eintraege in der Reihenfolge von {@link Risikosegment}). */
    public record Bestandsstruktur(List<Vertraege> segmente) {
        public Bestandsstruktur {
            segmente = segmente == null ? List.of() : List.copyOf(segmente);
        }
    }

    public record Vertraege(Double kh, Double kv, Double kt) {
    }

    /** Migrationsnachlass je Risikosegment (Zeile im Blatt Migration, Spalten C und D). */
    public record Migrationsnachlass(Risikosegment segment, Double kh, Double kasko) {
    }
}

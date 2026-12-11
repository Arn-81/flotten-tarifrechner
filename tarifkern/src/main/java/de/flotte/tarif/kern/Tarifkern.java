package de.flotte.tarif.kern;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import de.flotte.tarif.kern.api.Befund;
import de.flotte.tarif.kern.api.Berechtigung;
import de.flotte.tarif.kern.api.Bestaetigungen;
import de.flotte.tarif.kern.api.Ergebnis;
import de.flotte.tarif.kern.api.Fahrzeugergebnis;
import de.flotte.tarif.kern.api.Farbe;
import de.flotte.tarif.kern.api.FeldKatalog;
import de.flotte.tarif.kern.api.Flottenanfrage;
import de.flotte.tarif.kern.api.ZellEingabe;
import de.flotte.tarif.kern.daten.Tarifdaten;
import de.flotte.tarif.kern.mappe.Arbeitsmappe;
import de.flotte.tarif.kern.mappe.Blatt;
import de.flotte.tarif.kern.rechner.Antwortgeber;
import de.flotte.tarif.kern.rechner.Modul1;
import de.flotte.tarif.kern.rechner.RechenLauf;

/**
 * Einstiegspunkt des Rechenkerns. Zustandslos und threadsicher: jede Berechnung arbeitet auf einer eigenen Kopie
 * der Tarifdaten-Arbeitsmappe.
 *
 * <p>Ablauf wie im Excel-Original:
 * <ol>
 * <li>"Gesamt-Flotte pruefen" ({@code Gesamtflotte_einlesen(True)})</li>
 * <li>bei Konstanz = nein: Pruefung der Bestandsstruktur ({@code schv_Gesamtjahre_prüfen} bzw.
 * {@code schv_Einzeljahre_prüfen})</li>
 * <li>"Flotte pruefen und berechnen" ({@code Ergänzen_Prüfen})</li>
 * <li>bei Weiterleitung zur Volumen-Kontrolle und Bestaetigung: {@code VolumenKontrolle} (rechnet erneut)</li>
 * </ol>
 */
public final class Tarifkern {

    private final Tarifdaten tarifdaten;

    public Tarifkern(Tarifdaten tarifdaten) {
        this.tarifdaten = tarifdaten;
    }

    public Tarifdaten tarifdaten() {
        return tarifdaten;
    }

    /** Berechnung aus der typisierten fachlichen Anfrage. */
    public Ergebnis berechne(Flottenanfrage anfrage, Berechtigung berechtigung, Bestaetigungen bestaetigungen,
                             LocalDate heute) {
        return berechne(FeldKatalog.zellEingabe(anfrage), berechtigung, bestaetigungen, heute);
    }

    public Ergebnis berechne(ZellEingabe eingabe, Berechtigung berechtigung, Bestaetigungen bestaetigungen) {
        return berechne(eingabe, berechtigung, bestaetigungen, LocalDate.now());
    }

    public Ergebnis berechne(ZellEingabe eingabe, Berechtigung berechtigung, Bestaetigungen bestaetigungen,
                             LocalDate heute) {
        double heuteSerial = ChronoUnit.DAYS.between(LocalDate.of(1899, 12, 30), heute);
        Arbeitsmappe mappe = new Arbeitsmappe(tarifdaten.blaetter(), heuteSerial);
        schreibeEingaben(mappe, eingabe);
        Antwortgeber antworten = antwortgeber(bestaetigungen);
        Modul1 m = new Modul1(mappe, tarifdaten.parameter(), berechtigung, antworten);
        RechenLauf lauf = new RechenLauf(m);
        lauf.ausfuehren(!eingabe.tableau().isEmpty(), !eingabe.tableaus().isEmpty(),
                bestaetigungen.volumenKontrolleBestaetigt());
        return ergebnis(lauf, mappe, eingabe.flotte().size());
    }

    static Antwortgeber antwortgeber(Bestaetigungen b) {
        return (frage, text) -> switch (frage) {
            case RAHMENPOLICE_EINGABEN_AENDERN -> !b.rahmenpoliceAbweichungUebernehmen();
            case PLAUSIBILITAET_BRANCHE -> b.plausibilitaetsHinweiseBestaetigen();
            case DATENUEBERTRAGUNG, SONSTIGE -> true;
        };
    }

    private static void schreibeEingaben(Arbeitsmappe mappe, ZellEingabe e) {
        schreibe(mappe, "Gesamt-Flotte", e.gesamtFlotte());
        schreibe(mappe, "Migration", e.migration());
        schreibe(mappe, "Tableau", e.tableau());
        schreibe(mappe, "Tableaus", e.tableaus());
        int z = 6;
        for (List<Object> zeile : e.flotte()) {
            for (int s = 0; s < Math.min(zeile.size(), 17); s++) {
                mappe.setze("Flotte", z, s + 1, zahl(zeile.get(s)));
            }
            z++;
        }
    }

    private static void schreibe(Arbeitsmappe mappe, String blatt, Map<String, Object> werte) {
        for (Map.Entry<String, Object> w : werte.entrySet()) {
            int[] zs = a1(w.getKey());
            mappe.setze(blatt, zs[0], zs[1], zahl(w.getValue()));
        }
    }

    private static Object zahl(Object v) {
        if (v instanceof Number n) {
            return n.doubleValue();
        }
        return v;
    }

    static int[] a1(String ref) {
        String r = ref.replace("$", "").toUpperCase();
        int i = 0;
        int s = 0;
        while (i < r.length() && Character.isLetter(r.charAt(i))) {
            s = s * 26 + (r.charAt(i) - 'A' + 1);
            i++;
        }
        return new int[] {Integer.parseInt(r.substring(i)), s};
    }

    static String adresse(int zeile, int spalte) {
        StringBuilder b = new StringBuilder();
        int s = spalte;
        while (s > 0) {
            int r = (s - 1) % 26;
            b.insert(0, (char) ('A' + r));
            s = (s - 1) / 26;
        }
        return b.toString() + zeile;
    }

    private Ergebnis ergebnis(RechenLauf lauf, Arbeitsmappe mappe, int anzahlEingabezeilen) {
        Modul1 m = lauf.modul();
        List<Befund> befunde = new ArrayList<>();
        for (Map.Entry<String, Map<Long, Farbe>> b : m.farben().entrySet()) {
            for (Map.Entry<Long, Farbe> f : b.getValue().entrySet()) {
                int zeile = Blatt.zeileAus(f.getKey());
                int spalte = Blatt.spalteAus(f.getKey());
                befunde.add(new Befund(b.getKey(), adresse(zeile, spalte), zeile, spalte, f.getValue()));
            }
        }

        List<Fahrzeugergebnis> fahrzeuge = new ArrayList<>();
        // Die Vorlage hat in jeder Fahrzeugzeile Vorgabewerte (A = 1, K = 0); ausgegeben werden die erfassten Zeilen
        // (die Sortierung stellt Zeilen ohne Segment ans Ende) bzw. alle Zeilen mit Segment.
        int letzte = 5 + anzahlEingabezeilen;
        for (int z = letzte + 1; z <= lauf.letzteFahrzeugzeile(); z++) {
            Object seg = mappe.wert("Flotte", z, 4);
            if (seg != null && !seg.toString().isBlank()) {
                letzte = z;
            }
        }
        for (int z = 6; z <= letzte; z++) {
            List<Object> eingabe = new ArrayList<>();
            for (int s = 1; s <= 17; s++) {
                eingabe.add(mappe.wert("Flotte", z, s));
            }
            fahrzeuge.add(new Fahrzeugergebnis(z, eingabe, d(mappe.wert("Flotte", z, 18)),
                    d(mappe.wert("Flotte", z, 19)), d(mappe.wert("Flotte", z, 20)), d(mappe.wert("Flotte", z, 21)),
                    d(mappe.wert("Flotte", z, 22))));
        }

        Modul1.Endergebnis e = m.endergebnis();
        boolean fertig = m.ausgang() == Modul1.Ausgang.FERTIG && e != null;
        Ergebnis.Summen summen = null;
        double[] cred = null;
        Double ist = null;
        List<List<Object>> angebote = null;
        Map<Integer, Object> spez = null;
        Ergebnis.Nettoisiert netto = null;
        if (fertig) {
            summen = new Ergebnis.Summen(e.summeKH, e.summeKasko, e.summeSchutzbrief, e.summeGesamt, e.summeSaison,
                    e.bruttoKH, e.bruttoKasko, e.bruttoSchutzbrief, e.bruttoGesamt, e.bruttoSaison);
            cred = new double[] {e.credFaktor[1], e.credFaktor[2], e.credFaktor[3]};
            ist = e.istgroesse;
            String blatt = "Angebote " + m.art();
            int letzteAngebot = mappe.endeNachUnten(blatt, 15, 18);
            angebote = new ArrayList<>();
            for (int z = 14; z <= letzteAngebot; z++) {
                List<Object> zeile = new ArrayList<>();
                for (int s = 1; s <= 17; s++) {
                    zeile.add(mappe.wert(blatt, z, s));
                }
                angebote.add(zeile);
            }
            spez = new LinkedHashMap<>();
            for (int z = 1; z < e.spezifikationenB.length; z++) {
                if (e.spezifikationenB[z] != null) {
                    spez.put(z, e.spezifikationenB[z]);
                }
            }
            if (e.nettoisiert != null) {
                List<double[]> zeilen = new ArrayList<>();
                for (int z = 6; z <= e.letzteZeile; z++) {
                    zeilen.add(java.util.Arrays.copyOfRange(e.nettoisiert[z], 1, 6));
                }
                netto = new Ergebnis.Nettoisiert(m.hmnl(), zeilen,
                        java.util.Arrays.copyOfRange(e.nettoisiertSummeNetto, 1, 6),
                        java.util.Arrays.copyOfRange(e.nettoisiertSummeBrutto, 1, 6));
            }
        }
        List<Object> kopf = null;
        if (fertig) {
            kopf = new ArrayList<>();
            for (int s = 1; s <= 17; s++) {
                kopf.add(mappe.wert("Angebote " + m.art(), 13, s));
            }
        }
        List<Ergebnis.VolumenZeile> volumen = new ArrayList<>();
        for (int z = 22; z <= 30; z++) {
            volumen.add(new Ergebnis.VolumenZeile(String.valueOf(mappe.wert("VolumenKontrolle", z, 1)),
                    d(mappe.wert("VolumenKontrolle", z, 2)), d(mappe.wert("VolumenKontrolle", z, 3)),
                    d(mappe.wert("VolumenKontrolle", z, 4))));
        }
        return new Ergebnis(lauf.status(), tarifdaten.id(), befunde, List.copyOf(m.meldungen()), fahrzeuge, summen,
                cred, ist, angebote, spez, fertig ? e.stempel : null, fertig ? e.rahmenpoliceKonform : null, netto,
                kopf, volumen);
    }

    private static Double d(Object v) {
        return v instanceof Double x ? x : null;
    }
}

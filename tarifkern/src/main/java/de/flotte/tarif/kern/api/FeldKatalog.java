package de.flotte.tarif.kern.api;

import java.lang.reflect.RecordComponent;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import de.flotte.tarif.kern.daten.Tarifdaten;

/**
 * Abbildung der fachlichen Eingabefelder ({@link GesamtFlotte}, {@link Flottenanfrage.Fahrzeug}) auf die Zellen
 * des Excel-Rechners, mit Beschriftung, Hinweis, Auswahlwerten und Vorbelegung aus den Tarifdaten. Die
 * Oberflaeche baut ihre Formulare aus diesem Katalog, damit Texte und Auswahllisten 1:1 dem Original entsprechen.
 */
public final class FeldKatalog {

    public enum Feldtyp { TEXT, ZAHL, PROZENT, DATUM, AUSWAHL }

    /**
     * @param name        Feldname in {@link GesamtFlotte}
     * @param zelle       Zelle im Blatt Gesamt-Flotte
     * @param typ         Eingabetyp
     * @param gruppe      Abschnitt des Blatts
     * @param bezeichnung Beschriftung (Spalte A)
     * @param hinweis     Erlaeuterung (Spalte D)
     * @param optionen    Auswahlwerte (Dropdown im Excel), sonst leer
     * @param vorgabe     Vorbelegung im Excel, sonst null
     */
    public record Feld(String name, String zelle, Feldtyp typ, String gruppe, String bezeichnung, String hinweis,
                       List<String> optionen, Object vorgabe) {
    }

    /** Spalte des Blatts Flotte. */
    public record FahrzeugSpalte(String name, String spalte, String bezeichnung, Feldtyp typ) {
    }

    private record Def(String name, String zelle, Feldtyp typ, String gruppe, String ersatzBezeichnung) {
    }

    private static final String G1 = "1. Allgemeine Angaben";
    private static final String G2 = "2. Schadenvergangenheit";
    private static final String G3 = "3. Darstellungen im Angebotsblatt";
    private static final String G4 = "4. Daten der Agentur";
    private static final String G5 = "5. Angaben für Angebotsdatenbank";

    private static final List<Def> DEFS = List.of(
            d("flottenname", "B5", Feldtyp.TEXT, G1), d("rahmenpolice", "B6", Feldtyp.TEXT, G1),
            d("angebotsdatum", "B7", Feldtyp.DATUM, G1), d("benutzerId", "B8", Feldtyp.TEXT, G1),
            d("flottengroesse", "B9", Feldtyp.AUSWAHL, G1), d("branche", "B11", Feldtyp.AUSWAHL, G1),
            d("brancheInfo", "B12", Feldtyp.TEXT, G1), d("plz", "B14", Feldtyp.ZAHL, G1),
            d("zahlungsart", "B15", Feldtyp.AUSWAHL, G1), d("khDeckung", "B16", Feldtyp.AUSWAHL, G1),
            d("gewinnbeteiligung", "B17", Feldtyp.AUSWAHL, G1), d("nachlass", "B18", Feldtyp.PROZENT, G1),
            d("zuschlag", "B19", Feldtyp.PROZENT, G1), d("agenturRabatt", "B20", Feldtyp.PROZENT, G1),
            d("honorarmaklerNachlass", "B21", Feldtyp.PROZENT, G1),
            d("dauerJahre", "B25", Feldtyp.ZAHL, G2), d("juengstesJahr", "B28", Feldtyp.ZAHL, G2),
            d("aufwandKH", "B30", Feldtyp.ZAHL, G2), d("aufwandKasko", "B31", Feldtyp.ZAHL, G2),
            d("aufwandGesamt", "B32", Feldtyp.ZAHL, G2), d("anzahlKH", "B35", Feldtyp.ZAHL, G2),
            d("anzahlKasko", "B36", Feldtyp.ZAHL, G2), d("anzahlGesamt", "B37", Feldtyp.ZAHL, G2),
            d("grossschadenAufwandKH", "B39", Feldtyp.ZAHL, G2), d("grossschadenAufwandKasko", "B40", Feldtyp.ZAHL, G2),
            d("grossschadenAnzahlKH", "B43", Feldtyp.ZAHL, G2), d("grossschadenAnzahlKasko", "B44", Feldtyp.ZAHL, G2),
            d("bestandsstrukturKonstant", "B46", Feldtyp.AUSWAHL, G2), d("wachstumsrate", "B48", Feldtyp.PROZENT, G2),
            d("monateLuecke", "B50", Feldtyp.ZAHL, G2), d("durchschnittAnzahlFzg", "B52", Feldtyp.ZAHL, G2),
            d("selbstbehalteKonstant", "B54", Feldtyp.AUSWAHL, G2), d("durchschnittSbKH", "B56", Feldtyp.ZAHL, G2),
            d("durchschnittSbKV", "B57", Feldtyp.ZAHL, G2), d("durchschnittSbKT", "B58", Feldtyp.ZAHL, G2),
            d("sbDarstellung", "B61", Feldtyp.AUSWAHL, G3),
            d("sbKH1", "B64", Feldtyp.ZAHL, G3), d("sbKH2", "B65", Feldtyp.ZAHL, G3),
            e("sbKombi1KV", "B66", G3, "1. SB-Kombination KV: KV-SB"), e("sbKombi1KT", "B67", G3, "1. SB-Kombination KV: KT-SB"),
            e("sbKombi2KV", "B68", G3, "2. SB-Kombination KV: KV-SB"), e("sbKombi2KT", "B69", G3, "2. SB-Kombination KV: KT-SB"),
            e("sbKombi3KV", "B70", G3, "3. SB-Kombination KV: KV-SB"), e("sbKombi3KT", "B71", G3, "3. SB-Kombination KV: KT-SB"),
            e("sbKombi4KV", "B72", G3, "4. SB-Kombination KV: KV-SB"), e("sbKombi4KT", "B73", G3, "4. SB-Kombination KV: KT-SB"),
            d("sbKT1", "B74", Feldtyp.ZAHL, G3), d("sbKT2", "B75", Feldtyp.ZAHL, G3), d("sbKT3", "B76", Feldtyp.ZAHL, G3),
            d("agenturdatenEingeben", "B80", Feldtyp.AUSWAHL, G4), d("agenturName", "B81", Feldtyp.TEXT, G4),
            d("agenturStrasse", "B82", Feldtyp.TEXT, G4), d("agenturOrt", "B83", Feldtyp.TEXT, G4),
            d("agenturTelefon", "B84", Feldtyp.TEXT, G4), d("agenturEmail", "B85", Feldtyp.TEXT, G4),
            d("versicherungsbeginn", "B89", Feldtyp.DATUM, G5), d("vorversicherer", "B90", Feldtyp.AUSWAHL, G5),
            d("vermittlerNr", "B91", Feldtyp.TEXT, G5), d("vdRd", "B92", Feldtyp.AUSWAHL, G5),
            d("maklerbetreuer", "B93", Feldtyp.TEXT, G5), d("servicebereich", "B94", Feldtyp.AUSWAHL, G5),
            d("status", "B95", Feldtyp.AUSWAHL, G5), d("bemerkungOeffentlich", "B96", Feldtyp.TEXT, G5),
            d("bemerkungIntern", "B97", Feldtyp.TEXT, G5), d("zustaendigUserId", "B98", Feldtyp.TEXT, G5),
            d("weiterleitungKU", "B99", Feldtyp.TEXT, G5), d("eingangsdatum", "B100", Feldtyp.DATUM, G5),
            d("sammelabrechnung", "B101", Feldtyp.AUSWAHL, G5));

    public static final List<FahrzeugSpalte> FAHRZEUG_SPALTEN = List.of(
            new FahrzeugSpalte("anzahl", "A", "# Fzge", Feldtyp.ZAHL),
            new FahrzeugSpalte("saisonMonate", "B", "Saison (Monate)", Feldtyp.ZAHL),
            new FahrzeugSpalte("akz", "C", "AKZ", Feldtyp.TEXT),
            new FahrzeugSpalte("segment", "D", "Segment", Feldtyp.TEXT),
            new FahrzeugSpalte("sfv", "E", "Sfv-Fzg", Feldtyp.AUSWAHL),
            new FahrzeugSpalte("gefahrgut", "F", "Gefahrgut & Linienfernverkehr", Feldtyp.TEXT),
            new FahrzeugSpalte("hersteller", "G", "Hersteller", Feldtyp.TEXT),
            new FahrzeugSpalte("typ", "H", "Typ & Masse", Feldtyp.TEXT),
            new FahrzeugSpalte("leistung", "I", "Leistung & Neuwert", Feldtyp.ZAHL),
            new FahrzeugSpalte("plaetze", "J", "Plätze", Feldtyp.ZAHL),
            new FahrzeugSpalte("sbKH", "K", "SB KH", Feldtyp.ZAHL),
            new FahrzeugSpalte("sbKV", "L", "SB KV", Feldtyp.ZAHL),
            new FahrzeugSpalte("sbKT", "M", "SB KT", Feldtyp.ZAHL),
            new FahrzeugSpalte("schutzbrief", "N", "Schutzbrief", Feldtyp.AUSWAHL),
            new FahrzeugSpalte("fahrerschutz", "O", "Fahrerschutz", Feldtyp.AUSWAHL),
            new FahrzeugSpalte("gap", "P", "GAP", Feldtyp.AUSWAHL),
            new FahrzeugSpalte("nachlass", "Q", "Nachlass bzw. Zuschlag", Feldtyp.PROZENT));

    private FeldKatalog() {
    }

    private static Def d(String name, String zelle, Feldtyp typ, String gruppe) {
        return new Def(name, zelle, typ, gruppe, null);
    }

    private static Def e(String name, String zelle, String gruppe, String bezeichnung) {
        return new Def(name, zelle, Feldtyp.ZAHL, gruppe, bezeichnung);
    }

    /** Alle Felder der Gesamt-Flotte mit Texten und Auswahlwerten der gegebenen Tarifversion. */
    public static List<Feld> felder(Tarifdaten t) {
        Map<String, List<String>> listen = t.auswahllisten().getOrDefault("Gesamt-Flotte", Map.of());
        List<Feld> felder = new ArrayList<>();
        for (Def d : DEFS) {
            int zeile = Integer.parseInt(d.zelle().substring(1));
            String bez = d.ersatzBezeichnung() != null ? d.ersatzBezeichnung()
                    : text(t.vorlagenwert("Gesamt-Flotte", zeile, 1));
            if (bez != null) {
                bez = bez.trim().replaceAll(":$", "").trim();
            }
            String hinweis = text(t.vorlagenwert("Gesamt-Flotte", zeile, 4));
            List<String> optionen = listen.getOrDefault(d.zelle(), List.of());
            Feldtyp typ = d.typ() == Feldtyp.AUSWAHL && optionen.isEmpty() ? Feldtyp.TEXT : d.typ();
            felder.add(new Feld(d.name(), d.zelle(), typ, d.gruppe(), bez, hinweis, optionen,
                    t.vorlagenwert("Gesamt-Flotte", zeile, 2)));
        }
        return felder;
    }

    private static String text(Object o) {
        return o == null ? null : o.toString();
    }

    /** Zellwerte (A1-Adresse im Blatt Gesamt-Flotte) der gesetzten Felder. */
    public static Map<String, Object> zellen(GesamtFlotte g) {
        Map<String, Object> z = new LinkedHashMap<>();
        if (g == null) {
            return z;
        }
        Map<String, RecordComponent> komponenten = new LinkedHashMap<>();
        for (RecordComponent rc : GesamtFlotte.class.getRecordComponents()) {
            komponenten.put(rc.getName(), rc);
        }
        for (Def d : DEFS) {
            RecordComponent rc = komponenten.get(d.name());
            if (rc == null) {
                throw new IllegalStateException("Feld fehlt in GesamtFlotte: " + d.name());
            }
            Object v;
            try {
                v = rc.getAccessor().invoke(g);
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException(ex);
            }
            if (v == null) {
                continue;
            }
            if (v instanceof LocalDate datum) {
                v = (double) ChronoUnit.DAYS.between(LocalDate.of(1899, 12, 30), datum);
            }
            z.put(d.zelle(), v);
        }
        return z;
    }

    /** Werte einer Fahrzeugzeile (Spalten A..Q) so, wie sie im Excel eingegeben wuerden. */
    public static List<Object> zeile(Flottenanfrage.Fahrzeug f) {
        List<Object> z = new ArrayList<>(17);
        z.add(f.anzahl());
        z.add(f.saisonMonate());
        z.add(f.akz());
        z.add(excelEingabe(f.segment()));
        z.add(kreuz(f.sfv()));
        z.add(f.gefahrgut());
        z.add(excelEingabe(f.hersteller()));
        z.add(excelEingabe(f.typ()));
        z.add(f.leistung());
        z.add(f.plaetze());
        z.add(f.sbKH());
        z.add(f.sbKV());
        z.add(f.sbKT());
        z.add(kreuz(f.schutzbrief()));
        z.add(kreuz(f.fahrerschutz()));
        z.add(kreuz(f.gap()));
        z.add(f.nachlass());
        return z;
    }

    private static Object kreuz(Boolean b) {
        return Boolean.TRUE.equals(b) ? "x" : null;
    }

    /**
     * Wie die Eingabe in eine Excel-Zelle: Ziffernfolgen werden zur Zahl (fuehrende Nullen entfallen), alles
     * andere bleibt Text.
     */
    static Object excelEingabe(String s) {
        if (s == null || s.isBlank()) {
            return null;
        }
        String t = s.trim();
        if (t.matches("[0-9]+([.,][0-9]+)?")) {
            return Double.parseDouble(t.replace(',', '.'));
        }
        return s;
    }

    /** Tableau-Zellen (B..D ab Zeile 9, je Jahr 9 Zeilen weiter) einer Bestands-Struktur. */
    public static Map<String, Object> tableau(Flottenanfrage.Bestandsstruktur b, int ersteZeile) {
        Map<String, Object> z = new LinkedHashMap<>();
        if (b == null) {
            return z;
        }
        for (int i = 0; i < Math.min(9, b.segmente().size()); i++) {
            Flottenanfrage.Vertraege v = b.segmente().get(i);
            if (v == null) {
                continue;
            }
            put(z, "B" + (ersteZeile + i), v.kh());
            put(z, "C" + (ersteZeile + i), v.kv());
            put(z, "D" + (ersteZeile + i), v.kt());
        }
        return z;
    }

    /** Zellen des Blatts Migration (C4:D12). */
    public static Map<String, Object> migration(List<Flottenanfrage.Migrationsnachlass> m) {
        Map<String, Object> z = new LinkedHashMap<>();
        for (Flottenanfrage.Migrationsnachlass n : m) {
            int zeile = 4 + n.segment().ordinal();
            put(z, "C" + zeile, n.kh());
            put(z, "D" + zeile, n.kasko());
        }
        return z;
    }

    private static void put(Map<String, Object> z, String zelle, Object v) {
        if (v != null) {
            z.put(zelle, v);
        }
    }

    /** Uebersetzt eine typisierte Anfrage in die Zellbelegung der Eingabeblaetter. */
    public static ZellEingabe zellEingabe(Flottenanfrage a) {
        List<List<Object>> flotte = new ArrayList<>();
        for (Flottenanfrage.Fahrzeug f : a.fahrzeuge()) {
            flotte.add(zeile(f));
        }
        Map<String, Object> tableaus = new LinkedHashMap<>();
        for (int j = 0; j < a.bestandsstrukturJeJahr().size(); j++) {
            tableaus.putAll(tableau(a.bestandsstrukturJeJahr().get(j), 9 + 9 * j));
        }
        return new ZellEingabe(zellen(a.gesamtFlotte()), flotte, migration(a.migrationsnachlaesse()),
                tableau(a.bestandsstruktur(), 9), tableaus);
    }
}

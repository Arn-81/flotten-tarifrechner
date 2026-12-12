package de.flotte.app.reporting;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

import de.flotte.app.stammdaten.Vermittler;
import de.flotte.app.stammdaten.Vertriebsweg;

/** Abgeleitete Merkmale fuer die Auswertung, mit den Regeln aus der AnbahnungsDB. */
public final class Merkmale {

    private Merkmale() {
    }

    /** Segment nach ANB-10: Umstellungsangebot, wenn die Vorversicherung die Wuerttembergische ist. */
    public enum Segment {
        NEU("Neugeschäft"), UMSTELLUNG("Umstellungsangebot WV Bestand"), OFFEN("nicht zugeordnet");

        private final String bezeichnung;

        Segment(String bezeichnung) {
            this.bezeichnung = bezeichnung;
        }

        public String bezeichnung() { return bezeichnung; }
    }

    /** Beginnklasse wie im VD/RD-Bericht (Spalte L): Jahresbeginn bei Beginn am 01.01., sonst unterjaehrig. */
    public enum Beginn {
        UNTERJAEHRIG("Unterjährig"), JAHRESBEGINN("01.01. Jahresbeginn"), OFFEN("ohne Beginn");

        private final String bezeichnung;

        Beginn(String bezeichnung) {
            this.bezeichnung = bezeichnung;
        }

        public String bezeichnung() { return bezeichnung; }
    }

    /**
     * ANB-10, Formel Spalte N der Vorlage VD-RD-Bericht2: SEARCH ist dort ohne Gross-/Kleinschreibung, „W.V.“ ist
     * woertlich gemeint.
     */
    public static Segment segment(String vorversicherer) {
        if (vorversicherer == null || vorversicherer.isBlank()) {
            return Segment.OFFEN;
        }
        String v = vorversicherer.toLowerCase(Locale.ROOT);
        return v.contains("wuertt") || v.contains("württ") || v.contains("w.v.") ? Segment.UMSTELLUNG : Segment.NEU;
    }

    public static Beginn beginn(LocalDate beginn) {
        if (beginn == null) {
            return Beginn.OFFEN;
        }
        return beginn.getDayOfMonth() == 1 && beginn.getMonthValue() == 1 ? Beginn.JAHRESBEGINN : Beginn.UNTERJAEHRIG;
    }

    public static String vertriebsweg(Vermittler v) {
        return v == null || v.getVertriebsweg() == null ? "ohne Vermittler" : v.getVertriebsweg().bezeichnung();
    }

    public static Vertriebsweg vertriebswegWert(Vermittler v) {
        return v == null ? null : v.getVertriebsweg();
    }

    public static String organisation(Vermittler v) {
        return v == null || v.getOrganisationseinheit() == null || v.getOrganisationseinheit().isBlank()
                ? "ohne RD/VD" : v.getOrganisationseinheit();
    }

    /** Preisbereiche fuer die Gewinn-/Verlustanalyse (Angebotspreis netto). */
    public record Band(String schluessel, String bezeichnung, BigDecimal ab, BigDecimal bis) {
        boolean enthaelt(BigDecimal w) {
            return w != null && w.compareTo(ab) >= 0 && (bis == null || w.compareTo(bis) < 0);
        }
    }

    public static final List<Band> PREISBAENDER = List.of(
            new Band("P1", "bis 10.000 €", BigDecimal.ZERO, new BigDecimal("10000")),
            new Band("P2", "10.000 bis 25.000 €", new BigDecimal("10000"), new BigDecimal("25000")),
            new Band("P3", "25.000 bis 50.000 €", new BigDecimal("25000"), new BigDecimal("50000")),
            new Band("P4", "50.000 bis 100.000 €", new BigDecimal("50000"), new BigDecimal("100000")),
            new Band("P5", "über 100.000 €", new BigDecimal("100000"), null));

    public static final List<Band> GROESSEN = List.of(
            new Band("G1", "10 bis 19 Fahrzeuge", BigDecimal.ZERO, new BigDecimal("20")),
            new Band("G2", "20 bis 49 Fahrzeuge", new BigDecimal("20"), new BigDecimal("50")),
            new Band("G3", "50 bis 99 Fahrzeuge", new BigDecimal("50"), new BigDecimal("100")),
            new Band("G4", "ab 100 Fahrzeuge", new BigDecimal("100"), null));

    public static Band band(List<Band> baender, BigDecimal w) {
        return baender.stream().filter(b -> b.enthaelt(w)).findFirst().orElse(null);
    }

    /** Anteil in Prozent mit einer Nachkommastelle; null, wenn der Nenner 0 ist. */
    public static BigDecimal quote(long zaehler, long nenner) {
        return nenner == 0 ? null : BigDecimal.valueOf(zaehler * 100.0 / nenner).setScale(1, RoundingMode.HALF_UP);
    }

    public static BigDecimal summe(BigDecimal a, BigDecimal b) {
        return a == null ? b : b == null ? a : a.add(b);
    }

    public static BigDecimal null0(BigDecimal b) {
        return b == null ? BigDecimal.ZERO : b;
    }

    /** Median ganzer Zahlen; null bei leerer Liste. */
    public static BigDecimal median(List<Long> werte) {
        if (werte.isEmpty()) {
            return null;
        }
        List<Long> s = werte.stream().sorted().toList();
        int n = s.size();
        double m = n % 2 == 1 ? s.get(n / 2) : (s.get(n / 2 - 1) + s.get(n / 2)) / 2.0;
        return BigDecimal.valueOf(m).setScale(1, RoundingMode.HALF_UP);
    }
}

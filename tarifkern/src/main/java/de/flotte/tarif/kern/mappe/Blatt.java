package de.flotte.tarif.kern.mappe;

import java.util.HashMap;
import java.util.Map;

import de.flotte.tarif.kern.formel.Knoten;

/**
 * Ein Tabellenblatt als duenn besetzte Zellmenge. Zwei Ebenen: die unveraenderliche Vorlage aus den Tarifdaten
 * und eine Ueberlagerung mit den Schreibzugriffen der aktuellen Berechnung. So kostet eine neue Berechnung keine
 * Kopie der (grossen) Tarifblaetter.
 */
public final class Blatt {

    /** Inhalt einer Zelle in der Vorlage: entweder ein Wert oder eine Formel. */
    public record Inhalt(Object wert, String formelText, Knoten formel) {
        public boolean istFormel() {
            return formel != null;
        }
    }

    /** Markiert eine ueberschriebene, aber geleerte Zelle. */
    static final Object GELEERT = new Object();

    private final String name;
    private final Map<Long, Inhalt> vorlage;
    private final Map<Long, Object> ueberlagerung = new HashMap<>();
    private int maxZeileVorlage;

    Blatt(String name, Map<Long, Inhalt> vorlage, int maxZeileVorlage) {
        this.name = name;
        this.vorlage = vorlage;
        this.maxZeileVorlage = maxZeileVorlage;
    }

    public String name() {
        return name;
    }

    static long schluessel(int zeile, int spalte) {
        return ((long) zeile << 20) | spalte;
    }

    /** Liefert den gespeicherten Inhalt: Wert (Double/String/Boolean), Formel-Inhalt oder null fuer leer. */
    Object roh(int zeile, int spalte) {
        long k = schluessel(zeile, spalte);
        if (ueberlagerung.containsKey(k)) {
            Object o = ueberlagerung.get(k);
            return o == GELEERT ? null : o;
        }
        Inhalt i = vorlage.get(k);
        if (i == null) {
            return null;
        }
        return i.istFormel() ? i : i.wert();
    }

    void setze(int zeile, int spalte, Object wert) {
        ueberlagerung.put(schluessel(zeile, spalte), wert == null ? GELEERT : wert);
    }

    Map<Long, Inhalt> vorlageIntern() {
        return vorlage;
    }

    /** Erzeugt eine Vorlage (nur fuer das Laden der Tarifdaten). */
    /** Konstanter Vorlagenwert (Text oder Zahl) einer Zelle; null bei Formel oder leerer Zelle. */
    public Object vorlagenwert(int zeile, int spalte) {
        Inhalt i = vorlage.get(zellschluessel(zeile, spalte));
        return i == null || i.istFormel() ? null : i.wert();
    }

    public static Blatt vorlage(String name, Map<Long, Inhalt> zellen, int maxZeile) {
        return new Blatt(name, java.util.Collections.unmodifiableMap(zellen), maxZeile);
    }

    public static int zeileAus(long schluessel) {
        return (int) (schluessel >> 20);
    }

    public static int spalteAus(long schluessel) {
        return (int) (schluessel & 0xFFFFF);
    }

    public static long zellschluessel(int zeile, int spalte) {
        return schluessel(zeile, spalte);
    }

    int maxZeileVorlage() {
        return maxZeileVorlage;
    }
}

package de.flotte.tarif.kern.mappe;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import de.flotte.tarif.kern.formel.Auswerter;
import de.flotte.tarif.kern.formel.Fehler;

/**
 * Arbeitsmappe einer einzelnen Berechnung: alle Tarifblaetter (Vorlage aus den Tarifdaten) plus die Schreibzugriffe
 * des Rechenablaufs. Formeln werden bei Bedarf ausgewertet (wie Excel bei automatischer Berechnung); jeder
 * Schreibzugriff verwirft die zwischengespeicherten Formelergebnisse.
 *
 * <p>Zellwerte sind {@code null} (leer), {@link Double}, {@link String}, {@link Boolean} oder {@link Fehler}.
 */
public final class Arbeitsmappe {

    private final Map<String, Blatt> blaetter = new LinkedHashMap<>();
    private final Map<Long, Object> cache = new HashMap<>();
    private final Map<String, Integer> blattIndex = new HashMap<>();
    private final Auswerter auswerter;

    public Arbeitsmappe(Map<String, Blatt> vorlagen, double heuteSerial) {
        int i = 0;
        for (Map.Entry<String, Blatt> e : vorlagen.entrySet()) {
            Blatt b = e.getValue();
            blaetter.put(e.getKey(), new Blatt(b.name(), vorlageVon(b), b.maxZeileVorlage()));
            blattIndex.put(e.getKey(), i++);
        }
        this.auswerter = new Auswerter(this, heuteSerial);
    }

    private static Map<Long, Blatt.Inhalt> vorlageVon(Blatt b) {
        return b.vorlageIntern();
    }

    public boolean hatBlatt(String name) {
        return blaetter.containsKey(name);
    }

    private Blatt blatt(String name) {
        Blatt b = blaetter.get(name);
        if (b == null) {
            throw new IllegalArgumentException("Unbekanntes Blatt: " + name);
        }
        return b;
    }

    /** Ausgewerteter Zellwert (wie {@code Range.Value} in VBA). */
    public Object wert(String blatt, int zeile, int spalte) {
        Object roh = blatt(blatt).roh(zeile, spalte);
        if (roh instanceof Blatt.Inhalt inhalt) {
            long k = cacheSchluessel(blatt, zeile, spalte);
            if (cache.containsKey(k)) {
                return cache.get(k);
            }
            Object w = auswerter.werteAus(inhalt.formel(), blatt);
            cache.put(k, w);
            return w;
        }
        return roh;
    }

    /** True, wenn die Zelle einen Inhalt hat (Wert oder Formel). Entspricht {@code Not IsEmpty(...)}. */
    public boolean hatInhalt(String blatt, int zeile, int spalte) {
        return blatt(blatt).roh(zeile, spalte) != null;
    }

    public void setze(String blatt, int zeile, int spalte, Object wert) {
        if (wert instanceof Integer i) {
            wert = i.doubleValue();
        } else if (wert instanceof Long l) {
            wert = l.doubleValue();
        } else if ("".equals(wert)) {
            wert = null; // Excel: Range.Value = "" leert die Zelle
        }
        blatt(blatt).setze(zeile, spalte, wert);
        cache.clear();
    }

    public void leere(String blatt, int zeile, int spalte) {
        setze(blatt, zeile, spalte, null);
    }

    /** Excel {@code Range.End(xlDown).Row} fuer eine Startzelle. */
    public int endeNachUnten(String blatt, int zeile, int spalte) {
        int max = Math.max(blatt(blatt).maxZeileVorlage(), 1) + 5000;
        int r = zeile;
        if (hatInhalt(blatt, r, spalte) && hatInhalt(blatt, r + 1, spalte)) {
            while (hatInhalt(blatt, r + 1, spalte)) {
                r++;
            }
            return r;
        }
        r++;
        while (r < max && !hatInhalt(blatt, r, spalte)) {
            r++;
        }
        return r >= max ? 1048576 : r;
    }

    private long cacheSchluessel(String blatt, int zeile, int spalte) {
        return ((long) blattIndex.get(blatt) << 40) | Blatt.schluessel(zeile, spalte);
    }
}

package de.flotte.tarif.web;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

import de.flotte.tarif.kern.daten.Tarifdaten;

/**
 * Nachschlagelisten fuer die Eingabe (Segmente in Klartext, Typklassenverzeichnis). Liest nur die Tarifdaten,
 * enthaelt keine Rechenlogik; ob eine Eingabe passt, entscheidet weiterhin der Rechner.
 */
@Component
public class Eingabehilfen {

    /** Segment aus dem Blatt „Segmente“: Kuerzel (Alternative 1), WKZ (Alternative 2), Klartext. */
    public record FahrzeugSegment(String kuerzel, String wkz, String bezeichnung) {
    }

    /** Zeile des Typklassenverzeichnisses Pkw. */
    public record Typklasse(String hsn, String tsn, Integer kw, Integer hubraum, Integer klasseKH, Integer klasseKV,
                            Integer klasseKT) {
    }

    private final Map<String, Map<String, List<Typklasse>>> typklassen = new ConcurrentHashMap<>();

    public List<FahrzeugSegment> segmente(Tarifdaten t) {
        List<FahrzeugSegment> l = new ArrayList<>();
        for (int z = 10; z < 200; z++) {
            Object wkz = t.vorlagenwert("Segmente", z, 2);
            Object text = t.vorlagenwert("Segmente", z, 3);
            if (wkz == null || text == null) {
                if (!l.isEmpty()) {
                    break;
                }
                continue;
            }
            String bez = text.toString().replaceFirst("^WKZ \\d+:\\s*", "").trim();
            l.add(new FahrzeugSegment(text(t.vorlagenwert("Segmente", z, 1)), text(wkz), bez));
        }
        return l;
    }

    /** Typklassen zu einer HSN, optional gefiltert nach TSN-Anfang; hoechstens {@code max} Treffer. */
    public List<Typklasse> typklassen(Tarifdaten t, String hsn, String tsn, int max) {
        Map<String, List<Typklasse>> index = typklassen.computeIfAbsent(t.id(), k -> index(t));
        String h = normHsn(hsn);
        List<Typklasse> l = index.getOrDefault(h, List.of());
        String praefix = tsn == null ? "" : tsn.trim().toUpperCase(Locale.ROOT);
        return l.stream().filter(x -> x.tsn().startsWith(praefix)).limit(max).toList();
    }

    private static Map<String, List<Typklasse>> index(Tarifdaten t) {
        Map<String, List<Typklasse>> m = new LinkedHashMap<>();
        int leer = 0;
        for (int z = 4; leer < 20; z++) {
            Object hsn = t.vorlagenwert("typkl", z, 1);
            Object tsn = t.vorlagenwert("typkl", z, 2);
            if (hsn == null || tsn == null) {
                leer++;
                continue;
            }
            leer = 0;
            Typklasse k = new Typklasse(normHsn(text(hsn)), text(tsn).toUpperCase(Locale.ROOT),
                    ganz(t.vorlagenwert("typkl", z, 3)), ganz(t.vorlagenwert("typkl", z, 4)),
                    ganz(t.vorlagenwert("typkl", z, 5)), ganz(t.vorlagenwert("typkl", z, 6)),
                    ganz(t.vorlagenwert("typkl", z, 7)));
            m.computeIfAbsent(k.hsn(), x -> new ArrayList<>()).add(k);
        }
        m.replaceAll((k, v) -> Collections.unmodifiableList(v));
        return m;
    }

    private static String normHsn(String hsn) {
        if (hsn == null) {
            return "";
        }
        String s = hsn.trim();
        return s.matches("\\d+") ? String.valueOf(Integer.parseInt(s)) : s.toUpperCase(Locale.ROOT);
    }

    private static String text(Object o) {
        if (o instanceof Number n && n.doubleValue() == Math.rint(n.doubleValue())) {
            return String.valueOf(n.longValue());
        }
        return o == null ? "" : o.toString().trim();
    }

    private static Integer ganz(Object o) {
        if (o instanceof Number n) {
            return (int) Math.round(n.doubleValue());
        }
        try {
            return o == null ? null : (int) Math.round(Double.parseDouble(o.toString().trim()));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}

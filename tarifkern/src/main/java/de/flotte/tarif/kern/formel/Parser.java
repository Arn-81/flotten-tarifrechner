package de.flotte.tarif.kern.formel;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Parser fuer die im Rechner verwendete Teilmenge der Excel-Formelsprache (englische Notation, wie in der
 * xlsx-Datei gespeichert): Zahlen, Texte, Zell- und Bereichsbezuege (auch blattuebergreifend, auch
 * {@code 'Blatt'!A1:'Blatt'!B2}), Operatoren {@code + - * / ^ & = <> < > <= >=}, unaeres Minus, Prozent und
 * Funktionsaufrufe.
 */
public final class Parser {

    private final String s;
    private int p;

    private Parser(String s) {
        this.s = s;
    }

    public static Knoten parse(String formel) {
        String f = formel.startsWith("=") ? formel.substring(1) : formel;
        Parser parser = new Parser(f);
        Knoten k = parser.vergleich();
        parser.leer();
        if (parser.p != parser.s.length()) {
            throw new IllegalArgumentException("Unerwartetes Zeichen an Position " + parser.p + " in: " + formel);
        }
        return k;
    }

    private void leer() {
        while (p < s.length() && Character.isWhitespace(s.charAt(p))) {
            p++;
        }
    }

    private boolean nimm(String t) {
        leer();
        if (s.startsWith(t, p)) {
            p += t.length();
            return true;
        }
        return false;
    }

    private Knoten vergleich() {
        Knoten l = verkettung();
        while (true) {
            leer();
            String op = null;
            for (String c : new String[] {"<>", "<=", ">=", "=", "<", ">"}) {
                if (s.startsWith(c, p)) {
                    op = c;
                    break;
                }
            }
            if (op == null) {
                return l;
            }
            p += op.length();
            l = new Knoten.Binaer(op, l, verkettung());
        }
    }

    private Knoten verkettung() {
        Knoten l = summe();
        while (nimm("&")) {
            l = new Knoten.Binaer("&", l, summe());
        }
        return l;
    }

    private Knoten summe() {
        Knoten l = produkt();
        while (true) {
            leer();
            if (p < s.length() && (s.charAt(p) == '+' || s.charAt(p) == '-')) {
                char op = s.charAt(p++);
                l = new Knoten.Binaer(String.valueOf(op), l, produkt());
            } else {
                return l;
            }
        }
    }

    private Knoten produkt() {
        Knoten l = potenz();
        while (true) {
            leer();
            if (p < s.length() && (s.charAt(p) == '*' || s.charAt(p) == '/')) {
                char op = s.charAt(p++);
                l = new Knoten.Binaer(String.valueOf(op), l, potenz());
            } else {
                return l;
            }
        }
    }

    private Knoten potenz() {
        Knoten l = unaer();
        while (nimm("^")) {
            l = new Knoten.Binaer("^", l, unaer());
        }
        return l;
    }

    /** In Excel bindet das unaere Minus staerker als ^ (=-2^2 ergibt 4). */
    private Knoten unaer() {
        leer();
        if (p < s.length() && (s.charAt(p) == '-' || s.charAt(p) == '+')) {
            char op = s.charAt(p++);
            Knoten o = unaer();
            return op == '-' ? new Knoten.Unaer('-', o) : o;
        }
        Knoten k = primaer();
        while (nimm("%")) {
            k = new Knoten.Prozent(k);
        }
        return k;
    }

    private Knoten primaer() {
        leer();
        if (p >= s.length()) {
            throw new IllegalArgumentException("Formel endet unerwartet: " + s);
        }
        char c = s.charAt(p);
        if (c == '(') {
            p++;
            Knoten k = vergleich();
            if (!nimm(")")) {
                throw new IllegalArgumentException("')' erwartet: " + s);
            }
            return k;
        }
        if (c == '"') {
            StringBuilder b = new StringBuilder();
            p++;
            while (true) {
                if (p >= s.length()) {
                    throw new IllegalArgumentException("Text nicht abgeschlossen: " + s);
                }
                char d = s.charAt(p++);
                if (d == '"') {
                    if (p < s.length() && s.charAt(p) == '"') {
                        b.append('"');
                        p++;
                    } else {
                        break;
                    }
                } else {
                    b.append(d);
                }
            }
            return new Knoten.Text(b.toString());
        }
        if (Character.isDigit(c) || c == '.') {
            int start = p;
            while (p < s.length() && (Character.isDigit(s.charAt(p)) || s.charAt(p) == '.')) {
                p++;
            }
            if (p < s.length() && (s.charAt(p) == 'E' || s.charAt(p) == 'e')) {
                int merke = p;
                p++;
                if (p < s.length() && (s.charAt(p) == '+' || s.charAt(p) == '-')) {
                    p++;
                }
                if (p < s.length() && Character.isDigit(s.charAt(p))) {
                    while (p < s.length() && Character.isDigit(s.charAt(p))) {
                        p++;
                    }
                } else {
                    p = merke;
                }
            }
            return new Knoten.Zahl(Double.parseDouble(s.substring(start, p)));
        }
        // Blattname in Hochkommas
        String blatt = null;
        if (c == '\'') {
            int ende = s.indexOf("'!", p + 1);
            blatt = s.substring(p + 1, ende).replace("''", "'");
            p = ende + 2;
            return bezugAb(blatt);
        }
        // Bezeichner: Funktion, Blattname, Zellbezug oder TRUE/FALSE
        int start = p;
        while (p < s.length() && (Character.isLetterOrDigit(s.charAt(p)) || s.charAt(p) == '_' || s.charAt(p) == '.'
                || s.charAt(p) == '$')) {
            p++;
        }
        String id = s.substring(start, p);
        leer();
        if (p < s.length() && s.charAt(p) == '(') {
            p++;
            List<Knoten> args = new ArrayList<>();
            leer();
            if (!nimm(")")) {
                do {
                    args.add(vergleich());
                } while (nimm(","));
                if (!nimm(")")) {
                    throw new IllegalArgumentException("')' nach Argumenten erwartet: " + s);
                }
            }
            return new Knoten.Funktion(id.toUpperCase(Locale.ROOT), args);
        }
        if (p < s.length() && s.charAt(p) == '!') {
            p++;
            return bezugAb(id);
        }
        if (id.equalsIgnoreCase("TRUE")) {
            return new Knoten.Wahrheitswert(true);
        }
        if (id.equalsIgnoreCase("FALSE")) {
            return new Knoten.Wahrheitswert(false);
        }
        p = start;
        return bezugAb(null);
    }

    /** Liest einen Zellbezug oder Bereich ab der aktuellen Position. */
    private Knoten bezugAb(String blatt) {
        int[] a = zelle();
        if (p < s.length() && s.charAt(p) == ':') {
            p++;
            String blatt2 = blatt;
            // Variante 'Blatt'!A1:'Blatt'!B2
            if (p < s.length() && s.charAt(p) == '\'') {
                int ende = s.indexOf("'!", p + 1);
                blatt2 = s.substring(p + 1, ende);
                p = ende + 2;
            }
            if (blatt2 != null && blatt != null && !blatt2.equals(blatt)) {
                throw new IllegalArgumentException("Bereich ueber mehrere Blaetter nicht unterstuetzt: " + s);
            }
            int[] b = zelle();
            return new Knoten.Bereich(blatt, Math.min(a[0], b[0]), Math.min(a[1], b[1]),
                    Math.max(a[0], b[0]), Math.max(a[1], b[1]));
        }
        return new Knoten.Bezug(blatt, a[0], a[1]);
    }

    private int[] zelle() {
        if (p < s.length() && s.charAt(p) == '$') {
            p++;
        }
        int spalte = 0;
        int start = p;
        while (p < s.length() && Character.isLetter(s.charAt(p))) {
            spalte = spalte * 26 + (Character.toUpperCase(s.charAt(p)) - 'A' + 1);
            p++;
        }
        if (p == start) {
            throw new IllegalArgumentException("Zellbezug erwartet an Position " + p + ": " + s);
        }
        if (p < s.length() && s.charAt(p) == '$') {
            p++;
        }
        int zeile = 0;
        start = p;
        while (p < s.length() && Character.isDigit(s.charAt(p))) {
            zeile = zeile * 10 + (s.charAt(p) - '0');
            p++;
        }
        if (p == start) {
            throw new IllegalArgumentException("Zeilennummer erwartet an Position " + p + ": " + s);
        }
        return new int[] {zeile, spalte};
    }
}

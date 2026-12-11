package de.flotte.tarif.kern.formel;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import de.flotte.tarif.kern.mappe.Arbeitsmappe;

/**
 * Wertet Formel-ASTs mit Excel-Semantik aus (Typumwandlung, Fehlerfortpflanzung, Leerzellen, Vergleich von Texten
 * ohne Beachtung der Gross-/Kleinschreibung). Unterstuetzt genau die Funktionen, die im Rechner vorkommen.
 */
public final class Auswerter {

    /** Ergebnis eines Bereichsbezugs (nur als Funktionsargument zulaessig). */
    record BereichWert(String blatt, int z1, int s1, int z2, int s2) {
        int zeilen() {
            return z2 - z1 + 1;
        }

        int spalten() {
            return s2 - s1 + 1;
        }
    }

    private final Arbeitsmappe mappe;
    private final double heute;
    private int tiefe;

    public Auswerter(Arbeitsmappe mappe, double heuteSerial) {
        this.mappe = mappe;
        this.heute = heuteSerial;
    }

    public Object werteAus(Knoten k, String blatt) {
        if (++tiefe > 2000) {
            throw new IllegalStateException("Zirkelbezug oder zu tiefe Formelkette in Blatt " + blatt);
        }
        try {
            Object w = eval(k, blatt);
            if (w instanceof BereichWert b) {
                // Einzelzelle als Bereich (z. B. =A1:A1) oder implizite Schnittmenge: erste Zelle
                return mappe.wert(b.blatt(), b.z1(), b.s1());
            }
            return w;
        } finally {
            tiefe--;
        }
    }

    private Object eval(Knoten k, String blatt) {
        return switch (k) {
            case Knoten.Zahl z -> z.wert();
            case Knoten.Text t -> t.wert();
            case Knoten.Wahrheitswert w -> w.wert();
            case Knoten.Bezug b -> mappe.wert(b.blatt() == null ? blatt : b.blatt(), b.zeile(), b.spalte());
            case Knoten.Bereich b -> new BereichWert(b.blatt() == null ? blatt : b.blatt(), b.zeile1(), b.spalte1(),
                    b.zeile2(), b.spalte2());
            case Knoten.Unaer u -> {
                Object o = skalar(eval(u.operand(), blatt));
                if (o instanceof Fehler) {
                    yield o;
                }
                Object z = zahl(o);
                yield z instanceof Double d ? -d : z;
            }
            case Knoten.Prozent pr -> {
                Object z = zahl(skalar(eval(pr.operand(), blatt)));
                yield z instanceof Double d ? d / 100.0 : z;
            }
            case Knoten.Binaer bi -> binaer(bi, blatt);
            case Knoten.Funktion f -> funktion(f, blatt);
        };
    }

    private Object skalar(Object o) {
        if (o instanceof BereichWert b) {
            return mappe.wert(b.blatt(), b.z1(), b.s1());
        }
        return o;
    }

    // ---------------------------------------------------------------- Umwandlungen

    /** Wert als Zahl fuer Arithmetik: leer = 0, Wahrheitswert = 1/0, Text muss numerisch sein. */
    static Object zahl(Object o) {
        if (o == null) {
            return 0.0;
        }
        if (o instanceof Double) {
            return o;
        }
        if (o instanceof Boolean b) {
            return b ? 1.0 : 0.0;
        }
        if (o instanceof Fehler) {
            return o;
        }
        String t = ((String) o).trim();
        try {
            return Double.parseDouble(t);
        } catch (NumberFormatException e) {
            return Fehler.WERT;
        }
    }

    private static Object wahr(Object o) {
        if (o == null) {
            return false;
        }
        if (o instanceof Boolean) {
            return o;
        }
        if (o instanceof Double d) {
            return d != 0.0;
        }
        if (o instanceof Fehler) {
            return o;
        }
        String t = (String) o;
        if (t.equalsIgnoreCase("TRUE")) {
            return true;
        }
        if (t.equalsIgnoreCase("FALSE")) {
            return false;
        }
        return Fehler.WERT;
    }

    private static String text(Object o) {
        if (o == null) {
            return "";
        }
        if (o instanceof Double d) {
            return zahlAlsText(d);
        }
        if (o instanceof Boolean b) {
            return b ? "TRUE" : "FALSE";
        }
        return o.toString();
    }

    static String zahlAlsText(double d) {
        if (d == Math.rint(d) && Math.abs(d) < 1e15) {
            return Long.toString((long) d);
        }
        return new BigDecimal(String.format(Locale.ROOT, "%.15g", d)).stripTrailingZeros().toPlainString();
    }

    // ---------------------------------------------------------------- Operatoren

    private Object binaer(Knoten.Binaer bi, String blatt) {
        Object l = skalar(eval(bi.links(), blatt));
        Object r = skalar(eval(bi.rechts(), blatt));
        if (l instanceof Fehler) {
            return l;
        }
        if (r instanceof Fehler) {
            return r;
        }
        String op = bi.op();
        switch (op) {
            case "&":
                return text(l) + text(r);
            case "=", "<>", "<", ">", "<=", ">=":
                int c = vergleiche(l, r);
                return switch (op) {
                    case "=" -> c == 0;
                    case "<>" -> c != 0;
                    case "<" -> c < 0;
                    case ">" -> c > 0;
                    case "<=" -> c <= 0;
                    default -> c >= 0;
                };
            default:
                break;
        }
        Object a = zahl(l);
        Object b = zahl(r);
        if (a instanceof Fehler) {
            return a;
        }
        if (b instanceof Fehler) {
            return b;
        }
        double x = (Double) a;
        double y = (Double) b;
        return switch (op) {
            case "+" -> x + y;
            case "-" -> x - y;
            case "*" -> x * y;
            case "/" -> y == 0.0 ? Fehler.DIV0 : x / y;
            case "^" -> potenz(x, y);
            default -> throw new IllegalStateException("Operator " + op);
        };
    }

    private static Object potenz(double x, double y) {
        if (x == 0.0 && y == 0.0) {
            return Fehler.NUM;
        }
        if (x == 0.0 && y < 0) {
            return Fehler.DIV0;
        }
        double e = Math.pow(x, y);
        if (Double.isNaN(e) || Double.isInfinite(e)) {
            return Fehler.NUM;
        }
        return e;
    }

    /** Excel-Vergleich: Zahlen < Texte < Wahrheitswerte; leer wird je nach Gegenseite 0, "" oder FALSE. */
    static int vergleiche(Object l, Object r) {
        if (l == null && r == null) {
            return 0;
        }
        if (l == null) {
            l = r instanceof String ? "" : r instanceof Boolean ? Boolean.FALSE : (Object) 0.0;
        }
        if (r == null) {
            r = l instanceof String ? "" : l instanceof Boolean ? Boolean.FALSE : (Object) 0.0;
        }
        int tl = rang(l);
        int tr = rang(r);
        if (tl != tr) {
            return Integer.compare(tl, tr);
        }
        if (l instanceof Double a) {
            return Double.compare(a, (Double) r) == 0 ? 0 : (a < (Double) r ? -1 : 1);
        }
        if (l instanceof String a) {
            int c = a.toLowerCase(Locale.GERMAN).compareTo(((String) r).toLowerCase(Locale.GERMAN));
            return Integer.signum(c);
        }
        return Boolean.compare((Boolean) l, (Boolean) r);
    }

    private static int rang(Object o) {
        if (o instanceof Double) {
            return 0;
        }
        if (o instanceof String) {
            return 1;
        }
        return 2;
    }

    // ---------------------------------------------------------------- Funktionen

    private Object funktion(Knoten.Funktion f, String blatt) {
        List<Knoten> a = f.argumente();
        switch (f.name()) {
            case "IF": {
                Object c = wahr(skalar(eval(a.get(0), blatt)));
                if (c instanceof Fehler) {
                    return c;
                }
                if ((Boolean) c) {
                    return a.size() > 1 ? leerAlsNull(skalar(eval(a.get(1), blatt))) : Boolean.TRUE;
                }
                return a.size() > 2 ? leerAlsNull(skalar(eval(a.get(2), blatt))) : Boolean.FALSE;
            }
            case "AND", "OR": {
                boolean und = f.name().equals("AND");
                boolean erg = und;
                boolean irgendwas = false;
                for (Knoten k : a) {
                    Object v = eval(k, blatt);
                    List<Object> werte = new ArrayList<>();
                    if (v instanceof BereichWert b) {
                        for (Object o : zellen(b)) {
                            if (o instanceof Double || o instanceof Boolean || o instanceof Fehler) {
                                werte.add(o);
                            }
                        }
                    } else {
                        werte.add(v);
                    }
                    for (Object o : werte) {
                        Object w = wahr(o);
                        if (w instanceof Fehler) {
                            return w;
                        }
                        irgendwas = true;
                        erg = und ? erg && (Boolean) w : erg || (Boolean) w;
                    }
                }
                return irgendwas ? erg : Fehler.WERT;
            }
            case "SUM", "PRODUCT", "MIN", "MAX": {
                List<Double> zahlen = new ArrayList<>();
                for (Knoten k : a) {
                    Object v = eval(k, blatt);
                    if (v instanceof BereichWert b) {
                        for (Object o : zellen(b)) {
                            if (o instanceof Fehler) {
                                return o;
                            }
                            if (o instanceof Double d) {
                                zahlen.add(d);
                            }
                        }
                    } else {
                        Object z = zahl(v);
                        if (z instanceof Fehler) {
                            return z;
                        }
                        zahlen.add((Double) z);
                    }
                }
                switch (f.name()) {
                    case "SUM": {
                        double s = 0;
                        for (double d : zahlen) {
                            s += d;
                        }
                        return s;
                    }
                    case "PRODUCT": {
                        if (zahlen.isEmpty()) {
                            return 0.0;
                        }
                        double s = 1;
                        for (double d : zahlen) {
                            s *= d;
                        }
                        return s;
                    }
                    case "MIN":
                        return zahlen.stream().mapToDouble(Double::doubleValue).min().orElse(0.0);
                    default:
                        return zahlen.stream().mapToDouble(Double::doubleValue).max().orElse(0.0);
                }
            }
            case "SUMPRODUCT": {
                List<List<Object>> arrays = new ArrayList<>();
                int n = -1;
                for (Knoten k : a) {
                    Object v = eval(k, blatt);
                    List<Object> werte;
                    if (v instanceof BereichWert b) {
                        werte = zellen(b);
                    } else {
                        werte = List.of(v == null ? 0.0 : v);
                    }
                    if (n >= 0 && werte.size() != n) {
                        return Fehler.WERT;
                    }
                    n = werte.size();
                    arrays.add(werte);
                }
                double s = 0;
                for (int i = 0; i < n; i++) {
                    double prod = 1;
                    for (List<Object> arr : arrays) {
                        Object o = arr.get(i);
                        if (o instanceof Fehler) {
                            return o;
                        }
                        prod *= o instanceof Double d ? d : 0.0;
                    }
                    s += prod;
                }
                return s;
            }
            case "ROUND": {
                Object x = zahl(skalar(eval(a.get(0), blatt)));
                Object n = zahl(skalar(eval(a.get(1), blatt)));
                if (x instanceof Fehler) {
                    return x;
                }
                if (n instanceof Fehler) {
                    return n;
                }
                return excelRound((Double) x, (int) Math.floor((Double) n));
            }
            case "INT": {
                Object x = zahl(skalar(eval(a.get(0), blatt)));
                return x instanceof Double d ? Math.floor(d) : x;
            }
            case "ABS": {
                Object x = zahl(skalar(eval(a.get(0), blatt)));
                return x instanceof Double d ? Math.abs(d) : x;
            }
            case "EXP": {
                Object x = zahl(skalar(eval(a.get(0), blatt)));
                return x instanceof Double d ? Math.exp(d) : x;
            }
            case "LN": {
                Object x = zahl(skalar(eval(a.get(0), blatt)));
                if (x instanceof Double d) {
                    return d <= 0 ? Fehler.NUM : Math.log(d);
                }
                return x;
            }
            case "TRIM": {
                Object x = skalar(eval(a.get(0), blatt));
                if (x instanceof Fehler) {
                    return x;
                }
                return text(x).trim().replaceAll(" +", " ");
            }
            case "TODAY":
                return heute;
            case "VLOOKUP":
                return sverweis(a, blatt);
            default:
                return Fehler.NAME;
        }
    }

    private static Object leerAlsNull(Object o) {
        return o == null ? 0.0 : o; // Excel: =IF(..;A1) mit leerem A1 liefert 0
    }

    private Object sverweis(List<Knoten> a, String blatt) {
        Object such = skalar(eval(a.get(0), blatt));
        if (such instanceof Fehler) {
            return such;
        }
        Object bereich = eval(a.get(1), blatt);
        if (!(bereich instanceof BereichWert b)) {
            return Fehler.WERT;
        }
        Object sp = zahl(skalar(eval(a.get(2), blatt)));
        if (sp instanceof Fehler) {
            return sp;
        }
        int spalte = (int) Math.floor((Double) sp);
        if (spalte < 1 || spalte > b.spalten()) {
            return Fehler.BEZUG;
        }
        boolean ungefaehr = true;
        if (a.size() > 3) {
            Object u = wahr(skalar(eval(a.get(3), blatt)));
            if (u instanceof Fehler) {
                return u;
            }
            ungefaehr = (Boolean) u;
        }
        if (such == null) {
            such = 0.0;
        }
        int treffer = -1;
        for (int z = b.z1(); z <= b.z2(); z++) {
            Object v = mappe.wert(b.blatt(), z, b.s1());
            if (v == null) {
                continue;
            }
            if (rang(v) != rang(such)) {
                continue;
            }
            int c = vergleiche(v, such);
            if (!ungefaehr) {
                if (c == 0) {
                    treffer = z;
                    break;
                }
            } else {
                if (c <= 0) {
                    treffer = z;
                } else {
                    break;
                }
            }
        }
        if (treffer < 0) {
            return Fehler.NV;
        }
        Object w = mappe.wert(b.blatt(), treffer, b.s1() + spalte - 1);
        return w == null ? 0.0 : w;
    }

    private List<Object> zellen(BereichWert b) {
        List<Object> l = new ArrayList<>(b.zeilen() * b.spalten());
        for (int z = b.z1(); z <= b.z2(); z++) {
            for (int s = b.s1(); s <= b.s2(); s++) {
                l.add(mappe.wert(b.blatt(), z, s));
            }
        }
        return l;
    }

    /**
     * Excel ROUND: kaufmaennisch (halb weg von 0) auf Basis der 15-stelligen Dezimaldarstellung, so wie Excel
     * z. B. ROUND(2.675;2) = 2.68 liefert.
     */
    public static double excelRound(double x, int stellen) {
        if (Double.isNaN(x) || Double.isInfinite(x)) {
            return x;
        }
        if (x == 0.0) {
            return 0.0;
        }
        BigDecimal d = new BigDecimal(String.format(Locale.ROOT, "%.15g", x).trim());
        return d.setScale(stellen, RoundingMode.HALF_UP).doubleValue();
    }
}

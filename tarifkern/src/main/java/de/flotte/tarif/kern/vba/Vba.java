package de.flotte.tarif.kern.vba;

import java.math.BigDecimal;
import java.util.Locale;

import de.flotte.tarif.kern.formel.Fehler;

/**
 * Nachbildung der VBA-Laufzeitsemantik, soweit der Rechner sie nutzt: Rundung (Banker's Rounding bei
 * {@code Round}/{@code CInt}/{@code CLng}), implizite Typumwandlungen von Zellwerten, {@code IsNumeric},
 * {@code Trim$}, {@code Format}, {@code Str}. Deutsche Ländereinstellung (Dezimalkomma), wie im Fachbereich.
 */
public final class Vba {

    private Vba() {
    }

    /** VBA {@code Round(x, n)}: kaufmaennisch zur geraden Zahl (Banker's Rounding) auf dem Binaerwert. */
    public static double round(double x, int stellen) {
        if (stellen == 0) {
            return Math.rint(x);
        }
        double f = Math.pow(10, stellen);
        return Math.rint(x * f) / f;
    }

    /** Implizite Zuweisung eines Double an eine Integer/Long-Variable (CInt/CLng): Banker's Rounding. */
    public static long clng(double x) {
        return (long) Math.rint(x);
    }

    /** VBA {@code Int(x)}: abrunden. */
    public static double vbaInt(double x) {
        return Math.floor(x);
    }

    /** {@code IsNumeric(Zellwert)}. Leere Zellen und Wahrheitswerte gelten als numerisch (wie in VBA). */
    public static boolean isNumeric(Object v) {
        if (v == null || v instanceof Double || v instanceof Boolean) {
            return true;
        }
        if (v instanceof Fehler) {
            return false;
        }
        return parseZahl((String) v) != null;
    }

    /** Umwandlung eines Zellwerts in Double (implizit in VBA). Text muss numerisch sein. */
    public static double dbl(Object v) {
        if (v == null) {
            return 0.0;
        }
        if (v instanceof Double d) {
            return d;
        }
        if (v instanceof Boolean b) {
            return b ? -1.0 : 0.0; // VBA: True = -1
        }
        if (v instanceof String s) {
            Double d = parseZahl(s);
            if (d != null) {
                return d;
            }
        }
        throw new VbaLaufzeitfehler("Typen unvertraeglich (Wert: " + v + ")");
    }

    /** Text als Zahl (deutsches Format: Dezimalkomma, optional Tausenderpunkte, optional Prozent). */
    public static Double parseZahl(String s) {
        String t = s.trim();
        if (t.isEmpty()) {
            return null;
        }
        boolean prozent = t.endsWith("%");
        if (prozent) {
            t = t.substring(0, t.length() - 1).trim();
        }
        if (!t.matches("[+-]?(\\d{1,3}(\\.\\d{3})+|\\d*)(,\\d*)?([eE][+-]?\\d+)?") || t.matches("[+-]?,?")) {
            return null;
        }
        try {
            double d = Double.parseDouble(t.replace(".", "").replace(',', '.'));
            return prozent ? d / 100.0 : d;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** {@code CStr(Zellwert)} mit deutscher Formatierung. */
    public static String cstr(Object v) {
        if (v == null) {
            return "";
        }
        if (v instanceof Double d) {
            if (d == Math.rint(d) && Math.abs(d) < 1e15) {
                return Long.toString((long) (double) d);
            }
            return new BigDecimal(String.format(Locale.ROOT, "%.15g", d)).stripTrailingZeros().toPlainString()
                    .replace('.', ',');
        }
        if (v instanceof Boolean b) {
            return b ? "Wahr" : "Falsch";
        }
        return v.toString();
    }

    /** {@code Trim$(Zellwert)}: nur Leerzeichen am Rand entfernen. */
    public static String trim(Object v) {
        String s = cstr(v);
        int a = 0;
        int e = s.length();
        while (a < e && s.charAt(a) == ' ') {
            a++;
        }
        while (e > a && s.charAt(e - 1) == ' ') {
            e--;
        }
        return s.substring(a, e);
    }

    public static String lcase(String s) {
        return s.toLowerCase(Locale.GERMAN);
    }

    public static String ucase(String s) {
        return s.toUpperCase(Locale.GERMAN);
    }

    /** {@code Format(x, "000")} bzw. {@code "00000"}: ganzzahlig mit fuehrenden Nullen. */
    public static String formatNullen(double x, int stellen) {
        long r = Math.round(Math.abs(x)); // Format rundet halb weg von 0
        String s = Long.toString(r);
        while (s.length() < stellen) {
            s = "0" + s;
        }
        return (x < 0 && r != 0 ? "-" : "") + s;
    }

    /** {@code Str(x)}: Zahl als Text, positive Zahlen mit fuehrendem Leerzeichen, Dezimalpunkt. */
    public static String str(double x) {
        String s;
        if (x == Math.rint(x) && Math.abs(x) < 1e15) {
            s = Long.toString((long) x);
        } else {
            s = new BigDecimal(String.format(Locale.ROOT, "%.15g", x)).stripTrailingZeros().toPlainString();
        }
        return x >= 0 ? " " + s : s;
    }

    /**
     * Vergleich zweier Zellwerte wie in VBA ({@code Variant = Variant}): Zahl und Text sind ungleich, leer ist
     * gleich 0 bzw. "".
     */
    public static boolean gleich(Object a, Object b) {
        if (a == null && b == null) {
            return true;
        }
        if (a == null) {
            return b instanceof String s ? s.isEmpty() : b instanceof Double d ? d == 0.0 : Boolean.FALSE.equals(b);
        }
        if (b == null) {
            return gleich(b, a);
        }
        if (a instanceof Double x && b instanceof Double y) {
            return x.doubleValue() == y.doubleValue();
        }
        if (a instanceof String x && b instanceof String y) {
            return x.equals(y); // VBA: Option Compare Binary
        }
        if (a instanceof Boolean x && b instanceof Boolean y) {
            return x.equals(y);
        }
        if (a instanceof Boolean || b instanceof Boolean) {
            return dblOderNaN(a) == dblOderNaN(b);
        }
        return false;
    }

    private static double dblOderNaN(Object o) {
        try {
            return dbl(o);
        } catch (VbaLaufzeitfehler e) {
            return Double.NaN;
        }
    }

    /** {@code Zellwert <> ""}: leer und Leertext sind "", alles andere nicht. */
    public static boolean nichtLeer(Object v) {
        return !(v == null || (v instanceof String s && s.isEmpty()));
    }
}

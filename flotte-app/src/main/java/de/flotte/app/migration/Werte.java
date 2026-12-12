package de.flotte.app.migration;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

/** Typumwandlungen fuer Access-Werte (Zeilen als Map). Fehlende Spalten ergeben null. */
final class Werte {

    private Werte() {
    }

    static Object roh(Map<String, Object> z, String spalte) {
        if (z.containsKey(spalte)) {
            return z.get(spalte);
        }
        for (Map.Entry<String, Object> e : z.entrySet()) {
            if (e.getKey().equalsIgnoreCase(spalte)) {
                return e.getValue();
            }
        }
        return null;
    }

    /** Text, getrimmt; leer → null. */
    static String text(Map<String, Object> z, String spalte) {
        Object v = roh(z, spalte);
        if (v == null) {
            return null;
        }
        String s = v instanceof Double d && d == Math.rint(d) ? String.valueOf(d.longValue()) : v.toString();
        s = s.replace(' ', ' ').strip();
        return s.isEmpty() ? null : s;
    }

    static Integer ganz(Map<String, Object> z, String spalte) {
        Object v = roh(z, spalte);
        if (v instanceof Number n) {
            return n.intValue();
        }
        String s = text(z, spalte);
        if (s == null) {
            return null;
        }
        try {
            return (int) Math.round(Double.parseDouble(s.replace(',', '.')));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static Long lang(Map<String, Object> z, String spalte) {
        Integer i = ganz(z, spalte);
        return i == null ? null : i.longValue();
    }

    static BigDecimal zahl(Map<String, Object> z, String spalte) {
        Object v = roh(z, spalte);
        if (v == null) {
            return null;
        }
        if (v instanceof BigDecimal b) {
            return b;
        }
        if (v instanceof Double d) {
            return d.isNaN() || d.isInfinite() ? null : BigDecimal.valueOf(d);
        }
        if (v instanceof Float f) {
            return BigDecimal.valueOf(f.doubleValue());
        }
        if (v instanceof Number n) {
            return BigDecimal.valueOf(n.longValue());
        }
        try {
            return new BigDecimal(v.toString().trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static boolean wahr(Map<String, Object> z, String spalte) {
        Object v = roh(z, spalte);
        if (v instanceof Boolean b) {
            return b;
        }
        if (v instanceof Number n) {
            return n.intValue() != 0;
        }
        String s = text(z, spalte);
        return s != null && (s.equalsIgnoreCase("ja") || s.equalsIgnoreCase("true") || s.equals("1")
                || s.equals("-1"));
    }

    static LocalDateTime zeit(Map<String, Object> z, String spalte) {
        Object v = roh(z, spalte);
        if (v instanceof LocalDateTime t) {
            return t;
        }
        if (v instanceof LocalDate d) {
            return d.atStartOfDay();
        }
        if (v instanceof java.util.Date d) {
            return LocalDateTime.ofInstant(d.toInstant(), java.time.ZoneId.systemDefault());
        }
        return null;
    }

    static LocalDate datum(Map<String, Object> z, String spalte) {
        LocalDateTime t = zeit(z, spalte);
        return t == null ? null : t.toLocalDate();
    }

    /** Fuer das Archiv: jeder Wert als Text (Zeitpunkte ISO, Zahlen ohne Exponent). */
    static String alsText(Object v) {
        if (v == null) {
            return null;
        }
        if (v instanceof LocalDateTime t) {
            return t.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        }
        if (v instanceof BigDecimal b) {
            return b.stripTrailingZeros().toPlainString();
        }
        if (v instanceof Double d) {
            return d == Math.rint(d) && Math.abs(d) < 1e15 ? String.valueOf(d.longValue())
                    : BigDecimal.valueOf(d).toPlainString();
        }
        return v.toString();
    }

    /** Auf Nachkommastellen runden (kaufmaennisch). */
    static BigDecimal runden(BigDecimal b, int stellen) {
        return b == null ? null : b.setScale(stellen, RoundingMode.HALF_UP);
    }

    /** Passt die Zahl in numeric(praezision, stellen)? */
    static boolean passt(BigDecimal b, int praezision, int stellen) {
        if (b == null) {
            return true;
        }
        BigDecimal r = runden(b, stellen);
        return r.precision() - r.scale() <= praezision - stellen;
    }

    static String kennung(String s) {
        return s == null ? null : s.strip().toLowerCase(Locale.ROOT);
    }
}

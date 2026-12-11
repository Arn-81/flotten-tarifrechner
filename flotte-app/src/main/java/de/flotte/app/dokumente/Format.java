package de.flotte.app.dokumente;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Deutsche Zahlen- und Datumsformate fuer Dokumente und Mails (in Vorlagen als {@code fmt}). */
public final class Format {

    private static final DecimalFormatSymbols DE = DecimalFormatSymbols.getInstance(Locale.GERMANY);
    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    public String euro(Object wert) {
        Double d = zahl(wert);
        return d == null ? "" : new DecimalFormat("#,##0.00", DE).format(d) + " €";
    }

    public String ganz(Object wert) {
        Double d = zahl(wert);
        return d == null ? "" : new DecimalFormat("#,##0", DE).format(d);
    }

    public String prozent(Object wert) {
        Double d = zahl(wert);
        return d == null || d == 0 ? "" : new DecimalFormat("0.##", DE).format(d * 100) + " %";
    }

    public String datum(LocalDate d) {
        return d == null ? "" : DATUM.format(d);
    }

    public String text(Object o) {
        if (o == null) {
            return "";
        }
        if (o instanceof Number n) {
            double d = n.doubleValue();
            return d == Math.rint(d) ? new DecimalFormat("#,##0", DE).format(d)
                    : new DecimalFormat("#,##0.##", DE).format(d);
        }
        return o.toString();
    }

    public boolean istZahl(Object o) {
        return o instanceof Number;
    }

    public boolean ja(Object o) {
        return o != null && "x".equalsIgnoreCase(o.toString().trim());
    }

    static Double zahl(Object o) {
        if (o instanceof BigDecimal b) {
            return b.doubleValue();
        }
        if (o instanceof Number n) {
            return n.doubleValue();
        }
        return null;
    }
}

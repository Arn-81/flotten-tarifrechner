package de.flotte.app.migration;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Sammelt Zeilen einer Zieltabelle und schreibt sie als JDBC-Batch. Die Spalten ergeben sich aus der ersten Zeile;
 * jede Zeile muss dieselben Spalten in derselben Reihenfolge setzen.
 */
final class Stapel {

    private static final int GROESSE = 2000;

    private final JdbcTemplate jdbc;
    private final String tabelle;
    private List<String> spalten;
    private String sql;
    private final List<Object[]> zeilen = new ArrayList<>();
    private long geschrieben;
    private final Stapel[] eltern;

    /** @param eltern Stapel, deren Zeilen wegen Fremdschluesseln vor diesen geschrieben werden muessen */
    Stapel(JdbcTemplate jdbc, String tabelle, Stapel... eltern) {
        this.jdbc = jdbc;
        this.tabelle = tabelle;
        this.eltern = eltern;
    }

    /** Neue Zeile; Werte mit {@link Zeile#put} setzen, dann {@link #add}. */
    static Zeile zeile() {
        return new Zeile();
    }

    void add(Zeile z) {
        if (spalten == null) {
            spalten = List.copyOf(z.werte.keySet());
            sql = "insert into " + tabelle + " (" + String.join(", ", spalten) + ") values ("
                    + String.join(", ", spalten.stream().map(s -> "?").toList()) + ")";
        } else if (!spalten.equals(List.copyOf(z.werte.keySet()))) {
            throw new IllegalStateException("Spalten passen nicht zur ersten Zeile von " + tabelle);
        }
        zeilen.add(z.werte.values().stream().map(Stapel::jdbcWert).toArray());
        if (zeilen.size() >= GROESSE) {
            schreiben();
        }
    }

    void schreiben() {
        for (Stapel e : eltern) {
            e.schreiben();
        }
        if (!zeilen.isEmpty()) {
            jdbc.batchUpdate(sql, zeilen);
            geschrieben += zeilen.size();
            zeilen.clear();
        }
    }

    long geschrieben() {
        return geschrieben + zeilen.size();
    }

    private static Object jdbcWert(Object v) {
        if (v instanceof LocalDateTime t) {
            return Timestamp.valueOf(t);
        }
        if (v instanceof LocalDate d) {
            return Date.valueOf(d);
        }
        if (v instanceof Enum<?> e) {
            return e.name();
        }
        if (v instanceof BigDecimal b) {
            return b;
        }
        return v;
    }

    static final class Zeile {
        private final Map<String, Object> werte = new LinkedHashMap<>();

        Zeile put(String spalte, Object wert) {
            werte.put(spalte, wert);
            return this;
        }
    }
}

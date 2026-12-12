package de.flotte.app.migration;

import java.io.IOException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Schema {@code archiv}: jede Alt-Tabelle beider Backends 1:1 als Rohtabelle (alle Spalten als Text, Zeitpunkte ISO)
 * plus die Jahres-Excel. Nichts wird umgebaut oder weggelassen, damit nach der Abschaltung von Access alle Daten
 * im neuen System lesbar bleiben (Variante C). Ausnahme: technische Laufzeittabellen, die im neuen System keine
 * Bedeutung haben, stehen in {@link #NICHT_ARCHIVIEREN}.
 */
final class ArchivLader {

    /** Laufzeitzustand der Access-Loesung (Analyse Kap. 12.3 „bleibt draussen“). */
    static final Set<String> NICHT_ARCHIVIEREN = Set.of("adminaktivesessions", "adminpfadhilfe", "botsperreaktiv",
            "tbl_pfad", "pfad");

    private final JdbcTemplate jdbc;
    private final Map<String, Integer> zeilen = new LinkedHashMap<>();
    private final Map<String, String> herkunft = new LinkedHashMap<>();

    ArchivLader(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Anzahl archivierter Zeilen je Archivtabelle. */
    Map<String, Integer> zeilen() { return zeilen; }

    /** Quelltabelle je Archivtabelle („ANB“/„BAP“ und Tabellenname). */
    Map<String, String> herkunft() { return herkunft; }

    void schemaAnlegen() {
        jdbc.execute("create schema if not exists archiv");
    }

    void access(AccessQuelle q) throws IOException {
        for (String t : q.tabellen()) {
            if (NICHT_ARCHIVIEREN.contains(t.toLowerCase(Locale.ROOT))) {
                continue;
            }
            List<String> spalten = q.spalten(t);
            String ziel = q.system().toLowerCase(Locale.ROOT) + "_" + bezeichner(t);
            List<String> zielSpalten = tabelleAnlegen(ziel, spalten);
            List<Object[]> puffer = new ArrayList<>();
            int[] n = {0};
            String sql = insert(ziel, zielSpalten);
            q.jedeZeile(t, z -> {
                Object[] werte = new Object[spalten.size()];
                for (int i = 0; i < spalten.size(); i++) {
                    werte[i] = Werte.alsText(z.get(spalten.get(i)));
                }
                puffer.add(werte);
                n[0]++;
                if (puffer.size() >= 2000) {
                    jdbc.batchUpdate(sql, puffer);
                    puffer.clear();
                }
            });
            if (!puffer.isEmpty()) {
                jdbc.batchUpdate(sql, puffer);
            }
            zeilen.put(ziel, n[0]);
            herkunft.put(ziel, q.system() + ":" + t);
        }
    }

    void excel(List<ExcelQuelle.Datei> dateien) {
        if (dateien.isEmpty()) {
            return;
        }
        List<String> spalten = new ArrayList<>(List.of("Datei", "Zeile"));
        spalten.addAll(ExcelQuelle.SPALTEN);
        String ziel = "excel_gesamt";
        List<String> zielSpalten = tabelleAnlegen(ziel, spalten);
        String sql = insert(ziel, zielSpalten);
        int n = 0;
        for (ExcelQuelle.Datei d : dateien) {
            List<Object[]> puffer = new ArrayList<>();
            for (Map<String, Object> z : d.zeilen()) {
                Object[] w = new Object[spalten.size()];
                w[0] = d.pfad().getFileName().toString();
                w[1] = Werte.alsText(z.get("Zeile"));
                for (int i = 2; i < spalten.size(); i++) {
                    w[i] = Werte.alsText(z.get(spalten.get(i)));
                }
                puffer.add(w);
            }
            jdbc.batchUpdate(sql, puffer);
            n += puffer.size();
        }
        zeilen.put(ziel, n);
        herkunft.put(ziel, "EXCEL:" + dateien.size() + " Dateien");
    }

    private List<String> tabelleAnlegen(String ziel, List<String> spalten) {
        List<String> namen = new ArrayList<>();
        Set<String> belegt = new HashSet<>();
        StringBuilder ddl = new StringBuilder("create table archiv.\"" + ziel + "\" (");
        for (int i = 0; i < spalten.size(); i++) {
            String n = bezeichner(spalten.get(i));
            while (!belegt.add(n)) {
                n = n + "_";
            }
            namen.add(n);
            ddl.append(i == 0 ? "" : ", ").append('"').append(n).append("\" varchar");
        }
        jdbc.execute("drop table if exists archiv.\"" + ziel + "\"");
        jdbc.execute(ddl.append(')').toString());
        return namen;
    }

    private static String insert(String ziel, List<String> spalten) {
        StringBuilder s = new StringBuilder("insert into archiv.\"" + ziel + "\" (");
        StringBuilder w = new StringBuilder();
        for (int i = 0; i < spalten.size(); i++) {
            s.append(i == 0 ? "" : ", ").append('"').append(spalten.get(i)).append('"');
            w.append(i == 0 ? "?" : ", ?");
        }
        return s.append(") values (").append(w).append(')').toString();
    }

    /** Kleinbuchstaben, Umlaute ausgeschrieben, alles andere als Unterstrich. */
    static String bezeichner(String s) {
        String t = s.toLowerCase(Locale.ROOT).replace("ä", "ae").replace("ö", "oe").replace("ü", "ue")
                .replace("ß", "ss");
        t = Normalizer.normalize(t, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        t = t.replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");
        if (t.isEmpty() || Character.isDigit(t.charAt(0))) {
            t = "c_" + t;
        }
        return t.length() > 60 ? t.substring(0, 60) : t;
    }
}

package de.flotte.app.migration;

import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

import com.healthmarketscience.jackcess.Column;
import com.healthmarketscience.jackcess.Database;
import com.healthmarketscience.jackcess.DatabaseBuilder;
import com.healthmarketscience.jackcess.Row;
import com.healthmarketscience.jackcess.Table;

/**
 * Liest ein Access-Backend (.accdb) direkt mit Jackcess, ohne ODBC-Treiber und nur lesend. Die Datei selbst wird nicht
 * veraendert. Jede Zeile kommt als Map Spaltenname → Wert (String, Integer, BigDecimal, Double, Boolean,
 * LocalDateTime); bei eingeschalteter Anonymisierung sind Personendaten bereits ersetzt.
 */
final class AccessQuelle implements Closeable {

    private final String system;
    private final Path datei;
    private final Database db;
    private final Anonymisierer anonym;
    private final String sha256;

    AccessQuelle(String system, Path datei, Anonymisierer anonym) throws IOException {
        if (datei == null || !Files.isRegularFile(datei)) {
            throw new IllegalArgumentException("Access-Datei für " + system + " nicht gefunden: " + datei);
        }
        this.system = system;
        this.datei = datei;
        this.anonym = anonym;
        this.sha256 = sha256(datei);
        this.db = new DatabaseBuilder(datei.toFile()).setReadOnly(true).open();
    }

    String system() { return system; }

    Path datei() { return datei; }

    String sha256() { return sha256; }

    /** Benutzertabellen (ohne Systemtabellen MSys*), alphabetisch. */
    Set<String> tabellen() throws IOException {
        return new TreeSet<>(db.getTableNames());
    }

    boolean hat(String tabelle) throws IOException {
        return db.getTableNames().stream().anyMatch(t -> t.equalsIgnoreCase(tabelle));
    }

    List<String> spalten(String tabelle) throws IOException {
        List<String> l = new ArrayList<>();
        for (Column c : tabelle(tabelle).getColumns()) {
            l.add(c.getName());
        }
        return l;
    }

    int anzahl(String tabelle) throws IOException {
        return hat(tabelle) ? tabelle(tabelle).getRowCount() : 0;
    }

    /** Alle Zeilen einer Tabelle; fehlt die Tabelle, ist die Liste leer. */
    List<Map<String, Object>> zeilen(String tabelle) throws IOException {
        List<Map<String, Object>> l = new ArrayList<>();
        if (hat(tabelle)) {
            jedeZeile(tabelle, l::add);
        }
        return l;
    }

    void jedeZeile(String tabelle, Consumer<Map<String, Object>> verbraucher) throws IOException {
        Table t = tabelle(tabelle);
        for (Row r : t) {
            Map<String, Object> m = new LinkedHashMap<>();
            for (Column c : t.getColumns()) {
                Object v = r.get(c.getName());
                if (v instanceof byte[]) {
                    v = null;   // OLE/Anlagen werden nicht migriert
                }
                if (anonym != null) {
                    v = anonym.anwenden(c.getName(), v);
                }
                m.put(c.getName(), v);
            }
            verbraucher.accept(m);
        }
    }

    private Table tabelle(String name) throws IOException {
        for (String n : db.getTableNames()) {
            if (n.equalsIgnoreCase(name)) {
                return db.getTable(n);
            }
        }
        throw new IllegalArgumentException("Tabelle " + name + " fehlt in " + datei.getFileName());
    }

    static String sha256(Path p) throws IOException {
        try (InputStream in = Files.newInputStream(p)) {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] puffer = new byte[1 << 16];
            int n;
            while ((n = in.read(puffer)) > 0) {
                md.update(puffer, 0, n);
            }
            return HexFormat.of().formatHex(md.digest());
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public void close() throws IOException {
        db.close();
    }
}

package de.flotte.tarif.kern.daten;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import de.flotte.tarif.kern.formel.Parser;
import de.flotte.tarif.kern.mappe.Blatt;

/**
 * Eine Tarifversion: Niveau-Parameter und alle Tarif- und Formelblaetter, so wie sie aus dem Excel-Rechner
 * extrahiert wurden ({@code tools/tarifdaten/extract_tarifdaten.py}). Unveraenderlich und threadsicher; wird
 * einmal geladen und von beliebig vielen Berechnungen geteilt.
 */
public final class Tarifdaten {

    private final String id;
    private final String quelleSha256;
    private final TarifParameter parameter;
    private final Map<String, Blatt> blaetter;
    private final Map<String, Map<String, List<String>>> auswahllisten;

    private Tarifdaten(String id, String quelleSha256, TarifParameter parameter, Map<String, Blatt> blaetter,
                       Map<String, Map<String, List<String>>> auswahllisten) {
        this.id = id;
        this.quelleSha256 = quelleSha256;
        this.parameter = parameter;
        this.blaetter = blaetter;
        this.auswahllisten = auswahllisten;
    }

    /** Dropdown-Listen der Eingabeblaetter (Blatt -> Zelle -> erlaubte Werte), wie im Excel hinterlegt. */
    public Map<String, Map<String, List<String>>> auswahllisten() {
        return auswahllisten;
    }

    /** Konstanter Zellinhalt einer Vorlage (Text oder Zahl), z. B. Beschriftungen; null bei Formel oder leer. */
    public Object vorlagenwert(String blatt, int zeile, int spalte) {
        Blatt b = blaetter.get(blatt);
        return b == null ? null : b.vorlagenwert(zeile, spalte);
    }

    public String id() {
        return id;
    }

    public String quelleSha256() {
        return quelleSha256;
    }

    public TarifParameter parameter() {
        return parameter;
    }

    public Map<String, Blatt> blaetter() {
        return blaetter;
    }

    /** Laedt eine mitgelieferte Tarifversion aus dem Klassenpfad, z. B. {@code FT2026-V01}. */
    public static Tarifdaten ausKlassenpfad(String id) {
        String pfad = "/tarifdaten/" + id + ".json.gz";
        try (InputStream in = Tarifdaten.class.getResourceAsStream(pfad)) {
            if (in == null) {
                throw new IllegalArgumentException("Tarifversion nicht gefunden: " + id);
            }
            return lade(new GZIPInputStream(in));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static Tarifdaten lade(InputStream json) throws IOException {
        JsonNode root = new ObjectMapper().readTree(json);
        if (root.path("format").asInt() != 1) {
            throw new IllegalArgumentException("Unbekanntes Tarifdatenformat");
        }
        Map<String, Blatt> blaetter = new LinkedHashMap<>();
        Map<String, de.flotte.tarif.kern.formel.Knoten> formelCache = new HashMap<>();
        root.path("blaetter").fields().forEachRemaining(e -> {
            Map<Long, Blatt.Inhalt> zellen = new HashMap<>();
            int maxZeile = 0;
            for (JsonNode zeile : e.getValue().path("zeilen")) {
                int z = zeile.get(0).asInt();
                maxZeile = Math.max(maxZeile, z);
                for (JsonNode zelle : zeile.get(1)) {
                    int s = zelle.get(0).asInt();
                    JsonNode v = zelle.get(1);
                    Blatt.Inhalt inhalt;
                    if (v.isObject() && v.has("f") && v.get("f").asText().trim().equals("=")) {
                        inhalt = new Blatt.Inhalt("=", null, null); // Text "=" (in Excel keine Formel)
                    } else if (v.isObject() && v.has("f")) {
                        String f = v.get("f").asText();
                        inhalt = new Blatt.Inhalt(null, f, formelCache.computeIfAbsent(f, Tarifdaten::parse));
                    } else if (v.isNumber()) {
                        inhalt = new Blatt.Inhalt(v.asDouble(), null, null);
                    } else if (v.isBoolean()) {
                        inhalt = new Blatt.Inhalt(v.asBoolean(), null, null);
                    } else {
                        inhalt = new Blatt.Inhalt(v.asText(), null, null);
                    }
                    zellen.put(Blatt.zellschluessel(z, s), inhalt);
                }
            }
            blaetter.put(e.getKey(), Blatt.vorlage(e.getKey(), zellen, maxZeile));
        });
        Map<String, Map<String, List<String>>> listen = new LinkedHashMap<>();
        root.path("auswahllisten").fields().forEachRemaining(b -> {
            Map<String, List<String>> proZelle = new LinkedHashMap<>();
            b.getValue().fields().forEachRemaining(z -> {
                List<String> werte = new ArrayList<>();
                z.getValue().forEach(w -> werte.add(w.asText()));
                proZelle.put(z.getKey(), List.copyOf(werte));
            });
            listen.put(b.getKey(), Map.copyOf(proZelle));
        });
        return new Tarifdaten(root.path("id").asText(), root.path("quelle").path("sha256").asText(),
                TarifParameter.aus(root.path("parameter")), blaetter, Map.copyOf(listen));
    }

    private static de.flotte.tarif.kern.formel.Knoten parse(String formel) {
        try {
            return Parser.parse(formel);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Formel nicht lesbar: " + formel, e);
        }
    }
}

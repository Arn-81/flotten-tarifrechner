package de.flotte.app.migration;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

import org.springframework.jdbc.core.JdbcTemplate;

import de.flotte.app.angebot.AnfrageStatus;
import de.flotte.app.sanierung.Aktionstyp;
import de.flotte.app.sanierung.Bereich;
import de.flotte.app.sanierung.Grund;
import de.flotte.app.sanierung.GrundKatalog;
import de.flotte.app.sanierung.MassnahmeStatus;

/**
 * Kern der Variante C: transformiert Stammdaten, Anfragen (mit Statushistorie und Aenderungsprotokoll), Massnahmen mit
 * allen Fachtabellen und die Konfiguration (Aktionsrunden, Gruende, Vertriebsbudget) in das Fachschema der Anwendung.
 *
 * <p>Grundsaetze: Alt-IDs von Anfrage und Massnahme bleiben als ID erhalten (Rueckverfolgbarkeit, Links aus Mails),
 * alle anderen Saetze bekommen fortlaufende IDs. Jeder geschriebene Satz steht in {@code mig.schluessel}; dadurch kann
 * ein Lauf vollstaendig zurueckgenommen werden. Nichts wird stillschweigend repariert: jede Abweichung von der
 * Quelle (Platzhalter, gekuerzter Text, verworfener Wert) steht als Befund in {@code mig.befund}. Geprueft werden nur
 * technische Pflichtbedingungen des Zielschemas, keine fachlichen Pruefregeln (die Altdaten wurden unter den alten
 * Regeln erfasst).
 */
final class KernMigration {

    static final String MIG = "migration";
    private static final String ANB = "ANB";
    private static final String BAP = "BAP";
    /** Kennzeichen fuer den leeren Grund des Altsystems (keine Auswahl). */
    private static final Long LEER = -1L;

    /** Zaehler je Zieltabelle fuer den Abgleich: gelesen, geladen, uebersprungen. */
    static final class Zahl {
        long gelesen;
        long geladen;
        long uebersprungen;
        long zusammengefuehrt;
    }

    /** Summen fuer den Abgleich: Soll aus allen Quellzeilen, davon uebersprungen. */
    static final class Summe {
        BigDecimal soll = BigDecimal.ZERO;
        BigDecimal uebersprungen = BigDecimal.ZERO;
        long anzahl;
    }

    private final JdbcTemplate jdbc;
    private final Protokoll p;
    private final AccessQuelle anb;
    private final AccessQuelle bap;
    private final LocalDateTime jetzt = LocalDateTime.now().withNano(0);

    final Map<String, Zahl> zahlen = new LinkedHashMap<>();
    final Map<String, Summe> summen = new LinkedHashMap<>();

    private final Map<String, Long> naechsteId = new HashMap<>();
    private final Map<String, Long> benutzerIds = new HashMap<>();
    private final Map<Integer, String> personKennung = new HashMap<>();
    private final Map<String, Long> vermittlerIds = new HashMap<>();
    private final Map<Integer, String> anbVermittlerNr = new HashMap<>();
    private final Map<String, Long> rvIds = new HashMap<>();
    private final Map<Integer, Integer> jahrVonId = new HashMap<>();
    private final Map<String, Long> grundIds = new HashMap<>();
    private final Set<Long> anfrageIds = new HashSet<>();
    private final Map<Long, LocalDateTime> massnahmeAngelegt = new HashMap<>();
    private final Map<Long, LocalDateTime> massnahmeErledigt = new HashMap<>();
    private Stapel platzhalterRv;

    KernMigration(JdbcTemplate jdbc, Protokoll p, AccessQuelle anb, AccessQuelle bap) {
        this.jdbc = jdbc;
        this.p = p;
        this.anb = anb;
        this.bap = bap;
    }

    void ausfuehren() throws IOException {
        benutzer();
        wertelisten();
        vermittler();
        rahmenvertraege();
        anfragen();
        aktionsrunden();
        gruende();
        massnahmen();
        vertriebsbudget();
    }

    // ================================================================== Benutzer

    private void benutzer() throws IOException {
        jdbc.query("select id, kennung from benutzer", rs -> {
            benutzerIds.put(rs.getString(2).toLowerCase(Locale.ROOT), rs.getLong(1));
        });
        Map<String, Map<String, Object>> person = new TreeMap<>();
        for (Map<String, Object> z : anb.zeilen("tbl_Person")) {
            String k = Werte.kennung(Werte.text(z, "UserID"));
            Integer id = Werte.ganz(z, "PersonID");
            if (k == null) {
                p.befund("V-KENNUNG", 'H', "tbl_Person", id, "Person ohne UserID, nicht migriert");
                continue;
            }
            personKennung.put(id, k);
            person.putIfAbsent(k, z);
        }
        Map<String, Map<String, Object>> sanierer = new TreeMap<>();
        for (Map<String, Object> z : bap.zeilen("Benutzer")) {
            String k = Werte.kennung(Werte.text(z, "UserID"));
            if (k != null) {
                sanierer.putIfAbsent(k, z);
            }
        }
        Set<String> alle = new java.util.TreeSet<>(person.keySet());
        alle.addAll(sanierer.keySet());
        Zahl n = zahl("benutzer");
        Stapel s = new Stapel(jdbc, "benutzer");
        for (String k : alle) {
            n.gelesen++;
            Map<String, Object> a = person.get(k);
            Map<String, Object> b = sanierer.get(k);
            String quelle = a != null ? ANB : BAP;
            String tabelle = a != null ? "tbl_Person" : "Benutzer";
            Long vorhanden = benutzerIds.get(k);
            if (vorhanden != null) {
                p.zugeordnet(quelle, tabelle, k, "benutzer", vorhanden);
                n.geladen++;
                continue;
            }
            if (k.length() > 40) {
                p.befund("V-KENNUNG", 'H', tabelle, null, "Kennung länger als 40 Zeichen, nicht migriert");
                n.uebersprungen++;
                continue;
            }
            Map<String, Object> q = a != null ? a : b;
            String name = String.join(" ", java.util.stream.Stream.of(Werte.text(q, "Vorname"), Werte.text(q, "Name"))
                    .filter(Objects::nonNull).toList());
            boolean aktiv;
            if (a != null) {
                LocalDate bis = Werte.datum(a, "GueltigBis");
                aktiv = offen(bis) || bis.isAfter(jetzt.toLocalDate());
            } else {
                aktiv = Werte.text(b, "SanierungRW") != null || Werte.text(b, "AdminRW") != null;
            }
            String mail = Werte.text(q, "EmailAdresse");
            if (mail == null && b != null) {
                mail = Werte.text(b, "EmailAdresse");
            }
            String org = Werte.text(q, "Orgeinheit");
            if (org == null && b != null) {
                org = Werte.text(b, "UwOrgEinheit");
            }
            long id = id("benutzer");
            s.add(Stapel.zeile().put("id", id).put("kennung", k)
                    .put("name", kuerzen(name.isBlank() ? k : name, 120, tabelle, k, "name"))
                    .put("email", aktiv ? kuerzen(mail, 200, tabelle, k, "email") : null)
                    .put("tarifrolle", "vertrieb")
                    .put("organisationseinheit", kuerzen(org, 60, tabelle, k, "organisationseinheit"))
                    .put("aktiv", aktiv).put("version", 0L).put("angelegt_am", jetzt).put("geaendert_am", jetzt));
            benutzerIds.put(k, id);
            p.angelegt(quelle, tabelle, k, "benutzer", id);
            if (a != null && b != null) {
                p.zugeordnet(BAP, "Benutzer", k, "benutzer", id);
            }
            n.geladen++;
        }
        s.schreiben();
    }

    /** Access speichert „offen“ als 00.00.0000 bzw. 01.01.1900/2000; alles vor 2001 gilt als unbegrenzt. */
    private static boolean offen(LocalDate bis) {
        return bis == null || bis.getYear() < 2001;
    }

    private String kennungPerson(Integer personId) {
        if (personId == null) {
            return null;
        }
        return personKennung.get(personId);
    }

    private Long benutzerId(String kennung) {
        return kennung == null ? null : benutzerIds.get(kennung.toLowerCase(Locale.ROOT));
    }

    private static String wer(String kennung) {
        if (kennung == null) {
            return MIG;
        }
        String k = kennung.strip().toLowerCase(Locale.ROOT);
        return k.isEmpty() ? MIG : k.substring(0, Math.min(40, k.length()));
    }

    // ================================================================== Wertelisten

    private void wertelisten() throws IOException {
        Set<String> vorhanden = new HashSet<>();
        jdbc.query("select typ, wert from werteliste", rs -> {
            vorhanden.add(rs.getString(1) + "|" + rs.getString(2));
        });
        Zahl n = zahl("werteliste");
        Stapel s = new Stapel(jdbc, "werteliste");
        werteliste(s, n, vorhanden, "tbl_Branche", "BrancheID", "BrancheName", "BRANCHE");
        werteliste(s, n, vorhanden, "tbl_Vorversicherung", "VorversicherungID", "VorversicherungName",
                "VORVERSICHERER");
        s.schreiben();
    }

    /**
     * Werte der Anbahnung, die es in der Werteliste der Tarifversion nicht gibt, werden inaktiv angelegt: Altdaten
     * zeigen sie weiter an, in neuen Anfragen stehen sie nicht zur Auswahl.
     */
    private void werteliste(Stapel s, Zahl n, Set<String> vorhanden, String tabelle, String idSpalte, String spalte,
                            String typ) throws IOException {
        Integer max = jdbc.queryForObject("select coalesce(max(sortierung), 0) from werteliste where typ = ?",
                Integer.class, typ);
        int sort = max == null ? 0 : max;
        for (Map<String, Object> z : anb.zeilen(tabelle)) {
            n.gelesen++;
            String wert = kuerzen(Werte.text(z, spalte), 200, tabelle, Werte.ganz(z, idSpalte), "wert");
            if (wert == null) {
                n.uebersprungen++;
                continue;
            }
            Long gefunden = jdbc.query("select id from werteliste where typ = ? and lower(wert) = lower(?)",
                    rs -> rs.next() ? rs.getLong(1) : null, typ, wert);
            if (gefunden != null) {
                p.zugeordnet(ANB, tabelle, Werte.ganz(z, idSpalte), "werteliste", gefunden);
                n.geladen++;
                continue;
            }
            if (!vorhanden.add(typ + "|" + wert)) {
                n.uebersprungen++;
                continue;
            }
            long id = id("werteliste");
            s.add(Stapel.zeile().put("id", id).put("typ", typ).put("wert", wert).put("sortierung", ++sort)
                    .put("aktiv", false));
            p.angelegt(ANB, tabelle, Werte.ganz(z, idSpalte), "werteliste", id);
            n.geladen++;
        }
    }

    // ================================================================== Vermittler

    private void vermittler() throws IOException {
        Map<String, Map<String, Object>> gesamt = new TreeMap<>();
        Map<String, String> herkunft = new HashMap<>();
        Zahl n = zahl("vermittler");
        for (Map<String, Object> z : anb.zeilen("tbl_Vermittler")) {
            n.gelesen++;
            String nr = Werte.text(z, "VermittlerNr");
            Integer altId = Werte.ganz(z, "VermittlerID");
            if (nr == null) {
                p.befund("V-NR", 'H', "tbl_Vermittler", altId, "Vermittler ohne Nummer, nicht migriert");
                n.uebersprungen++;
                continue;
            }
            anbVermittlerNr.put(altId, nr);
            Map<String, Object> v = new HashMap<>();
            v.put("name", Werte.text(z, "Name"));
            v.put("vertriebsweg", Werte.text(z, "Vertriebsweg"));
            v.put("org", Werte.text(z, "RD_VD_LD"));
            v.put("sb", Werte.text(z, "SB"));
            v.put("inkasso", Werte.text(z, "Inkassoart"));
            v.put("msn", Werte.text(z, "MaklerSammelnummer"));
            v.put("betreuer", Werte.text(z, "BetreuungBDName"));
            v.put("email", Werte.text(z, "EMail"));
            v.put("von", Werte.datum(z, "BeginnAm"));
            v.put("bis", Werte.datum(z, "StornoAm"));
            v.put("geaendert", Werte.zeit(z, "GeaendertAm"));
            zusammenfuehren(gesamt, herkunft, nr, v, ANB + ":tbl_Vermittler:" + altId);
        }
        for (Map<String, Object> z : bap.zeilen("Vertreterstammdaten")) {
            n.gelesen++;
            String nr = Werte.text(z, "VermittlerNummer");
            Integer altId = Werte.ganz(z, "VertreterstammdatenId");
            if (nr == null) {
                p.befund("V-NR", 'H', "Vertreterstammdaten", altId, "Vermittler ohne Nummer, nicht migriert");
                n.uebersprungen++;
                continue;
            }
            Map<String, Object> v = new HashMap<>();
            v.put("name", Werte.text(z, "VermittlerName"));
            v.put("vertriebsweg", Werte.text(z, "Vertriebsweg"));
            v.put("org", Werte.text(z, "RDVD"));
            v.put("sb", Werte.text(z, "Servicebereich"));
            v.put("inkasso", Werte.text(z, "Inkassoart"));
            v.put("msn", Werte.text(z, "MaklerSammelNr"));
            v.put("email", Werte.text(z, "VermittlerMailAdresse"));
            v.put("von", Werte.datum(z, "Beginn"));
            v.put("bis", Werte.datum(z, "Storno"));
            v.put("geaendert", Werte.zeit(z, "GeaendertAm"));
            zusammenfuehren(gesamt, herkunft, nr, v, BAP + ":Vertreterstammdaten:" + altId);
        }
        Map<String, Map<String, Object>> zusatz = new HashMap<>();
        for (Map<String, Object> z : bap.zeilen("VertreterMailZusatz")) {
            String nr = Werte.text(z, "VermittlerNummer");
            if (nr != null) {
                zusatz.put(nr, z);
            }
        }
        Stapel s = new Stapel(jdbc, "vermittler");
        long doppelt = n.gelesen - n.uebersprungen - gesamt.size();
        for (Map.Entry<String, Map<String, Object>> e : gesamt.entrySet()) {
            String nr = e.getKey();
            Map<String, Object> v = e.getValue();
            String[] h = herkunft.get(nr).split(":", 3);
            if (nr.length() > 20) {
                p.befund("V-NR", 'H', h[1], h[2], "Vermittlernummer länger als 20 Zeichen, nicht migriert");
                n.uebersprungen++;
                continue;
            }
            String name = (String) v.get("name");
            if (name == null) {
                name = "(ohne Namen)";
                p.befund("DQ-V03", 'N', h[1], h[2], "Vermittler ohne Namen: Platzhalter „(ohne Namen)“");
            }
            String weg = (String) v.get("vertriebsweg");
            Map<String, Object> zu = zusatz.get(nr);
            String mail = (String) v.get("email");
            String anrede = null;
            String cc = null;
            if (zu != null) {
                anrede = Werte.text(zu, "VermittlerAbweichendeAnrede");
                cc = Werte.text(zu, "VermittlerCcMailAdresse");
                String abw = Werte.text(zu, "VermittlerAbweichendeMailAdresse");
                mail = abw != null ? abw : mail;
            }
            LocalDate bis = (LocalDate) v.get("bis");
            LocalDateTime geaendert = (LocalDateTime) v.get("geaendert");
            long id = id("vermittler");
            s.add(Stapel.zeile().put("id", id).put("vermittler_nr", nr)
                    .put("name", kuerzen(name, 200, h[1], h[2], "name"))
                    .put("vertriebsweg", vertriebsweg(weg))
                    .put("vertriebsweg_bestand", kuerzen(weg, 60, h[1], h[2], "vertriebsweg"))
                    .put("organisationseinheit", kuerzen((String) v.get("org"), 60, h[1], h[2], "org"))
                    .put("servicebereich", kuerzen((String) v.get("sb"), 60, h[1], h[2], "servicebereich"))
                    .put("inkassoart", kuerzen((String) v.get("inkasso"), 40, h[1], h[2], "inkassoart"))
                    .put("maklersammelnummer", kuerzen((String) v.get("msn"), 40, h[1], h[2], "msn"))
                    .put("betreuer", kuerzen((String) v.get("betreuer"), 120, h[1], h[2], "betreuer"))
                    .put("anrede", kuerzen(anrede, 200, h[1], h[2], "anrede"))
                    .put("email", kuerzen(mail, 200, h[1], h[2], "email"))
                    .put("email_cc", kuerzen(cc, 400, h[1], h[2], "email_cc"))
                    .put("gueltig_von", v.get("von")).put("gueltig_bis", bis)
                    .put("aktiv", bis == null || bis.isAfter(jetzt.toLocalDate()))
                    .put("version", 0L)
                    .put("angelegt_am", geaendert == null ? jetzt : geaendert)
                    .put("geaendert_am", geaendert == null ? jetzt : geaendert));
            vermittlerIds.put(nr, id);
            p.angelegt(h[0], h[1], h[2], "vermittler", id);
            n.geladen++;
        }
        s.schreiben();
        // in beiden Backends gepflegte Vermittler ergeben einen Zieldatensatz
        n.zusammengefuehrt = doppelt;
    }

    /** Juengeres GeaendertAm gewinnt; nur einseitig gefuellte Werte werden immer uebernommen (DQ-V01). */
    private void zusammenfuehren(Map<String, Map<String, Object>> gesamt, Map<String, String> herkunft, String nr,
                                 Map<String, Object> neu, String quelle) {
        Map<String, Object> alt = gesamt.get(nr);
        if (alt == null) {
            gesamt.put(nr, neu);
            herkunft.put(nr, quelle);
            return;
        }
        LocalDateTime ta = (LocalDateTime) alt.get("geaendert");
        LocalDateTime tn = (LocalDateTime) neu.get("geaendert");
        boolean neuGewinnt = ta == null || (tn != null && tn.isAfter(ta));
        Map<String, Object> sieger = neuGewinnt ? neu : alt;
        Map<String, Object> verlierer = neuGewinnt ? alt : neu;
        for (Map.Entry<String, Object> e : verlierer.entrySet()) {
            sieger.putIfAbsent(e.getKey(), e.getValue());
            if (sieger.get(e.getKey()) == null) {
                sieger.put(e.getKey(), e.getValue());
            }
        }
        gesamt.put(nr, sieger);
    }

    static String vertriebsweg(String bestand) {
        if (bestand == null) {
            return "SONSTIGE";
        }
        String b = bestand.strip().toLowerCase(Locale.GERMAN);
        if (b.equals("makler")) {
            return "MAKLER";
        }
        if (b.startsWith("wv")) {
            return "AUSSENDIENST";
        }
        return "SONSTIGE";
    }

    // ================================================================== Rahmenvertraege

    static String rp(String s) {
        if (s == null) {
            return null;
        }
        String t = s.replace(' ', ' ').strip();
        return t.isEmpty() ? null : t;
    }

    private void rahmenvertraege() throws IOException {
        Zahl n = zahl("rahmenvertrag");
        Stapel s = new Stapel(jdbc, "rahmenvertrag");
        platzhalterRv = new Stapel(jdbc, "rahmenvertrag");
        List<Map<String, Object>> zeilen = bap.zeilen("Rahmenpolicen");
        for (Map<String, Object> z : zeilen) {
            n.gelesen++;
            Integer altId = Werte.ganz(z, "RahmenpolicenID");
            String nr = rp(Werte.text(z, "Rahmenpolice"));
            if (nr == null || nr.length() > 20) {
                p.befund("DQ-V05", 'H', "Rahmenpolicen", altId, "Rahmenpolice leer oder länger als 20 Zeichen, "
                        + "nicht migriert");
                n.uebersprungen++;
                continue;
            }
            if (rvIds.containsKey(nr)) {
                p.befund("DQ-V05", 'H', "Rahmenpolicen", altId, "Rahmenpolice doppelt, nur der erste Satz migriert");
                n.uebersprungen++;
                continue;
            }
            String vnr = Werte.text(z, "VermittlerNummer");
            Long vid = vnr == null ? null : vermittlerIds.get(vnr);
            if (vnr != null && vid == null) {
                p.befund("DQ-V04", 'M', "Rahmenpolicen", altId, "Vermittler der Rahmenpolice unbekannt, ohne Bezug "
                        + "migriert");
            }
            String kunde = Werte.text(z, "VnName");
            if (kunde == null) {
                kunde = "(ohne Namen)";
                p.befund("DQ-V06", 'K', "Rahmenpolicen", altId, "Kunde ohne Namen: Platzhalter");
            }
            Integer st = Werte.ganz(z, "Status");
            String status = st == null ? "UNBEKANNT" : st == 0 ? "AKTIV" : st == 90 ? "STORNIERT" : "STATUS_" + st;
            String hf = Werte.text(z, "Hauptfaelligkeit");
            if (hf != null) {
                hf = hf.endsWith(".") ? hf.substring(0, hf.length() - 1) : hf;
                hf = kuerzen(hf, 5, "Rahmenpolicen", altId, "hauptfaelligkeit");
            }
            LocalDateTime geaendert = Werte.zeit(z, "GeaendertAm");
            long id = id("rahmenvertrag");
            s.add(Stapel.zeile().put("id", id).put("rahmenpolice", nr)
                    .put("kunde_name", kuerzen(kunde, 200, "Rahmenpolicen", altId, "kunde_name"))
                    .put("kunden_nr", kuerzen(Werte.text(z, "VnKdNr"), 40, "Rahmenpolicen", altId, "kunden_nr"))
                    .put("vermittler_id", vid)
                    .put("branche", kuerzen(Werte.text(z, "Branche"), 60, "Rahmenpolicen", altId, "branche"))
                    .put("status", status).put("beginn", Werte.datum(z, "Beginn"))
                    .put("storno", Werte.datum(z, "Storno")).put("hauptfaelligkeit", hf)
                    .put("ibap_klausel", Werte.wahr(z, "IbapKlausel"))
                    .put("tarifart", kuerzen(Werte.text(z, "Rahmennr"), 40, "Rahmenpolicen", altId, "tarifart"))
                    .put("anzahl_risiken", Werte.ganz(z, "LebendeRisiken")).put("version", 0L)
                    .put("angelegt_am", geaendert == null ? jetzt : geaendert)
                    .put("geaendert_am", geaendert == null ? jetzt : geaendert));
            rvIds.put(nr, id);
            p.angelegt(BAP, "Rahmenpolicen", altId, "rahmenvertrag", id);
            n.geladen++;
        }
        s.schreiben();
    }

    /** Rahmenvertrag zur Rahmenpolice einer Massnahme; fehlt er im Bestand, wird ein Platzhalter angelegt (DQ-S03). */
    private Long rahmenvertragFuer(String rahmenpolice, Object massnahmeId) {
        String nr = rp(rahmenpolice);
        if (nr == null) {
            nr = "UNBEKANNT-" + massnahmeId;
        }
        nr = nr.length() > 20 ? nr.substring(0, 20) : nr;
        Long id = rvIds.get(nr);
        if (id != null) {
            return id;
        }
        id = id("rahmenvertrag");
        platzhalterRv.add(Stapel.zeile().put("id", id).put("rahmenpolice", nr)
                .put("kunde_name", "(unbekannt, aus Migration)").put("kunden_nr", null).put("vermittler_id", null)
                .put("branche", null).put("status", "UNBEKANNT").put("beginn", null).put("storno", null)
                .put("hauptfaelligkeit", null).put("ibap_klausel", false).put("tarifart", null)
                .put("anzahl_risiken", null).put("version", 0L).put("angelegt_am", jetzt).put("geaendert_am", jetzt));
        rvIds.put(nr, id);
        p.angelegt(BAP, "Platzhalter-Rahmenvertrag", nr, "rahmenvertrag", id);
        p.befund("DQ-S03", 'K', "Massnahme", massnahmeId, "Rahmenpolice fehlt im Bestand: Platzhalter-Rahmenvertrag "
                + "(Status UNBEKANNT) angelegt");
        zahl("rahmenvertrag (Platzhalter)").geladen++;
        return id;
    }

    // ================================================================== Anfragen

    private void anfragen() throws IOException {
        Map<Integer, String> branche = name(anb.zeilen("tbl_Branche"), "BrancheID", "BrancheName");
        Map<Integer, String> vorvers = name(anb.zeilen("tbl_Vorversicherung"), "VorversicherungID",
                "VorversicherungName");
        Map<Integer, List<Map<String, Object>>> historie = new HashMap<>();
        Map<Integer, Integer> historieZuAngebot = new HashMap<>();
        for (Map<String, Object> z : anb.zeilen("tbl_AngebotStatusHistorie")) {
            Integer a = Werte.ganz(z, "AngebotID");
            historie.computeIfAbsent(a, k -> new ArrayList<>()).add(z);
            historieZuAngebot.put(Werte.ganz(z, "AngebotStatusHistorieID"), a);
        }
        Comparator<Map<String, Object>> nachZeit = Comparator
                .comparing((Map<String, Object> z) -> Werte.zeit(z, "StatusAm"),
                        Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(z -> Werte.ganz(z, "AngebotStatusHistorieID"));
        historie.values().forEach(l -> l.sort(nachZeit));

        Zahl n = zahl("anfrage");
        Zahl nh = zahl("anfrage_status_historie");
        Summe preis = summe("anfrage.angebotspreis");
        Stapel s = new Stapel(jdbc, "anfrage");
        Stapel sh = new Stapel(jdbc, "anfrage_status_historie", s);
        Stapel sa = new Stapel(jdbc, "audit_eintrag");
        Map<String, Integer> fachschluessel = new HashMap<>();
        for (Map<String, Object> z : anb.zeilen("tbl_Angebot")) {
            n.gelesen++;
            Integer altId = Werte.ganz(z, "AngebotID");
            BigDecimal ap = Werte.zahl(z, "Angebotspreis");
            if (ap != null) {
                preis.soll = preis.soll.add(Werte.runden(ap, 2));
                preis.anzahl++;
            }
            long id = altId.longValue();
            LocalDateTime erstellt = Werte.zeit(z, "ErstelltAm");
            List<Map<String, Object>> hist = new ArrayList<>(historie.getOrDefault(altId, List.of()));
            nh.gelesen += hist.size();
            if (erstellt == null) {
                erstellt = hist.isEmpty() ? jetzt : Objects.requireNonNullElse(Werte.zeit(hist.get(0), "StatusAm"),
                        jetzt);
                p.befund("DQ-A01", 'M', "tbl_Angebot", altId, "ErstelltAm fehlt, aus Historie abgeleitet");
            }
            // Eingangsdatum: Status 1 -> Status 8 -> ErstelltAm (DQ-A01)
            LocalDate eingang = erstesDatum(hist, 1);
            if (eingang == null) {
                eingang = erstesDatum(hist, 8);
                if (eingang == null) {
                    eingang = erstellt.toLocalDate();
                }
                p.befund("DQ-A01", 'N', "tbl_Angebot", altId, "Eingangsdatum abgeleitet (kein Status 1)");
            }
            String rp = rp(Werte.text(z, "RahmenpolicenNr"));
            if (rp == null) {
                rp = "UNBEKANNT-" + altId;
                p.befund("DQ-A03", 'K', "tbl_Angebot", altId, "Rahmenpolice leer: Platzhalter");
            } else if (rp.length() > 20) {
                rp = kuerzen(rp, 20, "tbl_Angebot", altId, "rahmenpolice");
            }
            if (!rp.startsWith("UNBEKANNT") && !de.flotte.app.stammdaten.Nummern.rahmenpoliceGueltig(rp)) {
                p.befund("DQ-A04", 'H', "tbl_Angebot", altId, "Rahmenpolice im falschen Format, unverändert übernommen");
            }
            String flotte = Werte.text(z, "Flottenname");
            if (flotte == null) {
                flotte = "(ohne Namen)";
                p.befund("DQ-A05", 'K', "tbl_Angebot", altId, "Flottenname leer: Platzhalter");
            }
            String vnr = anbVermittlerNr.get(Werte.ganz(z, "VermittlerID"));
            Long vid = vnr == null ? null : vermittlerIds.get(vnr);
            if (Werte.ganz(z, "VermittlerID") != null && vid == null) {
                p.befund("DQ-A18", 'N', "tbl_Angebot", altId, "Vermittler unbekannt, ohne Bezug migriert");
            }
            String schluessel = rp + "|" + vnr + "|" + erstellt.getYear();
            Integer erster = fachschluessel.putIfAbsent(schluessel, altId);
            if (erster != null) {
                p.befund("DQ-A06", 'H', "tbl_Angebot", altId, "Dublettenverdacht (Rahmenpolice + Vermittler + Jahr) "
                        + "mit Anfrage " + erster);
            }
            Integer statusId = Werte.ganz(z, "AktuellerStatusID");
            AnfrageStatus status = anfrageStatus(statusId);
            if (status == null) {
                status = AnfrageStatus.EINGEGANGEN;
                p.befund("DQ-A07", 'H', "tbl_Angebot", altId, "Aktueller Status unbekannt (" + statusId
                        + "), als EINGEGANGEN migriert");
            }
            BigDecimal nachlass = prozent(Werte.zahl(z, "NachlassProzent"), "tbl_Angebot", altId, "nachlass");
            BigDecimal zuschlag = prozent(Werte.zahl(z, "ZuschlagProzent"), "tbl_Angebot", altId, "zuschlag");
            BigDecimal closing = prozent(Werte.zahl(z, "ClosingNachlassProzent"), "tbl_Angebot", altId,
                    "closing_nachlass");
            BigDecimal preisZiel = betrag(ap, "tbl_Angebot", altId, "angebotspreis");
            if (ap != null && preisZiel == null) {
                preis.uebersprungen = preis.uebersprungen.add(Werte.runden(ap, 2));
            }
            String angelegtVon = wer(kennungPerson(Werte.ganz(z, "ErstelltVonPersonID")));
            LocalDateTime letzte = hist.isEmpty() ? erstellt
                    : Objects.requireNonNullElse(Werte.zeit(hist.get(hist.size() - 1), "StatusAm"), erstellt);
            LocalDateTime geaendert = letzte.isAfter(erstellt) ? letzte : erstellt;
            s.add(Stapel.zeile().put("id", id).put("rahmenpolice", rp)
                    .put("flottenname", kuerzen(flotte, 200, "tbl_Angebot", altId, "flottenname"))
                    .put("vermittler_id", vid).put("rahmenvertrag_id", rvIds.get(rp))
                    .put("branche", kuerzen(branche.get(Werte.ganz(z, "BrancheID")), 60, "tbl_Angebot", altId,
                            "branche"))
                    .put("branche_info", kuerzen(Werte.text(z, "BrancheInfo"), 200, "tbl_Angebot", altId,
                            "branche_info"))
                    .put("vorversicherer", kuerzen(vorvers.get(Werte.ganz(z, "VorversicherungID")), 200,
                            "tbl_Angebot", altId, "vorversicherer"))
                    .put("anzahl_flottenrisiken", Werte.ganz(z, "AnzahlFlottenrisiken"))
                    .put("versicherungsbeginn", Werte.datum(z, "VersBeginnAenderungsdatum"))
                    .put("eingangsdatum", eingang).put("quelle", "IMPORT").put("status", status)
                    .put("zustaendig_id", benutzerId(kennungPerson(Werte.ganz(z, "ZustaendigePersonID"))))
                    .put("nachlass", nachlass).put("zuschlag", zuschlag).put("closing_nachlass", closing)
                    .put("angebotspreis", preisZiel)
                    .put("weiterleitung_ku_am", Werte.datum(z, "WeiterleitungKuAm"))
                    .put("bemerkung_oeffentlich", kuerzen(Werte.text(z, "BemerkungVeroeffentlicht"), 4000,
                            "tbl_Angebot", altId, "bemerkung_oeffentlich"))
                    .put("bemerkung_intern", kuerzen(Werte.text(z, "BemerkungIntern"), 4000, "tbl_Angebot", altId,
                            "bemerkung_intern"))
                    .put("version", 0L).put("angelegt_am", erstellt).put("angelegt_von", angelegtVon)
                    .put("geaendert_am", geaendert).put("geaendert_von", angelegtVon));
            anfrageIds.add(id);
            p.angelegt(ANB, "tbl_Angebot", altId, "anfrage", id);
            n.geladen++;

            // Statushistorie mit synthetischen Eintraegen (DQ-A07, DQ-A08)
            AnfrageStatus letzter = null;
            LocalDateTime letzterZeitpunkt = erstellt;
            for (Map<String, Object> h : hist) {
                Integer hid = Werte.ganz(h, "AngebotStatusHistorieID");
                AnfrageStatus hs = anfrageStatus(Werte.ganz(h, "StatusID"));
                if (hs == null) {
                    p.befund("DQ-A07", 'H', "tbl_AngebotStatusHistorie", hid, "Status unbekannt, nicht migriert");
                    nh.uebersprungen++;
                    continue;
                }
                LocalDateTime t = Werte.zeit(h, "StatusAm");
                if (t == null) {
                    t = erstellt;
                    p.befund("DQ-A08", 'N', "tbl_AngebotStatusHistorie", hid, "Zeitpunkt fehlt: ErstelltAm");
                }
                long hId = id("anfrage_status_historie");
                sh.add(historieZeile(hId, id, hs, t, wer(kennungPerson(Werte.ganz(h, "StatusVonPersonID"))),
                        kuerzen(Werte.text(h, "Notiz"), 1000, "tbl_AngebotStatusHistorie", hid, "bemerkung")));
                p.angelegt(ANB, "tbl_AngebotStatusHistorie", hid, "anfrage_status_historie", hId);
                nh.geladen++;
                letzter = hs;
                letzterZeitpunkt = t;
            }
            if (letzter != status) {
                long hId = id("anfrage_status_historie");
                LocalDateTime t = hist.isEmpty() ? erstellt : letzterZeitpunkt.plusSeconds(1);
                String text = hist.isEmpty() ? "Migration: keine Statushistorie im Altsystem"
                        : "Statuskorrektur Migration (aktueller Status im Altsystem weicht von der Historie ab)";
                sh.add(historieZeile(hId, id, status, t, "MIGRATION", text));
                p.angelegt(ANB, "Historie-synthetisch", altId, "anfrage_status_historie", hId);
                p.befund(hist.isEmpty() ? "DQ-A08" : "DQ-A07", 'N', "tbl_Angebot", altId, text);
                zahl("anfrage_status_historie (synthetisch)").geladen++;
            }
            long aId = id("audit_eintrag");
            sa.add(auditZeile(aId, "ANFRAGE", id, "MIGRIERT", null, null, "Altsystem AnbahnungsDB, AngebotID "
                    + altId, "IMPORT", MIG, jetzt));
            p.angelegt(ANB, "Migrationsvermerk", altId, "audit_eintrag", aId);
            zahl("audit_eintrag (Migrationsvermerk)").geladen++;
        }
        s.schreiben();
        sh.schreiben();
        sa.schreiben();

        // Aenderungsprotokoll -> Audit
        Zahl na = zahl("audit_eintrag (Änderungsprotokoll)");
        for (Map<String, Object> z : anb.zeilen("tbl_Aenderungsprotokoll")) {
            na.gelesen++;
            Integer altId = Werte.ganz(z, "AenderungsprotokollID");
            String tabelle = Werte.text(z, "TabelleName");
            Integer datensatz = Werte.ganz(z, "DatensatzID");
            Integer angebot = "tbl_AngebotStatusHistorie".equalsIgnoreCase(tabelle)
                    ? historieZuAngebot.get(datensatz) : datensatz;
            if (angebot == null || !anfrageIds.contains(angebot.longValue())) {
                p.befund("A-PROTOKOLL", 'N', "tbl_Aenderungsprotokoll", altId, "Bezug fehlt, nur im Archiv");
                na.uebersprungen++;
                continue;
            }
            String feld = Werte.text(z, "FeldName");
            String aktion = "Neuanlage".equalsIgnoreCase(feld) ? "ANGELEGT"
                    : "Status".equalsIgnoreCase(feld) ? "STATUS" : "GEAENDERT";
            String q = Werte.text(z, "Aenderungsquelle");
            String quelle = q == null ? "SYSTEM" : q.equalsIgnoreCase("FORMULAR") ? "UI"
                    : q.toUpperCase(Locale.ROOT).contains("IMPORT") ? "IMPORT" : "SYSTEM";
            LocalDateTime t = Objects.requireNonNullElse(Werte.zeit(z, "GeaendertAm"), jetzt);
            long aId = id("audit_eintrag");
            sa.add(auditZeile(aId, "ANFRAGE", angebot.longValue(), aktion,
                    kuerzen(feld, 80, "tbl_Aenderungsprotokoll", altId, "feld"),
                    kuerzen(Werte.text(z, "AlterWert"), 4000, "tbl_Aenderungsprotokoll", altId, "alt"),
                    kuerzen(Werte.text(z, "NeuerWert"), 4000, "tbl_Aenderungsprotokoll", altId, "neu"),
                    quelle, wer(kennungPerson(Werte.ganz(z, "GeaendertVonPersonID"))), t));
            p.angelegt(ANB, "tbl_Aenderungsprotokoll", altId, "audit_eintrag", aId);
            na.geladen++;
        }
        sa.schreiben();
    }

    private static Stapel.Zeile historieZeile(long id, long anfrage, AnfrageStatus s, LocalDateTime t, String benutzer,
                                              String bemerkung) {
        return Stapel.zeile().put("id", id).put("anfrage_id", anfrage).put("status", s).put("zeitpunkt", t)
                .put("benutzer", benutzer).put("bemerkung", bemerkung);
    }

    private static Stapel.Zeile auditZeile(long id, String typ, long objekt, String aktion, String feld, String alt,
                                           String neu, String quelle, String benutzer, LocalDateTime t) {
        return Stapel.zeile().put("id", id).put("objekt_typ", typ).put("objekt_id", objekt).put("aktion", aktion)
                .put("feld", feld).put("alt", alt).put("neu", neu).put("quelle", quelle).put("benutzer", benutzer)
                .put("zeitpunkt", t);
    }

    private static LocalDate erstesDatum(List<Map<String, Object>> hist, int status) {
        return hist.stream().filter(h -> Objects.equals(Werte.ganz(h, "StatusID"), status))
                .map(h -> Werte.zeit(h, "StatusAm")).filter(Objects::nonNull).min(Comparator.naturalOrder())
                .map(LocalDateTime::toLocalDate).orElse(null);
    }

    private static AnfrageStatus anfrageStatus(Integer code) {
        if (code == null) {
            return null;
        }
        for (AnfrageStatus s : AnfrageStatus.values()) {
            if (s.code() == code) {
                return s;
            }
        }
        return null;
    }

    /** Anbahnung speichert Prozente als Bruch wie das Ziel; Ausreisser ausserhalb von -1..1 bleiben, mit Befund. */
    private BigDecimal prozent(BigDecimal b, String tabelle, Object altId, String feld) {
        if (b == null) {
            return null;
        }
        if (b.abs().compareTo(BigDecimal.ONE) > 0) {
            p.befund("DQ-A13", 'H', tabelle, altId, feld + " außerhalb 0–1 (Bruch), unverändert übernommen");
        }
        return zahl(b, 9, 6, tabelle, altId, feld);
    }

    private static Map<Integer, String> name(List<Map<String, Object>> zeilen, String id, String text) {
        Map<Integer, String> m = new HashMap<>();
        zeilen.forEach(z -> m.put(Werte.ganz(z, id), Werte.text(z, text)));
        return m;
    }

    // ================================================================== Aktionsrunden und Gruende

    private void aktionsrunden() throws IOException {
        Set<Integer> vorhanden = new HashSet<>(jdbc.queryForList("select jahr from aktionsrunde", Integer.class));
        Zahl n = zahl("aktionsrunde");
        Stapel s = new Stapel(jdbc, "aktionsrunde");
        for (Map<String, Object> z : bap.zeilen("AdminJahr")) {
            n.gelesen++;
            Integer altId = Werte.ganz(z, "AdminJahrID");
            Integer jahr = Werte.ganz(z, "Jahr");
            jahrVonId.put(altId, jahr);
            if (vorhanden.contains(jahr)) {
                Long id = jdbc.queryForObject("select id from aktionsrunde where jahr = ?", Long.class, jahr);
                p.zugeordnet(BAP, "AdminJahr", altId, "aktionsrunde", id);
                n.geladen++;
                continue;
            }
            long id = id("aktionsrunde");
            s.add(Stapel.zeile().put("id", id).put("jahr", jahr).put("bezeichnung", "Flottenaktion " + jahr)
                    .put("beitragsbasis", jahr == 2023 ? "VERDIENTER_BEITRAG" : "JBB").put("hf_stichmonat", 10)
                    .put("rueckmeldefrist_tage", 28).put("erinnerungsfrist_tage", 14).put("rueckmelde_adresse", null)
                    .put("absender", null).put("version", 0L).put("angelegt_am", jetzt).put("geaendert_am", jetzt));
            p.angelegt(BAP, "AdminJahr", altId, "aktionsrunde", id);
            n.geladen++;
        }
        s.schreiben();
    }

    /** Die sechs Admin-Tabellen der Gruende und ihre Spalte in der Massnahme. */
    record GrundTabelle(String tabelle, Bereich bereich, boolean nein, String massnahmeSpalte) {
        String idSpalte() { return tabelle + "ID"; }

        String textSpalte() { return tabelle.substring("Admin".length()); }
    }

    static final List<GrundTabelle> GRUND_TABELLEN = List.of(
            new GrundTabelle("AdminSanierungBapGruende", Bereich.SANIERUNG, false, "SanierungBapGruende"),
            new GrundTabelle("AdminSanierungBapNeinGruende", Bereich.SANIERUNG, true, "SanierungBapNeinGruende"),
            new GrundTabelle("AdminIbapKlauselGruende", Bereich.IBAP_KLAUSEL, false, "IbapKlauselGruende"),
            new GrundTabelle("AdminIbapKlauselNeinGruende", Bereich.IBAP_KLAUSEL, true, "IbapKlauselNeinGruende"),
            new GrundTabelle("AdminIbapUmsetzungGruende", Bereich.IBAP_UMSETZUNG, false, "IbapUmsetzungGruende"),
            new GrundTabelle("AdminIbapUmsetzungNeinGruende", Bereich.IBAP_UMSETZUNG, true,
                    "IbapUmsetzungNeinGruende"));

    private void gruende() throws IOException {
        Map<String, Long> vorhanden = new HashMap<>();
        jdbc.query("select id, jahr, aktionstyp, bereich, nein, text from grund", rs -> {
            vorhanden.put(rs.getInt(2) + "|" + rs.getString(3) + "|" + rs.getString(4) + "|" + rs.getBoolean(5) + "|"
                    + rs.getString(6), rs.getLong(1));
        });
        Set<String> standard = new HashSet<>();
        for (Map<String, Object> z : bap.zeilen("tbl_AktionswechselMapping")) {
            standard.add(Werte.ganz(z, "Aktion") + "|" + Werte.ganz(z, "Jahr") + "|"
                    + Werte.text(z, "FachlicherName") + "|" + Werte.ganz(z, "DefaultID"));
        }
        Zahl n = zahl("grund");
        Stapel s = new Stapel(jdbc, "grund");
        for (GrundTabelle gt : GRUND_TABELLEN) {
            List<Map<String, Object>> zeilen = bap.zeilen(gt.tabelle());
            zeilen.sort(Comparator.comparing(z -> Werte.ganz(z, gt.idSpalte())));
            Map<String, Integer> sortierung = new HashMap<>();
            for (Map<String, Object> z : zeilen) {
                n.gelesen++;
                Integer altId = Werte.ganz(z, gt.idSpalte());
                Integer jahrId = Werte.ganz(z, "JahrId");
                Integer aktionId = Werte.ganz(z, "AktionId");
                Integer jahr = jahrVonId.get(jahrId);
                Aktionstyp a = aktionId == null ? null : Aktionstyp.ausCode(aktionId).orElse(null);
                String text = Werte.roh(z, gt.textSpalte()) == null ? null
                        : Werte.roh(z, gt.textSpalte()).toString();   // Wortlaut unveraendert (Bot Sandra)
                if (text == null || text.isBlank()) {
                    // Altsystem: je Jahr und Aktion ein leerer Eintrag als Vorbelegung „nichts gewaehlt“ -> im Ziel NULL
                    grundIds.put(gt.tabelle() + ":" + altId, LEER);
                    p.befund("DQ-S25", 'N', gt.tabelle(), altId, "leerer Grund (= keine Auswahl), Bezug im Ziel leer");
                    n.uebersprungen++;
                    continue;
                }
                if (jahr == null || a == null) {
                    p.befund("DQ-S07", 'H', gt.tabelle(), altId, "Grund ohne gültiges Jahr oder Aktion, nicht migriert");
                    n.uebersprungen++;
                    continue;
                }
                if (text.length() > 400) {
                    text = kuerzen(text, 400, gt.tabelle(), altId, "text");
                }
                String schluessel = jahr + "|" + a.name() + "|" + gt.bereich().name() + "|" + gt.nein() + "|" + text;
                Long id = vorhanden.get(schluessel);
                if (id != null) {
                    jdbc.update("update grund set altsystem_id = ? where id = ? and altsystem_id is null", altId,
                            id);
                    p.zugeordnet(BAP, gt.tabelle(), altId, "grund", id);
                } else {
                    Grund g = GrundKatalog.merkmale(new Grund(jahr, a, gt.bereich(), gt.nein(), text),
                            sortierung.merge(jahr + "|" + a, 1, Integer::sum) - 1);
                    boolean std = standard.contains(aktionId + "|" + jahrId + "|" + gt.massnahmeSpalte() + "|"
                            + altId);
                    id = id("grund");
                    s.add(Stapel.zeile().put("id", id).put("jahr", jahr).put("aktionstyp", a)
                            .put("bereich", gt.bereich()).put("nein", gt.nein()).put("text", text)
                            .put("kuendigung", g.getKuendigung()).put("kein_bot_export", g.isKeinBotExport())
                            .put("fachlich_leer", g.isFachlichLeer()).put("zuschlag_pflicht", g.isZuschlagPflicht())
                            .put("standard", std).put("sortierung", g.getSortierung()).put("aktiv", true)
                            .put("altsystem_id", altId));
                    vorhanden.put(schluessel, id);
                    p.angelegt(BAP, gt.tabelle(), altId, "grund", id);
                }
                grundIds.put(gt.tabelle() + ":" + altId, id);
                n.geladen++;
            }
        }
        s.schreiben();
    }

    // ================================================================== Massnahmen

    private void massnahmen() throws IOException {
        Map<Integer, Map<String, Object>> renta = proMassnahme(bap.zeilen("MassnahmeRenta"), "MassnahmeRentaID",
                "MassnahmeRenta");
        Map<Integer, Map<String, Object>> mail = proMassnahme(bap.zeilen("MassnahmeMailEinstellung"),
                "MassnahmeMailEinstellungID", "MassnahmeMailEinstellung");
        Map<Integer, Map<String, Object>> alternativen = proMassnahme(bap.zeilen("MassnahmeAlternativAngebote"),
                "MassnahmeAlternativAngeboteID", "MassnahmeAlternativAngebote");
        Map<Integer, List<Map<String, Object>>> historie = gruppiert(bap.zeilen("MassnahmeStatusHistorie"),
                "MassnahmeStatusHistorieID");
        Map<Integer, List<Map<String, Object>>> changelog = gruppiert(bap.zeilen("MassnahmeChangeLog"),
                "MassnahmeChangeLogID");

        Zahl n = zahl("massnahme");
        Zahl nv = zahl("massnahme_variante");
        Zahl nh = zahl("massnahme_status_historie");
        Zahl nc = zahl("audit_eintrag (Massnahme-ChangeLog)");
        Summe gesamt = summe("massnahme.gesamtergebnis");
        Summe mehr = summe("massnahme.san_mehrbeitrag");
        Summe ibapMehr = summe("massnahme.ibapu_mehrbeitrag");
        Stapel s = new Stapel(jdbc, "massnahme", platzhalterRv);
        Stapel sv = new Stapel(jdbc, "massnahme_variante", s);
        Stapel sh = new Stapel(jdbc, "massnahme_status_historie", s);
        Stapel sa = new Stapel(jdbc, "audit_eintrag");
        Stapel sab = new Stapel(jdbc, "massnahme_abweichung", s);
        Map<String, Integer> fachschluessel = new HashMap<>();

        List<Map<String, Object>> zeilen = bap.zeilen("Massnahme");
        for (Map<String, Object> z : zeilen) {
            n.gelesen++;
            Integer altId = Werte.ganz(z, "MassnahmeID");
            BigDecimal ge = Werte.zahl(z, "Gesamtergebnis");
            BigDecimal sm = Werte.zahl(z, "SanierungBapMehrbeitragEuro");
            BigDecimal im = Werte.zahl(z, "IbapUmsetzungMehrbeitragEuro");
            addSoll(gesamt, ge);
            addSoll(mehr, sm);
            addSoll(ibapMehr, im);
            Integer jahr = jahrVonId.get(Werte.ganz(z, "Jahr"));
            Aktionstyp aktion = Werte.ganz(z, "Aktion") == null ? null
                    : Aktionstyp.ausCode(Werte.ganz(z, "Aktion")).orElse(null);
            MassnahmeStatus status = massnahmeStatus(Werte.ganz(z, "Status"));
            if (jahr == null || aktion == null || status == null) {
                p.befund("DQ-S00", 'K', "Massnahme", altId, "Jahr, Aktion oder Status unbekannt, nicht migriert");
                n.uebersprungen++;
                addUebersprungen(gesamt, ge);
                addUebersprungen(mehr, sm);
                addUebersprungen(ibapMehr, im);
                continue;
            }
            long id = altId.longValue();
            Long rv = rahmenvertragFuer(Werte.text(z, "Rahmenpolice"), altId);
            String fs = rv + "|" + jahr + "|" + aktion + "|" + Werte.wahr(z, "ZusaetzlicheMassnahme");
            Integer erster = fachschluessel.putIfAbsent(fs, altId);
            if (erster != null) {
                p.befund("DQ-S02", 'H', "Massnahme", altId, "Mehrfach-Maßnahme (Rahmenpolice + Jahr + Aktion) mit "
                        + erster);
            }
            List<Map<String, Object>> hist = new ArrayList<>(historie.getOrDefault(altId, List.of()));
            hist.sort(Comparator.comparing((Map<String, Object> h) -> Werte.zeit(h, "StatusAm"),
                    Comparator.nullsFirst(Comparator.naturalOrder())));
            List<Map<String, Object>> cl = new ArrayList<>(changelog.getOrDefault(altId, List.of()));
            cl.sort(Comparator.comparing((Map<String, Object> h) -> Werte.zeit(h, "MassnahmeAenderungTimeStamp"),
                    Comparator.nullsFirst(Comparator.naturalOrder())));
            LocalDateTime angelegt = hist.stream().map(h -> Werte.zeit(h, "StatusAm")).filter(Objects::nonNull)
                    .findFirst().orElse(null);
            LocalDateTime ersteAenderung = cl.stream().map(h -> Werte.zeit(h, "MassnahmeAenderungTimeStamp"))
                    .filter(Objects::nonNull).findFirst().orElse(null);
            if (angelegt == null || (ersteAenderung != null && ersteAenderung.isBefore(angelegt))) {
                angelegt = ersteAenderung;
            }
            if (angelegt == null) {
                angelegt = LocalDate.of(jahr - 1, 10, 1).atStartOfDay();
                p.befund("DQ-S14", 'N', "Massnahme", altId, "Anlagezeitpunkt unbekannt: 01.10. des Vorjahres");
            }
            LocalDateTime geaendert = angelegt;
            String geaendertVon = MIG;
            for (Map<String, Object> c : cl) {
                LocalDateTime t = Werte.zeit(c, "MassnahmeAenderungTimeStamp");
                if (t != null && !t.isBefore(geaendert)) {
                    geaendert = t;
                    geaendertVon = wer(Werte.text(c, "MassnahmeAenderungBenutzer"));
                }
            }
            for (Map<String, Object> h : hist) {
                LocalDateTime t = Werte.zeit(h, "StatusAm");
                if (t != null && t.isAfter(geaendert)) {
                    geaendert = t;
                    geaendertVon = wer(Werte.text(h, "StatusVon"));
                }
            }
            LocalDateTime erledigt = Werte.zeit(z, "ErledigtTimeStamp");
            if (erledigt == null && (status == MassnahmeStatus.ERLEDIGT || status == MassnahmeStatus.GESCHLOSSEN)) {
                // nur echte Statuswechsel; INITIALISIERUNG-Eintraege tragen das Datum der Access-Einrichtung und
                // wuerden alte Massnahmen hinter die Importgrenze des Bots schieben (Doppelumsetzung)
                erledigt = hist.stream().filter(h -> Objects.equals(Werte.ganz(h, "StatusID"), 4))
                        .filter(h -> !"INITIALISIERUNG".equalsIgnoreCase(Werte.text(h, "StatusQuelle")))
                        .map(h -> Werte.zeit(h, "StatusAm")).filter(Objects::nonNull).reduce((a, b) -> b)
                        .orElse(null);
                p.befund("DQ-S14", 'M', "Massnahme", altId, "Erledigt ohne Zeitstempel: "
                        + (erledigt == null ? "bleibt leer" : "letzter Wechsel auf Erledigt"));
            }
            Map<String, Object> r = renta.getOrDefault(altId, Map.of());
            if (r.isEmpty()) {
                p.befund("DQ-S18", 'M', "Massnahme", altId, "keine Renta-Daten");
            }
            Map<String, Object> me = mail.getOrDefault(altId, Map.of());
            String sachbearbeiter = Werte.kennung(Werte.text(z, "SachbearbeiterUserId"));
            Long sbId = benutzerId(sachbearbeiter);
            if (sachbearbeiter != null && sbId == null) {
                p.befund("V-KENNUNG", 'N', "Massnahme", altId, "Sachbearbeiter-Kennung unbekannt, Bezug leer");
            }
            BigDecimal gesamtZiel = ge != null && ge.signum() == 0 ? null : betrag(ge, "Massnahme", altId,
                    "gesamtergebnis");
            if (ge != null && ge.signum() == 0) {
                p.befund("DQ-S13", 'N', "Massnahme", altId, "Gesamtergebnis 0 als leer übernommen");
            }
            BigDecimal sanZ = Werte.zahl(z, "SanierungBapZuschlagProzent");
            if (sanZ != null && sanZ.compareTo(BigDecimal.valueOf(100)) > 0) {
                p.befund("DQ-S09", 'H', "Massnahme", altId, "Sanierungszuschlag über 100 %, unverändert übernommen");
            }
            String versandweg = Werte.text(z, "Versandweg");
            Stapel.Zeile m = Stapel.zeile().put("id", id).put("jahr", jahr).put("rahmenvertrag_id", rv)
                    .put("aktionstyp", aktion).put("zusaetzlich", Werte.wahr(z, "ZusaetzlicheMassnahme"))
                    .put("status", status).put("sachbearbeiter_id", sbId)
                    .put("uw_zuordnung", kuerzen(Werte.text(z, "UwOrgEinheit"), 120, "Massnahme", altId, "uw"))
                    .put("mitwirker_nr", kuerzen(Werte.text(z, "MitwirkerNummer"), 20, "Massnahme", altId,
                            "mitwirker_nr"))
                    .put("versand_ueber_vermittler", versandweg != null
                            && versandweg.toLowerCase(Locale.GERMAN).contains("vermittler"))
                    .put("sammelabrechnung", Werte.wahr(z, "SammelabrechnungVereinbaren"))
                    .put("umsetzung_zum", Werte.datum(z, "UmsetzungZum"))
                    .put("kuendigung", Werte.wahr(z, "Kuendigung"));
            for (GrundTabelle gt : GRUND_TABELLEN) {
                String spalte = switch (gt.bereich()) {
                    case SANIERUNG -> "san";
                    case IBAP_KLAUSEL -> "ibapk";
                    case IBAP_UMSETZUNG -> "ibapu";
                } + (gt.nein() ? "_nein" : "") + "_grund_id";
                m.put(spalte, grund(gt, Werte.ganz(z, gt.massnahmeSpalte()), altId));
            }
            m.put("san_bemerkung", kuerzen(Werte.text(z, "SanierungBapBemerkung"), 2000, "Massnahme", altId, "san"))
                    .put("san_nein_bemerkung", kuerzen(Werte.text(z, "SanierungBapNeinBemerkung"), 2000, "Massnahme",
                            altId, "san_nein"))
                    .put("san_zuschlag", zahl(sanZ, 9, 4, "Massnahme", altId, "san_zuschlag"))
                    .put("san_mehrbeitrag", betragMitSumme(sm, mehr, "Massnahme", altId, "san_mehrbeitrag"))
                    .put("san_schadenrueckkauf", betrag(Werte.zahl(z, "SanierungBapSchadenrueckkaufEuro"),
                            "Massnahme", altId, "san_schadenrueckkauf"))
                    .put("san_ersparnis_kh_sb", betrag(Werte.zahl(z, "SanierungBapErsparnisKhSbEuro"), "Massnahme",
                            altId, "san_ersparnis_kh_sb"))
                    .put("san_ersparnis_kasko_sb", betrag(Werte.zahl(z, "SanierungBapErsparnisKaskoSbEuro"),
                            "Massnahme", altId, "san_ersparnis_kasko_sb"))
                    .put("san_kh_sb", betrag(Werte.zahl(z, "SanierungBapKhSbEuro"), "Massnahme", altId, "kh_sb"))
                    .put("san_vk_sb", betrag(Werte.zahl(z, "SanierungBapVollkaskoSbEuro"), "Massnahme", altId,
                            "vk_sb"))
                    .put("san_tk_sb", betrag(Werte.zahl(z, "SanierungBapTeilkaskoSbEuro"), "Massnahme", altId,
                            "tk_sb"))
                    .put("san_gewinnbeteiligung", Werte.wahr(z, "SanierungBapGewinnbeteiligung"))
                    .put("san_ergebnis", betrag(Werte.zahl(z, "SanierungBapGesamtergebnis"), "Massnahme", altId,
                            "san_ergebnis"))
                    .put("ibapk_bemerkung", kuerzen(Werte.text(z, "IbapKlauselBemerkung"), 2000, "Massnahme", altId,
                            "ibapk"))
                    .put("ibapk_nein_bemerkung", kuerzen(Werte.text(z, "IbapKlauselNeinBemerkung"), 2000,
                            "Massnahme", altId, "ibapk_nein"))
                    .put("ibapu_bemerkung", kuerzen(Werte.text(z, "IbapUmsetzungBemerkung"), 2000, "Massnahme",
                            altId, "ibapu"))
                    .put("ibapu_nein_bemerkung", kuerzen(Werte.text(z, "IbapUmsetzungNeinBemerkung"), 2000,
                            "Massnahme", altId, "ibapu_nein"))
                    .put("ibapu_zuschlag", zahl(Werte.zahl(z, "IbapUmsetzungZuschlagProzent"), 9, 4, "Massnahme",
                            altId, "ibapu_zuschlag"))
                    .put("ibapu_mehrbeitrag", betragMitSumme(im, ibapMehr, "Massnahme", altId, "ibapu_mehrbeitrag"))
                    .put("gesamtergebnis", gesamtZiel)
                    .put("renta_sq_mehrjahre", zahl(Werte.zahl(r, "SchadenquoteMehrereJahreProzent"), 9, 4,
                            "MassnahmeRenta", altId, "renta_sq_mehrjahre"))
                    .put("renta_sq_mehrjahre_jahre", kuerzen(Werte.text(r, "SchadenquoteMehrereJahreszahlen"), 20,
                            "MassnahmeRenta", altId, "renta_sq_mehrjahre_jahre"))
                    .put("renta_aufwand_mehrjahre", betrag(Werte.zahl(r, "SchadenaufwendungenMehrereJahreEuro"),
                            "MassnahmeRenta", altId, "renta_aufwand_mehrjahre"))
                    .put("renta_vb_mehrjahre", betrag(Werte.zahl(r, "VerdienterBeitragMehrereJahreEuro"),
                            "MassnahmeRenta", altId, "renta_vb_mehrjahre"))
                    .put("renta_sq_einjahr", zahl(Werte.zahl(r, "SchadenquoteEinJahrProzent"), 9, 4,
                            "MassnahmeRenta", altId, "renta_sq_einjahr"))
                    .put("renta_aufwand_einjahr", betrag(Werte.zahl(r, "SchadenaufwendungenEinJahrEuro"),
                            "MassnahmeRenta", altId, "renta_aufwand_einjahr"))
                    .put("renta_vb_einjahr", betrag(Werte.zahl(r, "VerdienterBeitragEinJahrEuro"), "MassnahmeRenta",
                            altId, "renta_vb_einjahr"))
                    .put("renta_jbb_einjahr", betrag(Werte.zahl(r, "JbbEinJahrEuro"), "MassnahmeRenta", altId,
                            "renta_jbb_einjahr"))
                    .put("renta_bezugsjahr", Werte.ganz(r, "SchadenquoteEinJahreszahl"))
                    .put("renta_erwartung_prozent", zahl(Werte.zahl(r, "ErwartungSparteinProzentUrspruenglich"), 9,
                            4, "MassnahmeRenta", altId, "renta_erwartung_prozent"))
                    .put("renta_erwartung_euro", betrag(Werte.zahl(r, "ErwartungSparteinEuroUrspruenglich"),
                            "MassnahmeRenta", altId, "renta_erwartung_euro"))
                    .put("renta_ergebnis_storno", betrag(Werte.zahl(r, "ErgebnisStornoEuro"), "MassnahmeRenta",
                            altId, "renta_ergebnis_storno"))
                    .put("rueckmelde_datum", Werte.datum(me, "MailRueckmeldeDatum"))
                    .put("erinnerung_datum", Werte.datum(me, "MailRueckmeldeErinnerungDatum"))
                    .put("signatur", signatur(Werte.roh(me, "MailAnsprechpartnerSignatur")))
                    .put("rueckmeldung_uebernommen", false)
                    .put("weitergabe_vertrieb_am", Werte.zeit(z, "WeitergabeAnVertriebTimeStamp"))
                    .put("erledigt_am", erledigt)
                    .put("erneute_weitergabe_bot", Werte.zeit(z, "ErneuteWeitergabeBot"))
                    .put("version", 0L).put("angelegt_am", angelegt).put("angelegt_von", MIG)
                    .put("geaendert_am", geaendert).put("geaendert_von", geaendertVon);
            s.add(m);
            p.angelegt(BAP, "Massnahme", altId, "massnahme", id);
            massnahmeAngelegt.put(id, angelegt);
            massnahmeErledigt.put(id, erledigt);
            n.geladen++;

            // Varianten (vier feste Spaltenbloecke)
            Map<String, Object> alt = alternativen.get(altId);
            if (alt != null) {
                for (int i = 1; i <= 4; i++) {
                    String v = "Alternative" + i;
                    boolean belegt = Werte.wahr(alt, v);
                    for (String f : List.of("ZuschlagProzent", "KhSbEuro", "VollkaskoSbEuro", "TeilkaskoSbEuro",
                            "ErsparnisKaskoSbEuro", "ErsparnisKhSbEuro", "SchadenrueckkaufEuro", "MehrbeitragEuro",
                            "Gesamtergebnis")) {
                        belegt |= Werte.zahl(alt, v + f) != null;
                    }
                    if (!belegt) {
                        continue;
                    }
                    nv.gelesen++;
                    Object q = Werte.ganz(alt, "MassnahmeAlternativAngeboteID");
                    long vid = id("massnahme_variante");
                    sv.add(Stapel.zeile().put("id", vid).put("massnahme_id", id).put("nummer", i)
                            .put("zuschlag", zahl(Werte.zahl(alt, v + "ZuschlagProzent"), 9, 4,
                                    "MassnahmeAlternativAngebote", q, "zuschlag"))
                            .put("kh_sb", betrag(Werte.zahl(alt, v + "KhSbEuro"), "MassnahmeAlternativAngebote", q,
                                    "kh_sb"))
                            .put("vk_sb", betrag(Werte.zahl(alt, v + "VollkaskoSbEuro"), "MassnahmeAlternativAngebote",
                                    q, "vk_sb"))
                            .put("tk_sb", betrag(Werte.zahl(alt, v + "TeilkaskoSbEuro"),
                                    "MassnahmeAlternativAngebote", q, "tk_sb"))
                            .put("ersparnis_kh_sb", betrag(Werte.zahl(alt, v + "ErsparnisKhSbEuro"),
                                    "MassnahmeAlternativAngebote", q, "ersparnis_kh_sb"))
                            .put("ersparnis_kasko_sb", betrag(Werte.zahl(alt, v + "ErsparnisKaskoSbEuro"),
                                    "MassnahmeAlternativAngebote", q, "ersparnis_kasko_sb"))
                            .put("schadenrueckkauf", betrag(Werte.zahl(alt, v + "SchadenrueckkaufEuro"),
                                    "MassnahmeAlternativAngebote", q, "schadenrueckkauf"))
                            .put("gewinnbeteiligung", Werte.wahr(alt, v + "Gewinnbeteiligung"))
                            .put("mehrbeitrag", betrag(Werte.zahl(alt, v + "MehrbeitragEuro"),
                                    "MassnahmeAlternativAngebote", q, "mehrbeitrag"))
                            .put("ergebnis", betrag(Werte.zahl(alt, v + "Gesamtergebnis"),
                                    "MassnahmeAlternativAngebote", q, "ergebnis")));
                    p.angelegt(BAP, "MassnahmeAlternativAngebote", q + "#" + i, "massnahme_variante", vid);
                    nv.geladen++;
                }
            }

            // Statushistorie
            for (Map<String, Object> h : hist) {
                nh.gelesen++;
                Integer hid = Werte.ganz(h, "MassnahmeStatusHistorieID");
                MassnahmeStatus hs = massnahmeStatus(Werte.ganz(h, "StatusID"));
                if (hs == null) {
                    p.befund("DQ-S00", 'H', "MassnahmeStatusHistorie", hid, "Status unbekannt, nicht migriert");
                    nh.uebersprungen++;
                    continue;
                }
                String q = Werte.text(h, "StatusQuelle");
                String quelle = q == null ? "IMPORT" : switch (q.toUpperCase(Locale.ROOT)) {
                    case "FORMULAR" -> "UI";
                    case "SYSTEM" -> "REGEL";
                    default -> "IMPORT";
                };
                long hId = id("massnahme_status_historie");
                sh.add(Stapel.zeile().put("id", hId).put("massnahme_id", id).put("status", hs)
                        .put("zeitpunkt", Objects.requireNonNullElse(Werte.zeit(h, "StatusAm"), angelegt))
                        .put("benutzer", wer(Werte.text(h, "StatusVon"))).put("quelle", quelle)
                        .put("bemerkung", q == null ? null : "Altsystem: " + q));
                p.angelegt(BAP, "MassnahmeStatusHistorie", hid, "massnahme_status_historie", hId);
                nh.geladen++;
            }
            // Aenderungsprotokoll (wer hat wann geaendert, ohne Feldinhalt)
            for (Map<String, Object> c : cl) {
                nc.gelesen++;
                Integer cid = Werte.ganz(c, "MassnahmeChangeLogID");
                long aId = id("audit_eintrag");
                sa.add(auditZeile(aId, "MASSNAHME", id, "GEAENDERT", null, null, null, "UI",
                        wer(Werte.text(c, "MassnahmeAenderungBenutzer")),
                        Objects.requireNonNullElse(Werte.zeit(c, "MassnahmeAenderungTimeStamp"), angelegt)));
                p.angelegt(BAP, "MassnahmeChangeLog", cid, "audit_eintrag", aId);
                nc.geladen++;
            }
            long aId = id("audit_eintrag");
            sa.add(auditZeile(aId, "MASSNAHME", id, "MIGRIERT", null, null, "Altsystem BAP-Sanierung, MassnahmeID "
                    + altId, "IMPORT", MIG, jetzt));
            p.angelegt(BAP, "Migrationsvermerk", altId, "audit_eintrag", aId);
            zahl("audit_eintrag (Migrationsvermerk)").geladen++;

            // Abweichungsgruende aus den Feldern der Massnahme (Einmalzahlung, Beitragsabsenkung)
            BigDecimal einmal = Werte.zahl(z, "ErgebnisbeeinflussungEinmalzahlungEuro");
            String einmalText = Werte.text(z, "ErgebnisbeeinflussungEinmalzahlungBemerkung");
            if (einmal != null || einmalText != null) {
                abweichung(sab, id, "EINMALZAHLUNG", betrag(einmal, "Massnahme", altId, "einmalzahlung"),
                        kuerzen(einmalText, 1000, "Massnahme", altId, "einmalzahlung"), geaendert,
                        "Massnahme.Einmalzahlung", altId);
                zahl("massnahme_abweichung (Einmalzahlung)").geladen++;
            }
            BigDecimal absenkung = Werte.zahl(z, "ErgebnisbeeinflussungBeitragsabsenkungProzent");
            String absenkungText = Werte.text(z, "ErgebnisbeeinflussungBeitragsabsenkungBemerkung");
            if (absenkung != null || absenkungText != null) {
                String text = (absenkung == null ? "" : "Beitragsabsenkung " + absenkung.stripTrailingZeros()
                        .toPlainString() + " (Altsystem-Wert)" + (absenkungText == null ? "" : ": "))
                        + (absenkungText == null ? "" : absenkungText);
                abweichung(sab, id, "BEITRAGSABSENKUNG", null, kuerzen(text, 1000, "Massnahme", altId, "absenkung"),
                        geaendert, "Massnahme.Beitragsabsenkung", altId);
                zahl("massnahme_abweichung (Beitragsabsenkung)").geladen++;
            }
        }
        platzhalterRv.schreiben();
        s.schreiben();
        sv.schreiben();
        sh.schreiben();
        sa.schreiben();
        // Waisen der 1:1-Tabellen
        alternativen.keySet().stream().filter(k -> !massnahmeAngelegt.containsKey(k.longValue()))
                .forEach(k -> p.befund("DQ-S18", 'M', "MassnahmeAlternativAngebote", k, "ohne Maßnahme, nur Archiv"));
        renta.keySet().stream().filter(k -> !massnahmeAngelegt.containsKey(k.longValue()))
                .forEach(k -> p.befund("DQ-S18", 'M', "MassnahmeRenta", k, "ohne Maßnahme, nur Archiv"));

        bemerkungen();
        datenlage(sab);
        sab.schreiben();
        budget();
        mails();
        hostauftraege();
    }

    private void abweichung(Stapel s, long massnahme, String grund, BigDecimal betrag, String bemerkung,
                            LocalDateTime t, String quelleTabelle, Object altId) {
        long id = id("massnahme_abweichung");
        s.add(Stapel.zeile().put("id", id).put("massnahme_id", massnahme).put("grund", grund).put("betrag", betrag)
                .put("bemerkung", bemerkung).put("erfasst_am", t).put("erfasst_von", MIG));
        p.angelegt(BAP, quelleTabelle, altId, "massnahme_abweichung", id);
    }

    private Long grund(GrundTabelle gt, Integer altId, Object massnahme) {
        if (altId == null) {
            return null;
        }
        Long id = grundIds.get(gt.tabelle() + ":" + altId);
        if (Objects.equals(id, LEER)) {
            return null;
        }
        if (id == null) {
            p.befund("DQ-S08", 'H', "Massnahme", massnahme, gt.massnahmeSpalte() + " " + altId
                    + " fehlt im Katalog, Bezug leer");
        }
        return id;
    }

    private static MassnahmeStatus massnahmeStatus(Integer code) {
        if (code == null) {
            return null;
        }
        for (MassnahmeStatus s : MassnahmeStatus.values()) {
            if (s.code() == code) {
                return s;
            }
        }
        return null;
    }

    static String signatur(Object alt) {
        String s = alt == null ? "" : alt.toString().strip().toLowerCase(Locale.ROOT);
        return s.contains("taskforce") || s.contains("team") ? "TEAM" : "SACHBEARBEITUNG";
    }

    private void bemerkungen() throws IOException {
        Zahl n = zahl("massnahme_bemerkung");
        Stapel s = new Stapel(jdbc, "massnahme_bemerkung");
        long leer = 0;
        for (Map<String, Object> z : bap.zeilen("MassnahmeBemerkung")) {
            n.gelesen++;
            Integer altId = Werte.ganz(z, "MassnahmeBemerkungID");
            Integer m = Werte.ganz(z, "MassnahmeID");
            String text = Werte.text(z, "InterneBemerkung");
            if (text == null) {
                leer++;
                n.uebersprungen++;
                continue;
            }
            if (m == null || !massnahmeAngelegt.containsKey(m.longValue())) {
                p.befund("DQ-S19", 'H', "MassnahmeBemerkung", altId, "Bemerkung ohne Maßnahme, nur Archiv");
                n.uebersprungen++;
                continue;
            }
            long id = id("massnahme_bemerkung");
            s.add(Stapel.zeile().put("id", id).put("massnahme_id", m.longValue())
                    .put("text", kuerzen(text, 4000, "MassnahmeBemerkung", altId, "text"))
                    .put("zeitpunkt", Objects.requireNonNullElse(Werte.zeit(z, "TimeStamp"),
                            massnahmeAngelegt.get(m.longValue())))
                    .put("benutzer", wer(Werte.text(z, "UserId"))));
            p.angelegt(BAP, "MassnahmeBemerkung", altId, "massnahme_bemerkung", id);
            n.geladen++;
        }
        s.schreiben();
        if (leer > 0) {
            p.befund("B-LEER", 'N', "MassnahmeBemerkung", null, leer + " Bemerkungen ohne Text nicht migriert "
                    + "(nur Archiv)");
        }
    }

    private void datenlage(Stapel sab) throws IOException {
        Map<Integer, String> gruende = name(bap.zeilen("AdminDatenlageGruende"), "AdminDatenlageGruendeID",
                "DatenlageGruende");
        Zahl n = zahl("massnahme_abweichung (Datenlage)");
        Summe summe = summe("massnahme_abweichung.betrag (Datenlage)");
        for (Map<String, Object> z : bap.zeilen("MassnahmeDatenlage")) {
            n.gelesen++;
            Integer altId = Werte.ganz(z, "MassnahmeDatenlageID");
            Integer m = Werte.ganz(z, "MassnahmeID");
            BigDecimal b = Werte.zahl(z, "DatenlageBetrag");
            addSoll(summe, b);
            String text = gruende.get(Werte.ganz(z, "DatenlageGrund"));
            String grund = text == null ? null : switch (text.strip().toLowerCase(Locale.GERMAN)) {
                case "datenlage" -> "DATENLAGE";
                case "reserveauflösung" -> "RESERVEAUFLOESUNG";
                case "portfoliosanierung" -> "PORTFOLIOSANIERUNG";
                case "verschoben", "verschiebung" -> "VERSCHIEBUNG";
                case "mehrbeiträge" -> "MEHRBEITRAEGE";
                default -> null;
            };
            if (m == null || !massnahmeAngelegt.containsKey(m.longValue()) || grund == null) {
                p.befund("DQ-S18", 'H', "MassnahmeDatenlage", altId, "ohne Maßnahme oder Grund unbekannt, nur Archiv");
                n.uebersprungen++;
                addUebersprungen(summe, b);
                continue;
            }
            String kommentar = Werte.text(z, "DatenlageKommentar");
            if (kommentar != null && kommentar.toLowerCase(Locale.GERMAN).contains("technischer platzhalter")) {
                p.befund("DQ-S24", 'N', "MassnahmeDatenlage", altId, "technischer Platzhalter, unverändert übernommen");
            }
            abweichung(sab, m.longValue(), grund, betrag(b, "MassnahmeDatenlage", altId, "betrag"),
                    kuerzen(kommentar, 1000, "MassnahmeDatenlage", altId, "bemerkung"),
                    massnahmeAngelegt.get(m.longValue()), "MassnahmeDatenlage", altId);
            n.geladen++;
        }
    }

    private void budget() throws IOException {
        Map<Integer, String> gruende = name(bap.zeilen("AdminErgebnisbeeinflussungVertriebsbudgetGruende"),
                "AdminErgebnisbeeinflussungVertriebsbudgetGruendeID", "ErgebnisbeeinflussungVertriebsbudgetGrund");
        Zahl n = zahl("massnahme_budget");
        Summe summe = summe("massnahme_budget.betrag");
        Stapel s = new Stapel(jdbc, "massnahme_budget");
        for (Map<String, Object> z : bap.zeilen("MassnahmeErgebnisbeeinflussungVertriebsbudget")) {
            n.gelesen++;
            Integer altId = Werte.ganz(z, "MassnahmeErgebnisbeeinflussungVertriebsbudgetID");
            Integer m = Werte.ganz(z, "MassnahmeID");
            BigDecimal b = Werte.zahl(z, "ErgebnisbeeinflussungVertriebsbudgetEuro");
            addSoll(summe, b);
            String art = budgetart(gruende.get(Werte.ganz(z, "AdminErgebnisbeeinflussungVertriebsbudgetGruendeID")));
            if (m == null || !massnahmeAngelegt.containsKey(m.longValue()) || art == null) {
                p.befund("DQ-S18", 'H', "MassnahmeErgebnisbeeinflussungVertriebsbudget", altId,
                        "ohne Maßnahme oder Budgetart unbekannt, nur Archiv");
                n.uebersprungen++;
                addUebersprungen(summe, b);
                continue;
            }
            String bem = Werte.text(z, "ErgebnisbeeinflussungVertriebsbudgetBemerkung");
            if (bem != null && bem.toLowerCase(Locale.GERMAN).contains("technischer platzhalter")) {
                p.befund("DQ-S24", 'N', "MassnahmeErgebnisbeeinflussungVertriebsbudget", altId,
                        "technischer Platzhalter, unverändert übernommen");
            }
            long id = id("massnahme_budget");
            BigDecimal betrag = betrag(b, "MassnahmeErgebnisbeeinflussungVertriebsbudget", altId, "betrag");
            s.add(Stapel.zeile().put("id", id).put("massnahme_id", m.longValue()).put("art", art)
                    .put("betrag", betrag == null ? BigDecimal.ZERO.setScale(2) : betrag)
                    .put("bemerkung", kuerzen(bem, 1000, "MassnahmeErgebnisbeeinflussungVertriebsbudget", altId,
                            "bemerkung"))
                    .put("erfasst_am", massnahmeAngelegt.get(m.longValue())).put("erfasst_von", MIG));
            p.angelegt(BAP, "MassnahmeErgebnisbeeinflussungVertriebsbudget", altId, "massnahme_budget", id);
            n.geladen++;
        }
        s.schreiben();
    }

    static String budgetart(String text) {
        if (text == null) {
            return null;
        }
        String t = text.toLowerCase(Locale.GERMAN);
        return t.startsWith("direktion") ? "DIREKTIONSBEAUFTRAGTER" : t.contains("rd") || t.contains("vd") ? "RD_VD"
                : null;
    }

    private void mails() throws IOException {
        Zahl n = zahl("massnahme_mail");
        Stapel sn = new Stapel(jdbc, "nachricht");
        Stapel sm = new Stapel(jdbc, "massnahme_mail", sn);
        long ohne = 0;
        for (Map<String, Object> z : bap.zeilen("MassnahmeMailVersand")) {
            n.gelesen++;
            Integer altId = Werte.ganz(z, "MassnahmeMailVersandID");
            Integer m = Werte.ganz(z, "MassnahmeID");
            if (m == null || !massnahmeAngelegt.containsKey(m.longValue())) {
                ohne++;
                n.uebersprungen++;
                continue;
            }
            LocalDateTime t = Werte.zeit(z, "MailVersandTimeStamp");
            if (t == null) {
                t = massnahmeAngelegt.get(m.longValue());
                p.befund("DQ-S22", 'N', "MassnahmeMailVersand", altId, "Versandzeitpunkt fehlt");
            }
            String name = Werte.text(z, "MailName");
            String l = name == null ? "" : name.toLowerCase(Locale.GERMAN);
            String art = l.contains("erstinformation") ? "ERSTINFORMATION" : l.contains("erinnerung") ? "ERINNERUNG"
                    : "AKTIONSMAIL";
            String an = Objects.requireNonNullElse(kuerzen(Werte.text(z, "MailAnMailAdresse"), 1000,
                    "MassnahmeMailVersand", altId, "an"), "");
            long nid = id("nachricht");
            sn.add(Stapel.zeile().put("id", nid).put("anfrage_id", null).put("vorlage", "ALTSYSTEM")
                    .put("absender", Objects.requireNonNullElse(kuerzen(Werte.text(z, "MailVonMailAdresse"), 200,
                            "MassnahmeMailVersand", altId, "absender"), "(unbekannt)"))
                    .put("an", an)
                    .put("cc", kuerzen(Werte.text(z, "MailCCMailAdresse"), 1000, "MassnahmeMailVersand", altId, "cc"))
                    .put("bcc", kuerzen(Werte.text(z, "MailBccMailAdresse"), 1000, "MassnahmeMailVersand", altId,
                            "bcc"))
                    .put("an_fachlich", an)
                    .put("betreff", kuerzen(name == null ? "Mail aus dem Altsystem" : name, 400,
                            "MassnahmeMailVersand", altId, "betreff"))
                    .put("inhalt_html", "<p>Mail aus dem Altsystem BAP-Sanierung (in Outlook angezeigt, Inhalt "
                            + "nicht gespeichert).</p>")
                    .put("anlagen", "").put("dokumente", "").put("versandmodus", "ALTSYSTEM")
                    .put("status", "ANGEZEIGT_ALTSYSTEM").put("fehler", null).put("ablage", null)
                    .put("message_id", null).put("versandt_am", t).put("versandt_von", MIG));
            p.angelegt(BAP, "MassnahmeMailVersand", altId, "nachricht", nid);
            long id = id("massnahme_mail");
            sm.add(Stapel.zeile().put("id", id).put("massnahme_id", m.longValue()).put("nachricht_id", nid)
                    .put("art", art).put("versandt_am", t).put("frist", Werte.datum(z, "MailRueckmeldeDatum")));
            p.angelegt(BAP, "MassnahmeMailVersand", altId, "massnahme_mail", id);
            n.geladen++;
        }
        sn.schreiben();
        sm.schreiben();
        if (ohne > 0) {
            p.befund("DQ-S20", 'M', "MassnahmeMailVersand", null, ohne + " Mails ohne Maßnahme (Sammel-"
                    + "Erstinformation), nur Archiv");
        }
    }

    private void hostauftraege() throws IOException {
        Zahl n = zahl("hostauftrag");
        Stapel s = new Stapel(jdbc, "hostauftrag");
        Set<String> guids = new HashSet<>();
        for (Map<String, Object> z : bap.zeilen("BotLog")) {
            n.gelesen++;
            Integer altId = Werte.ganz(z, "BotLogID");
            Integer m = Werte.ganz(z, "MassnahmeID");
            if (m == null || !massnahmeAngelegt.containsKey(m.longValue())) {
                p.befund("H-OHNE", 'N', "BotLog", altId, "Bot-Vorgang ohne Maßnahme, nur Archiv");
                n.uebersprungen++;
                continue;
            }
            String export = Werte.text(z, "ExportStatus");
            String imp = Werte.text(z, "ImportStatus");
            String status = hostStatus(export, imp);
            if ("EXPORTIERT".equals(status)) {
                p.befund("DQ-S23", 'K', "BotLog", altId, "offener Bot-Vorgang (Export ohne Rückmeldung) übernommen; "
                        + "sperrt die Maßnahme, bis er im neuen System erledigt oder verworfen wird");
            }
            LocalDateTime rueck = erste(Werte.zeit(z, "RueckmeldungTimeStamp"),
                    Werte.zeit(z, "RueckmeldungImportTimeStamp"), Werte.zeit(z, "BotErledigungTeil1TimeStamp"));
            LocalDateTime exp = erste(Werte.zeit(z, "ExportTimeStamp"), rueck, massnahmeErledigt.get(m.longValue()),
                    massnahmeAngelegt.get(m.longValue()));
            if (rueck == null && !"EXPORTIERT".equals(status)) {
                rueck = exp;
                p.befund("H-ZEIT", 'M', "BotLog", altId, "Rückmeldezeitpunkt fehlt: Exportzeitpunkt verwendet");
            }
            String guid = Werte.text(z, "BotVorgangGuid");
            if (guid == null || guid.length() > 40 || !guids.add(guid)) {
                guid = "ALT-" + altId;
                guids.add(guid);
            }
            String json = Werte.text(z, "ExportJson");
            String fehler = erste(Werte.text(z, "ImportFehlermeldung"), Werte.text(z, "ExportFehlermeldung"));
            long id = id("hostauftrag");
            s.add(Stapel.zeile().put("id", id).put("massnahme_id", m.longValue()).put("vorgang_guid", guid)
                    .put("bot_user", Objects.requireNonNullElse(kuerzen(Werte.text(z, "BotUserId"), 40, "BotLog",
                            altId, "bot_user"), "ALTSYSTEM"))
                    .put("status", status).put("export_zeit", exp)
                    .put("export_json", json == null ? "{\"altsystem\":true,\"botLogId\":" + altId + "}" : json)
                    .put("export_datei", kuerzen(Werte.text(z, "ExportDateiname"), 300, "BotLog", altId, "datei"))
                    .put("rueckmeldung_zeit", rueck).put("rueckmeldung_json", Werte.text(z, "RueckmeldungJson"))
                    .put("bot_status", kuerzen(Werte.text(z, "BotStatus"), 100, "BotLog", altId, "bot_status"))
                    .put("host_rueckmeldung", kuerzen(erste(Werte.text(z, "RueckmeldungHost"),
                            Werte.text(z, "BotRueckmeldung")), 2000, "BotLog", altId, "host_rueckmeldung"))
                    .put("fehler", kuerzen(fehler, 2000, "BotLog", altId, "fehler")).put("erledigt_von", null)
                    .put("version", 0L));
            p.angelegt(BAP, "BotLog", altId, "hostauftrag", id);
            n.geladen++;
        }
        s.schreiben();
    }

    static String hostStatus(String export, String imp) {
        String e = export == null ? "" : export.toUpperCase(Locale.ROOT);
        String i = imp == null ? "" : imp.toUpperCase(Locale.ROOT);
        if (e.equals("MANUELL_BEREINIGT") || i.equals("IMPORT_MANUELL_ERLEDIGT") && !e.equals("FEHLER")
                && !e.equals("KEIN_KANDIDAT")) {
            return "MANUELL_ERLEDIGT";
        }
        if (e.equals("FEHLER") || e.equals("KEIN_KANDIDAT") || e.equals("EXPORT_VORBEREITET") && !i.equals("IMPORT_OK")) {
            return "VERWORFEN";
        }
        if (i.equals("IMPORT_OK")) {
            return "IMPORT_OK";
        }
        if (i.equals("IMPORT_FEHLER")) {
            return "IMPORT_FEHLER";
        }
        return "EXPORTIERT";
    }

    @SafeVarargs
    private static <T> T erste(T... werte) {
        for (T t : werte) {
            if (t != null) {
                return t;
            }
        }
        return null;
    }

    // ================================================================== Vertriebsbudget

    private void vertriebsbudget() throws IOException {
        Zahl n = zahl("vertriebsbudget");
        Summe summe = summe("vertriebsbudget.betrag");
        Stapel s = new Stapel(jdbc, "vertriebsbudget");
        for (Map<String, Object> z : bap.zeilen("AdminVertriebsbudget")) {
            n.gelesen++;
            Integer altId = Werte.ganz(z, "AdminVertriebsbudgetID");
            BigDecimal b = Werte.zahl(z, "BudgetEuro");
            addSoll(summe, b);
            Integer jahr = jahrVonId.get(Werte.ganz(z, "JahrID"));
            String art = budgetart(Werte.text(z, "AdminErgebnisbeeinflussungVertriebsbudgetGruende"));
            String rdvd = Werte.text(z, "RDVD");
            if (jahr == null || art == null || b == null) {
                p.befund("DQ-S18", 'H', "AdminVertriebsbudget", altId, "Jahr, Art oder Betrag fehlt, nur Archiv");
                n.uebersprungen++;
                addUebersprungen(summe, b);
                continue;
            }
            String weg = null;
            String org = null;
            if (art.equals("DIREKTIONSBEAUFTRAGTER")) {
                weg = rdvd != null && rdvd.toLowerCase(Locale.GERMAN).startsWith("makler") ? "MAKLER" : "AUSSENDIENST";
            } else {
                org = kuerzen(rdvd, 60, "AdminVertriebsbudget", altId, "organisationseinheit");
            }
            long id = id("vertriebsbudget");
            s.add(Stapel.zeile().put("id", id).put("jahr", jahr).put("art", art).put("organisationseinheit", org)
                    .put("vertriebsweg", weg).put("betrag", betrag(b, "AdminVertriebsbudget", altId, "betrag"))
                    .put("bemerkung", rdvd == null ? null : "Altsystem: " + rdvd).put("version", 0L)
                    .put("geaendert_am", jetzt).put("geaendert_von", MIG));
            p.angelegt(BAP, "AdminVertriebsbudget", altId, "vertriebsbudget", id);
            n.geladen++;
        }
        s.schreiben();
    }

    // ================================================================== Hilfen

    private Map<Integer, Map<String, Object>> proMassnahme(List<Map<String, Object>> zeilen, String idSpalte,
                                                           String tabelle) {
        zeilen.sort(Comparator.comparing(z -> Werte.ganz(z, idSpalte)));
        Map<Integer, Map<String, Object>> m = new HashMap<>();
        for (Map<String, Object> z : zeilen) {
            Integer mid = Werte.ganz(z, "MassnahmeID");
            if (mid != null && m.put(mid, z) != null) {
                p.befund("DQ-S18", 'M', tabelle, Werte.ganz(z, idSpalte), "doppelt je Maßnahme: jüngere ID gewinnt");
            }
        }
        return m;
    }

    private static Map<Integer, List<Map<String, Object>>> gruppiert(List<Map<String, Object>> zeilen,
                                                                    String idSpalte) {
        zeilen.sort(Comparator.comparing(z -> Werte.ganz(z, idSpalte)));
        Map<Integer, List<Map<String, Object>>> m = new HashMap<>();
        for (Map<String, Object> z : zeilen) {
            Integer mid = Werte.ganz(z, "MassnahmeID");
            if (mid != null) {
                m.computeIfAbsent(mid, k -> new ArrayList<>()).add(z);
            }
        }
        return m;
    }

    Zahl zahl(String ziel) {
        return zahlen.computeIfAbsent(ziel, k -> new Zahl());
    }

    private Summe summe(String name) {
        return summen.computeIfAbsent(name, k -> new Summe());
    }

    private static void addSoll(Summe s, BigDecimal b) {
        if (b != null) {
            s.soll = s.soll.add(Werte.runden(b, 2));
            s.anzahl++;
        }
    }

    private static void addUebersprungen(Summe s, BigDecimal b) {
        if (b != null) {
            s.uebersprungen = s.uebersprungen.add(Werte.runden(b, 2));
        }
    }

    private long id(String tabelle) {
        return naechsteId.compute(tabelle, (k, v) -> v != null ? v + 1
                : Objects.requireNonNullElse(jdbc.queryForObject("select max(id) from " + tabelle, Long.class), 0L)
                        + 1);
    }

    /** Text auf die Laenge der Zielspalte kuerzen; jede Kuerzung ist ein Befund. */
    private String kuerzen(String s, int max, String tabelle, Object altId, String feld) {
        if (s == null || s.length() <= max) {
            return s;
        }
        p.befund("LAENGE", 'M', tabelle, altId, feld + ": " + s.length() + " Zeichen, gekürzt auf " + max);
        return s.substring(0, max);
    }

    private BigDecimal betrag(BigDecimal b, String tabelle, Object altId, String feld) {
        return zahl(b, 14, 2, tabelle, altId, feld);
    }

    private BigDecimal betragMitSumme(BigDecimal b, Summe s, String tabelle, Object altId, String feld) {
        BigDecimal r = betrag(b, tabelle, altId, feld);
        if (b != null && r == null) {
            addUebersprungen(s, b);
        }
        return r;
    }

    /** Wert in numeric(praezision, stellen) einpassen; passt er nicht, bleibt das Feld leer (Befund UEBERLAUF). */
    private BigDecimal zahl(BigDecimal b, int praezision, int stellen, String tabelle, Object altId, String feld) {
        if (b == null) {
            return null;
        }
        if (!Werte.passt(b, praezision, stellen)) {
            p.befund("UEBERLAUF", 'H', tabelle, altId, feld + " passt nicht in numeric(" + praezision + "," + stellen
                    + "), leer übernommen (Wert im Archiv)");
            return null;
        }
        return Werte.runden(b, stellen);
    }

    /** Hoechste vergebene ID je Zieltabelle (fuer den Neustart der Identity-Spalten). */
    Map<String, Long> hoechsteIds() {
        return naechsteId;
    }
}

package de.flotte.app.sanierung;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import de.flotte.app.plattform.AktuellerBenutzer;
import de.flotte.app.plattform.Audit;
import de.flotte.app.plattform.Fehler;
import de.flotte.app.stammdaten.Rahmenvertrag;
import de.flotte.app.stammdaten.Vermittler;
import de.flotte.app.stammdaten.Vertriebsweg;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Uebergabe erledigter Massnahmen an Bot Sandra, der sie im Host umsetzt (bisher modBotExport / modBotImport).
 *
 * <p>Das Exportformat ist unveraendert: {@code BotExport_<Bot>.json}, UTF-8 mit BOM, Zeilenende CRLF, gleiche
 * Feldnamen und Werte wie bisher. Neu ist, dass ein Bot den naechsten Vorgang auch ueber REST abholen und seine
 * Rueckmeldung ueber REST liefern kann; der Dateiweg bleibt daneben bestehen. Die bisherige „Sperre“ ist jetzt ein
 * offener {@link Hostauftrag}.
 */
@Service
public class BotSchnittstelle {

    private static final DateTimeFormatter ZEIT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");
    private static final String BOM = "﻿";
    static final String ERFOLGREICH = "ERFOLGREICH";

    /** Warum eine erledigte Massnahme (noch) nicht an den Bot geht; leer = geht. */
    public record Kandidat(Massnahme massnahme, boolean bereit, String grund, boolean kuendigungWuerttembergische,
                           boolean keineUmsetzung) {
    }

    public record Rueckmeldeergebnis(String quelle, boolean ok, String meldung, Long massnahmeId) {
    }

    private final MassnahmeRepository massnahmen;
    private final HostauftragRepository auftraege;
    private final BotExportregelRepository regeln;
    private final MassnahmeDienst dienst;
    private final SanierungEigenschaften eigenschaften;
    private final AktuellerBenutzer aktuell;
    private final Audit audit;
    private final JsonMapper json;
    private final TransactionTemplate tx;

    public BotSchnittstelle(MassnahmeRepository massnahmen, HostauftragRepository auftraege,
                            BotExportregelRepository regeln, MassnahmeDienst dienst, SanierungEigenschaften eigenschaften,
                            AktuellerBenutzer aktuell, Audit audit, JsonMapper json, TransactionTemplate tx) {
        this.massnahmen = massnahmen;
        this.auftraege = auftraege;
        this.regeln = regeln;
        this.dienst = dienst;
        this.eigenschaften = eigenschaften;
        this.aktuell = aktuell;
        this.audit = audit;
        this.json = json;
        this.tx = tx;
    }

    // ------------------------------------------------------------------ Kandidaten (BOT-01 bis BOT-07)

    /** Alle erledigten Massnahmen mit der Angabe, ob und warum sie an den Bot gehen; bereite zuerst, nach Prioritaet. */
    public List<Kandidat> kandidaten(LocalDate heute) {
        Map<Aktionstyp, BotExportregel> regel = new LinkedHashMap<>();
        regeln.findAll().forEach(r -> regel.put(r.getAktionstyp(), r));
        // Hostauftraege in einer Abfrage laden: eine Abfrage je Massnahme loeste vor jeder Abfrage einen Dirty-Check
        // aller bisher geladenen Massnahmen aus; mit den migrierten Daten dauerte ein Aufruf mehrere Minuten.
        Map<Long, List<Hostauftrag>> jeMassnahme = new HashMap<>();
        for (Hostauftrag h : auftraege.findFuerMassnahmenMitStatus(MassnahmeStatus.ERLEDIGT)) {
            jeMassnahme.computeIfAbsent(h.getMassnahmeId(), x -> new ArrayList<>()).add(h);
        }
        List<Kandidat> k = new ArrayList<>();
        for (Massnahme m : massnahmen.findByStatus(MassnahmeStatus.ERLEDIGT)) {
            k.add(pruefen(m, jeMassnahme.getOrDefault(m.getId(), List.of()), regel.get(m.getAktionstyp()), heute));
        }
        k.sort(Comparator.comparing((Kandidat x) -> !x.bereit())
                .thenComparing(x -> !x.kuendigungWuerttembergische())
                .thenComparing(x -> x.massnahme().getUmsetzungZum() == null ? LocalDate.MAX
                        : x.massnahme().getUmsetzungZum())
                .thenComparing(x -> x.massnahme().getAktionstyp() != Aktionstyp.IBAP_ANKUENDIGUNG)
                .thenComparing(x -> x.massnahme().getId()));
        return k;
    }

    Kandidat pruefen(Massnahme m, List<Hostauftrag> bisher, BotExportregel regel, LocalDate heute) {
        boolean kuendigungW = false;
        boolean keinBot = false;
        boolean jaGrund = false;
        for (Bereich b : Bereich.values()) {
            Grund ja = m.jaGrund(b);
            if (ja != null) {
                jaGrund = true;
                kuendigungW |= ja.getKuendigung().durchWuerttembergische();
            }
            for (Grund g : new Grund[] {m.grund(b, false), m.grund(b, true)}) {
                keinBot |= g != null && g.isKeinBotExport();
            }
        }
        boolean keineUmsetzung = keineUmsetzung(m, bisher);
        String grund = "";
        if (m.getErledigtAm() == null || m.getErledigtAm().isBefore(eigenschaften.bot().importgrenze())) {
            grund = "Vor der Importgrenze erledigt";
        } else if (keinBot) {
            grund = "Grund ist als „kein Bot“ gekennzeichnet";
        } else if (!jaGrund && !keineUmsetzung && !m.isSammelabrechnung()) {
            grund = "Nichts im Host umzusetzen";
        } else if (bisher.stream().anyMatch(h -> h.getStatus() == Hostauftrag.Status.EXPORTIERT)) {
            grund = "Liegt beim Bot";
        } else if (bisher.stream().anyMatch(h -> h.getStatus() == Hostauftrag.Status.IMPORT_FEHLER)) {
            grund = "Letzte Umsetzung fehlgeschlagen – bitte prüfen und erneut übergeben";
        } else if (bisher.stream().anyMatch(h -> erfolgreich(h) && h.getRueckmeldungZeit() != null
                && !h.getRueckmeldungZeit().isBefore(m.getErledigtAm()))) {
            grund = "Bereits umgesetzt";
        } else if (!kuendigungW && !keineUmsetzung && regel != null && regel.isAktiv()
                && regel.getTageVorUmsetzung() != null && m.getUmsetzungZum() != null
                && m.getUmsetzungZum().isAfter(heute.plusDays(regel.getTageVorUmsetzung()))) {
            grund = "Vorlauf: frühestens ab " + SanierungsTexte.datum(m.getUmsetzungZum()
                    .minusDays(regel.getTageVorUmsetzung()));
        }
        return new Kandidat(m, grund.isEmpty(), grund.isEmpty() ? "Bereit" : grund, kuendigungW, keineUmsetzung);
    }

    /** Nach einer Host-Umsetzung neu entschieden mit Nein-Grund: der Bot muss die Umsetzung zuruecknehmen. */
    static boolean keineUmsetzung(Massnahme m, List<Hostauftrag> bisher) {
        if (m.getErledigtAm() == null) {
            return false;
        }
        boolean vorherUmgesetzt = bisher.stream().anyMatch(h -> erfolgreich(h) && h.getRueckmeldungZeit() != null
                && h.getRueckmeldungZeit().isBefore(m.getErledigtAm()));
        boolean nein = false;
        for (Bereich b : Bereich.values()) {
            nein |= m.neinGrund(b) != null;
        }
        return vorherUmgesetzt && nein;
    }

    private static boolean erfolgreich(Hostauftrag h) {
        return h.getStatus() == Hostauftrag.Status.IMPORT_OK || h.getStatus() == Hostauftrag.Status.MANUELL_ERLEDIGT;
    }

    // ------------------------------------------------------------------ Export

    /**
     * Naechsten bereiten Vorgang an den Bot geben; leer, wenn nichts bereit ist. Synchronisiert, damit zwei
     * gleichzeitige Aufrufe (Doppelklick, Bot und Oberflaeche) nicht denselben Vorgang zweimal uebergeben.
     */
    public synchronized Optional<Hostauftrag> naechster(String bot) {
        String b = bot == null || bot.isBlank() ? eigenschaften.bot().standardBot() : bot.trim().toUpperCase(Locale.ROOT);
        return tx.execute(s -> kandidaten(LocalDate.now()).stream().filter(Kandidat::bereit).findFirst()
                .map(k -> exportieren(k, b)));
    }

    /** Wie {@link #naechster}, zusaetzlich als BotExport_&lt;Bot&gt;.json in den Exportordner (bisheriger Dateiweg). */
    public synchronized Optional<Hostauftrag> naechsterAlsDatei(String bot) {
        String b = bot == null || bot.isBlank() ? eigenschaften.bot().standardBot() : bot.trim().toUpperCase(Locale.ROOT);
        Path ziel = eigenschaften.bot().exportOrdner().resolve("BotExport_" + b + ".json");
        if (Files.exists(ziel)) {
            throw new Fehler.Konflikt("Im Exportordner liegt noch die Datei " + ziel.getFileName()
                    + ". Der Bot hat den letzten Vorgang noch nicht abgeholt.");
        }
        return naechster(b).map(h -> tx.execute(s -> {
            Hostauftrag x = auftraege.findById(h.getId()).orElseThrow();
            try {
                Files.createDirectories(ziel.getParent());
                Files.writeString(ziel, BOM + x.getExportJson(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            x.setExportDatei(ziel.toAbsolutePath().toString());
            return auftraege.save(x);
        }));
    }

    private Hostauftrag exportieren(Kandidat k, String bot) {
        Massnahme m = k.massnahme();
        String guid = "{" + UUID.randomUUID().toString().toUpperCase(Locale.ROOT) + "}";
        LocalDateTime jetzt = LocalDateTime.now().withNano(0);
        String text = exportJson(m, guid, bot, jetzt, k.keineUmsetzung());
        Hostauftrag h = auftraege.save(new Hostauftrag(m.getId(), guid, bot, jetzt, text));
        dienst.bemerken(m.getId(), "An Bot " + bot + " übergeben (Vorgang " + guid + ")");
        audit.ereignis(MassnahmeDienst.OBJEKT, m.getId(), "BOT_EXPORT", guid);
        return h;
    }

    /** Exportsatz im bisherigen Format (Feldnamen und Reihenfolge wie modBotExport). */
    static String exportJson(Massnahme m, String guid, String bot, LocalDateTime zeit, boolean keineUmsetzung) {
        Rahmenvertrag rv = m.getRahmenvertrag();
        Vermittler v = rv.getVermittler();
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("VorgangsID", m.getId());
        d.put("ErstmaligErledigtInDatenbank", zeit(m.getErledigtAm()));
        d.put("ErneuteWeitergabeAnBOTInDatenbank", zeit(m.getErneuteWeitergabeBot()));
        d.put("BotErledigungTeil1", null);
        d.put("Jahr", m.getJahr());
        d.put("Aktion", m.getAktionstyp().altsystemText());
        d.put("VermittlerNr", v == null ? null : v.getVermittlerNr());
        d.put("Servicebereich", v == null ? null : v.getServicebereich());
        d.put("BearbeiterInDatenbank", m.getSachbearbeiter() == null ? null
                : m.getSachbearbeiter().getKennung().toUpperCase(Locale.ROOT));
        d.put("KundenNr", rv.getKundenNr());
        d.put("Tarifart", rv.getTarifart());
        d.put("Hauptfaelligkeit", hauptfaelligkeit(rv.getHauptfaelligkeit()));
        d.put("VSNrRahmenpolice1", rv.getRahmenpolice());
        d.put("UmsetzungZum", m.getUmsetzungZum() == null ? null : m.getUmsetzungZum().toString());
        d.put("UmstellungAufSammelabrechnung", m.isSammelabrechnung() ? "Ja" : null);
        d.put("KeineUmsetzung", keineUmsetzung ? "Ja" : null);
        d.put("Vertriebsweg", vertriebsweg(v));
        d.put("Inkassoart", v == null ? null : v.getInkassoart());
        d.put("BegruendungKeineUmsetzungBapSanierung", text(m.getSanNeinGrund()));
        d.put("MassnahmeBapSanierung", text(m.getSanGrund()));
        d.put("ZuschlagBapSanierungProzent", m.getSanZuschlag());
        d.put("MehrbeitragEuro", m.jaGrund(Bereich.SANIERUNG) != null ? m.getSanMehrbeitrag() : m.getIbapuMehrbeitrag());
        d.put("KHSB", m.getSanKhSb());
        d.put("VollkaskoSB", m.getSanVkSb());
        d.put("TeilkaskoSB", m.getSanTkSb());
        d.put("BemerkungMassnahmeBapSanierung", bemerkung(m, Bereich.SANIERUNG));
        d.put("BegruendungKeineIBAPKlausel", text(m.getIbapkNeinGrund()));
        d.put("UmsetzungIBAPKlauselStaffel", text(m.getIbapkGrund()));
        d.put("BemerkungIBAPKlausel", bemerkung(m, Bereich.IBAP_KLAUSEL));
        d.put("BegruendungKeineIBAPUmsetzung", text(m.getIbapuNeinGrund()));
        d.put("MassnahmeIBAPUmsetzung", text(m.getIbapuGrund()));
        d.put("ZuschlagsatzIBAPProzent", m.getIbapuZuschlag());
        d.put("BemerkungIBAPUmsetzung", bemerkung(m, Bereich.IBAP_UMSETZUNG));
        d.put("Gewinnbeteiligung", m.isSanGewinnbeteiligung() ? "Ja" : null);
        d.put("MitwirkerNummer", m.getMitwirkerNr());
        d.put("Versandweg", m.isVersandUeberVermittler() ? "Versand über Vermittler" : null);

        Map<String, Object> w = new LinkedHashMap<>();
        w.put("BotVorgangGuid", guid);
        w.put("BotUserId", bot);
        w.put("ExportTimeStamp", zeit(zeit));
        w.put("MassnahmeID", m.getId());
        w.put("Daten", d);
        StringBuilder sb = new StringBuilder();
        schreiben(sb, w, "");
        return sb.append("\r\n").toString();
    }

    /** Kleiner JSON-Schreiber: Zahlen ohne Exponent und ohne Nachkomma-Nullen, Einrueckung mit CRLF wie bisher. */
    @SuppressWarnings("unchecked")
    private static void schreiben(StringBuilder sb, Object o, String einzug) {
        if (o == null) {
            sb.append("null");
        } else if (o instanceof Map<?, ?> map) {
            sb.append("{\r\n");
            int i = 0;
            for (Map.Entry<String, Object> e : ((Map<String, Object>) map).entrySet()) {
                sb.append(einzug).append("  ");
                zeichenkette(sb, e.getKey());
                sb.append(": ");
                schreiben(sb, e.getValue(), einzug + "  ");
                sb.append(++i < map.size() ? ",\r\n" : "\r\n");
            }
            sb.append(einzug).append("}");
        } else if (o instanceof BigDecimal b) {
            BigDecimal s = b.stripTrailingZeros();
            sb.append((s.scale() < 0 ? s.setScale(0) : s).toPlainString());
        } else if (o instanceof Number n) {
            sb.append(n);
        } else {
            zeichenkette(sb, o.toString());
        }
    }

    private static void zeichenkette(StringBuilder sb, String s) {
        sb.append('"');
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append('"');
    }

    private static String zeit(LocalDateTime t) {
        return t == null ? null : ZEIT.format(t);
    }

    private static String text(Grund g) {
        return g == null ? null : g.getText();
    }

    private static String bemerkung(Massnahme m, Bereich b) {
        String ja = m.getBemerkung(b, false);
        String nein = m.getBemerkung(b, true);
        return ja != null && !ja.isBlank() ? ja : (nein != null && !nein.isBlank() ? nein : null);
    }

    /** „01.01“ → „01.01.“ wie im bisherigen Export. */
    static String hauptfaelligkeit(String hf) {
        if (hf == null || hf.isBlank()) {
            return null;
        }
        return hf.trim().endsWith(".") ? hf.trim() : hf.trim() + ".";
    }

    /** Vertriebsweg-Text des Hosts; ist er am Vermittler gepflegt, wird er unveraendert uebergeben. */
    static String vertriebsweg(Vermittler v) {
        if (v == null) {
            return null;
        }
        if (v.getVertriebswegBestand() != null && !v.getVertriebswegBestand().isBlank()) {
            return v.getVertriebswegBestand();
        }
        if (v.getVertriebsweg() == null) {
            return null;
        }
        return v.getVertriebsweg() == Vertriebsweg.MAKLER ? "Makler"
                : v.getVertriebsweg() == Vertriebsweg.AUSSENDIENST ? "WV Stamm-Orga" : null;
    }

    // ------------------------------------------------------------------ Rueckmeldung

    /** Rueckmeldung des Bots verarbeiten (REST oder Datei). {@code botAufrufer} = angemeldeter Bot, sonst null. */
    public Rueckmeldeergebnis rueckmeldung(String text, String quelle, String botAufrufer) {
        try {
            return tx.execute(s -> rueckmeldungVerarbeiten(text, quelle, botAufrufer));
        } catch (Fehler.Unzulaessig | Fehler.NichtGefunden e) {
            return new Rueckmeldeergebnis(quelle, false, e.getMessage(), null);
        }
    }

    private Rueckmeldeergebnis rueckmeldungVerarbeiten(String text, String quelle, String botAufrufer) {
        JsonNode n;
        try {
            n = json.readTree(text.startsWith(BOM) ? text.substring(1) : text);
        } catch (RuntimeException e) {
            throw new Fehler.Unzulaessig("Die Rückmeldung ist kein gültiges JSON: " + e.getMessage());
        }
        String guid = feld(n, "BotVorgangGuid");
        if (guid == null) {
            throw new Fehler.Unzulaessig("BotVorgangGuid fehlt.");
        }
        Hostauftrag h = auftraege.findByVorgangGuid(guid).orElseThrow(() -> new Fehler.NichtGefunden(
                "Vorgang " + guid + " ist unbekannt."));
        String bot = feld(n, "BotUserId");
        if (bot == null || !bot.equalsIgnoreCase(h.getBotUser())) {
            throw new Fehler.Unzulaessig("BotUserId „" + bot + "“ passt nicht zum Vorgang (" + h.getBotUser() + ").");
        }
        if (botAufrufer != null && !botAufrufer.equalsIgnoreCase(h.getBotUser())
                && !botAufrufer.equalsIgnoreCase(Objects.toString(bot, ""))) {
            // Technischer Zugang und Bot-Kennung duerfen abweichen; die Kennung im Satz ist massgeblich.
            audit.ereignis(MassnahmeDienst.OBJEKT, h.getMassnahmeId(), "BOT_ZUGANG", botAufrufer + " meldet für " + bot);
        }
        String mid = feld(n, "MassnahmeID");
        if (mid != null && !mid.equals(String.valueOf(h.getMassnahmeId()))) {
            throw new Fehler.Unzulaessig("MassnahmeID " + mid + " passt nicht zum Vorgang.");
        }
        if (h.getStatus() != Hostauftrag.Status.EXPORTIERT) {
            throw new Fehler.Unzulaessig("Zu Vorgang " + guid + " liegt bereits eine Rückmeldung vor.");
        }
        String botStatus = feld(n, "BotStatus");
        boolean ok = ERFOLGREICH.equalsIgnoreCase(Objects.toString(botStatus, ""));
        h.setRueckmeldungZeit(LocalDateTime.now());
        h.setRueckmeldungJson(text);
        h.setBotStatus(botStatus);
        h.setHostRueckmeldung(kuerzen(Stream.of(feld(n, "RueckmeldungHost"), feld(n, "Rueckmeldung2"),
                feld(n, "BotRueckmeldung")).filter(Objects::nonNull).distinct().reduce((a, b) -> a + " | " + b)
                .orElse(null)));
        h.setStatus(ok ? Hostauftrag.Status.IMPORT_OK : Hostauftrag.Status.IMPORT_FEHLER);
        h.setFehler(ok ? null : kuerzen(Objects.toString(feld(n, "BotRueckmeldung"), "Bot meldet " + botStatus)));
        auftraege.save(h);
        Massnahme m = dienst.laden(h.getMassnahmeId());
        if (ok) {
            dienst.status(m, MassnahmeStatus.GESCHLOSSEN, "BOT", "Im Host umgesetzt (" + quelle + ")");
        } else {
            dienst.bemerken(m.getId(), "Bot meldet Fehler: " + h.getFehler());
        }
        audit.ereignis(MassnahmeDienst.OBJEKT, m.getId(), ok ? "BOT_OK" : "BOT_FEHLER", guid);
        return new Rueckmeldeergebnis(quelle, ok, ok ? "Umsetzung bestätigt" : "Fehler: " + h.getFehler(), m.getId());
    }

    /** Liest alle Rueckmeldedateien aus dem Rueckmeldeordner und verschiebt sie in den Historienordner. */
    public List<Rueckmeldeergebnis> rueckmeldungenEinlesen() {
        Path ordner = eigenschaften.bot().rueckmeldungOrdner();
        List<Rueckmeldeergebnis> r = new ArrayList<>();
        if (!Files.isDirectory(ordner)) {
            return r;
        }
        List<Path> dateien;
        try (Stream<Path> s = Files.list(ordner)) {
            dateien = s.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json")).sorted()
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        for (Path p : dateien) {
            Rueckmeldeergebnis e;
            try {
                e = rueckmeldung(Files.readString(p, StandardCharsets.UTF_8), p.getFileName().toString(), null);
            } catch (IOException ex) {
                e = new Rueckmeldeergebnis(p.getFileName().toString(), false, ex.getMessage(), null);
            }
            r.add(e);
            if (e.ok() || e.massnahmeId() != null) {
                verschieben(p);
            }
        }
        return r;
    }

    private void verschieben(Path p) {
        try {
            Path h = eigenschaften.bot().historieOrdner();
            Files.createDirectories(h);
            Files.move(p, h.resolve(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_").format(LocalDateTime.now())
                    + p.getFileName()), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // ------------------------------------------------------------------ Eingriffe der Sachbearbeitung

    /** Host-Umsetzung von Hand bestaetigen (z. B. Bot ausgefallen, Sachbearbeitung hat selbst umgesetzt). */
    public void manuellErledigt(Long auftragId, String bemerkung) {
        tx.executeWithoutResult(s -> {
            Hostauftrag h = auftrag(auftragId);
            if (h.getStatus() != Hostauftrag.Status.EXPORTIERT && h.getStatus() != Hostauftrag.Status.IMPORT_FEHLER) {
                throw new Fehler.Unzulaessig("Der Vorgang ist bereits abgeschlossen.");
            }
            if (bemerkung == null || bemerkung.isBlank()) {
                throw new Fehler.Unzulaessig("Bitte kurz angeben, wie die Umsetzung erfolgt ist.");
            }
            h.setStatus(Hostauftrag.Status.MANUELL_ERLEDIGT);
            h.setRueckmeldungZeit(LocalDateTime.now());
            h.setErledigtVon(aktuell.kennung());
            h.setHostRueckmeldung(kuerzen(bemerkung.trim()));
            auftraege.save(h);
            Massnahme m = dienst.laden(h.getMassnahmeId());
            dienst.status(m, MassnahmeStatus.GESCHLOSSEN, "UI", "Host-Umsetzung von Hand bestätigt: " + bemerkung.trim());
        });
    }

    /** Offenen oder fehlgeschlagenen Vorgang verwerfen, damit die Massnahme erneut an den Bot gehen kann. */
    public void verwerfen(Long auftragId, String bemerkung) {
        tx.executeWithoutResult(s -> {
            Hostauftrag h = auftrag(auftragId);
            if (h.getStatus() != Hostauftrag.Status.EXPORTIERT && h.getStatus() != Hostauftrag.Status.IMPORT_FEHLER) {
                throw new Fehler.Unzulaessig("Nur offene oder fehlgeschlagene Vorgänge können erneut übergeben werden.");
            }
            h.setStatus(Hostauftrag.Status.VERWORFEN);
            h.setErledigtVon(aktuell.kennung());
            h.setFehler(kuerzen(Objects.toString(h.getFehler(), "") + (bemerkung == null ? "" : " / " + bemerkung)));
            auftraege.save(h);
            dienst.bemerken(h.getMassnahmeId(), "Bot-Vorgang verworfen, wird erneut übergeben"
                    + (bemerkung == null || bemerkung.isBlank() ? "" : ": " + bemerkung.trim()));
            audit.ereignis(MassnahmeDienst.OBJEKT, h.getMassnahmeId(), "BOT_VERWORFEN", h.getVorgangGuid());
        });
    }

    public List<Hostauftrag> auftraege() {
        return auftraege.findTop200ByOrderByIdDesc();
    }

    private Hostauftrag auftrag(Long id) {
        return auftraege.findById(id).orElseThrow(() -> new Fehler.NichtGefunden("Bot-Vorgang " + id + " unbekannt"));
    }

    private static String feld(JsonNode n, String name) {
        JsonNode f = n.get(name);
        if (f == null || f.isNull()) {
            return null;
        }
        String s = f.isValueNode() ? f.asString() : f.toString();
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String kuerzen(String s) {
        return s == null || s.length() <= 2000 ? s : s.substring(0, 2000);
    }
}

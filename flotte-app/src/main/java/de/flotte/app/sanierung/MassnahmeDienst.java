package de.flotte.app.sanierung;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.flotte.app.plattform.AktuellerBenutzer;
import de.flotte.app.plattform.Audit;
import de.flotte.app.plattform.Fehler;
import de.flotte.app.stammdaten.Rahmenvertrag;

/**
 * Fachlogik einer Massnahme: Aktion setzen (mit Standardgruenden), Werte aendern und neu rechnen, Rueckmeldung
 * erfassen und uebernehmen, Kuendigung (bisher Massenkuendigung), Erledigen mit Pflichtpruefung, Status mit Historie.
 */
@Service
public class MassnahmeDienst {

    public static final String OBJEKT = "MASSNAHME";
    private static final SecureRandom ZUFALL = new SecureRandom();

    /** Was der Sachbearbeiter bei der Kuendigung auswaehlt (bisher Kombinationsfeld der Massenkuendigung). */
    public enum Kuendigungsart {
        KEINE_RUECKMELDUNG(Grund.Kuendigung.WUERTT_KEINE_RUECKMELDUNG),
        WIDERSPRUCH(Grund.Kuendigung.WUERTT_WIDERSPRUCH),
        OHNE_ANGEBOT(Grund.Kuendigung.WUERTT_OHNE_ANGEBOT),
        DURCH_KUNDE(Grund.Kuendigung.KUNDE);

        final Grund.Kuendigung art;

        Kuendigungsart(Grund.Kuendigung art) {
            this.art = art;
        }
    }

    private final MassnahmeRepository repo;
    private final AktionsrundeRepository runden;
    private final GrundRepository gruende;
    private final HistorieRepository historie;
    private final BemerkungRepository bemerkungen;
    private final HostauftragRepository hostauftraege;
    private final AktuellerBenutzer aktuell;
    private final Audit audit;

    public MassnahmeDienst(MassnahmeRepository repo, AktionsrundeRepository runden, GrundRepository gruende,
                           HistorieRepository historie, BemerkungRepository bemerkungen,
                           HostauftragRepository hostauftraege, AktuellerBenutzer aktuell, Audit audit) {
        this.repo = repo;
        this.runden = runden;
        this.gruende = gruende;
        this.historie = historie;
        this.bemerkungen = bemerkungen;
        this.hostauftraege = hostauftraege;
        this.aktuell = aktuell;
        this.audit = audit;
    }

    public Massnahme laden(Long id) {
        return repo.findById(id).orElseThrow(() -> new Fehler.NichtGefunden("Maßnahme " + id + " nicht vorhanden"));
    }

    public Aktionsrunde runde(int jahr) {
        return runden.findByJahr(jahr).orElseThrow(() -> new Fehler.NichtGefunden(
                "Für " + jahr + " ist keine Aktionsrunde angelegt."));
    }

    public List<Grund> gruende(int jahr, Aktionstyp a) {
        return gruende.findByJahrAndAktionstyp(jahr, a).stream().filter(Grund::isAktiv)
                .sorted(Comparator.comparing(Grund::getBereich).thenComparing(Grund::isNein)
                        .thenComparingInt(Grund::getSortierung))
                .toList();
    }

    public Grund grund(Long id, Massnahme m, Bereich b, boolean nein) {
        if (id == null) {
            return null;
        }
        Grund g = gruende.findById(id).orElseThrow(() -> new Fehler.Unzulaessig("Grund " + id + " unbekannt"));
        if (g.getJahr() != m.getJahr() || g.getAktionstyp() != m.getAktionstyp() || g.getBereich() != b
                || g.isNein() != nein) {
            throw new Fehler.Unzulaessig("Der Grund „" + g.getText() + "“ passt nicht zu Jahr, Aktion und Bereich.");
        }
        return g;
    }

    // ------------------------------------------------------------------ Anlage und Aktion

    /** Neue Massnahme fuer Rahmenvertrag und Jahr mit Standardgruenden der Aktion. */
    public Massnahme anlegen(int jahr, Rahmenvertrag rv, Aktionstyp a, String quelle) {
        Aktionsrunde runde = runde(jahr);
        Massnahme m = new Massnahme(jahr, rv, a, aktuell.kennung());
        standardSetzen(m, runde);
        m.setSachbearbeiter(aktuellerBenutzerOderNull());
        m.setMitwirkerNr(rv.getVermittler() == null ? null : rv.getVermittler().getVermittlerNr());
        m = repo.save(m);
        historie.save(new Historie(m.getId(), m.getStatus(), aktuell.kennung(), quelle, "angelegt als " + a.bezeichnung()));
        audit.ereignis(OBJEKT, m.getId(), "ANGELEGT", rv.getRahmenpolice() + " · " + a.bezeichnung());
        return m;
    }

    /** Aktion wechseln (z. B. „keine Aktion“ → Zielaktion beim AKK-Import); Gruende auf den Standard der Aktion. */
    public void aktionSetzen(Massnahme m, Aktionstyp a) {
        if (m.getAktionstyp() == a) {
            return;
        }
        String alt = m.getAktionstyp().bezeichnung();
        m.setAktionstyp(a);
        standardSetzen(m, runde(m.getJahr()));
        audit.ereignis(OBJEKT, m.getId(), "AKTION", alt + " → " + a.bezeichnung());
    }

    /** Standardgruende je Bereich (bisher tbl_AktionswechselMapping) und Umsetzungstermin aus der Hauptfaelligkeit. */
    void standardSetzen(Massnahme m, Aktionsrunde runde) {
        List<Grund> katalog = gruende(m.getJahr(), m.getAktionstyp());
        for (Bereich b : Bereich.values()) {
            for (boolean nein : new boolean[] {false, true}) {
                m.setGrund(b, nein, katalog.stream().filter(g -> g.getBereich() == b && g.isNein() == nein
                        && g.isStandard()).findFirst().orElse(null));
            }
        }
        if (m.getUmsetzungZum() == null) {
            m.setUmsetzungZum(runde.hauptfaelligkeit(m.getRahmenvertrag().getHauptfaelligkeit()));
        }
        Ergebnisrechner.rechnen(m, runde);
    }

    // ------------------------------------------------------------------ Status

    public void status(Massnahme m, MassnahmeStatus neu, String quelle, String bemerkung) {
        if (m.getStatus() == neu) {
            return;
        }
        MassnahmeStatus alt = m.getStatus();
        m.setStatus(neu);
        if (neu == MassnahmeStatus.WEITERGABE_VERTRIEB && m.getWeitergabeVertriebAm() == null) {
            m.setWeitergabeVertriebAm(LocalDateTime.now());
        }
        m.geaendert(aktuell.kennung());
        historie.save(new Historie(m.getId(), neu, aktuell.kennung(), quelle, bemerkung));
        audit.ereignis(OBJEKT, m.getId(), "STATUS", alt.bezeichnung() + " → " + neu.bezeichnung());
    }

    public void bemerken(Long massnahmeId, String text) {
        if (text != null && !text.isBlank()) {
            bemerkungen.save(new Bemerkung(massnahmeId, text.trim(), aktuell.kennung()));
        }
    }

    /** Persoenlicher Link fuer die Rueckmeldung des Vermittlers (wird beim Mailversand erzeugt). */
    public String token(Massnahme m) {
        if (m.getRueckmeldeToken() == null) {
            byte[] b = new byte[24];
            ZUFALL.nextBytes(b);
            m.setRueckmeldeToken(HexFormat.of().formatHex(b));
        }
        return m.getRueckmeldeToken();
    }

    // ------------------------------------------------------------------ Rueckmeldung

    /** Antwort des Vermittlers erfassen (durch Sachbearbeitung oder ueber den Link durch den Vermittler selbst). */
    @Transactional
    public Massnahme rueckmeldungErfassen(Massnahme m, Rueckmeldung r, Integer variante, String text,
                                          Massnahme.Quelle quelle) {
        if (!m.getStatus().bearbeitbar()) {
            throw new Fehler.Unzulaessig("Die Maßnahme ist bereits entschieden; eine Rückmeldung ist nicht mehr möglich.");
        }
        if (r == null) {
            throw new Fehler.Unzulaessig("Bitte eine Antwort auswählen.");
        }
        if (r == Rueckmeldung.ALTERNATIVE && (variante == null || m.variante(variante) == null)) {
            throw new Fehler.Unzulaessig("Bitte die gewählte Alternative angeben.");
        }
        m.setRueckmeldung(r);
        m.setRueckmeldungVariante(r == Rueckmeldung.ALTERNATIVE ? variante : null);
        m.setRueckmeldungText(text == null || text.isBlank() ? null : text.trim());
        m.setRueckmeldungAm(LocalDateTime.now());
        m.setRueckmeldungQuelle(quelle);
        m.setRueckmeldungUebernommen(false);
        String wer = quelle == Massnahme.Quelle.VERMITTLER ? "VERMITTLER" : aktuell.kennung();
        m.geaendert(wer);
        bemerkungen.save(new Bemerkung(m.getId(), "Rückmeldung: " + r.bezeichnung()
                + (variante != null && r == Rueckmeldung.ALTERNATIVE ? " " + variante : "")
                + (m.getRueckmeldungText() == null ? "" : " – " + m.getRueckmeldungText()), wer));
        historie.save(new Historie(m.getId(), m.getStatus(), wer, quelle == Massnahme.Quelle.VERMITTLER
                ? "VERMITTLER" : "UI", "Rückmeldung: " + r.bezeichnung()));
        if (quelle != Massnahme.Quelle.VERMITTLER) {
            audit.ereignis(OBJEKT, m.getId(), "RUECKMELDUNG", r.name());
        }
        return m;
    }

    /**
     * Rueckmeldung in die Massnahme uebernehmen und entscheiden: Zustimmung → Hauptvorschlag, Alternative → Werte der
     * Alternative, Ablehnung → Kuendigung (Kunde widerspricht), Kuendigung durch den Kunden. Danach erledigt.
     */
    @Transactional
    public Massnahme rueckmeldungUebernehmen(Massnahme m) {
        Rueckmeldung r = m.getRueckmeldung();
        if (r == null || !r.entscheidend()) {
            throw new Fehler.Unzulaessig("Es liegt keine Rückmeldung vor, die eine Entscheidung erlaubt.");
        }
        switch (r) {
            case ZUSTIMMUNG -> { }
            case ALTERNATIVE -> alternativeUebernehmen(m, m.variante(m.getRueckmeldungVariante()));
            case ABLEHNUNG -> kuendigungSetzen(m, Kuendigungsart.WIDERSPRUCH);
            case KUENDIGUNG_KUNDE -> kuendigungSetzen(m, Kuendigungsart.DURCH_KUNDE);
            default -> throw new IllegalStateException();
        }
        m.setRueckmeldungUebernommen(true);
        erledigen(m, "UI", "Rückmeldung übernommen: " + r.bezeichnung());
        return m;
    }

    private void alternativeUebernehmen(Massnahme m, Variante v) {
        if (v == null) {
            throw new Fehler.Unzulaessig("Die gewählte Alternative gibt es nicht (mehr).");
        }
        bemerken(m.getId(), "Alternative " + v.getNummer() + " gewählt. Vorher im Hauptvorschlag: " + kurztext(m));
        m.setSanZuschlag(m.getAktionstyp().sanierung() ? v.getZuschlag() : m.getSanZuschlag());
        if (!m.getAktionstyp().sanierung()) {
            m.setIbapuZuschlag(v.getZuschlag());
        }
        m.setSanKhSb(v.getKhSb());
        m.setSanVkSb(v.getVkSb());
        m.setSanTkSb(v.getTkSb());
        m.setSanErsparnisKhSb(v.getErsparnisKhSb());
        m.setSanErsparnisKaskoSb(v.getErsparnisKaskoSb());
        m.setSanSchadenrueckkauf(v.getSchadenrueckkauf());
        m.setSanGewinnbeteiligung(v.isGewinnbeteiligung());
        Ergebnisrechner.rechnen(m, runde(m.getJahr()));
    }

    // ------------------------------------------------------------------ Kuendigung (SAN-06, SAN-15)

    /**
     * Setzt die Massnahme auf Kuendigung wie die bisherige Massenkuendigung: Kuendigungsgrund in allen fachlich aktiven
     * Bereichen, „keine Relevanz“ in den anderen, Nein-Gruende der aktiven Bereiche leer, alle Werte und Alternativen
     * leer (Originalwerte als Bemerkung), Ergebnis = Stornoergebnis. Erledigt wird separat.
     */
    public void kuendigungSetzen(Massnahme m, Kuendigungsart art) {
        List<Grund> katalog = gruende(m.getJahr(), m.getAktionstyp());
        Map<Bereich, Grund> wahl = new LinkedHashMap<>();
        for (Bereich b : Bereich.values()) {
            if (!m.getAktionstyp().aktiv(b)) {
                continue;
            }
            Grund g = katalog.stream().filter(x -> x.getBereich() == b && !x.isNein() && x.getKuendigung() == art.art)
                    .findFirst().orElseThrow(() -> new Fehler.Unzulaessig("Im Gründe-Katalog " + m.getJahr()
                            + " fehlt für „" + m.getAktionstyp().bezeichnung() + "“ / " + b.bezeichnung()
                            + " ein Kündigungsgrund dieser Art."));
            wahl.put(b, g);
        }
        if (wahl.isEmpty()) {
            throw new Fehler.Unzulaessig("Für „" + m.getAktionstyp().bezeichnung() + "“ ist keine Kündigung vorgesehen.");
        }
        bemerken(m.getId(), "Kündigung (" + wahl.values().iterator().next().getText() + "). Ursprüngliche Werte: "
                + kurztext(m));
        for (Bereich b : Bereich.values()) {
            Grund ja = wahl.get(b);
            if (ja != null) {
                m.setGrund(b, false, ja);
                m.setGrund(b, true, null);
            } else {
                m.setGrund(b, false, null);
                m.setGrund(b, true, katalog.stream().filter(x -> x.getBereich() == b && x.isNein()
                        && x.isFachlichLeer()).findFirst().orElse(null));
            }
            m.setBemerkung(b, false, null);
            m.setBemerkung(b, true, null);
        }
        m.setSanZuschlag(null);
        m.setSanSchadenrueckkauf(null);
        m.setSanErsparnisKhSb(null);
        m.setSanErsparnisKaskoSb(null);
        m.setSanKhSb(null);
        m.setSanVkSb(null);
        m.setSanTkSb(null);
        m.setSanGewinnbeteiligung(false);
        m.setIbapuZuschlag(null);
        m.variantenLeeren();
        Ergebnisrechner.rechnen(m, runde(m.getJahr()));
    }

    // ------------------------------------------------------------------ Erledigen

    /** Pflichtpruefung, dann Status „Erledigt“ mit Zeitstempel; nach einer Host-Umsetzung erneute Weitergabe (BOT-13). */
    public void erledigen(Massnahme m, String quelle, String bemerkung) {
        Ergebnisrechner.rechnen(m, runde(m.getJahr()));
        List<String> fehlt = Pflichtpruefung.fehlendFuerErledigt(m);
        if (!fehlt.isEmpty()) {
            throw new Fehler.Unzulaessig("Die Maßnahme kann noch nicht erledigt werden.", fehlt);
        }
        if (offenerHostauftrag(m.getId())) {
            throw new Fehler.Unzulaessig("Die Maßnahme liegt gerade beim Bot. Bitte die Rückmeldung abwarten.");
        }
        LocalDateTime jetzt = LocalDateTime.now();
        boolean schonBeimHost = !hostauftraege.findByMassnahmeIdOrderByIdAsc(m.getId()).isEmpty();
        m.setErledigtAm(jetzt);
        m.setErneuteWeitergabeBot(schonBeimHost ? jetzt : null);
        status(m, MassnahmeStatus.ERLEDIGT, quelle, bemerkung);
    }

    /** Erledigte Massnahme wieder oeffnen, z. B. fuer eine Korrektur. */
    public void wiederOeffnen(Massnahme m, String grund) {
        if (m.getStatus() != MassnahmeStatus.ERLEDIGT && m.getStatus() != MassnahmeStatus.GESCHLOSSEN) {
            throw new Fehler.Unzulaessig("Die Maßnahme ist nicht erledigt.");
        }
        if (grund == null || grund.isBlank()) {
            throw new Fehler.Unzulaessig("Bitte angeben, warum die Maßnahme wieder geöffnet wird.");
        }
        if (offenerHostauftrag(m.getId())) {
            throw new Fehler.Unzulaessig("Die Maßnahme liegt gerade beim Bot. Bitte die Rückmeldung abwarten.");
        }
        status(m, MassnahmeStatus.IN_BEARBEITUNG, "UI", grund);
    }

    public boolean offenerHostauftrag(Long massnahmeId) {
        return hostauftraege.findByMassnahmeIdOrderByIdAsc(massnahmeId).stream()
                .anyMatch(h -> h.getStatus() == Hostauftrag.Status.EXPORTIERT);
    }

    /** Fachliche Werte in Kurzform fuer Bemerkungen (bisher Originalwert-Protokoll der Massenkuendigung). */
    static String kurztext(Massnahme m) {
        List<String> t = new ArrayList<>();
        for (Bereich b : Bereich.values()) {
            Grund ja = m.grund(b, false);
            Grund nein = m.grund(b, true);
            if (ja != null) {
                t.add(b.bezeichnung() + ": " + ja.getText());
            }
            if (nein != null && !nein.isFachlichLeer()) {
                t.add(b.bezeichnung() + " (nein): " + nein.getText());
            }
        }
        wert(t, "Zuschlag %", m.getSanZuschlag());
        wert(t, "iBAP-Zuschlag %", m.getIbapuZuschlag());
        wert(t, "SB KH", m.getSanKhSb());
        wert(t, "SB VK", m.getSanVkSb());
        wert(t, "SB TK", m.getSanTkSb());
        wert(t, "Schadenrückkauf", m.getSanSchadenrueckkauf());
        wert(t, "Gesamtergebnis", m.getGesamtergebnis());
        for (Variante v : m.getVarianten()) {
            t.add("Alternative " + v.getNummer() + ": Zuschlag " + text(v.getZuschlag()) + " %, SB KH/VK/TK "
                    + text(v.getKhSb()) + "/" + text(v.getVkSb()) + "/" + text(v.getTkSb()));
        }
        return t.isEmpty() ? "keine" : String.join("; ", t);
    }

    private static void wert(List<String> t, String name, BigDecimal w) {
        if (w != null) {
            t.add(name + " " + text(w));
        }
    }

    private static String text(BigDecimal b) {
        return b == null ? "–" : b.stripTrailingZeros().toPlainString().replace('.', ',');
    }

    private de.flotte.app.plattform.Benutzer aktuellerBenutzerOderNull() {
        try {
            return aktuell.benutzer();
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Frist im Mailtext: heute + Tage, frühestens morgen. */
    static LocalDate frist(int tage) {
        return LocalDate.now().plusDays(Math.max(1, tage));
    }

    static boolean gleich(Object a, Object b) {
        return Objects.equals(a, b);
    }
}

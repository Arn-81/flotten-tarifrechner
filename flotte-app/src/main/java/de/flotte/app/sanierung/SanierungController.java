package de.flotte.app.sanierung;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import de.flotte.app.kommunikation.NachrichtRepository;
import de.flotte.app.plattform.Audit;
import de.flotte.app.plattform.BenutzerRepository;
import de.flotte.app.plattform.Fehler;
import de.flotte.app.stammdaten.Rahmenvertrag;
import de.flotte.app.stammdaten.Vermittler;

/** Oberflaeche des Moduls Sanierung und Beitragsanpassung. Alles nur mit der Rolle SANIERUNG. */
@RestController
@RequestMapping("/api/sanierung")
@PreAuthorize("hasAuthority('SANIERUNG')")
public class SanierungController {

    private final MassnahmeRepository massnahmen;
    private final MassnahmeDienst dienst;
    private final AktionsrundeRepository runden;
    private final GrundRepository gruende;
    private final BotExportregelRepository regeln;
    private final HistorieRepository historie;
    private final BemerkungRepository bemerkungen;
    private final MassnahmeMailRepository mails;
    private final HostauftragRepository hostauftraege;
    private final NachrichtRepository nachrichten;
    private final BenutzerRepository benutzer;
    private final SanierungsVersand versand;
    private final Fristen fristen;
    private final AkkImport akk;
    private final BotSchnittstelle bot;
    private final Audit audit;
    private final de.flotte.app.plattform.AktuellerBenutzer aktuell;

    public SanierungController(MassnahmeRepository massnahmen, MassnahmeDienst dienst, AktionsrundeRepository runden,
                               GrundRepository gruende, BotExportregelRepository regeln, HistorieRepository historie,
                               BemerkungRepository bemerkungen, MassnahmeMailRepository mails,
                               HostauftragRepository hostauftraege, NachrichtRepository nachrichten,
                               BenutzerRepository benutzer, SanierungsVersand versand, Fristen fristen, AkkImport akk,
                               BotSchnittstelle bot, Audit audit,
                               de.flotte.app.plattform.AktuellerBenutzer aktuell) {
        this.aktuell = aktuell;
        this.massnahmen = massnahmen;
        this.dienst = dienst;
        this.runden = runden;
        this.gruende = gruende;
        this.regeln = regeln;
        this.historie = historie;
        this.bemerkungen = bemerkungen;
        this.mails = mails;
        this.hostauftraege = hostauftraege;
        this.nachrichten = nachrichten;
        this.benutzer = benutzer;
        this.versand = versand;
        this.fristen = fristen;
        this.akk = akk;
        this.bot = bot;
        this.audit = audit;
    }

    // ------------------------------------------------------------------ Uebersicht

    public record Auswahl(String wert, String text) {
    }

    public record Schritt(String schluessel, String titel, String text, int anzahl, String ziel, boolean faellig) {
    }

    public record Uebersicht(int jahr, List<Integer> jahre, String mailmodus, int gesamt,
                             Map<String, Integer> jeStatus, Map<String, Integer> jeAktion, List<Schritt> schritte) {
    }

    @GetMapping("/uebersicht")
    @Transactional(readOnly = true)
    public Uebersicht uebersicht(@RequestParam(required = false) Integer jahr) {
        int j = jahr(jahr);
        List<Massnahme> alle = massnahmen.findByJahrOrderByIdAsc(j);
        Map<Long, List<MassnahmeMail>> versandt = mails.findByMassnahmeIdIn(alle.stream().map(Massnahme::getId).toList())
                .stream().collect(Collectors.groupingBy(MassnahmeMail::getMassnahmeId));
        Map<String, Integer> jeStatus = new LinkedHashMap<>();
        for (MassnahmeStatus s : MassnahmeStatus.values()) {
            jeStatus.put(s.bezeichnung(), (int) alle.stream().filter(m -> m.getStatus() == s).count());
        }
        Map<String, Integer> jeAktion = new LinkedHashMap<>();
        for (Aktionstyp a : Aktionstyp.values()) {
            int n = (int) alle.stream().filter(m -> m.getAktionstyp() == a).count();
            if (n > 0) {
                jeAktion.put(a.bezeichnung(), n);
            }
        }
        int erstinfo = zaehlen(alle, versandt, MassnahmeMail.Art.ERSTINFORMATION);
        int aktionsmail = zaehlen(alle, versandt, MassnahmeMail.Art.AKTIONSMAIL);
        List<Fristen.Fall> f = fristen.uebersicht(j, LocalDate.now());
        int uebernehmen = (int) alle.stream().filter(m -> m.getStatus().bearbeitbar() && m.getRueckmeldung() != null
                && m.getRueckmeldung().entscheidend() && !m.isRueckmeldungUebernommen()).count();
        int erinnerung = (int) f.stream().filter(x -> x.lage() == Fristen.Lage.ERINNERUNG_FAELLIG).count();
        int folge = (int) f.stream().filter(x -> x.lage() == Fristen.Lage.FOLGE_FAELLIG).count();
        List<BotSchnittstelle.Kandidat> k = bot.kandidaten(LocalDate.now());
        int botBereit = (int) k.stream().filter(BotSchnittstelle.Kandidat::bereit).count();
        List<Hostauftrag> auftraege = hostauftraege.findTop200ByOrderByIdDesc();
        int botOffen = (int) auftraege.stream().filter(h -> h.getStatus() == Hostauftrag.Status.EXPORTIERT).count();
        int botFehler = (int) auftraege.stream().filter(h -> h.getStatus() == Hostauftrag.Status.IMPORT_FEHLER).count();
        int inArbeit = (int) alle.stream().filter(m -> m.getStatus() == MassnahmeStatus.OFFEN
                || m.getStatus() == MassnahmeStatus.IN_BEARBEITUNG).filter(m -> m.getAktionstyp().folge()
                != Aktionstyp.Folge.KEINE).count();

        List<Schritt> s = new ArrayList<>();
        s.add(new Schritt("import", "1. AKK-Excel einlesen", alle.isEmpty() ? "Noch keine Maßnahmen für " + j
                + ". Starte mit der Excel aus der AKK." : alle.size() + " Maßnahmen im Jahr " + j + ".", 0,
                "import", alle.isEmpty()));
        s.add(new Schritt("erstinformation", "2. Vermittler informieren",
                "Erstinformation mit Gesamtübersicht je Vermittler", erstinfo, "mails/ERSTINFORMATION", erstinfo > 0));
        s.add(new Schritt("aktionsmail", "3. Nachträge an Vermittler schicken",
                "Aktionsmail mit Angebot und Nachtrag (Sanierung, Umstellung iBAP)", aktionsmail, "mails/AKTIONSMAIL",
                aktionsmail > 0));
        s.add(new Schritt("rueckmeldung", "4. Antworten übernehmen", "Antworten der Vermittler, die noch übernommen "
                + "werden müssen", uebernehmen, "liste/antwort", uebernehmen > 0));
        s.add(new Schritt("fristen", "5. Fristen", erinnerung + " Erinnerungen fällig, " + folge
                + " Fälle nach Fristablauf", erinnerung + folge, "fristen", erinnerung + folge > 0));
        s.add(new Schritt("pruefen", "6. Entscheiden und erledigen", "Maßnahmen, die noch offen oder in Bearbeitung "
                + "sind", inArbeit, "liste/offen", false));
        s.add(new Schritt("host", "7. An den Host übergeben", botBereit + " bereit für Bot Sandra, " + botOffen
                + " beim Bot, " + botFehler + " mit Fehler", botBereit + botFehler, "host", botBereit + botFehler > 0));
        List<Integer> jahre = runden.findAll().stream().map(Aktionsrunde::getJahr).sorted(Comparator.reverseOrder())
                .toList();
        return new Uebersicht(j, jahre, versand.modus().name(), alle.size(), jeStatus, jeAktion, s);
    }

    private int zaehlen(List<Massnahme> alle, Map<Long, List<MassnahmeMail>> versandt, MassnahmeMail.Art art) {
        return (int) alle.stream().filter(m -> versand.hindernis(m, art,
                versandt.getOrDefault(m.getId(), List.of())).isEmpty()).count();
    }

    // ------------------------------------------------------------------ Liste

    public record Zeile(Long id, String rahmenpolice, String kunde, String vermittler, String aktion, String status,
                        String phase, LocalDate umsetzungZum, String rueckmeldung, LocalDate frist,
                        BigDecimal gesamtergebnis, boolean kuendigung, String sachbearbeiter) {
        static Zeile von(Massnahme m) {
            Rahmenvertrag rv = m.getRahmenvertrag();
            Vermittler v = rv.getVermittler();
            return new Zeile(m.getId(), rv.getRahmenpolice(), rv.getKundeName(),
                    v == null ? null : v.getVermittlerNr() + " " + v.getName(), m.getAktionstyp().bezeichnung(),
                    m.getStatus().bezeichnung(), m.getStatus().phase(), m.getUmsetzungZum(),
                    m.getRueckmeldung() == null ? null : m.getRueckmeldung().bezeichnung()
                            + (m.isRueckmeldungUebernommen() ? " (übernommen)" : ""),
                    m.getErinnerungDatum() != null ? m.getErinnerungDatum() : m.getRueckmeldeDatum(),
                    m.getGesamtergebnis(), m.isKuendigung(),
                    m.getSachbearbeiter() == null ? null : m.getSachbearbeiter().getName());
        }
    }

    @GetMapping("/massnahmen")
    @Transactional(readOnly = true)
    public List<Zeile> liste(@RequestParam(required = false) Integer jahr,
                             @RequestParam(required = false) String filter,
                             @RequestParam(required = false) String suche) {
        String s = suche == null ? "" : suche.trim().toLowerCase(Locale.ROOT);
        Predicate<Massnahme> f = switch (filter == null ? "" : filter) {
            case "offen" -> m -> m.getStatus() == MassnahmeStatus.OFFEN || m.getStatus() == MassnahmeStatus.IN_BEARBEITUNG;
            case "vermittler" -> m -> m.getStatus() == MassnahmeStatus.WEITERGABE_VERTRIEB;
            case "antwort" -> m -> m.getStatus().bearbeitbar() && m.getRueckmeldung() != null
                    && !m.isRueckmeldungUebernommen();
            case "erledigt" -> m -> m.getStatus() == MassnahmeStatus.ERLEDIGT || m.getStatus() == MassnahmeStatus.GESCHLOSSEN;
            case "kuendigung" -> Massnahme::isKuendigung;
            default -> m -> true;
        };
        return massnahmen.findByJahrOrderByIdAsc(jahr(jahr)).stream().filter(f)
                .filter(m -> s.isEmpty() || m.getRahmenvertrag().getRahmenpolice().toLowerCase(Locale.ROOT).contains(s)
                        || Objects.toString(m.getRahmenvertrag().getKundeName(), "").toLowerCase(Locale.ROOT).contains(s)
                        || (m.getRahmenvertrag().getVermittler() != null && (m.getRahmenvertrag().getVermittler()
                        .getVermittlerNr().contains(s) || m.getRahmenvertrag().getVermittler().getName()
                        .toLowerCase(Locale.ROOT).contains(s))))
                .map(Zeile::von).toList();
    }

    // ------------------------------------------------------------------ Detail

    public record GrundSicht(Long id, String text, boolean standard, boolean kuendigung) {
    }

    public record BereichSicht(String bereich, String titel, boolean aktiv, Long jaGrundId, Long neinGrundId,
                               String bemerkung, String neinBemerkung, List<GrundSicht> ja, List<GrundSicht> nein) {
    }

    public record VarianteDaten(Integer nummer, BigDecimal zuschlag, BigDecimal khSb, BigDecimal vkSb, BigDecimal tkSb,
                                BigDecimal ersparnisKhSb, BigDecimal ersparnisKaskoSb, BigDecimal schadenrueckkauf,
                                Boolean gewinnbeteiligung, BigDecimal mehrbeitrag, BigDecimal ergebnis) {
    }

    public record Werte(LocalDate umsetzungZum, Boolean sammelabrechnung, Boolean versandUeberVermittler,
                        String signatur, Long sachbearbeiterId, BigDecimal sanZuschlag, BigDecimal sanKhSb,
                        BigDecimal sanVkSb, BigDecimal sanTkSb, BigDecimal sanErsparnisKhSb,
                        BigDecimal sanErsparnisKaskoSb, BigDecimal sanSchadenrueckkauf, Boolean sanGewinnbeteiligung,
                        BigDecimal ibapuZuschlag, BigDecimal rentaJbbEinjahr, BigDecimal rentaVbEinjahr,
                        BigDecimal rentaVbMehrjahre, BigDecimal rentaSqEinjahr, BigDecimal rentaSqMehrjahre,
                        String rentaSqMehrjahreJahre, BigDecimal rentaAufwandEinjahr, BigDecimal rentaAufwandMehrjahre,
                        BigDecimal rentaErgebnisStorno, LocalDate rueckmeldeDatum, Map<String, Long> jaGrund,
                        Map<String, Long> neinGrund, Map<String, String> bemerkung, Map<String, String> neinBemerkung,
                        List<VarianteDaten> varianten, Long version) {
    }

    public record Eintrag(LocalDateTime zeitpunkt, String benutzer, String text) {
    }

    public record MailSicht(Long nachrichtId, String art, LocalDateTime versandtAm, LocalDate frist, String betreff,
                            String ablage) {
    }

    public record AuftragSicht(Long id, String guid, String bot, String status, LocalDateTime exportZeit,
                               LocalDateTime rueckmeldungZeit, String hostRueckmeldung, String fehler, String datei) {
        static AuftragSicht von(Hostauftrag h) {
            return new AuftragSicht(h.getId(), h.getVorgangGuid(), h.getBotUser(), switch (h.getStatus()) {
                case EXPORTIERT -> "Beim Bot";
                case IMPORT_OK -> "Im Host umgesetzt";
                case IMPORT_FEHLER -> "Fehler";
                case MANUELL_ERLEDIGT -> "Von Hand bestätigt";
                case VERWORFEN -> "Verworfen";
            }, h.getExportZeit(), h.getRueckmeldungZeit(), h.getHostRueckmeldung(), h.getFehler(), h.getExportDatei());
        }
    }

    public record Detail(Zeile kopf, String aktionCode, int jahr, String statusCode, boolean bearbeitbar,
                         String folge, boolean zustimmungNoetig, Werte werte, List<BereichSicht> bereiche,
                         BigDecimal sanMehrbeitrag, BigDecimal sanErgebnis, BigDecimal ibapuMehrbeitrag,
                         BigDecimal gesamtergebnis, BigDecimal erforderlicherZuschlag, String rueckmeldungCode,
                         Integer rueckmeldungVariante, String rueckmeldungText, LocalDateTime rueckmeldungAm,
                         String rueckmeldungQuelle, boolean rueckmeldungUebernommen, String rueckmeldeLink,
                         List<String> fehltFuerErledigt, List<Eintrag> historie, List<Eintrag> bemerkungen,
                         List<MailSicht> mails, List<AuftragSicht> hostauftraege, String hauptaktion,
                         List<Auswahl> sachbearbeiter, String vermittlerMail, String hauptfaelligkeit) {
    }

    @GetMapping("/massnahmen/{id}")
    @Transactional(readOnly = true)
    public Detail detail(@PathVariable Long id) {
        return detail(dienst.laden(id));
    }

    private Detail detail(Massnahme m) {
        Aktionsrunde r = dienst.runde(m.getJahr());
        List<Grund> katalog = dienst.gruende(m.getJahr(), m.getAktionstyp());
        List<BereichSicht> bereiche = new ArrayList<>();
        for (Bereich b : Bereich.values()) {
            Grund ja = m.grund(b, false);
            Grund nein = m.grund(b, true);
            bereiche.add(new BereichSicht(b.name(), b.bezeichnung(), m.getAktionstyp().aktiv(b),
                    ja == null ? null : ja.getId(), nein == null ? null : nein.getId(), m.getBemerkung(b, false),
                    m.getBemerkung(b, true), sicht(katalog, b, false), sicht(katalog, b, true)));
        }
        List<Eintrag> h = historie.findByMassnahmeIdOrderByIdAsc(m.getId()).stream()
                .map(x -> new Eintrag(x.getZeitpunkt(), x.getBenutzer(), x.getStatus().bezeichnung()
                        + (x.getBemerkung() == null ? "" : " – " + x.getBemerkung()))).toList();
        List<Eintrag> b = bemerkungen.findByMassnahmeIdOrderByIdDesc(m.getId()).stream()
                .map(x -> new Eintrag(x.getZeitpunkt(), x.getBenutzer(), x.getText())).toList();
        List<MailSicht> ms = mails.findByMassnahmeIdOrderByIdAsc(m.getId()).stream().map(x -> {
            var n = x.getNachrichtId() == null ? null : nachrichten.findById(x.getNachrichtId()).orElse(null);
            return new MailSicht(x.getNachrichtId(), switch (x.getArt()) {
                case ERSTINFORMATION -> "Erstinformation";
                case AKTIONSMAIL -> "Aktionsmail";
                case ERINNERUNG -> "Erinnerung";
            }, x.getVersandtAm(), x.getFrist(), n == null ? null : n.getBetreff(), n == null ? null : n.getAblage());
        }).toList();
        List<Hostauftrag> auftraege = hostauftraege.findByMassnahmeIdOrderByIdAsc(m.getId());
        List<Auswahl> sb = benutzer.findAll().stream().filter(x -> x.isAktiv()
                        && x.getRollen().contains(de.flotte.app.plattform.AppRolle.SANIERUNG))
                .map(x -> new Auswahl(String.valueOf(x.getId()), x.getName())).toList();
        Vermittler v = m.getRahmenvertrag().getVermittler();
        return new Detail(Zeile.von(m), m.getAktionstyp().name(), m.getJahr(), m.getStatus().name(),
                m.getStatus().bearbeitbar(), Fristen.folgeText(m), m.getAktionstyp().zustimmungNoetig(), werte(m),
                bereiche, m.getSanMehrbeitrag(), m.getSanErgebnis(), m.getIbapuMehrbeitrag(), m.getGesamtergebnis(),
                Ergebnisrechner.erforderlicherZuschlag(m, r),
                m.getRueckmeldung() == null ? null : m.getRueckmeldung().name(), m.getRueckmeldungVariante(),
                m.getRueckmeldungText(), m.getRueckmeldungAm(),
                m.getRueckmeldungQuelle() == null ? null : m.getRueckmeldungQuelle() == Massnahme.Quelle.VERMITTLER
                        ? "Vermittler über Link" : "Sachbearbeitung",
                m.isRueckmeldungUebernommen(),
                m.getRueckmeldeToken() == null ? null : "#/rueckmeldung/" + m.getRueckmeldeToken(),
                m.getStatus().bearbeitbar() ? Pflichtpruefung.fehlendFuerErledigt(m) : List.of(), h, b, ms,
                auftraege.stream().map(AuftragSicht::von).toList(), hauptaktion(m, ms), sb,
                v == null ? null : v.getEmail(), m.getRahmenvertrag().getHauptfaelligkeit());
    }

    /** Die eine naechste Aktion, die die Oberflaeche hervorhebt. */
    private static String hauptaktion(Massnahme m, List<MailSicht> ms) {
        if (!m.getStatus().bearbeitbar()) {
            return m.getStatus() == MassnahmeStatus.ERLEDIGT ? "HOST" : "KEINE";
        }
        if (m.getRueckmeldung() != null && m.getRueckmeldung().entscheidend() && !m.isRueckmeldungUebernommen()) {
            return "UEBERNEHMEN";
        }
        if (m.getAktionstyp().zustimmungNoetig() && ms.stream().noneMatch(x -> x.art().equals("Aktionsmail"))) {
            return "AKTIONSMAIL";
        }
        if (m.getStatus() == MassnahmeStatus.WEITERGABE_VERTRIEB) {
            return "WARTEN";
        }
        return "ERLEDIGEN";
    }

    private static List<GrundSicht> sicht(List<Grund> katalog, Bereich b, boolean nein) {
        return katalog.stream().filter(g -> g.getBereich() == b && g.isNein() == nein)
                .map(g -> new GrundSicht(g.getId(), g.getText(), g.isStandard(), g.istKuendigung())).toList();
    }

    private static Werte werte(Massnahme m) {
        Map<String, Long> ja = new LinkedHashMap<>();
        Map<String, Long> nein = new LinkedHashMap<>();
        Map<String, String> bem = new LinkedHashMap<>();
        Map<String, String> neinBem = new LinkedHashMap<>();
        for (Bereich b : Bereich.values()) {
            ja.put(b.name(), m.grund(b, false) == null ? null : m.grund(b, false).getId());
            nein.put(b.name(), m.grund(b, true) == null ? null : m.grund(b, true).getId());
            bem.put(b.name(), m.getBemerkung(b, false));
            neinBem.put(b.name(), m.getBemerkung(b, true));
        }
        return new Werte(m.getUmsetzungZum(), m.isSammelabrechnung(), m.isVersandUeberVermittler(),
                m.getSignatur().name(), m.getSachbearbeiter() == null ? null : m.getSachbearbeiter().getId(),
                m.getSanZuschlag(), m.getSanKhSb(), m.getSanVkSb(), m.getSanTkSb(), m.getSanErsparnisKhSb(),
                m.getSanErsparnisKaskoSb(), m.getSanSchadenrueckkauf(), m.isSanGewinnbeteiligung(), m.getIbapuZuschlag(),
                m.getRentaJbbEinjahr(), m.getRentaVbEinjahr(), m.getRentaVbMehrjahre(), m.getRentaSqEinjahr(),
                m.getRentaSqMehrjahre(), m.getRentaSqMehrjahreJahre(), m.getRentaAufwandEinjahr(),
                m.getRentaAufwandMehrjahre(), m.getRentaErgebnisStorno(), m.getRueckmeldeDatum(), ja, nein, bem,
                neinBem, m.getVarianten().stream().map(v -> new VarianteDaten(v.getNummer(), v.getZuschlag(),
                        v.getKhSb(), v.getVkSb(), v.getTkSb(), v.getErsparnisKhSb(), v.getErsparnisKaskoSb(),
                        v.getSchadenrueckkauf(), v.isGewinnbeteiligung(), v.getMehrbeitrag(), v.getErgebnis())).toList(),
                m.getVersion());
    }

    @PutMapping("/massnahmen/{id}")
    @Transactional
    public Detail speichern(@PathVariable Long id, @RequestBody Werte w) {
        Massnahme m = dienst.laden(id);
        if (w.version() != null && w.version() != m.getVersion()) {
            throw new Fehler.Konflikt("Die Maßnahme wurde inzwischen geändert. Bitte neu laden.");
        }
        if (!m.getStatus().bearbeitbar()) {
            throw new Fehler.Unzulaessig("Die Maßnahme ist " + m.getStatus().bezeichnung()
                    + ". Zum Ändern bitte zuerst wieder öffnen.");
        }
        Map<String, Object> vorher = abbild(m);
        m.setUmsetzungZum(w.umsetzungZum());
        m.setSammelabrechnung(Boolean.TRUE.equals(w.sammelabrechnung()));
        m.setVersandUeberVermittler(Boolean.TRUE.equals(w.versandUeberVermittler()));
        if (w.signatur() != null) {
            m.setSignatur(Massnahme.Signatur.valueOf(w.signatur()));
        }
        if (w.sachbearbeiterId() != null) {
            m.setSachbearbeiter(benutzer.findById(w.sachbearbeiterId())
                    .orElseThrow(() -> new Fehler.Unzulaessig("Sachbearbeiter unbekannt")));
        }
        m.setSanZuschlag(w.sanZuschlag());
        m.setSanKhSb(w.sanKhSb());
        m.setSanVkSb(w.sanVkSb());
        m.setSanTkSb(w.sanTkSb());
        m.setSanErsparnisKhSb(w.sanErsparnisKhSb());
        m.setSanErsparnisKaskoSb(w.sanErsparnisKaskoSb());
        m.setSanSchadenrueckkauf(w.sanSchadenrueckkauf());
        m.setSanGewinnbeteiligung(Boolean.TRUE.equals(w.sanGewinnbeteiligung()));
        m.setIbapuZuschlag(w.ibapuZuschlag());
        m.setRentaJbbEinjahr(w.rentaJbbEinjahr());
        m.setRentaVbEinjahr(w.rentaVbEinjahr());
        m.setRentaVbMehrjahre(w.rentaVbMehrjahre());
        m.setRentaSqEinjahr(w.rentaSqEinjahr());
        m.setRentaSqMehrjahre(w.rentaSqMehrjahre());
        m.setRentaSqMehrjahreJahre(w.rentaSqMehrjahreJahre());
        m.setRentaAufwandEinjahr(w.rentaAufwandEinjahr());
        m.setRentaAufwandMehrjahre(w.rentaAufwandMehrjahre());
        m.setRentaErgebnisStorno(w.rentaErgebnisStorno());
        if (w.rueckmeldeDatum() != null) {
            m.setRueckmeldeDatum(w.rueckmeldeDatum());
        }
        for (Bereich b : Bereich.values()) {
            if (w.jaGrund() != null && w.jaGrund().containsKey(b.name())) {
                m.setGrund(b, false, dienst.grund(w.jaGrund().get(b.name()), m, b, false));
            }
            if (w.neinGrund() != null && w.neinGrund().containsKey(b.name())) {
                m.setGrund(b, true, dienst.grund(w.neinGrund().get(b.name()), m, b, true));
            }
            if (w.bemerkung() != null && w.bemerkung().containsKey(b.name())) {
                m.setBemerkung(b, false, leer(w.bemerkung().get(b.name())));
            }
            if (w.neinBemerkung() != null && w.neinBemerkung().containsKey(b.name())) {
                m.setBemerkung(b, true, leer(w.neinBemerkung().get(b.name())));
            }
        }
        if (w.varianten() != null) {
            if (w.varianten().size() > 4) {
                throw new Fehler.Unzulaessig("Höchstens vier Alternativen.");
            }
            m.variantenKuerzen(w.varianten().size());
            int n = 1;
            for (VarianteDaten d : w.varianten()) {
                Variante v = m.varianteAnlegen(n++);
                v.setZuschlag(d.zuschlag());
                v.setKhSb(d.khSb());
                v.setVkSb(d.vkSb());
                v.setTkSb(d.tkSb());
                v.setErsparnisKhSb(d.ersparnisKhSb());
                v.setErsparnisKaskoSb(d.ersparnisKaskoSb());
                v.setSchadenrueckkauf(d.schadenrueckkauf());
                v.setGewinnbeteiligung(Boolean.TRUE.equals(d.gewinnbeteiligung()));
            }
        }
        Ergebnisrechner.rechnen(m, dienst.runde(m.getJahr()));
        if (m.getStatus() == MassnahmeStatus.OFFEN) {
            dienst.status(m, MassnahmeStatus.IN_BEARBEITUNG, "UI", null);
        }
        m.geaendert(aktuell.kennung());
        massnahmen.saveAndFlush(m);
        audit.aenderungen(MassnahmeDienst.OBJEKT, m.getId(), vorher, abbild(m));
        return detail(m);
    }

    private static Map<String, Object> abbild(Massnahme m) {
        Map<String, Object> a = new LinkedHashMap<>();
        a.put("Umsetzung zum", m.getUmsetzungZum());
        for (Bereich b : Bereich.values()) {
            a.put(b.bezeichnung() + " Grund", m.grund(b, false) == null ? null : m.grund(b, false).getText());
            a.put(b.bezeichnung() + " Nein-Grund", m.grund(b, true) == null ? null : m.grund(b, true).getText());
        }
        a.put("Zuschlag Sanierung", m.getSanZuschlag());
        a.put("Zuschlag iBAP", m.getIbapuZuschlag());
        a.put("SB KH", m.getSanKhSb());
        a.put("SB VK", m.getSanVkSb());
        a.put("SB TK", m.getSanTkSb());
        a.put("Schadenrückkauf", m.getSanSchadenrueckkauf());
        a.put("Gewinnbeteiligung", m.isSanGewinnbeteiligung());
        a.put("Sammelabrechnung", m.isSammelabrechnung());
        a.put("Alternativen", m.getVarianten().size());
        a.put("Ergebnis bei Storno", m.getRentaErgebnisStorno());
        a.put("Gesamtergebnis", m.getGesamtergebnis());
        return a;
    }

    // ------------------------------------------------------------------ Aktionen an einer Massnahme

    public record RueckmeldungDaten(String antwort, Integer variante, String text) {
    }

    public record TextDaten(String text) {
    }

    public record AktionDaten(String aktion) {
    }

    public record KuendigungDaten(String art) {
    }

    @PostMapping("/massnahmen/{id}/rueckmeldung")
    @Transactional
    public Detail rueckmeldung(@PathVariable Long id, @RequestBody RueckmeldungDaten d) {
        Massnahme m = dienst.laden(id);
        dienst.rueckmeldungErfassen(m, d.antwort() == null ? null : Rueckmeldung.valueOf(d.antwort()), d.variante(),
                d.text(), Massnahme.Quelle.SACHBEARBEITUNG);
        return detail(m);
    }

    @PostMapping("/massnahmen/{id}/uebernehmen")
    @Transactional
    public Detail uebernehmen(@PathVariable Long id) {
        return detail(dienst.rueckmeldungUebernehmen(dienst.laden(id)));
    }

    @PostMapping("/massnahmen/{id}/kuendigen")
    @Transactional
    public Detail kuendigen(@PathVariable Long id, @RequestBody KuendigungDaten d) {
        Massnahme m = dienst.laden(id);
        if (!m.getStatus().bearbeitbar()) {
            throw new Fehler.Unzulaessig("Die Maßnahme ist bereits " + m.getStatus().bezeichnung() + ".");
        }
        dienst.kuendigungSetzen(m, MassnahmeDienst.Kuendigungsart.valueOf(d.art()));
        dienst.erledigen(m, "UI", "Kündigung");
        return detail(m);
    }

    @PostMapping("/massnahmen/{id}/erledigen")
    @Transactional
    public Detail erledigen(@PathVariable Long id) {
        Massnahme m = dienst.laden(id);
        if (!m.getStatus().bearbeitbar()) {
            throw new Fehler.Unzulaessig("Die Maßnahme ist bereits " + m.getStatus().bezeichnung() + ".");
        }
        dienst.erledigen(m, "UI", null);
        return detail(m);
    }

    @PostMapping("/massnahmen/{id}/oeffnen")
    @Transactional
    public Detail oeffnen(@PathVariable Long id, @RequestBody TextDaten d) {
        Massnahme m = dienst.laden(id);
        dienst.wiederOeffnen(m, d.text());
        return detail(m);
    }

    @PostMapping("/massnahmen/{id}/bemerkung")
    @Transactional
    public Detail bemerkung(@PathVariable Long id, @RequestBody TextDaten d) {
        Massnahme m = dienst.laden(id);
        if (d.text() == null || d.text().isBlank()) {
            throw new Fehler.Unzulaessig("Bitte einen Text eingeben.");
        }
        dienst.bemerken(id, d.text());
        return detail(m);
    }

    @PostMapping("/massnahmen/{id}/aktion")
    @Transactional
    public Detail aktion(@PathVariable Long id, @RequestBody AktionDaten d) {
        Massnahme m = dienst.laden(id);
        if (!m.getStatus().bearbeitbar() || m.getStatus() == MassnahmeStatus.WEITERGABE_VERTRIEB) {
            throw new Fehler.Unzulaessig("Die Aktion kann nur geändert werden, solange die Maßnahme noch nicht beim "
                    + "Vermittler liegt.");
        }
        dienst.aktionSetzen(m, Aktionstyp.valueOf(d.aktion()));
        return detail(m);
    }

    // ------------------------------------------------------------------ AKK-Import

    @PostMapping(value = "/import/pruefen", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AkkImport.Ergebnis importPruefen(@RequestParam("datei") MultipartFile datei,
                                            @RequestParam(required = false) Integer jahr) throws IOException {
        return akk.pruefen(datei.getBytes(), datei.getOriginalFilename(), jahr(jahr));
    }

    @PostMapping(value = "/import/uebernehmen", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AkkImport.Ergebnis importUebernehmen(@RequestParam("datei") MultipartFile datei,
                                                @RequestParam(required = false) Integer jahr) throws IOException {
        return akk.uebernehmen(datei.getBytes(), datei.getOriginalFilename(), jahr(jahr));
    }

    @GetMapping("/import/vorlage")
    public ResponseEntity<byte[]> vorlage(@RequestParam(required = false) Integer jahr) {
        int j = jahr(jahr);
        return datei(akk.vorlage(j), "Aktionsimport_" + j + ".xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
    }

    public record Anzahl(int anzahl) {
    }

    @PostMapping("/jahresanlage")
    public Anzahl jahresanlage(@RequestParam(required = false) Integer jahr) {
        return new Anzahl(akk.jahresanlage(jahr(jahr)));
    }

    // ------------------------------------------------------------------ Mails

    public record MailKandidat(Long id, String rahmenpolice, String kunde, String vermittler, String aktion,
                               String status, String hindernis) {
    }

    public record MailAuswahl(String art, List<Long> ids) {
    }

    public record AnlageSicht(String dateiname, String herkunft, boolean vorhanden) {
    }

    public record EntwurfSicht(String art, String modus, String absender, List<String> an, List<String> cc,
                               String betreff, String html, List<AnlageSicht> anlagen, List<String> warnungen,
                               List<Long> massnahmen, LocalDate frist, String empfaenger) {
    }

    @GetMapping("/mails/kandidaten")
    @Transactional(readOnly = true)
    public List<MailKandidat> mailKandidaten(@RequestParam(required = false) Integer jahr, @RequestParam String art) {
        MassnahmeMail.Art a = MassnahmeMail.Art.valueOf(art);
        List<Massnahme> alle = massnahmen.findByJahrOrderByIdAsc(jahr(jahr));
        Map<Long, List<MassnahmeMail>> versandt = mails.findByMassnahmeIdIn(alle.stream().map(Massnahme::getId).toList())
                .stream().collect(Collectors.groupingBy(MassnahmeMail::getMassnahmeId));
        return alle.stream().filter(m -> a != MassnahmeMail.Art.AKTIONSMAIL || m.getAktionstyp().zustimmungNoetig())
                .filter(m -> a != MassnahmeMail.Art.ERSTINFORMATION || m.getAktionstyp().folge() != Aktionstyp.Folge.KEINE)
                .filter(m -> a != MassnahmeMail.Art.ERINNERUNG || m.getStatus() == MassnahmeStatus.WEITERGABE_VERTRIEB)
                .map(m -> {
                    Zeile z = Zeile.von(m);
                    return new MailKandidat(m.getId(), z.rahmenpolice(), z.kunde(), z.vermittler(), z.aktion(),
                            z.status(), versand.hindernis(m, a, versandt.getOrDefault(m.getId(), List.of())));
                }).toList();
    }

    @PostMapping("/mails/vorschau")
    public List<EntwurfSicht> mailVorschau(@RequestBody MailAuswahl a) {
        String modus = versand.modus().name();
        return versand.vorschau(MassnahmeMail.Art.valueOf(a.art()), a.ids()).stream()
                .map(e -> new EntwurfSicht(e.art().name(), modus, e.absender(), e.an(), e.cc(), e.betreff(), e.html(),
                        e.anlagen().stream().map(x -> new AnlageSicht(x.dateiname(), x.herkunft(), x.vorhanden()))
                                .toList(), e.warnungen(), e.massnahmen(), e.frist(), e.empfaengerName())).toList();
    }

    @PostMapping("/mails/senden")
    public List<SanierungsVersand.Versandergebnis> mailSenden(@RequestBody MailAuswahl a) {
        return versand.senden(MassnahmeMail.Art.valueOf(a.art()), a.ids());
    }

    @GetMapping("/mails/{nachrichtId}/eml")
    public ResponseEntity<byte[]> eml(@PathVariable Long nachrichtId) throws IOException {
        var n = nachrichten.findById(nachrichtId).orElseThrow(() -> new Fehler.NichtGefunden("Mail unbekannt"));
        if (n.getAnfrageId() != null || n.getVorlage() == null || !n.getVorlage().startsWith("SANIERUNG_")
                || n.getAblage() == null) {
            throw new Fehler.NichtGefunden("Für diese Mail liegt keine Datei vor.");
        }
        java.nio.file.Path p = java.nio.file.Path.of(n.getAblage());
        if (!java.nio.file.Files.isRegularFile(p)) {
            throw new Fehler.NichtGefunden("Die Datei " + p.getFileName() + " ist nicht mehr vorhanden.");
        }
        return datei(java.nio.file.Files.readAllBytes(p), p.getFileName().toString(), "message/rfc822");
    }

    // ------------------------------------------------------------------ Fristen

    public record FristZeile(Zeile massnahme, String lage, String lageCode, LocalDate frist, String folge,
                             String hinweis) {
    }

    public record Auswahlliste(List<Long> ids) {
    }

    @GetMapping("/fristen")
    @Transactional(readOnly = true)
    public List<FristZeile> fristen(@RequestParam(required = false) Integer jahr) {
        return fristen.uebersicht(jahr(jahr), LocalDate.now()).stream()
                .map(f -> new FristZeile(Zeile.von(f.massnahme()), f.lage().bezeichnung(), f.lage().name(), f.frist(),
                        f.folge(), f.hinweis())).toList();
    }

    @PostMapping("/fristen/ausfuehren")
    public List<Fristen.Ausfuehrung> fristenAusfuehren(@RequestParam(required = false) Integer jahr,
                                                        @RequestBody Auswahlliste a) {
        return fristen.folgeAusfuehren(jahr(jahr), a.ids(), LocalDate.now());
    }

    // ------------------------------------------------------------------ Host / Bot Sandra

    public record KandidatSicht(Zeile massnahme, boolean bereit, String grund, boolean kuendigung,
                                boolean keineUmsetzung) {
    }

    public record HostSicht(String standardBot, String exportOrdner, String rueckmeldungOrdner,
                            List<KandidatSicht> kandidaten, List<AuftragSicht> auftraege) {
    }

    @GetMapping("/host")
    @Transactional(readOnly = true)
    public HostSicht host(@RequestParam(required = false) Boolean alle) {
        List<KandidatSicht> k = bot.kandidaten(LocalDate.now()).stream()
                .filter(x -> Boolean.TRUE.equals(alle) || x.bereit() || !"Nichts im Host umzusetzen".equals(x.grund())
                        && !"Bereits umgesetzt".equals(x.grund()))
                .map(x -> new KandidatSicht(Zeile.von(x.massnahme()), x.bereit(), x.grund(),
                        x.kuendigungWuerttembergische(), x.keineUmsetzung())).toList();
        return new HostSicht(botName(null), "", "", k, bot.auftraege().stream().map(AuftragSicht::von).toList());
    }

    @PostMapping("/host/naechster")
    public AuftragSicht hostNaechster(@RequestParam(required = false) String bot) {
        return this.bot.naechsterAlsDatei(bot).map(AuftragSicht::von)
                .orElseThrow(() -> new Fehler.Unzulaessig("Es ist kein Vorgang bereit für den Bot."));
    }

    @PostMapping("/host/rueckmeldungen-einlesen")
    public List<BotSchnittstelle.Rueckmeldeergebnis> rueckmeldungenEinlesen() {
        return bot.rueckmeldungenEinlesen();
    }

    @PostMapping(value = "/host/rueckmeldung", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public BotSchnittstelle.Rueckmeldeergebnis rueckmeldungHochladen(@RequestParam("datei") MultipartFile datei)
            throws IOException {
        return bot.rueckmeldung(new String(datei.getBytes(), StandardCharsets.UTF_8), datei.getOriginalFilename(),
                null);
    }

    @PostMapping("/host/auftraege/{id}/erledigt")
    public void hostErledigt(@PathVariable Long id, @RequestBody TextDaten d) {
        bot.manuellErledigt(id, d.text());
    }

    @PostMapping("/host/auftraege/{id}/verwerfen")
    public void hostVerwerfen(@PathVariable Long id, @RequestBody TextDaten d) {
        bot.verwerfen(id, d.text());
    }

    @GetMapping("/host/auftraege/{id}/export")
    public ResponseEntity<byte[]> hostExport(@PathVariable Long id) {
        Hostauftrag h = hostauftraege.findById(id).orElseThrow(() -> new Fehler.NichtGefunden("Vorgang unbekannt"));
        return datei(("﻿" + h.getExportJson()).getBytes(StandardCharsets.UTF_8),
                "BotExport_" + h.getBotUser() + ".json", "application/json");
    }

    private String botName(String b) {
        return b == null ? "SANDRA" : b;
    }

    // ------------------------------------------------------------------ Einstellungen

    public record RundeDaten(int jahr, String bezeichnung, String beitragsbasis, int hfStichmonat,
                             int rueckmeldefristTage, int erinnerungsfristTage, String rueckmeldeAdresse,
                             String absender, long version) {
    }

    public record GrundDaten(Long id, String aktion, String aktionText, String bereich, boolean nein, String text,
                             String kuendigung, boolean keinBotExport, boolean fachlichLeer, boolean zuschlagPflicht,
                             boolean standard, boolean aktiv) {
    }

    public record RegelDaten(String aktion, String aktionText, Integer tageVorUmsetzung, boolean aktiv) {
    }

    public record Einstellungen(RundeDaten runde, List<GrundDaten> gruende, List<RegelDaten> regeln,
                                List<Auswahl> aktionen) {
    }

    @GetMapping("/einstellungen")
    @Transactional(readOnly = true)
    public Einstellungen einstellungen(@RequestParam(required = false) Integer jahr) {
        Aktionsrunde r = dienst.runde(jahr(jahr));
        List<GrundDaten> g = gruende.findByJahrOrderByAktionstypAscBereichAscNeinAscSortierungAscTextAsc(r.getJahr())
                .stream().map(x -> new GrundDaten(x.getId(), x.getAktionstyp().name(), x.getAktionstyp().bezeichnung(),
                        x.getBereich().bezeichnung(), x.isNein(), x.getText(), x.getKuendigung().name(),
                        x.isKeinBotExport(), x.isFachlichLeer(), x.isZuschlagPflicht(), x.isStandard(), x.isAktiv()))
                .toList();
        Map<Aktionstyp, BotExportregel> rg = new EnumMap<>(Aktionstyp.class);
        regeln.findAll().forEach(x -> rg.put(x.getAktionstyp(), x));
        List<RegelDaten> rd = new ArrayList<>();
        for (Aktionstyp a : Aktionstyp.values()) {
            BotExportregel x = rg.get(a);
            rd.add(new RegelDaten(a.name(), a.bezeichnung(), x == null ? null : x.getTageVorUmsetzung(),
                    x != null && x.isAktiv()));
        }
        return new Einstellungen(new RundeDaten(r.getJahr(), r.getBezeichnung(), r.getBeitragsbasis().name(),
                r.getHfStichmonat(), r.getRueckmeldefristTage(), r.getErinnerungsfristTage(), r.getRueckmeldeAdresse(),
                r.getAbsender(), r.getVersion()), g, rd, aktionen());
    }

    @GetMapping("/aktionen")
    public List<Auswahl> aktionen() {
        List<Auswahl> l = new ArrayList<>();
        for (Aktionstyp a : Aktionstyp.values()) {
            l.add(new Auswahl(a.name(), a.bezeichnung()));
        }
        return l;
    }

    @PutMapping("/einstellungen/runde")
    @Transactional
    public Einstellungen rundeSpeichern(@RequestBody RundeDaten d) {
        Aktionsrunde r = dienst.runde(d.jahr());
        if (d.version() != r.getVersion()) {
            throw new Fehler.Konflikt("Die Einstellungen wurden inzwischen geändert. Bitte neu laden.");
        }
        if (d.hfStichmonat() < 1 || d.hfStichmonat() > 12 || d.rueckmeldefristTage() < 1
                || d.erinnerungsfristTage() < 1) {
            throw new Fehler.Unzulaessig("Stichmonat 1–12, Fristen mindestens 1 Tag.");
        }
        r.setBezeichnung(d.bezeichnung());
        r.setBeitragsbasis(Aktionsrunde.Beitragsbasis.valueOf(d.beitragsbasis()));
        r.setHfStichmonat(d.hfStichmonat());
        r.setRueckmeldefristTage(d.rueckmeldefristTage());
        r.setErinnerungsfristTage(d.erinnerungsfristTage());
        r.setRueckmeldeAdresse(leer(d.rueckmeldeAdresse()));
        r.setAbsender(leer(d.absender()));
        runden.save(r);
        audit.ereignis("AKTIONSRUNDE", r.getId(), "GEAENDERT", String.valueOf(r.getJahr()));
        return einstellungen(r.getJahr());
    }

    @PutMapping("/einstellungen/gruende/{id}")
    @Transactional
    public GrundDaten grundSpeichern(@PathVariable Long id, @RequestBody GrundDaten d) {
        Grund g = gruende.findById(id).orElseThrow(() -> new Fehler.NichtGefunden("Grund unbekannt"));
        if (d.standard() && !g.isStandard()) {
            gruende.findByJahrAndAktionstyp(g.getJahr(), g.getAktionstyp()).stream()
                    .filter(x -> x.getBereich() == g.getBereich() && x.isNein() == g.isNein())
                    .forEach(x -> x.setStandard(false));
        }
        g.setStandard(d.standard());
        g.setAktiv(d.aktiv());
        g.setKeinBotExport(d.keinBotExport());
        g.setZuschlagPflicht(d.zuschlagPflicht());
        audit.ereignis("GRUND", g.getId(), "GEAENDERT", g.getText());
        return new GrundDaten(g.getId(), g.getAktionstyp().name(), g.getAktionstyp().bezeichnung(),
                g.getBereich().bezeichnung(), g.isNein(), g.getText(), g.getKuendigung().name(), g.isKeinBotExport(),
                g.isFachlichLeer(), g.isZuschlagPflicht(), g.isStandard(), g.isAktiv());
    }

    @PutMapping("/einstellungen/regeln")
    @Transactional
    public List<RegelDaten> regelnSpeichern(@RequestBody List<RegelDaten> d) {
        for (RegelDaten x : d) {
            Aktionstyp a = Aktionstyp.valueOf(x.aktion());
            BotExportregel r = regeln.findById(a).orElseGet(() -> new BotExportregel(a, null, false));
            r.setTageVorUmsetzung(x.tageVorUmsetzung());
            r.setAktiv(x.aktiv());
            regeln.save(r);
        }
        audit.ereignis("BOT_REGEL", 0L, "GEAENDERT", d.size() + " Regeln");
        return einstellungen(null).regeln();
    }

    public record NeuesJahr(int jahr, Integer vorlageJahr) {
    }

    /** Neue Aktionsrunde; Gruende werden aus dem Vorjahr (bzw. dem angegebenen Jahr) kopiert. */
    @PostMapping("/einstellungen/jahr")
    @Transactional
    public Einstellungen jahrAnlegen(@RequestBody NeuesJahr d) {
        if (runden.findByJahr(d.jahr()).isPresent()) {
            throw new Fehler.Unzulaessig("Die Aktionsrunde " + d.jahr() + " gibt es bereits.");
        }
        int vorlage = d.vorlageJahr() != null ? d.vorlageJahr() : d.jahr() - 1;
        Aktionsrunde alt = dienst.runde(vorlage);
        Aktionsrunde neu = new Aktionsrunde(d.jahr());
        neu.setBeitragsbasis(alt.getBeitragsbasis());
        neu.setHfStichmonat(alt.getHfStichmonat());
        neu.setRueckmeldefristTage(alt.getRueckmeldefristTage());
        neu.setErinnerungsfristTage(alt.getErinnerungsfristTage());
        neu.setRueckmeldeAdresse(alt.getRueckmeldeAdresse());
        neu.setAbsender(alt.getAbsender());
        runden.save(neu);
        gruende.saveAll(gruende.findByJahrOrderByAktionstypAscBereichAscNeinAscSortierungAscTextAsc(vorlage).stream()
                .map(g -> g.kopieFuer(d.jahr())).toList());
        audit.ereignis("AKTIONSRUNDE", neu.getId(), "ANGELEGT", d.jahr() + " aus " + vorlage);
        return einstellungen(d.jahr());
    }

    // ------------------------------------------------------------------ Hilfen

    private int jahr(Integer jahr) {
        if (jahr != null) {
            return jahr;
        }
        return runden.findAll().stream().map(Aktionsrunde::getJahr).max(Integer::compare)
                .orElseThrow(() -> new Fehler.NichtGefunden("Es ist noch keine Aktionsrunde angelegt."));
    }

    private static String leer(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    static ResponseEntity<byte[]> datei(byte[] inhalt, String name, String typ) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name,
                        StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.parseMediaType(typ)).body(inhalt);
    }
}

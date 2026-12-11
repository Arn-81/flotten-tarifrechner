package de.flotte.app.sanierung;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import de.flotte.app.dokumente.DokumentDienst;
import de.flotte.app.kommunikation.Nachricht;
import de.flotte.app.kommunikation.NachrichtRepository;
import de.flotte.app.kommunikation.Postausgang;
import de.flotte.app.plattform.AktuellerBenutzer;
import de.flotte.app.plattform.Audit;
import de.flotte.app.plattform.Fehler;
import de.flotte.app.plattform.FlotteEigenschaften;
import de.flotte.app.plattform.FlotteEigenschaften.Versandmodus;
import de.flotte.app.stammdaten.Vermittler;

/**
 * Vermittler-Mails der Flottenaktion: Erstinformation je Vermittler (mit Excel-Gesamtuebersicht), Aktionsmail je
 * Massnahme (Aktion 1, 2, 3) und Erinnerung. Wie in der Angebotsstrecke werden Mails im Standard nur als .eml-Datei
 * abgelegt (Modus DATEI); jede Mail wird als {@link Nachricht} protokolliert und ueber {@link MassnahmeMail} mit den
 * Massnahmen verknuepft. Das Altsystem hat Mails nur in Outlook geoeffnet; der Versand war Handarbeit.
 */
@Service
public class SanierungsVersand {

    private static final DateTimeFormatter STEMPEL = DateTimeFormatter.ofPattern("yyyyMMdd_HHmm");

    /** Anlage einer Mail; {@code inhalt} fuer erzeugte Dokumente, sonst Datei im Anlagenverzeichnis. */
    public record Anlage(String dateiname, String herkunft, Path datei, byte[] inhalt) {
        public boolean vorhanden() {
            return inhalt != null || (datei != null && Files.isRegularFile(datei));
        }
    }

    /** Mail vor dem Versand (auch fuer die Vorschau). */
    public record Entwurf(MassnahmeMail.Art art, String absender, List<String> an, List<String> cc, String betreff,
                          String html, List<Anlage> anlagen, List<String> warnungen, List<Long> massnahmen,
                          LocalDate frist, String empfaengerName) {
    }

    /** Ergebnis je Mail eines Sammelversands. */
    public record Versandergebnis(String empfaenger, String betreff, List<Long> massnahmen, boolean ok, String meldung,
                                  String ablage) {
    }

    private final MassnahmeRepository massnahmen;
    private final MassnahmeMailRepository mails;
    private final NachrichtRepository nachrichten;
    private final MassnahmeDienst dienst;
    private final Postausgang postausgang;
    private final SanierungEigenschaften eigenschaften;
    private final FlotteEigenschaften flotte;
    private final AktuellerBenutzer aktuell;
    private final Audit audit;
    private final TransactionTemplate tx;

    public SanierungsVersand(MassnahmeRepository massnahmen, MassnahmeMailRepository mails,
                             NachrichtRepository nachrichten, MassnahmeDienst dienst, Postausgang postausgang,
                             SanierungEigenschaften eigenschaften, FlotteEigenschaften flotte,
                             AktuellerBenutzer aktuell, Audit audit, TransactionTemplate tx) {
        this.massnahmen = massnahmen;
        this.mails = mails;
        this.nachrichten = nachrichten;
        this.dienst = dienst;
        this.postausgang = postausgang;
        this.eigenschaften = eigenschaften;
        this.flotte = flotte;
        this.aktuell = aktuell;
        this.audit = audit;
        this.tx = tx;
    }

    public Versandmodus modus() {
        return postausgang.modus();
    }

    // ------------------------------------------------------------------ Auswahl: wer bekommt welche Mail?

    /** Warum eine Massnahme (noch) keine Mail dieser Art bekommen kann; leer = kann. */
    public String hindernis(Massnahme m, MassnahmeMail.Art art, List<MassnahmeMail> bisher) {
        Vermittler v = m.getRahmenvertrag().getVermittler();
        if (v == null) {
            return "Kein Vermittler am Rahmenvertrag";
        }
        if (v.getEmail() == null || v.getEmail().isBlank()) {
            return "Beim Vermittler fehlt die E-Mail-Adresse";
        }
        if (m.isKuendigung()) {
            return "Kündigung ist bereits gesetzt";
        }
        boolean schon = bisher.stream().anyMatch(x -> x.getArt() == art);
        return switch (art) {
            case ERSTINFORMATION -> {
                if (m.getAktionstyp().folge() == Aktionstyp.Folge.KEINE) {
                    yield "Für „" + m.getAktionstyp().bezeichnung() + "“ gibt es keine Vermittler-Information";
                }
                if (schon) {
                    yield "Erstinformation ist bereits verschickt";
                }
                yield m.getStatus().bearbeitbar() ? "" : "Maßnahme ist bereits " + m.getStatus().bezeichnung();
            }
            case AKTIONSMAIL -> {
                if (!m.getAktionstyp().zustimmungNoetig()) {
                    yield "„" + m.getAktionstyp().bezeichnung() + "“ braucht keine Zustimmung des Kunden";
                }
                if (schon) {
                    yield "Aktionsmail ist bereits verschickt";
                }
                if (!m.getStatus().bearbeitbar()) {
                    yield "Maßnahme ist bereits " + m.getStatus().bezeichnung();
                }
                List<String> fehlt = new ArrayList<>();
                if (m.getUmsetzungZum() == null) {
                    fehlt.add("Umsetzung zum");
                }
                if (m.getAktionstyp().sanierung() && m.getSanZuschlag() == null && m.getSanKhSb() == null
                        && m.getSanVkSb() == null && m.getSanTkSb() == null) {
                    fehlt.add("Angebot (Zuschlag oder Selbstbeteiligung)");
                }
                yield fehlt.isEmpty() ? "" : "Es fehlt: " + String.join(", ", fehlt);
            }
            case ERINNERUNG -> {
                if (bisher.stream().noneMatch(x -> x.getArt() == MassnahmeMail.Art.AKTIONSMAIL)) {
                    yield "Es wurde noch keine Aktionsmail verschickt";
                }
                if (m.getRueckmeldung() != null && m.getRueckmeldung().entscheidend()) {
                    yield "Rückmeldung liegt bereits vor";
                }
                if (schon) {
                    yield "Erinnerung ist bereits verschickt";
                }
                yield m.getStatus() == MassnahmeStatus.WEITERGABE_VERTRIEB ? ""
                        : "Maßnahme ist " + m.getStatus().bezeichnung();
            }
        };
    }

    // ------------------------------------------------------------------ Vorschau

    public List<Entwurf> vorschau(MassnahmeMail.Art art, List<Long> ids) {
        return tx.execute(s -> entwuerfe(art, ids, false));
    }

    private List<Entwurf> entwuerfe(MassnahmeMail.Art art, List<Long> ids, boolean fuerVersand) {
        List<Massnahme> auswahl = laden(ids);
        Map<Long, List<MassnahmeMail>> bisher = mails.findByMassnahmeIdIn(ids).stream()
                .collect(Collectors.groupingBy(MassnahmeMail::getMassnahmeId));
        List<String> nichtMoeglich = new ArrayList<>();
        List<Massnahme> ok = new ArrayList<>();
        for (Massnahme m : auswahl) {
            String h = hindernis(m, art, bisher.getOrDefault(m.getId(), List.of()));
            if (h.isEmpty()) {
                ok.add(m);
            } else {
                nichtMoeglich.add(m.getRahmenvertrag().getRahmenpolice() + ": " + h);
            }
        }
        if (ok.isEmpty()) {
            throw new Fehler.Unzulaessig("Für die Auswahl kann keine Mail erstellt werden.", nichtMoeglich);
        }
        if (art == MassnahmeMail.Art.ERSTINFORMATION) {
            Map<Long, List<Massnahme>> jeVermittler = new LinkedHashMap<>();
            ok.forEach(m -> jeVermittler.computeIfAbsent(m.getRahmenvertrag().getVermittler().getId(),
                    x -> new ArrayList<>()).add(m));
            return jeVermittler.values().stream().map(this::erstinformation).toList();
        }
        return ok.stream().map(m -> art == MassnahmeMail.Art.AKTIONSMAIL
                ? aktionsmail(m, fuerVersand, bisher.getOrDefault(m.getId(), List.of()))
                : erinnerung(m, fuerVersand, bisher.getOrDefault(m.getId(), List.of()))).toList();
    }

    Entwurf aktionsmail(Massnahme m, boolean fuerVersand, List<MassnahmeMail> bisher) {
        Aktionsrunde r = dienst.runde(m.getJahr());
        LocalDate frist = m.getRueckmeldeDatum() != null && m.getRueckmeldeDatum().isAfter(LocalDate.now())
                ? m.getRueckmeldeDatum() : MassnahmeDienst.frist(r.getRueckmeldefristTage());
        var k = new SanierungsTexte.Kontext(m, m.getUmsetzungZum(), frist, rueckmeldeAdresse(r), link(m, fuerVersand),
                null);
        String html = SanierungsTexte.aktionsmail(k, signatur(m, r));
        List<String> warnungen = new ArrayList<>();
        List<Anlage> anlagen = aktionsanlagen(m, warnungen);
        return entwurf(MassnahmeMail.Art.AKTIONSMAIL, r, m.getRahmenvertrag().getVermittler(),
                SanierungsTexte.betreffAktionsmail(m, m.getUmsetzungZum()), html, anlagen, warnungen,
                List.of(m.getId()), frist);
    }

    Entwurf erinnerung(Massnahme m, boolean fuerVersand, List<MassnahmeMail> bisher) {
        Aktionsrunde r = dienst.runde(m.getJahr());
        LocalDate frist = MassnahmeDienst.frist(r.getErinnerungsfristTage());
        LocalDate ursprung = bisher.stream().filter(x -> x.getArt() == MassnahmeMail.Art.AKTIONSMAIL)
                .map(x -> x.getVersandtAm().toLocalDate()).findFirst().orElse(null);
        var k = new SanierungsTexte.Kontext(m, m.getUmsetzungZum(), frist, rueckmeldeAdresse(r), link(m, fuerVersand),
                ursprung);
        return entwurf(MassnahmeMail.Art.ERINNERUNG, r, m.getRahmenvertrag().getVermittler(),
                SanierungsTexte.betreffErinnerung(m), SanierungsTexte.erinnerung(k, signatur(m, r)), List.of(),
                new ArrayList<>(), List.of(m.getId()), frist);
    }

    Entwurf erstinformation(List<Massnahme> gruppe) {
        Massnahme erste = gruppe.get(0);
        Aktionsrunde r = dienst.runde(erste.getJahr());
        Vermittler v = erste.getRahmenvertrag().getVermittler();
        boolean sanierung = gruppe.stream().anyMatch(m -> m.getAktionstyp().zustimmungNoetig());
        String html = SanierungsTexte.erstinformation(v, r.getJahr(), sanierung, signatur(erste, r));
        List<String> warnungen = new ArrayList<>();
        List<Anlage> anlagen = new ArrayList<>();
        anlagen.add(new Anlage("Gesamtuebersicht_Flottenaktionen_" + r.getJahr() + "_" + v.getVermittlerNr() + ".xlsx",
                "erzeugt", null, gesamtuebersicht(gruppe, r.getJahr(), v)));
        String ordner = r.getJahr() + "/Erstinformation";
        if (sanierung) {
            datei(anlagen, warnungen, ordner, "Flyer.pdf");
        }
        datei(anlagen, warnungen, ordner, "Muster_iBAP-Ankündigungsschreiben.pdf");
        // Frist fuer Aktionen ohne Zustimmung (iBAP-Ankuendigung, BAP): bis dahin kann der Vermittler noch reagieren.
        return entwurf(MassnahmeMail.Art.ERSTINFORMATION, r, v, SanierungsTexte.betreffErstinformation(r.getJahr(), v),
                html, anlagen, warnungen, gruppe.stream().map(Massnahme::getId).toList(),
                MassnahmeDienst.frist(r.getRueckmeldefristTage()));
    }

    private Entwurf entwurf(MassnahmeMail.Art art, Aktionsrunde r, Vermittler v, String betreff, String html,
                            List<Anlage> anlagen, List<String> warnungen, List<Long> ids, LocalDate frist) {
        List<String> cc = v.getEmailCc() == null || v.getEmailCc().isBlank() ? List.of()
                : List.of(v.getEmailCc().split("[;,]")).stream().map(String::trim).filter(x -> !x.isEmpty()).toList();
        anlagen.stream().filter(a -> !a.vorhanden()).forEach(a -> warnungen.add("Anlage fehlt: " + a.dateiname()
                + " (" + a.herkunft() + ")"));
        String absender = r.getAbsender() == null || r.getAbsender().isBlank() ? flotte.mail().absender()
                : r.getAbsender();
        return new Entwurf(art, absender, List.of(v.getEmail().trim()), cc, betreff, html, anlagen, warnungen, ids,
                frist, v.getVermittlerNr() + " " + v.getName());
    }

    // ------------------------------------------------------------------ Versand

    /** Erstellt und verschickt (bzw. legt ab) alle Mails der Auswahl. Fehler einzelner Mails brechen nicht ab. */
    public List<Versandergebnis> senden(MassnahmeMail.Art art, List<Long> ids) {
        List<Entwurf> entwuerfe = tx.execute(s -> {
            laden(ids).forEach(dienst::token);
            return entwuerfe(art, ids, true);
        });
        List<Versandergebnis> ergebnisse = new ArrayList<>();
        for (Entwurf e : entwuerfe) {
            ergebnisse.add(einzeln(e));
        }
        return ergebnisse;
    }

    private Versandergebnis einzeln(Entwurf e) {
        Versandmodus modus = postausgang.modus();
        if (modus == Versandmodus.ECHT && e.anlagen().stream().anyMatch(a -> !a.vorhanden())) {
            return new Versandergebnis(e.empfaengerName(), e.betreff(), e.massnahmen(), false,
                    String.join("; ", e.warnungen()), null);
        }
        List<Postausgang.Anlage> anlagen = e.anlagen().stream().filter(Anlage::vorhanden)
                .map(a -> new Postausgang.Anlage(a.dateiname(), a.inhalt(), a.datei(), mime(a.dateiname()))).toList();
        Postausgang.Mail mail = new Postausgang.Mail(e.absender(), e.an(), e.cc(), List.of(), e.betreff(), e.html(),
                anlagen);
        Postausgang.Zustellung z = postausgang.zustellung(mail);
        Nachricht n = new Nachricht(null, "SANIERUNG_" + e.art().name(), e.absender(), String.join("; ", z.an()),
                String.join("; ", z.cc()), "", String.join("; ", e.an()), z.betreff(), e.html(),
                anlagen.stream().map(Postausgang.Anlage::dateiname).collect(Collectors.joining("|")), "",
                modus.name(), aktuell.kennung());
        Postausgang.Ergebnis r;
        try {
            r = postausgang.senden(mail, z, "Sanierung_" + e.art().name() + "_" + e.massnahmen().get(0));
        } catch (Exception ex) {
            String text = ex.getMessage() == null ? ex.toString() : ex.getMessage();
            n.ergebnis("FEHLER", text, null, null);
            tx.executeWithoutResult(s -> nachrichten.save(n));
            return new Versandergebnis(e.empfaengerName(), e.betreff(), e.massnahmen(), false,
                    "Versand fehlgeschlagen: " + text, null);
        }
        n.ergebnis("VERSENDET", null, r.ablage(), r.messageId());
        tx.executeWithoutResult(s -> {
            Nachricht gespeichert = nachrichten.save(n);
            for (Long id : e.massnahmen()) {
                Massnahme m = dienst.laden(id);
                mails.save(new MassnahmeMail(id, gespeichert.getId(), e.art(), e.frist()));
                nachVersand(m, e);
            }
        });
        String hinweis = e.warnungen().isEmpty() ? "" : " – " + String.join("; ", e.warnungen());
        return new Versandergebnis(e.empfaengerName(), e.betreff(), e.massnahmen(), true,
                (modus == Versandmodus.DATEI ? "als Datei abgelegt" : "verschickt (" + modus.name() + ")") + hinweis,
                r.ablage());
    }

    /** Was der Versand an der Massnahme aendert (Status, Fristen). */
    private void nachVersand(Massnahme m, Entwurf e) {
        String text = switch (e.art()) {
            case ERSTINFORMATION -> "Erstinformation an Vermittler";
            case AKTIONSMAIL -> "Aktionsmail an Vermittler, Rückmeldung bis " + SanierungsTexte.datum(e.frist());
            case ERINNERUNG -> "Erinnerung an Vermittler, neue Frist " + SanierungsTexte.datum(e.frist());
        };
        switch (e.art()) {
            case ERSTINFORMATION -> {
                // Aktionen mit Zustimmung bekommen die Frist erst mit der Aktionsmail.
                if (!m.getAktionstyp().zustimmungNoetig()) {
                    m.setRueckmeldeDatum(e.frist());
                    dienst.status(m, MassnahmeStatus.WEITERGABE_VERTRIEB, "MAIL", text);
                } else {
                    dienst.bemerken(m.getId(), text);
                }
            }
            case AKTIONSMAIL -> {
                m.setRueckmeldeDatum(e.frist());
                dienst.status(m, MassnahmeStatus.WEITERGABE_VERTRIEB, "MAIL", text);
            }
            case ERINNERUNG -> {
                m.setErinnerungDatum(e.frist());
                dienst.bemerken(m.getId(), text);
            }
        }
        m.geaendert(aktuell.kennung());
        massnahmen.save(m);
        audit.ereignis(MassnahmeDienst.OBJEKT, m.getId(), "MAIL_" + e.art().name(), text);
    }

    // ------------------------------------------------------------------ Anlagen (MAIL-03)

    private List<Anlage> aktionsanlagen(Massnahme m, List<String> warnungen) {
        List<Anlage> a = new ArrayList<>();
        String ordner = m.getJahr() + "/" + m.getAktionstyp().anlagenOrdner();
        boolean gbHaupt = m.isSanGewinnbeteiligung();
        boolean gbAlt = m.getVarianten().stream().anyMatch(Variante::isGewinnbeteiligung);
        boolean ohneGbAlt = m.getVarianten().stream().anyMatch(v -> !v.isGewinnbeteiligung());
        if (gbHaupt || gbAlt) {
            datei(a, warnungen, ordner, "Nachtrag-zur-Unterschrift-mit-Gewinnbeteiligung.docx");
        }
        if (!gbHaupt || ohneGbAlt) {
            datei(a, warnungen, ordner, "Nachtrag-zur-Unterschrift-ohne-Gewinnbeteiligung.docx");
        }
        if (gbHaupt || gbAlt) {
            datei(a, warnungen, ordner, "Vollständiger_Text_Gewinnbeteiligung.pdf");
        }
        if (m.getAktionstyp().ibapKlausel()) {
            datei(a, warnungen, ordner, "Vollständiger_Text_der_neuen_Beitragsanpassungsklausel.docx");
            datei(a, warnungen, ordner, "Informationen-zum-neuen-Kfz-Flotten-Rahmenvertrag.pdf");
        }
        if (m.getAktionstyp().sanierung()) {
            a.add(new Anlage("Schadenverlauf_" + m.getRahmenvertrag().getRahmenpolice() + ".pdf", "erzeugt", null,
                    DokumentDienst.pdf(SanierungsTexte.schadenverlaufHtml(m))));
        }
        return a;
    }

    /** Feste Anlage aus {@code <anlagen>/<ordner>/<name>}; {@code ordner} mit „/“ getrennt. */
    private void datei(List<Anlage> a, List<String> warnungen, String ordner, String name) {
        Path p;
        try {
            p = eigenschaften.anlagen();
            for (String teil : ordner.split("/")) {
                p = p.resolve(teil);
            }
            p = p.resolve(name);
        } catch (java.nio.file.InvalidPathException e) {
            p = null; // Dateisystem ohne Unicode-Namen (z. B. Container ohne UTF-8-Locale)
        }
        a.add(new Anlage(name, "Anlagenordner " + ordner, p, null));
    }

    private static String mime(String name) {
        String n = name.toLowerCase();
        if (n.endsWith(".pdf")) {
            return "application/pdf";
        }
        if (n.endsWith(".docx")) {
            return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
        }
        if (n.endsWith(".xlsx")) {
            return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
        }
        return "application/octet-stream";
    }

    /** Excel-Gesamtuebersicht je Vermittler (bisher in MassenMailErstinformation ueber Excel-Automation). */
    static byte[] gesamtuebersicht(List<Massnahme> gruppe, int jahr, Vermittler v) {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet s = wb.createSheet("Gesamtübersicht");
            CellStyle fett = wb.createCellStyle();
            Font f = wb.createFont();
            f.setBold(true);
            fett.setFont(f);
            CellStyle euro = wb.createCellStyle();
            euro.setDataFormat(wb.createDataFormat().getFormat("#,##0 \"€\""));
            CellStyle prozent = wb.createCellStyle();
            prozent.setDataFormat(wb.createDataFormat().getFormat("0.00\" %\""));
            CellStyle datum = wb.createCellStyle();
            datum.setDataFormat(wb.createDataFormat().getFormat("dd.mm.yyyy"));
            Cell titel = s.createRow(0).createCell(0);
            titel.setCellValue("Gesamtübersicht Flottenaktionen " + jahr);
            titel.setCellStyle(fett);
            s.createRow(2).createCell(0).setCellValue("Vermittlernummer");
            s.getRow(2).createCell(1).setCellValue(v.getVermittlerNr() + " " + v.getName());
            s.createRow(3).createCell(0).setCellValue("Stand der Erstellung");
            s.getRow(3).createCell(1).setCellValue(STEMPEL.format(LocalDateTime.now()).replace('_', ' '));
            String[] kopf = {"Rahmenpolice", "Kunden-Nr.", "VN-Name", "Aktion", "JBB", "Umsetzung zum", "Maßnahme",
                    "Zuschlagssatz", "Gesamtergebnis"};
            Row k = s.createRow(5);
            for (int i = 0; i < kopf.length; i++) {
                Cell c = k.createCell(i);
                c.setCellValue(kopf[i]);
                c.setCellStyle(fett);
            }
            int z = 6;
            for (Massnahme m : gruppe.stream().sorted(Comparator.comparing(x -> x.getRahmenvertrag().getKundeName()))
                    .toList()) {
                Row r = s.createRow(z++);
                r.createCell(0).setCellValue(m.getRahmenvertrag().getRahmenpolice());
                r.createCell(1).setCellValue(nn(m.getRahmenvertrag().getKundenNr()));
                r.createCell(2).setCellValue(nn(m.getRahmenvertrag().getKundeName()));
                r.createCell(3).setCellValue(m.getAktionstyp().bezeichnung());
                zahl(r, 4, m.getRentaJbbEinjahr(), euro);
                if (m.getUmsetzungZum() != null) {
                    Cell c = r.createCell(5);
                    c.setCellValue(m.getUmsetzungZum());
                    c.setCellStyle(datum);
                }
                Grund g = m.getAktionstyp().sanierung() ? m.jaGrund(Bereich.SANIERUNG) : m.jaGrund(Bereich.IBAP_UMSETZUNG);
                r.createCell(6).setCellValue(g == null ? "" : g.getText());
                zahl(r, 7, m.getAktionstyp().sanierung() ? m.getSanZuschlag() : m.getIbapuZuschlag(), prozent);
                zahl(r, 8, m.getGesamtergebnis(), euro);
            }
            for (int i = 0; i < kopf.length; i++) {
                s.autoSizeColumn(i);
            }
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void zahl(Row r, int i, BigDecimal w, CellStyle st) {
        if (w != null) {
            Cell c = r.createCell(i);
            c.setCellValue(w.doubleValue());
            c.setCellStyle(st);
        }
    }

    private static String nn(String s) {
        return s == null ? "" : s;
    }

    // ------------------------------------------------------------------ Hilfen

    private List<Massnahme> laden(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new Fehler.Unzulaessig("Bitte mindestens eine Maßnahme auswählen.");
        }
        return massnahmen.findAllById(ids).stream().sorted(Comparator.comparing(Massnahme::getId)).toList();
    }

    private String rueckmeldeAdresse(Aktionsrunde r) {
        return r.getRueckmeldeAdresse() == null || r.getRueckmeldeAdresse().isBlank()
                ? eigenschaften.rueckmeldeAdresse() : r.getRueckmeldeAdresse();
    }

    private String signatur(Massnahme m, Aktionsrunde r) {
        return SanierungsTexte.signatur(m.getSignatur(), m.getSachbearbeiter(), rueckmeldeAdresse(r));
    }

    private String link(Massnahme m, boolean fuerVersand) {
        String basis = eigenschaften.oeffentlicheAdresse().replaceAll("/+$", "");
        if (m.getRueckmeldeToken() != null) {
            return basis + "/#/rueckmeldung/" + m.getRueckmeldeToken();
        }
        return fuerVersand ? null : basis + "/#/rueckmeldung/(wird-beim-Versand-erzeugt)";
    }
}

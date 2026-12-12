package de.flotte.app.reporting;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.springframework.stereotype.Component;

import de.flotte.app.angebot.AnfrageStatus;
import de.flotte.app.reporting.AnbahnungAuswertung.Fall;
import de.flotte.app.reporting.Mappe.Spalte;

/**
 * Excel-Export jeder Dashboard-Ansicht. Die Auswertung der Antragsstrecke folgt dem Layout von
 * {@code modAuswertung.ExportAuswertungExcel} (Blatt „Auswertung“ + „Rohdaten“), die Datenliste den Spalten der
 * Vorlage „VD-RD-Bericht2“ (Blatt „Daten“). Das Sanierungs-Reporting uebernimmt die Blattnamen und Spalten aus
 * modReporting (Übersicht, Datenbasis, Budget, Budgetverwendung, Abweichungsanalyse, Statuszeitreihe, BOT).
 * Die Dateien entstehen zusaetzlich; der heutige Weg ueber Access bleibt unveraendert.
 */
@Component
public class ExcelBerichte {

    private static final DateTimeFormatter ZEIT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss");

    // ------------------------------------------------------------------ Antragsstrecke

    public byte[] anbahnung(AnbahnungAuswertung.Bericht b, List<Fall> faelle, Sicht sicht, String filterText) {
        try (Mappe m = new Mappe()) {
            auswertungsblatt(m, b.matrix(), sicht, filterText);
            datenblatt(m, faelle, sicht, filterText);
            List<List<Object>> gv = new ArrayList<>();
            for (var d : b.gewinnVerlust()) {
                for (var z : d.zeilen()) {
                    gv.add(Arrays.asList(d.titel(), z.merkmal(), z.entschieden(), z.gewonnen(), z.verloren(),
                            z.keineRueckmeldung(), opt(z.trefferquote()), opt(z.volumenGewonnen()),
                            opt(z.volumenVerloren())));
                }
            }
            m.tabelle("Gewinn-Verlust", "Gewinn- und Verlustanalyse", Arrays.asList(filterText),
                    Arrays.asList(Spalte.text("Merkmal", 20), Spalte.text("Ausprägung", 28), Spalte.zahl("Mit Antwort"),
                            Spalte.zahl("Angenommen"), Spalte.zahl("Nicht angenommen"),
                            Spalte.zahl("Keine Rückmeldung"), Spalte.prozent("Trefferquote"),
                            Spalte.euro("Volumen angenommen"), Spalte.euro("Volumen verloren")), gv, Mappe.BLAU);
            if (!b.gruende().isEmpty()) {
                m.tabelle("Gründe", "Gründe für verlorene und nicht abgegebene Angebote", Arrays.asList(filterText),
                        Arrays.asList(Spalte.text("Ergebnis", 24), Spalte.text("Grund", 36), Spalte.zahl("Anzahl"),
                                Spalte.euro("Angebotspreise")),
                        b.gruende().stream().map(g -> List.<Object>of(g.seite(), g.grund(), g.anzahl(),
                                opt(g.volumen()))).toList(), Mappe.BLAU);
            }
            m.tabelle("Offene Anfragen", "Offene Anfragen nach Fälligkeit (Versicherungsbeginn)",
                    Arrays.asList(filterText), vorgangSpalten(sicht), b.faellig().stream().map(v -> zeile(v, sicht)).toList(),
                    Mappe.BLAU);
            return m.bytes();
        }
    }

    /** Blatt „Auswertung“ wie modAuswertung: Zeilen 2 bis 4 Kopf, ab Zeile 5 die Statuszeilen, Spalten B bis M. */
    private void auswertungsblatt(Mappe m, AnbahnungAuswertung.Matrix matrix, Sicht sicht, String filterText) {
        Sheet sh = m.wb.createSheet("Auswertung");
        Row r1 = sh.createRow(0);
        Cell t = r1.createCell(0);
        t.setCellValue("Flottenberechnungen - Auswertung");
        t.setCellStyle(m.stil(null, true, null, false, false, false, (short) 13));
        Cell f = r1.createCell(7);
        f.setCellValue("Filter: " + filterText);
        f.setCellStyle(m.stil(null, false, null, false, false, true, (short) 0));

        XSSFCellStyle kopf = m.wb.createCellStyle();
        XSSFFont weiss = m.wb.createFont();
        weiss.setBold(true);
        weiss.setColor(new XSSFColor(new byte[]{(byte) 255, (byte) 255, (byte) 255}));
        kopf.setFont(weiss);
        kopf.setFillForegroundColor(new XSSFColor(Mappe.BLAU));
        kopf.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        kopf.setAlignment(HorizontalAlignment.CENTER);
        rahmen(kopf);

        Row r2 = sh.createRow(1);
        Row r3 = sh.createRow(2);
        Row r4 = sh.createRow(3);
        for (int c = 0; c <= 12; c++) {
            r2.createCell(c).setCellStyle(kopf);
            r3.createCell(c).setCellStyle(kopf);
            r4.createCell(c).setCellStyle(kopf);
        }
        r2.getCell(1).setCellValue("Neugeschäft");
        r2.getCell(7).setCellValue("Umstellungsangebote WV Bestand");
        sh.addMergedRegion(new CellRangeAddress(1, 1, 1, 6));
        sh.addMergedRegion(new CellRangeAddress(1, 1, 7, 12));
        String[] klassen = {"Unterjährig", "01.01.Folgejahr", "Gesamt"};
        for (int seg = 0; seg < 2; seg++) {
            for (int k = 0; k < 3; k++) {
                int c = 1 + seg * 6 + k * 2;
                r3.getCell(c).setCellValue(klassen[k]);
                sh.addMergedRegion(new CellRangeAddress(2, 2, c, c + 1));
                r4.getCell(c).setCellValue("Anzahl");
                r4.getCell(c + 1).setCellValue("Beitrag (€)");
            }
        }
        int zeile = 4;
        for (var z : matrix.zeilen()) {
            Row row = sh.createRow(zeile);
            byte[] band = zeile % 2 == 1 ? Mappe.HELLBLAU : null; // Excel-Zeile gerade = Index ungerade
            Cell a = row.createCell(0);
            a.setCellValue(z.davon() ? "   - " + z.titel() : z.titel());
            a.setCellStyle(m.stil(null, z.summe(), band, false, true, false, (short) 0));
            for (int i = 0; i < z.zellen().size(); i++) {
                var zelle = z.zellen().get(i);
                Cell an = row.createCell(1 + i * 2);
                an.setCellValue(zelle.anzahl());
                an.setCellStyle(m.stil("0", false, band, false, true, false, (short) 0));
                Cell be = row.createCell(2 + i * 2);
                Mappe.wert(be, sicht.betraege() ? zelle.summe() : null);
                be.setCellStyle(m.stil(Mappe.EURO, false, band, false, true, false, (short) 0));
            }
            zeile++;
        }
        Row hinweis = sh.createRow(zeile + 1);
        Cell h = hinweis.createCell(0);
        h.setCellValue("Nicht zugeordnet (ohne Vorversicherung oder ohne Versicherungsbeginn, wie bisher nicht in der "
                + "Tabelle): " + matrix.ohneZuordnung().anzahl());
        h.setCellStyle(m.stil(null, false, null, false, false, true, (short) 0));
        sh.setColumnWidth(0, 45 * 256);
        for (int c = 1; c <= 12; c++) {
            sh.setColumnWidth(c, 14 * 256);
        }
    }

    private static void rahmen(XSSFCellStyle s) {
        s.setBorderBottom(BorderStyle.THIN);
        s.setBorderTop(BorderStyle.THIN);
        s.setBorderLeft(BorderStyle.THIN);
        s.setBorderRight(BorderStyle.THIN);
    }

    /** Blatt „Daten“ mit den Spalten der Vorlage VD-RD-Bericht2 (Spalten L und N als Werte statt Formeln). */
    private void datenblatt(Mappe m, List<Fall> faelle, Sicht sicht, String filterText) {
        boolean intern = sicht.art() != Sicht.Art.AGENTUR;
        boolean euro = sicht.betraege();
        List<Spalte> sp = new ArrayList<>(Arrays.asList(Spalte.text("VN / Flottenname", 30), Spalte.text("Branche des VN", 18),
                Spalte.text("weitere Information Art / Branche", 20), Spalte.text("Rahmenpolice", 15),
                Spalte.zahl("Anzahl Flottenrisiken"), Spalte.text("Aktueller Status", 22)));
        if (intern) {
            sp.add(Spalte.text("UW", 14));
        }
        if (euro) {
            sp.add(Spalte.euro("Angebotspreis"));
        }
        sp.addAll(Arrays.asList(Spalte.datum("Versicherungsbeginn / Änderungsdatum"),
                Spalte.text("Versicherungsbeginn (unterjährig / Jahresbeginn)", 20), Spalte.text("Vorversicherung", 22),
                Spalte.text("Umstellungsangebot / Neugeschäft", 20), Spalte.text("Name Vermittler", 26),
                Spalte.text("Vermittler-Nr.", 13), Spalte.text("Vertriebs-/Regionaldirektion", 20),
                Spalte.text("Zuständiger Servicebereich", 18), Spalte.text("Makler-Sammelnummer", 14),
                Spalte.text("Vertriebsweg", 18), Spalte.datum("Anfrageeingang am"), Spalte.datum("Erstellt am")));
        record S(AnfrageStatus s, String text) {
        }
        List<S> statusSpalten = Arrays.asList(new S(AnfrageStatus.DATEN_ANGEFORDERT, "Fehlende Daten angefordert"),
                new S(AnfrageStatus.ABGABE_ABGELEHNT, "Angebotsabgabe abgelehnt"),
                new S(AnfrageStatus.ANGEBOT_ABGEGEBEN, "Angebot abgegeben"),
                new S(AnfrageStatus.ANGENOMMEN, "Angebot angenommen"),
                new S(AnfrageStatus.NICHT_ANGENOMMEN, "Angebot nicht angenommen"),
                new S(AnfrageStatus.KEINE_RUECKMELDUNG, "keine Rückmeldung"));
        for (S s : statusSpalten) {
            sp.add(Spalte.datum(s.text() + " am"));
            if (intern) {
                sp.add(Spalte.text(s.text() + " von", 12));
            }
        }
        sp.add(Spalte.datum("Weiterleitung der Unterlagen an KU bei Angebot angenommen"));
        if (intern) {
            sp.add(Spalte.text("Grund (verloren / abgelehnt)", 28));
            sp.add(Spalte.text("Bemerkung", 40));
        }
        List<List<Object>> zeilen = new ArrayList<>();
        for (Fall f : faelle) {
            var a = f.a();
            var v = f.v();
            List<Object> z = new ArrayList<>(Arrays.asList(a.getFlottenname(), n(a.getBranche()), n(a.getBrancheInfo()),
                    a.getRahmenpolice(), n(a.getAnzahlFlottenrisiken()), a.getStatus().excelText().trim()));
            if (intern) {
                z.add(a.getZustaendig() == null ? "" : a.getZustaendig().getKennung());
            }
            if (euro) {
                z.add(n(a.getAngebotspreis()));
            }
            LocalDate b = a.getVersicherungsbeginn();
            z.add(n(b));
            z.add(b == null ? "" : (f.beginn() == Merkmale.Beginn.JAHRESBEGINN ? "Jahresbeginn " : "Unterjährig ")
                    + b.getYear());
            z.add(n(a.getVorversicherer()));
            z.add(switch (f.segment()) {
                case NEU -> "Neugeschäft";
                case UMSTELLUNG -> "Umstellungsangebot";
                case OFFEN -> "nicht zugeordnet";
            });
            z.add(v == null ? "" : v.getName());
            z.add(v == null ? "" : v.getVermittlerNr());
            z.add(v == null ? "" : n(v.getOrganisationseinheit()));
            z.add(v == null ? "" : n(v.getServicebereich()));
            z.add(v == null ? "" : n(v.getMaklersammelnummer()));
            z.add(Merkmale.vertriebsweg(v));
            z.add(n(a.getEingangsdatum()));
            z.add(a.getAngelegtAm() == null ? "" : a.getAngelegtAm().toLocalDate());
            for (S s : statusSpalten) {
                LocalDateTime t = f.erstmals().get(s.s());
                z.add(t == null ? "" : t.toLocalDate());
                if (intern) {
                    z.add(n(f.erstmalsVon().get(s.s())));
                }
            }
            z.add(n(a.getWeiterleitungKuAm()));
            if (intern) {
                z.add(a.getErgebnisGrund() == null ? "" : a.getErgebnisGrund().bezeichnung());
                z.add(n(a.getBemerkungIntern()));
            }
            zeilen.add(z);
        }
        Sheet sh = m.tabelle("Daten", "Angebotsdatei Flotte ab 10 Fahrzeuge",
                Arrays.asList("Filter: " + filterText, "Erstellt am: " + LocalDateTime.now().format(ZEIT)), sp, zeilen,
                Mappe.BLAU);
        sh.setZoom(90);
    }

    private static Object n(Object o) {
        return o == null ? "" : o;
    }

    private static Object opt(Object o) {
        return o;
    }

    private static List<Spalte> vorgangSpalten(Sicht sicht) {
        List<Spalte> s = new ArrayList<>(Arrays.asList(Spalte.text("Rahmenpolice", 15), Spalte.text("VN / Flottenname", 30),
                Spalte.text("Vermittler", 32), Spalte.text("RD/VD", 18), Spalte.text("Vertriebsweg", 18),
                Spalte.text("Status", 22), Spalte.datum("Eingang"), Spalte.datum("Versicherungsbeginn"),
                Spalte.zahl("Tage bis Beginn"), Spalte.zahl("Wartet seit (Tagen)"), Spalte.text("Nächster Schritt", 22),
                Spalte.text("Segment", 22), Spalte.text("Branche", 18), Spalte.zahl("Fahrzeuge")));
        if (sicht.betraege()) {
            s.add(Spalte.euro("Angebotspreis"));
        }
        if (sicht.quoten()) {
            s.add(Spalte.text("Grund", 28));
        }
        return s;
    }

    private static List<Object> zeile(AnbahnungAuswertung.Vorgang v, Sicht sicht) {
        List<Object> z = new ArrayList<>(java.util.Arrays.asList(v.rahmenpolice(), v.flottenname(), v.vermittler(),
                v.organisation(), v.vertriebsweg(), v.status(), v.eingang(), v.beginn(), v.tageBisBeginn(),
                v.wartetTage(), v.naechsterSchritt(), v.segment(), v.branche(), v.fahrzeuge()));
        if (sicht.betraege()) {
            z.add(v.angebotspreis());
        }
        if (sicht.quoten()) {
            z.add(v.grund());
        }
        return z;
    }

    /** Liste hinter einer Zahl (Drilldown) der Antragsstrecke. */
    public byte[] anbahnungListe(List<AnbahnungAuswertung.Vorgang> l, Sicht sicht, String titel, String filterText) {
        try (Mappe m = new Mappe()) {
            List<Spalte> sp = vorgangSpalten(sicht);
            m.tabelle("Anfragen", titel, Arrays.asList(filterText, "Erstellt am: " + LocalDateTime.now().format(ZEIT)), sp,
                    l.stream().map(v -> zeile(v, sicht)).toList(), Mappe.BLAU);
            return m.bytes();
        }
    }

    // ------------------------------------------------------------------ Sanierung

    public byte[] sanierung(SanierungAuswertung.Bericht b, List<SanierungAuswertung.Vorgang> alle, Sicht sicht,
                            String filterText) {
        boolean euro = sicht.betraege();
        try (Mappe m = new Mappe()) {
            List<List<Object>> ueb = new ArrayList<>();
            for (var k : b.kacheln()) {
                ueb.add(java.util.Arrays.asList(k.titel(), k.wert(), k.einheit().equals("euro") ? "€"
                        : k.einheit().equals("prozent") ? "%" : "", k.unterzeile()));
            }
            Sheet ue = m.tabelle("Übersicht", "Reporting Sanierung / iBAP " + b.filter().jahr(),
                    Arrays.asList(filterText, "Sicht: " + sicht.bezeichnung(),
                            "Erstellt am: " + LocalDateTime.now().format(ZEIT)),
                    Arrays.asList(Spalte.text("Kennzahl", 28), new Spalte("Wert", "#,##0.##", 16),
                            Spalte.text("Einheit", 8), Spalte.text("Erläuterung", 50)), ueb, Mappe.VIOLETT);
            ue.setColumnWidth(3, 50 * 256);
            List<Spalte> aktSp = new ArrayList<>(Arrays.asList(Spalte.text("Aktion", 40), Spalte.zahl("Anzahl"),
                    Spalte.zahl("In Vorbereitung"), Spalte.zahl("Beim Vermittler"), Spalte.zahl("Entschieden"),
                    Spalte.zahl("Kündigungen")));
            if (euro) {
                aktSp.addAll(Arrays.asList(Spalte.euro("JBB"), Spalte.euro("Mehrbeitrag"), Spalte.euro("Gesamtergebnis")));
            }
            m.tabelle("Je Aktion", "Maßnahmen je Aktion", Arrays.asList(filterText), aktSp, b.jeAktion().stream()
                    .map(a -> {
                        List<Object> z = new ArrayList<>(Arrays.asList(a.aktion(), a.anzahl(), a.offen(), a.beimVermittler(),
                                a.entschieden(), a.kuendigungen()));
                        if (euro) {
                            z.addAll(java.util.Arrays.asList(a.jbb(), a.mehrbeitrag(), a.gesamtergebnis()));
                        }
                        return z;
                    }).toList(), Mappe.VIOLETT);
            m.tabelle("Datenbasis", "Maßnahmen", Arrays.asList(filterText), sanierungSpalten(sicht),
                    alle.stream().map(v -> sanierungZeile(v, sicht)).toList(), Mappe.VIOLETT);
            m.tabelle("Offene Vorgänge", "Offene Maßnahmen nach Frist", Arrays.asList(filterText), sanierungSpalten(sicht),
                    b.offen().stream().map(v -> sanierungZeile(v, sicht)).toList(), Mappe.VIOLETT);
            List<Spalte> zs = new ArrayList<>(Arrays.asList(Spalte.datum("Woche bis")));
            b.statusReihenfolge().forEach(s -> zs.add(Spalte.zahl(s)));
            m.tabelle("Statuszeitreihe", "Stand der Maßnahmen je Woche", Arrays.asList(filterText), zs,
                    b.zeitreihe().stream().map(z -> {
                        List<Object> r = new ArrayList<>(Arrays.asList(z.datum()));
                        b.statusReihenfolge().forEach(s -> r.add(z.jeStatus().getOrDefault(s, 0L)));
                        return r;
                    }).toList(), Mappe.VIOLETT);
            if (!b.budget().isEmpty()) {
                m.tabelle("Budget", "Budget und Budgetverwendung", Arrays.asList(filterText),
                        Arrays.asList(Spalte.text("Vertriebsweg", 22), Spalte.text("Budgeteinheit", 26),
                                Spalte.text("Budgetart", 28), Spalte.euro("Budgetrahmen"), Spalte.euro("Budgetverbrauch"),
                                Spalte.euro("Restbudget"), Spalte.prozent("Verbrauchsquote"),
                                Spalte.zahl("Maßnahmen")),
                        b.budget().stream().map(z -> java.util.Arrays.<Object>asList(z.vertriebsweg(), z.einheit(),
                                z.art(), z.rahmen(), z.verbrauch(), z.rest(), z.quote(), z.massnahmen())).toList(),
                        Mappe.VIOLETT);
            }
            if (!b.abweichungen().isEmpty() || !b.abweichungsgruende().isEmpty()) {
                m.tabelle("Abweichungsanalyse", "Abweichung vom ursprünglich erwarteten Ergebnis", Arrays.asList(filterText),
                        Arrays.asList(Spalte.text("Rahmenpolice", 15), Spalte.text("VN", 30), Spalte.text("Sachbearbeiter", 20),
                                Spalte.euro("Ursprüngliche Erwartung"), Spalte.euro("Gesamtergebnis"),
                                Spalte.euro("Abweichung"), Spalte.text("Richtung", 10), Spalte.text("Gründe", 60)),
                        b.abweichungen().stream().map(z -> java.util.Arrays.<Object>asList(z.rahmenpolice(), z.kunde(),
                                z.sachbearbeiter(), z.erwartung(), z.gesamtergebnis(), z.abweichung(), z.richtung(),
                                String.join("; ", z.gruende()))).toList(), Mappe.VIOLETT);
                m.tabelle("Abweichungsgründe", "Summe je Abweichungsgrund", Arrays.asList(filterText),
                        Arrays.asList(Spalte.text("Grund", 30), Spalte.zahl("Anzahl"), Spalte.euro("Betrag")),
                        b.abweichungsgruende().stream().map(g -> List.<Object>of(g.grund(), g.anzahl(), g.betrag()))
                                .toList(), Mappe.VIOLETT);
            }
            var rq = b.rueckmeldungen();
            List<List<Object>> rz = new ArrayList<>();
            rz.add(java.util.Arrays.asList("Angeschrieben (Aktionen mit Zustimmung)", rq.angeschrieben()));
            rz.add(java.util.Arrays.asList("Mit Antwort", rq.mitAntwort()));
            if (rq.quote() != null) {
                rz.add(java.util.Arrays.asList("Rückmeldequote %", rq.quote()));
            }
            rz.add(java.util.Arrays.asList("Frist abgelaufen ohne Antwort", rq.ueberfaellig()));
            rq.jeAntwort().forEach(a -> rz.add(java.util.Arrays.asList("Antwort: " + a.text(), a.anzahl())));
            rq.jeWeg().forEach(a -> rz.add(java.util.Arrays.asList("Weg: " + a.text(), a.anzahl())));
            b.kuendigungen().forEach(a -> rz.add(java.util.Arrays.asList("Kündigung " + a.text(), a.anzahl())));
            m.tabelle("Rückmeldungen", "Rückmeldungen und Kündigungen", Arrays.asList(filterText),
                    Arrays.asList(Spalte.text("Kennzahl", 45), new Spalte("Wert", "#,##0.#", 12)), rz, Mappe.VIOLETT);
            if (b.bot() != null) {
                List<List<Object>> bz = new ArrayList<>();
                b.bot().jeStatus().forEach(a -> bz.add(java.util.Arrays.asList(a.text(), a.anzahl())));
                bz.add(java.util.Arrays.asList("Entschieden, noch nicht im Host umgesetzt", b.bot().wartend()));
                bz.add(java.util.Arrays.asList("Letzte Rückmeldung des Bots",
                        b.bot().letzteRueckmeldung() == null ? "" : b.bot().letzteRueckmeldung().format(ZEIT)));
                m.tabelle("BOT", "Stand der Übergabe an Bot Sandra / Host", Arrays.asList(filterText),
                        Arrays.asList(Spalte.text("Stand", 45), Spalte.text("Anzahl", 20)), bz, Mappe.VIOLETT);
            }
            return m.bytes();
        }
    }

    private static List<Spalte> sanierungSpalten(Sicht sicht) {
        List<Spalte> s = new ArrayList<>(Arrays.asList(Spalte.text("Rahmenpolice", 15), Spalte.text("VN", 30),
                Spalte.text("Vermittler", 32), Spalte.text("RD/VD", 18), Spalte.text("Vertriebsweg", 18),
                Spalte.text("Aktion", 36), Spalte.text("Fachlicher Status", 16), Spalte.datum("Frist"),
                Spalte.text("Antwort", 34), Spalte.text("Kündigung", 10), Spalte.datum("Umsetzung zum")));
        if (sicht.art() != Sicht.Art.AGENTUR) {
            s.add(Spalte.text("Sachbearbeiter", 20));
        }
        if (sicht.betraege()) {
            s.addAll(Arrays.asList(Spalte.euro("Jahresbeitrag JBB"), Spalte.euro("Gesamtergebnis"),
                    Spalte.euro("Ursprüngliche Erwartung"), Spalte.euro("Budgetverbrauch")));
        }
        return s;
    }

    private static List<Object> sanierungZeile(SanierungAuswertung.Vorgang v, Sicht sicht) {
        List<Object> z = new ArrayList<>(java.util.Arrays.asList(v.rahmenpolice(), v.kunde(), v.vermittler(),
                v.organisation(), v.vertriebsweg(), v.aktion(), v.status(), v.frist(), v.antwort(),
                v.kuendigung() ? "ja" : "", v.umsetzungZum()));
        if (sicht.art() != Sicht.Art.AGENTUR) {
            z.add(v.sachbearbeiter());
        }
        if (sicht.betraege()) {
            z.addAll(java.util.Arrays.asList(v.jbb(), v.gesamtergebnis(), v.erwartung(), v.budget()));
        }
        return z;
    }

    public byte[] sanierungListe(List<SanierungAuswertung.Vorgang> l, Sicht sicht, String titel, String filterText) {
        try (Mappe m = new Mappe()) {
            m.tabelle("Maßnahmen", titel, Arrays.asList(filterText, "Erstellt am: " + LocalDateTime.now().format(ZEIT)),
                    sanierungSpalten(sicht), l.stream().map(v -> sanierungZeile(v, sicht)).toList(), Mappe.VIOLETT);
            return m.bytes();
        }
    }

    static String text(Map<String, String> filter) {
        StringBuilder s = new StringBuilder();
        filter.forEach((k, v) -> {
            if (v != null && !v.isBlank()) {
                s.append(s.isEmpty() ? "" : " · ").append(k).append(": ").append(v);
            }
        });
        return s.isEmpty() ? "ohne Filter" : s.toString();
    }
}

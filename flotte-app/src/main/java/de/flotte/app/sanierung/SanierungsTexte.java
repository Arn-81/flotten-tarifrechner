package de.flotte.app.sanierung;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

import de.flotte.app.plattform.Benutzer;
import de.flotte.app.stammdaten.Rahmenvertrag;
import de.flotte.app.stammdaten.Vermittler;
import de.flotte.app.stammdaten.Vertriebsweg;

/**
 * Mailtexte der Flottenaktion (bisher Mail2026, MassenMailErstinformation und Mailsignatur). Die Saetze sind aus dem
 * Altsystem uebernommen; neu ist nur der Absatz mit dem persoenlichen Rueckmelde-Link.
 */
final class SanierungsTexte {

    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final String TABELLE = "border-collapse:collapse;font-family:Arial,Helvetica,sans-serif;"
            + "font-size:10pt;border:1px solid #d3d3d3;";
    private static final String TH = "text-align:right;background-color:#f0f0f0;border:1px solid #d3d3d3;width:100px;";
    private static final String TD_L = "border:1px solid #d3d3d3;text-align:left;width:275px;";
    private static final String TD_R = "border:1px solid #d3d3d3;text-align:right;width:100px;";

    private SanierungsTexte() {
    }

    /** Daten, die ein Mailtext braucht. */
    record Kontext(Massnahme m, LocalDate hauptfaelligkeit, LocalDate frist, String rueckmeldeAdresse, String link,
                   LocalDate urspruenglichesMailDatum) {
        Rahmenvertrag rv() {
            return m.getRahmenvertrag();
        }

        Vermittler vermittler() {
            return rv().getVermittler();
        }
    }

    // ------------------------------------------------------------------ Betreff (bisher je Aktion fest im Code)

    static String betreffAktionsmail(Massnahme m, LocalDate hf) {
        String rv = "Kfz-Flotten-Rahmenvertrag Nr. " + m.getRahmenvertrag().getRahmenpolice() + " / "
                + m.getRahmenvertrag().getKundeName();
        return switch (m.getAktionstyp().mailart()) {
            case EINFUEHRUNG_IBAP -> "Umstellung " + rv;
            case NUR_SANIERUNG -> "Sanierung " + rv + " zum " + datum(hf);
            case SANIERUNG_MIT_IBAP -> "Sanierung und Umstellung " + rv + " zum " + datum(hf);
        };
    }

    static String betreffErinnerung(Massnahme m) {
        return "Erinnerung: Kfz-Flotten-Rahmenvertrag Nr. " + m.getRahmenvertrag().getRahmenpolice() + " / "
                + m.getRahmenvertrag().getKundeName();
    }

    static String betreffErstinformation(int jahr, Vermittler v) {
        return "Gesamtübersicht Flottenaktionen " + jahr + " - Agentur " + v.getVermittlerNr();
    }

    // ------------------------------------------------------------------ Aktionsmail (Aktion 1, 2, 3)

    static String aktionsmail(Kontext k, String signatur) {
        Massnahme m = k.m();
        StringBuilder h = start(anrede(k.vermittler()));
        boolean makler = makler(k.vermittler());
        boolean alternativen = !m.getVarianten().isEmpty();
        boolean gbAngebot = m.isSanGewinnbeteiligung();
        boolean gbAuswahl = gbAngebot || m.getVarianten().stream().anyMatch(Variante::isGewinnbeteiligung);
        String hf = datum(k.hauptfaelligkeit());
        switch (m.getAktionstyp().mailart()) {
            case NUR_SANIERUNG, SANIERUNG_MIT_IBAP -> {
                absatz(h, "Auf Basis der aktuellen Schadenentwicklung im Kfz-Flotten-Rahmenvertrag des oben genannten "
                        + "Kunden ist eine Beitragsanpassung erforderlich. Zur nächsten Hauptfälligkeit am " + hf
                        + " nehmen wir daher eine Anpassung des Beitrags"
                        + (gbAngebot ? " in Verbindung mit der Einführung einer aktuellen Gewinnbeteiligungsvereinbarung"
                        : "") + " vor.");
                absatz(h, alternativen ? "Anbei erhalten Sie unser Angebot sowie mögliche Alternativen:"
                        : "Anbei erhalten Sie unser Angebot:");
                h.append(angebotstabelle(m));
                boolean mitIbap = m.getAktionstyp().mailart() == Aktionstyp.Mailart.SANIERUNG_MIT_IBAP;
                if (mitIbap) {
                    absatzIbapUmstellung(h, "Im Zuge der Anpassung stellen wir den Kfz-Flotten-Rahmenvertrag");
                }
                absatz(h, "Wir bitten Sie, die Zustimmung des Kunden zu" + (mitIbap ? "r" : " der")
                        + " erforderlichen Anpassung über die Unterschrift auf dem entsprechenden Nachtrag einzuholen.");
                if (alternativen) {
                    absatz(h, "Sofern eine der Alternativen gewählt werden soll, nutzen Sie bitte den jeweils dafür "
                            + "vorgesehenen Nachtrag.");
                }
                if (makler) {
                    absatz(h, "Alternativ kann die Unterzeichnung im Rahmen des bestehenden Maklermandats erfolgen.");
                }
                // Bei „Sanierung mit Einfuehrung iBAP“ hat das Altsystem den Kuendigungssatz bewusst weggelassen.
                if (!mitIbap) {
                    absatz(h, "Stimmt der Kunde einer Anpassung des Beitrags nicht zu, werden wir den "
                            + "Kfz-Flotten-Rahmenvertrag zur nächsten Hauptfälligkeit am " + hf + " kündigen.");
                }
                fristAbsatz(h, k.frist(), k.rueckmeldeAdresse());
                linkAbsatz(h, k.link());
                zwischen(h, "Unterlagen für den Kunden");
                absatz(h, "Bitte leiten Sie dem Kunden folgende Unterlagen weiter:");
                List<String> u = new ArrayList<>();
                if (mitIbap) {
                    u.add("Vollständiger Text der neuen Beitragsanpassungsklausel");
                }
                u.add("Nachtrag zur Unterschrift");
                if (gbAuswahl) {
                    u.add("Vollständiger Text zur Gewinnbeteiligung");
                }
                liste(h, u);
                String ergaenzend = mitIbap ? "Ergänzend erhalten Sie die Argumentationshilfe &quot;Informationen zum "
                        + "neuen Kfz-Flotten-Rahmenvertrag&quot; sowie eine Übersicht zum Schadenverlauf."
                        : "Ergänzend erhalten Sie eine Übersicht zum Schadenverlauf.";
                if (makler) {
                    absatzRoh(h, ergaenzend);
                } else {
                    absatzRoh(h, ergaenzend.substring(0, ergaenzend.length() - 1) + ". Bitte beachten Sie folgenden "
                            + "Hinweis:");
                    absatz(h, "Die Darstellung im Anhang bezieht sich ausschließlich auf den Kfz-Flotten-Rahmenvertrag. "
                            + "Abweichungen zur Rentaauskunft im Host können entstehen, da dort alle Kfz-Versicherungen "
                            + "des Kunden berücksichtigt werden.");
                }
            }
            case EINFUEHRUNG_IBAP -> {
                absatzIbapUmstellung(h, gbAngebot
                        ? "Wir werden den Kfz-Flotten-Rahmenvertrag|, in Verbindung mit der Einführung einer aktuellen "
                        + "Gewinnbeteiligungsvereinbarung" : "Wir werden den Kfz-Flotten-Rahmenvertrag");
                absatz(h, "Wir bitten Sie, die Zustimmung des Kunden zur Aktualisierung des Vertrags über die "
                        + "Unterschrift auf dem beigefügten Nachtrag einzuholen.");
                if (makler) {
                    absatz(h, "Alternativ kann die Unterzeichnung im Rahmen des bestehenden Maklermandats erfolgen.");
                }
                absatz(h, "Stimmt der Kunde der Aktualisierung nicht zu, werden wir den Kfz-Flotten-Rahmenvertrag zur "
                        + "nächsten Hauptfälligkeit am " + hf + " kündigen.");
                fristAbsatz(h, k.frist(), k.rueckmeldeAdresse());
                linkAbsatz(h, k.link());
                zwischen(h, "Unterlagen für den Kunden");
                absatz(h, "Bitte leiten Sie dem Kunden folgende Unterlagen weiter:");
                List<String> u = new ArrayList<>(List.of("Vollständiger Text der neuen Beitragsanpassungsklausel",
                        "Nachtrag zur Unterschrift"));
                if (gbAngebot) {
                    u.add("Vollständiger Text zur Gewinnbeteiligung");
                }
                liste(h, u);
                absatzRoh(h, "Ergänzend erhalten Sie die Argumentationshilfe &quot;Informationen zum neuen "
                        + "Kfz-Flotten-Rahmenvertrag&quot;.");
                if (positiv(m.getIbapuZuschlag())) {
                    absatz(h, "Wir werden zum Kfz-Flotten-Rahmenvertrag Nr. " + k.rv().getRahmenpolice()
                            + " und für die hierüber versicherten Fahrzeuge zur nächsten Hauptfälligkeit am " + hf
                            + " erstmals eine Beitragsanpassung im Rahmen der iBAP in Höhe von "
                            + prozent(m.getIbapuZuschlag()) + " umsetzen. Über die angepassten Beiträge informieren wir "
                            + "den Kunden rechtzeitig, spätestens einen Monat vor Hauptfälligkeit.");
                }
            }
        }
        absatz(h, "Bei Fragen oder Abstimmungsbedarf sind wir jederzeit gerne für Sie da.");
        return ende(h, signatur);
    }

    private static void absatzIbapUmstellung(StringBuilder h, String anfang) {
        String[] t = anfang.split("\\|", 2);
        absatz(h, t[0] + " auf die aktuellen Allgemeinen Bedingungen (AKB) um"
                + (t[0].startsWith("Wir werden") ? "stellen" : "") + ", die ebenfalls eine schaden- und "
                + "inflationsbedingte Beitragsanpassungsklausel (iBAP) beinhalten" + (t.length > 1 ? t[1] : "") + ".");
        absatz(h, "Für den Kunden bedeutet das zusätzliche Sicherheit: Sofern sich Unterschiede zum bisherigen "
                + "Deckungsumfang ergeben, gelten automatisch die jeweils vorteilhafteren Regelungen "
                + "(Besserstellungsgarantie). Damit ist gewährleistet, dass durchgehend der bestmögliche "
                + "Versicherungsschutz besteht.");
    }

    // ------------------------------------------------------------------ Erinnerung

    static String erinnerung(Kontext k, String signatur) {
        StringBuilder h = start(anrede(k.vermittler()));
        absatzRoh(h, "Mit E-Mail vom " + datum(k.urspruenglichesMailDatum()) + " haben wir Ihnen den Nachtrag zum "
                + "Kfz-Flotten-Rahmenvertrag für den im Betreff genannten Kunden zur Verfügung gestellt.<br>"
                + "Bisher liegt uns der unterschriebene Nachtrag leider noch nicht vor.");
        absatz(h, "Wir bitten Sie, die Zustimmung Ihres Kunden zur Anpassung des Kfz-Flotten-Rahmenvertrags über die "
                + "Unterschrift auf dem bereits übersandten Nachtrag einzuholen.");
        absatz(h, "Sollten wir keinen unterschriebenen Nachtrag erhalten, werden wir den Kfz-Flotten-Rahmenvertrag zur "
                + "nächsten Hauptfälligkeit am " + datum(k.hauptfaelligkeit()) + " kündigen.");
        fristAbsatz(h, k.frist(), k.rueckmeldeAdresse());
        linkAbsatz(h, k.link());
        absatz(h, "Sollten Sie den Nachtrag bereits an uns übermittelt haben, betrachten Sie diese Nachricht bitte als "
                + "gegenstandslos.");
        zwischen(h, "Bitte beachten Sie außerdem:");
        absatz(h, "Sofern nach einer ausgesprochenen Kündigung bis zum Ablauf der Hauptfälligkeit noch eine Zustimmung "
                + "eingeht, nehmen wir die Kündigung selbstverständlich zurück und führen den Vertrag fort. "
                + "Voraussetzung hierfür ist der Eingang des unterschriebenen Nachtrags.");
        absatz(h, "Bei Fragen oder Abstimmungsbedarf sind wir jederzeit gerne für Sie da.");
        return ende(h, signatur);
    }

    // ------------------------------------------------------------------ Erstinformation (je Vermittler)

    static String erstinformation(Vermittler v, int jahr, boolean sanierungDabei, String signatur) {
        StringBuilder h = start(anrede(v));
        absatz(h, "heute informieren wir Sie über Kunden mit Kfz-Flottenrahmenpolicen, bei denen wir im Rahmen der "
                + "diesjährigen Flottenaktionen eine Beitragsanpassung aufgrund der Anpassungsklausel (iBAP) oder im "
                + "Rahmen einer Sanierung durchführen.");
        absatz(h, "Eine Gesamtübersicht der betroffenen Kundenverbindungen finden Sie im beigefügten Excel-Anhang.");
        zwischen(h, "Informationen zur Gesamtübersicht");
        absatz(h, "Zu Kunden, bei denen eine individuelle Sanierung erforderlich ist, kann die Sanierungsmaßnahme neben "
                + "einer Beitragsanpassung auch weitere Maßnahmen, wie beispielsweise eine Anpassung der "
                + "Selbstbeteiligung, umfassen.");
        absatz(h, "Das Gesamtergebnis in Euro berücksichtigt immer alle Sanierungsmaßnahmen. Es berücksichtigt also "
                + "nicht nur den Mehrbeitrag aus einer Beitragsanpassung, sondern gegebenenfalls auch die Wirkung einer "
                + "ergänzenden Maßnahme.");
        if (sanierungDabei) {
            zwischen(h, "Weitere Informationen zu Sanierungskunden");
            absatz(h, "In Kürze stellen wir Ihnen für jede Kundenverbindung, bei der eine Sanierung oder die Einführung "
                    + "beziehungsweise Umstellung auf die aktuelle Beitragsanpassungsklausel erforderlich ist, alle "
                    + "weiteren Informationen und Unterlagen in einer separaten E-Mail zur Verfügung.");
            absatz(h, "Zu Ihrer Unterstützung bei Kundengesprächen finden Sie hier beigefügt einen Flyer, der notwendige "
                    + "Anpassungen, insbesondere vor dem Hintergrund der anhaltenden Steigerungen der Schadenkosten, "
                    + "transparent darstellt und erläutert.");
        }
        zwischen(h, "Weitere Informationen zur Beitragsanpassung (iBAP)");
        absatzRoh(h, "Kundenverbindungen, bei denen eine Beitragsanpassung umgesetzt wird, erhalten rechtzeitig vor der "
                + "Hauptfälligkeit die &bdquo;<em>Beitragsinformation für Ihre Fahrzeugflotte</em>&ldquo;. Ein Muster "
                + "für ein solches iBAP-Ankündigungsschreiben haben wir Ihnen beigefügt.");
        zwischen(h, "Änderung der Selbstbeteiligungssätze");
        absatz(h, "Mittels einer Änderung der vereinbarten Selbstbeteiligungssätze können Sie die für Ihre Kunden hier "
                + "mitgeteilten Anpassungen noch verändern. Dies gilt sowohl für Sanierungen als auch für Kunden mit "
                + "einer automatisierten Anpassung (iBAP) und bedarf der Zustimmung durch den Kunden.");
        absatz(h, "Bitte gehen Sie zur Ermittlung der Wirkung einer Veränderung der Selbstbeteiligungssätze auf Ihren "
                + "Underwriter zu.");
        if (v.getInkassoart() != null && v.getInkassoart().toLowerCase(Locale.ROOT).contains("vermittler")) {
            zwischen(h, "Hinweis zum Vermittlerinkasso");
            absatz(h, "Bei Vermittlern mit Vermittlerinkasso erhält dieses Schreiben der betreuende Vermittler.");
        }
        return ende(h, signatur);
    }

    // ------------------------------------------------------------------ Angebotstabelle

    /** Hauptvorschlag und Alternativen nebeneinander; leere Zeilen entfallen (wie im Altsystem). */
    static String angebotstabelle(Massnahme m) {
        List<Variante> alt = m.getVarianten();
        StringBuilder t = new StringBuilder("<table style='" + TABELLE + "' cellpadding='4'><thead><tr>"
                + "<th style='border:none;background-color:white;width:275px;'></th><th style='" + TH + "'>Angebot</th>");
        for (Variante v : alt) {
            t.append("<th style='").append(TH).append("'>Alternative ").append(v.getNummer()).append("</th>");
        }
        t.append("</tr></thead><tbody>");
        BigDecimal haupt = m.getAktionstyp().sanierung() ? m.getSanZuschlag() : m.getIbapuZuschlag();
        zeile(t, "Beitragsanpassung in %", prozent(haupt), alt, v -> prozent(v.getZuschlag()));
        zeile(t, "Kraftfahrt-Haftpflicht Selbstbeteiligung", euro(m.getSanKhSb()), alt, v -> euro(v.getKhSb()));
        zeile(t, "Vollkasko Selbstbeteiligung", euro(m.getSanVkSb()), alt, v -> euro(v.getVkSb()));
        zeile(t, "Teilkasko Selbstbeteiligung", euro(m.getSanTkSb()), alt, v -> euro(v.getTkSb()));
        boolean gb = m.isSanGewinnbeteiligung() || alt.stream().anyMatch(Variante::isGewinnbeteiligung);
        if (gb) {
            zeile(t, "Gewinnbeteiligung", m.isSanGewinnbeteiligung() ? "ja" : "nein", alt,
                    v -> v.isGewinnbeteiligung() ? "ja" : "nein");
        }
        return t.append("</tbody></table><br>").toString();
    }

    private static void zeile(StringBuilder t, String titel, String haupt, List<Variante> alt,
                              Function<Variante, String> wert) {
        boolean belegt = !haupt.isEmpty() || alt.stream().anyMatch(v -> !wert.apply(v).isEmpty());
        if (!belegt) {
            return;
        }
        t.append("<tr><td style='").append(TD_L).append("'>").append(esc(titel)).append("</td><td style='")
                .append(TD_R).append("'>").append(esc(haupt)).append("</td>");
        for (Variante v : alt) {
            t.append("<td style='").append(TD_R).append("'>").append(esc(wert.apply(v))).append("</td>");
        }
        t.append("</tr>");
    }

    // ------------------------------------------------------------------ Schadenverlauf (Anlage als PDF)

    static String schadenverlaufHtml(Massnahme m) {
        Rahmenvertrag rv = m.getRahmenvertrag();
        StringBuilder h = new StringBuilder("<html><head><style>body{font-family:sans-serif;font-size:10pt;}"
                + "table{border-collapse:collapse;margin-top:12px;}td,th{border:1px solid #999;padding:4px 8px;}"
                + "th{background:#eee;text-align:left;}td.z{text-align:right;}</style></head><body>");
        h.append("<h2>Übersicht zum Schadenverlauf</h2><p>Kfz-Flotten-Rahmenvertrag Nr. ").append(esc(rv.getRahmenpolice()))
                .append("<br/>").append(esc(rv.getKundeName())).append("</p><table><tr><th>Kennzahl</th><th>Mehrjährig")
                .append(m.getRentaSqMehrjahreJahre() == null ? "" : " (" + esc(m.getRentaSqMehrjahreJahre()) + ")")
                .append("</th><th>Ein Jahr").append(m.getRentaBezugsjahr() == null ? "" : " (" + m.getRentaBezugsjahr() + ")")
                .append("</th></tr>");
        renta(h, "Schadenquote", prozent(m.getRentaSqMehrjahre()), prozent(m.getRentaSqEinjahr()));
        renta(h, "Schadenaufwand", euro(m.getRentaAufwandMehrjahre()), euro(m.getRentaAufwandEinjahr()));
        renta(h, "Verdienter Beitrag", euro(m.getRentaVbMehrjahre()), euro(m.getRentaVbEinjahr()));
        renta(h, "Jahresbruttobeitrag", "", euro(m.getRentaJbbEinjahr()));
        h.append("</table><p style='font-size:8pt;color:#555'>Die Darstellung bezieht sich ausschließlich auf den "
                + "Kfz-Flotten-Rahmenvertrag.</p></body></html>");
        return h.toString();
    }

    private static void renta(StringBuilder h, String titel, String a, String b) {
        h.append("<tr><td>").append(esc(titel)).append("</td><td class='z'>").append(esc(a))
                .append("</td><td class='z'>").append(esc(b)).append("</td></tr>");
    }

    // ------------------------------------------------------------------ Signatur (bisher Mailsignatur)

    static String signatur(Massnahme.Signatur art, Benutzer sb, String teamAdresse) {
        StringBuilder s = new StringBuilder("<p>Freundliche Grüße</p><p>");
        if (art == Massnahme.Signatur.SACHBEARBEITUNG && sb != null) {
            s.append(esc(sb.getName())).append("<br>Kraftfahrt Flotten");
            if (sb.getTelefon() != null && !sb.getTelefon().isBlank()) {
                s.append("<br>Telefon ").append(esc(sb.getTelefon()));
            }
            if (sb.getEmail() != null && !sb.getEmail().isBlank()) {
                s.append("<br>").append(mailLink(sb.getEmail()));
            }
        } else {
            s.append("Ihr Team Flottensanierung<br>Kraftfahrt Flotten<br>").append(mailLink(teamAdresse));
        }
        return s.append("</p>").toString();
    }

    // ------------------------------------------------------------------ Bausteine

    static String anrede(Vermittler v) {
        String a = v == null ? null : v.getAnrede();
        if (a == null || a.isBlank()) {
            return "Sehr geehrte Damen und Herren,";
        }
        a = a.trim();
        return a.endsWith(",") ? a : a + ",";
    }

    static boolean makler(Vermittler v) {
        return v != null && v.getVertriebsweg() == Vertriebsweg.MAKLER;
    }

    private static StringBuilder start(String anrede) {
        return new StringBuilder("<html><body><div style=\"font-family:Arial,sans-serif;font-size:10pt;"
                + "line-height:1.45;color:#000000;\"><p>").append(esc(anrede)).append("</p>");
    }

    private static String ende(StringBuilder h, String signatur) {
        return h.append(signatur).append("</div></body></html>").toString();
    }

    private static void fristAbsatz(StringBuilder h, LocalDate frist, String adresse) {
        absatzRoh(h, "Für eine reibungslose Umsetzung bitten wir Sie, uns den unterschriebenen Nachtrag bis zum "
                + datum(frist) + " per E-Mail an " + mailLink(adresse) + " zukommen zu lassen.");
    }

    /** Neu: persoenlicher Link, ueber den der Vermittler die Entscheidung des Kunden direkt melden kann. */
    private static void linkAbsatz(StringBuilder h, String link) {
        if (link != null) {
            absatzRoh(h, "Die Entscheidung Ihres Kunden können Sie uns zusätzlich direkt über diesen Link mitteilen: "
                    + "<a href=\"" + esc(link) + "\">Rückmeldung abgeben</a>.");
        }
    }

    private static void absatz(StringBuilder h, String text) {
        absatzRoh(h, esc(text));
    }

    private static void absatzRoh(StringBuilder h, String html) {
        h.append("<p>").append(html).append("</p>");
    }

    private static void zwischen(StringBuilder h, String text) {
        h.append("<p><b>").append(esc(text)).append("</b></p>");
    }

    private static void liste(StringBuilder h, List<String> punkte) {
        h.append("<ul>");
        punkte.forEach(p -> h.append("<li>").append(esc(p)).append("</li>"));
        h.append("</ul>");
    }

    private static String mailLink(String adresse) {
        return "<a href=\"mailto:" + esc(adresse) + "\">" + esc(adresse) + "</a>";
    }

    static String datum(LocalDate d) {
        return d == null ? "–" : DATUM.format(d);
    }

    static String prozent(BigDecimal p) {
        return p == null ? "" : zahl(p, "#,##0.##") + " %";
    }

    static String euro(BigDecimal e) {
        return e == null ? "" : zahl(e, "#,##0") + " €";
    }

    private static String zahl(BigDecimal b, String muster) {
        return new DecimalFormat(muster, DecimalFormatSymbols.getInstance(Locale.GERMANY)).format(b);
    }

    private static boolean positiv(BigDecimal b) {
        return b != null && b.signum() > 0;
    }

    static String esc(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}

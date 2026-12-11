package de.flotte.app.kommunikation;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import de.flotte.app.angebot.Anfrage;
import de.flotte.app.angebot.Angebot;
import de.flotte.app.dokumente.Dokument;
import de.flotte.app.dokumente.DokumentDienst;
import de.flotte.app.dokumente.Format;
import de.flotte.app.plattform.Benutzer;
import de.flotte.app.plattform.FlotteEigenschaften;
import de.flotte.app.stammdaten.Vermittler;
import de.flotte.app.stammdaten.Vertriebsweg;

/**
 * Stellt die Angebotsmail zusammen: Vorlage je Vertriebsweg (ANG-01/02), Empfaenger aus dem Vermittler mit
 * Mail-Overrides (MAIL-05), CC/BCC aus der Konfiguration (ANG-05), Anlagen nach Anlagenregeln (ANG-01 bis 03),
 * Signatur des Sachbearbeiters (MAIL-04).
 */
@Component
public class AngebotsMail {

    public static final String VORLAGE_MAKLER = "ANGEBOT_MAKLER";
    public static final String VORLAGE_AO = "ANGEBOT_AO";

    /** Eine Anlage: erzeugtes Dokument oder feste Datei aus dem Anlagen-Verzeichnis. */
    public record Anlage(String dateiname, String herkunft, byte[] inhalt, Path datei, boolean vorhanden) {
    }

    /** Zusammengestellte Mail (noch nicht versendet). */
    public record Entwurf(String vorlage, String absender, List<String> an, List<String> cc, List<String> bcc,
                          String betreff, String html, List<Anlage> anlagen, List<String> warnungen) {
    }

    private final TemplateEngine vorlagen;
    private final FlotteEigenschaften eigenschaften;

    public AngebotsMail(TemplateEngine vorlagen, FlotteEigenschaften eigenschaften) {
        this.vorlagen = vorlagen;
        this.eigenschaften = eigenschaften;
    }

    public Entwurf entwurf(Anfrage a, List<Angebot> angebote, List<DokumentDienst.Datei> dokumente, Benutzer absender,
                           String zusatztext, String zahlungsart) {
        Vermittler v = a.getVermittler();
        boolean makler = v != null && v.getVertriebsweg() == Vertriebsweg.MAKLER;
        String vorlage = makler ? VORLAGE_MAKLER : VORLAGE_AO;
        List<String> warnungen = new ArrayList<>();

        List<String> an = new ArrayList<>();
        if (v != null && v.getEmail() != null) {
            an.add(v.getEmail());
        } else {
            warnungen.add("Beim Vermittler ist keine Mailadresse hinterlegt.");
        }
        Set<String> cc = new LinkedHashSet<>(liste(v == null ? null : v.getEmailCc()));
        cc.addAll(liste(eigenschaften.mail().cc()));
        List<String> bcc = liste(eigenschaften.mail().bcc());

        List<Anlage> anlagen = new ArrayList<>();
        for (DokumentDienst.Datei d : dokumente) {
            // Beitragsblatt (Angebote.pdf) nur fuer den Aussendienst; bei Maklern wird es nur abgelegt (ANG-01)
            if (Dokument.BEITRAGSBLATT_PDF.equals(d.art()) && makler) {
                continue;
            }
            anlagen.add(new Anlage(d.dateiname(), "erzeugt", d.inhalt(), null, true));
        }
        String weg = v == null ? null : v.getVertriebsweg().name();
        for (FlotteEigenschaften.Anlagenregel r : eigenschaften.angebot().anlagenregeln()) {
            if (r.vertriebsweg() != null && !r.vertriebsweg().equalsIgnoreCase(String.valueOf(weg))) {
                continue;
            }
            if (r.zahlungsart() != null && !r.zahlungsart().equalsIgnoreCase(zahlungsart == null ? "" : zahlungsart.trim())) {
                continue;
            }
            Path p;
            boolean da;
            try {
                p = eigenschaften.angebot().anlagen().resolve(r.datei());
                da = Files.isRegularFile(p);
            } catch (java.nio.file.InvalidPathException ex) {
                // Dateiname im Zeichensatz des Systems nicht darstellbar (z. B. Umlaute ohne UTF-8-Locale)
                p = null;
                da = false;
            }
            if (!da) {
                warnungen.add("Anlage fehlt im Anlagen-Verzeichnis: " + r.datei());
            }
            anlagen.add(new Anlage(r.datei(), "fest", null, p, da));
        }

        Angebot haupt = angebote.get(0);
        LocalDate heute = LocalDate.now();
        Context ctx = new Context();
        ctx.setVariable("anfrage", a);
        ctx.setVariable("vermittler", v);
        ctx.setVariable("anrede", v != null && v.getAnrede() != null ? v.getAnrede()
                : makler ? "Sehr geehrter Vertriebspartner," : "Sehr geehrte Damen und Herren,");
        ctx.setVariable("beginn", a.getVersicherungsbeginn());
        ctx.setVariable("ablauf", a.getVersicherungsbeginn() == null ? null : a.getVersicherungsbeginn().plusYears(1));
        ctx.setVariable("bindefrist", heute.plusDays(eigenschaften.angebot().bindefristTage()));
        ctx.setVariable("inkasso", v == null ? null : v.getInkassoart());
        ctx.setVariable("angebote", angebote);
        ctx.setVariable("haupt", haupt);
        ctx.setVariable("zusatztext", zusatztext == null || zusatztext.isBlank() ? null : zusatztext.trim());
        ctx.setVariable("absender", absender);
        ctx.setVariable("fmt", new Format());
        String html = vorlagen.process(makler ? "mail/angebot-makler" : "mail/angebot-ao", ctx);
        String betreff = "Flottenangebot Kraftfahrt – " + a.getFlottenname() + " – Rahmenpolice " + a.getRahmenpolice();
        return new Entwurf(vorlage, eigenschaften.mail().absender(), an, new ArrayList<>(cc), bcc, betreff, html,
                anlagen, warnungen);
    }

    static List<String> liste(String s) {
        List<String> r = new ArrayList<>();
        if (s != null) {
            for (String t : s.split("[;,]")) {
                if (!t.isBlank()) {
                    r.add(t.trim());
                }
            }
        }
        return r;
    }
}

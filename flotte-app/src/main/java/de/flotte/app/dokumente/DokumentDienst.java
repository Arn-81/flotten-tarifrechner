package de.flotte.app.dokumente;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;

import de.flotte.app.angebot.Anfrage;
import de.flotte.app.angebot.AnfrageDienst;
import de.flotte.app.angebot.Angebot;
import de.flotte.app.angebot.AngebotDienst;
import de.flotte.app.plattform.AktuellerBenutzer;
import de.flotte.app.plattform.Fehler;
import de.flotte.app.plattform.FlotteEigenschaften;
import de.flotte.tarif.kern.api.Ergebnis;
import de.flotte.tarif.kern.api.Fahrzeugergebnis;
import de.flotte.tarif.kern.api.Flottenanfrage;

/**
 * Erzeugt die Angebotsdokumente aus den gespeicherten Angeboten (Template-Engine statt Excel-Output-Blaetter,
 * Analyse Kap. 11): das Kunden-Angebot mit Hauptangebot und Alternativen und das interne Beitragsblatt
 * („Angebote.pdf“, nur fuer den Aussendienst bestimmt, ANG-02).
 */
@Service
public class DokumentDienst {

    private static final DateTimeFormatter STEMPEL = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    /** Ein Angebot mit Ergebnis fuer die Vorlage. */
    public record Teil(Angebot angebot, Ergebnis ergebnis, Flottenanfrage eingabe, List<Fahrzeugergebnis> fahrzeuge,
                       List<String> angeboteKopf, List<List<Object>> angeboteZeilen) {
    }

    /** Ungespeichertes Dokument (fuer Vorschau und Versand). */
    public record Datei(String art, String dateiname, String mimeTyp, byte[] inhalt, List<Long> angebote) {
    }

    private final AnfrageDienst anfragen;
    private final AngebotDienst angebote;
    private final DokumentRepository repo;
    private final TemplateEngine vorlagen;
    private final FlotteEigenschaften eigenschaften;
    private final AktuellerBenutzer aktuell;

    public DokumentDienst(AnfrageDienst anfragen, AngebotDienst angebote, DokumentRepository repo,
                          TemplateEngine vorlagen, FlotteEigenschaften eigenschaften, AktuellerBenutzer aktuell) {
        this.anfragen = anfragen;
        this.angebote = angebote;
        this.repo = repo;
        this.vorlagen = vorlagen;
        this.eigenschaften = eigenschaften;
        this.aktuell = aktuell;
    }

    /** Die ausgewaehlten (oder alle aktiven) Angebote der Anfrage, Hauptangebot zuerst. */
    public List<Angebot> auswahl(Long anfrageId, List<Long> angebotIds) {
        List<Angebot> aktiv = angebote.aktive(anfrageId);
        List<Angebot> gewaehlt = angebotIds == null || angebotIds.isEmpty() ? aktiv
                : aktiv.stream().filter(a -> angebotIds.contains(a.getId())).toList();
        if (angebotIds != null && gewaehlt.size() != angebotIds.size()) {
            throw new Fehler.Unzulaessig("Mindestens ein ausgewähltes Angebot gehört nicht zur Anfrage oder ist verworfen.");
        }
        if (gewaehlt.isEmpty()) {
            throw new Fehler.Unzulaessig("Es gibt noch kein gerechnetes Angebot.");
        }
        return gewaehlt;
    }

    /** Erzeugt Angebots-PDF und Beitragsblatt, ohne zu speichern. */
    public List<Datei> erzeugen(Long anfrageId, List<Long> angebotIds) {
        Anfrage a = anfragen.laden(anfrageId);
        List<Angebot> gewaehlt = auswahl(anfrageId, angebotIds);
        List<Teil> teile = new ArrayList<>();
        for (Angebot g : gewaehlt) {
            Ergebnis e = angebote.ergebnis(g);
            teile.add(new Teil(g, e, angebote.eingabe(g), e.fahrzeuge(), kopf(e), zeilen(e)));
        }
        LocalDate heute = LocalDate.now();
        Context ctx = new Context();
        ctx.setVariable("anfrage", a);
        ctx.setVariable("vermittler", a.getVermittler());
        ctx.setVariable("teile", teile);
        ctx.setVariable("datum", heute);
        ctx.setVariable("bindefrist", heute.plusDays(eigenschaften.angebot().bindefristTage()));
        ctx.setVariable("ersteller", aktuell.kennung());
        ctx.setVariable("fmt", new Format());
        String stempel = STEMPEL.format(LocalDateTime.now());
        String basis = dateiname(a.getFlottenname()) + "_" + a.getRahmenpolice() + "_" + stempel;
        List<Long> ids = gewaehlt.stream().map(Angebot::getId).toList();
        return List.of(
                new Datei(Dokument.ANGEBOT_PDF, "Angebot_" + basis + ".pdf", "application/pdf",
                        pdf(vorlagen.process("pdf/angebot", ctx)), ids),
                new Datei(Dokument.BEITRAGSBLATT_PDF, "Beitragsblatt_" + basis + ".pdf", "application/pdf",
                        pdf(vorlagen.process("pdf/beitragsblatt", ctx)), ids));
    }

    /** Speichert erzeugte Dokumente an der Anfrage. */
    public List<Dokument> speichern(Long anfrageId, List<Datei> dateien) {
        List<Dokument> r = new ArrayList<>();
        for (Datei d : dateien) {
            r.add(repo.save(new Dokument(anfrageId, d.art(), d.dateiname(), d.mimeTyp(), d.inhalt(), sha256(d.inhalt()),
                    d.angebote().stream().map(String::valueOf).collect(Collectors.joining(",")), aktuell.kennung())));
        }
        return r;
    }

    public Dokument laden(Long id) {
        return repo.findById(id).orElseThrow(() -> new Fehler.NichtGefunden("Dokument nicht vorhanden"));
    }

    public static byte[] pdf(String html) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PdfRendererBuilder b = new PdfRendererBuilder();
            b.useFastMode();
            b.withHtmlContent(html, null);
            b.toStream(out);
            b.run();
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Kundenrelevante Spalten der Angebotstabelle (bis Spalte Q; dahinter liegen interne Rechenspalten). */
    private static final int ANGEBOT_SPALTEN = 17;

    private static List<String> kopf(Ergebnis e) {
        List<String> k = new ArrayList<>();
        if (e.angeboteKopf() != null) {
            for (int i = 0; i < Math.min(ANGEBOT_SPALTEN, e.angeboteKopf().size()); i++) {
                Object o = e.angeboteKopf().get(i);
                k.add(o == null ? "" : o.toString());
            }
        }
        return k;
    }

    private static List<List<Object>> zeilen(Ergebnis e) {
        List<List<Object>> r = new ArrayList<>();
        if (e.angebote() == null) {
            return r;
        }
        // nur Spalten, die irgendwo gefuellt sind
        boolean[] belegt = new boolean[ANGEBOT_SPALTEN];
        for (List<Object> z : e.angebote()) {
            for (int i = 0; i < Math.min(ANGEBOT_SPALTEN, z.size()); i++) {
                Object o = z.get(i);
                belegt[i] |= o != null && !o.toString().isBlank();
            }
        }
        for (List<Object> z : e.angebote()) {
            List<Object> neu = new ArrayList<>();
            for (int i = 0; i < ANGEBOT_SPALTEN; i++) {
                if (belegt[i]) {
                    neu.add(i < z.size() ? z.get(i) : null);
                }
            }
            if (neu.stream().anyMatch(o -> o != null && !o.toString().isBlank())) {
                r.add(neu);
            }
        }
        return r;
    }

    static String dateiname(String s) {
        String d = s == null ? "Flotte" : s.replaceAll("[^A-Za-z0-9ÄÖÜäöüß_-]+", "_");
        return d.length() > 40 ? d.substring(0, 40) : d;
    }

    static String sha256(byte[] b) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}

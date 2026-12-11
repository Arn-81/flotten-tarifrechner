package de.flotte.app.kommunikation;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Properties;
import java.util.stream.Collectors;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import de.flotte.app.angebot.Anfrage;
import de.flotte.app.angebot.AnfrageDienst;
import de.flotte.app.angebot.AnfrageRegeln;
import de.flotte.app.angebot.Angebot;
import de.flotte.app.angebot.AngebotDienst;
import de.flotte.app.dokumente.Dokument;
import de.flotte.app.dokumente.DokumentDienst;
import de.flotte.app.plattform.AktuellerBenutzer;
import de.flotte.app.plattform.Audit;
import de.flotte.app.plattform.Benutzer;
import de.flotte.app.plattform.Fehler;
import de.flotte.app.plattform.FlotteEigenschaften;
import de.flotte.app.plattform.FlotteEigenschaften.Versandmodus;
import de.flotte.tarif.kern.api.Flottenanfrage;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;

/**
 * Versand des Angebots an Makler bzw. Agentur. Ablauf: pruefen (Pflichtfelder fuer „Angebot abgegeben“) →
 * Dokumente erzeugen → Mail zusammenstellen → senden bzw. als .eml ablegen → in einer Transaktion Dokumente,
 * Versandnachweis, Angebotsstatus und Anfragestatus speichern. Scheitert der Versand, wird nur der Fehlversuch
 * protokolliert.
 *
 * <p>Versandmodi: DATEI (Standard, nichts verlaesst den Rechner), TEST (SMTP, alle Empfaenger werden auf das
 * Testpostfach umgeleitet, z. B. Mailpit), ECHT (erst nach Freigabe konfigurieren).
 */
@Service
public class AngebotsVersand {

    private static final DateTimeFormatter STEMPEL = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS");

    /** @param an abweichende Empfaenger (leer = Mailadresse des Vermittlers) */
    public record Auftrag(List<Long> angebote, String zusatztext, List<String> an) {
    }

    public record AnlageInfo(String dateiname, String herkunft, boolean vorhanden) {
    }

    public record EntwurfSicht(String vorlage, String versandmodus, String absender, List<String> an,
                               List<String> cc, List<String> bcc, List<String> tatsaechlichAn, String betreff,
                               String html, List<AnlageInfo> anlagen, List<String> warnungen,
                               List<String> fehlendeAngaben) {
    }

    public record Ergebnis(boolean versendet, Long nachrichtId, String status, String fehler, String ablage) {
    }

    private final AnfrageDienst anfragen;
    private final AngebotDienst angebote;
    private final DokumentDienst dokumente;
    private final AngebotsMail mail;
    private final NachrichtRepository nachrichten;
    private final FlotteEigenschaften eigenschaften;
    private final ObjectProvider<JavaMailSender> smtp;
    private final AktuellerBenutzer aktuell;
    private final Audit audit;
    private final TransactionTemplate tx;

    public AngebotsVersand(AnfrageDienst anfragen, AngebotDienst angebote, DokumentDienst dokumente, AngebotsMail mail,
                           NachrichtRepository nachrichten, FlotteEigenschaften eigenschaften,
                           ObjectProvider<JavaMailSender> smtp, AktuellerBenutzer aktuell, Audit audit,
                           TransactionTemplate tx) {
        this.anfragen = anfragen;
        this.angebote = angebote;
        this.dokumente = dokumente;
        this.mail = mail;
        this.nachrichten = nachrichten;
        this.eigenschaften = eigenschaften;
        this.smtp = smtp;
        this.aktuell = aktuell;
        this.audit = audit;
        this.tx = tx;
    }

    private record Vorbereitung(Anfrage anfrage, List<Angebot> angebote, List<DokumentDienst.Datei> dateien,
                                AngebotsMail.Entwurf entwurf, AnfrageRegeln.Pruefung pruefung) {
    }

    private Vorbereitung vorbereiten(Long anfrageId, Auftrag auftrag) {
        Anfrage a = anfragen.laden(anfrageId);
        List<Angebot> gewaehlt = dokumente.auswahl(anfrageId, auftrag == null ? null : auftrag.angebote());
        Angebot haupt = gewaehlt.get(0);
        AnfrageRegeln.Pruefung p = anfragen.abgabePruefen(anfrageId, haupt);
        List<DokumentDienst.Datei> dateien = dokumente.erzeugen(anfrageId, gewaehlt.stream().map(Angebot::getId).toList());
        Flottenanfrage eingabe = angebote.eingabe(haupt);
        Benutzer ich = aktuell.benutzer();
        AngebotsMail.Entwurf e = mail.entwurf(a, gewaehlt, dateien, ich, auftrag == null ? null : auftrag.zusatztext(),
                eingabe.gesamtFlotte().zahlungsart());
        if (auftrag != null && auftrag.an() != null && !auftrag.an().isEmpty()) {
            e = new AngebotsMail.Entwurf(e.vorlage(), e.absender(), auftrag.an(), e.cc(), e.bcc(), e.betreff(), e.html(),
                    e.anlagen(), e.warnungen().stream().filter(w -> !w.contains("keine Mailadresse")).toList());
        }
        return new Vorbereitung(a, gewaehlt, dateien, e, p);
    }

    public EntwurfSicht entwurf(Long anfrageId, Auftrag auftrag) {
        Vorbereitung v = vorbereiten(anfrageId, auftrag);
        AngebotsMail.Entwurf e = v.entwurf();
        Versandmodus modus = eigenschaften.mail().modus();
        return new EntwurfSicht(e.vorlage(), modus.name(), e.absender(), e.an(), e.cc(), e.bcc(),
                modus == Versandmodus.TEST ? List.of(eigenschaften.mail().testpostfach()) : e.an(), e.betreff(),
                e.html(), e.anlagen().stream().map(x -> new AnlageInfo(x.dateiname(), x.herkunft(), x.vorhanden())).toList(),
                e.warnungen(), v.pruefung().fehler());
    }

    public Ergebnis versenden(Long anfrageId, Auftrag auftrag) {
        Vorbereitung v = vorbereiten(anfrageId, auftrag);
        if (!v.pruefung().ok()) {
            throw new Fehler.Unzulaessig("Das Angebot kann noch nicht versendet werden.", v.pruefung().fehler());
        }
        AngebotsMail.Entwurf e = v.entwurf();
        if (e.an().isEmpty()) {
            throw new Fehler.Unzulaessig("Kein Empfänger: Beim Vermittler ist keine Mailadresse hinterlegt.");
        }
        Versandmodus modus = eigenschaften.mail().modus();
        // Im Echtbetrieb muessen alle festen Anlagen vorhanden sein; im Test werden fehlende nur gemeldet.
        if (modus == Versandmodus.ECHT && e.anlagen().stream().anyMatch(x -> !x.vorhanden())) {
            throw new Fehler.Unzulaessig("Nicht alle Anlagen sind vorhanden.", e.warnungen());
        }
        boolean test = modus == Versandmodus.TEST;
        List<String> an = test ? List.of(eigenschaften.mail().testpostfach()) : e.an();
        List<String> cc = test ? List.of() : e.cc();
        List<String> bcc = test ? List.of() : e.bcc();
        String betreff = (modus == Versandmodus.ECHT ? "" : "[" + modus.name() + "] ") + e.betreff();
        Nachricht n = new Nachricht(anfrageId, e.vorlage(), e.absender(), String.join("; ", an), String.join("; ", cc),
                String.join("; ", bcc), String.join("; ", e.an()), betreff, e.html(),
                e.anlagen().stream().map(AngebotsMail.Anlage::dateiname).collect(Collectors.joining("|")), "",
                modus.name(), aktuell.kennung());
        String ablage = null;
        String messageId;
        try {
            MimeMessage m = nachricht(e, an, cc, bcc, betreff);
            if (modus == Versandmodus.DATEI) {
                ablage = ablegen(m, anfrageId);
                messageId = m.getMessageID();
            } else {
                JavaMailSender sender = smtp.getIfAvailable();
                if (sender == null) {
                    throw new IllegalStateException("Kein Mailserver konfiguriert (spring.mail.host).");
                }
                sender.send(m);
                messageId = m.getMessageID();
            }
        } catch (Exception ex) {
            n.ergebnis("FEHLER", ex.getMessage() == null ? ex.toString() : ex.getMessage(), null, null);
            Nachricht gespeichert = tx.execute(s -> {
                Nachricht x = nachrichten.save(n);
                audit.ereignis(AnfrageDienst.OBJEKT, anfrageId, "VERSAND_FEHLER", x.getFehler());
                return x;
            });
            return new Ergebnis(false, gespeichert.getId(), "FEHLER", gespeichert.getFehler(), null);
        }
        n.ergebnis("VERSENDET", null, ablage, messageId);
        Nachricht gespeichert = tx.execute(s -> {
            List<Dokument> docs = dokumente.speichern(anfrageId, v.dateien());
            n.dokumente(docs.stream().map(d -> String.valueOf(d.getId())).collect(Collectors.joining(",")));
            Nachricht x = nachrichten.save(n);
            angebote.alsVersendetMarkieren(v.angebote().stream().map(Angebot::getId).toList());
            anfragen.angebotAbgegeben(anfrageId, v.angebote().get(0),
                    "Angebot per Mail versendet (" + modus.name() + ") an " + String.join(", ", e.an()));
            audit.ereignis(AnfrageDienst.OBJEKT, anfrageId, "VERSENDET", betreff);
            return x;
        });
        return new Ergebnis(true, gespeichert.getId(), "VERSENDET", null, ablage);
    }

    private MimeMessage nachricht(AngebotsMail.Entwurf e, List<String> an, List<String> cc, List<String> bcc,
                                  String betreff) throws Exception {
        JavaMailSender sender = smtp.getIfAvailable();
        MimeMessage m = sender != null ? sender.createMimeMessage() : new MimeMessage(Session.getInstance(new Properties()));
        MimeMessageHelper h = new MimeMessageHelper(m, true, "UTF-8");
        h.setFrom(e.absender());
        h.setTo(an.toArray(String[]::new));
        if (!cc.isEmpty()) {
            h.setCc(cc.toArray(String[]::new));
        }
        if (!bcc.isEmpty()) {
            h.setBcc(bcc.toArray(String[]::new));
        }
        h.setSubject(betreff);
        h.setText(e.html(), true);
        for (AngebotsMail.Anlage x : e.anlagen()) {
            if (!x.vorhanden()) {
                continue;
            }
            if (x.inhalt() != null) {
                h.addAttachment(x.dateiname(), new ByteArrayResource(x.inhalt()), "application/pdf");
            } else {
                h.addAttachment(x.dateiname(), new FileSystemResource(x.datei()));
            }
        }
        m.setHeader("X-Flotte-Empfaenger-fachlich", String.join(", ", e.an()));
        m.saveChanges();
        return m;
    }

    private String ablegen(MimeMessage m, Long anfrageId) throws Exception {
        Path ordner = eigenschaften.mail().postausgang();
        Files.createDirectories(ordner);
        Path datei = ordner.resolve("Anfrage" + anfrageId + "_" + STEMPEL.format(LocalDateTime.now()) + ".eml");
        try (OutputStream out = Files.newOutputStream(datei)) {
            m.writeTo(out);
        } catch (IOException ex) {
            throw ex;
        }
        return datei.toAbsolutePath().toString();
    }
}

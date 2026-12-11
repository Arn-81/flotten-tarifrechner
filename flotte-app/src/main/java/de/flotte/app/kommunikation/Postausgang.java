package de.flotte.app.kommunikation;

import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Properties;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import de.flotte.app.plattform.FlotteEigenschaften;
import de.flotte.app.plattform.FlotteEigenschaften.Versandmodus;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;

/**
 * Gemeinsamer Postausgang aller Module (Angebot, Sanierung). Kennt die Versandmodi: DATEI legt eine .eml-Datei ab
 * (nichts verlaesst den Rechner), TEST sendet per SMTP an das Testpostfach, ECHT sendet an die fachlichen Empfaenger.
 */
@Component
public class Postausgang {

    private static final DateTimeFormatter STEMPEL = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS");

    /** Anlage: entweder Inhalt im Speicher oder Datei. */
    public record Anlage(String dateiname, byte[] inhalt, Path datei, String mimeTyp) {
    }

    /** Fachliche Mail vor der Test-Umleitung. */
    public record Mail(String absender, List<String> an, List<String> cc, List<String> bcc, String betreff, String html,
                       List<Anlage> anlagen) {
    }

    /** Tatsaechlich verwendete Empfaenger und Betreff (nach Umleitung im Testmodus). */
    public record Zustellung(Versandmodus modus, List<String> an, List<String> cc, List<String> bcc, String betreff) {
    }

    public record Ergebnis(String ablage, String messageId) {
    }

    private final FlotteEigenschaften eigenschaften;
    private final ObjectProvider<JavaMailSender> smtp;

    public Postausgang(FlotteEigenschaften eigenschaften, ObjectProvider<JavaMailSender> smtp) {
        this.eigenschaften = eigenschaften;
        this.smtp = smtp;
    }

    public Versandmodus modus() {
        return eigenschaften.mail().modus();
    }

    /** Wohin die Mail im aktuellen Modus wirklich geht. */
    public Zustellung zustellung(Mail m) {
        Versandmodus modus = modus();
        boolean test = modus == Versandmodus.TEST;
        return new Zustellung(modus, test ? List.of(eigenschaften.mail().testpostfach()) : m.an(),
                test ? List.of() : m.cc(), test ? List.of() : m.bcc(),
                (modus == Versandmodus.ECHT ? "" : "[" + modus.name() + "] ") + m.betreff());
    }

    /**
     * Sendet die Mail bzw. legt sie als .eml ab. Wirft bei Fehlern eine Ausnahme; der Aufrufer protokolliert.
     *
     * @param dateipraefix Anfang des Dateinamens im Modus DATEI (z. B. „Anfrage12“)
     */
    public Ergebnis senden(Mail m, Zustellung z, String dateipraefix) throws Exception {
        JavaMailSender sender = smtp.getIfAvailable();
        MimeMessage msg = sender != null ? sender.createMimeMessage()
                : new MimeMessage(Session.getInstance(new Properties()));
        MimeMessageHelper h = new MimeMessageHelper(msg, true, "UTF-8");
        h.setFrom(m.absender());
        h.setTo(z.an().toArray(String[]::new));
        if (!z.cc().isEmpty()) {
            h.setCc(z.cc().toArray(String[]::new));
        }
        if (!z.bcc().isEmpty()) {
            h.setBcc(z.bcc().toArray(String[]::new));
        }
        h.setSubject(z.betreff());
        h.setText(m.html(), true);
        for (Anlage a : m.anlagen()) {
            if (a.inhalt() != null) {
                h.addAttachment(a.dateiname(), new ByteArrayResource(a.inhalt()),
                        a.mimeTyp() == null ? "application/octet-stream" : a.mimeTyp());
            } else if (a.datei() != null && Files.isRegularFile(a.datei())) {
                h.addAttachment(a.dateiname(), new FileSystemResource(a.datei()));
            }
        }
        msg.setHeader("X-Flotte-Empfaenger-fachlich", String.join(", ", m.an()));
        msg.saveChanges();
        if (z.modus() == Versandmodus.DATEI) {
            Path ordner = eigenschaften.mail().postausgang();
            Files.createDirectories(ordner);
            Path datei = ordner.resolve(dateipraefix + "_" + STEMPEL.format(LocalDateTime.now()) + ".eml");
            try (OutputStream out = Files.newOutputStream(datei)) {
                msg.writeTo(out);
            }
            return new Ergebnis(datei.toAbsolutePath().toString(), msg.getMessageID());
        }
        if (sender == null) {
            throw new IllegalStateException("Kein Mailserver konfiguriert (spring.mail.host).");
        }
        sender.send(msg);
        return new Ergebnis(null, msg.getMessageID());
    }
}

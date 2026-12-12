package de.flotte.app.plattform;

import java.io.IOException;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Map;

import jakarta.annotation.PreDestroy;
import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * Sauberes Beenden der Anwendung, damit die H2-Datenbank alle Aenderungen schreibt und ordentlich geschlossen wird
 * (ein hartes Beenden, z. B. {@code Stop-Process}, kann die letzten Speicherungen kosten).
 *
 * <p>Zwei Wege: angemeldete Administratoren (Knopf unter „Betrieb“) oder ein Skript auf demselben Rechner mit dem
 * Schluessel aus der Datei {@code flotte.beenden-schluessel} im Arbeitsverzeichnis, die beim Start geschrieben wird
 * ({@code tools/betrieb/beenden.ps1}).
 */
@RestController
public class Beenden {

    private static final Logger LOG = LoggerFactory.getLogger(Beenden.class);
    /** Knopf unter „Betrieb“: angemeldet, Rolle ADMIN, mit CSRF-Schutz. */
    public static final String PFAD = "/api/betrieb/beenden";
    /** Skript auf demselben Rechner: ohne Anmeldung, aber nur mit dem Schluessel aus der Datei. */
    public static final String PFAD_LOKAL = "/api/betrieb/beenden-lokal";

    private final ConfigurableApplicationContext kontext;
    private final Path datei;
    private final String schluessel;

    public Beenden(ConfigurableApplicationContext kontext,
                   @Value("${flotte.betrieb.beenden-datei:flotte.beenden-schluessel}") String datei) {
        this.kontext = kontext;
        this.datei = Path.of(datei).toAbsolutePath();
        byte[] b = new byte[24];
        new SecureRandom().nextBytes(b);
        this.schluessel = HexFormat.of().formatHex(b);
    }

    @EventListener(ApplicationReadyEvent.class)
    void schluesselSchreiben() {
        try {
            Files.writeString(datei, schluessel, StandardCharsets.UTF_8);
            LOG.info("Sauber beenden: tools/betrieb/beenden.ps1 (Schlüssel in {}) oder als Admin unter „Betrieb“.", datei);
        } catch (IOException e) {
            LOG.warn("Schlüsseldatei zum Beenden nicht geschrieben ({}): Beenden nur als Admin unter „Betrieb“.", datei);
        }
    }

    @PreDestroy
    void schluesselLoeschen() {
        try {
            Files.deleteIfExists(datei);
        } catch (IOException e) {
            // egal: beim naechsten Start wird die Datei neu geschrieben
        }
    }

    @PostMapping(PFAD)
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<Map<String, String>> beendenAlsAdmin() {
        return herunterfahren(SecurityContextHolder.getContext().getAuthentication().getName());
    }

    @PostMapping(PFAD_LOKAL)
    public ResponseEntity<Map<String, String>> beendenLokal(@RequestHeader(value = "X-Beenden-Schluessel", required = false)
                                                            String mitgegeben, HttpServletRequest anfrage) {
        if (!lokal(anfrage) || !gleich(mitgegeben, schluessel)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("fehler", "Beenden nicht erlaubt"));
        }
        return herunterfahren("Skript auf diesem Rechner");
    }

    private ResponseEntity<Map<String, String>> herunterfahren(String wer) {
        LOG.info("Anwendung wird sauber beendet (angefordert von {}).", wer);
        Thread t = new Thread(() -> {
            try {
                Thread.sleep(500); // Antwort erst ausliefern
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            System.exit(SpringApplication.exit(kontext, () -> 0));
        }, "flotte-beenden");
        t.start();
        return ResponseEntity.accepted().body(Map.of("meldung", "Die Anwendung wird beendet."));
    }

    private static boolean lokal(HttpServletRequest r) {
        try {
            return InetAddress.getByName(r.getRemoteAddr()).isLoopbackAddress();
        } catch (IOException e) {
            return false;
        }
    }

    private static boolean gleich(String a, String b) {
        return a != null && MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }
}

package de.flotte.app.plattform;

import java.nio.file.Path;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Konfiguration der Gesamtanwendung ({@code flotte.*}). Alles, was im Altsystem fest codiert war (Postfaecher,
 * Ablagepfade, Anlagen, Validierungsgrenzen), steht hier.
 */
@ConfigurationProperties("flotte")
public record FlotteEigenschaften(Start start, Regeln regeln, Mail mail, Angebot angebot) {

    public FlotteEigenschaften {
        start = start == null ? new Start(null, null, false) : start;
        regeln = regeln == null ? new Regeln(10) : regeln;
        mail = mail == null ? new Mail(null, null, null, null, null, null) : mail;
        angebot = angebot == null ? new Angebot(null, null, List.of()) : angebot;
    }

    /**
     * @param adminKennung  Kennung des ersten Administrators (wird angelegt, wenn es noch keinen Benutzer gibt)
     * @param adminPasswort dessen Passwort; leer = zufaellig, wird einmalig im Log ausgegeben
     * @param demoDaten     anonymisierte Demo-Benutzer und -Stammdaten anlegen, wenn die Datenbank leer ist
     */
    public record Start(String adminKennung, String adminPasswort, boolean demoDaten) {
        public Start {
            adminKennung = blank(adminKennung) ? "admin" : adminKennung;
        }
    }

    /** @param mindestanzahlFahrzeuge Mindestanzahl Flottenrisiken ab Status „Angebot abgegeben“ (ANB-04) */
    public record Regeln(int mindestanzahlFahrzeuge) {
    }

    /**
     * Mailversand. Ohne ausdrueckliche Umstellung auf {@link Versandmodus#ECHT} verlaesst keine Mail die
     * Testumgebung.
     *
     * @param modus        DATEI (Standard: .eml-Datei im Postausgang-Ordner), TEST (SMTP, alle Empfaenger werden auf
     *                     das Testpostfach umgeleitet) oder ECHT
     * @param absender     Absenderadresse
     * @param testpostfach Empfaenger im Modus TEST
     * @param cc           CC an das zentrale Import-Postfach (ANG-05), optional
     * @param bcc          BCC an das Archiv-Postfach (ANG-05), optional
     * @param postausgang  Ordner fuer den Modus DATEI
     */
    public record Mail(Versandmodus modus, String absender, String testpostfach, String cc, String bcc,
                       Path postausgang) {
        public Mail {
            modus = modus == null ? Versandmodus.DATEI : modus;
            absender = blank(absender) ? "flottenangebote@flotte.test" : absender;
            testpostfach = blank(testpostfach) ? "testpostfach@flotte.test" : testpostfach;
            postausgang = postausgang == null ? Path.of("daten", "postausgang") : postausgang;
        }
    }

    public enum Versandmodus { DATEI, TEST, ECHT }

    /**
     * @param bindefristTage Bindefrist des Angebots in Tagen ab Erstellung
     * @param anlagen        Verzeichnis der festen Anlagen (Leistungsuebersicht, Bedingungen, SEPA, Handzettel)
     * @param anlagenregeln  welche Anlage wann beigefuegt wird (ANG-01 bis ANG-03)
     */
    public record Angebot(Integer bindefristTage, Path anlagen, List<Anlagenregel> anlagenregeln) {
        public Angebot {
            bindefristTage = bindefristTage == null ? 30 : bindefristTage;
            anlagen = anlagen == null ? Path.of("daten", "anlagen") : anlagen;
            anlagenregeln = anlagenregeln == null ? List.of() : List.copyOf(anlagenregeln);
        }
    }

    /**
     * Eine feste Anlage und ihre Bedingung. Leere Bedingung = immer.
     *
     * @param datei        Dateiname im Anlagen-Verzeichnis
     * @param vertriebsweg nur fuer diesen Vertriebsweg (MAKLER, AUSSENDIENST)
     * @param zahlungsart  nur bei dieser Zahlungsart laut Rechner (z. B. „Lastschrift“)
     */
    public record Anlagenregel(String datei, String vertriebsweg, String zahlungsart) {
    }

    static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}

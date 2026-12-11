package de.flotte.app.sanierung;

import java.nio.file.Path;
import java.time.LocalDateTime;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Konfiguration des Moduls Sanierung ({@code flotte.sanierung.*}). Ersetzt AdminPfadHilfe, AdminBotParameter und die
 * festen Pfade der Mailanlagen.
 *
 * @param anlagen        Verzeichnis der Mailanlagen; darunter {@code <Jahr>/<Aktionsordner>/} wie bisher
 *                       {@code MailAnhang/2026/Aktion2_Teil1_Einführung_IBap/} (MAIL-03)
 * @param rueckmeldeAdresse Standard-Postfach fuer Rueckmeldungen der Vermittler (je Aktionsrunde ueberschreibbar)
 * @param oeffentlicheAdresse Adresse der Anwendung, unter der Vermittler ihren Rueckmelde-Link oeffnen
 * @param bot            Uebergabe an Bot Sandra
 */
@ConfigurationProperties("flotte.sanierung")
public record SanierungEigenschaften(Path anlagen, String rueckmeldeAdresse, String oeffentlicheAdresse, Bot bot) {

    public SanierungEigenschaften {
        anlagen = anlagen == null ? Path.of("daten", "sanierung-anlagen") : anlagen;
        rueckmeldeAdresse = leer(rueckmeldeAdresse) ? "flottensanierung@flotte.test" : rueckmeldeAdresse;
        oeffentlicheAdresse = leer(oeffentlicheAdresse) ? "http://localhost:8080" : oeffentlicheAdresse;
        bot = bot == null ? new Bot(null, null, null, null, null) : bot;
    }

    /**
     * @param exportOrdner        Ordner fuer BotExport_&lt;Bot&gt;.json (wie bisher BOTSandra/Export)
     * @param rueckmeldungOrdner  Ordner, aus dem Rueckmeldungen gelesen werden
     * @param historieOrdner      dorthin werden eingelesene Rueckmeldungen verschoben (bisher BOTSandra/Historie)
     * @param importgrenze        nur Massnahmen, die ab diesem Zeitpunkt erledigt wurden, gehen an den Bot (BOT-01,
     *                            bisher TimeStampImportGrenze)
     * @param standardBot         Bot-Kennung fuer Exporte aus der Oberflaeche
     */
    public record Bot(Path exportOrdner, Path rueckmeldungOrdner, Path historieOrdner, LocalDateTime importgrenze,
                      String standardBot) {
        public Bot {
            exportOrdner = exportOrdner == null ? Path.of("daten", "bot", "export") : exportOrdner;
            rueckmeldungOrdner = rueckmeldungOrdner == null ? Path.of("daten", "bot", "rueckmeldung") : rueckmeldungOrdner;
            historieOrdner = historieOrdner == null ? Path.of("daten", "bot", "historie") : historieOrdner;
            importgrenze = importgrenze == null ? LocalDateTime.of(2024, 12, 31, 0, 0) : importgrenze;
            standardBot = leer(standardBot) ? "SANDRA" : standardBot;
        }
    }

    static boolean leer(String s) {
        return s == null || s.isBlank();
    }
}

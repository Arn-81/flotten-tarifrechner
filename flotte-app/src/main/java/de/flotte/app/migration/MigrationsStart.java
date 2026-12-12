package de.flotte.app.migration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Startet die Migration im Profil {@code migration}, nach der Grundausstattung (StartDaten, SanierungStart). Danach
 * beendet sich die Anwendung (Exitcode 0 = Abgleich ohne Abweichung, 2 = Abweichung, 1 = Fehler), ausser
 * {@code flotte.migration.danach-starten=true}.
 */
@Component
@Profile("migration")
@Order(10)
class MigrationsStart implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(MigrationsStart.class);

    private final MigrationsDienst dienst;
    private final MigrationEigenschaften eigenschaften;
    private final ApplicationContext kontext;

    MigrationsStart(MigrationsDienst dienst, MigrationEigenschaften eigenschaften, ApplicationContext kontext) {
        this.dienst = dienst;
        this.eigenschaften = eigenschaften;
        this.kontext = kontext;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!eigenschaften.automatisch()) {
            return;
        }
        int code;
        try {
            code = dienst.ausfuehren(eigenschaften).abweichung() ? 2 : 0;
        } catch (Exception e) {
            LOG.error("Migration abgebrochen: {}", e.getMessage(), e);
            code = 1;
        }
        if (!eigenschaften.danachStarten()) {
            int c = code;
            System.exit(SpringApplication.exit(kontext, () -> c));
        }
    }
}

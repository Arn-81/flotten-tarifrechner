package de.flotte.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** Gesamtanwendung „Flotte“ (modularer Monolith). Bindet den Tarifkern samt REST-Schnittstelle als Bibliothek ein. */
@SpringBootApplication(scanBasePackages = {"de.flotte.app", "de.flotte.tarif.web"})
@ConfigurationPropertiesScan({"de.flotte.app", "de.flotte.tarif.web"})
public class FlotteAnwendung {

    public static void main(String[] args) {
        SpringApplication.run(FlotteAnwendung.class, args);
    }
}

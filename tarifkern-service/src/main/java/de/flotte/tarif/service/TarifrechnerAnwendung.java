package de.flotte.tarif.service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** REST-Service um den Tarifkern; liefert zusaetzlich die Web-Oberflaeche aus (Modul webui). */
@SpringBootApplication(scanBasePackages = {"de.flotte.tarif.service", "de.flotte.tarif.web"})
@ConfigurationPropertiesScan("de.flotte.tarif.web")
public class TarifrechnerAnwendung {

    public static void main(String[] args) {
        SpringApplication.run(TarifrechnerAnwendung.class, args);
    }
}

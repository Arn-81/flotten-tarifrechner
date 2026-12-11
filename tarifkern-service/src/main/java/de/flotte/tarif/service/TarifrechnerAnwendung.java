package de.flotte.tarif.service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** REST-Service um den Tarifkern; liefert zusaetzlich die Web-Oberflaeche aus (Modul webui). */
@SpringBootApplication
@ConfigurationPropertiesScan
public class TarifrechnerAnwendung {

    public static void main(String[] args) {
        SpringApplication.run(TarifrechnerAnwendung.class, args);
    }
}

package de.flotte.tarif.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Component;

import de.flotte.tarif.kern.Tarifkern;
import de.flotte.tarif.kern.daten.Tarifdaten;

/** Laedt die konfigurierten Tarifversionen einmalig; jede Berechnung arbeitet auf einer eigenen Arbeitskopie. */
@Component
public class TarifkernRegister {

    private final Map<String, Tarifkern> kerne = new LinkedHashMap<>();

    public TarifkernRegister(TarifrechnerEigenschaften eigenschaften) {
        for (String id : eigenschaften.tarifversionen()) {
            kerne.put(id, new Tarifkern(Tarifdaten.ausKlassenpfad(id)));
        }
    }

    public Optional<Tarifkern> kern(String id) {
        return Optional.ofNullable(kerne.get(id));
    }

    public List<Tarifdaten> versionen() {
        return kerne.values().stream().map(Tarifkern::tarifdaten).toList();
    }
}

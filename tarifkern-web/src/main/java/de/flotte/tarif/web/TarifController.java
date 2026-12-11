package de.flotte.tarif.web;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import de.flotte.tarif.kern.Tarifkern;
import de.flotte.tarif.kern.api.Berechtigung;
import de.flotte.tarif.kern.api.Bestaetigungen;
import de.flotte.tarif.kern.api.Ergebnis;
import de.flotte.tarif.kern.api.FeldKatalog;
import de.flotte.tarif.kern.api.Flottenanfrage;

/**
 * REST-Schnittstelle des Tarifkerns. Enthaelt keine Rechenlogik.
 *
 * <p>Wird vom eigenstaendigen Tarifkern-Service und von der Gesamtanwendung (Modul {@code flotte-app})
 * gleichermassen verwendet. Woher die {@link Berechtigung} einer Berechnung kommt, entscheidet eine
 * {@link BerechtigungsQuelle}: im eigenstaendigen Service die Rolle aus der Anfrage, in der Gesamtanwendung der
 * angemeldete Benutzer.
 */
@RestController
@RequestMapping("/api")
public class TarifController {

    private final TarifkernRegister register;
    private final TarifrechnerEigenschaften eigenschaften;
    private final BerechtigungsQuelle berechtigungen;
    private final Eingabehilfen hilfen;

    public TarifController(TarifkernRegister register, TarifrechnerEigenschaften eigenschaften,
                           ObjectProvider<BerechtigungsQuelle> berechtigungen, Eingabehilfen hilfen) {
        this.hilfen = hilfen;
        this.register = register;
        this.eigenschaften = eigenschaften;
        this.berechtigungen = berechtigungen.getIfAvailable(() -> new KonfigurierteRollen(eigenschaften));
    }

    public record Tarifversion(String id, String quelleSha256) {
    }

    public record Katalog(String tarifversion, List<FeldKatalog.Feld> felder,
                          List<FeldKatalog.FahrzeugSpalte> fahrzeugSpalten, List<Segment> risikosegmente,
                          List<Eingabehilfen.FahrzeugSegment> fahrzeugSegmente) {
    }

    public record Segment(String name, String bezeichnung) {
    }

    public record RolleInfo(String name, TarifrechnerEigenschaften.Rolle rolle) {
    }

    /**
     * @param anfrage        fachliche Eingabe
     * @param rolle          Rollenname aus der Konfiguration
     * @param benutzerId     Benutzerkennung (wird wie im Original in das Angebot uebernommen)
     * @param bestaetigungen Antworten auf die Rueckfragen des Rechners; null = keine Rueckfrage bestaetigt
     * @param stichtag       Rechendatum (fuer HEUTE()); null = heute
     */
    public record Berechnungsauftrag(Flottenanfrage anfrage, String rolle, String benutzerId,
                                     Bestaetigungen bestaetigungen, LocalDate stichtag) {
    }

    @GetMapping("/tarifversionen")
    public List<Tarifversion> tarifversionen() {
        return register.versionen().stream().map(t -> new Tarifversion(t.id(), t.quelleSha256())).toList();
    }

    @GetMapping("/tarifversionen/{id}/katalog")
    public Katalog katalog(@PathVariable String id) {
        Tarifkern k = kern(id);
        return new Katalog(id, FeldKatalog.felder(k.tarifdaten()), FeldKatalog.FAHRZEUG_SPALTEN,
                Arrays.stream(Flottenanfrage.Risikosegment.values())
                        .map(s -> new Segment(s.name(), s.bezeichnung())).toList(),
                hilfen.segmente(k.tarifdaten()));
    }

    /** Suche im Typklassenverzeichnis Pkw nach HSN (und TSN-Anfang), als Eingabehilfe fuer Hersteller/Typ. */
    @GetMapping("/tarifversionen/{id}/typklassen")
    public List<Eingabehilfen.Typklasse> typklassen(@PathVariable String id, @RequestParam String hsn,
                                                    @RequestParam(required = false) String tsn) {
        return hilfen.typklassen(kern(id).tarifdaten(), hsn, tsn, 200);
    }

    @GetMapping("/rollen")
    public List<RolleInfo> rollen() {
        return eigenschaften.rollen().entrySet().stream()
                .filter(e -> berechtigungen.rolleSichtbar(e.getKey()))
                .map(e -> new RolleInfo(e.getKey(), e.getValue())).toList();
    }

    @PostMapping("/tarifversionen/{id}/berechnungen")
    public Ergebnis berechne(@PathVariable String id, @RequestBody Berechnungsauftrag auftrag) {
        Tarifkern k = kern(id);
        if (auftrag.anfrage() == null) {
            throw new UngueltigeAnfrage("Anfrage fehlt");
        }
        Berechtigung b;
        try {
            b = berechtigungen.berechtigung(auftrag.rolle(), auftrag.benutzerId());
        } catch (IllegalArgumentException e) {
            throw new UngueltigeAnfrage(e.getMessage());
        }
        Bestaetigungen best = auftrag.bestaetigungen() != null ? auftrag.bestaetigungen()
                : new Bestaetigungen(false, false, false);
        LocalDate heute = auftrag.stichtag() != null ? auftrag.stichtag() : LocalDate.now();
        return k.berechne(auftrag.anfrage(), b, best, heute);
    }

    private Tarifkern kern(String id) {
        return register.kern(id).orElseThrow(() -> new NichtGefunden("Tarifversion nicht vorhanden: " + id));
    }

    @ResponseStatus(HttpStatus.BAD_REQUEST)
    static class UngueltigeAnfrage extends RuntimeException {
        UngueltigeAnfrage(String m) {
            super(m);
        }
    }

    @ResponseStatus(HttpStatus.NOT_FOUND)
    static class NichtGefunden extends RuntimeException {
        NichtGefunden(String m) {
            super(m);
        }
    }

    public record Fehler(String fehler) {
    }

    @ExceptionHandler(UngueltigeAnfrage.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Fehler ungueltig(UngueltigeAnfrage e) {
        return new Fehler(e.getMessage());
    }

    @ExceptionHandler(NichtGefunden.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Fehler nichtGefunden(NichtGefunden e) {
        return new Fehler(e.getMessage());
    }
}

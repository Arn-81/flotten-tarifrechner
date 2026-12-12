package de.flotte.app.stammdaten;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import de.flotte.app.plattform.Audit;
import de.flotte.app.plattform.Fehler;

/**
 * Gemeinsame Stammdaten fuer Anbahnung und (spaeter) Sanierung: Vermittler, Rahmenvertraege, Wertelisten. Lesen
 * duerfen alle Angemeldeten, pflegen nur die Rolle STAMMDATEN.
 */
@RestController
@RequestMapping("/api/stammdaten")
public class StammdatenController {

    private final VermittlerRepository vermittler;
    private final RahmenvertragRepository rahmenvertraege;
    private final WertRepository werte;
    private final Audit audit;

    public StammdatenController(VermittlerRepository vermittler, RahmenvertragRepository rahmenvertraege,
                                WertRepository werte, Audit audit) {
        this.vermittler = vermittler;
        this.rahmenvertraege = rahmenvertraege;
        this.werte = werte;
        this.audit = audit;
    }

    // ------------------------------------------------------------------ Vermittler

    public record VermittlerDaten(Long id, String vermittlerNr, String name, Vertriebsweg vertriebsweg,
                                  String organisationseinheit, String servicebereich, String inkassoart,
                                  String maklersammelnummer, String betreuer, String anrede, String email,
                                  String emailCc, LocalDate gueltigVon, LocalDate gueltigBis, Boolean aktiv,
                                  Long version, String vertriebswegBestand) {
        public static VermittlerDaten von(Vermittler v) {
            return v == null ? null : new VermittlerDaten(v.getId(), v.getVermittlerNr(), v.getName(),
                    v.getVertriebsweg(), v.getOrganisationseinheit(), v.getServicebereich(), v.getInkassoart(),
                    v.getMaklersammelnummer(), v.getBetreuer(), v.getAnrede(), v.getEmail(), v.getEmailCc(),
                    v.getGueltigVon(), v.getGueltigBis(), v.isAktiv(), v.getVersion(), v.getVertriebswegBestand());
        }
    }

    /** Eine Seite einer Liste und die Gesamtzahl der Treffer. */
    public record Seite<T>(List<T> eintraege, long gesamt, int seite, int groesse) {
        static <E, T> Seite<T> von(Page<E> p, Function<E, T> abbild) {
            return new Seite<>(p.getContent().stream().map(abbild).toList(), p.getTotalElements(), p.getNumber(),
                    p.getSize());
        }
    }

    static final int MAX_SEITE = 200;

    static String suchbegriff(String suche) {
        return suche == null ? "" : suche.trim().toLowerCase();
    }

    static PageRequest seite(int seite, int groesse, Sort sortierung) {
        return PageRequest.of(Math.max(0, seite), Math.min(Math.max(1, groesse), MAX_SEITE), sortierung);
    }

    @GetMapping("/vermittler")
    public Seite<VermittlerDaten> vermittler(@RequestParam(required = false) String suche,
                                             @RequestParam(defaultValue = "0") int seite,
                                             @RequestParam(defaultValue = "50") int groesse) {
        return Seite.von(vermittler.suchen(suchbegriff(suche), seite(seite, groesse, Sort.by("vermittlerNr"))),
                VermittlerDaten::von);
    }

    /** Vorschlaege fuer Suchfelder (Vermittlerauswahl): die ersten Treffer zu Nummer oder Name. */
    @GetMapping("/vermittler/auswahl")
    public List<VermittlerDaten> vermittlerAuswahl(@RequestParam(required = false) String suche,
                                                   @RequestParam(defaultValue = "20") int anzahl) {
        return vermittler.suchen(suchbegriff(suche), seite(0, anzahl, Sort.by("name", "vermittlerNr")))
                .map(VermittlerDaten::von).getContent();
    }

    @GetMapping("/vermittler/{id}")
    public VermittlerDaten vermittlerEinzeln(@PathVariable Long id) {
        return VermittlerDaten.von(vermittler.findById(id)
                .orElseThrow(() -> new Fehler.NichtGefunden("Vermittler nicht vorhanden")));
    }

    @GetMapping("/vermittler/organisationseinheiten")
    public List<String> organisationseinheiten() {
        return vermittler.organisationseinheiten();
    }

    @PostMapping("/vermittler")
    @PreAuthorize("hasAuthority('STAMMDATEN')")
    @Transactional
    public VermittlerDaten vermittlerAnlegen(@RequestBody VermittlerDaten d) {
        Vermittler v = new Vermittler();
        vermittlerUebernehmen(v, d);
        v = vermittler.save(v);
        audit.ereignis("VERMITTLER", v.getId(), "ANGELEGT", v.getVermittlerNr());
        return VermittlerDaten.von(v);
    }

    @PutMapping("/vermittler/{id}")
    @PreAuthorize("hasAuthority('STAMMDATEN')")
    @Transactional
    public VermittlerDaten vermittlerAendern(@PathVariable Long id, @RequestBody VermittlerDaten d) {
        Vermittler v = vermittler.findById(id).orElseThrow(() -> new Fehler.NichtGefunden("Vermittler nicht vorhanden"));
        pruefeVersion(d.version(), v.getVersion());
        Map<String, Object> vorher = abbild(v);
        vermittlerUebernehmen(v, d);
        audit.aenderungen("VERMITTLER", v.getId(), vorher, abbild(v));
        return VermittlerDaten.von(vermittler.saveAndFlush(v));
    }

    /**
     * Abgleich einer Vermittlerliste (IF-06, monatlicher Import): Upsert ueber die Vermittlernummer. Ersetzt den
     * Excel-Import beider Access-Datenbanken.
     */
    @PostMapping("/vermittler/abgleich")
    @PreAuthorize("hasAuthority('STAMMDATEN')")
    @Transactional
    public Map<String, Object> vermittlerAbgleich(@RequestBody List<VermittlerDaten> liste) {
        int neu = 0;
        int geaendert = 0;
        List<String> fehler = new ArrayList<>();
        for (VermittlerDaten d : liste) {
            try {
                Vermittler v = d.vermittlerNr() == null ? null
                        : vermittler.findByVermittlerNr(d.vermittlerNr().trim()).orElse(null);
                if (v == null) {
                    v = new Vermittler();
                    vermittlerUebernehmen(v, d);
                    v = vermittler.save(v);
                    audit.ereignis("VERMITTLER", v.getId(), "ANGELEGT", "Abgleich");
                    neu++;
                } else {
                    Map<String, Object> vorher = abbild(v);
                    vermittlerUebernehmen(v, new VermittlerDaten(v.getId(), d.vermittlerNr(), d.name(),
                            d.vertriebsweg(), d.organisationseinheit(), d.servicebereich(), d.inkassoart(),
                            d.maklersammelnummer(), d.betreuer(), d.anrede() != null ? d.anrede() : v.getAnrede(),
                            d.email() != null ? d.email() : v.getEmail(),
                            d.emailCc() != null ? d.emailCc() : v.getEmailCc(), d.gueltigVon(), d.gueltigBis(),
                            d.aktiv(), null,
                            d.vertriebswegBestand() != null ? d.vertriebswegBestand() : v.getVertriebswegBestand()));
                    Map<String, Object> nachher = abbild(v);
                    if (!vorher.equals(nachher)) {
                        audit.aenderungen("VERMITTLER", v.getId(), vorher, nachher);
                        geaendert++;
                    }
                }
            } catch (Fehler.Unzulaessig | Fehler.Konflikt e) {
                fehler.add(d.vermittlerNr() + ": " + e.getMessage());
            }
        }
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("neu", neu);
        r.put("geaendert", geaendert);
        r.put("fehler", fehler);
        return r;
    }

    private void vermittlerUebernehmen(Vermittler v, VermittlerDaten d) {
        String nr = d.vermittlerNr() == null ? "" : d.vermittlerNr().trim();
        if (!Nummern.vermittlerNrGueltig(nr)) {
            throw new Fehler.Unzulaessig("Vermittlernummer ungültig (Format xxxx-xxxx-x mit Prüfziffer): " + nr);
        }
        vermittler.findByVermittlerNr(nr).filter(x -> !x.getId().equals(v.getId())).ifPresent(x -> {
            throw new Fehler.Konflikt("Vermittlernummer bereits vorhanden: " + nr);
        });
        if (d.name() == null || d.name().isBlank()) {
            throw new Fehler.Unzulaessig("Name des Vermittlers fehlt");
        }
        v.setVermittlerNr(nr);
        v.setName(d.name().trim());
        v.setVertriebsweg(d.vertriebsweg() == null ? Vertriebsweg.SONSTIGE : d.vertriebsweg());
        v.setOrganisationseinheit(leer(d.organisationseinheit()));
        v.setServicebereich(leer(d.servicebereich()));
        v.setInkassoart(leer(d.inkassoart()));
        v.setMaklersammelnummer(leer(d.maklersammelnummer()));
        v.setBetreuer(leer(d.betreuer()));
        v.setAnrede(leer(d.anrede()));
        v.setEmail(leer(d.email()));
        v.setEmailCc(leer(d.emailCc()));
        v.setGueltigVon(d.gueltigVon());
        v.setGueltigBis(d.gueltigBis());
        v.setAktiv(d.aktiv() == null || d.aktiv());
        v.setVertriebswegBestand(leer(d.vertriebswegBestand()));
    }

    private static Map<String, Object> abbild(Vermittler v) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("vermittlerNr", v.getVermittlerNr());
        m.put("name", v.getName());
        m.put("vertriebsweg", v.getVertriebsweg());
        m.put("organisationseinheit", v.getOrganisationseinheit());
        m.put("servicebereich", v.getServicebereich());
        m.put("inkassoart", v.getInkassoart());
        m.put("maklersammelnummer", v.getMaklersammelnummer());
        m.put("betreuer", v.getBetreuer());
        m.put("anrede", v.getAnrede());
        m.put("email", v.getEmail());
        m.put("emailCc", v.getEmailCc());
        m.put("gueltigVon", v.getGueltigVon());
        m.put("gueltigBis", v.getGueltigBis());
        m.put("aktiv", v.isAktiv());
        m.put("vertriebswegBestand", v.getVertriebswegBestand());
        return m;
    }

    // ------------------------------------------------------------------ Rahmenvertraege

    public record RahmenvertragDaten(Long id, String rahmenpolice, String kundeName, String kundenNr,
                                     Long vermittlerId, String vermittlerNr, String branche, String status,
                                     LocalDate beginn, LocalDate storno, String hauptfaelligkeit,
                                     Boolean ibapKlausel, String tarifart, Integer anzahlRisiken, Long version) {
        public static RahmenvertragDaten von(Rahmenvertrag r) {
            return r == null ? null : new RahmenvertragDaten(r.getId(), r.getRahmenpolice(), r.getKundeName(),
                    r.getKundenNr(), r.getVermittler() == null ? null : r.getVermittler().getId(),
                    r.getVermittler() == null ? null : r.getVermittler().getVermittlerNr(), r.getBranche(),
                    r.getStatus(), r.getBeginn(), r.getStorno(), r.getHauptfaelligkeit(), r.isIbapKlausel(),
                    r.getTarifart(), r.getAnzahlRisiken(), r.getVersion());
        }
    }

    @GetMapping("/rahmenvertraege")
    public Seite<RahmenvertragDaten> rahmenvertraege(@RequestParam(required = false) String suche,
                                                     @RequestParam(defaultValue = "0") int seite,
                                                     @RequestParam(defaultValue = "50") int groesse) {
        return Seite.von(rahmenvertraege.suchen(suchbegriff(suche), seite(seite, groesse, Sort.by("rahmenpolice"))),
                RahmenvertragDaten::von);
    }

    @PostMapping("/rahmenvertraege")
    @PreAuthorize("hasAuthority('STAMMDATEN')")
    @Transactional
    public RahmenvertragDaten rahmenvertragAnlegen(@RequestBody RahmenvertragDaten d) {
        Rahmenvertrag r = new Rahmenvertrag();
        rahmenvertragUebernehmen(r, d);
        r = rahmenvertraege.save(r);
        audit.ereignis("RAHMENVERTRAG", r.getId(), "ANGELEGT", r.getRahmenpolice());
        return RahmenvertragDaten.von(r);
    }

    @PutMapping("/rahmenvertraege/{id}")
    @PreAuthorize("hasAuthority('STAMMDATEN')")
    @Transactional
    public RahmenvertragDaten rahmenvertragAendern(@PathVariable Long id, @RequestBody RahmenvertragDaten d) {
        Rahmenvertrag r = rahmenvertraege.findById(id)
                .orElseThrow(() -> new Fehler.NichtGefunden("Rahmenvertrag nicht vorhanden"));
        pruefeVersion(d.version(), r.getVersion());
        rahmenvertragUebernehmen(r, d);
        audit.ereignis("RAHMENVERTRAG", r.getId(), "GEAENDERT", r.getRahmenpolice());
        return RahmenvertragDaten.von(rahmenvertraege.saveAndFlush(r));
    }

    private void rahmenvertragUebernehmen(Rahmenvertrag r, RahmenvertragDaten d) {
        String rp = d.rahmenpolice() == null ? "" : d.rahmenpolice().trim();
        if (!Nummern.rahmenpoliceGueltig(rp)) {
            throw new Fehler.Unzulaessig("Rahmenpolice ungültig (Format 40-nnnnnnn-nn): " + rp);
        }
        rahmenvertraege.findByRahmenpolice(rp).filter(x -> !x.getId().equals(r.getId())).ifPresent(x -> {
            throw new Fehler.Konflikt("Rahmenpolice bereits vorhanden: " + rp);
        });
        if (d.kundeName() == null || d.kundeName().isBlank()) {
            throw new Fehler.Unzulaessig("Kunde fehlt");
        }
        r.setRahmenpolice(rp);
        r.setKundeName(d.kundeName().trim());
        r.setKundenNr(leer(d.kundenNr()));
        r.setVermittler(d.vermittlerId() == null ? null : vermittler.findById(d.vermittlerId())
                .orElseThrow(() -> new Fehler.Unzulaessig("Vermittler nicht vorhanden")));
        r.setBranche(leer(d.branche()));
        r.setStatus(d.status() == null || d.status().isBlank() ? "AKTIV" : d.status());
        r.setBeginn(d.beginn());
        r.setStorno(d.storno());
        r.setHauptfaelligkeit(leer(d.hauptfaelligkeit()));
        r.setIbapKlausel(Boolean.TRUE.equals(d.ibapKlausel()));
        r.setTarifart(leer(d.tarifart()));
        r.setAnzahlRisiken(d.anzahlRisiken());
    }

    // ------------------------------------------------------------------ Wertelisten

    public record WertDaten(Long id, String typ, String wert, int sortierung, boolean aktiv) {
    }

    @GetMapping("/wertelisten/{typ}")
    public List<WertDaten> werteliste(@PathVariable String typ) {
        return werte.findByTypOrderBySortierungAscWertAsc(typ.toUpperCase()).stream()
                .map(w -> new WertDaten(w.getId(), w.getTyp(), w.getWert(), w.getSortierung(), w.isAktiv())).toList();
    }

    @PostMapping("/wertelisten/{typ}")
    @PreAuthorize("hasAuthority('STAMMDATEN')")
    @Transactional
    public WertDaten wertAnlegen(@PathVariable String typ, @RequestBody WertDaten d) {
        if (d.wert() == null || d.wert().isBlank()) {
            throw new Fehler.Unzulaessig("Wert fehlt");
        }
        if (werte.findByTypAndWert(typ.toUpperCase(), d.wert().trim()).isPresent()) {
            throw new Fehler.Konflikt("Wert bereits vorhanden");
        }
        Wert w = werte.save(new Wert(typ.toUpperCase(), d.wert().trim(), d.sortierung()));
        return new WertDaten(w.getId(), w.getTyp(), w.getWert(), w.getSortierung(), w.isAktiv());
    }

    // ------------------------------------------------------------------ Hilfen

    static void pruefeVersion(Long erwartet, long ist) {
        if (erwartet != null && erwartet != ist) {
            throw new Fehler.Konflikt("Der Datensatz wurde inzwischen von jemand anderem geändert. Bitte neu laden.");
        }
    }

    static String leer(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}

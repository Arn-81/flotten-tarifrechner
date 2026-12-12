package de.flotte.app.angebot;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import de.flotte.app.dokumente.Dokument;
import de.flotte.app.dokumente.DokumentRepository;
import de.flotte.app.kommunikation.Nachricht;
import de.flotte.app.kommunikation.NachrichtRepository;
import de.flotte.app.plattform.AuditEintrag;
import de.flotte.app.plattform.AuditRepository;
import de.flotte.app.stammdaten.StammdatenController.VermittlerDaten;
import de.flotte.tarif.kern.api.Bestaetigungen;
import de.flotte.tarif.kern.api.Ergebnis;
import de.flotte.tarif.kern.api.Flottenanfrage;

/** REST-Schnittstelle fuer Anfragen und ihre Angebote. Schreiben nur mit Rolle SACHBEARBEITUNG. */
@RestController
@RequestMapping("/api")
public class AnfrageController {

    private static final String SCHREIBEN = "hasAuthority('SACHBEARBEITUNG')";

    private final AnfrageDienst anfragen;
    private final AnfrageRepository anfrageRepo;
    private final AngebotDienst angebote;
    private final StatusEintragRepository historie;
    private final DokumentRepository dokumente;
    private final NachrichtRepository nachrichten;
    private final AuditRepository audit;

    public AnfrageController(AnfrageDienst anfragen, AnfrageRepository anfrageRepo, AngebotDienst angebote,
                             StatusEintragRepository historie, DokumentRepository dokumente,
                             NachrichtRepository nachrichten, AuditRepository audit) {
        this.anfragen = anfragen;
        this.anfrageRepo = anfrageRepo;
        this.angebote = angebote;
        this.historie = historie;
        this.dokumente = dokumente;
        this.nachrichten = nachrichten;
        this.audit = audit;
    }

    // ------------------------------------------------------------------ Sichten

    public record StatusInfo(String name, int code, String bezeichnung, boolean abschliessend, String phase,
                             String amZug) {
        static StatusInfo von(AnfrageStatus s) {
            return new StatusInfo(s.name(), s.code(), s.bezeichnung(), s.abschliessend(), s.phase().name(),
                    s.amZug().name());
        }
    }

    /** Moeglicher Statuswechsel mit den Angaben, die dafuer noch fehlen (leer = jetzt moeglich). */
    public record StatusWahl(StatusInfo status, List<String> fehlt) {
    }

    public record AnfrageZeile(Long id, String rahmenpolice, String flottenname, String vermittlerNr,
                               String vermittlerName, StatusInfo status, LocalDate eingangsdatum,
                               LocalDate versicherungsbeginn, Integer anzahlFlottenrisiken, BigDecimal angebotspreis,
                               String zustaendig, LocalDateTime geaendertAm, LocalDateTime statusSeit,
                               String zustaendigName) {
        static AnfrageZeile von(Anfrage a, LocalDateTime statusSeit) {
            return new AnfrageZeile(a.getId(), a.getRahmenpolice(), a.getFlottenname(),
                    a.getVermittler() == null ? null : a.getVermittler().getVermittlerNr(),
                    a.getVermittler() == null ? null : a.getVermittler().getName(), StatusInfo.von(a.getStatus()),
                    a.getEingangsdatum(), a.getVersicherungsbeginn(), a.getAnzahlFlottenrisiken(),
                    a.getAngebotspreis(), a.getZustaendig() == null ? null : a.getZustaendig().getKennung(),
                    a.getGeaendertAm(), statusSeit,
                    a.getZustaendig() == null ? null : a.getZustaendig().getName());
        }
    }

    public record AngebotZeile(Long id, int nummer, String bezeichnung, boolean hauptangebot, String status,
                               String tarifversion, String tarifrolle, BigDecimal beitragNetto,
                               BigDecimal beitragBrutto, BigDecimal nachlass, BigDecimal zuschlag,
                               BigDecimal agenturRabatt, Integer anzahlFahrzeuge, LocalDate stichtag,
                               LocalDateTime berechnetAm, String berechnetVon, long version) {
        static AngebotZeile von(Angebot g) {
            return new AngebotZeile(g.getId(), g.getNummer(), g.getBezeichnung(), g.isHauptangebot(),
                    g.getStatus().name(), g.getTarifversion(), g.getTarifrolle(), g.getBeitragNetto(),
                    g.getBeitragBrutto(), g.getNachlass(), g.getZuschlag(), g.getAgenturRabatt(),
                    g.getAnzahlFahrzeuge(), g.getStichtag(), g.getBerechnetAm(), g.getBerechnetVon(), g.getVersion());
        }
    }

    public record HistorieZeile(StatusInfo status, LocalDateTime zeitpunkt, String benutzer, String bemerkung) {
    }

    public record DokumentZeile(Long id, String art, String dateiname, long groesse, String angebote,
                                LocalDateTime erzeugtAm, String erzeugtVon) {
        public static DokumentZeile von(Dokument d) {
            return new DokumentZeile(d.getId(), d.getArt(), d.getDateiname(), d.getGroesse(), d.getAngebote(),
                    d.getErzeugtAm(), d.getErzeugtVon());
        }
    }

    public record NachrichtZeile(Long id, String vorlage, String an, String anFachlich, String cc, String betreff,
                                 String anlagen, String versandmodus, String status, String fehler, String ablage,
                                 LocalDateTime versandtAm, String versandtVon) {
        public static NachrichtZeile von(Nachricht n) {
            return new NachrichtZeile(n.getId(), n.getVorlage(), n.getAn(), n.getAnFachlich(), n.getCc(),
                    n.getBetreff(), n.getAnlagen(), n.getVersandmodus(), n.getStatus(), n.getFehler(), n.getAblage(),
                    n.getVersandtAm(), n.getVersandtVon());
        }
    }

    public record AnfrageDetail(Long id, String rahmenpolice, String flottenname, VermittlerDaten vermittler,
                                Long rahmenvertragId, String branche, String brancheInfo, String vorversicherer,
                                Integer anzahlFlottenrisiken, LocalDate versicherungsbeginn, LocalDate eingangsdatum,
                                String quelle, StatusInfo status, LocalDateTime statusSeit,
                                List<StatusWahl> folgestatus, Long zustaendigId,
                                String zustaendig, BigDecimal nachlass, BigDecimal zuschlag,
                                BigDecimal closingNachlass, BigDecimal angebotspreis, LocalDate weiterleitungKuAm,
                                String bemerkungOeffentlich, String bemerkungIntern, long version,
                                LocalDateTime angelegtAm, String angelegtVon, LocalDateTime geaendertAm,
                                String geaendertVon, List<String> hinweise, List<HistorieZeile> historie,
                                List<AngebotZeile> angebote, List<DokumentZeile> dokumente,
                                List<NachrichtZeile> nachrichten, String ergebnisGrund,
                                String ergebnisGrundBezeichnung) {
    }

    /** Auswahl fuer den Grund bei verlorenem bzw. nicht abgegebenem Angebot (Gewinn-/Verlustanalyse). */
    public record GrundWahl(String name, String bezeichnung, List<String> status) {
    }

    /** @param ergebnisGrund optional, nur bei „Vom Kunden abgelehnt“ und „Kein Angebot“ */
    public record StatusWechsel(AnfrageStatus status, String bemerkung, Long version, Ergebnisgrund ergebnisGrund) {
    }

    public record AngebotDetail(AngebotZeile angebot, Flottenanfrage eingabe, Bestaetigungen bestaetigungen,
                                Ergebnis ergebnis) {
    }

    public record RechenAntwort(boolean gespeichert, AngebotZeile angebot, Ergebnis ergebnis) {
        static RechenAntwort von(AngebotDienst.Rechenlauf r) {
            return new RechenAntwort(r.angebot() != null, r.angebot() == null ? null : AngebotZeile.von(r.angebot()),
                    r.ergebnis());
        }
    }

    public record NeuRechnen(AngebotDienst.Auftrag auftrag, Long version) {
    }

    // ------------------------------------------------------------------ Anfragen

    @GetMapping("/anfragestatus")
    public List<StatusInfo> statuswerte() {
        return Arrays.stream(AnfrageStatus.values()).map(StatusInfo::von).toList();
    }

    @GetMapping("/ergebnisgruende")
    public List<GrundWahl> ergebnisgruende() {
        return Arrays.stream(Ergebnisgrund.values()).map(g -> new GrundWahl(g.name(), g.bezeichnung(),
                (g.status() == null ? List.of(AnfrageStatus.NICHT_ANGENOMMEN, AnfrageStatus.ABGABE_ABGELEHNT)
                        : List.of(g.status())).stream().map(Enum::name).toList())).toList();
    }

    @GetMapping("/anfragen")
    public List<AnfrageZeile> liste(@RequestParam(required = false) AnfrageStatus status,
                                    @RequestParam(required = false) String suche) {
        String s = suche == null ? "" : suche.trim().toLowerCase();
        Map<Long, LocalDateTime> seit = new HashMap<>();
        for (Object[] z : historie.letzteWechsel()) {
            seit.put((Long) z[0], (LocalDateTime) z[1]);
        }
        return anfrageRepo.findAllByOrderByEingangsdatumDescIdDesc().stream()
                .filter(a -> status == null || a.getStatus() == status)
                .filter(a -> s.isEmpty() || a.getRahmenpolice().contains(s)
                        || a.getFlottenname().toLowerCase().contains(s)
                        || (a.getVermittler() != null && (a.getVermittler().getVermittlerNr().contains(s)
                        || a.getVermittler().getName().toLowerCase().contains(s))))
                .map(a -> AnfrageZeile.von(a, seit.get(a.getId()))).toList();
    }

    @GetMapping("/anfragen/{id}")
    public AnfrageDetail detail(@PathVariable Long id) {
        return detailVon(anfragen.laden(id));
    }

    @PostMapping("/anfragen")
    @PreAuthorize(SCHREIBEN)
    public AnfrageDetail anlegen(@RequestBody AnfrageDienst.AnfrageDaten d) {
        return detailVon(anfragen.anlegen(d));
    }

    @PutMapping("/anfragen/{id}")
    @PreAuthorize(SCHREIBEN)
    public AnfrageDetail aendern(@PathVariable Long id, @RequestBody AnfrageDienst.AnfrageDaten d) {
        return detailVon(anfragen.aendern(id, d));
    }

    @PostMapping("/anfragen/{id}/status")
    @PreAuthorize(SCHREIBEN)
    public AnfrageDetail status(@PathVariable Long id, @RequestBody StatusWechsel w) {
        return detailVon(anfragen.statusWechseln(id, w.status(), w.bemerkung(), w.version(), w.ergebnisGrund()));
    }

    @GetMapping("/anfragen/{id}/audit")
    public List<AuditEintrag> auditLog(@PathVariable Long id) {
        anfragen.laden(id);
        return audit.findByObjektTypAndObjektIdOrderByIdAsc(AnfrageDienst.OBJEKT, id);
    }

    // ------------------------------------------------------------------ Angebote

    @GetMapping("/anfragen/{id}/rechner-vorlage")
    public Flottenanfrage vorlage(@PathVariable Long id) {
        return angebote.vorlage(id);
    }

    /**
     * Vorlage aus einer Proberechnung: deren Eingaben, ergaenzt um die Kopfdaten der Anfrage (Flottenname,
     * Rahmenpolice, Vermittler; leere Felder aus der Anfrage vorbelegt). Gespeichert wird erst beim Rechnen.
     */
    @PostMapping("/anfragen/{id}/rechner-vorlage")
    public Flottenanfrage vorlageAusProbe(@PathVariable Long id, @RequestBody Flottenanfrage probe) {
        return angebote.vorlageAus(id, probe);
    }

    @PostMapping("/anfragen/{id}/angebote")
    @PreAuthorize(SCHREIBEN)
    public RechenAntwort rechnen(@PathVariable Long id, @RequestBody AngebotDienst.Auftrag auftrag) {
        return RechenAntwort.von(angebote.rechnenUndAnlegen(id, auftrag));
    }

    @GetMapping("/angebote/{id}")
    public AngebotDetail angebot(@PathVariable Long id) {
        Angebot g = angebote.laden(id);
        return new AngebotDetail(AngebotZeile.von(g), angebote.eingabe(g), null, angebote.ergebnis(g));
    }

    @PutMapping("/angebote/{id}")
    @PreAuthorize(SCHREIBEN)
    public RechenAntwort neuRechnen(@PathVariable Long id, @RequestBody NeuRechnen n) {
        return RechenAntwort.von(angebote.neuRechnen(id, n.auftrag(), n.version()));
    }

    @PostMapping("/angebote/{id}/hauptangebot")
    @PreAuthorize(SCHREIBEN)
    public AngebotZeile hauptangebot(@PathVariable Long id) {
        return AngebotZeile.von(angebote.zumHauptangebot(id));
    }

    @DeleteMapping("/angebote/{id}")
    @PreAuthorize(SCHREIBEN)
    public AngebotZeile verwerfen(@PathVariable Long id) {
        return AngebotZeile.von(angebote.verwerfen(id));
    }

    // ------------------------------------------------------------------ Hilfen

    AnfrageDetail detailVon(Anfrage a) {
        AnfrageRegeln.Pruefung p = anfragen.pruefung(a);
        List<StatusEintrag> verlauf = historie.findByAnfrageIdOrderByIdAsc(a.getId());
        return new AnfrageDetail(a.getId(), a.getRahmenpolice(), a.getFlottenname(),
                VermittlerDaten.von(a.getVermittler()),
                a.getRahmenvertrag() == null ? null : a.getRahmenvertrag().getId(), a.getBranche(),
                a.getBrancheInfo(), a.getVorversicherer(), a.getAnzahlFlottenrisiken(), a.getVersicherungsbeginn(),
                a.getEingangsdatum(), a.getQuelle().name(), StatusInfo.von(a.getStatus()),
                verlauf.isEmpty() ? null : verlauf.get(verlauf.size() - 1).getZeitpunkt(),
                anfragen.folgestatus(a).stream()
                        .map(z -> new StatusWahl(StatusInfo.von(z), anfragen.fehltFuer(a, z))).toList(),
                a.getZustaendig() == null ? null : a.getZustaendig().getId(),
                a.getZustaendig() == null ? null : a.getZustaendig().getKennung(), a.getNachlass(), a.getZuschlag(),
                a.getClosingNachlass(), a.getAngebotspreis(), a.getWeiterleitungKuAm(), a.getBemerkungOeffentlich(),
                a.getBemerkungIntern(), a.getVersion(), a.getAngelegtAm(), a.getAngelegtVon(), a.getGeaendertAm(),
                a.getGeaendertVon(), p.hinweise(),
                verlauf.stream()
                        .map(h -> new HistorieZeile(StatusInfo.von(h.getStatus()), h.getZeitpunkt(), h.getBenutzer(),
                                h.getBemerkung())).toList(),
                angebote.zurAnfrage(a.getId()).stream().map(AngebotZeile::von).toList(),
                dokumente.findByAnfrageIdOrderByIdDesc(a.getId()).stream().map(DokumentZeile::von).toList(),
                nachrichten.findByAnfrageIdOrderByIdDesc(a.getId()).stream().map(NachrichtZeile::von).toList(),
                a.getErgebnisGrund() == null ? null : a.getErgebnisGrund().name(),
                a.getErgebnisGrund() == null ? null : a.getErgebnisGrund().bezeichnung());
    }
}

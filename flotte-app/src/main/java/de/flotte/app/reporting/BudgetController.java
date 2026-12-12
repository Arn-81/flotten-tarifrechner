package de.flotte.app.reporting;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import de.flotte.app.plattform.AktuellerBenutzer;
import de.flotte.app.plattform.Audit;
import de.flotte.app.plattform.Fehler;
import de.flotte.app.sanierung.Massnahme;
import de.flotte.app.sanierung.MassnahmeRepository;
import de.flotte.app.stammdaten.Vermittler;
import de.flotte.app.stammdaten.VermittlerRepository;
import de.flotte.app.stammdaten.Vertriebsweg;

/**
 * Pflege des Vertriebsbudgets (bisher Formular AdminVertriebsbudget) und Erfassung je Massnahme: Budgetverwendung
 * (bisher MassnahmeBearbeitungsformularVertriebsbudget) und Gruende fuer Abweichungen von der Erwartung (bisher
 * Datenlage). Grundlage fuer Budget- und Abweichungsanalyse im Dashboard.
 */
@RestController
@RequestMapping("/api/sanierung")
@PreAuthorize("hasAuthority('SANIERUNG')")
public class BudgetController {

    private final VertriebsbudgetRepository budgets;
    private final MassnahmeBudgetRepository verwendungen;
    private final MassnahmeAbweichungRepository abweichungen;
    private final MassnahmeRepository massnahmen;
    private final VermittlerRepository vermittler;
    private final AktuellerBenutzer aktuell;
    private final Audit audit;

    public BudgetController(VertriebsbudgetRepository budgets, MassnahmeBudgetRepository verwendungen,
                            MassnahmeAbweichungRepository abweichungen, MassnahmeRepository massnahmen,
                            VermittlerRepository vermittler, AktuellerBenutzer aktuell, Audit audit) {
        this.budgets = budgets;
        this.verwendungen = verwendungen;
        this.abweichungen = abweichungen;
        this.massnahmen = massnahmen;
        this.vermittler = vermittler;
        this.aktuell = aktuell;
        this.audit = audit;
    }

    public record Wahl(String name, String bezeichnung) {
    }

    public record BudgetSicht(Long id, int jahr, String art, String artText, String organisationseinheit,
                              String vertriebsweg, String vertriebswegText, BigDecimal betrag, String bemerkung,
                              long version) {
        static BudgetSicht von(Vertriebsbudget b) {
            return new BudgetSicht(b.getId(), b.getJahr(), b.getArt().name(), b.getArt().bezeichnung(),
                    b.getOrganisationseinheit(), b.getVertriebsweg() == null ? null : b.getVertriebsweg().name(),
                    b.getVertriebsweg() == null ? null : b.getVertriebsweg().bezeichnung(), b.getBetrag(),
                    b.getBemerkung(), b.getVersion());
        }
    }

    public record BudgetListe(int jahr, List<BudgetSicht> budgets, List<String> organisationen, List<Wahl> arten,
                              List<Wahl> vertriebswege) {
    }

    public record BudgetDaten(Integer jahr, Budgetart art, String organisationseinheit, Vertriebsweg vertriebsweg,
                              BigDecimal betrag, String bemerkung, Long version) {
    }

    @GetMapping("/budget")
    public BudgetListe budget(@RequestParam int jahr) {
        return new BudgetListe(jahr, budgets.findByJahrOrderByArtAscOrganisationseinheitAscVertriebswegAsc(jahr)
                .stream().map(BudgetSicht::von).toList(),
                vermittler.findAll().stream().map(Vermittler::getOrganisationseinheit)
                        .filter(o -> o != null && !o.isBlank()).distinct().sorted().toList(),
                Arrays.stream(Budgetart.values()).map(a -> new Wahl(a.name(), a.bezeichnung())).toList(),
                List.of(new Wahl(Vertriebsweg.MAKLER.name(), Vertriebsweg.MAKLER.bezeichnung()),
                        new Wahl(Vertriebsweg.AUSSENDIENST.name(), Vertriebsweg.AUSSENDIENST.bezeichnung())));
    }

    @PostMapping("/budget")
    @Transactional
    public BudgetSicht budgetAnlegen(@RequestBody BudgetDaten d) {
        if (d.jahr() == null || d.art() == null) {
            throw new Fehler.Unzulaessig("Jahr und Budgetart fehlen.");
        }
        Vertriebsbudget b = new Vertriebsbudget(d.jahr(), d.art());
        uebernehmen(b, d);
        b = budgets.save(b);
        audit.ereignis("VERTRIEBSBUDGET", b.getId(), "ANGELEGT", text(b));
        return BudgetSicht.von(b);
    }

    @PutMapping("/budget/{id}")
    @Transactional
    public BudgetSicht budgetAendern(@PathVariable Long id, @RequestBody BudgetDaten d) {
        Vertriebsbudget b = budgets.findById(id).orElseThrow(() -> new Fehler.NichtGefunden("Budget nicht vorhanden"));
        if (d.version() != null && d.version() != b.getVersion()) {
            throw new Fehler.Konflikt("Das Budget wurde inzwischen geändert. Bitte neu laden.");
        }
        if (d.art() != null) {
            b.setArt(d.art());
        }
        uebernehmen(b, d);
        audit.ereignis("VERTRIEBSBUDGET", b.getId(), "GEAENDERT", text(b));
        return BudgetSicht.von(budgets.saveAndFlush(b));
    }

    @DeleteMapping("/budget/{id}")
    @Transactional
    public void budgetLoeschen(@PathVariable Long id) {
        Vertriebsbudget b = budgets.findById(id).orElseThrow(() -> new Fehler.NichtGefunden("Budget nicht vorhanden"));
        audit.ereignis("VERTRIEBSBUDGET", b.getId(), "GELOESCHT", text(b));
        budgets.delete(b);
    }

    private void uebernehmen(Vertriebsbudget b, BudgetDaten d) {
        if (d.betrag() == null || d.betrag().signum() < 0) {
            throw new Fehler.Unzulaessig("Bitte einen Betrag ab 0 € angeben.");
        }
        if (b.getArt() == Budgetart.RD_VD) {
            if (d.organisationseinheit() == null || d.organisationseinheit().isBlank()) {
                throw new Fehler.Unzulaessig("Für ein RD-/VD-Budget bitte die RD/VD angeben.");
            }
            b.setOrganisationseinheit(d.organisationseinheit().trim());
            b.setVertriebsweg(null);
        } else {
            if (d.vertriebsweg() == null) {
                throw new Fehler.Unzulaessig("Für das Budget des Direktionsbeauftragten bitte den Vertriebsweg angeben.");
            }
            b.setVertriebsweg(d.vertriebsweg());
            b.setOrganisationseinheit(null);
        }
        boolean doppelt = budgets.findByJahrOrderByArtAscOrganisationseinheitAscVertriebswegAsc(b.getJahr()).stream()
                .anyMatch(x -> !x.getId().equals(b.getId()) && x.getArt() == b.getArt()
                        && java.util.Objects.equals(lower(x.getOrganisationseinheit()), lower(b.getOrganisationseinheit()))
                        && x.getVertriebsweg() == b.getVertriebsweg());
        if (doppelt) {
            throw new Fehler.Konflikt("Für diese Einheit gibt es im Jahr " + b.getJahr() + " schon ein Budget.");
        }
        b.setBetrag(d.betrag());
        b.setBemerkung(d.bemerkung() == null || d.bemerkung().isBlank() ? null : d.bemerkung().trim());
        b.setGeaendertVon(aktuell.kennung());
    }

    private static String lower(String s) {
        return s == null ? null : s.toLowerCase(java.util.Locale.ROOT);
    }

    private static String text(Vertriebsbudget b) {
        return b.getJahr() + " " + b.getArt().bezeichnung() + " "
                + (b.getOrganisationseinheit() != null ? b.getOrganisationseinheit()
                : b.getVertriebsweg() == null ? "" : b.getVertriebsweg().bezeichnung()) + ": " + b.getBetrag();
    }

    // ------------------------------------------------------------------ je Massnahme

    public record VerwendungSicht(Long id, String art, String artText, BigDecimal betrag, String bemerkung,
                                  java.time.LocalDateTime erfasstAm, String erfasstVon) {
    }

    public record AbweichungSicht(Long id, String grund, String grundText, BigDecimal betrag, String bemerkung,
                                  java.time.LocalDateTime erfasstAm, String erfasstVon) {
    }

    public record MassnahmeBudgetSicht(Long massnahmeId, BigDecimal erwartung, BigDecimal gesamtergebnis,
                                       BigDecimal abweichung, List<VerwendungSicht> verwendungen,
                                       List<AbweichungSicht> abweichungen, List<Wahl> budgetarten,
                                       List<Wahl> gruende) {
    }

    public record VerwendungDaten(Budgetart art, BigDecimal betrag, String bemerkung) {
    }

    public record AbweichungDaten(Abweichungsgrund grund, BigDecimal betrag, String bemerkung) {
    }

    @GetMapping("/massnahmen/{id}/budget")
    public MassnahmeBudgetSicht massnahme(@PathVariable Long id) {
        Massnahme m = massnahmen.findById(id).orElseThrow(() -> new Fehler.NichtGefunden("Maßnahme nicht vorhanden"));
        BigDecimal erw = m.getRentaErwartungEuro();
        return new MassnahmeBudgetSicht(id, erw, m.getGesamtergebnis(),
                erw == null ? null : Merkmale.null0(m.getGesamtergebnis()).subtract(erw),
                verwendungen.findByMassnahmeIdOrderByIdAsc(id).stream().map(v -> new VerwendungSicht(v.getId(),
                        v.getArt().name(), v.getArt().bezeichnung(), v.getBetrag(), v.getBemerkung(),
                        v.getErfasstAm(), v.getErfasstVon())).toList(),
                abweichungen.findByMassnahmeIdOrderByIdAsc(id).stream().map(a -> new AbweichungSicht(a.getId(),
                        a.getGrund().name(), a.getGrund().bezeichnung(), a.getBetrag(), a.getBemerkung(),
                        a.getErfasstAm(), a.getErfasstVon())).toList(),
                Arrays.stream(Budgetart.values()).map(a -> new Wahl(a.name(), a.bezeichnung())).toList(),
                Arrays.stream(Abweichungsgrund.values()).map(a -> new Wahl(a.name(), a.bezeichnung())).toList());
    }

    @PostMapping("/massnahmen/{id}/budget")
    @Transactional
    public MassnahmeBudgetSicht verwendungErfassen(@PathVariable Long id, @RequestBody VerwendungDaten d) {
        vorhanden(id);
        if (d.art() == null || d.betrag() == null || d.betrag().signum() <= 0) {
            throw new Fehler.Unzulaessig("Bitte Budgetart und einen Betrag über 0 € angeben.");
        }
        MassnahmeBudget v = verwendungen.save(new MassnahmeBudget(id, d.art(), d.betrag(), leer(d.bemerkung()),
                aktuell.kennung()));
        audit.ereignis("MASSNAHME", id, "BUDGET", v.getArt().bezeichnung() + ": " + v.getBetrag());
        return massnahme(id);
    }

    @DeleteMapping("/massnahmen/{id}/budget/{vid}")
    @Transactional
    public MassnahmeBudgetSicht verwendungLoeschen(@PathVariable Long id, @PathVariable Long vid) {
        MassnahmeBudget v = verwendungen.findById(vid).filter(x -> x.getMassnahmeId().equals(id))
                .orElseThrow(() -> new Fehler.NichtGefunden("Eintrag nicht vorhanden"));
        verwendungen.delete(v);
        audit.ereignis("MASSNAHME", id, "BUDGET_ENTFERNT", v.getArt().bezeichnung() + ": " + v.getBetrag());
        return massnahme(id);
    }

    @PostMapping("/massnahmen/{id}/abweichungen")
    @Transactional
    public MassnahmeBudgetSicht abweichungErfassen(@PathVariable Long id, @RequestBody AbweichungDaten d) {
        vorhanden(id);
        if (d.grund() == null) {
            throw new Fehler.Unzulaessig("Bitte einen Grund auswählen.");
        }
        MassnahmeAbweichung a = abweichungen.save(new MassnahmeAbweichung(id, d.grund(), d.betrag(),
                leer(d.bemerkung()), aktuell.kennung()));
        audit.ereignis("MASSNAHME", id, "ABWEICHUNG", a.getGrund().bezeichnung()
                + (a.getBetrag() == null ? "" : ": " + a.getBetrag()));
        return massnahme(id);
    }

    @DeleteMapping("/massnahmen/{id}/abweichungen/{aid}")
    @Transactional
    public MassnahmeBudgetSicht abweichungLoeschen(@PathVariable Long id, @PathVariable Long aid) {
        MassnahmeAbweichung a = abweichungen.findById(aid).filter(x -> x.getMassnahmeId().equals(id))
                .orElseThrow(() -> new Fehler.NichtGefunden("Eintrag nicht vorhanden"));
        abweichungen.delete(a);
        audit.ereignis("MASSNAHME", id, "ABWEICHUNG_ENTFERNT", a.getGrund().bezeichnung());
        return massnahme(id);
    }

    private void vorhanden(Long id) {
        if (!massnahmen.existsById(id)) {
            throw new Fehler.NichtGefunden("Maßnahme nicht vorhanden");
        }
    }

    private static String leer(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}

package de.flotte.app.sanierung;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import de.flotte.app.plattform.BenutzerRepository;
import de.flotte.app.plattform.FlotteEigenschaften;
import de.flotte.app.stammdaten.Nummern;
import de.flotte.app.stammdaten.Rahmenvertrag;
import de.flotte.app.stammdaten.RahmenvertragRepository;
import de.flotte.app.stammdaten.Vermittler;
import de.flotte.app.stammdaten.VermittlerRepository;

/**
 * Grundausstattung des Moduls: Aktionsrunde 2026 mit dem Gruende-Katalog 2026 und den Bot-Regeln aus der
 * Produktivdatenbank (Vorlauf 60 Tage fuer Aktion 1, 2, 3, 5; Sammelabrechnung inaktiv). Mit eingeschalteten
 * Demo-Daten zusaetzlich einige erfundene Rahmenvertraege und Massnahmen – keine Daten aus den Access-Datenbanken.
 */
@Component
@Order(2)
public class SanierungStart implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(SanierungStart.class);
    static final int JAHR = 2026;

    private final AktionsrundeRepository runden;
    private final GrundRepository gruende;
    private final BotExportregelRepository regeln;
    private final MassnahmeRepository massnahmen;
    private final MassnahmeDienst dienst;
    private final VermittlerRepository vermittler;
    private final RahmenvertragRepository vertraege;
    private final FlotteEigenschaften eigenschaften;
    private final BenutzerRepository benutzer;

    public SanierungStart(AktionsrundeRepository runden, GrundRepository gruende, BotExportregelRepository regeln,
                          MassnahmeRepository massnahmen, MassnahmeDienst dienst, VermittlerRepository vermittler,
                          RahmenvertragRepository vertraege, FlotteEigenschaften eigenschaften,
                          BenutzerRepository benutzer) {
        this.benutzer = benutzer;
        this.runden = runden;
        this.gruende = gruende;
        this.regeln = regeln;
        this.massnahmen = massnahmen;
        this.dienst = dienst;
        this.vermittler = vermittler;
        this.vertraege = vertraege;
        this.eigenschaften = eigenschaften;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (runden.findByJahr(JAHR).isEmpty()) {
            runden.save(new Aktionsrunde(JAHR));
        }
        if (!gruende.existsByJahr(JAHR)) {
            gruende.saveAll(GrundKatalog.aktion2026());
        }
        if (regeln.count() == 0) {
            for (Aktionstyp a : List.of(Aktionstyp.IBAP_EINFUEHRUNG, Aktionstyp.SANIERUNG, Aktionstyp.SANIERUNG_MIT_IBAP,
                    Aktionstyp.IBAP_ANKUENDIGUNG)) {
                regeln.save(new BotExportregel(a, 60, true));
            }
            regeln.save(new BotExportregel(Aktionstyp.BAP, 60, true));
            regeln.save(new BotExportregel(Aktionstyp.SAMMELABRECHNUNG, 60, false));
        }
        if (eigenschaften.start().demoDaten() && massnahmen.count() == 0) {
            demo();
        }
    }

    /** Erfundene Faelle, je Aktion einer, damit jeder Schritt ausprobiert werden kann. */
    private void demo() {
        List<Vermittler> demo = vermittler.findAll().stream()
                .filter(v -> v.getName() != null && v.getName().startsWith("Demo")).toList();
        if (demo.isEmpty()) {
            return;
        }
        Vermittler makler = demo.get(0);
        Vermittler agentur = demo.size() > 1 ? demo.get(1) : makler;

        Massnahme a = fall(9999911, "Demo Logistik GmbH", makler, "01.01", Aktionstyp.SANIERUNG, 180_000, 112, 98);
        a.setSanZuschlag(new BigDecimal("15"));
        Variante v1 = a.varianteAnlegen(1);
        v1.setZuschlag(new BigDecimal("10"));
        v1.setVkSb(new BigDecimal("1000"));
        v1.setErsparnisKaskoSb(new BigDecimal("4500"));

        Massnahme b = fall(9999912, "Demo Gartenbau Beispiel KG", agentur, "01.01", Aktionstyp.SANIERUNG_MIT_IBAP,
                95_000, 104, 91);
        b.setSanZuschlag(new BigDecimal("12.5"));

        Massnahme c = fall(9999913, "Demo Pflegedienst Sonnenschein e.V.", agentur, "01.04",
                Aktionstyp.IBAP_EINFUEHRUNG, 60_000, 82, 77);
        c.setIbapuZuschlag(new BigDecimal("10"));

        Massnahme d = fall(9999914, "Demo Bauunternehmen Muster AG", makler, "01.01", Aktionstyp.IBAP_ANKUENDIGUNG,
                240_000, 85, 80);
        d.setIbapuZuschlag(new BigDecimal("10"));

        fall(9999915, "Demo Backstube Beispiel GmbH", agentur, "01.07", Aktionstyp.KEINE_AKTION, 40_000, 55, 60);

        for (Massnahme m : List.of(a, b, c, d)) {
            Ergebnisrechner.rechnen(m, dienst.runde(JAHR));
            massnahmen.save(m);
        }
        LOG.info("Sanierung: erfundene Demo-Maßnahmen {} angelegt.", JAHR);
    }

    private Massnahme fall(long nr, String kunde, Vermittler v, String hf, Aktionstyp a, int jbb, int sqMehrjahre,
                           int sqEinjahr) {
        Rahmenvertrag r = new Rahmenvertrag();
        r.setRahmenpolice(Nummern.rahmenpolice(nr));
        r.setKundeName(kunde);
        r.setKundenNr(String.valueOf(70_000_000L + nr % 10_000));
        r.setVermittler(v);
        r.setStatus("AKTIV");
        r.setHauptfaelligkeit(hf);
        r.setBeginn(LocalDate.of(2019, 1, 1));
        r.setTarifart("40907 Flottentarif 2023");
        r = vertraege.save(r);
        Massnahme m = dienst.anlegen(JAHR, r, a, "START");
        m.setSachbearbeiter(benutzer.findByKennungIgnoreCase("uw1").orElse(null));
        BigDecimal beitrag = BigDecimal.valueOf(jbb);
        m.setRentaJbbEinjahr(beitrag);
        m.setRentaVbEinjahr(beitrag.multiply(new BigDecimal("0.95")));
        m.setRentaVbMehrjahre(beitrag.multiply(new BigDecimal("2.8")));
        m.setRentaSqEinjahr(BigDecimal.valueOf(sqEinjahr));
        m.setRentaSqMehrjahre(BigDecimal.valueOf(sqMehrjahre));
        m.setRentaSqMehrjahreJahre("2023–2025");
        m.setRentaBezugsjahr(2025);
        m.setRentaAufwandEinjahr(m.getRentaVbEinjahr().multiply(BigDecimal.valueOf(sqEinjahr)).movePointLeft(2));
        m.setRentaAufwandMehrjahre(m.getRentaVbMehrjahre().multiply(BigDecimal.valueOf(sqMehrjahre)).movePointLeft(2));
        m.setRentaErgebnisStorno(beitrag.multiply(BigDecimal.valueOf(sqEinjahr - 100)).movePointLeft(2));
        return massnahmen.save(m);
    }
}

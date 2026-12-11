package de.flotte.app.sanierung;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import de.flotte.app.plattform.Fehler;

/**
 * Rueckmeldung des Vermittlers ueber den persoenlichen Link aus der Aktionsmail (neu; bisher nur per Mail an das
 * Sanierungspostfach). Ohne Anmeldung, nur mit dem nicht erratbaren Schluessel. Gezeigt wird nur, was in der Mail an
 * den Vermittler ohnehin steht. Die Antwort wird erfasst; uebernommen und entschieden wird sie von der Sachbearbeitung.
 */
@RestController
@RequestMapping("/api/oeffentlich/rueckmeldung")
public class RueckmeldungController {

    private final MassnahmeRepository massnahmen;
    private final MassnahmeDienst dienst;

    public RueckmeldungController(MassnahmeRepository massnahmen, MassnahmeDienst dienst) {
        this.massnahmen = massnahmen;
        this.dienst = dienst;
    }

    public record Spalte(String titel, String zuschlag, String khSb, String vkSb, String tkSb, String gewinnbeteiligung,
                         Integer variante) {
    }

    public record Antwortmoeglichkeit(String wert, String text) {
    }

    public record Sicht(String rahmenpolice, String kunde, String vermittler, String aktion, LocalDate umsetzungZum,
                        LocalDate frist, List<Spalte> angebot, boolean offen, String bisherigeAntwort,
                        String bisherigerText, List<Antwortmoeglichkeit> antworten) {
    }

    public record Antwort(String antwort, Integer variante, String text) {
    }

    @GetMapping("/{token}")
    @Transactional(readOnly = true)
    public Sicht lesen(@PathVariable String token) {
        return sicht(laden(token));
    }

    @PostMapping("/{token}")
    @Transactional
    public Sicht antworten(@PathVariable String token, @RequestBody Antwort a) {
        Massnahme m = laden(token);
        Rueckmeldung r;
        try {
            r = Rueckmeldung.valueOf(a.antwort());
        } catch (RuntimeException e) {
            throw new Fehler.Unzulaessig("Bitte eine Antwort auswählen.");
        }
        if (r == Rueckmeldung.RUECKFRAGE && (a.text() == null || a.text().isBlank())) {
            throw new Fehler.Unzulaessig("Bitte die Rückfrage kurz beschreiben.");
        }
        dienst.rueckmeldungErfassen(m, r, a.variante(), a.text() == null ? null
                : a.text().substring(0, Math.min(a.text().length(), 2000)), Massnahme.Quelle.VERMITTLER);
        return sicht(m);
    }

    private Massnahme laden(String token) {
        if (token == null || !token.matches("[0-9a-f]{48}")) {
            throw new Fehler.NichtGefunden("Dieser Link ist ungültig.");
        }
        return massnahmen.findByRueckmeldeToken(token)
                .orElseThrow(() -> new Fehler.NichtGefunden("Dieser Link ist ungültig."));
    }

    private static Sicht sicht(Massnahme m) {
        List<Spalte> angebot = new ArrayList<>();
        BigDecimal haupt = m.getAktionstyp().sanierung() ? m.getSanZuschlag() : m.getIbapuZuschlag();
        angebot.add(new Spalte("Angebot", SanierungsTexte.prozent(haupt), SanierungsTexte.euro(m.getSanKhSb()),
                SanierungsTexte.euro(m.getSanVkSb()), SanierungsTexte.euro(m.getSanTkSb()),
                m.isSanGewinnbeteiligung() ? "ja" : "", null));
        for (Variante v : m.getVarianten()) {
            angebot.add(new Spalte("Alternative " + v.getNummer(), SanierungsTexte.prozent(v.getZuschlag()),
                    SanierungsTexte.euro(v.getKhSb()), SanierungsTexte.euro(v.getVkSb()),
                    SanierungsTexte.euro(v.getTkSb()), v.isGewinnbeteiligung() ? "ja" : "", v.getNummer()));
        }
        List<Antwortmoeglichkeit> antworten = new ArrayList<>();
        antworten.add(new Antwortmoeglichkeit(Rueckmeldung.ZUSTIMMUNG.name(),
                "Der Kunde stimmt dem Angebot zu"));
        if (!m.getVarianten().isEmpty()) {
            antworten.add(new Antwortmoeglichkeit(Rueckmeldung.ALTERNATIVE.name(),
                    "Der Kunde wählt eine Alternative"));
        }
        antworten.add(new Antwortmoeglichkeit(Rueckmeldung.ABLEHNUNG.name(), "Der Kunde lehnt ab"));
        antworten.add(new Antwortmoeglichkeit(Rueckmeldung.KUENDIGUNG_KUNDE.name(),
                "Der Kunde kündigt selbst"));
        antworten.add(new Antwortmoeglichkeit(Rueckmeldung.RUECKFRAGE.name(), "Ich habe eine Rückfrage"));
        var rv = m.getRahmenvertrag();
        return new Sicht(rv.getRahmenpolice(), rv.getKundeName(), rv.getVermittler() == null ? null
                : rv.getVermittler().getName(), m.getAktionstyp().bezeichnung(), m.getUmsetzungZum(),
                m.getErinnerungDatum() != null ? m.getErinnerungDatum() : m.getRueckmeldeDatum(), angebot,
                m.getStatus().bearbeitbar(), m.getRueckmeldung() == null ? null : m.getRueckmeldung().bezeichnung()
                + (m.getRueckmeldungVariante() == null ? "" : " " + m.getRueckmeldungVariante()),
                m.getRueckmeldungText(), antworten);
    }
}

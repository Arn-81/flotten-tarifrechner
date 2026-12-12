package de.flotte.app.angebot;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.flotte.app.plattform.AktuellerBenutzer;
import de.flotte.app.plattform.Audit;
import de.flotte.app.plattform.Benutzer;
import de.flotte.app.plattform.Fehler;
import de.flotte.tarif.kern.Tarifkern;
import de.flotte.tarif.kern.api.Berechtigung;
import de.flotte.tarif.kern.api.Bestaetigungen;
import de.flotte.tarif.kern.api.Ergebnis;
import de.flotte.tarif.kern.api.Flottenanfrage;
import de.flotte.tarif.web.KonfigurierteRollen;
import de.flotte.tarif.web.TarifkernRegister;
import de.flotte.tarif.web.TarifrechnerEigenschaften;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Rechnet Angebote mit dem Tarifkern und speichert sie als Snapshot an der Anfrage. Der Kern wird unveraendert
 * als Bibliothek aufgerufen; die Rechte kommen aus der Tarifrolle des angemeldeten Benutzers.
 */
@Service
public class AngebotDienst {

    public static final String OBJEKT = "ANGEBOT";

    /**
     * @param bezeichnung    z. B. „Hauptangebot“, „Alternative SB 500“
     * @param anfrage        Eingabe fuer den Rechner
     * @param bestaetigungen Antworten auf die Rueckfragen; null = keine
     * @param stichtag       Rechendatum; null = heute
     * @param tarifversion   null = Standardversion
     */
    public record Auftrag(String bezeichnung, Flottenanfrage anfrage, Bestaetigungen bestaetigungen,
                          LocalDate stichtag, String tarifversion) {
    }

    /** Ergebnis eines Rechenlaufs; {@code angebot} ist nur gesetzt, wenn gespeichert wurde (Status FERTIG). */
    public record Rechenlauf(Angebot angebot, Ergebnis ergebnis) {
    }

    private final AngebotRepository angebote;
    private final AnfrageDienst anfragen;
    private final TarifkernRegister kerne;
    private final TarifrechnerEigenschaften tarif;
    private final AktuellerBenutzer aktuell;
    private final Audit audit;
    private final JsonMapper json;

    public AngebotDienst(AngebotRepository angebote, AnfrageDienst anfragen, TarifkernRegister kerne,
                         TarifrechnerEigenschaften tarif, AktuellerBenutzer aktuell, Audit audit, JsonMapper json) {
        this.angebote = angebote;
        this.anfragen = anfragen;
        this.kerne = kerne;
        this.tarif = tarif;
        this.aktuell = aktuell;
        this.audit = audit;
        this.json = json;
    }

    public Angebot laden(Long id) {
        return angebote.findById(id).orElseThrow(() -> new Fehler.NichtGefunden("Angebot nicht vorhanden: " + id));
    }

    public List<Angebot> zurAnfrage(Long anfrageId) {
        return angebote.findByAnfrageIdOrderByNummerAsc(anfrageId);
    }

    /** Rechnet und legt bei Erfolg ein neues Angebot an (das erste wird Hauptangebot). */
    @Transactional
    public Rechenlauf rechnenUndAnlegen(Long anfrageId, Auftrag auftrag) {
        Anfrage a = anfragen.laden(anfrageId);
        if (a.getStatus().abschliessend()) {
            throw new Fehler.Unzulaessig("Die Anfrage ist abgeschlossen („" + a.getStatus().bezeichnung() + "“).");
        }
        Berechnung b = rechne(a, auftrag);
        if (!"FERTIG".equals(b.ergebnis.status())) {
            return new Rechenlauf(null, b.ergebnis);
        }
        List<Angebot> vorhandene = angebote.findByAnfrageIdOrderByNummerAsc(anfrageId);
        int nummer = vorhandene.stream().mapToInt(Angebot::getNummer).max().orElse(0) + 1;
        Angebot neu = new Angebot(anfrageId, nummer);
        boolean erstes = vorhandene.stream().noneMatch(x -> x.getStatus() != Angebot.Status.VERWORFEN);
        neu.setHauptangebot(erstes);
        neu.setBezeichnung(bezeichnung(auftrag.bezeichnung(), erstes, nummer));
        uebernehmen(neu, b);
        anfragen.ausRechnerErgaenzen(a, b.eingabe.gesamtFlotte());
        neu = angebote.save(neu);
        audit.ereignis(AnfrageDienst.OBJEKT, anfrageId, "BERECHNET",
                "Angebot " + nummer + " (" + neu.getBezeichnung() + "): " + neu.getBeitragNetto() + " € netto");
        return new Rechenlauf(neu, b.ergebnis);
    }

    /** Rechnet einen Entwurf mit geaenderter Eingabe neu. Versendete Angebote bleiben unveraendert. */
    @Transactional
    public Rechenlauf neuRechnen(Long angebotId, Auftrag auftrag, Long version) {
        Angebot ang = laden(angebotId);
        if (version != null && version != ang.getVersion()) {
            throw new Fehler.Konflikt("Das Angebot wurde inzwischen geändert. Bitte neu laden.");
        }
        if (ang.getStatus() != Angebot.Status.ENTWURF) {
            throw new Fehler.Unzulaessig("Nur Entwürfe können neu gerechnet werden. Für Änderungen an einem "
                    + "versendeten Angebot bitte ein neues Angebot anlegen.");
        }
        Anfrage a = anfragen.laden(ang.getAnfrageId());
        Berechnung b = rechne(a, auftrag);
        if (!"FERTIG".equals(b.ergebnis.status())) {
            return new Rechenlauf(null, b.ergebnis);
        }
        if (auftrag.bezeichnung() != null && !auftrag.bezeichnung().isBlank()) {
            ang.setBezeichnung(auftrag.bezeichnung().trim());
        }
        uebernehmen(ang, b);
        anfragen.ausRechnerErgaenzen(a, b.eingabe.gesamtFlotte());
        audit.ereignis(AnfrageDienst.OBJEKT, a.getId(), "BERECHNET",
                "Angebot " + ang.getNummer() + " neu gerechnet: " + ang.getBeitragNetto() + " € netto");
        return new Rechenlauf(angebote.saveAndFlush(ang), b.ergebnis);
    }

    @Transactional
    public Angebot zumHauptangebot(Long angebotId) {
        Angebot ang = laden(angebotId);
        if (ang.getStatus() == Angebot.Status.VERWORFEN) {
            throw new Fehler.Unzulaessig("Ein verworfenes Angebot kann nicht Hauptangebot werden.");
        }
        for (Angebot x : angebote.findByAnfrageIdOrderByNummerAsc(ang.getAnfrageId())) {
            x.setHauptangebot(x.getId().equals(angebotId));
        }
        audit.ereignis(AnfrageDienst.OBJEKT, ang.getAnfrageId(), "HAUPTANGEBOT", "Angebot " + ang.getNummer());
        return ang;
    }

    @Transactional
    public Angebot verwerfen(Long angebotId) {
        Angebot ang = laden(angebotId);
        if (ang.getStatus() == Angebot.Status.VERSENDET) {
            throw new Fehler.Unzulaessig("Ein versendetes Angebot kann nicht verworfen werden.");
        }
        ang.setStatus(Angebot.Status.VERWORFEN);
        if (ang.isHauptangebot()) {
            ang.setHauptangebot(false);
            angebote.findByAnfrageIdOrderByNummerAsc(ang.getAnfrageId()).stream()
                    .filter(x -> x.getStatus() != Angebot.Status.VERWORFEN && !x.getId().equals(angebotId))
                    .findFirst().ifPresent(x -> x.setHauptangebot(true));
        }
        audit.ereignis(AnfrageDienst.OBJEKT, ang.getAnfrageId(), "VERWORFEN", "Angebot " + ang.getNummer());
        return ang;
    }

    /**
     * Rechner-Vorlage fuer eine Anfrage: Eingabe des Hauptangebots (bzw. des juengsten Angebots), sonst eine leere
     * Eingabe mit den Kopfdaten der Anfrage und des Vermittlers.
     */
    public Flottenanfrage vorlage(Long anfrageId) {
        Anfrage a = anfragen.laden(anfrageId);
        List<Angebot> vorhandene = angebote.findByAnfrageIdOrderByNummerAsc(anfrageId).stream()
                .filter(x -> x.getStatus() != Angebot.Status.VERWORFEN).toList();
        if (!vorhandene.isEmpty()) {
            Angebot quelle = vorhandene.stream().filter(Angebot::isHauptangebot).findFirst()
                    .orElse(vorhandene.get(vorhandene.size() - 1));
            return kopfdatenSetzen(eingabe(quelle), a, false);
        }
        Flottenanfrage leer = json.readValue("{\"gesamtFlotte\":{},\"fahrzeuge\":[]}", Flottenanfrage.class);
        return kopfdatenSetzen(leer, a, true);
    }

    /** Vorlage aus einer Proberechnung (siehe {@link AnfrageController#vorlageAusProbe}). */
    public Flottenanfrage vorlageAus(Long anfrageId, Flottenanfrage probe) {
        if (probe == null || probe.gesamtFlotte() == null) {
            throw new Fehler.Unzulaessig("Rechner-Eingabe fehlt");
        }
        return kopfdatenSetzen(probe, anfragen.laden(anfrageId), true);
    }

    public Flottenanfrage eingabe(Angebot ang) {
        return json.readValue(ang.getEingabe(), Flottenanfrage.class);
    }

    public Ergebnis ergebnis(Angebot ang) {
        return json.readValue(ang.getErgebnis(), Ergebnis.class);
    }

    // ------------------------------------------------------------------ intern

    private record Berechnung(String tarifversion, String tarifrolle, Flottenanfrage eingabe,
                              Bestaetigungen bestaetigungen, LocalDate stichtag, Ergebnis ergebnis) {
    }

    private Berechnung rechne(Anfrage a, Auftrag auftrag) {
        if (auftrag.anfrage() == null || auftrag.anfrage().gesamtFlotte() == null) {
            throw new Fehler.Unzulaessig("Rechner-Eingabe fehlt");
        }
        Benutzer ich = aktuell.benutzer();
        String version = auftrag.tarifversion() != null ? auftrag.tarifversion() : tarif.tarifversionen().get(0);
        Tarifkern kern = kerne.kern(version)
                .orElseThrow(() -> new Fehler.Unzulaessig("Tarifversion nicht vorhanden: " + version));
        Berechtigung recht = KonfigurierteRollen.berechtigung(tarif, ich.getTarifrolle(), ich.getKennung());
        Flottenanfrage eingabe = kopfdatenErzwingen(auftrag.anfrage(), a, ich);
        Bestaetigungen best = auftrag.bestaetigungen() != null ? auftrag.bestaetigungen()
                : new Bestaetigungen(false, false, false);
        LocalDate stichtag = auftrag.stichtag() != null ? auftrag.stichtag() : LocalDate.now();
        Ergebnis e = kern.berechne(eingabe, recht, best, stichtag);
        return new Berechnung(version, ich.getTarifrolle(), eingabe, best, stichtag, e);
    }

    private void uebernehmen(Angebot ang, Berechnung b) {
        Ergebnis e = b.ergebnis;
        ang.setTarifversion(b.tarifversion);
        ang.setTarifrolle(b.tarifrolle);
        ang.setRechenstatus(e.status());
        ang.setEingabe(json.writeValueAsString(b.eingabe));
        ang.setBestaetigungen(json.writeValueAsString(b.bestaetigungen));
        ang.setErgebnis(json.writeValueAsString(e));
        ang.setStichtag(b.stichtag);
        ang.setBeitragNetto(e.summen() == null ? null : euro(e.summen().gesamt()));
        ang.setBeitragBrutto(e.summen() == null ? null : euro(e.summen().bruttoGesamt()));
        ang.setNachlass(dezimal(b.eingabe.gesamtFlotte().nachlass()));
        ang.setZuschlag(dezimal(b.eingabe.gesamtFlotte().zuschlag()));
        ang.setAgenturRabatt(dezimal(b.eingabe.gesamtFlotte().agenturRabatt()));
        ang.setAnzahlFahrzeuge((int) Math.round(b.eingabe.fahrzeuge().stream()
                .mapToDouble(f -> f.anzahl() == null ? 0 : f.anzahl()).sum()));
        ang.setBerechnetAm(LocalDateTime.now());
        ang.setBerechnetVon(aktuell.kennung());
    }

    /**
     * Felder, die zur Anfrage passen muessen: Flottenname und Rahmenpolice aus der Anfrage, Ersteller = angemeldeter
     * Benutzer, Vermittlernummer aus der Anfrage (falls vorhanden).
     */
    private Flottenanfrage kopfdatenErzwingen(Flottenanfrage f, Anfrage a, Benutzer ich) {
        ObjectNode wurzel = (ObjectNode) json.valueToTree(f);
        ObjectNode g = (ObjectNode) wurzel.get("gesamtFlotte");
        g.put("flottenname", a.getFlottenname());
        g.put("rahmenpolice", a.getRahmenpolice());
        g.put("benutzerId", ich.getKennung());
        if (a.getVermittler() != null) {
            g.put("vermittlerNr", a.getVermittler().getVermittlerNr());
        }
        return json.treeToValue(wurzel, Flottenanfrage.class);
    }

    /** Kopfdaten der Anfrage in die Rechner-Eingabe; bei {@code vorbelegen} auch die Angaben fuer die Angebotsdatenbank. */
    private Flottenanfrage kopfdatenSetzen(Flottenanfrage f, Anfrage a, boolean vorbelegen) {
        ObjectNode wurzel = (ObjectNode) json.valueToTree(f);
        ObjectNode g = (ObjectNode) wurzel.get("gesamtFlotte");
        g.put("flottenname", a.getFlottenname());
        g.put("rahmenpolice", a.getRahmenpolice());
        g.put("benutzerId", aktuell.kennung());
        if (a.getVermittler() != null) {
            g.put("vermittlerNr", a.getVermittler().getVermittlerNr());
        }
        if (vorbelegen) {
            setzeWennLeer(g, "branche", a.getBranche());
            if (a.getAnzahlFlottenrisiken() != null) {
                // Flottengroesse nach dem Hinweis im Rechner: Mittel 10 bis 25, Gross ab 26 Fahrzeugen
                setzeWennLeer(g, "flottengroesse", a.getAnzahlFlottenrisiken() >= 26 ? "Groß" : "Mittel");
            }
            setzeWennLeer(g, "vorversicherer", a.getVorversicherer());
            setzeWennLeer(g, "versicherungsbeginn",
                    a.getVersicherungsbeginn() == null ? null : a.getVersicherungsbeginn().toString());
            setzeWennLeer(g, "eingangsdatum", a.getEingangsdatum() == null ? null : a.getEingangsdatum().toString());
            // Der Rechner erwartet eine sechsstellige User-ID; andere Kennungen nicht uebernehmen
            String zustaendig = a.getZustaendig() == null ? null : a.getZustaendig().getKennung();
            setzeWennLeer(g, "zustaendigUserId", zustaendig != null && zustaendig.matches("[A-Za-z0-9]{6}") ? zustaendig : null);
            setzeWennLeer(g, "status", AnfrageStatus.ANGEBOT_ABGEGEBEN.excelText());
            setzeWennLeer(g, "bemerkungOeffentlich", a.getBemerkungOeffentlich());
            setzeWennLeer(g, "bemerkungIntern", a.getBemerkungIntern());
            if (a.getVermittler() != null) {
                setzeWennLeer(g, "vdRd", a.getVermittler().getOrganisationseinheit());
                setzeWennLeer(g, "servicebereich", a.getVermittler().getServicebereich());
                setzeWennLeer(g, "maklerbetreuer", a.getVermittler().getBetreuer());
            }
        }
        return json.treeToValue(wurzel, Flottenanfrage.class);
    }

    private static void setzeWennLeer(ObjectNode g, String feld, String wert) {
        JsonNode alt = g.get(feld);
        if (wert != null && (alt == null || alt.isNull() || alt.asString().isBlank())) {
            g.put(feld, wert);
        }
    }

    private static String bezeichnung(String gewuenscht, boolean haupt, int nummer) {
        if (gewuenscht != null && !gewuenscht.isBlank()) {
            return gewuenscht.trim();
        }
        return haupt ? "Hauptangebot" : "Alternative " + (nummer - 1);
    }

    static BigDecimal euro(double d) {
        return BigDecimal.valueOf(d).setScale(2, RoundingMode.HALF_UP);
    }

    static BigDecimal dezimal(Double d) {
        return d == null ? null : BigDecimal.valueOf(d).setScale(6, RoundingMode.HALF_UP);
    }

    @Transactional
    public void alsVersendetMarkieren(List<Long> ids) {
        for (Long id : ids) {
            Angebot g = laden(id);
            g.setStatus(Angebot.Status.VERSENDET);
        }
    }

    /** Aktive (nicht verworfene) Angebote, Hauptangebot zuerst. */
    public List<Angebot> aktive(Long anfrageId) {
        return angebote.findByAnfrageIdOrderByNummerAsc(anfrageId).stream()
                .filter(x -> x.getStatus() != Angebot.Status.VERWORFEN)
                .sorted(Comparator.comparing((Angebot x) -> !x.isHauptangebot()).thenComparing(Angebot::getNummer))
                .toList();
    }
}

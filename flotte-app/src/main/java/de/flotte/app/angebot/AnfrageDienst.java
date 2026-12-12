package de.flotte.app.angebot;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.flotte.app.plattform.AktuellerBenutzer;
import de.flotte.app.plattform.AppRolle;
import de.flotte.app.plattform.Benutzer;
import de.flotte.app.plattform.Audit;
import de.flotte.app.plattform.BenutzerRepository;
import de.flotte.app.plattform.Fehler;
import de.flotte.app.stammdaten.RahmenvertragRepository;
import de.flotte.app.stammdaten.VermittlerRepository;

/** Anlegen, Aendern und Statuswechsel von Anfragen mit Validierung, Dublettenpruefung, Historie und Audit. */
@Service
public class AnfrageDienst {

    public static final String OBJEKT = "ANFRAGE";

    /** Eingabedaten einer Anfrage (Neuanlage und Aenderung). */
    public record AnfrageDaten(String rahmenpolice, String flottenname, Long vermittlerId, String branche,
                               String brancheInfo, String vorversicherer, Integer anzahlFlottenrisiken,
                               LocalDate versicherungsbeginn, LocalDate eingangsdatum, Anfrage.Quelle quelle,
                               Long zustaendigId, BigDecimal nachlass, BigDecimal zuschlag,
                               BigDecimal closingNachlass, BigDecimal angebotspreis, LocalDate weiterleitungKuAm,
                               String bemerkungOeffentlich, String bemerkungIntern, Long version) {
    }

    private final AnfrageRepository anfragen;
    private final StatusEintragRepository historie;
    private final VermittlerRepository vermittler;
    private final RahmenvertragRepository rahmenvertraege;
    private final BenutzerRepository benutzer;
    private final AnfrageRegeln regeln;
    private final AktuellerBenutzer aktuell;
    private final Audit audit;

    public AnfrageDienst(AnfrageRepository anfragen, StatusEintragRepository historie, VermittlerRepository vermittler,
                         RahmenvertragRepository rahmenvertraege, BenutzerRepository benutzer, AnfrageRegeln regeln,
                         AktuellerBenutzer aktuell, Audit audit) {
        this.anfragen = anfragen;
        this.historie = historie;
        this.vermittler = vermittler;
        this.rahmenvertraege = rahmenvertraege;
        this.benutzer = benutzer;
        this.regeln = regeln;
        this.aktuell = aktuell;
        this.audit = audit;
    }

    public Anfrage laden(Long id) {
        return anfragen.findById(id).orElseThrow(() -> new Fehler.NichtGefunden("Anfrage nicht vorhanden: " + id));
    }

    @Transactional
    public Anfrage anlegen(AnfrageDaten d) {
        Anfrage a = new Anfrage();
        uebernehmen(a, d);
        if (a.getEingangsdatum() == null) {
            a.setEingangsdatum(LocalDate.now());
        }
        if (a.getZustaendig() == null) {
            benutzer.findByKennungIgnoreCase(aktuell.kennung()).ifPresent(a::setZustaendig);
        }
        a.setStatus(AnfrageStatus.EINGEGANGEN);
        pruefen(a, a.getStatus());
        pruefeDublette(a);
        a.gestempelt(aktuell.kennung());
        a = anfragen.save(a);
        historie.save(new StatusEintrag(a.getId(), a.getStatus(), aktuell.kennung(), "Neuanlage"));
        audit.ereignis(OBJEKT, a.getId(), "ANGELEGT", a.getRahmenpolice() + " " + a.getFlottenname());
        return a;
    }

    @Transactional
    public Anfrage aendern(Long id, AnfrageDaten d) {
        Anfrage a = laden(id);
        pruefeVersion(a, d.version());
        Map<String, Object> vorher = abbild(a);
        uebernehmen(a, d);
        pruefen(a, a.getStatus());
        pruefeDublette(a);
        a.gestempelt(aktuell.kennung());
        audit.aenderungen(OBJEKT, a.getId(), vorher, abbild(a));
        return anfragen.saveAndFlush(a);
    }

    /** Statuswechsel atomar: Historie + aktueller Status in einer Transaktion (ANB-12). */
    @Transactional
    public Anfrage statusWechseln(Long id, AnfrageStatus ziel, String bemerkung, Long version) {
        return statusWechseln(id, ziel, bemerkung, version, null);
    }

    /** Statuswechsel mit optionalem Grund fuer ein verlorenes bzw. nicht abgegebenes Angebot (Idee 5). */
    @Transactional
    public Anfrage statusWechseln(Long id, AnfrageStatus ziel, String bemerkung, Long version, Ergebnisgrund grund) {
        Anfrage a = laden(id);
        pruefeVersion(a, version);
        if (grund != null && !Ergebnisgrund.fuer(ziel).contains(grund)) {
            throw new Fehler.Unzulaessig("Der Grund „" + grund.bezeichnung() + "“ passt nicht zum Status „"
                    + ziel.bezeichnung() + "“.");
        }
        Ergebnisgrund alt = a.getErgebnisGrund();
        Anfrage neu = statusSetzen(a, ziel, bemerkung);
        Ergebnisgrund wert = Ergebnisgrund.brauchtGrund(ziel) ? grund : null;
        if (wert != alt) {
            neu.setErgebnisGrund(wert);
            audit.aenderungen(OBJEKT, neu.getId(), java.util.Collections.<String, Object>singletonMap("ergebnisGrund", alt),
                    java.util.Collections.<String, Object>singletonMap("ergebnisGrund", wert));
            neu = anfragen.saveAndFlush(neu);
        }
        return neu;
    }

    /** Statuswechsel innerhalb einer laufenden Transaktion (z. B. beim Versand). */
    Anfrage statusSetzen(Anfrage a, AnfrageStatus ziel, String bemerkung) {
        if (!a.getStatus().erreichbar(ziel, warAbgegeben(a))) {
            throw new Fehler.Unzulaessig("Statuswechsel von „" + a.getStatus().bezeichnung() + "“ nach „"
                    + ziel.bezeichnung() + "“ ist nicht vorgesehen"
                    + (ziel.rueckmeldung() ? ": Es wurde noch kein Angebot abgegeben." : "."));
        }
        if (a.getStatus().abschliessend()) {
            if (!darfWiedereroeffnen()) {
                throw new Fehler.Unzulaessig("Die Anfrage ist abgeschlossen („" + a.getStatus().bezeichnung()
                        + "“). Wieder öffnen kann sie nur ein Supervisor oder Admin.");
            }
            if (bemerkung == null || bemerkung.isBlank()) {
                throw new Fehler.Unzulaessig("Zum Wiedereröffnen bitte eine Bemerkung mit dem Grund angeben.");
            }
        }
        pruefen(a, ziel);
        AnfrageStatus alt = a.getStatus();
        a.setStatus(ziel);
        a.gestempelt(aktuell.kennung());
        historie.save(new StatusEintrag(a.getId(), ziel, aktuell.kennung(), bemerkung));
        audit.aenderungen(OBJEKT, a.getId(), Map.of("status", alt), Map.of("status", ziel));
        return anfragen.saveAndFlush(a);
    }

    /** Status, in die der angemeldete Benutzer von hier aus wechseln kann (Daten werden erst beim Wechsel geprueft). */
    public List<AnfrageStatus> folgestatus(Anfrage a) {
        if (a.getStatus().abschliessend() && !darfWiedereroeffnen()) {
            return List.of();
        }
        boolean abgegeben = warAbgegeben(a);
        return java.util.Arrays.stream(AnfrageStatus.values())
                .filter(z -> a.getStatus().erreichbar(z, abgegeben)).toList();
    }

    /** Ob die Anfrage schon einmal „Angebot abgegeben“ war (Historie oder aktueller Status). */
    boolean warAbgegeben(Anfrage a) {
        return a.getStatus() == AnfrageStatus.ANGEBOT_ABGEGEBEN || a.getStatus().rueckmeldung()
                || historie.findByAnfrageIdOrderByIdAsc(a.getId()).stream()
                        .anyMatch(h -> h.getStatus() == AnfrageStatus.ANGEBOT_ABGEGEBEN);
    }

    /** Abschliessende Status duerfen nur Supervisor (Tarifrolle) und Admins wieder oeffnen. */
    boolean darfWiedereroeffnen() {
        Benutzer b = aktuell.benutzer();
        return b.getRollen().contains(AppRolle.ADMIN) || "supervisor".equalsIgnoreCase(b.getTarifrolle());
    }

    /**
     * Uebernimmt Preis und Konditionen des Hauptangebots in die Anfrage (statt Importkopie fuer Bot Ali, IF-05).
     * Die Anfrage wird dabei nicht gespeichert.
     */
    public static void konditionenUebernehmen(Anfrage a, Angebot haupt) {
        a.setAngebotspreis(haupt.getBeitragNetto());
        a.setNachlass(AnfrageRegeln.gefuellt(haupt.getNachlass()) ? haupt.getNachlass() : null);
        a.setZuschlag(AnfrageRegeln.gefuellt(haupt.getZuschlag()) ? haupt.getZuschlag() : null);
        if (a.getAnzahlFlottenrisiken() == null && haupt.getAnzahlFahrzeuge() != null) {
            a.setAnzahlFlottenrisiken(haupt.getAnzahlFahrzeuge());
        }
    }

    /** Prueft, ob die Anfrage mit diesem Hauptangebot als „Angebot abgegeben“ gelten kann (vor dem Versand). */
    public AnfrageRegeln.Pruefung abgabePruefen(Long anfrageId, Angebot haupt) {
        Anfrage a = laden(anfrageId);
        if (a.getStatus().abschliessend()) {
            return new AnfrageRegeln.Pruefung(List.of("Im Status „" + a.getStatus().bezeichnung()
                    + "“ kann kein Angebot abgegeben werden."), List.of());
        }
        konditionenUebernehmen(a, haupt); // a ist hier nicht verwaltet (kein Open-Session-in-View)
        return regeln.pruefe(a, AnfrageStatus.ANGEBOT_ABGEGEBEN);
    }

    /** Nach erfolgreichem Versand: Konditionen uebernehmen und Status „Angebot abgegeben“ setzen. */
    @Transactional
    public Anfrage angebotAbgegeben(Long anfrageId, Angebot haupt, String bemerkung) {
        Anfrage a = laden(anfrageId);
        Map<String, Object> vorher = abbild(a);
        konditionenUebernehmen(a, haupt);
        audit.aenderungen(OBJEKT, a.getId(), vorher, abbild(a));
        return statusSetzen(a, AnfrageStatus.ANGEBOT_ABGEGEBEN, bemerkung);
    }

    /**
     * Angaben, die erst im Rechner erfasst wurden, in die Anfrage uebernehmen, solange sie dort leer sind
     * (keine Doppelerfassung; vorhandene Werte der Anfrage bleiben unveraendert).
     */
    void ausRechnerErgaenzen(Anfrage a, de.flotte.tarif.kern.api.GesamtFlotte g) {
        if (g == null) {
            return;
        }
        Map<String, Object> vorher = abbild(a);
        boolean geaendert = false;
        if (leer(a.getVorversicherer()) && !leer(g.vorversicherer())) {
            a.setVorversicherer(g.vorversicherer().trim());
            geaendert = true;
        }
        if (leer(a.getBranche()) && !leer(g.branche())) {
            a.setBranche(g.branche().trim());
            geaendert = true;
        }
        if (a.getVersicherungsbeginn() == null && g.versicherungsbeginn() != null) {
            a.setVersicherungsbeginn(g.versicherungsbeginn());
            geaendert = true;
        }
        if (geaendert) {
            a.gestempelt(aktuell.kennung());
            audit.aenderungen(OBJEKT, a.getId(), vorher, abbild(a));
            anfragen.save(a);
        }
    }

    private static boolean leer(String s) {
        return s == null || s.isBlank();
    }

    /** Was fuer einen Wechsel in diesen Status noch fehlt (leer = moeglich). */
    public List<String> fehltFuer(Anfrage a, AnfrageStatus ziel) {
        return regeln.pruefe(a, ziel).fehler();
    }

    public AnfrageRegeln.Pruefung pruefung(Anfrage a) {
        return regeln.pruefe(a, a.getStatus());
    }

    private void pruefen(Anfrage a, AnfrageStatus status) {
        AnfrageRegeln.Pruefung p = regeln.pruefe(a, status);
        if (!p.ok()) {
            throw new Fehler.Unzulaessig("Die Anfrage ist für den Status „" + status.bezeichnung()
                    + "“ nicht vollständig.", p.fehler());
        }
    }

    /** ANB-09: Rahmenpolice + Vermittler + Jahr der Anlage ist eindeutig. */
    private void pruefeDublette(Anfrage a) {
        int jahr = a.getAngelegtAm() == null ? LocalDate.now().getYear() : a.getAngelegtAm().getYear();
        for (Anfrage x : anfragen.findByRahmenpolice(a.getRahmenpolice())) {
            boolean gleicherVermittler = x.getVermittler() == null ? a.getVermittler() == null
                    : a.getVermittler() != null && x.getVermittler().getId().equals(a.getVermittler().getId());
            if (!x.getId().equals(a.getId()) && gleicherVermittler && x.getAngelegtAm().getYear() == jahr) {
                throw new Fehler.Konflikt("Für Rahmenpolice " + a.getRahmenpolice()
                        + " und diesen Vermittler gibt es in " + jahr + " bereits die Anfrage " + x.getId() + ".");
            }
        }
    }

    private static void pruefeVersion(Anfrage a, Long version) {
        if (version != null && version != a.getVersion()) {
            throw new Fehler.Konflikt("Die Anfrage wurde inzwischen von jemand anderem geändert. Bitte neu laden.");
        }
    }

    private void uebernehmen(Anfrage a, AnfrageDaten d) {
        a.setRahmenpolice(trim(d.rahmenpolice()));
        a.setFlottenname(trim(d.flottenname()));
        a.setVermittler(d.vermittlerId() == null ? null : vermittler.findById(d.vermittlerId())
                .orElseThrow(() -> new Fehler.Unzulaessig("Vermittler nicht vorhanden")));
        a.setRahmenvertrag(a.getRahmenpolice() == null ? null
                : rahmenvertraege.findByRahmenpolice(a.getRahmenpolice()).orElse(null));
        a.setBranche(trim(d.branche()));
        a.setBrancheInfo(trim(d.brancheInfo()));
        a.setVorversicherer(trim(d.vorversicherer()));
        a.setAnzahlFlottenrisiken(d.anzahlFlottenrisiken());
        a.setVersicherungsbeginn(d.versicherungsbeginn());
        if (d.eingangsdatum() != null) {
            a.setEingangsdatum(d.eingangsdatum());
        }
        if (d.quelle() != null && a.getId() == null) {
            a.setQuelle(d.quelle());
        }
        if (d.zustaendigId() != null) {
            a.setZustaendig(benutzer.findById(d.zustaendigId())
                    .orElseThrow(() -> new Fehler.Unzulaessig("Zuständiger Benutzer nicht vorhanden")));
        }
        a.setNachlass(d.nachlass());
        a.setZuschlag(d.zuschlag());
        a.setClosingNachlass(d.closingNachlass());
        a.setAngebotspreis(d.angebotspreis());
        a.setWeiterleitungKuAm(d.weiterleitungKuAm());
        a.setBemerkungOeffentlich(trim(d.bemerkungOeffentlich()));
        a.setBemerkungIntern(trim(d.bemerkungIntern()));
    }

    static Map<String, Object> abbild(Anfrage a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("rahmenpolice", a.getRahmenpolice());
        m.put("flottenname", a.getFlottenname());
        m.put("vermittler", a.getVermittler() == null ? null : a.getVermittler().getVermittlerNr());
        m.put("branche", a.getBranche());
        m.put("brancheInfo", a.getBrancheInfo());
        m.put("vorversicherer", a.getVorversicherer());
        m.put("anzahlFlottenrisiken", a.getAnzahlFlottenrisiken());
        m.put("versicherungsbeginn", a.getVersicherungsbeginn());
        m.put("eingangsdatum", a.getEingangsdatum());
        m.put("zustaendig", a.getZustaendig() == null ? null : a.getZustaendig().getKennung());
        m.put("nachlass", a.getNachlass());
        m.put("zuschlag", a.getZuschlag());
        m.put("closingNachlass", a.getClosingNachlass());
        m.put("angebotspreis", a.getAngebotspreis());
        m.put("weiterleitungKuAm", a.getWeiterleitungKuAm());
        m.put("bemerkungOeffentlich", a.getBemerkungOeffentlich());
        m.put("bemerkungIntern", a.getBemerkungIntern());
        return m;
    }

    private static String trim(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}

package de.flotte.app.plattform;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import de.flotte.app.stammdaten.Nummern;
import de.flotte.app.stammdaten.Rahmenvertrag;
import de.flotte.app.stammdaten.RahmenvertragRepository;
import de.flotte.app.stammdaten.Vermittler;
import de.flotte.app.stammdaten.VermittlerRepository;
import de.flotte.app.stammdaten.Vertriebsweg;
import de.flotte.app.stammdaten.Wert;
import de.flotte.app.stammdaten.WertRepository;
import de.flotte.tarif.web.TarifkernRegister;

/**
 * Erststart: legt den Administrator an, uebernimmt die Wertelisten (Branchen, Vorversicherer, VD/RD,
 * Servicebereiche) aus der Tarifversion und – wenn eingeschaltet – anonymisierte Demo-Daten. Es werden keine
 * Personendaten aus den Access-Datenbanken verwendet.
 */
@Component
@Order(1)
public class StartDaten implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(StartDaten.class);

    /** Wertelisten-Typ ← Zelle der Auswahlliste im Blatt Gesamt-Flotte. */
    private static final Map<String, String> WERTELISTEN = Map.of(
            Wert.BRANCHE, "B11", Wert.VORVERSICHERER, "B90", "ORGANISATIONSEINHEIT", "B92", "SERVICEBEREICH", "B94");

    private final FlotteEigenschaften eigenschaften;
    private final BenutzerRepository benutzer;
    private final VermittlerRepository vermittler;
    private final RahmenvertragRepository rahmenvertraege;
    private final WertRepository werte;
    private final TarifkernRegister tarif;
    private final PasswordEncoder verschluesselung;

    public StartDaten(FlotteEigenschaften eigenschaften, BenutzerRepository benutzer, VermittlerRepository vermittler,
                      RahmenvertragRepository rahmenvertraege, WertRepository werte, TarifkernRegister tarif,
                      PasswordEncoder verschluesselung) {
        this.eigenschaften = eigenschaften;
        this.benutzer = benutzer;
        this.vermittler = vermittler;
        this.rahmenvertraege = rahmenvertraege;
        this.werte = werte;
        this.tarif = tarif;
        this.verschluesselung = verschluesselung;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        wertelisten();
        if (benutzer.count() == 0) {
            administrator();
            if (eigenschaften.start().demoDaten()) {
                demo();
            }
        }
    }

    private void administrator() {
        String pw = eigenschaften.start().adminPasswort();
        boolean zufall = pw == null || pw.isBlank();
        if (zufall) {
            byte[] b = new byte[9];
            new SecureRandom().nextBytes(b);
            pw = HexFormat.of().formatHex(b);
        }
        Benutzer a = new Benutzer(eigenschaften.start().adminKennung(), "Administrator", "supervisor");
        a.setRollen(EnumSet.complementOf(EnumSet.of(AppRolle.FUEHRUNG, AppRolle.AGENTUR)));
        a.setPasswortHash(verschluesselung.encode(pw));
        benutzer.save(a);
        if (zufall) {
            LOG.warn("Erster Start: Benutzer '{}' mit Passwort '{}' angelegt. Bitte nach der Anmeldung ändern.",
                    a.getKennung(), pw);
        } else {
            LOG.info("Erster Start: Benutzer '{}' angelegt (Passwort aus flotte.start.admin-passwort).", a.getKennung());
        }
    }

    private void wertelisten() {
        var listen = tarif.versionen().get(0).auswahllisten().get("Gesamt-Flotte");
        if (listen == null) {
            return;
        }
        WERTELISTEN.forEach((typ, zelle) -> {
            if (!werte.findByTypOrderBySortierungAscWertAsc(typ).isEmpty()) {
                return;
            }
            List<String> l = listen.getOrDefault(zelle, List.of());
            for (int i = 0; i < l.size(); i++) {
                String w = l.get(i).trim();
                if (!w.isEmpty() && werte.findByTypAndWert(typ, w).isEmpty()) {
                    werte.save(new Wert(typ, w, i));
                }
            }
        });
    }

    /** Erfundene Benutzer, Vermittler und Rahmenvertraege zum Ausprobieren (Passwort jeweils „flotte123“). */
    private void demo() {
        String pw = verschluesselung.encode("flotte123");
        nutzer("uw1", "Underwriter Eins", "underwriter", pw, AppRolle.SACHBEARBEITUNG, AppRolle.SANIERUNG,
                AppRolle.LESEN);
        nutzer("uw2", "Underwriterin Zwei", "underwriter-eng", pw, AppRolle.SACHBEARBEITUNG, AppRolle.LESEN);
        nutzer("sv1", "Supervision Test", "supervisor", pw, AppRolle.SACHBEARBEITUNG, AppRolle.STAMMDATEN,
                AppRolle.SANIERUNG, AppRolle.LESEN);
        nutzer("ao1", "Außendienst Test", "vertrieb", pw, AppRolle.SACHBEARBEITUNG, AppRolle.LESEN);
        nutzer("lese1", "Nur Lesen", "vertrieb", pw, AppRolle.LESEN);
        nutzer("sandra", "Bot Sandra (Test)", "backoffice", pw, AppRolle.BOT);

        Vermittler m = vermittler("9999-0001", "Demo Maklerhaus GmbH", Vertriebsweg.MAKLER, "Makler VD Nord",
                "SB Hamburg", "Vermittlerinkasso", "makler@demo.test");
        Vermittler ag = vermittler("9999-0002", "Demo Agentur Muster", Vertriebsweg.AUSSENDIENST, "AO RD Frankfurt",
                "SB Stuttgart", "Direktinkasso", "agentur@demo.test");
        vertrag(Nummern.rahmenpolice(9999901), "Demo Spedition AG", m);
        vertrag(Nummern.rahmenpolice(9999902), "Demo Handwerksbetrieb KG", ag);
        LOG.info("Demo-Daten angelegt: Benutzer uw1, uw2, sv1, ao1, lese1, sandra (Passwort flotte123).");
    }

    private void nutzer(String kennung, String name, String tarifrolle, String hash, AppRolle... rollen) {
        Benutzer b = new Benutzer(kennung, name, tarifrolle);
        b.setPasswortHash(hash);
        b.setEmail(kennung + "@flotte.test");
        b.setRollen(EnumSet.copyOf(List.of(rollen)));
        benutzer.save(b);
    }

    private Vermittler vermittler(String acht, String name, Vertriebsweg weg, String oe, String sb, String inkasso,
                                  String mail) {
        Vermittler v = new Vermittler();
        v.setVermittlerNr(acht + "-" + Nummern.pruefziffer(acht.replace("-", "")));
        v.setName(name);
        v.setVertriebsweg(weg);
        v.setOrganisationseinheit(oe);
        v.setServicebereich(sb);
        v.setInkassoart(inkasso);
        v.setEmail(mail);
        v.setGueltigVon(LocalDate.of(2020, 1, 1));
        return vermittler.save(v);
    }

    private void vertrag(String rp, String kunde, Vermittler v) {
        Rahmenvertrag r = new Rahmenvertrag();
        r.setRahmenpolice(rp);
        r.setKundeName(kunde);
        r.setVermittler(v);
        r.setStatus("ANGEBOT");
        rahmenvertraege.save(r);
    }
}

package de.flotte.app.angebot;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

import de.flotte.app.plattform.FlotteEigenschaften;
import de.flotte.app.stammdaten.Nummern;

/**
 * Pflicht- und Sperrfelder einer Anfrage je Status (Regeln ANB-01 bis ANB-08 aus {@code modValidierung} der
 * AnbahnungsDB). Fehler blockieren, Hinweise nicht.
 */
@Component
public class AnfrageRegeln {

    public record Pruefung(List<String> fehler, List<String> hinweise) {
        public boolean ok() {
            return fehler.isEmpty();
        }
    }

    private final int mindestanzahl;

    public AnfrageRegeln(FlotteEigenschaften eigenschaften) {
        this.mindestanzahl = eigenschaften.regeln().mindestanzahlFahrzeuge();
    }

    public Pruefung pruefe(Anfrage a, AnfrageStatus status) {
        List<String> fehler = new ArrayList<>();
        List<String> hinweise = new ArrayList<>();

        // ANB-01: immer
        if (leer(a.getFlottenname())) {
            fehler.add("Flottenname fehlt.");
        }
        if (!Nummern.rahmenpoliceGueltig(a.getRahmenpolice())) {
            fehler.add("Rahmenpolice fehlt oder hat nicht das Format 40-nnnnnnn-nn.");
        } else if (!Nummern.rahmenpolicePruefzifferOk(a.getRahmenpolice())) {
            hinweise.add("Die Prüfziffer der Rahmenpolice passt nicht; der Tarifrechner wird sie beanstanden.");
        }
        if (a.getEingangsdatum() == null) {
            fehler.add("Eingangsdatum der Anfrage fehlt.");
        }
        // ANB-02
        if (status != AnfrageStatus.EINGEGANGEN && status != AnfrageStatus.DATENSATZ_ANGELEGT
                && leer(a.getVorversicherer())) {
            fehler.add("Vorversicherung fehlt (falls nicht bekannt: „Unbekannt“ wählen).");
        }
        // ANB-03
        if (status.vorAbgabe() && a.getVermittler() == null) {
            fehler.add("Vermittler fehlt.");
        }
        // ANB-04
        if (status == AnfrageStatus.ANGEBOT_ABGEGEBEN || status == AnfrageStatus.ANGENOMMEN
                || status == AnfrageStatus.NICHT_ANGENOMMEN || status == AnfrageStatus.KEINE_RUECKMELDUNG) {
            if (a.getVermittler() == null) {
                fehler.add("Vermittler fehlt.");
            }
            if (leer(a.getBranche())) {
                fehler.add("Branche fehlt.");
            }
            if (a.getAnzahlFlottenrisiken() == null || a.getAnzahlFlottenrisiken() < mindestanzahl) {
                fehler.add("Anzahl Flottenrisiken fehlt oder ist kleiner als " + mindestanzahl + ".");
            }
            if (!gefuellt(a.getAngebotspreis())) {
                fehler.add("Angebotspreis fehlt.");
            }
            if (a.getVersicherungsbeginn() == null) {
                fehler.add("Versicherungsbeginn fehlt.");
            }
        }
        // ANB-05
        if (status == AnfrageStatus.ABGABE_ABGELEHNT && (gefuellt(a.getNachlass()) || gefuellt(a.getZuschlag())
                || gefuellt(a.getClosingNachlass()) || gefuellt(a.getAngebotspreis()))) {
            fehler.add("Bei „Abgabe Angebot abgelehnt“ dürfen Nachlass, Zuschlag, Closing-Nachlass und "
                    + "Angebotspreis nicht gefüllt sein.");
        }
        // ANB-06
        if (a.getWeiterleitungKuAm() != null && status != AnfrageStatus.ANGENOMMEN) {
            fehler.add("„Weiterleitung KU“ ist nur bei „Angebot angenommen“ zulässig.");
        }
        if (status == AnfrageStatus.ANGENOMMEN && a.getWeiterleitungKuAm() == null) {
            hinweise.add("Angebot angenommen, aber noch keine Weiterleitung an KU eingetragen.");
        }
        // ANB-07
        if (gefuellt(a.getNachlass()) && gefuellt(a.getZuschlag())) {
            fehler.add("Nachlass und Zuschlag schließen sich aus.");
        }
        // ANB-08
        if (status.vorAbgabe() && gefuellt(a.getAngebotspreis())) {
            hinweise.add("Angebotspreis ist gefüllt, obwohl noch kein Angebot abgegeben wurde.");
        }
        if (status.vorAbgabe() && a.getAnzahlFlottenrisiken() != null && a.getAnzahlFlottenrisiken() < mindestanzahl) {
            hinweise.add("Weniger als " + mindestanzahl + " Flottenrisiken.");
        }
        return new Pruefung(fehler, hinweise);
    }

    static boolean leer(String s) {
        return s == null || s.isBlank();
    }

    /** Wert 0 gilt als „nicht gefuellt“ (ANB-07). */
    static boolean gefuellt(BigDecimal b) {
        return b != null && b.signum() != 0;
    }
}

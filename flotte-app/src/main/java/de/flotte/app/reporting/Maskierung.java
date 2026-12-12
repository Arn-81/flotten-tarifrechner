package de.flotte.app.reporting;

import java.util.List;

import de.flotte.app.reporting.AnbahnungAuswertung.Bericht;
import de.flotte.app.reporting.AnbahnungAuswertung.Dimension;
import de.flotte.app.reporting.AnbahnungAuswertung.GvZeile;
import de.flotte.app.reporting.AnbahnungAuswertung.Kachel;
import de.flotte.app.reporting.AnbahnungAuswertung.Matrix;
import de.flotte.app.reporting.AnbahnungAuswertung.MatrixZeile;
import de.flotte.app.reporting.AnbahnungAuswertung.Vorgang;
import de.flotte.app.reporting.AnbahnungAuswertung.Zelle;

/**
 * Entfernt, was eine Sicht nicht sehen darf, bevor ein Bericht den Server verlaesst (Annahme A-REP-01): Agenturen
 * sehen ohne Freigabe keine Betraege, keine Quoten und keine internen Ablehnungsgruende. Fuehrung und Zentrale
 * sehen alles innerhalb ihrer Sicht.
 */
final class Maskierung {

    private Maskierung() {
    }

    static Bericht anbahnung(Bericht b, Sicht s) {
        if (s.betraege() && s.quoten()) {
            return b;
        }
        boolean euro = s.betraege();
        boolean quote = s.quoten();
        List<Kachel> kacheln = b.kacheln().stream()
                .filter(k -> quote || !(k.schluessel().equals("quote") || k.schluessel().equals("durchlauf")))
                .map(k -> new Kachel(k.schluessel(), k.titel(), k.wert(), k.einheit(), euro ? k.betrag() : null,
                        euro ? k.unterzeile() : (k.betrag() != null ? null : k.unterzeile()), k.auswahl()))
                .toList();
        Matrix m = b.matrix();
        Matrix matrix = new Matrix(m.spalten(), m.zeilen().stream().map(z -> new MatrixZeile(z.titel(), z.summe(),
                z.davon(), z.zellen().stream().map(c -> zelle(c, euro)).toList())).toList(),
                zelle(m.ohneZuordnung(), euro));
        List<Dimension> gv = b.gewinnVerlust().stream()
                .filter(d -> euro || !d.schluessel().equals("preis"))
                .map(d -> new Dimension(d.schluessel(), d.titel(),
                d.zeilen().stream().map(z -> new GvZeile(z.merkmal(), z.entschieden(), z.gewonnen(), z.verloren(),
                        z.keineRueckmeldung(), quote ? z.trefferquote() : null,
                        euro ? z.volumenGewonnen() : null, euro ? z.volumenVerloren() : null,
                        z.auswahlGewonnen(), z.auswahlVerloren())).toList())).toList();
        return new Bericht(b.filter(), kacheln, matrix, vorgaenge(b.faellig(), s), gv,
                quote ? b.gruende() : List.of(), b.verlauf(), b.anzahlImZeitraum());
    }

    private static Zelle zelle(Zelle z, boolean euro) {
        return euro ? z : new Zelle(z.anzahl(), null, z.auswahl());
    }

    static List<Vorgang> vorgaenge(List<Vorgang> l, Sicht s) {
        if (s.betraege() && s.quoten()) {
            return l;
        }
        return l.stream().map(v -> new Vorgang(v.id(), v.rahmenpolice(), v.flottenname(), v.vermittler(),
                v.organisation(), v.vertriebsweg(), v.status(), v.statusName(), v.amZug(), v.eingang(), v.beginn(),
                s.betraege() ? v.angebotspreis() : null, v.segment(), v.beginnklasse(), v.branche(), v.fahrzeuge(),
                s.quoten() ? v.grund() : null, v.wartetTage(), v.tageBisBeginn(), v.naechsterSchritt(),
                v.abgegebenAm(), v.ergebnisAm(), v.faelligkeit())).toList();
    }
}

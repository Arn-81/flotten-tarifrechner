package de.flotte.app.sanierung;

import static de.flotte.app.sanierung.Aktionstyp.IBAP_ANKUENDIGUNG;
import static de.flotte.app.sanierung.Aktionstyp.IBAP_EINFUEHRUNG;
import static de.flotte.app.sanierung.Aktionstyp.KEINE_AKTION;
import static de.flotte.app.sanierung.Aktionstyp.SAMMELABRECHNUNG;
import static de.flotte.app.sanierung.Aktionstyp.SANIERUNG;
import static de.flotte.app.sanierung.Aktionstyp.SANIERUNG_MIT_IBAP;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Gruende-Katalog der Aktion 2026, uebernommen aus den sechs Admin-Tabellen der BAP-Datenbank (JahrId 4) samt
 * Vorbelegung aus tbl_AktionswechselMapping. Die Texte bleiben wortgleich (auch Tippfehler und doppelte Leerzeichen),
 * weil Bot Sandra sie so erhaelt. Die Merkmale werden einmalig aus dem Wortlaut abgeleitet und sind danach eigene
 * Felder, die nicht mehr am Text haengen.
 */
public final class GrundKatalog {

    private GrundKatalog() {
    }

    static final String KEINE_RELEVANZ = "keine Relevanz";
    private static final String KDK = "Kündigung durch Kunde";
    private static final String KDW_KR = "Kündigung durch Württembergische - keine Rückmeldung";
    private static final String KDW_WID = "Kündigung durch Württembergische - Kunde widerspricht";
    private static final String KDW_OA = "Kündigung durch Württembergische - ohne Angebot";
    private static final String KDW_OA_IBAPU = "Kündigung durch Württembergische -  ohne Angebot";
    private static final String K_VORHER = "Kündigung mit vorheriger Aktion erfolgt - kein BOT";

    static List<Grund> aktion2026() {
        int j = 2026;
        List<Grund> l = new ArrayList<>();
        // Sanierung / BAP
        for (Aktionstyp a : List.of(SANIERUNG, SANIERUNG_MIT_IBAP)) {
            ja(l, j, a, Bereich.SANIERUNG, "Einführung od. Erhöhung SB", KDK, KDW_KR, KDW_WID, KDW_OA, K_VORHER,
                    "Schadenrückkauf", "Zuschlag alle Sparten (KH, Kasko)", "Zuschlag und Einführung od. Erhöhung SB");
            standard(l, a, Bereich.SANIERUNG, false, "Zuschlag alle Sparten (KH, Kasko)");
            nein(l, j, a, Bereich.SANIERUNG, "keine Umsetzung");
        }
        for (Aktionstyp a : List.of(IBAP_EINFUEHRUNG, IBAP_ANKUENDIGUNG, SAMMELABRECHNUNG, KEINE_AKTION)) {
            nein(l, j, a, Bereich.SANIERUNG, KEINE_RELEVANZ);
            standard(l, a, Bereich.SANIERUNG, true, KEINE_RELEVANZ);
        }
        // iBAP-Klausel
        for (Aktionstyp a : List.of(IBAP_EINFUEHRUNG, SANIERUNG_MIT_IBAP)) {
            ja(l, j, a, Bereich.IBAP_KLAUSEL,
                    "Ja - Standard: > 80 % = 10 %",
                    "Ja - Staffel 1: > 80 % und < 90 = 10 %; >= 90 % und < 100 = 20 %; >= 100 % SQ = 30 %; >= 110 % SQ = individuelle Sanierung",
                    "Ja - Staffel 2: > 80 % und < 90 % = 10 %; >= 90 % = 20 %",
                    "Ja - Staffel 3: > 80 % und < 90 % = 10 %; >= 90 % und < 100 % = 20 %; >= 100 % = 30 %",
                    "Ja - Staffel 4: > 70 % und < 80% = 10 %; >=80 % und < 90 % = 20 %; >= 90 % und < 100 % = 30 %; >= 100  % = individuelle Sanierung",
                    KDK, KDW_KR, KDW_WID, KDW_OA, K_VORHER);
            standard(l, a, Bereich.IBAP_KLAUSEL, false, "Ja - Standard: > 80 % = 10 %");
        }
        for (Aktionstyp a : List.of(SANIERUNG, IBAP_ANKUENDIGUNG, SAMMELABRECHNUNG, KEINE_AKTION)) {
            nein(l, j, a, Bereich.IBAP_KLAUSEL, KEINE_RELEVANZ);
            standard(l, a, Bereich.IBAP_KLAUSEL, true, KEINE_RELEVANZ);
        }
        // iBAP-Umsetzung
        for (Aktionstyp a : List.of(IBAP_EINFUEHRUNG, IBAP_ANKUENDIGUNG)) {
            ja(l, j, a, Bereich.IBAP_UMSETZUNG, KDK, KDW_OA_IBAPU, KDW_KR, KDW_WID, K_VORHER,
                    "Umsetzung iBAP - ohne Prolongation", "Umsetzung iBAP - ohne Prolongation mit SB-Erhöhung",
                    "Umsetzung iBAP - ohne Prolongation mit Schadenrückkauf", "Umsetzung iBAP -mit Prolongation",
                    "Umsetzung iBAP - mit Prolongation mit SB-Erhöhung",
                    "Umsetzung iBAP - mit Prolongation mit Schadenrückkauf");
            standard(l, a, Bereich.IBAP_UMSETZUNG, false, "Umsetzung iBAP - ohne Prolongation");
            nein(l, j, a, Bereich.IBAP_UMSETZUNG, "keine Umsetzung");
        }
        for (Aktionstyp a : List.of(SANIERUNG, SANIERUNG_MIT_IBAP, SAMMELABRECHNUNG, KEINE_AKTION)) {
            nein(l, j, a, Bereich.IBAP_UMSETZUNG, KEINE_RELEVANZ);
            standard(l, a, Bereich.IBAP_UMSETZUNG, true, KEINE_RELEVANZ);
        }
        // keine Aktion: Ja-Gruende ebenfalls „keine Relevanz“ (wie im Altsystem vorbelegt)
        for (Bereich b : Bereich.values()) {
            ja(l, j, KEINE_AKTION, b, KEINE_RELEVANZ);
            standard(l, KEINE_AKTION, b, false, KEINE_RELEVANZ);
        }
        return l;
    }

    private static void ja(List<Grund> l, int j, Aktionstyp a, Bereich b, String... texte) {
        int i = 0;
        for (String t : texte) {
            l.add(merkmale(new Grund(j, a, b, false, t), i++));
        }
    }

    private static void nein(List<Grund> l, int j, Aktionstyp a, Bereich b, String... texte) {
        int i = 0;
        for (String t : texte) {
            l.add(merkmale(new Grund(j, a, b, true, t), i++));
        }
    }

    private static void standard(List<Grund> l, Aktionstyp a, Bereich b, boolean nein, String text) {
        l.stream().filter(g -> g.getAktionstyp() == a && g.getBereich() == b && g.isNein() == nein
                && g.getText().equals(text)).forEach(g -> g.setStandard(true));
    }

    /** Einmalige Ableitung der Merkmale aus dem Wortlaut des Altsystems. */
    public static Grund merkmale(Grund g, int sortierung) {
        String t = g.getText().toLowerCase(Locale.GERMAN);
        if (t.contains("kündigung durch kunde")) {
            g.setKuendigung(Grund.Kuendigung.KUNDE);
        } else if (t.contains("kündigung durch württembergische") && t.contains("keine rückmeldung")) {
            g.setKuendigung(Grund.Kuendigung.WUERTT_KEINE_RUECKMELDUNG);
        } else if (t.contains("kündigung durch württembergische") && t.contains("widerspricht")) {
            g.setKuendigung(Grund.Kuendigung.WUERTT_WIDERSPRUCH);
        } else if (t.contains("kündigung durch württembergische")) {
            g.setKuendigung(Grund.Kuendigung.WUERTT_OHNE_ANGEBOT);
        } else if (t.contains("kündigung mit vorheriger aktion")) {
            g.setKuendigung(Grund.Kuendigung.VORHERIGE_AKTION);
        }
        g.setKeinBotExport(t.contains("kein bot"));
        g.setFachlichLeer(t.strip().equals(KEINE_RELEVANZ.toLowerCase(Locale.GERMAN)));
        g.setZuschlagPflicht(!g.isNein() && !g.istKuendigung()
                && (t.startsWith("zuschlag") || t.startsWith("bap (zuschlag") || t.startsWith("umsetzung ibap")));
        g.setSortierung(sortierung);
        return g;
    }
}

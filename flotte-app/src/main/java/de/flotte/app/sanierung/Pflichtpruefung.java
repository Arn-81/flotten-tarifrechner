package de.flotte.app.sanierung;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Pruefung vor „Erledigt“ (bisher modPflichtfelderpruefung). Meldungen in Klartext; eine leere Liste heisst: alles da.
 * Umgesetzt sind die Kernregeln SAN-02, SAN-10, SAN-11, SAN-12 sowie die Pruefungen zu Sachbearbeitung, Umsetzung
 * zum und Sammelabrechnung. Die Pruefungen zu Vertriebsbudget und Datenlage (SAN-09, SAN-17) folgen mit diesen
 * Bereichen.
 */
public final class Pflichtpruefung {

    private Pflichtpruefung() {
    }

    public static List<String> fehlendFuerErledigt(Massnahme m) {
        List<String> f = new ArrayList<>();
        if (m.getSachbearbeiter() == null) {
            f.add("Sachbearbeitung ist nicht zugeordnet.");
        }
        Aktionstyp a = m.getAktionstyp();
        boolean kuendigung = m.kuendigungsgrund();
        if (a != Aktionstyp.KEINE_AKTION) {
            if (m.getUmsetzungZum() == null) {
                f.add("„Umsetzung zum“ fehlt.");
            } else {
                int j = m.getUmsetzungZum().getYear();
                if (j < m.getJahr() - 1 || j > m.getJahr() + 1) {
                    f.add("„Umsetzung zum“ muss im Vorjahr, im Aktionsjahr oder im Folgejahr liegen.");
                }
                String hf = m.getRahmenvertrag().getHauptfaelligkeit();
                if (hf != null && !hf.isBlank() && !tagMonat(m.getUmsetzungZum()).equals(normiert(hf))) {
                    f.add("Tag und Monat von „Umsetzung zum“ müssen zur Hauptfälligkeit (" + normiert(hf) + ") passen.");
                }
            }
        }
        for (Bereich b : Bereich.values()) {
            if (!a.aktiv(b)) {
                continue;
            }
            Grund ja = m.jaGrund(b);
            Grund nein = m.neinGrund(b);
            if (ja != null && nein != null) {
                f.add(b.bezeichnung() + ": Maßnahme und „keine Umsetzung“ sind gleichzeitig gewählt. Bitte nur eines.");
            }
            if (ja == null && nein == null) {
                f.add(b.bezeichnung() + ": Bitte die Maßnahme oder den Grund für keine Umsetzung wählen.");
            }
            if (ja != null && ja.isZuschlagPflicht() && !kuendigung) {
                BigDecimal satz = b == Bereich.SANIERUNG ? m.getSanZuschlag() : m.getIbapuZuschlag();
                if (satz == null) {
                    f.add(b.bezeichnung() + ": Anpassungssatz (%) fehlt.");
                } else if (satz.signum() <= 0 && leer(m.getBemerkung(b, false))) {
                    f.add(b.bezeichnung() + ": Bei 0 % oder negativem Satz ist eine Bemerkung nötig.");
                }
            }
            if (nein != null && b == Bereich.SANIERUNG && m.getSanErgebnis() != null && m.getSanErgebnis().signum() > 0) {
                f.add("Sanierung / BAP: Bei „keine Umsetzung“ darf kein positives Ergebnis stehen.");
            }
        }
        if (!kuendigung && a.sanierung() && m.jaGrund(Bereich.SANIERUNG) != null) {
            if (m.getSanErsparnisKhSb() != null && m.getSanKhSb() == null) {
                f.add("Ersparnis KH-SB ist nur zusammen mit einer KH-Selbstbeteiligung möglich.");
            }
            if (m.getSanErsparnisKaskoSb() != null && m.getSanVkSb() == null && m.getSanTkSb() == null) {
                f.add("Ersparnis Kasko-SB ist nur zusammen mit einer Vollkasko- oder Teilkasko-Selbstbeteiligung möglich.");
            }
        }
        if (kuendigung && m.isSammelabrechnung()) {
            f.add("Bei Kündigung kann keine Sammelabrechnung vereinbart werden.");
        }
        if (kuendigung && m.getRentaErgebnisStorno() == null) {
            f.add("Für die Kündigung fehlt das Stornoergebnis aus der Renta.");
        }
        return f;
    }

    static String tagMonat(LocalDate d) {
        return String.format("%02d.%02d", d.getDayOfMonth(), d.getMonthValue());
    }

    /** „1.1.“ → „01.01“. */
    static String normiert(String hf) {
        String[] t = hf.trim().split("\\.");
        try {
            return String.format("%02d.%02d", Integer.parseInt(t[0].trim()), Integer.parseInt(t[1].trim()));
        } catch (RuntimeException e) {
            return hf.trim();
        }
    }

    private static boolean leer(String s) {
        return s == null || s.isBlank();
    }
}

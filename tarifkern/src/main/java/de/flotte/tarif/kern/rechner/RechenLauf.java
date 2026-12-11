package de.flotte.tarif.kern.rechner;

/**
 * Ablaufsteuerung einer Berechnung in der Reihenfolge, in der ein Anwender die Schaltflaechen des Originals
 * bedient. Ersetzt die Navigation zwischen den Blaettern.
 */
public final class RechenLauf {

    /** Status, wenn die Pruefung der Gesamt-Flotte nicht bestanden wurde. */
    public static final String GESAMTFLOTTE_UNVOLLSTAENDIG = "GESAMTFLOTTE_UNVOLLSTAENDIG";
    /** Status, wenn bei Konstanz = nein die Bestandsstruktur fehlt oder nicht stimmt. */
    public static final String BESTANDSSTRUKTUR_FEHLT = "BESTANDSSTRUKTUR_FEHLT";
    /** Status bei fatalem Fehler des Originals. */
    public static final String FATALER_FEHLER = "FATALER_FEHLER";

    private final Modul1 m;
    private String status;
    private int letzteFahrzeugzeile = 5;

    public RechenLauf(Modul1 m) {
        this.m = m;
    }

    public Modul1 modul() {
        return m;
    }

    public String status() {
        return status;
    }

    public int letzteFahrzeugzeile() {
        return letzteFahrzeugzeile;
    }

    /**
     * @param tableauGegeben  Bestandsstruktur als Durchschnitt erfasst (Blatt Tableau)
     * @param tableausGegeben Bestandsstruktur je Jahr erfasst (Blatt Tableaus)
     * @param volumenKontrolleBestaetigen Volumen-Kontrolle bestaetigen und neu rechnen
     */
    public void ausfuehren(boolean tableauGegeben, boolean tableausGegeben, boolean volumenKontrolleBestaetigen) {
        try {
            m.Gesamtflotte_einlesen(true);
            if (!m.letzteGesamtpruefungOk) {
                status = GESAMTFLOTTE_UNVOLLSTAENDIG;
                return;
            }
            if (!m.Konstanz) {
                if (tableausGegeben) {
                    m.schv_Einzeljahre_prüfen();
                } else if (tableauGegeben) {
                    m.schv_Gesamtjahre_prüfen();
                } else {
                    m.letzteStrukturpruefungOk = false;
                }
                if (!m.letzteStrukturpruefungOk) {
                    status = BESTANDSSTRUKTUR_FEHLT;
                    return;
                }
            }
            m.Ergänzen_Prüfen();
            if (m.ausgang == Modul1.Ausgang.VOLUMENKONTROLLE && volumenKontrolleBestaetigen) {
                m.VolumenKontrolle();
            }
            status = m.ausgang.name();
        } catch (FatalerFehler e) {
            status = FATALER_FEHLER;
            m.meldungen.add(new de.flotte.tarif.kern.api.Meldung(de.flotte.tarif.kern.api.Meldung.Art.FEHLER,
                    e.getMessage(), null));
        } finally {
            letzteFahrzeugzeile = m.letzteFahrzeugzeileBelegt();
        }
    }
}

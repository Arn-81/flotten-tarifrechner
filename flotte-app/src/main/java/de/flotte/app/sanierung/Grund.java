package de.flotte.app.sanierung;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Ein Grund aus dem Katalog je Jahr, Aktionstyp und Bereich. Bisher sechs Tabellen, deren Wirkung am Wortlaut hing
 * („kein bot“, „Kündigung…“, „keine Relevanz“). Jetzt steuern ausdrueckliche Merkmale (W-02, BOT-03, SAN-06, SAN-14).
 */
@Entity
@Table(name = "grund")
public class Grund {

    /** Art der Kuendigung, wenn der Grund eine bedeutet. */
    public enum Kuendigung {
        KEINE, KUNDE, WUERTT_KEINE_RUECKMELDUNG, WUERTT_WIDERSPRUCH, WUERTT_OHNE_ANGEBOT, VORHERIGE_AKTION;

        /** Kuendigung durch die Wuerttembergische (Prioritaet bei der Host-Uebergabe, BOT-08). */
        public boolean durchWuerttembergische() {
            return name().startsWith("WUERTT_");
        }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private int jahr;
    @Enumerated(EnumType.STRING)
    private Aktionstyp aktionstyp;
    @Enumerated(EnumType.STRING)
    private Bereich bereich;
    private boolean nein;
    private String text;
    @Enumerated(EnumType.STRING)
    private Kuendigung kuendigung = Kuendigung.KEINE;
    @Column(name = "kein_bot_export")
    private boolean keinBotExport;
    @Column(name = "fachlich_leer")
    private boolean fachlichLeer;
    @Column(name = "zuschlag_pflicht")
    private boolean zuschlagPflicht;
    private boolean standard;
    private int sortierung;
    private boolean aktiv = true;
    @Column(name = "altsystem_id")
    private Integer altsystemId;

    protected Grund() {
    }

    public Grund(int jahr, Aktionstyp aktionstyp, Bereich bereich, boolean nein, String text) {
        this.jahr = jahr;
        this.aktionstyp = aktionstyp;
        this.bereich = bereich;
        this.nein = nein;
        this.text = text;
    }

    /** Kopie fuer ein anderes Jahr (neue Aktionsrunde aus der vorherigen). */
    public Grund kopieFuer(int neuesJahr) {
        Grund g = new Grund(neuesJahr, aktionstyp, bereich, nein, text);
        g.kuendigung = kuendigung;
        g.keinBotExport = keinBotExport;
        g.fachlichLeer = fachlichLeer;
        g.zuschlagPflicht = zuschlagPflicht;
        g.standard = standard;
        g.sortierung = sortierung;
        g.aktiv = aktiv;
        return g;
    }

    public boolean istKuendigung() {
        return kuendigung != Kuendigung.KEINE;
    }

    public Long getId() { return id; }
    public int getJahr() { return jahr; }
    public Aktionstyp getAktionstyp() { return aktionstyp; }
    public Bereich getBereich() { return bereich; }
    public boolean isNein() { return nein; }
    public String getText() { return text; }
    public void setText(String t) { this.text = t; }
    public Kuendigung getKuendigung() { return kuendigung; }
    public void setKuendigung(Kuendigung k) { this.kuendigung = k; }
    public boolean isKeinBotExport() { return keinBotExport; }
    public void setKeinBotExport(boolean b) { this.keinBotExport = b; }
    public boolean isFachlichLeer() { return fachlichLeer; }
    public void setFachlichLeer(boolean b) { this.fachlichLeer = b; }
    public boolean isZuschlagPflicht() { return zuschlagPflicht; }
    public void setZuschlagPflicht(boolean b) { this.zuschlagPflicht = b; }
    public boolean isStandard() { return standard; }
    public void setStandard(boolean b) { this.standard = b; }
    public int getSortierung() { return sortierung; }
    public void setSortierung(int s) { this.sortierung = s; }
    public boolean isAktiv() { return aktiv; }
    public void setAktiv(boolean a) { this.aktiv = a; }
    public Integer getAltsystemId() { return altsystemId; }
    public void setAltsystemId(Integer i) { this.altsystemId = i; }
}

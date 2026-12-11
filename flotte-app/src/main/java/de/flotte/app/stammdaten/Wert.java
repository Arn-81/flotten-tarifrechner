package de.flotte.app.stammdaten;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Eintrag einer Werteliste (Branchen, Vorversicherer, ...). */
@Entity
@Table(name = "werteliste")
public class Wert {

    public static final String BRANCHE = "BRANCHE";
    public static final String VORVERSICHERER = "VORVERSICHERER";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String typ;
    private String wert;
    private int sortierung;
    private boolean aktiv = true;

    protected Wert() {
    }

    public Wert(String typ, String wert, int sortierung) {
        this.typ = typ;
        this.wert = wert;
        this.sortierung = sortierung;
    }

    public Long getId() { return id; }
    public String getTyp() { return typ; }
    public String getWert() { return wert; }
    public void setWert(String w) { this.wert = w; }
    public int getSortierung() { return sortierung; }
    public void setSortierung(int s) { this.sortierung = s; }
    public boolean isAktiv() { return aktiv; }
    public void setAktiv(boolean a) { this.aktiv = a; }
}

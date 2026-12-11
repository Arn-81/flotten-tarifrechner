package de.flotte.app.sanierung;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Vorlauffrist je Aktionstyp fuer die Uebergabe an den Host (BOT-07, bisher AdminBotExportAktionRegel). */
@Entity
@Table(name = "bot_exportregel")
public class BotExportregel {

    
    @Id
    @Enumerated(EnumType.STRING)
    private Aktionstyp aktionstyp;
    @Column(name = "tage_vor_umsetzung")
    private Integer tageVorUmsetzung;
    private boolean aktiv;


    protected BotExportregel() {
    }

    public BotExportregel(Aktionstyp a, Integer tage, boolean aktiv) {
        this.aktionstyp = a;
        this.tageVorUmsetzung = tage;
        this.aktiv = aktiv;
    }

    public Aktionstyp getAktionstyp() { return aktionstyp; }
    public void setAktionstyp(Aktionstyp v) { this.aktionstyp = v; }
    public Integer getTageVorUmsetzung() { return tageVorUmsetzung; }
    public void setTageVorUmsetzung(Integer v) { this.tageVorUmsetzung = v; }
    public boolean isAktiv() { return aktiv; }
    public void setAktiv(boolean v) { this.aktiv = v; }
}

package de.flotte.app.sanierung;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * Auftrag an den Host ueber Bot Sandra: unveraenderlicher Export-Snapshot (JSON im bisherigen Format) und die
 * Rueckmeldung. Solange er EXPORTIERT ist, sperrt er die Massnahme fuer weitere Exporte (BOT-04, BOT-10).
 */
@Entity
@Table(name = "hostauftrag")
public class Hostauftrag {

    /** Lebenszyklus (BOT-11, vereinfacht). */
    public enum Status { EXPORTIERT, IMPORT_OK, IMPORT_FEHLER, MANUELL_ERLEDIGT, VERWORFEN }

    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "massnahme_id")
    private Long massnahmeId;
    @Column(name = "vorgang_guid")
    private String vorgangGuid;
    @Column(name = "bot_user")
    private String botUser;
    @Enumerated(EnumType.STRING)
    private Status status;
    @Column(name = "export_zeit")
    private LocalDateTime exportZeit;
    @Column(name = "export_json")
    private String exportJson;
    @Column(name = "export_datei")
    private String exportDatei;
    @Column(name = "rueckmeldung_zeit")
    private LocalDateTime rueckmeldungZeit;
    @Column(name = "rueckmeldung_json")
    private String rueckmeldungJson;
    @Column(name = "bot_status")
    private String botStatus;
    @Column(name = "host_rueckmeldung")
    private String hostRueckmeldung;
    private String fehler;
    @Column(name = "erledigt_von")
    private String erledigtVon;
    @Version
    private long version;


    protected Hostauftrag() {
    }

    public Hostauftrag(Long massnahmeId, String guid, String botUser, LocalDateTime zeit, String json) {
        this.massnahmeId = massnahmeId;
        this.vorgangGuid = guid;
        this.botUser = botUser;
        this.exportZeit = zeit;
        this.exportJson = json;
        this.status = Status.EXPORTIERT;
    }

    public Long getId() { return id; }
    public Long getMassnahmeId() { return massnahmeId; }
    public void setMassnahmeId(Long v) { this.massnahmeId = v; }
    public String getVorgangGuid() { return vorgangGuid; }
    public void setVorgangGuid(String v) { this.vorgangGuid = v; }
    public String getBotUser() { return botUser; }
    public void setBotUser(String v) { this.botUser = v; }
    public Status getStatus() { return status; }
    public void setStatus(Status v) { this.status = v; }
    public LocalDateTime getExportZeit() { return exportZeit; }
    public void setExportZeit(LocalDateTime v) { this.exportZeit = v; }
    public String getExportJson() { return exportJson; }
    public void setExportJson(String v) { this.exportJson = v; }
    public String getExportDatei() { return exportDatei; }
    public void setExportDatei(String v) { this.exportDatei = v; }
    public LocalDateTime getRueckmeldungZeit() { return rueckmeldungZeit; }
    public void setRueckmeldungZeit(LocalDateTime v) { this.rueckmeldungZeit = v; }
    public String getRueckmeldungJson() { return rueckmeldungJson; }
    public void setRueckmeldungJson(String v) { this.rueckmeldungJson = v; }
    public String getBotStatus() { return botStatus; }
    public void setBotStatus(String v) { this.botStatus = v; }
    public String getHostRueckmeldung() { return hostRueckmeldung; }
    public void setHostRueckmeldung(String v) { this.hostRueckmeldung = v; }
    public String getFehler() { return fehler; }
    public void setFehler(String v) { this.fehler = v; }
    public String getErledigtVon() { return erledigtVon; }
    public void setErledigtVon(String v) { this.erledigtVon = v; }
    public long getVersion() { return version; }
}

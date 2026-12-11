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

/** Statushistorie einer Massnahme mit Quelle (SAN-16). */
@Entity
@Table(name = "massnahme_status_historie")
public class Historie {

    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "massnahme_id")
    private Long massnahmeId;
    @Enumerated(EnumType.STRING)
    private MassnahmeStatus status;
    private LocalDateTime zeitpunkt;
    private String benutzer;
    private String quelle;
    private String bemerkung;


    protected Historie() {
    }

    public Historie(Long massnahmeId, MassnahmeStatus status, String benutzer, String quelle, String bemerkung) {
        this.massnahmeId = massnahmeId;
        this.status = status;
        this.zeitpunkt = LocalDateTime.now();
        this.benutzer = benutzer;
        this.quelle = quelle;
        this.bemerkung = bemerkung == null || bemerkung.length() <= 1000 ? bemerkung : bemerkung.substring(0, 1000);
    }

    public Long getId() { return id; }
    public Long getMassnahmeId() { return massnahmeId; }
    public void setMassnahmeId(Long v) { this.massnahmeId = v; }
    public MassnahmeStatus getStatus() { return status; }
    public void setStatus(MassnahmeStatus v) { this.status = v; }
    public LocalDateTime getZeitpunkt() { return zeitpunkt; }
    public void setZeitpunkt(LocalDateTime v) { this.zeitpunkt = v; }
    public String getBenutzer() { return benutzer; }
    public void setBenutzer(String v) { this.benutzer = v; }
    public String getQuelle() { return quelle; }
    public void setQuelle(String v) { this.quelle = v; }
    public String getBemerkung() { return bemerkung; }
    public void setBemerkung(String v) { this.bemerkung = v; }
}

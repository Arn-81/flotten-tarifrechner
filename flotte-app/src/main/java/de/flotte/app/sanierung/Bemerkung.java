package de.flotte.app.sanierung;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Interne Bemerkung zu einer Massnahme (bisher MassnahmeBemerkung), auch automatisch aus Import und Regeln. */
@Entity
@Table(name = "massnahme_bemerkung")
public class Bemerkung {

    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "massnahme_id")
    private Long massnahmeId;
    private String text;
    private LocalDateTime zeitpunkt;
    private String benutzer;


    protected Bemerkung() {
    }

    public Bemerkung(Long massnahmeId, String text, String benutzer) {
        this.massnahmeId = massnahmeId;
        this.text = text.length() <= 4000 ? text : text.substring(0, 4000);
        this.zeitpunkt = LocalDateTime.now();
        this.benutzer = benutzer;
    }

    public Long getId() { return id; }
    public Long getMassnahmeId() { return massnahmeId; }
    public void setMassnahmeId(Long v) { this.massnahmeId = v; }
    public String getText() { return text; }
    public void setText(String v) { this.text = v; }
    public LocalDateTime getZeitpunkt() { return zeitpunkt; }
    public void setZeitpunkt(LocalDateTime v) { this.zeitpunkt = v; }
    public String getBenutzer() { return benutzer; }
    public void setBenutzer(String v) { this.benutzer = v; }
}

package de.flotte.app.sanierung;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Welche Mail ging wann zu welcher Massnahme (Versandnachweis, bisher MassnahmeMailVersand). */
@Entity
@Table(name = "massnahme_mail")
public class MassnahmeMail {

    public enum Art { ERSTINFORMATION, AKTIONSMAIL, ERINNERUNG }

    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "massnahme_id")
    private Long massnahmeId;
    @Column(name = "nachricht_id")
    private Long nachrichtId;
    @Enumerated(EnumType.STRING)
    private Art art;
    @Column(name = "versandt_am")
    private LocalDateTime versandtAm;
    private LocalDate frist;


    protected MassnahmeMail() {
    }

    public MassnahmeMail(Long massnahmeId, Long nachrichtId, Art art, LocalDate frist) {
        this.massnahmeId = massnahmeId;
        this.nachrichtId = nachrichtId;
        this.art = art;
        this.frist = frist;
        this.versandtAm = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getMassnahmeId() { return massnahmeId; }
    public void setMassnahmeId(Long v) { this.massnahmeId = v; }
    public Long getNachrichtId() { return nachrichtId; }
    public void setNachrichtId(Long v) { this.nachrichtId = v; }
    public Art getArt() { return art; }
    public void setArt(Art v) { this.art = v; }
    public LocalDateTime getVersandtAm() { return versandtAm; }
    public void setVersandtAm(LocalDateTime v) { this.versandtAm = v; }
    public LocalDate getFrist() { return frist; }
    public void setFrist(LocalDate v) { this.frist = v; }
}

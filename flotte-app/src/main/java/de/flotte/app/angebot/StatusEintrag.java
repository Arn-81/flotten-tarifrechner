package de.flotte.app.angebot;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Eintrag der Statushistorie einer Anfrage. */
@Entity
@Table(name = "anfrage_status_historie")
public class StatusEintrag {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "anfrage_id")
    private Long anfrageId;
    @Enumerated(EnumType.STRING)
    private AnfrageStatus status;
    private LocalDateTime zeitpunkt;
    private String benutzer;
    private String bemerkung;

    protected StatusEintrag() {
    }

    public StatusEintrag(Long anfrageId, AnfrageStatus status, String benutzer, String bemerkung) {
        this.anfrageId = anfrageId;
        this.status = status;
        this.benutzer = benutzer;
        this.bemerkung = bemerkung;
        this.zeitpunkt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getAnfrageId() { return anfrageId; }
    public AnfrageStatus getStatus() { return status; }
    public LocalDateTime getZeitpunkt() { return zeitpunkt; }
    public String getBenutzer() { return benutzer; }
    public String getBemerkung() { return bemerkung; }
}

package de.flotte.app.kommunikation;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Versandnachweis einer Mail (statt „in Outlook angezeigt“, MAIL-07/W-09): tatsaechliche und fachliche Empfaenger,
 * Inhalt, Anlagen, Versandmodus, Ergebnis.
 */
@Entity
@Table(name = "nachricht")
public class Nachricht {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "anfrage_id")
    private Long anfrageId;
    private String vorlage;
    private String absender;
    private String an;
    private String cc;
    private String bcc;
    @Column(name = "an_fachlich")
    private String anFachlich;
    private String betreff;
    @Column(name = "inhalt_html")
    private String inhaltHtml;
    private String anlagen;
    private String dokumente;
    private String versandmodus;
    private String status;
    private String fehler;
    private String ablage;
    @Column(name = "message_id")
    private String messageId;
    @Column(name = "versandt_am")
    private LocalDateTime versandtAm;
    @Column(name = "versandt_von")
    private String versandtVon;

    protected Nachricht() {
    }

    public Nachricht(Long anfrageId, String vorlage, String absender, String an, String cc, String bcc,
                     String anFachlich, String betreff, String inhaltHtml, String anlagen, String dokumente,
                     String versandmodus, String versandtVon) {
        this.anfrageId = anfrageId;
        this.vorlage = vorlage;
        this.absender = absender;
        this.an = an;
        this.cc = cc;
        this.bcc = bcc;
        this.anFachlich = anFachlich;
        this.betreff = betreff;
        this.inhaltHtml = inhaltHtml;
        this.anlagen = anlagen;
        this.dokumente = dokumente;
        this.versandmodus = versandmodus;
        this.versandtVon = versandtVon;
        this.versandtAm = LocalDateTime.now();
    }

    public void ergebnis(String status, String fehler, String ablage, String messageId) {
        this.status = status;
        this.fehler = fehler == null || fehler.length() <= 2000 ? fehler : fehler.substring(0, 2000);
        this.ablage = ablage;
        this.messageId = messageId;
    }

    public void dokumente(String dokumente) {
        this.dokumente = dokumente;
    }

    public Long getId() { return id; }
    public Long getAnfrageId() { return anfrageId; }
    public String getVorlage() { return vorlage; }
    public String getAbsender() { return absender; }
    public String getAn() { return an; }
    public String getCc() { return cc; }
    public String getBcc() { return bcc; }
    public String getAnFachlich() { return anFachlich; }
    public String getBetreff() { return betreff; }
    public String getInhaltHtml() { return inhaltHtml; }
    public String getAnlagen() { return anlagen; }
    public String getDokumente() { return dokumente; }
    public String getVersandmodus() { return versandmodus; }
    public String getStatus() { return status; }
    public String getFehler() { return fehler; }
    public String getAblage() { return ablage; }
    public String getMessageId() { return messageId; }
    public LocalDateTime getVersandtAm() { return versandtAm; }
    public String getVersandtVon() { return versandtVon; }
}

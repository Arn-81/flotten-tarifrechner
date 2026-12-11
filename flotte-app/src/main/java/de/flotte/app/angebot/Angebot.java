package de.flotte.app.angebot;

import java.math.BigDecimal;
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
import jakarta.persistence.Version;

/**
 * Ein gerechnetes Angebot zu einer Anfrage: Hauptangebot oder Alternative. Eingabe, Rueckfrage-Antworten und
 * Ergebnis des Tarifkerns werden als unveraenderlicher Snapshot gespeichert (Analyse 10.3), zusammen mit
 * Tarifversion und Tarifrolle. Damit ist jedes versendete Angebot nachrechenbar.
 */
@Entity
@Table(name = "angebot")
public class Angebot {

    public enum Status { ENTWURF, VERSENDET, VERWORFEN }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "anfrage_id")
    private Long anfrageId;
    private int nummer;
    private String bezeichnung;
    private boolean hauptangebot;
    @Enumerated(EnumType.STRING)
    private Status status = Status.ENTWURF;
    private String tarifversion;
    private String tarifrolle;
    private String rechenstatus;
    private String eingabe;
    private String bestaetigungen;
    private String ergebnis;
    private LocalDate stichtag;
    @Column(name = "beitrag_netto")
    private BigDecimal beitragNetto;
    @Column(name = "beitrag_brutto")
    private BigDecimal beitragBrutto;
    private BigDecimal nachlass;
    private BigDecimal zuschlag;
    @Column(name = "agentur_rabatt")
    private BigDecimal agenturRabatt;
    @Column(name = "anzahl_fahrzeuge")
    private Integer anzahlFahrzeuge;
    @Column(name = "berechnet_am")
    private LocalDateTime berechnetAm;
    @Column(name = "berechnet_von")
    private String berechnetVon;
    @Version
    private long version;

    protected Angebot() {
    }

    public Angebot(Long anfrageId, int nummer) {
        this.anfrageId = anfrageId;
        this.nummer = nummer;
    }

    public Long getId() { return id; }
    public Long getAnfrageId() { return anfrageId; }
    public int getNummer() { return nummer; }
    public String getBezeichnung() { return bezeichnung; }
    public void setBezeichnung(String b) { this.bezeichnung = b; }
    public boolean isHauptangebot() { return hauptangebot; }
    public void setHauptangebot(boolean h) { this.hauptangebot = h; }
    public Status getStatus() { return status; }
    public void setStatus(Status s) { this.status = s; }
    public String getTarifversion() { return tarifversion; }
    public void setTarifversion(String t) { this.tarifversion = t; }
    public String getTarifrolle() { return tarifrolle; }
    public void setTarifrolle(String t) { this.tarifrolle = t; }
    public String getRechenstatus() { return rechenstatus; }
    public void setRechenstatus(String r) { this.rechenstatus = r; }
    public String getEingabe() { return eingabe; }
    public void setEingabe(String e) { this.eingabe = e; }
    public String getBestaetigungen() { return bestaetigungen; }
    public void setBestaetigungen(String b) { this.bestaetigungen = b; }
    public String getErgebnis() { return ergebnis; }
    public void setErgebnis(String e) { this.ergebnis = e; }
    public LocalDate getStichtag() { return stichtag; }
    public void setStichtag(LocalDate s) { this.stichtag = s; }
    public BigDecimal getBeitragNetto() { return beitragNetto; }
    public void setBeitragNetto(BigDecimal b) { this.beitragNetto = b; }
    public BigDecimal getBeitragBrutto() { return beitragBrutto; }
    public void setBeitragBrutto(BigDecimal b) { this.beitragBrutto = b; }
    public BigDecimal getNachlass() { return nachlass; }
    public void setNachlass(BigDecimal n) { this.nachlass = n; }
    public BigDecimal getZuschlag() { return zuschlag; }
    public void setZuschlag(BigDecimal z) { this.zuschlag = z; }
    public BigDecimal getAgenturRabatt() { return agenturRabatt; }
    public void setAgenturRabatt(BigDecimal a) { this.agenturRabatt = a; }
    public Integer getAnzahlFahrzeuge() { return anzahlFahrzeuge; }
    public void setAnzahlFahrzeuge(Integer a) { this.anzahlFahrzeuge = a; }
    public LocalDateTime getBerechnetAm() { return berechnetAm; }
    public void setBerechnetAm(LocalDateTime b) { this.berechnetAm = b; }
    public String getBerechnetVon() { return berechnetVon; }
    public void setBerechnetVon(String b) { this.berechnetVon = b; }
    public long getVersion() { return version; }
}

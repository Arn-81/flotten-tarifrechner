package de.flotte.app.angebot;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import de.flotte.app.plattform.Benutzer;
import de.flotte.app.stammdaten.Rahmenvertrag;
import de.flotte.app.stammdaten.Vermittler;

/** Angebotsanfrage (heute tbl_Angebot der AnbahnungsDB). Die gerechneten Angebote haengen als {@link Angebot} daran. */
@Entity
@Table(name = "anfrage")
public class Anfrage {

    public enum Quelle { MANUELL, KI, IMPORT }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String rahmenpolice;
    private String flottenname;
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "vermittler_id")
    private Vermittler vermittler;
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "rahmenvertrag_id")
    private Rahmenvertrag rahmenvertrag;
    private String branche;
    @Column(name = "branche_info")
    private String brancheInfo;
    private String vorversicherer;
    @Column(name = "anzahl_flottenrisiken")
    private Integer anzahlFlottenrisiken;
    private LocalDate versicherungsbeginn;
    private LocalDate eingangsdatum;
    @Enumerated(EnumType.STRING)
    private Quelle quelle = Quelle.MANUELL;
    @Enumerated(EnumType.STRING)
    private AnfrageStatus status = AnfrageStatus.EINGEGANGEN;
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "zustaendig_id")
    private Benutzer zustaendig;
    private BigDecimal nachlass;
    private BigDecimal zuschlag;
    @Column(name = "closing_nachlass")
    private BigDecimal closingNachlass;
    private BigDecimal angebotspreis;
    /** Grund, wenn das Angebot verloren ging oder wir abgelehnt haben (Gewinn-/Verlustanalyse, Idee 5). */
    @Enumerated(EnumType.STRING)
    @Column(name = "ergebnis_grund")
    private Ergebnisgrund ergebnisGrund;
    @Column(name = "weiterleitung_ku_am")
    private LocalDate weiterleitungKuAm;
    @Column(name = "bemerkung_oeffentlich")
    private String bemerkungOeffentlich;
    @Column(name = "bemerkung_intern")
    private String bemerkungIntern;
    @Version
    private long version;
    @Column(name = "angelegt_am")
    private LocalDateTime angelegtAm;
    @Column(name = "angelegt_von")
    private String angelegtVon;
    @Column(name = "geaendert_am")
    private LocalDateTime geaendertAm;
    @Column(name = "geaendert_von")
    private String geaendertVon;

    /** Setzt die Aenderungsfelder (bei Neuanlage auch die Anlagefelder). */
    public void gestempelt(String benutzer) {
        LocalDateTime jetzt = LocalDateTime.now();
        if (angelegtAm == null) {
            angelegtAm = jetzt;
            angelegtVon = benutzer;
        }
        geaendertAm = jetzt;
        geaendertVon = benutzer;
    }

    public Long getId() { return id; }
    public String getRahmenpolice() { return rahmenpolice; }
    public void setRahmenpolice(String r) { this.rahmenpolice = r; }
    public String getFlottenname() { return flottenname; }
    public void setFlottenname(String f) { this.flottenname = f; }
    public Vermittler getVermittler() { return vermittler; }
    public void setVermittler(Vermittler v) { this.vermittler = v; }
    public Rahmenvertrag getRahmenvertrag() { return rahmenvertrag; }
    public void setRahmenvertrag(Rahmenvertrag r) { this.rahmenvertrag = r; }
    public String getBranche() { return branche; }
    public void setBranche(String b) { this.branche = b; }
    public String getBrancheInfo() { return brancheInfo; }
    public void setBrancheInfo(String b) { this.brancheInfo = b; }
    public String getVorversicherer() { return vorversicherer; }
    public void setVorversicherer(String v) { this.vorversicherer = v; }
    public Integer getAnzahlFlottenrisiken() { return anzahlFlottenrisiken; }
    public void setAnzahlFlottenrisiken(Integer a) { this.anzahlFlottenrisiken = a; }
    public LocalDate getVersicherungsbeginn() { return versicherungsbeginn; }
    public void setVersicherungsbeginn(LocalDate v) { this.versicherungsbeginn = v; }
    public LocalDate getEingangsdatum() { return eingangsdatum; }
    public void setEingangsdatum(LocalDate e) { this.eingangsdatum = e; }
    public Quelle getQuelle() { return quelle; }
    public void setQuelle(Quelle q) { this.quelle = q; }
    public AnfrageStatus getStatus() { return status; }
    public void setStatus(AnfrageStatus s) { this.status = s; }
    public Benutzer getZustaendig() { return zustaendig; }
    public void setZustaendig(Benutzer z) { this.zustaendig = z; }
    public BigDecimal getNachlass() { return nachlass; }
    public void setNachlass(BigDecimal n) { this.nachlass = n; }
    public BigDecimal getZuschlag() { return zuschlag; }
    public void setZuschlag(BigDecimal z) { this.zuschlag = z; }
    public BigDecimal getClosingNachlass() { return closingNachlass; }
    public void setClosingNachlass(BigDecimal c) { this.closingNachlass = c; }
    public BigDecimal getAngebotspreis() { return angebotspreis; }
    public void setAngebotspreis(BigDecimal a) { this.angebotspreis = a; }
    public Ergebnisgrund getErgebnisGrund() { return ergebnisGrund; }
    public void setErgebnisGrund(Ergebnisgrund g) { this.ergebnisGrund = g; }
    public LocalDate getWeiterleitungKuAm() { return weiterleitungKuAm; }
    public void setWeiterleitungKuAm(LocalDate w) { this.weiterleitungKuAm = w; }
    public String getBemerkungOeffentlich() { return bemerkungOeffentlich; }
    public void setBemerkungOeffentlich(String b) { this.bemerkungOeffentlich = b; }
    public String getBemerkungIntern() { return bemerkungIntern; }
    public void setBemerkungIntern(String b) { this.bemerkungIntern = b; }
    public long getVersion() { return version; }
    public LocalDateTime getAngelegtAm() { return angelegtAm; }
    public String getAngelegtVon() { return angelegtVon; }
    public LocalDateTime getGeaendertAm() { return geaendertAm; }
    public String getGeaendertVon() { return geaendertVon; }
}

package de.flotte.app.stammdaten;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** Flotten-Rahmenvertrag (Rahmenpolice) mit Kunde. Heute nur als Textschluessel in beiden Datenbanken. */
@Entity
@Table(name = "rahmenvertrag")
public class Rahmenvertrag {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String rahmenpolice;
    @Column(name = "kunde_name")
    private String kundeName;
    @Column(name = "kunden_nr")
    private String kundenNr;
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "vermittler_id")
    private Vermittler vermittler;
    private String branche;
    private String status;
    private LocalDate beginn;
    private LocalDate storno;
    private String hauptfaelligkeit;
    @Column(name = "ibap_klausel")
    private boolean ibapKlausel;
    private String tarifart;
    @Column(name = "anzahl_risiken")
    private Integer anzahlRisiken;
    @Version
    private long version;
    @Column(name = "angelegt_am")
    private LocalDateTime angelegtAm;
    @Column(name = "geaendert_am")
    private LocalDateTime geaendertAm;

    @PrePersist
    void vorAnlage() {
        angelegtAm = LocalDateTime.now();
        geaendertAm = angelegtAm;
    }

    @PreUpdate
    void vorAenderung() {
        geaendertAm = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getRahmenpolice() { return rahmenpolice; }
    public void setRahmenpolice(String r) { this.rahmenpolice = r; }
    public String getKundeName() { return kundeName; }
    public void setKundeName(String k) { this.kundeName = k; }
    public String getKundenNr() { return kundenNr; }
    public void setKundenNr(String k) { this.kundenNr = k; }
    public Vermittler getVermittler() { return vermittler; }
    public void setVermittler(Vermittler v) { this.vermittler = v; }
    public String getBranche() { return branche; }
    public void setBranche(String b) { this.branche = b; }
    public String getStatus() { return status; }
    public void setStatus(String s) { this.status = s; }
    public LocalDate getBeginn() { return beginn; }
    public void setBeginn(LocalDate b) { this.beginn = b; }
    public LocalDate getStorno() { return storno; }
    public void setStorno(LocalDate s) { this.storno = s; }
    public String getHauptfaelligkeit() { return hauptfaelligkeit; }
    public void setHauptfaelligkeit(String h) { this.hauptfaelligkeit = h; }
    public boolean isIbapKlausel() { return ibapKlausel; }
    public void setIbapKlausel(boolean i) { this.ibapKlausel = i; }
    public String getTarifart() { return tarifart; }
    public void setTarifart(String t) { this.tarifart = t; }
    public Integer getAnzahlRisiken() { return anzahlRisiken; }
    public void setAnzahlRisiken(Integer a) { this.anzahlRisiken = a; }
    public long getVersion() { return version; }
}

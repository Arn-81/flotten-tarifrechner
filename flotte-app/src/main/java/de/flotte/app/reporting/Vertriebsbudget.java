package de.flotte.app.reporting;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import de.flotte.app.stammdaten.Vertriebsweg;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** Budgetrahmen je Jahr: je RD/VD oder fuer den Direktionsbeauftragten je Vertriebsweg (bisher AdminVertriebsbudget). */
@Entity
@Table(name = "vertriebsbudget")
public class Vertriebsbudget {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private int jahr;
    @Enumerated(EnumType.STRING)
    private Budgetart art;
    private String organisationseinheit;
    @Enumerated(EnumType.STRING)
    private Vertriebsweg vertriebsweg;
    private BigDecimal betrag;
    private String bemerkung;
    @Version
    private long version;
    @Column(name = "geaendert_am")
    private LocalDateTime geaendertAm;
    @Column(name = "geaendert_von")
    private String geaendertVon;

    protected Vertriebsbudget() {
    }

    public Vertriebsbudget(int jahr, Budgetart art) {
        this.jahr = jahr;
        this.art = art;
    }

    @PrePersist
    @PreUpdate
    void stempeln() {
        geaendertAm = LocalDateTime.now();
        if (geaendertVon == null) {
            geaendertVon = "SYSTEM";
        }
    }

    public Long getId() { return id; }
    public int getJahr() { return jahr; }
    public void setJahr(int jahr) { this.jahr = jahr; }
    public Budgetart getArt() { return art; }
    public void setArt(Budgetart art) { this.art = art; }
    public String getOrganisationseinheit() { return organisationseinheit; }
    public void setOrganisationseinheit(String o) { this.organisationseinheit = o; }
    public Vertriebsweg getVertriebsweg() { return vertriebsweg; }
    public void setVertriebsweg(Vertriebsweg v) { this.vertriebsweg = v; }
    public BigDecimal getBetrag() { return betrag; }
    public void setBetrag(BigDecimal betrag) { this.betrag = betrag; }
    public String getBemerkung() { return bemerkung; }
    public void setBemerkung(String bemerkung) { this.bemerkung = bemerkung; }
    public long getVersion() { return version; }
    public LocalDateTime getGeaendertAm() { return geaendertAm; }
    public String getGeaendertVon() { return geaendertVon; }
    public void setGeaendertVon(String v) { this.geaendertVon = v; }
}

package de.flotte.app.reporting;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Verwendung eines Vertriebsbudgets fuer eine Massnahme (bisher MassnahmeErgebnisbeeinflussungVertriebsbudget). */
@Entity
@Table(name = "massnahme_budget")
public class MassnahmeBudget {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "massnahme_id")
    private Long massnahmeId;
    @Enumerated(EnumType.STRING)
    private Budgetart art;
    private BigDecimal betrag;
    private String bemerkung;
    @Column(name = "erfasst_am")
    private LocalDateTime erfasstAm;
    @Column(name = "erfasst_von")
    private String erfasstVon;

    protected MassnahmeBudget() {
    }

    public MassnahmeBudget(Long massnahmeId, Budgetart art, BigDecimal betrag, String bemerkung, String von) {
        this.massnahmeId = massnahmeId;
        this.art = art;
        this.betrag = betrag;
        this.bemerkung = bemerkung;
        this.erfasstVon = von;
        this.erfasstAm = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getMassnahmeId() { return massnahmeId; }
    public Budgetart getArt() { return art; }
    public BigDecimal getBetrag() { return betrag; }
    public String getBemerkung() { return bemerkung; }
    public LocalDateTime getErfasstAm() { return erfasstAm; }
    public String getErfasstVon() { return erfasstVon; }
}

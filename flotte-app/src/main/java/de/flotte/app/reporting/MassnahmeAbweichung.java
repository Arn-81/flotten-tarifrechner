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

/** Grund mit Betrag, warum das Ergebnis einer Massnahme von der Erwartung abweicht (bisher Datenlage-Felder). */
@Entity
@Table(name = "massnahme_abweichung")
public class MassnahmeAbweichung {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "massnahme_id")
    private Long massnahmeId;
    @Enumerated(EnumType.STRING)
    private Abweichungsgrund grund;
    private BigDecimal betrag;
    private String bemerkung;
    @Column(name = "erfasst_am")
    private LocalDateTime erfasstAm;
    @Column(name = "erfasst_von")
    private String erfasstVon;

    protected MassnahmeAbweichung() {
    }

    public MassnahmeAbweichung(Long massnahmeId, Abweichungsgrund grund, BigDecimal betrag, String bemerkung,
                               String von) {
        this.massnahmeId = massnahmeId;
        this.grund = grund;
        this.betrag = betrag;
        this.bemerkung = bemerkung;
        this.erfasstVon = von;
        this.erfasstAm = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getMassnahmeId() { return massnahmeId; }
    public Abweichungsgrund getGrund() { return grund; }
    public BigDecimal getBetrag() { return betrag; }
    public String getBemerkung() { return bemerkung; }
    public LocalDateTime getErfasstAm() { return erfasstAm; }
    public String getErfasstVon() { return erfasstVon; }
}

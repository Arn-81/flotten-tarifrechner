package de.flotte.app.sanierung;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Alternativangebot einer Massnahme (SAN-13): eigener Zuschlag, Selbstbeteiligungen, Ersparnisse, Ergebnis. */
@Entity
@Table(name = "massnahme_variante")
public class Variante {

    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @JsonIgnore
    @ManyToOne
    @JoinColumn(name = "massnahme_id")
    private Massnahme massnahme;
    private int nummer;
    private BigDecimal zuschlag;
    @Column(name = "kh_sb")
    private BigDecimal khSb;
    @Column(name = "vk_sb")
    private BigDecimal vkSb;
    @Column(name = "tk_sb")
    private BigDecimal tkSb;
    @Column(name = "ersparnis_kh_sb")
    private BigDecimal ersparnisKhSb;
    @Column(name = "ersparnis_kasko_sb")
    private BigDecimal ersparnisKaskoSb;
    private BigDecimal schadenrueckkauf;
    private boolean gewinnbeteiligung;
    private BigDecimal mehrbeitrag;
    private BigDecimal ergebnis;


    protected Variante() {
    }

    Variante(Massnahme m, int nummer) {
        this.massnahme = m;
        this.nummer = nummer;
    }

    public Long getId() { return id; }
    public Massnahme getMassnahme() { return massnahme; }
    public void setMassnahme(Massnahme v) { this.massnahme = v; }
    public int getNummer() { return nummer; }
    public void setNummer(int v) { this.nummer = v; }
    public BigDecimal getZuschlag() { return zuschlag; }
    public void setZuschlag(BigDecimal v) { this.zuschlag = v; }
    public BigDecimal getKhSb() { return khSb; }
    public void setKhSb(BigDecimal v) { this.khSb = v; }
    public BigDecimal getVkSb() { return vkSb; }
    public void setVkSb(BigDecimal v) { this.vkSb = v; }
    public BigDecimal getTkSb() { return tkSb; }
    public void setTkSb(BigDecimal v) { this.tkSb = v; }
    public BigDecimal getErsparnisKhSb() { return ersparnisKhSb; }
    public void setErsparnisKhSb(BigDecimal v) { this.ersparnisKhSb = v; }
    public BigDecimal getErsparnisKaskoSb() { return ersparnisKaskoSb; }
    public void setErsparnisKaskoSb(BigDecimal v) { this.ersparnisKaskoSb = v; }
    public BigDecimal getSchadenrueckkauf() { return schadenrueckkauf; }
    public void setSchadenrueckkauf(BigDecimal v) { this.schadenrueckkauf = v; }
    public boolean isGewinnbeteiligung() { return gewinnbeteiligung; }
    public void setGewinnbeteiligung(boolean v) { this.gewinnbeteiligung = v; }
    public BigDecimal getMehrbeitrag() { return mehrbeitrag; }
    public void setMehrbeitrag(BigDecimal v) { this.mehrbeitrag = v; }
    public BigDecimal getErgebnis() { return ergebnis; }
    public void setErgebnis(BigDecimal v) { this.ergebnis = v; }
}

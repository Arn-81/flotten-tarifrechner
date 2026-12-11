package de.flotte.app.sanierung;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import de.flotte.app.plattform.Benutzer;
import de.flotte.app.stammdaten.Rahmenvertrag;
import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * Massnahme: eine Aktion fuer einen Rahmenvertrag in einem Jahr (SAN-01). Renta und Mail-Einstellung waren im
 * Altsystem 1:1-Tabellen und stehen hier direkt an der Massnahme; Alternativen sind {@link Variante}n (1:n statt vier
 * fester Spaltenbloecke). Prozentwerte in Prozentpunkten (10 = 10 %), wie im Altsystem und im Bot-Format.
 */
@Entity
@Table(name = "massnahme")
public class Massnahme {

    /** Signatur der Vermittler-Mail (MAIL-04). */
    public enum Signatur { SACHBEARBEITUNG, TEAM }

    /** Wer die Rueckmeldung erfasst hat. */
    public enum Quelle { SACHBEARBEITUNG, VERMITTLER }

    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private int jahr;
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "rahmenvertrag_id")
    private Rahmenvertrag rahmenvertrag;
    @Enumerated(EnumType.STRING)
    private Aktionstyp aktionstyp;
    private boolean zusaetzlich;
    @Enumerated(EnumType.STRING)
    private MassnahmeStatus status;
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "sachbearbeiter_id")
    private Benutzer sachbearbeiter;
    @Column(name = "uw_zuordnung")
    private String uwZuordnung;
    @Column(name = "mitwirker_nr")
    private String mitwirkerNr;
    @Column(name = "versand_ueber_vermittler")
    private boolean versandUeberVermittler;
    private boolean sammelabrechnung;
    @Column(name = "umsetzung_zum")
    private LocalDate umsetzungZum;
    private boolean kuendigung;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "san_grund_id")
    private Grund sanGrund;
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "san_nein_grund_id")
    private Grund sanNeinGrund;
    @Column(name = "san_bemerkung")
    private String sanBemerkung;
    @Column(name = "san_nein_bemerkung")
    private String sanNeinBemerkung;
    @Column(name = "san_zuschlag")
    private BigDecimal sanZuschlag;
    @Column(name = "san_mehrbeitrag")
    private BigDecimal sanMehrbeitrag;
    @Column(name = "san_schadenrueckkauf")
    private BigDecimal sanSchadenrueckkauf;
    @Column(name = "san_ersparnis_kh_sb")
    private BigDecimal sanErsparnisKhSb;
    @Column(name = "san_ersparnis_kasko_sb")
    private BigDecimal sanErsparnisKaskoSb;
    @Column(name = "san_kh_sb")
    private BigDecimal sanKhSb;
    @Column(name = "san_vk_sb")
    private BigDecimal sanVkSb;
    @Column(name = "san_tk_sb")
    private BigDecimal sanTkSb;
    @Column(name = "san_gewinnbeteiligung")
    private boolean sanGewinnbeteiligung;
    @Column(name = "san_ergebnis")
    private BigDecimal sanErgebnis;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "ibapk_grund_id")
    private Grund ibapkGrund;
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "ibapk_nein_grund_id")
    private Grund ibapkNeinGrund;
    @Column(name = "ibapk_bemerkung")
    private String ibapkBemerkung;
    @Column(name = "ibapk_nein_bemerkung")
    private String ibapkNeinBemerkung;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "ibapu_grund_id")
    private Grund ibapuGrund;
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "ibapu_nein_grund_id")
    private Grund ibapuNeinGrund;
    @Column(name = "ibapu_bemerkung")
    private String ibapuBemerkung;
    @Column(name = "ibapu_nein_bemerkung")
    private String ibapuNeinBemerkung;
    @Column(name = "ibapu_zuschlag")
    private BigDecimal ibapuZuschlag;
    @Column(name = "ibapu_mehrbeitrag")
    private BigDecimal ibapuMehrbeitrag;
    private BigDecimal gesamtergebnis;

    @Column(name = "renta_sq_mehrjahre")
    private BigDecimal rentaSqMehrjahre;
    @Column(name = "renta_sq_mehrjahre_jahre")
    private String rentaSqMehrjahreJahre;
    @Column(name = "renta_aufwand_mehrjahre")
    private BigDecimal rentaAufwandMehrjahre;
    @Column(name = "renta_vb_mehrjahre")
    private BigDecimal rentaVbMehrjahre;
    @Column(name = "renta_sq_einjahr")
    private BigDecimal rentaSqEinjahr;
    @Column(name = "renta_aufwand_einjahr")
    private BigDecimal rentaAufwandEinjahr;
    @Column(name = "renta_vb_einjahr")
    private BigDecimal rentaVbEinjahr;
    @Column(name = "renta_jbb_einjahr")
    private BigDecimal rentaJbbEinjahr;
    @Column(name = "renta_bezugsjahr")
    private Integer rentaBezugsjahr;
    @Column(name = "renta_erwartung_prozent")
    private BigDecimal rentaErwartungProzent;
    @Column(name = "renta_erwartung_euro")
    private BigDecimal rentaErwartungEuro;
    @Column(name = "renta_ergebnis_storno")
    private BigDecimal rentaErgebnisStorno;

    @Column(name = "rueckmelde_datum")
    private LocalDate rueckmeldeDatum;
    @Column(name = "erinnerung_datum")
    private LocalDate erinnerungDatum;
    @Enumerated(EnumType.STRING)
    private Signatur signatur = Signatur.SACHBEARBEITUNG;

    @Enumerated(EnumType.STRING)
    private Rueckmeldung rueckmeldung;
    @Column(name = "rueckmeldung_variante")
    private Integer rueckmeldungVariante;
    @Column(name = "rueckmeldung_text")
    private String rueckmeldungText;
    @Column(name = "rueckmeldung_am")
    private LocalDateTime rueckmeldungAm;
    @Enumerated(EnumType.STRING)
    @Column(name = "rueckmeldung_quelle")
    private Quelle rueckmeldungQuelle;
    @Column(name = "rueckmeldung_uebernommen")
    private boolean rueckmeldungUebernommen;
    @Column(name = "rueckmelde_token")
    private String rueckmeldeToken;

    @Column(name = "weitergabe_vertrieb_am")
    private LocalDateTime weitergabeVertriebAm;
    @Column(name = "erledigt_am")
    private LocalDateTime erledigtAm;
    @Column(name = "erneute_weitergabe_bot")
    private LocalDateTime erneuteWeitergabeBot;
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


    @OneToMany(mappedBy = "massnahme", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("nummer")
    private List<Variante> varianten = new ArrayList<>();

    protected Massnahme() {
    }

    public Massnahme(int jahr, Rahmenvertrag rv, Aktionstyp aktionstyp, String von) {
        this.jahr = jahr;
        this.rahmenvertrag = rv;
        this.aktionstyp = aktionstyp;
        this.status = MassnahmeStatus.OFFEN;
        this.angelegtAm = LocalDateTime.now();
        this.angelegtVon = von;
        this.geaendertAm = angelegtAm;
        this.geaendertVon = von;
    }

    public void geaendert(String von) {
        this.geaendertAm = LocalDateTime.now();
        this.geaendertVon = von;
    }

    public List<Variante> getVarianten() {
        varianten.sort(Comparator.comparingInt(Variante::getNummer));
        return varianten;
    }

    public Variante variante(int nummer) {
        return varianten.stream().filter(v -> v.getNummer() == nummer).findFirst().orElse(null);
    }

    public Variante varianteAnlegen(int nummer) {
        Variante v = variante(nummer);
        if (v == null) {
            v = new Variante(this, nummer);
            varianten.add(v);
        }
        return v;
    }

    public void variantenLeeren() {
        varianten.clear();
    }

    /** Entfernt Alternativen mit hoeherer Nummer (bestehende werden weiterverwendet, die Nummer ist eindeutig). */
    public void variantenKuerzen(int anzahl) {
        varianten.removeIf(v -> v.getNummer() > anzahl);
    }

    public Grund grund(Bereich b, boolean nein) {
        return switch (b) {
            case SANIERUNG -> nein ? sanNeinGrund : sanGrund;
            case IBAP_KLAUSEL -> nein ? ibapkNeinGrund : ibapkGrund;
            case IBAP_UMSETZUNG -> nein ? ibapuNeinGrund : ibapuGrund;
        };
    }

    public void setGrund(Bereich b, boolean nein, Grund g) {
        switch (b) {
            case SANIERUNG -> { if (nein) sanNeinGrund = g; else sanGrund = g; }
            case IBAP_KLAUSEL -> { if (nein) ibapkNeinGrund = g; else ibapkGrund = g; }
            case IBAP_UMSETZUNG -> { if (nein) ibapuNeinGrund = g; else ibapuGrund = g; }
        }
    }

    /** Ja-Grund des Bereichs, wenn er fachlich etwas bedeutet (nicht „keine Relevanz“, nicht leer). */
    public Grund jaGrund(Bereich b) {
        Grund g = grund(b, false);
        return g == null || g.isFachlichLeer() ? null : g;
    }

    /** Nein-Grund des Bereichs, wenn er fachlich etwas bedeutet. */
    public Grund neinGrund(Bereich b) {
        Grund g = grund(b, true);
        return g == null || g.isFachlichLeer() ? null : g;
    }

    /** Ein gewaehlter Grund bedeutet Kuendigung (SAN-06, bisher Like '*Kündigung*'). */
    public boolean kuendigungsgrund() {
        for (Bereich b : Bereich.values()) {
            Grund g = jaGrund(b);
            if (g != null && g.istKuendigung()) {
                return true;
            }
        }
        return false;
    }

    public String getBemerkung(Bereich b, boolean nein) {
        return switch (b) {
            case SANIERUNG -> nein ? sanNeinBemerkung : sanBemerkung;
            case IBAP_KLAUSEL -> nein ? ibapkNeinBemerkung : ibapkBemerkung;
            case IBAP_UMSETZUNG -> nein ? ibapuNeinBemerkung : ibapuBemerkung;
        };
    }

    public void setBemerkung(Bereich b, boolean nein, String t) {
        switch (b) {
            case SANIERUNG -> { if (nein) sanNeinBemerkung = t; else sanBemerkung = t; }
            case IBAP_KLAUSEL -> { if (nein) ibapkNeinBemerkung = t; else ibapkBemerkung = t; }
            case IBAP_UMSETZUNG -> { if (nein) ibapuNeinBemerkung = t; else ibapuBemerkung = t; }
        }
    }

    public Long getId() { return id; }
    public int getJahr() { return jahr; }
    public void setJahr(int v) { this.jahr = v; }
    public Rahmenvertrag getRahmenvertrag() { return rahmenvertrag; }
    public void setRahmenvertrag(Rahmenvertrag v) { this.rahmenvertrag = v; }
    public Aktionstyp getAktionstyp() { return aktionstyp; }
    public void setAktionstyp(Aktionstyp v) { this.aktionstyp = v; }
    public boolean isZusaetzlich() { return zusaetzlich; }
    public void setZusaetzlich(boolean v) { this.zusaetzlich = v; }
    public MassnahmeStatus getStatus() { return status; }
    public void setStatus(MassnahmeStatus v) { this.status = v; }
    public Benutzer getSachbearbeiter() { return sachbearbeiter; }
    public void setSachbearbeiter(Benutzer v) { this.sachbearbeiter = v; }
    public String getUwZuordnung() { return uwZuordnung; }
    public void setUwZuordnung(String v) { this.uwZuordnung = v; }
    public String getMitwirkerNr() { return mitwirkerNr; }
    public void setMitwirkerNr(String v) { this.mitwirkerNr = v; }
    public boolean isVersandUeberVermittler() { return versandUeberVermittler; }
    public void setVersandUeberVermittler(boolean v) { this.versandUeberVermittler = v; }
    public boolean isSammelabrechnung() { return sammelabrechnung; }
    public void setSammelabrechnung(boolean v) { this.sammelabrechnung = v; }
    public LocalDate getUmsetzungZum() { return umsetzungZum; }
    public void setUmsetzungZum(LocalDate v) { this.umsetzungZum = v; }
    public boolean isKuendigung() { return kuendigung; }
    public void setKuendigung(boolean v) { this.kuendigung = v; }
    public Grund getSanGrund() { return sanGrund; }
    public void setSanGrund(Grund v) { this.sanGrund = v; }
    public Grund getSanNeinGrund() { return sanNeinGrund; }
    public void setSanNeinGrund(Grund v) { this.sanNeinGrund = v; }
    public String getSanBemerkung() { return sanBemerkung; }
    public void setSanBemerkung(String v) { this.sanBemerkung = v; }
    public String getSanNeinBemerkung() { return sanNeinBemerkung; }
    public void setSanNeinBemerkung(String v) { this.sanNeinBemerkung = v; }
    public BigDecimal getSanZuschlag() { return sanZuschlag; }
    public void setSanZuschlag(BigDecimal v) { this.sanZuschlag = v; }
    public BigDecimal getSanMehrbeitrag() { return sanMehrbeitrag; }
    public void setSanMehrbeitrag(BigDecimal v) { this.sanMehrbeitrag = v; }
    public BigDecimal getSanSchadenrueckkauf() { return sanSchadenrueckkauf; }
    public void setSanSchadenrueckkauf(BigDecimal v) { this.sanSchadenrueckkauf = v; }
    public BigDecimal getSanErsparnisKhSb() { return sanErsparnisKhSb; }
    public void setSanErsparnisKhSb(BigDecimal v) { this.sanErsparnisKhSb = v; }
    public BigDecimal getSanErsparnisKaskoSb() { return sanErsparnisKaskoSb; }
    public void setSanErsparnisKaskoSb(BigDecimal v) { this.sanErsparnisKaskoSb = v; }
    public BigDecimal getSanKhSb() { return sanKhSb; }
    public void setSanKhSb(BigDecimal v) { this.sanKhSb = v; }
    public BigDecimal getSanVkSb() { return sanVkSb; }
    public void setSanVkSb(BigDecimal v) { this.sanVkSb = v; }
    public BigDecimal getSanTkSb() { return sanTkSb; }
    public void setSanTkSb(BigDecimal v) { this.sanTkSb = v; }
    public boolean isSanGewinnbeteiligung() { return sanGewinnbeteiligung; }
    public void setSanGewinnbeteiligung(boolean v) { this.sanGewinnbeteiligung = v; }
    public BigDecimal getSanErgebnis() { return sanErgebnis; }
    public void setSanErgebnis(BigDecimal v) { this.sanErgebnis = v; }
    public Grund getIbapkGrund() { return ibapkGrund; }
    public void setIbapkGrund(Grund v) { this.ibapkGrund = v; }
    public Grund getIbapkNeinGrund() { return ibapkNeinGrund; }
    public void setIbapkNeinGrund(Grund v) { this.ibapkNeinGrund = v; }
    public String getIbapkBemerkung() { return ibapkBemerkung; }
    public void setIbapkBemerkung(String v) { this.ibapkBemerkung = v; }
    public String getIbapkNeinBemerkung() { return ibapkNeinBemerkung; }
    public void setIbapkNeinBemerkung(String v) { this.ibapkNeinBemerkung = v; }
    public Grund getIbapuGrund() { return ibapuGrund; }
    public void setIbapuGrund(Grund v) { this.ibapuGrund = v; }
    public Grund getIbapuNeinGrund() { return ibapuNeinGrund; }
    public void setIbapuNeinGrund(Grund v) { this.ibapuNeinGrund = v; }
    public String getIbapuBemerkung() { return ibapuBemerkung; }
    public void setIbapuBemerkung(String v) { this.ibapuBemerkung = v; }
    public String getIbapuNeinBemerkung() { return ibapuNeinBemerkung; }
    public void setIbapuNeinBemerkung(String v) { this.ibapuNeinBemerkung = v; }
    public BigDecimal getIbapuZuschlag() { return ibapuZuschlag; }
    public void setIbapuZuschlag(BigDecimal v) { this.ibapuZuschlag = v; }
    public BigDecimal getIbapuMehrbeitrag() { return ibapuMehrbeitrag; }
    public void setIbapuMehrbeitrag(BigDecimal v) { this.ibapuMehrbeitrag = v; }
    public BigDecimal getGesamtergebnis() { return gesamtergebnis; }
    public void setGesamtergebnis(BigDecimal v) { this.gesamtergebnis = v; }
    public BigDecimal getRentaSqMehrjahre() { return rentaSqMehrjahre; }
    public void setRentaSqMehrjahre(BigDecimal v) { this.rentaSqMehrjahre = v; }
    public String getRentaSqMehrjahreJahre() { return rentaSqMehrjahreJahre; }
    public void setRentaSqMehrjahreJahre(String v) { this.rentaSqMehrjahreJahre = v; }
    public BigDecimal getRentaAufwandMehrjahre() { return rentaAufwandMehrjahre; }
    public void setRentaAufwandMehrjahre(BigDecimal v) { this.rentaAufwandMehrjahre = v; }
    public BigDecimal getRentaVbMehrjahre() { return rentaVbMehrjahre; }
    public void setRentaVbMehrjahre(BigDecimal v) { this.rentaVbMehrjahre = v; }
    public BigDecimal getRentaSqEinjahr() { return rentaSqEinjahr; }
    public void setRentaSqEinjahr(BigDecimal v) { this.rentaSqEinjahr = v; }
    public BigDecimal getRentaAufwandEinjahr() { return rentaAufwandEinjahr; }
    public void setRentaAufwandEinjahr(BigDecimal v) { this.rentaAufwandEinjahr = v; }
    public BigDecimal getRentaVbEinjahr() { return rentaVbEinjahr; }
    public void setRentaVbEinjahr(BigDecimal v) { this.rentaVbEinjahr = v; }
    public BigDecimal getRentaJbbEinjahr() { return rentaJbbEinjahr; }
    public void setRentaJbbEinjahr(BigDecimal v) { this.rentaJbbEinjahr = v; }
    public Integer getRentaBezugsjahr() { return rentaBezugsjahr; }
    public void setRentaBezugsjahr(Integer v) { this.rentaBezugsjahr = v; }
    public BigDecimal getRentaErwartungProzent() { return rentaErwartungProzent; }
    public void setRentaErwartungProzent(BigDecimal v) { this.rentaErwartungProzent = v; }
    public BigDecimal getRentaErwartungEuro() { return rentaErwartungEuro; }
    public void setRentaErwartungEuro(BigDecimal v) { this.rentaErwartungEuro = v; }
    public BigDecimal getRentaErgebnisStorno() { return rentaErgebnisStorno; }
    public void setRentaErgebnisStorno(BigDecimal v) { this.rentaErgebnisStorno = v; }
    public LocalDate getRueckmeldeDatum() { return rueckmeldeDatum; }
    public void setRueckmeldeDatum(LocalDate v) { this.rueckmeldeDatum = v; }
    public LocalDate getErinnerungDatum() { return erinnerungDatum; }
    public void setErinnerungDatum(LocalDate v) { this.erinnerungDatum = v; }
    public Signatur getSignatur() { return signatur; }
    public void setSignatur(Signatur v) { this.signatur = v; }
    public Rueckmeldung getRueckmeldung() { return rueckmeldung; }
    public void setRueckmeldung(Rueckmeldung v) { this.rueckmeldung = v; }
    public Integer getRueckmeldungVariante() { return rueckmeldungVariante; }
    public void setRueckmeldungVariante(Integer v) { this.rueckmeldungVariante = v; }
    public String getRueckmeldungText() { return rueckmeldungText; }
    public void setRueckmeldungText(String v) { this.rueckmeldungText = v; }
    public LocalDateTime getRueckmeldungAm() { return rueckmeldungAm; }
    public void setRueckmeldungAm(LocalDateTime v) { this.rueckmeldungAm = v; }
    public Quelle getRueckmeldungQuelle() { return rueckmeldungQuelle; }
    public void setRueckmeldungQuelle(Quelle v) { this.rueckmeldungQuelle = v; }
    public boolean isRueckmeldungUebernommen() { return rueckmeldungUebernommen; }
    public void setRueckmeldungUebernommen(boolean v) { this.rueckmeldungUebernommen = v; }
    public String getRueckmeldeToken() { return rueckmeldeToken; }
    public void setRueckmeldeToken(String v) { this.rueckmeldeToken = v; }
    public LocalDateTime getWeitergabeVertriebAm() { return weitergabeVertriebAm; }
    public void setWeitergabeVertriebAm(LocalDateTime v) { this.weitergabeVertriebAm = v; }
    public LocalDateTime getErledigtAm() { return erledigtAm; }
    public void setErledigtAm(LocalDateTime v) { this.erledigtAm = v; }
    public LocalDateTime getErneuteWeitergabeBot() { return erneuteWeitergabeBot; }
    public void setErneuteWeitergabeBot(LocalDateTime v) { this.erneuteWeitergabeBot = v; }
    public long getVersion() { return version; }
    public LocalDateTime getAngelegtAm() { return angelegtAm; }
    public void setAngelegtAm(LocalDateTime v) { this.angelegtAm = v; }
    public String getAngelegtVon() { return angelegtVon; }
    public void setAngelegtVon(String v) { this.angelegtVon = v; }
    public LocalDateTime getGeaendertAm() { return geaendertAm; }
    public void setGeaendertAm(LocalDateTime v) { this.geaendertAm = v; }
    public String getGeaendertVon() { return geaendertVon; }
    public void setGeaendertVon(String v) { this.geaendertVon = v; }
}

package de.flotte.app.dokumente;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Erzeugtes Dokument (revisionssicher abgelegt statt als Datei auf dem Laufwerk, ANG-04). */
@Entity
@Table(name = "dokument")
public class Dokument {

    public static final String ANGEBOT_PDF = "ANGEBOT_PDF";
    public static final String BEITRAGSBLATT_PDF = "BEITRAGSBLATT_PDF";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "anfrage_id")
    private Long anfrageId;
    private String art;
    private String dateiname;
    @Column(name = "mime_typ")
    private String mimeTyp;
    private byte[] inhalt;
    private int groesse;
    private String sha256;
    private String angebote;
    @Column(name = "erzeugt_am")
    private LocalDateTime erzeugtAm;
    @Column(name = "erzeugt_von")
    private String erzeugtVon;

    protected Dokument() {
    }

    public Dokument(Long anfrageId, String art, String dateiname, String mimeTyp, byte[] inhalt, String sha256,
                    String angebote, String erzeugtVon) {
        this.anfrageId = anfrageId;
        this.art = art;
        this.dateiname = dateiname;
        this.mimeTyp = mimeTyp;
        this.inhalt = inhalt;
        this.groesse = inhalt.length;
        this.sha256 = sha256;
        this.angebote = angebote;
        this.erzeugtVon = erzeugtVon;
        this.erzeugtAm = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getAnfrageId() { return anfrageId; }
    public String getArt() { return art; }
    public String getDateiname() { return dateiname; }
    public String getMimeTyp() { return mimeTyp; }
    public byte[] getInhalt() { return inhalt; }
    public int getGroesse() { return groesse; }
    public String getSha256() { return sha256; }
    public String getAngebote() { return angebote; }
    public LocalDateTime getErzeugtAm() { return erzeugtAm; }
    public String getErzeugtVon() { return erzeugtVon; }
}

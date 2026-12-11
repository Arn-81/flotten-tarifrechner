package de.flotte.app.sanierung;

import java.time.LocalDate;
import java.time.LocalDateTime;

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

/**
 * Aktionsrunde eines Jahres (bisher AdminJahr plus jahresspezifischer Code wie Mail2026, ErmittleHauptfaelligkeit2026,
 * Beitragsbasis 2023). Was sich je Jahr aendert, steht hier statt im Code (W-03).
 */
@Entity
@Table(name = "aktionsrunde")
public class Aktionsrunde {

    /** Basis fuer den Sanierungs-Mehrbeitrag (SAN-03). */
    public enum Beitragsbasis { JBB, VERDIENTER_BEITRAG }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private int jahr;
    private String bezeichnung;
    @Enumerated(EnumType.STRING)
    private Beitragsbasis beitragsbasis = Beitragsbasis.JBB;
    @Column(name = "hf_stichmonat")
    private int hfStichmonat = 10;
    @Column(name = "rueckmeldefrist_tage")
    private int rueckmeldefristTage = 28;
    @Column(name = "erinnerungsfrist_tage")
    private int erinnerungsfristTage = 14;
    @Column(name = "rueckmelde_adresse")
    private String rueckmeldeAdresse;
    private String absender;
    @Version
    private long version;
    @Column(name = "angelegt_am")
    private LocalDateTime angelegtAm;
    @Column(name = "geaendert_am")
    private LocalDateTime geaendertAm;

    protected Aktionsrunde() {
    }

    public Aktionsrunde(int jahr) {
        this.jahr = jahr;
        this.bezeichnung = "Flottenaktion " + jahr;
    }

    @PrePersist
    void vorAnlage() {
        angelegtAm = LocalDateTime.now();
        geaendertAm = angelegtAm;
    }

    @PreUpdate
    void vorAenderung() {
        geaendertAm = LocalDateTime.now();
    }

    /**
     * Naechste Hauptfaelligkeit als Datum aus „TT.MM“ (MAIL-02, bisher ErmittleHauptfaelligkeit2026): Monat ab dem
     * Stichmonat → Jahr der Runde, sonst Folgejahr.
     */
    public LocalDate hauptfaelligkeit(String ttmm) {
        if (ttmm == null || ttmm.isBlank()) {
            return null;
        }
        String[] t = ttmm.trim().split("\\.");
        if (t.length < 2) {
            return null;
        }
        try {
            int tag = Integer.parseInt(t[0].trim());
            int monat = Integer.parseInt(t[1].trim());
            return LocalDate.of(monat >= hfStichmonat ? jahr : jahr + 1, monat, tag);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public Long getId() { return id; }
    public int getJahr() { return jahr; }
    public String getBezeichnung() { return bezeichnung; }
    public void setBezeichnung(String b) { this.bezeichnung = b; }
    public Beitragsbasis getBeitragsbasis() { return beitragsbasis; }
    public void setBeitragsbasis(Beitragsbasis b) { this.beitragsbasis = b; }
    public int getHfStichmonat() { return hfStichmonat; }
    public void setHfStichmonat(int m) { this.hfStichmonat = m; }
    public int getRueckmeldefristTage() { return rueckmeldefristTage; }
    public void setRueckmeldefristTage(int t) { this.rueckmeldefristTage = t; }
    public int getErinnerungsfristTage() { return erinnerungsfristTage; }
    public void setErinnerungsfristTage(int t) { this.erinnerungsfristTage = t; }
    public String getRueckmeldeAdresse() { return rueckmeldeAdresse; }
    public void setRueckmeldeAdresse(String a) { this.rueckmeldeAdresse = a; }
    public String getAbsender() { return absender; }
    public void setAbsender(String a) { this.absender = a; }
    public long getVersion() { return version; }
}

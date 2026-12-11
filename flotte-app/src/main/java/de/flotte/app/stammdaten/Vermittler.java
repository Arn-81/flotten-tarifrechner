package de.flotte.app.stammdaten;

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

/** Vermittler (Agentur oder Makler). Ein Stammdatenobjekt statt tbl_Vermittler + Vertreterstammdaten + VertreterMailZusatz. */
@Entity
@Table(name = "vermittler")
public class Vermittler {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "vermittler_nr")
    private String vermittlerNr;
    private String name;
    @Enumerated(EnumType.STRING)
    private Vertriebsweg vertriebsweg;
    private String organisationseinheit;
    private String servicebereich;
    private String inkassoart;
    private String maklersammelnummer;
    private String betreuer;
    private String anrede;
    private String email;
    @Column(name = "email_cc")
    private String emailCc;
    @Column(name = "gueltig_von")
    private LocalDate gueltigVon;
    @Column(name = "gueltig_bis")
    private LocalDate gueltigBis;
    private boolean aktiv = true;
    /** Vertriebsweg im Wortlaut der Vermittlerstammdaten (z. B. „Makler“, „WV Stamm-Orga“); geht so an Bot Sandra. */
    @Column(name = "vertriebsweg_bestand")
    private String vertriebswegBestand;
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
    public String getVermittlerNr() { return vermittlerNr; }
    public void setVermittlerNr(String v) { this.vermittlerNr = v; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Vertriebsweg getVertriebsweg() { return vertriebsweg; }
    public void setVertriebsweg(Vertriebsweg v) { this.vertriebsweg = v; }
    public String getOrganisationseinheit() { return organisationseinheit; }
    public void setOrganisationseinheit(String o) { this.organisationseinheit = o; }
    public String getServicebereich() { return servicebereich; }
    public void setServicebereich(String s) { this.servicebereich = s; }
    public String getInkassoart() { return inkassoart; }
    public void setInkassoart(String i) { this.inkassoart = i; }
    public String getMaklersammelnummer() { return maklersammelnummer; }
    public void setMaklersammelnummer(String m) { this.maklersammelnummer = m; }
    public String getBetreuer() { return betreuer; }
    public void setBetreuer(String b) { this.betreuer = b; }
    public String getAnrede() { return anrede; }
    public void setAnrede(String a) { this.anrede = a; }
    public String getEmail() { return email; }
    public void setEmail(String e) { this.email = e; }
    public String getEmailCc() { return emailCc; }
    public void setEmailCc(String e) { this.emailCc = e; }
    public LocalDate getGueltigVon() { return gueltigVon; }
    public void setGueltigVon(LocalDate d) { this.gueltigVon = d; }
    public LocalDate getGueltigBis() { return gueltigBis; }
    public void setGueltigBis(LocalDate d) { this.gueltigBis = d; }
    public boolean isAktiv() { return aktiv; }
    public void setAktiv(boolean a) { this.aktiv = a; }
    public String getVertriebswegBestand() { return vertriebswegBestand; }
    public void setVertriebswegBestand(String v) { this.vertriebswegBestand = v; }
    public long getVersion() { return version; }
}

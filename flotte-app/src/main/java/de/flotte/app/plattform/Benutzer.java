package de.flotte.app.plattform;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** Benutzer der Anwendung. Ersetzt tbl_Person (AnbahnungsDB) und Benutzer (BAP-DB) sowie die User-ID-Listen des Rechners. */
@Entity
@Table(name = "benutzer")
public class Benutzer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String kennung;
    private String name;
    private String email;
    private String telefon;
    @Column(name = "passwort_hash")
    private String passwortHash;
    private String tarifrolle;
    private String organisationseinheit;
    private boolean aktiv = true;
    /** Agentur-Benutzer: zugeordneter Vermittler (nur Dashboard der eigenen Agentur). */
    @Column(name = "vermittler_id")
    private Long vermittlerId;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "benutzer_rolle", joinColumns = @JoinColumn(name = "benutzer_id"))
    @Column(name = "rolle")
    @Enumerated(EnumType.STRING)
    private Set<AppRolle> rollen = EnumSet.noneOf(AppRolle.class);

    @Version
    private long version;
    @Column(name = "angelegt_am")
    private LocalDateTime angelegtAm;
    @Column(name = "geaendert_am")
    private LocalDateTime geaendertAm;

    protected Benutzer() {
    }

    public Benutzer(String kennung, String name, String tarifrolle) {
        this.kennung = kennung;
        this.name = name;
        this.tarifrolle = tarifrolle;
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

    public Long getId() { return id; }
    public String getKennung() { return kennung; }
    public void setKennung(String kennung) { this.kennung = kennung; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getTelefon() { return telefon; }
    public void setTelefon(String telefon) { this.telefon = telefon; }
    public String getPasswortHash() { return passwortHash; }
    public void setPasswortHash(String passwortHash) { this.passwortHash = passwortHash; }
    public String getTarifrolle() { return tarifrolle; }
    public void setTarifrolle(String tarifrolle) { this.tarifrolle = tarifrolle; }
    public String getOrganisationseinheit() { return organisationseinheit; }
    public void setOrganisationseinheit(String o) { this.organisationseinheit = o; }
    public boolean isAktiv() { return aktiv; }
    public Long getVermittlerId() { return vermittlerId; }
    public void setVermittlerId(Long vermittlerId) { this.vermittlerId = vermittlerId; }
    public void setAktiv(boolean aktiv) { this.aktiv = aktiv; }
    public Set<AppRolle> getRollen() { return rollen; }
    public void setRollen(Set<AppRolle> rollen) {
        this.rollen = rollen.isEmpty() ? EnumSet.noneOf(AppRolle.class) : EnumSet.copyOf(rollen);
    }
    public long getVersion() { return version; }
}

package de.flotte.app.plattform;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Eintrag im einheitlichen Audit-Log (Feld, alt, neu, Quelle, Benutzer, Zeit). */
@Entity
@Table(name = "audit_eintrag")
public class AuditEintrag {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "objekt_typ")
    private String objektTyp;
    @Column(name = "objekt_id")
    private Long objektId;
    private String aktion;
    private String feld;
    private String alt;
    private String neu;
    private String quelle;
    private String benutzer;
    private LocalDateTime zeitpunkt;

    protected AuditEintrag() {
    }

    public AuditEintrag(String objektTyp, Long objektId, String aktion, String feld, String alt, String neu,
                        String quelle, String benutzer) {
        this.objektTyp = objektTyp;
        this.objektId = objektId;
        this.aktion = aktion;
        this.feld = feld;
        this.alt = kuerzen(alt);
        this.neu = kuerzen(neu);
        this.quelle = quelle;
        this.benutzer = benutzer;
        this.zeitpunkt = LocalDateTime.now();
    }

    private static String kuerzen(String s) {
        return s == null || s.length() <= 4000 ? s : s.substring(0, 3997) + "...";
    }

    public Long getId() { return id; }
    public String getObjektTyp() { return objektTyp; }
    public Long getObjektId() { return objektId; }
    public String getAktion() { return aktion; }
    public String getFeld() { return feld; }
    public String getAlt() { return alt; }
    public String getNeu() { return neu; }
    public String getQuelle() { return quelle; }
    public String getBenutzer() { return benutzer; }
    public LocalDateTime getZeitpunkt() { return zeitpunkt; }
}

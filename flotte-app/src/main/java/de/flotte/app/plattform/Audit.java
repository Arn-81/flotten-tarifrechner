package de.flotte.app.plattform;

import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Service;

/** Schreibt Audit-Eintraege; Feldaenderungen nur, wenn sich der Wert tatsaechlich aendert (ANB-13). */
@Service
public class Audit {

    public static final String QUELLE_UI = "UI";

    private final AuditRepository repo;
    private final AktuellerBenutzer aktuell;

    public Audit(AuditRepository repo, AktuellerBenutzer aktuell) {
        this.repo = repo;
        this.aktuell = aktuell;
    }

    public void ereignis(String objektTyp, Long id, String aktion, String text) {
        repo.save(new AuditEintrag(objektTyp, id, aktion, null, null, text, QUELLE_UI, aktuell.kennung()));
    }

    /** Vergleicht zwei Feldabbilder und protokolliert jede Abweichung. */
    public void aenderungen(String objektTyp, Long id, Map<String, Object> vorher, Map<String, Object> nachher) {
        for (Map.Entry<String, Object> e : nachher.entrySet()) {
            Object alt = vorher.get(e.getKey());
            if (!Objects.equals(text(alt), text(e.getValue()))) {
                repo.save(new AuditEintrag(objektTyp, id, "GEAENDERT", e.getKey(), text(alt), text(e.getValue()),
                        QUELLE_UI, aktuell.kennung()));
            }
        }
    }

    private static String text(Object o) {
        if (o == null) {
            return null;
        }
        if (o instanceof java.math.BigDecimal b) {
            return b.stripTrailingZeros().toPlainString();
        }
        String s = o.toString();
        return s.isEmpty() ? null : s;
    }
}

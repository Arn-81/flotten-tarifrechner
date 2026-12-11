package de.flotte.app.sanierung;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import de.flotte.app.plattform.Fehler;

/**
 * Fristen der Vermittler-Rueckmeldung und die Regel nach Fristablauf (Annahme A-SAN-01, siehe docs/sanierung.md).
 *
 * <p>Im Altsystem gab es keinen automatischen Ablauf: Die Sachbearbeitung hat nach Fristablauf Massnahmen ausgewaehlt
 * und die Massenkuendigung bzw. das Erledigen von Hand ausgeloest. Das bleibt so – die Anwendung zeigt aber, wo eine
 * Frist abgelaufen ist, schlaegt die Folge vor und fuehrt sie nach Bestaetigung fuer alle gewaehlten Faelle aus.
 *
 * <ul>
 *   <li>Aktion mit Zustimmung (1, 2, 3): Frist abgelaufen ohne Antwort → zuerst Erinnerung; ist auch die
 *       Erinnerungsfrist abgelaufen → Kuendigung „durch Württembergische – keine Rückmeldung“ und erledigt.</li>
 *   <li>Aktion ohne Zustimmung (4 BAP, 5 iBAP-Ankuendigung): Frist aus der Erstinformation abgelaufen ohne Einwand
 *       → Umsetzung mit den hinterlegten Werten und erledigt.</li>
 *   <li>Liegt eine Antwort vor, die noch nicht uebernommen ist, wird stattdessen „Rückmeldung übernehmen“ angezeigt.</li>
 * </ul>
 */
@Service
public class Fristen {

    public enum Lage {
        WARTET("Frist läuft"),
        RUECKMELDUNG_UEBERNEHMEN("Antwort liegt vor – bitte übernehmen"),
        ERINNERUNG_FAELLIG("Frist abgelaufen – Erinnerung schicken"),
        FOLGE_FAELLIG("Frist abgelaufen – Folge ausführen");

        private final String bezeichnung;

        Lage(String bezeichnung) {
            this.bezeichnung = bezeichnung;
        }

        public String bezeichnung() {
            return bezeichnung;
        }
    }

    public record Fall(Massnahme massnahme, Lage lage, LocalDate frist, String folge, String hinweis) {
    }

    public record Ausfuehrung(Long massnahmeId, String rahmenpolice, boolean ok, String meldung) {
    }

    private final MassnahmeRepository massnahmen;
    private final MassnahmeMailRepository mails;
    private final MassnahmeDienst dienst;
    private final TransactionTemplate tx;

    public Fristen(MassnahmeRepository massnahmen, MassnahmeMailRepository mails, MassnahmeDienst dienst,
                   TransactionTemplate tx) {
        this.massnahmen = massnahmen;
        this.mails = mails;
        this.dienst = dienst;
        this.tx = tx;
    }

    /** Alle Massnahmen, die beim Vermittler liegen, mit ihrer Fristlage. */
    public List<Fall> uebersicht(int jahr, LocalDate heute) {
        List<Massnahme> offen = massnahmen.findByJahrOrderByIdAsc(jahr).stream()
                .filter(m -> m.getStatus() == MassnahmeStatus.WEITERGABE_VERTRIEB).toList();
        Map<Long, List<MassnahmeMail>> versand = mails.findByMassnahmeIdIn(offen.stream().map(Massnahme::getId).toList())
                .stream().collect(Collectors.groupingBy(MassnahmeMail::getMassnahmeId));
        return offen.stream().map(m -> fall(m, versand.getOrDefault(m.getId(), List.of()), heute))
                .sorted(Comparator.comparing((Fall f) -> -f.lage().ordinal())
                        .thenComparing(f -> f.frist() == null ? LocalDate.MAX : f.frist()))
                .toList();
    }

    static Fall fall(Massnahme m, List<MassnahmeMail> versand, LocalDate heute) {
        String folge = folgeText(m);
        if (m.getRueckmeldung() != null && m.getRueckmeldung().entscheidend() && !m.isRueckmeldungUebernommen()) {
            return new Fall(m, Lage.RUECKMELDUNG_UEBERNEHMEN, m.getRueckmeldeDatum(),
                    "Antwort: " + m.getRueckmeldung().bezeichnung(), null);
        }
        boolean erinnert = versand.stream().anyMatch(x -> x.getArt() == MassnahmeMail.Art.ERINNERUNG);
        LocalDate frist = erinnert && m.getErinnerungDatum() != null ? m.getErinnerungDatum() : m.getRueckmeldeDatum();
        String hinweis = m.getRueckmeldung() == Rueckmeldung.RUECKFRAGE
                ? "Der Vermittler hat eine Rückfrage gestellt." : null;
        if (frist == null || !frist.isBefore(heute)) {
            return new Fall(m, Lage.WARTET, frist, folge, hinweis);
        }
        if (m.getAktionstyp().zustimmungNoetig() && !erinnert) {
            return new Fall(m, Lage.ERINNERUNG_FAELLIG, frist, "Erinnerung an den Vermittler", hinweis);
        }
        if (m.getAktionstyp() == Aktionstyp.SANIERUNG_MIT_IBAP && !erinnert) {
            hinweis = "Die Aktionsmail kündigt keine Kündigung an.";
        }
        return new Fall(m, Lage.FOLGE_FAELLIG, frist, folge, hinweis);
    }

    static String folgeText(Massnahme m) {
        return switch (m.getAktionstyp().folge()) {
            case KUENDIGUNG -> "Kündigung (keine Rückmeldung) und erledigt";
            case UMSETZUNG -> "Umsetzung wie angekündigt und erledigt";
            case KEINE -> "keine";
        };
    }

    /**
     * Fuehrt die Folge fuer die gewaehlten Massnahmen aus. Jede Massnahme in eigener Transaktion; was nicht geht (z. B.
     * Pflichtfelder fehlen), wird gemeldet und bleibt unveraendert.
     */
    public List<Ausfuehrung> folgeAusfuehren(int jahr, List<Long> ids, LocalDate heute) {
        if (ids == null || ids.isEmpty()) {
            throw new Fehler.Unzulaessig("Bitte mindestens eine Maßnahme auswählen.");
        }
        List<Ausfuehrung> r = new ArrayList<>();
        for (Long id : ids) {
            try {
                r.add(tx.execute(s -> einzeln(id, heute)));
            } catch (Fehler.Unzulaessig e) {
                Massnahme m = massnahmen.findById(id).orElse(null);
                String meldung = e.getMessage() + (e.meldungen().isEmpty() ? "" : " " + String.join("; ", e.meldungen()));
                r.add(new Ausfuehrung(id, m == null ? "?" : m.getRahmenvertrag().getRahmenpolice(), false, meldung));
            }
        }
        return r;
    }

    private Ausfuehrung einzeln(Long id, LocalDate heute) {
        Massnahme m = dienst.laden(id);
        Fall f = fall(m, mails.findByMassnahmeIdOrderByIdAsc(id), heute);
        if (f.lage() != Lage.FOLGE_FAELLIG) {
            throw new Fehler.Unzulaessig("Nicht fällig: " + f.lage().bezeichnung() + ".");
        }
        switch (m.getAktionstyp().folge()) {
            case KUENDIGUNG -> {
                dienst.kuendigungSetzen(m, MassnahmeDienst.Kuendigungsart.KEINE_RUECKMELDUNG);
                m.setKuendigung(true);
                dienst.erledigen(m, "FRISTREGEL", "Frist abgelaufen ohne Rückmeldung: Kündigung");
            }
            case UMSETZUNG -> dienst.erledigen(m, "FRISTREGEL", "Frist abgelaufen ohne Einwand: Umsetzung");
            case KEINE -> throw new Fehler.Unzulaessig("Für diese Aktion ist keine Folge vorgesehen.");
        }
        massnahmen.save(m);
        return new Ausfuehrung(id, m.getRahmenvertrag().getRahmenpolice(), true, f.folge());
    }
}

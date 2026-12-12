package de.flotte.app.angebot;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import de.flotte.app.angebot.AnfrageController.AnfrageZeile;
import de.flotte.app.angebot.AnfrageStatus.Phase;
import de.flotte.app.plattform.AktuellerBenutzer;

/**
 * Arbeitsliste der Anfragen, fachlich gegliedert und seitenweise (nur Darstellung, Status und Daten bleiben
 * unveraendert):
 * <ul>
 *   <li>{@code ARBEIT}: wir sind am Zug (Phasen Eingang und Daten klaeren),</li>
 *   <li>{@code WARTEN}: Angebot abgegeben, Rueckmeldung offen, nach Wartezeit gestaffelt,</li>
 *   <li>{@code ABGESCHLOSSEN}: Ergebnis, nach Eingangsjahr,</li>
 *   <li>{@code ALLE}: Sonderfall ohne Gliederung, ebenfalls seitenweise.</li>
 * </ul>
 */
@RestController
@RequestMapping("/api")
public class AnfrageUebersicht {

    /** Ab so vielen Tagen ohne Rueckmeldung auf ein abgegebenes Angebot: nachfassen. */
    static final int NACHFASSEN_TAGE = 42;
    /** Ab so vielen Tagen ohne Rueckmeldung zaehlt ein abgegebenes Angebot zum Altbestand. */
    static final int ALTBESTAND_TAGE = 365;
    static final int MAX_GROESSE = 200;

    public enum Bereich { ARBEIT, WARTEN, ABGESCHLOSSEN, ALLE }

    public record JahrAnzahl(int jahr, long anzahl) {
    }

    public record Seite(List<AnfrageZeile> zeilen, long gesamt, int seite, int groesse,
                        Map<String, Long> bereiche, Map<String, Long> unter, List<JahrAnzahl> jahre,
                        int nachfassenTage, int altbestandTage) {
    }

    private final AnfrageRepository anfrageRepo;
    private final StatusEintragRepository historie;
    private final AktuellerBenutzer aktuell;

    public AnfrageUebersicht(AnfrageRepository anfrageRepo, StatusEintragRepository historie,
                             AktuellerBenutzer aktuell) {
        this.anfrageRepo = anfrageRepo;
        this.historie = historie;
        this.aktuell = aktuell;
    }

    /** Eine Anfrage mit dem Zeitpunkt, seit dem sie im aktuellen Status ist. */
    private record Eintrag(Anfrage a, LocalDateTime statusSeit, LocalDate seitTag) {
    }

    @GetMapping("/anfragen/uebersicht")
    public Seite uebersicht(@RequestParam(defaultValue = "ARBEIT") Bereich bereich,
                            @RequestParam(required = false) String unter,
                            @RequestParam(required = false) Integer jahr,
                            @RequestParam(defaultValue = "false") boolean nurMeine,
                            @RequestParam(required = false) String suche,
                            @RequestParam(required = false) String sortierung,
                            @RequestParam(defaultValue = "true") boolean aufsteigend,
                            @RequestParam(defaultValue = "0") int seite,
                            @RequestParam(defaultValue = "50") int groesse) {
        LocalDate heute = LocalDate.now();
        Map<Long, LocalDateTime> seit = new HashMap<>();
        for (Object[] z : historie.letzteWechsel()) {
            seit.put((Long) z[0], (LocalDateTime) z[1]);
        }
        String s = suche == null ? "" : suche.trim().toLowerCase();
        String ich = aktuell.kennung();

        // Grundmenge: Suche und „Nur meine“ gelten fuer alle Bereiche, damit die Zaehler zur Liste passen
        List<Eintrag> basis = new ArrayList<>();
        for (Anfrage a : anfrageRepo.findAllByOrderByEingangsdatumDescIdDesc()) {
            if (!passtSuche(a, s)) {
                continue;
            }
            if (nurMeine && (a.getZustaendig() == null || !a.getZustaendig().getKennung().equalsIgnoreCase(ich))) {
                continue;
            }
            LocalDateTime st = seit.get(a.getId());
            LocalDate tag = st != null ? st.toLocalDate()
                    : a.getGeaendertAm() != null ? a.getGeaendertAm().toLocalDate() : a.getEingangsdatum();
            basis.add(new Eintrag(a, st, tag));
        }

        Map<String, Long> bereiche = new LinkedHashMap<>();
        for (Bereich b : Bereich.values()) {
            bereiche.put(b.name(), basis.stream().filter(e -> imBereich(e.a(), b)).count());
        }
        List<Eintrag> imBereich = basis.stream().filter(e -> imBereich(e.a(), bereich)).toList();

        // Jahre (nach Eingangsdatum) nur fuer Abgeschlossen und Alle
        List<JahrAnzahl> jahre = new ArrayList<>();
        List<Eintrag> imJahr = imBereich;
        if (bereich == Bereich.ABGESCHLOSSEN || bereich == Bereich.ALLE) {
            TreeMap<Integer, Long> jz = new TreeMap<>(Comparator.reverseOrder());
            for (Eintrag e : imBereich) {
                if (e.a().getEingangsdatum() != null) {
                    jz.merge(e.a().getEingangsdatum().getYear(), 1L, Long::sum);
                }
            }
            jz.forEach((j, n) -> jahre.add(new JahrAnzahl(j, n)));
            if (jahr != null) {
                imJahr = imBereich.stream().filter(e -> e.a().getEingangsdatum() != null
                        && e.a().getEingangsdatum().getYear() == jahr).toList();
            }
        }

        Map<String, Long> unterZaehler = new LinkedHashMap<>();
        for (String u : unterbereiche(bereich)) {
            unterZaehler.put(u, imJahr.stream().filter(e -> imUnter(e, bereich, u, heute)).count());
        }
        List<Eintrag> treffer = unter == null || unter.isBlank() ? imJahr
                : imJahr.stream().filter(e -> imUnter(e, bereich, unter, heute)).toList();

        List<Eintrag> sortiert = new ArrayList<>(treffer);
        sortiert.sort(sortierung == null || sortierung.isBlank()
                ? standardSortierung(bereich, unter, heute)
                : spaltenSortierung(sortierung, aufsteigend));

        int g = Math.max(1, Math.min(groesse, MAX_GROESSE));
        int seiten = Math.max(1, (sortiert.size() + g - 1) / g);
        int p = Math.max(0, Math.min(seite, seiten - 1));
        List<AnfrageZeile> zeilen = sortiert.subList(Math.min(p * g, sortiert.size()),
                        Math.min((p + 1) * g, sortiert.size())).stream()
                .map(e -> AnfrageZeile.von(e.a(), e.statusSeit())).toList();
        return new Seite(zeilen, sortiert.size(), p, g, bereiche, unterZaehler, jahre, NACHFASSEN_TAGE,
                ALTBESTAND_TAGE);
    }

    private static boolean passtSuche(Anfrage a, String s) {
        return s.isEmpty() || a.getRahmenpolice().contains(s)
                || a.getFlottenname().toLowerCase().contains(s)
                || (a.getVermittler() != null && (a.getVermittler().getVermittlerNr().contains(s)
                || a.getVermittler().getName().toLowerCase().contains(s)));
    }

    static boolean imBereich(Anfrage a, Bereich b) {
        Phase ph = a.getStatus().phase();
        return switch (b) {
            case ARBEIT -> ph == Phase.EINGANG || ph == Phase.KLAEREN;
            case WARTEN -> ph == Phase.ABGEGEBEN;
            case ABGESCHLOSSEN -> ph == Phase.ERGEBNIS;
            case ALLE -> true;
        };
    }

    static List<String> unterbereiche(Bereich b) {
        return switch (b) {
            case ARBEIT -> List.of("EINGANG", "KLAEREN");
            case WARTEN -> List.of("OFFEN", "NACHFASSEN", "ALT");
            case ABGESCHLOSSEN -> List.of(AnfrageStatus.ANGENOMMEN.name(), AnfrageStatus.NICHT_ANGENOMMEN.name(),
                    AnfrageStatus.ABGABE_ABGELEHNT.name());
            case ALLE -> List.of();
        };
    }

    private static long tageImStatus(Eintrag e, LocalDate heute) {
        return e.seitTag() == null ? 0 : ChronoUnit.DAYS.between(e.seitTag(), heute);
    }

    private static boolean imUnter(Eintrag e, Bereich b, String u, LocalDate heute) {
        return switch (b) {
            case ARBEIT -> e.a().getStatus().phase().name().equals(u);
            case WARTEN -> {
                long t = tageImStatus(e, heute);
                yield switch (u) {
                    case "OFFEN" -> t < NACHFASSEN_TAGE;
                    case "NACHFASSEN" -> t >= NACHFASSEN_TAGE && t < ALTBESTAND_TAGE;
                    case "ALT" -> t >= ALTBESTAND_TAGE;
                    default -> true;
                };
            }
            case ABGESCHLOSSEN -> e.a().getStatus().name().equals(u);
            case ALLE -> true;
        };
    }

    private static final Comparator<Eintrag> NEUESTE = Comparator
            .comparing((Eintrag e) -> e.a().getEingangsdatum(), Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(e -> e.a().getId(), Comparator.reverseOrder());
    private static final Comparator<Eintrag> AM_LAENGSTEN_IM_STATUS = Comparator
            .comparing(Eintrag::seitTag, Comparator.nullsLast(Comparator.naturalOrder()));

    /**
     * In Arbeit: Versicherungsbeginn in den naechsten 30 Tagen (oder schon vorbei) zuerst, dann am laengsten im
     * Status. Warten: am laengsten wartend zuerst, im Altbestand die juengsten zuerst. Sonst neueste zuerst.
     */
    private static Comparator<Eintrag> standardSortierung(Bereich b, String unter, LocalDate heute) {
        return switch (b) {
            case ARBEIT -> Comparator
                    .comparing((Eintrag e) -> e.a().getVersicherungsbeginn() != null
                            && !e.a().getVersicherungsbeginn().isAfter(heute.plusDays(30)) ? 0 : 1)
                    .thenComparing(e -> e.a().getVersicherungsbeginn() != null
                                    && !e.a().getVersicherungsbeginn().isAfter(heute.plusDays(30))
                                    ? e.a().getVersicherungsbeginn() : LocalDate.MAX)
                    .thenComparing(AM_LAENGSTEN_IM_STATUS).thenComparing(NEUESTE);
            case WARTEN -> "ALT".equals(unter) ? AM_LAENGSTEN_IM_STATUS.reversed().thenComparing(NEUESTE)
                    : AM_LAENGSTEN_IM_STATUS.thenComparing(NEUESTE);
            default -> NEUESTE;
        };
    }

    private static Comparator<Eintrag> spaltenSortierung(String spalte, boolean auf) {
        Comparator<Eintrag> c = switch (spalte) {
            case "id" -> Comparator.comparing(e -> e.a().getId());
            case "eingangsdatum" -> Comparator.comparing(e -> e.a().getEingangsdatum(),
                    Comparator.nullsFirst(Comparator.naturalOrder()));
            case "rahmenpolice" -> Comparator.comparing(e -> e.a().getRahmenpolice());
            case "flottenname" -> Comparator.comparing(e -> e.a().getFlottenname().toLowerCase());
            case "vermittlerName" -> Comparator.comparing(e -> e.a().getVermittler() == null ? ""
                    : e.a().getVermittler().getName().toLowerCase());
            case "status" -> Comparator.comparing(e -> e.a().getStatus().bezeichnung());
            case "versicherungsbeginn" -> Comparator.comparing(e -> e.a().getVersicherungsbeginn(),
                    Comparator.nullsFirst(Comparator.naturalOrder()));
            case "anzahlFlottenrisiken" -> Comparator.comparing(e -> e.a().getAnzahlFlottenrisiken(),
                    Comparator.nullsFirst(Comparator.naturalOrder()));
            case "angebotspreis" -> Comparator.comparing((Eintrag e) -> e.a().getAngebotspreis(),
                    Comparator.nullsFirst(Comparator.<BigDecimal>naturalOrder()));
            case "zustaendig" -> Comparator.comparing(e -> e.a().getZustaendig() == null ? ""
                    : String.valueOf(e.a().getZustaendig().getName()).toLowerCase());
            default -> NEUESTE;
        };
        return (auf ? c : c.reversed()).thenComparing(NEUESTE);
    }
}

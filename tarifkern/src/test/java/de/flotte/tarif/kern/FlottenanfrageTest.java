package de.flotte.tarif.kern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import de.flotte.tarif.kern.api.Berechtigung;
import de.flotte.tarif.kern.api.Bestaetigungen;
import de.flotte.tarif.kern.api.Ergebnis;
import de.flotte.tarif.kern.api.FeldKatalog;
import de.flotte.tarif.kern.api.Flottenanfrage;
import de.flotte.tarif.kern.api.Flottenanfrage.Fahrzeug;
import de.flotte.tarif.kern.api.GesamtFlotte;
import de.flotte.tarif.kern.daten.Tarifdaten;

/** Typisierte Anfrage: gleiche Ergebnisse wie Golden-Master-Fall f01 (Werte aus dem Original-Lauf). */
class FlottenanfrageTest {

    private static final Tarifdaten DATEN = Tarifdaten.ausKlassenpfad("FT2026-V01");
    private static final Tarifkern KERN = new Tarifkern(DATEN);

    static GesamtFlotte f01() {
        return new GesamtFlotte("Testflotte A", "40-1234567-81", LocalDate.of(2026, 12, 7), "TEST01", "Mittel",
                "Handwerk", null, 1067d, "Lastschrift", "100 Mio. €", "ja", 0.05, null, 0d, 0d,
                4.75, 2026d, 20000d, 15000d, null, 6d, 10d, null, 0d, 0d, 0d, 0d, "ja", 0d, null, null, "ja",
                null, null, null,
                "automatisch", null, null, null, null, null, null, null, null, null, null, null, null, null,
                "nein", null, null, null, null, null,
                LocalDate.of(2027, 1, 1), "Testversicherer", "1234-5678-5", "VD Test", null, "Test", "Angebot",
                null, null, "TEST01", null, LocalDate.of(2026, 12, 4), "nein");
    }

    static List<Fahrzeug> fahrzeugeF01() {
        return List.of(
                new Fahrzeug(6d, null, null, "112", null, null, "7656", "AAV", null, null, 0d, 500d, 150d, true, null,
                        null, null),
                new Fahrzeug(3d, null, null, "PKW", null, null, null, null, 90d, null, 500d, 1000d, 150d, null, true,
                        null, null),
                new Fahrzeug(2d, null, null, "251", null, null, null, null, 70d, null, 0d, 500d, 150d, null, null,
                        null, null),
                new Fahrzeug(1d, null, null, "361", null, null, null, null, 200d, null, 0d, null, 500d, null, null,
                        null, null));
    }

    @Test
    void typisierteAnfrageRechnetWieOriginal() {
        Flottenanfrage a = new Flottenanfrage(f01(), fahrzeugeF01(), null, null, null);
        Ergebnis e = KERN.berechne(a, Berechtigung.standard("TEST01"), Bestaetigungen.standard(),
                LocalDate.of(2026, 12, 7));
        assertEquals("FERTIG", e.status(), () -> e.meldungen().toString());
        // ERGEBNIS| 9066| 11509| 96| 20671| 20671 (Original in LibreOffice)
        assertEquals(9066, e.summen().kh(), 0.005);
        assertEquals(11509, e.summen().kasko(), 0.005);
        assertEquals(96, e.summen().schutzbrief(), 0.005);
        assertEquals(20671, e.summen().gesamt(), 0.005);
        assertFalse(e.rahmenpoliceKonform());
        assertNotNull(e.angeboteKopf());
    }

    @Test
    void volumenKontrolleWirdAngezeigt() {
        Flottenanfrage a = new Flottenanfrage(f01(), fahrzeugeF01(), null, null, null);
        Ergebnis e = KERN.berechne(a, Berechtigung.standard("TEST01"), new Bestaetigungen(true, true, false),
                LocalDate.of(2026, 12, 7));
        assertEquals("VOLUMENKONTROLLE", e.status());
        assertEquals(9, e.volumenKontrolle().size());
        assertTrue(e.volumenKontrolle().stream().anyMatch(v -> v.kh() != null && v.kh() > 0));
    }

    @Test
    void katalogDecktAlleFelderAbUndHatTexteAusDemExcel() {
        List<FeldKatalog.Feld> felder = FeldKatalog.felder(DATEN);
        assertEquals(GesamtFlotte.class.getRecordComponents().length, felder.size());
        FeldKatalog.Feld branche = felder.stream().filter(f -> f.name().equals("branche")).findFirst().orElseThrow();
        assertEquals("Branche des VN", branche.bezeichnung());
        assertEquals(List.of("Kurier", "Transport", "Agrar", "Handwerk", "Leasing", "Sonstige"), branche.optionen());
        FeldKatalog.Feld deckung = felder.stream().filter(f -> f.name().equals("khDeckung")).findFirst().orElseThrow();
        assertEquals("100 Mio. €", deckung.vorgabe());
        assertTrue(felder.stream().allMatch(f -> f.bezeichnung() != null && !f.bezeichnung().isBlank()),
                () -> felder.stream().filter(f -> f.bezeichnung() == null).map(FeldKatalog.Feld::name).toList()
                        .toString());
    }
}

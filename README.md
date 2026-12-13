# Flotten-Tarifrechner und Gesamtanwendung „Flotte“

1:1-Nachbau des Excel-Rechners „Rechner Flottentarif 2026 V01“ als eigenständiger, wiederverwendbarer Rechenkern
mit REST-Service und Web-Oberfläche. Grundlage ist die Reengineering-Analyse (Kap. 6.1, TAR-01 bis TAR-19;
Tech-Stack Kap. 11).

## Aufbau

| Modul | Inhalt |
|---|---|
| `tarifkern` | Reine Java-Bibliothek (ohne UI, ohne Spring): Formel-Engine für die Excel-Formeln, wörtlicher Port des VBA-Moduls `Modul1`, Tarifdaten als versionierte Daten, fachliche API (`Tarifkern`, `Flottenanfrage`, `Ergebnis`, `FeldKatalog`) |
| `tarifkern-web` | REST-Schnittstelle des Rechenkerns als Bibliothek (genutzt vom Service und von der Gesamtanwendung) |
| `tarifkern-service` | Eigenständiger Rechner: Spring Boot 4 REST-Service, konfigurierbare Rollen, liefert die Oberfläche aus |
| `flotte-app` | **Gesamtanwendung „Flotte“**: Datenbank, Anmeldung, Rollen, Stammdaten, Anfragen und Angebote mit Alternativen, Angebots-PDF, Mailversand, Modul Sanierung/Beitragsanpassung, Kennzahlen und Dashboards. Siehe [Gesamtanwendung](docs/gesamtanwendung.md), [Sanierung](docs/sanierung.md) und [Reporting](docs/reporting.md) |
| `webui` | React/TypeScript-Oberfläche (Vite) für beide: eigenständiger Rechner oder Gesamtanwendung, je nach Server |
| `tools/tarifdaten` | Extraktion der Tarifdaten aus dem Excel (`extract_tarifdaten.py`) |
| `tools/golden` | Golden-Master-Harness: lässt die Original-Makros in LibreOffice laufen und schreibt Referenzergebnisse |

**Benutzerhandbuch:** [Grundhandbuch und Rollenhandbücher](docs/handbuch/README.md)

Weitere Dokumente: [Architektur](docs/architektur.md) · [Golden-Master-Verfahren](docs/golden-master.md) ·
[Abweichungen zum Original](docs/abweichungen.md) · [Offene Punkte](docs/offene-punkte.md) ·
[Datenmigration aus Access](docs/migration.md)

## Bauen und starten

Voraussetzungen: Java 21, Maven 3.9. Node wird vom Build selbst geladen.

```bash
mvn package                       # baut Kern, Oberfläche und Service, führt alle Tests aus
java -jar tarifkern-service/target/tarifkern-service-0.1.0-SNAPSHOT.jar
# Oberfläche: http://localhost:8080
```

Gesamtanwendung lokal (H2-Datei unter `./daten`, Mails als `.eml`, Demo-Benutzer `uw1` / `flotte123`):

```bash
java -jar flotte-app/target/flotte-app-0.1.0-SNAPSHOT.jar
```

Auf einem Firmenrechner ohne Adminrechte (portables Paket mit eigener Java-Laufzeit, nur `localhost`): siehe
[Betrieb auf dem Firmenrechner](docs/firmenrechner.md).

Mit PostgreSQL und Test-Postfach: `docker compose up -d`, dann zusätzlich `--spring.profiles.active=postgres`.

Nur den Kern bauen und testen: `mvn -pl tarifkern test`.
Oberfläche im Entwicklungsmodus: `cd webui && npm install && npm run dev` (leitet `/api` an Port 8080 weiter).

## REST-API

| Methode | Pfad | Zweck |
|---|---|---|
| GET | `/api/tarifversionen` | geladene Tarifversionen |
| GET | `/api/tarifversionen/{id}/katalog` | Eingabefelder mit Beschriftungen, Hinweisen und Auswahllisten aus dem Excel |
| GET | `/api/rollen` | konfigurierte Rollen |
| POST | `/api/tarifversionen/{id}/berechnungen` | Berechnung: `{anfrage, rolle, benutzerId, bestaetigungen, stichtag}` → `Ergebnis` |

Rückfragen des Originals (Plausibilität, Rahmenpolice, Volumen-Kontrolle) werden über `bestaetigungen` beantwortet.
Ist eine Rückfrage nicht bestätigt, endet die Berechnung mit dem passenden Status (z. B. `VOLUMENKONTROLLE`), und
die Oberfläche fragt nach.

## Als Bibliothek einbinden

```java
Tarifkern kern = new Tarifkern(Tarifdaten.ausKlassenpfad("FT2026-V01"));
Ergebnis e = kern.berechne(anfrage, Berechtigung.standard("USER01"), Bestaetigungen.standard(), LocalDate.now());
```

`Tarifkern` ist threadsicher; jede Berechnung arbeitet auf einer eigenen Kopie der Tarifdaten.

## Rollen

Rollen und ihre Rechte stehen in `tarifkern-service/src/main/resources/application.yml` (`tarifrechner.rollen`).
Sie ersetzen die Benutzer-ID-Listen und das Kennwort des Excel-Rechners (TAR-19). Bis zur Anbindung an den
Identitätsdienst wählt die Oberfläche die Rolle selbst; das ist nur für Test und Abnahme gedacht.

## Tests

* `GoldenMasterTest`: 15 anonymisierte Fälle, Ergebnis des Original-Excel (Makros in LibreOffice) gegen den Java-Kern:
  Beiträge je Fahrzeug, Summen, Credibility, Selbstbehalte, Angebotstabelle, Stempel, Rahmenpolice-Prüfung,
  Prüffarben jeder Zelle, Meldungstexte und Status. Toleranz 0,5 Cent bzw. 1e-9 bei Faktoren.
* `FlottenanfrageTest`: typisierte API und Feldkatalog.
* `TarifControllerTest`: REST-Service Ende-zu-Ende.
* `AngebotsstreckeTest`: Gesamtanwendung Ende-zu-Ende: Anmeldung, Rollen, Anfrage mit Regeln, Haupt- und
  Alternativangebot über den Kern, PDFs, Mail an ein Test-Postfach (GreenMail), Status, Sperren, Audit.
* `SanierungTest`: Modul Sanierung Ende-zu-Ende: Rechte, AKK-Import (prüfen/übernehmen, Konflikte, Prozent als
  Bruch), Aktionsmail mit Rückmelde-Link, Fristen mit Erinnerung und Kündigung, Bot-Export als Datei und per REST.
* `ReportingTest`: Kennzahlen und Dashboards: jede Zahl passt zu ihren Vorgängen (Drilldown), Sichten von
  Führungskraft und Agentur, Excel im Layout der bisherigen Auswertung, Budgetpflege, Absagegrund.

Testfälle enthalten keine Personendaten.

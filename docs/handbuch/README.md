# Benutzerhandbuch „Flotte“

Das Handbuch besteht aus einem **Grundhandbuch** für alle und je einem **Rollenhandbuch** für die
einzelnen Aufgaben. Lies zuerst das Grundhandbuch und danach das Handbuch deiner Rolle.

| Handbuch | Für wen | Rollen im System |
|---|---|---|
| [Grundhandbuch](grundhandbuch.md) | alle | – |
| [Underwriting und Sachbearbeitung](rolle-underwriting.md) | Underwriter, KB-Backoffice, Supervisor | `SACHBEARBEITUNG` mit Tarifrolle `underwriter`, `underwriter-eng`, `backoffice` oder `supervisor` |
| [Vertrieb und Außendienst](rolle-vertrieb.md) | Außendienst, Vertrieb | `SACHBEARBEITUNG` mit Tarifrolle `vertrieb` |
| [Sanierung und Beitragsanpassung](rolle-sanierung.md) | Sanierungsteam | `SANIERUNG` |
| [Stammdaten](rolle-stammdaten.md) | Stammdatenpflege | `STAMMDATEN` |
| [Kennzahlen für Führungskräfte und Agenturen](rolle-fuehrung-agentur.md) | Führungskräfte RD/VD, Agenturen | `FUEHRUNG`, `AGENTUR` |
| [Administration und Betrieb](rolle-administration.md) | Administratoren | `ADMIN` |

Für die Rolle `LESEN` reicht das Grundhandbuch: Mit ihr lassen sich Anfragen, Angebote und Stammdaten
ansehen und Proberechnungen machen, aber nichts speichern.

Ein Benutzer kann mehrere Rollen haben (z. B. `SACHBEARBEITUNG` und `SANIERUNG`). Dann gelten alle
passenden Handbücher.

## Word-Fassung

Alle Handbücher gibt es auch als Word-Datei im Ordner [`word/`](word/), dazu eine Gesamtausgabe
(`Benutzerhandbuch_Flotte_komplett.docx`). Nach Änderungen an den Markdown-Dateien neu erzeugen mit
`python3 tools/handbuch/word/word_erzeugen.py` (braucht pandoc, python-docx und LibreOffice).

## Übungsumgebung

Alle Beispiele und Bildschirmfotos stammen aus der Anwendung mit den **erfundenen Demo-Daten**. Damit
lässt sich gefahrlos üben: Mails gehen dort nicht hinaus, sondern werden als Datei abgelegt.

| Kennung | Passwort | Zum Üben von |
|---|---|---|
| `uw1` | `flotte123` | Underwriting, Sanierung |
| `uw2` | `flotte123` | Underwriting (eng, mit Migrationsnachlass) |
| `sv1` | `flotte123` | Supervisor: Underwriting, Stammdaten, Sanierung |
| `ao1` | `flotte123` | Vertrieb / Außendienst |
| `lese1` | `flotte123` | nur Lesen |
| `rd1`, `vd1` | `flotte123` | Führungskraft (WV RD Süd bzw. Makler VD Mitte) |
| `ag1` | `flotte123` | Agentur (Demo Agentur Sonnenberg) |
| `admin` | beim ersten Start vergeben | Administration |

## Bildschirmfotos aktualisieren

Die Bilder unter `bilder/` erzeugt ein Skript aus der laufenden Anwendung. Nach Änderungen an der
Oberfläche:

```bash
# Anwendung mit frischer Datenbank und Demo-Daten starten (leeres Arbeitsverzeichnis)
FLOTTE_ADMIN_PASSWORT=admin123 java -jar flotte-app/target/flotte-app-0.1.0-SNAPSHOT.jar
# in einem zweiten Fenster, im Repository:
FLOTTE_ADMIN_PASSWORT=admin123 node tools/handbuch/screenshots.mjs
```

Das Skript braucht Playwright mit Chromium. Es legt beim Lauf ein Angebot zu einer Demo-Anfrage an.
Starte es deshalb immer mit einer frischen Datenbank.

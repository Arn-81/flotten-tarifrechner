# Rollenhandbuch Administration und Betrieb

Für Benutzer mit der Rolle **Admin** (`ADMIN`). Voraussetzung ist das [Grundhandbuch](grundhandbuch.md).
Technische Einzelheiten zu Installation und Datenmigration stehen in [Gesamtanwendung](../gesamtanwendung.md)
und [Migrationsanleitung](../migration-anleitung.md).

**Deine Aufgabe in einem Satz:** Benutzer und Rechte verwalten und die Anwendung sicher betreiben.

## 1. Rollen im Überblick

Jeder Benutzer hat **eine Tarifrolle** und **eine oder mehrere Anwendungsrollen**.

| Anwendungsrolle | Erlaubt | Handbuch |
|---|---|---|
| `LESEN` | Anfragen, Angebote, Stammdaten ansehen, Proberechnung | Grundhandbuch |
| `SACHBEARBEITUNG` | Anfragen und Angebote bearbeiten, rechnen, Dokumente erzeugen und versenden | Underwriting bzw. Vertrieb |
| `STAMMDATEN` | Vermittler und Rahmenverträge pflegen | Stammdaten |
| `SANIERUNG` | Modul Sanierung/BAP, Kennzahlen Sanierung, Bereich Betrieb | Sanierung |
| `ADMIN` | Benutzer und Rollen verwalten, Bereich Betrieb | dieses Handbuch |
| `FUEHRUNG` | nur Kennzahlen der eigenen RD/VD | Kennzahlen |
| `AGENTUR` | nur Kennzahlen der eigenen Agentur, nur Mengen | Kennzahlen |
| `BOT` | technischer Zugang für Bot Sandra, keine Oberfläche | – |

| Tarifrolle | Im Rechner |
|---|---|
| Vertrieb / Agentur (Normal-Fassung) | Grundfunktionen |
| Underwriter | Underwriter-Rechte |
| Underwriter (eng), mit Migrationsnachlass | zusätzlich Migrationsnachlässe |
| KB-Backoffice (erweiterte Version) | zusätzlich Nachlass/Zuschlag je Fahrzeug |
| Supervisor | alles, dazu abgeschlossene Anfragen wieder öffnen |

**Typische Kombinationen:**

| Person | Anwendungsrollen | Tarifrolle |
|---|---|---|
| Underwriter | `SACHBEARBEITUNG`, `LESEN` | Underwriter oder Underwriter (eng) |
| Underwriter im Sanierungsteam | `SACHBEARBEITUNG`, `SANIERUNG`, `LESEN` | Underwriter |
| Supervisor | `SACHBEARBEITUNG`, `STAMMDATEN`, `SANIERUNG`, `LESEN` | Supervisor |
| Außendienst | `SACHBEARBEITUNG`, `LESEN` | Vertrieb |
| Nur Einsicht | `LESEN` | Vertrieb |
| Führungskraft RD/VD | nur `FUEHRUNG` (+ Feld RD/VD) | beliebig |
| Agentur | nur `AGENTUR` (+ Feld Agentur/Vermittler) | beliebig |

## 2. Benutzer verwalten

![Benutzerliste](bilder/50-benutzer.jpg)

**Benutzer** in der Seitenleiste zeigt alle Benutzer mit Kennung, Name, Tarifrolle, Rollen, RD/VD, Mail und
aktiv.

### Benutzer anlegen

1. **Neuer Benutzer** klicken.
2. Ausfüllen:

![Benutzer bearbeiten](bilder/51-benutzer-bearbeiten.jpg)

| Feld | Hinweis |
|---|---|
| **Kennung (User-ID)** * | lässt sich später nicht ändern |
| **Name** * | erscheint in Listen, Verlauf und Mails |
| **Mail (Signatur)**, **Telefon (Signatur)** | erscheinen in der Signatur der Mails dieses Benutzers |
| **Rolle im Tarifrechner** | die Tarifrolle |
| **Passwort** * | Startpasswort; der Benutzer bekommt es von dir auf sicherem Weg |
| **RD / VD** | Pflicht bei `FUEHRUNG`: Diese RD/VD sieht die Führungskraft |
| **Agentur / Vermittler** | erscheint bei `AGENTUR` und ist dann Pflicht: Nur diesen Vermittler sieht die Agentur |
| **aktiv** | ohne Haken kann sich der Benutzer nicht anmelden |
| **Rollen in der Anwendung** | Haken je Rolle, mit Beschreibung |

3. **Speichern**.

**Regeln:**
* `FUEHRUNG` und `AGENTUR` sind reine Dashboard-Rollen und lassen sich nicht mit anderen Rollen kombinieren.
* Ein Agentur-Benutzer gehört zu genau einem Vermittler.

### Passwort zurücksetzen

Benutzer anklicken, unter **Neues Passwort** ein neues eintragen, **Speichern**. Leer lassen = Passwort bleibt.

### Benutzer sperren

Haken bei **aktiv** entfernen und speichern. Benutzer werden nicht gelöscht, damit Verlauf und Protokolle
lesbar bleiben.

> Mit dem Firmen-Login (Single Sign-on) entfallen später Passwörter. Rollen und Tarifrolle pflegst du dann
> weiterhin hier.

### Prüfen, was jemand sieht

Unter **Kennzahlen → Ansicht testen als** siehst du die Kennzahlen so wie eine bestimmte Führungskraft oder
Agentur.

## 3. Bereich „Betrieb“

![Betrieb](bilder/52-betrieb.jpg)

### Anwendung beenden

**Anwendung beenden …** → **Ja, jetzt beenden** fährt die Anwendung sauber herunter: laufende Vorgänge werden
abgeschlossen, die Datenbank wird ordentlich geschlossen. Danach ist die Anwendung für **alle** Benutzer nicht
erreichbar, bis sie neu gestartet wird. Kündige das vorher an.

Ohne Anmeldung geht das auf dem Server mit `tools\betrieb\beenden.ps1`.

### Übergaben an Bot Sandra

Haben Admins zusätzlich die Rolle `SANIERUNG`, zeigt **Betrieb** die technischen Einzelheiten der Übergaben an
Bot Sandra: Vorgangsnummer, Zeitpunkt, Rückmeldung und die übergebene JSON-Datei. Die fachliche Übergabe steuert
das Sanierungsteam (siehe [Rollenhandbuch Sanierung](rolle-sanierung.md#9-schritt-7-an-den-host-übergeben)).

## 4. Erststart und Konfiguration

| Thema | So geht es |
|---|---|
| **Erster Admin** | Beim ersten Start wird der Benutzer `admin` angelegt. Passwort aus `FLOTTE_ADMIN_PASSWORT`; ist es leer, steht ein Zufallspasswort im Log. Danach sofort persönliche Admin-Benutzer anlegen. |
| **Demo-Daten** | Lokal standardmäßig an (`flotte.start.demo-daten`), im Profil `postgres` aus. In der Produktion **aus** lassen. |
| **Mailversand** | `flotte.mail.modus`: `DATEI` (Ablage als `.eml`), `TEST` (alles an das Test-Postfach) oder `ECHT`. `ECHT` erst nach Freigabe einstellen. |
| **Feste Anlagen** | Leistungsübersicht, Besondere Bedingungen, Handzettel (nur Makler), SEPA-Mandat (nur Lastschrift) liegen im Verzeichnis `flotte.angebot.anlagen`. Fehlen sie, blockieren sie im Echtbetrieb den Versand. |
| **Anlagen Sanierung** | Verzeichnis `flotte.sanierung.anlagen`, gegliedert wie bisher nach Jahr und Aktionsordner. |
| **Bot Sandra** | Export-, Rückmelde- und Historienordner unter `flotte.sanierung.bot`. Der Bot braucht einen Benutzer mit nur der Rolle `BOT`. |
| **Rückmelde-Link** | `flotte.sanierung.oeffentliche-adresse` muss die Adresse sein, unter der Vermittler die Anwendung erreichen. |
| **Agenturen** | Ob Agenturen Beträge oder Quoten sehen, steuern `flotte.reporting.agentur.betraege` und `…quoten`. |
| **CC/BCC** | Zentrales Import- und Archiv-Postfach über `flotte.mail.cc` und `flotte.mail.bcc`. |

## 5. Protokolle und Nachvollziehbarkeit

* Jede Änderung an Anfragen, Angeboten, Maßnahmen und Stammdaten steht im Änderungsprotokoll (wer, wann, Feld,
  alt, neu).
* Jeder Mailversand hat einen Versandnachweis, jeder Excel-Export der Kennzahlen wird protokolliert.
* Die Version (Commit, Build-Zeit, Tarifversion) steht unten in der Seitenleiste und auf der Anmeldeseite.

## 6. Checkliste

**Neuer Mitarbeiter**
1. Benutzer anlegen: Kennung, Name, Mail, Telefon
2. Tarifrolle und Anwendungsrollen nach der Tabelle in Abschnitt 1
3. Startpasswort sicher übermitteln
4. Auf das passende Rollenhandbuch hinweisen

**Mitarbeiter wechselt die Aufgabe:** Rollen und Tarifrolle anpassen.

**Mitarbeiter verlässt das Team:** **aktiv** entfernen.

**Vor dem Echtbetrieb**
1. Demo-Daten aus, eigenes Admin-Passwort
2. Feste Anlagen und Sanierungsanlagen ablegen
3. Mailmodus `TEST` prüfen, dann nach Freigabe `ECHT`
4. Bot-Benutzer und Bot-Ordner einrichten
5. Öffentliche Adresse für den Rückmelde-Link setzen

# Gesamtanwendung „Flotte“: Fundament und Angebotsstrecke

Erster Ausbauschritt der Zielanwendung aus der Reengineering-Analyse (Kap. 9 bis 11): ein modularer Monolith in
Java/Spring Boot (`flotte-app`), der den Tarifkern als Bibliothek einbindet. Ersetzt für die Angebotsstrecke die
Excel-Ablage auf dem Laufwerk, den Outlook-Entwurf aus dem Core-Add-in und die Importkopie für Bot Ali.

## Module

| Modul / Paket | Inhalt | Regeln |
|---|---|---|
| `tarifkern-web` | REST-Schnittstelle des Rechners als Bibliothek (vorher in `tarifkern-service`). Rechte kommen über `BerechtigungsQuelle` | TAR-19 |
| `flotte-app` · `plattform` | Anmeldung (Kennung/Passwort, Sitzung, CSRF), Rollen, Benutzerverwaltung, Audit-Log, Konfiguration, Erststart | SYS-04, ANB-13 |
| `flotte-app` · `stammdaten` | Vermittler (mit Prüfziffer, Vertriebsweg, Mail-Overrides), Rahmenverträge, Wertelisten (aus der Tarifversion übernommen), Vermittler-Abgleich (Upsert) | TAR-18, IF-06, MAIL-05 |
| `flotte-app` · `angebot` | Anfrage mit Statusmodell (Übergänge an Pflichtdaten gekoppelt, G-02), Pflichtfeldregeln, Dublettenregel, Angebote (Haupt + Alternativen) als Snapshot von Eingabe, Rückfrage-Antworten und Ergebnis | ANB-01 bis 12 |
| `flotte-app` · `dokumente` | Angebots-PDF (Übersicht aller Angebote + Beiträge je Fahrzeug) und Beitragsblatt (Angebotstabelle), Thymeleaf + OpenHTMLtoPDF, Ablage in der Datenbank mit SHA-256 | ANG-02, ANG-04 |
| `flotte-app` · `kommunikation` | Angebotsmail je Vertriebsweg, Anlagenregeln, Vorschau vor Versand, Versandnachweis, gemeinsamer `Postausgang` (DATEI/TEST/ECHT) | ANG-01 bis 06, MAIL-04, MAIL-07 |
| `flotte-app` · `sanierung` | Sanierung und Beitragsanpassung: AKK-Import, Maßnahmen, Vermittlermails, Rückmeldungen (auch per Link), Fristen, Export für Bot Sandra/Host. Siehe [Sanierung](sanierung.md) | – |
| `flotte-app` · `reporting` | Kennzahlen und Dashboards für Anfragen und Sanierung, Rollen Führungskraft und Agentur, Drilldown, Excel-Export, Budgetpflege. Siehe [Reporting](reporting.md) | REP-01, REP-02 |

## Rollen

* **Anwendungsrollen** (`AppRolle`): `LESEN`, `SACHBEARBEITUNG` (Anfragen/Angebote bearbeiten, rechnen, versenden),
  `STAMMDATEN`, `ADMIN` (Benutzer), `SANIERUNG` (Modul Sanierung/BAP), `BOT` (nur Bot-Schnittstelle
  `/api/bot/**`, HTTP Basic). Mehrere je Benutzer möglich. Dazu die reinen Dashboard-Rollen `FUEHRUNG`
  (eigene RD/VD) und `AGENTUR` (eigener Vermittler), siehe [Reporting](reporting.md).
* **Tarifrolle**: genau eine je Benutzer (`vertrieb`, `underwriter`, `underwriter-eng`, `backoffice`, `supervisor`
  aus `tarifrechner.rollen`). Sie bestimmt die Rechte im Rechner (Nachlassgrenzen usw.). Die Oberfläche kann sie
  nicht mehr wählen; der Server nimmt sie aus der Anmeldung. Damit entfallen die fest codierten User-ID-Listen.
* Firmen-Login (SSO, z. B. Entra ID per OIDC) ersetzt später nur die Anmeldung (`BenutzerAnmeldung`); Rollen und
  Tarifrolle bleiben in der Anwendung. Zeilenbasierte Rechte über `organisationseinheit` sind vorbereitet.

## Ablauf Angebot

1. Anfrage anlegen (Status „Eingegangen“). Pflichtfelder je Status nach ANB-01 bis 08, Dublette nach
   ANB-09 (Rahmenpolice + Vermittler + Jahr), Prüfziffer der Rahmenpolice als Hinweis.
2. „Angebot rechnen“ öffnet den bekannten Rechner, vorbelegt mit Kopfdaten der Anfrage und des Vermittlers (bzw. der
   Eingabe des Hauptangebots). Flottenname, Rahmenpolice, Ersteller und Vermittlernummer setzt der Server.
   Ist die Berechnung fertig, wird sie als Angebot (Entwurf) gespeichert; das erste ist Hauptangebot.
3. Weitere Berechnungen werden Alternativen. Entwürfe lassen sich neu rechnen, verwerfen oder zum Hauptangebot machen.
4. „PDF erzeugen“ oder direkt „Angebot per Mail versenden“: Vorschau mit Empfänger, Anlagen, fehlenden Pflichtangaben;
   dann Versand. Danach: Dokumente und Versandnachweis gespeichert, Angebote „versendet“ (unveränderlich), Anfrage im
   Status „Angebot abgegeben“ mit Angebotspreis und Nachlass/Zuschlag aus dem Hauptangebot.
5. Rückmeldung per Statuswechsel (angenommen / nicht angenommen / keine Rückmeldung).

Gleichzeitige Bearbeitung: Versionsnummer je Datensatz; wer veraltete Daten speichert, bekommt 409 und lädt neu.

## Mailversand (kein Echtversand ohne Umstellung)

| `flotte.mail.modus` | Wirkung |
|---|---|
| `DATEI` (Standard lokal) | Mail wird als `.eml` unter `daten/postausgang` abgelegt (lässt sich in Outlook öffnen) |
| `TEST` (Profil `postgres`) | Versand per SMTP, aber **alle** Empfänger werden auf `flotte.mail.testpostfach` umgeleitet; Betreff beginnt mit `[TEST]`, fachlicher Empfänger steht im Kopf `X-Flotte-Empfaenger-fachlich` |
| `ECHT` | echter Versand; erst nach Freigabe einstellen. Fehlende feste Anlagen blockieren dann den Versand |

Feste Anlagen (Leistungsübersicht, Besondere Bedingungen, Handzettel nur Makler, SEPA-Mandat nur bei Lastschrift)
liegen nicht im Repository, sondern im Verzeichnis `flotte.angebot.anlagen` (Standard `daten/anlagen`). Die Dateien
aus `ExcelMakro/Releases/1.0.6/Dateianhänge` dorthin kopieren. Das Beitragsblatt geht nur an den Außendienst (ANG-02),
bei Maklern wird es nur abgelegt (ANG-01). CC/BCC (ANG-05) über `flotte.mail.cc` / `flotte.mail.bcc`.

## Status einer Anfrage

| Code | Anzeige | Text im Excel/Altsystem | Phase | Farbe (wer ist am Zug) |
|---|---|---|---|---|
| 1 | Eingegangen | Angebotsanfrage eingegangen | Eingang | blau: wir |
| 2 | Daten angefordert | fehlende Daten angefordert | Daten klären | gelb: warten |
| 3 | Angebot abgegeben | Angebot abgegeben | Angebot abgegeben | gelb: warten |
| 7 | Keine Rückmeldung | keine Rückmeldung | Angebot abgegeben | gelb: warten |
| 5 | Angenommen | Angebot angenommen | Ergebnis | grün |
| 6 | Vom Kunden abgelehnt | Angebot nicht angenommen | Ergebnis | rot |
| 4 | Kein Angebot (von uns abgelehnt) | Abgabe Angebot abgelehnt | Ergebnis | grau |
| 8 | Importiert | Datensatz angelegt | Eingang | grau |

In der Datenbank steht weiter der Name des Status (z. B. `ANGEBOT_ABGEGEBEN`), in den Rechner geht der Excel-Text.
Die Anfrage zeigt eine Phasenleiste und den üblichen nächsten Schritt als Hauptknopf (Angebot rechnen bzw. per Mail
versenden, danach „Ergebnis erfassen“). Für jeden möglichen Wechsel liefert `GET /api/anfragen/{id}` unter
`folgestatus[].fehlt` die Angaben, die dafür noch fehlen; solche Knöpfe sind gesperrt. Wartende Anfragen zeigen
„seit X Tagen“ (letzter Statuswechsel). „Status“ gibt es nur bei der Anfrage; Angebote haben eine Version
(Entwurf/versendet/verworfen), Mails einen Versand (ok/fehlgeschlagen), Rahmenverträge einen Vertragsstand.

## Bedienung des Rechners

Der Rechner führt in vier Schritten durch die Eingabe: Kunde & Konditionen, Schadenverlauf, Fahrzeuge, Ergebnis.
Sichtbar sind nur die Felder, die nach den bisherigen Antworten gebraucht werden (z. B. Wachstumsrate nur bei
gleicher Bestands-Struktur, Agenturdaten nur bei „ja“). Was der Rechner bemängelt, wird immer angezeigt, und die
Schritte zeigen die Zahl der zu prüfenden Felder. In der Gesamtanwendung kommen Kopfdaten und Teil 5 aus der Anfrage.

Fahrzeuge: Fahrzeugart als Auswahl im Klartext (Blatt „Segmente“), Gefahrgut/Verkehr, Selbstbehalte und Saison
als Auswahl, HSN/TSN mit Nachschlagen im Typklassenverzeichnis (`GET /api/tarifversionen/{id}/typklassen`),
Spalten, die für die Fahrzeugart nicht gelten, sind gesperrt. Fahrzeuglisten lassen sich als Excel (.xlsx, auch
das Blatt „Flotte“ des alten Rechners) oder CSV hochladen; die Spalten werden über die Kopfzeile erkannt, eine
Vorlage steht zum Download bereit. Die Prüfungen in der Oberfläche sind nur Führung, verbindlich prüft der Rechner.

## Betrieb

* **Lokal, ohne Installation:** `java -jar flotte-app/target/flotte-app-0.1.0-SNAPSHOT.jar` → http://localhost:8080.
  Datenbank als H2-Datei unter `./daten`. Beim ersten Start werden der Benutzer `admin` (Passwort aus
  `FLOTTE_ADMIN_PASSWORT` oder zufällig, steht dann im Log) und Demo-Daten angelegt: Benutzer `uw1`, `uw2`, `sv1`,
  `ao1`, `lese1` mit Passwort `flotte123` (`uw1` und `sv1` zusätzlich mit `SANIERUNG`), Bot-Benutzer `sandra`,
  zwei erfundene Vermittler und Rahmenverträge sowie fünf erfundene Demo-Maßnahmen für die Sanierung.
* **Zielumgebung:** `docker compose up -d` (PostgreSQL + Mailpit), dann mit `--spring.profiles.active=postgres`
  starten. Zugangsdaten über `FLOTTE_DB_*`, SMTP über `FLOTTE_SMTP_*`. Mailpit zeigt die Testmails unter
  http://localhost:8025.
* Schema über Flyway (`flotte-app/src/main/resources/db/migration`), gleich für PostgreSQL und H2.

## REST-Schnittstelle (Auszug)

| Methode | Pfad | Zweck |
|---|---|---|
| POST | `/api/anmeldung` (Formular `kennung`, `passwort`), `/api/abmeldung` | Sitzung |
| GET | `/api/sitzung` | angemeldeter Benutzer, Rollen, Tarifrolle, Mailmodus |
| GET/POST/PUT | `/api/anfragen`, `/api/anfragen/{id}` | Anfragen |
| POST | `/api/anfragen/{id}/status` | Statuswechsel `{status, bemerkung, version}` |
| GET | `/api/anfragen/{id}/rechner-vorlage` | vorbelegte Rechner-Eingabe |
| POST | `/api/anfragen/{id}/angebote` | rechnen und als Angebot speichern `{bezeichnung, anfrage, bestaetigungen, stichtag}` |
| PUT/DELETE | `/api/angebote/{id}`, POST `/api/angebote/{id}/hauptangebot` | Entwurf neu rechnen, verwerfen, Hauptangebot |
| POST | `/api/anfragen/{id}/dokumente`, GET `/api/dokumente/{id}` | PDFs erzeugen, herunterladen |
| POST | `/api/anfragen/{id}/mail/entwurf`, `/api/anfragen/{id}/mail` | Vorschau, Versand |
| GET | `/api/anfragen/{id}/audit` | Änderungsprotokoll |
| GET/POST/PUT | `/api/stammdaten/vermittler`, `/rahmenvertraege`, `/wertelisten/{typ}`; POST `/vermittler/abgleich` | Stammdaten |
| GET/POST/PUT | `/api/benutzer` | Benutzer (ADMIN) |

Die Rechner-Endpunkte (`/api/tarifversionen/...`) gibt es unverändert auch hier; die Rolle kommt aus der Anmeldung.

## Annahmen und offene Punkte

| Nr | Punkt |
|---|---|
| G-01 | Angebotspreis in der Anfrage = Jahresbeitrag netto (ohne Versicherungsteuer) des Hauptangebots. Vom Fachbereich bestätigt (Arn, 11.12.2026). |
| G-02 | Entschieden (Arn, 11.12.2026): Statuswechsel hängen an den Pflichtdaten des Zielstatus (ANB-01 bis 08), nicht an einer festen Reihenfolge. Fest sind nur: „Datensatz angelegt“ ist kein Ziel; Angenommen/Nicht angenommen/Keine Rückmeldung erst nach einem abgegebenen Angebot; abschließende Status öffnet nur ein Supervisor oder Admin wieder, mit Begründung. |
| G-03 | Layout des Angebots-PDF ist ein erster Vorschlag aus den Ergebnisdaten, kein 1:1-Nachbau der Output-Blätter (O-01). |
| G-04 | Mailtexte sind aus den HTML-Vorlagen des Core-Add-ins 1.0.6 übernommen und als Vorlagen im Code; eine Vorlagenverwaltung mit Versionen folgt. |
| G-05 | Firmen-Login (SSO) und zeilenbasierte Rechte (RD/VD) sind vorbereitet, aber nicht umgesetzt. |
| G-06 | Import der Anbahnungs-Altdaten (2023 bis 2026) und der Vermittlerstammdaten aus Excel ist noch nicht gebaut; der Abgleich-Endpunkt nimmt die Daten bereits als JSON an. |
| G-07 | KI-Schnittstelle (statt JSON-Datei und Bot Ali) ist der nächste Schritt; die Anfrage hat dafür schon `quelle = KI`. |

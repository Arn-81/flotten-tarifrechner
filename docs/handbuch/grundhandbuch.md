# Grundhandbuch „Flotte“

Dieses Handbuch gilt für alle Benutzer. Es erklärt, was die Anwendung kann, wie du dich anmeldest, wie die
Oberfläche aufgebaut ist und welche Begriffe überall vorkommen. Was du in deiner Rolle tust, steht im
jeweiligen [Rollenhandbuch](README.md).

## 1. Was ist „Flotte“?

„Flotte“ ist die Anwendung für das Kfz-Flottengeschäft. Sie ersetzt den Excel-Rechner „Rechner
Flottentarif“, die Excel-Ablage auf dem Laufwerk und die Access-Datenbanken für Anbahnung und Sanierung.

| Bereich | Wofür |
|---|---|
| **Anfragen** | Angebotsanfragen erfassen, Angebote rechnen, als PDF erzeugen, per Mail an den Vermittler schicken, Ergebnis erfassen |
| **Sanierung** | Jährliche Sanierungs- und Beitragsanpassungsaktion (BAP/iBAP) von der AKK-Datei bis zur Übergabe an Bot Sandra |
| **Kennzahlen** | Auswertungen und Dashboards zu Anfragen und Sanierung, mit Excel-Export |
| **Proberechnung** | Der Tarifrechner zum freien Rechnen, ohne dass etwas gespeichert wird |
| **Stammdaten** | Vermittler und Rahmenverträge |
| **Benutzer**, **Betrieb** | Verwaltung, nur für Administratoren und Sanierungsverantwortliche |

Welche Bereiche du siehst, hängt von deinen Rollen ab. Fehlt dir ein Bereich, den du brauchst, wende dich an
die Administration.

## 2. Anmelden und Abmelden

![Anmeldeseite](bilder/00-anmeldung.jpg)

1. Öffne die Adresse der Anwendung im Browser (Edge oder Chrome).
2. Gib deine **Kennung** und dein **Passwort** ein und klicke auf **Anmelden**.
3. Zum Abmelden klickst du oben rechts auf **Abmelden**.

Unter dem Anmeldeknopf steht die Version der Anwendung und die Tarifversion (z. B. „Tarif FT2026-V01“).
Gib diese Angabe an, wenn du einen Fehler meldest.

> Später ersetzt der Firmen-Login (Single Sign-on) Kennung und Passwort. Deine Rollen bleiben dabei gleich.

## 3. Aufbau der Oberfläche

![Aufbau der Oberfläche](bilder/01-anfragen-liste.jpg)

* **Kopfleiste (oben):** Logo (führt zur Startseite), Hinweis auf das Testsystem, Umschalter für die
  Darstellung, dein Name, **Abmelden**.
* **Seitenleiste (links):** die Bereiche, gruppiert nach *Vorgänge*, *Auswertung*, *Werkzeuge*, *Daten* und
  *Verwaltung*. Ganz unten stehen Version und Tarifversion.
* **Inhalt (rechts):** die gewählte Seite. Die meisten Seiten haben oben einen Titel, rechts daneben die
  wichtigsten Knöpfe.

Führungskräfte und Agenturen sehen keine Seitenleiste, sondern nur die Kennzahlen (siehe
[Rollenhandbuch Kennzahlen](rolle-fuehrung-agentur.md)).

### Darstellung hell oder dunkel

Der Knopf mit dem Bildschirm-Symbol in der Kopfleiste wechselt zwischen **wie System**, **Hell** und
**Dunkel**. Die Einstellung gilt nur in deinem Browser.

### Navigation im Browser

Jede Seite hat eine eigene Adresse. Du kannst also den **Zurück**-Knopf des Browsers benutzen, Seiten als
Lesezeichen speichern und Links zu einer Anfrage oder Maßnahme an Kollegen schicken (z. B. `…/#/anfragen/57`).

## 4. Bedienung, die überall gleich ist

| Element | So funktioniert es |
|---|---|
| **Hauptknopf** | Der farbig hinterlegte Knopf ist der übliche nächste Schritt. Andere Knöpfe sind grau. |
| **Listen** | Eine Zeile anklicken öffnet den Datensatz. Ein Klick auf die Spaltenüberschrift sortiert (auf-, absteigend, aus). |
| **Suche** | Das Suchfeld über einer Liste sucht beim Tippen, z. B. nach Rahmenpolice, Flottenname oder Vermittler. |
| **Filter-Chips** | Die runden Knöpfe über einer Liste filtern nach Phase oder Stand; die Zahl daneben zeigt die Treffer. |
| **Pflichtfelder** | sind mit einem roten Stern `*` markiert. |
| **Gesperrte Knöpfe** | Fehlt etwas, ist der Knopf grau und darunter steht, was fehlt („fehlt: …“). |
| **Meldungen** | Grün = erledigt, gelb = Hinweis, rot = Fehler. Rote Meldungen nennen immer, was zu tun ist. |
| **Dialoge** | Schließen ohne Änderung mit **Abbrechen**. |

### Gleichzeitiges Arbeiten

Arbeiten zwei Personen gleichzeitig am selben Datensatz, gewinnt nicht einfach der Letzte. Wer veraltete
Daten speichern will, bekommt die Meldung *„… wurde inzwischen von jemand anderem geändert. Bitte neu
laden.“* Lade dann die Seite neu (`F5`), prüfe die Änderung des Kollegen und gib deine Änderung erneut ein.

### Nachvollziehbarkeit

Jede Änderung wird protokolliert: wer, wann, welches Feld, alter und neuer Wert. Du findest das Protokoll in
der Anfrage unter **Änderungsprotokoll** und in der Sanierung unter **Verlauf und Bemerkungen**. Auch
Excel-Exporte werden vermerkt.

## 5. Testsystem und Mailversand

Solange oben in der Kopfleiste **„Testsystem: Mails als Datei“** oder **„… im Test-Postfach“** steht,
verlässt keine Mail das Haus:

| Hinweis | Was mit einer Mail passiert |
|---|---|
| Testsystem: Mails als Datei | Die Mail wird als `.eml`-Datei abgelegt (lässt sich in Outlook öffnen). |
| Testsystem: Mails im Test-Postfach | Die Mail geht an ein Test-Postfach, der Betreff beginnt mit `[TEST]`. |
| kein Hinweis | Echtbetrieb: Die Mail geht an den Vermittler. |

Vor jedem Versand zeigt die Anwendung eine **Vorschau** mit Empfänger, Betreff, Anlagen und Text. Erst mit
dem Knopf in der Vorschau wird verschickt.

## 6. Status und Farben

Status werden als farbige Marke mit Symbol angezeigt. Farbe und Symbol sagen, **wer am Zug ist**:

| Symbol | Farbe | Bedeutung |
|---|---|---|
| ● | blau | wir sind am Zug |
| ○ | gelb | wir warten auf Vermittler oder Kunde (mit „seit X Tagen“) |
| ✓ | grün | gewonnen bzw. erledigt |
| ✕ | rot | verloren |
| – | grau | kein Angebot oder importiert |

Die Legende „Wer ist dran?“ steht über der Anfrageliste.

## 7. Proberechnung (für alle)

Unter **Proberechnung** steht der Tarifrechner allen internen Benutzern zur Verfügung. Die Kopfzeile zeigt
**„wird nicht gespeichert“**: Eingaben und Ergebnis bleiben nur in deinem Browser.

* **Beispiel laden** füllt eine Testflotte ein, **Neu / Felder leeren** beginnt leer.
* **Eingaben exportieren** speichert die Eingaben als Datei auf deinem Rechner, **Eingaben importieren** lädt
  sie wieder.
* Mit der Rolle Sachbearbeitung kannst du das Ergebnis mit **Als Angebot speichern …** zu einer Anfrage
  übernehmen (siehe Rollenhandbuch).

Wie der Rechner bedient wird, steht ausführlich im
[Rollenhandbuch Underwriting](rolle-underwriting.md#4-der-tarifrechner).

## 8. Begriffe

| Begriff | Bedeutung |
|---|---|
| **Anfrage** | Angebotsanfrage eines Vermittlers für eine Flotte. Hat einen Status (Eingegangen … Angenommen). |
| **Angebot** | Eine gespeicherte Berechnung zu einer Anfrage. Das erste ist das **Hauptangebot**, weitere sind **Alternativen**. Ein Angebot ist *Entwurf*, *versendet* (unveränderlich) oder *verworfen*. |
| **Rahmenpolice** | Nummer des Flotten-Rahmenvertrags im Format `40-nnnnnnn-nn`, die letzten zwei Stellen sind eine Prüfziffer. |
| **Vermittler** | Makler oder Agentur (Außendienst). Bestimmt Vertriebsweg, RD/VD und Mailvorlage. |
| **Vertriebsweg** | Makler, Außendienst/Agentur (AO) oder Sonstige. |
| **RD / VD** | Regional- bzw. Vertriebsdirektion. Führungskräfte sehen nur ihre RD/VD. |
| **Tarifrolle** | Deine Rolle im Tarifrechner (Vertrieb, Underwriter, Underwriter eng, KB-Backoffice, Supervisor). Sie bestimmt z. B., welche Nachlässe du geben darfst. |
| **Tarifversion** | Stand der Tarifdaten, z. B. `FT2026-V01`. Jedes Angebot merkt sich, mit welcher Version es gerechnet wurde. |
| **Maßnahme** | Ein Fall in der Sanierungsaktion: ein Rahmenvertrag in einem Jahr mit einer Aktion. |
| **Aktion** | Art der Maßnahme, z. B. *Sanierung (iBAP bereits vereinbart)*, *Einführung iBAP-Klausel*, *Beitragsanpassung (BAP)*. |
| **BAP / iBAP** | Beitragsanpassung bzw. indexierte Beitragsanpassung über die iBAP-Klausel. |
| **AKK** | Liefert die Excel-Datei, mit der die Sanierungsaktion eines Jahres beginnt. |
| **Bot Sandra / Host** | Bot Sandra setzt entschiedene Maßnahmen im Bestandssystem (Host) um. |
| **Hauptfälligkeit** | Tag und Monat, zu dem der Rahmenvertrag jährlich fällig ist. |
| **SB** | Selbstbeteiligung (KH, Vollkasko, Teilkasko). |

## 9. Hilfe und Fehler melden

1. Lies die Meldung genau: Sie sagt fast immer, was fehlt oder was zu tun ist.
2. Lade die Seite neu (`F5`), wenn die Anwendung nicht reagiert.
3. Hilft das nicht, melde den Fehler mit
   * Kennung und Uhrzeit,
   * Adresse der Seite (z. B. `…/#/anfragen/57`),
   * Version unten in der Seitenleiste,
   * einem Bildschirmfoto der Meldung.

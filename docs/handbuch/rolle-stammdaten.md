# Rollenhandbuch Stammdaten

Für Benutzer mit der Rolle **Stammdaten** (`STAMMDATEN`). Voraussetzung ist das [Grundhandbuch](grundhandbuch.md).

**Deine Aufgabe in einem Satz:** Vermittler und Rahmenverträge aktuell halten, damit Anfragen, Mails,
Sanierung und Kennzahlen richtig laufen.

## 1. Warum die Stammdaten wichtig sind

| Stammdatum | Wirkt auf |
|---|---|
| **Mailadresse, CC, Anrede** des Vermittlers | Empfänger und Anrede aller Angebots- und Sanierungsmails |
| **Vertriebsweg** | Mailvorlage (Makler oder Außendienst), Anlagen (z. B. Beitragsblatt nur Außendienst, Handzettel nur Makler), Kennzahlen |
| **VD / RD** | Was Führungskräfte in den Kennzahlen sehen, Vertriebsbudget |
| **Rahmenvertrag** (Kunde, Vermittler, Branche) | Vorbelegung neuer Anfragen, Grundlage der Sanierungsmaßnahmen |
| **Hauptfälligkeit**, **iBAP-Klausel** | Umsetzungstermin und Aktion in der Sanierung |

Alle anderen Benutzer sehen die Stammdaten nur lesend.

## 2. Vermittler

![Vermittlerliste](bilder/40-stammdaten-vermittler.jpg)

Unter **Stammdaten → Vermittler** findest du alle Vermittler. Suche über Nummer oder Name; bei vielen Treffern
blätterst du unten weiter.

### Vermittler anlegen oder ändern

1. **Neuer Vermittler** klicken oder einen Vermittler in der Liste anklicken.
2. Felder ausfüllen:

![Vermittler bearbeiten](bilder/41-stammdaten-vermittler-bearbeiten.jpg)

| Feld | Hinweis |
|---|---|
| **Vermittlernummer** * | Format `xxxx-xxxx-x`, die letzte Stelle ist eine Prüfziffer |
| **Name** * | wie er in Mails und Listen erscheinen soll |
| **Vertriebsweg** | Makler, Außendienst / Agentur (AO) oder Sonstige |
| **VD / RD** | Organisationseinheit, aus der Liste wählen, damit die Schreibweise einheitlich bleibt |
| **Servicebereich**, **Inkassoart**, **Maklersammelnummer**, **Betreuer** | zur Information und für Auswertungen |
| **Mailadresse** | Empfänger aller Mails an diesen Vermittler |
| **CC** | weitere Empfänger, mit `;` getrennt |
| **Abweichende Anrede** | ersetzt die Standard-Anrede in der Angebotsmail |
| **gültig von / bis**, **aktiv** | Vermittler, mit denen nicht mehr gearbeitet wird, auf inaktiv setzen statt löschen |

3. **Speichern**.

> Fehlt die Mailadresse, zeigt die Anfrage „Mail fehlt“, und der Versand ist nicht möglich.

## 3. Rahmenverträge

![Rahmenverträge](bilder/42-stammdaten-rahmenvertraege.jpg)

Unter **Stammdaten → Rahmenverträge** suchst du über Rahmenpolice oder Kunde.

| Feld | Hinweis |
|---|---|
| **Rahmenpolice** * | Format `40-nnnnnnn-nn` mit Prüfziffer |
| **Kunde** * | Name des Versicherungsnehmers |
| **Kundennummer** | |
| **Vermittler** | Suche über Nummer oder Name |
| **Branche** | aus der Liste |
| **Vertragsstand** | *im Angebot (noch kein Vertrag)*, *Vertrag aktiv* oder *storniert* |
| **Beginn**, **Storno** | Datum |
| **Hauptfälligkeit (TT.MM)** | z. B. `01.01`; die Sanierung prüft „Umsetzung zum“ dagegen |
| **Tarifart** | |
| **iBAP-Klausel** | angehakt, wenn die iBAP-Klausel vereinbart ist |

**Woher kommen neue Rahmenverträge außerdem?**
* Der AKK-Import der Sanierung legt fehlende Rahmenverträge aus VN-Name und Vermittlernummer an. Prüfe diese
  Verträge danach und ergänze die fehlenden Angaben.
* Die **Jahresanlage** der Sanierung legt für jeden **aktiven** Rahmenvertrag eine Maßnahme an. Halte den
  Vertragsstand deshalb aktuell.

## 4. Wertelisten

Branche, Vorversicherer und die übrigen Auswahllisten kommen aus der Tarifversion und werden mit ihr
aktualisiert. Sie lassen sich in der Oberfläche nicht ändern.

## 5. Gleichzeitiges Arbeiten

Ändert jemand denselben Vermittler oder Rahmenvertrag gleichzeitig, bekommt der Zweite beim Speichern die
Meldung „… inzwischen geändert. Bitte neu laden.“ Lade die Seite neu und gib die Änderung erneut ein.

## 6. Auf einen Blick

* Neuer Vermittler: Nummer, Name, Vertriebsweg, VD/RD, **Mailadresse** → **Speichern**
* Neuer Rahmenvertrag: Rahmenpolice, Kunde, Vermittler, Vertragsstand, Hauptfälligkeit → **Speichern**
* Nach jedem AKK-Import: neu angelegte Rahmenverträge prüfen und ergänzen

# Rollenhandbuch Underwriting und Sachbearbeitung

Für alle mit der Rolle **Sachbearbeitung** (`SACHBEARBEITUNG`) und einer Underwriting-Tarifrolle: Underwriter,
Underwriter eng, KB-Backoffice und Supervisor. Voraussetzung ist das [Grundhandbuch](grundhandbuch.md).

**Deine Aufgabe in einem Satz:** Anfrage anlegen → Angebot rechnen → Angebot per Mail an den Vermittler →
Ergebnis erfassen.

## 1. Deine Rechte

Die Anwendungsrolle **Sachbearbeitung** erlaubt dir, Anfragen anzulegen und zu bearbeiten, Angebote zu
rechnen, PDFs zu erzeugen und Mails zu versenden.

Deine **Tarifrolle** bestimmt, was du im Rechner darfst. Du kannst sie nicht selbst wählen; sie kommt aus
deinem Benutzer.

| Tarifrolle | Im Rechner |
|---|---|
| Underwriter | Rechner mit Underwriter-Rechten |
| Underwriter (eng) | zusätzlich **Migrationsnachlässe** im Schritt Schadenverlauf |
| KB-Backoffice | erweiterte Version: zusätzlich Spalte **Nachlass / Zuschlag %** je Fahrzeug (nur Pkw) |
| Supervisor | alles oben, außerdem: abgeschlossene Anfragen **wieder öffnen** |

Wie viel Nachlass erlaubt ist, prüft der Rechner. Überschreitest du die Grenze, meldet er „Nachlass zu
hoch“.

## 2. Die Arbeitsliste „Anfragen“

![Anfrageliste](bilder/01-anfragen-liste.jpg)

Nach der Anmeldung landest du in **Anfragen**. Die Liste zeigt alle Anfragen mit Eingang, Rahmenpolice,
Flotte, Vermittler, Status, Beginn, Anzahl Risiken, Angebotspreis und Zuständigem.

* **Filter-Chips** oben: *Alle*, *Eingang*, *Daten klären*, *Angebot abgegeben*, *Ergebnis*.
* **Suche:** Rahmenpolice, Flotte oder Vermittler.
* **Status mit Wartezeit:** Gelbe Status zeigen „seit X Tagen“. So siehst du, wo du nachfassen musst.
* **Rechnen** am Zeilenende öffnet direkt den Rechner zu dieser Anfrage.

> Tipp: Sortiere nach **Beginn**, um die dringendsten Anfragen oben zu haben.

## 3. Neue Anfrage anlegen

![Neue Anfrage](bilder/04-neue-anfrage.jpg)

1. Klicke auf **Neue Anfrage**.
2. Gib die **Rahmenpolice** ein (`40-nnnnnnn-nn`). Die Anwendung prüft sofort Format und Prüfziffer:
   * „Nummer gültig“: alles in Ordnung.
   * „Rahmenvertrag: …“: Der Vertrag ist bekannt. Flottenname, Vermittler, Branche und Anzahl Risiken werden
     aus den Stammdaten vorbelegt.
   * „Prüfziffer passt nicht“: Nummer prüfen; der Rechner würde sie beanstanden.
3. Ergänze **Flottenname**, **Vermittler** (Suche über Nummer oder Name) und **Eingangsdatum**.
4. Fülle, soweit bekannt, Branche, Vorversicherung, Anzahl Flottenrisiken und Versicherungsbeginn.
5. **Zuständig** ist ohne Auswahl die Person, die die Anfrage anlegt.
6. Klicke auf **Anlegen**. Die Anfrage steht im Status **Eingegangen**.

**Doppelte Anfragen:** Pro Rahmenpolice, Vermittler und Jahr gibt es nur eine Anfrage. Existiert sie schon,
nennt die Meldung ihre Nummer. Öffne dann diese Anfrage.

**Bemerkungen:** Die *öffentliche* Bemerkung erscheint im Angebot, die *interne* nur in der Anwendung.

## 4. Der Tarifrechner

Aus einer Anfrage öffnest du den Rechner mit **Angebot rechnen**. Er ist mit den Daten der Anfrage vorbelegt.

![Rechner, Schritt 1](bilder/06-rechner-kunde.jpg)

### 4.1 Kopfzeile

* **Zurück zur Anfrage** führt zurück, ohne etwas zu verwerfen.
* **Tarifversion** und **Rechendatum**: normalerweise unverändert lassen.
* **„wird gespeichert“** zeigt, dass jede fertige Berechnung als Angebot gespeichert wird.
* **Bezeichnung des Angebots**: „Hauptangebot“ bzw. „Alternative 1“ usw.; frei änderbar.
* Der Kasten **„Aus der Anfrage übernommen (dort ändern)“** zeigt Flotte, Rahmenpolice, Vermittler, Beginn und
  Vorversicherer. Diese Werte änderst du in der Anfrage, nicht im Rechner.

### 4.2 Die vier Schritte

| Schritt | Inhalt |
|---|---|
| **1. Kunde & Konditionen** | Flottengröße, Branche, PLZ, Zahlungsart, KH-Deckung, Gewinnbeteiligung … Rechts neben jedem Feld steht ein Hinweis aus dem Original-Rechner. |
| **2. Schadenverlauf** | Schadenaufwand und -anzahl, getrennt nach KH und Kasko oder als Summe, Bestands-Struktur im Vergangenheits-Zeitraum. Bei *Underwriter (eng)* zusätzlich Migrationsnachlässe. |
| **3. Fahrzeuge** | Je Zeile eine Gruppe gleichartiger Fahrzeuge (siehe 4.3). |
| **4. Ergebnis** | Beiträge, Kennzahlen und Angebote für weitere Fahrzeuge. Erst nach einer erfolgreichen Berechnung wählbar. |

Sichtbar sind nur Felder, die nach deinen bisherigen Antworten gebraucht werden. Mit **Weiter** und
**Zurück** wechselst du die Schritte, du kannst die Reiter aber auch direkt anklicken.

### 4.3 Fahrzeuge erfassen

![Fahrzeuge](bilder/07-rechner-fahrzeuge.jpg)

* **+ Fahrzeuggruppe** fügt eine Zeile hinzu. Am Zeilenende kannst du eine Zeile kopieren oder entfernen.
* **Fahrzeugart** wählst du im Klartext. Spalten, die für die Fahrzeugart nicht gelten, sind gesperrt.
* **HSN / TSN** (Pkw, Taxi) aus dem Fahrzeugschein, Felder 2.1 und 2.2. Unbekannte Schlüssel werden markiert.
* **Leere Kasko-Selbstbehalte** bedeuten: Diese Sparte ist nicht gewünscht.
* **Kennzeichen** nur bei Anzahl 1.
* **Excel/CSV hochladen** übernimmt eine Fahrzeugliste. Die Spalten werden über die Kopfzeile erkannt; auch das
  Blatt „Flotte“ des alten Excel-Rechners funktioniert. **Vorlage herunterladen** liefert eine leere Liste.
  Mit **Rückgängig** machst du einen Upload rückgängig.

### 4.4 Prüfen und rechnen

Klicke auf **Prüfen & rechnen**. Der Rechner prüft alle Angaben:

* **Grün „Berechnung abgeschlossen“:** Das Ergebnis steht im Schritt 4 und ist als Angebot gespeichert.
* **Gelb:** Es fehlt etwas oder passt nicht. Die Reiter zeigen die Zahl der zu prüfenden Felder, die Felder
  sind farbig markiert:

| Markierung | Bedeutung |
|---|---|
| widersprüchlich | Angaben passen nicht zusammen, korrigieren |
| ergänzen | Pflichtangabe fehlt |
| ggf. eingeben | nur in bestimmten Fällen nötig, prüfen |
| Abweichung Rahmenpolice (violett) | weicht vom Rahmenvertrag ab |

Unter **Meldungen des Rechners** stehen alle Hinweise im Klartext.

### 4.5 Rückfragen des Rechners

![Rückfrage](bilder/09-rechner-rueckfrage.jpg)

Manchmal fragt der Rechner nach, bevor er weiterrechnet:

| Rückfrage | Was du tust |
|---|---|
| **Kontrolle von Bestands-Volumen und -Struktur** | Prüfe die errechnete Anzahl Verträge je Segment. Stimmt sie: **OK, weiter rechnen**. Sonst: **Nicht OK: Angaben ändern**. |
| **Plausibilitäts-Rückfrage** | **Ja, Angaben sind korrekt** oder **Nein, Angaben korrigieren**. |
| **Abweichung von der Rahmenpolice** | **Abweichung übernehmen** (wird violett markiert) oder **Eingaben ändern**. |

Deine Antworten werden mit dem Angebot gespeichert.

### 4.6 Das Ergebnis

![Ergebnis](bilder/10-rechner-angebot-gespeichert.jpg)

* Kacheln: **Jahresbeitrag gesamt (netto)**, KH, Kasko, Schutzbrief, mit Saisonkennzeichen, jeweils mit Brutto.
* Kennzahlen: Credibility, Istgröße (Nachlass/Zuschlag gesamt), Rahmenpolice konform oder Abweichung,
  Stempel, Tarifversion.
* **Angebote für weitere Fahrzeuge:** Jahresbeiträge pro Fahrzeug ohne Versicherungsteuer.
* Über dem Ergebnis steht „Gespeichert als Angebot 1 (Hauptangebot): … € netto“. **Zur Anfrage** führt
  zurück.

Rechnest du im selben Entwurf noch einmal, wird dieser Entwurf aktualisiert, nicht neu angelegt.

## 5. Angebote und Alternativen

![Anfrage mit Angebot](bilder/02-anfrage-detail.jpg)

In der Anfrage stehen unter **Angebote** alle Berechnungen:

| Version | Bedeutung | Was geht |
|---|---|---|
| **Entwurf** | noch nicht verschickt | **Öffnen / neu rechnen**, **Zum Hauptangebot**, **Verwerfen** |
| **versendet** | an den Vermittler gegangen, unveränderlich | **Ansehen**; eine neue Berechnung wird ein *neues* Angebot |
| **verworfen** | nicht mehr gültig | bleibt zur Nachvollziehbarkeit sichtbar |

* Das **erste** Angebot ist das Hauptangebot. **Weiteres Angebot / Alternative rechnen** legt Alternativen an.
* Mit den **Haken** links wählst du, welche Angebote in PDF und Mail kommen. Das Hauptangebot steht immer vorn.
* Der **Angebotspreis** der Anfrage ist der Jahresbeitrag netto (ohne Versicherungsteuer) des Hauptangebots. Er
  wird beim Versand automatisch übernommen.

## 6. PDF erzeugen und Angebot versenden

1. Wähle mit den Haken die Angebote aus.
2. **PDF erzeugen** legt Angebots-PDF und Beitragsblatt unter **Dokumente** ab, ohne etwas zu versenden.
3. **Angebot per Mail versenden …** öffnet die Vorschau:

![Mailvorschau](bilder/11-angebotsmail-vorschau.jpg)

* **An** ist mit der Mailadresse des Vermittlers vorbelegt und lässt sich ändern (mehrere mit `;` trennen).
* **Vorlage** richtet sich nach dem Vertriebsweg (Makler oder Außendienst).
* **Anlagen:** Angebots-PDF, beim Außendienst zusätzlich das Beitragsblatt, dazu feste Anlagen
  (Leistungsübersicht, Besondere Bedingungen, Handzettel nur bei Maklern, SEPA-Mandat nur bei Lastschrift).
  Rot markierte Anlagen fehlen; im Echtbetrieb blockieren sie den Versand.
* **„Vor dem Versand fehlt noch“** listet fehlende Pflichtangaben. Solange etwas fehlt, ist der Versandknopf
  gesperrt.
* **Sonstiges** ist ein freier Text, der in der Mail erscheint.

4. Klicke auf **Senden** (im Testsystem: **Als Datei ablegen**).

Danach:
* Die Angebote sind **versendet** und unveränderlich.
* Die Anfrage steht auf **Angebot abgegeben**, mit Angebotspreis und Nachlass/Zuschlag aus dem Hauptangebot.
* Unter **Versand** steht der Nachweis (wann, wer, an wen, ok oder fehlgeschlagen).

## 7. Status und Ergebnis erfassen

![Anfrage mit Status](bilder/03-anfrage-offen.jpg)

Die **Phasenleiste** zeigt den Weg: *Eingang → Daten klären → Angebot abgegeben → Ergebnis*. Rechts im
Kasten **Status** steht immer der nächste Schritt.

| Status | Phase | Wann |
|---|---|---|
| Eingegangen | Eingang | nach dem Anlegen |
| Daten angefordert | Daten klären | du hast beim Vermittler fehlende Daten angefordert |
| Angebot abgegeben | Angebot abgegeben | automatisch nach dem Mailversand |
| Keine Rückmeldung | Angebot abgegeben | der Vermittler meldet sich nicht |
| Angenommen | Ergebnis | Kunde nimmt an |
| Vom Kunden abgelehnt | Ergebnis | Kunde lehnt ab |
| Kein Angebot (von uns abgelehnt) | Ergebnis | wir geben kein Angebot ab |

So erfasst du das Ergebnis:

1. Nach dem Versand erscheinen unter **Ergebnis erfassen** die Knöpfe *Angenommen*, *Vom Kunden abgelehnt* und
   *Keine Rückmeldung*.
2. Bei einer Absage wähle möglichst einen **Grund** (z. B. „Preis zu hoch“, „Wettbewerber bevorzugt“). Er
   fließt in die Gewinn-/Verlustanalyse der Kennzahlen.
3. Optional eine **Bemerkung zum Statuswechsel**.
4. Andere Wechsel, z. B. *Daten angefordert* oder *Kein Angebot*, findest du unter **Weitere
   Statuswechsel**.

**Gesperrte Knöpfe:** Jeder Status verlangt bestimmte Angaben. Fehlt etwas, ist der Knopf gesperrt und darunter
steht „fehlt: …“. Wichtige Regeln:

* Ab *Angebot abgegeben* müssen Vermittler, Branche, Anzahl Flottenrisiken (mindestens 10), Angebotspreis und
  Versicherungsbeginn gefüllt sein.
* Ab *Daten angefordert* braucht es eine Vorversicherung (falls unbekannt: „Unbekannt“ wählen).
* *Angenommen*, *Vom Kunden abgelehnt* und *Keine Rückmeldung* gehen nur nach einem abgegebenen Angebot.
* Bei *Kein Angebot* dürfen Nachlass, Zuschlag, Closing-Nachlass und Angebotspreis nicht gefüllt sein.
* Nachlass und Zuschlag schließen sich aus.
* *Weiterleitung KU am* ist nur bei *Angenommen* erlaubt und sollte dort eingetragen werden.

**Wieder öffnen:** Abgeschlossene Anfragen öffnet nur ein **Supervisor** (oder Admin) unter **Wieder
öffnen**, mit Pflicht-Begründung.

## 8. Proberechnung als Angebot übernehmen

Wenn du schon frei gerechnet hast:

1. In der **Proberechnung** auf **Als Angebot speichern …** klicken.
2. **Zu einer bestehenden Anfrage** (Anfrage suchen) oder **Als neue Anfrage** (erst anlegen) wählen.
3. Der Rechner der Anfrage öffnet sich mit deinen Eingaben. Gespeichert wird beim nächsten **Prüfen &
   rechnen**.

Der Knopf **Neue Rechnung …** in der Anfrageliste bietet dieselbe Auswahl, plus eine leere Proberechnung.

![Neue Rechnung](bilder/05-neue-rechnung-dialog.jpg)

## 9. Änderungsprotokoll

Unten in der Anfrage zeigt **Änderungsprotokoll → Anzeigen** jede Änderung mit Zeit, Benutzer, Feld, altem und
neuem Wert.

## 10. Häufige Meldungen

| Meldung | Lösung |
|---|---|
| Für Rahmenpolice … gibt es in … bereits die Anfrage … | Die genannte Anfrage öffnen und dort weiterarbeiten. |
| Die Prüfziffer der Rahmenpolice passt nicht | Nummer mit dem Vertrag abgleichen. |
| Kontrolle von Bestands-Volumen und -Struktur | Werte prüfen, dann bestätigen oder Angaben ändern (4.5). |
| Nachlass zu hoch | Nachlass senken oder an einen Kollegen mit passender Tarifrolle geben. |
| Migrationsnachlässe ohne Berechtigung | Nur *Underwriter (eng)* darf Migrationsnachlässe vergeben. |
| Anlage fehlt im Anlagen-Verzeichnis | Im Testsystem nur Hinweis. Im Echtbetrieb die Administration informieren. |
| Nur Entwürfe können neu gerechnet werden | Versendete Angebote bleiben unverändert; neu rechnen ergibt ein neues Angebot. |
| … wurde inzwischen geändert. Bitte neu laden. | Seite mit `F5` neu laden, Änderung erneut eingeben. |
| Zum Wiedereröffnen bitte eine Bemerkung mit dem Grund angeben | Begründung ins Bemerkungsfeld eintragen. |

## 11. Auf einen Blick

1. **Neue Anfrage** → Rahmenpolice, Flotte, Vermittler, Eingang → **Anlegen**
2. **Angebot rechnen** → Schritte 1 bis 3 → **Prüfen & rechnen** → Rückfragen beantworten
3. Bei Bedarf **Weiteres Angebot / Alternative rechnen**
4. Angebote anhaken → **Angebot per Mail versenden …** → Vorschau prüfen → **Senden**
5. Antwort des Vermittlers → **Ergebnis erfassen** (bei Absage mit Grund)

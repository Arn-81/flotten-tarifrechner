# Rollenhandbuch Kennzahlen für Führungskräfte und Agenturen

Für Führungskräfte einer RD/VD (Rolle `FUEHRUNG`) und für Agenturen (Rolle `AGENTUR`). Interne Benutzer
finden in Abschnitt 5, was sie zusätzlich sehen. Grundlagen wie Anmeldung und Darstellung stehen im
[Grundhandbuch](grundhandbuch.md).

**Deine Aufgabe in einem Satz:** Auf einen Blick sehen, wie Anfragen und Sanierungsfälle in deinem Bereich
stehen, und bei Bedarf die Vorgänge dahinter als Liste oder Excel holen.

## 1. Was du siehst

Nach der Anmeldung öffnet sich direkt **Kennzahlen**. Es gibt keine Seitenleiste und keine Bearbeitung: Du
kannst nur ansehen und exportieren.

| Rolle | Du siehst |
|---|---|
| **Führungskraft** | alle Anfragen und Sanierungsfälle der eigenen RD/VD, mit Beträgen, Quoten und dem eigenen RD-/VD-Budget |
| **Agentur** | nur die eigenen Anfragen und Sanierungsfälle, nur **Mengen**: keine Beträge, keine Quoten, keine Absagegründe, kein Budget |

Ein blauer Hinweis oben sagt, welchen Ausschnitt du siehst, z. B. „Sie sehen nur die Zahlen von WV RD Süd.“

![Kennzahlen für Führungskräfte](bilder/32-kennzahlen-fuehrung.jpg)

## 2. Aufbau der Seite

* **Reiter** *Anfragen und Angebote* und *Sanierung*.
* **Filter:** Jahr (oder *alle Jahre*); Führungskräfte zusätzlich *Vertriebsweg*, im Reiter Sanierung *Aktion*.
* **Als Excel herunterladen** (oben rechts) exportiert die ganze Ansicht mit den aktuellen Filtern.
* **Zahlen anklicken:** Jede unterstrichene Zahl und jede Kachel öffnet die Liste der Vorgänge dahinter. Diese
  Liste lässt sich mit **Liste als Excel** einzeln herunterladen.

## 3. Reiter „Anfragen und Angebote“

| Kennzahl | Bedeutung |
|---|---|
| **Offene Anfragen: was als Nächstes ansteht** | Offene Anfragen aller Jahre nach Dringlichkeit: *Beginn erreicht, Angebot fehlt* (überfällig), *Beginn in den nächsten 30 Tagen*, *Beginn später*, *Beginn vorbei, Angebot liegt beim Kunden*, *ohne Versicherungsbeginn*. Darunter: **Als Nächstes dran**. |
| **Anfragen eingegangen** | Anfragen mit Eingangsdatum im gewählten Jahr |
| **Offene Anfragen** | davon noch ohne Ergebnis |
| **Angebote abgegeben** | Anzahl, bei Führungskräften mit Summe der Angebotspreise |
| **Angenommen** | Anzahl, bei Führungskräften mit angenommenem Volumen |
| **Trefferquote** | angenommen ÷ (angenommen + nicht angenommen). „Keine Rückmeldung“ zählt nicht mit. |
| **Durchlaufzeit bis Angebot** | Median der Tage vom Eingang bis zur ersten Abgabe eines Angebots |
| **Anfragen nach Status, Segment und Versicherungsbeginn** | Tabelle wie die bisherige Excel-Auswertung: Neugeschäft und Umstellungsangebot WV-Bestand, unterjährig und 01.01. |
| **Verlauf** | Anfragen je Monat: eingegangen, abgegeben, angenommen, nicht angenommen |
| **Gewonnen und verloren** | Ergebnisse nach Segment, Vertriebsweg, Preisband, Flottengröße, Beginn und Branche |
| **Gründe für Absagen** | warum Angebote nicht angenommen oder nicht abgegeben wurden (nicht für Agenturen) |

## 4. Reiter „Sanierung“

![Kennzahlen Sanierung](bilder/31-kennzahlen-sanierung.jpg)

| Kennzahl | Bedeutung |
|---|---|
| **Stand der Maßnahmen im Zeitverlauf** | je Woche: in Vorbereitung, beim Vermittler, entschieden |
| **Rückmeldungen der Vermittler** | angeschriebene Vermittler, Antworten, abgelaufene Fristen |
| **Je Aktion** | Maßnahmen, Stand, Kündigungen; bei Führungskräften auch Jahresbeitrag und Gesamtergebnis |
| **Budget und Verwendung** | nur Führungskräfte: Rahmen, verwendet, Rest und Auslastung des eigenen RD-/VD-Budgets |
| **Kündigungen** | nach Art |
| **Umsetzung im Host (Bot Sandra)** | wie viele Maßnahmen umgesetzt sind |
| **Offene Vorgänge** | Maßnahmen, die noch nicht entschieden sind, mit Frist und Sachbearbeitung |

## 5. Für interne Benutzer

Underwriting, Sachbearbeitung und Administration öffnen **Kennzahlen** über die Seitenleiste und sehen alle
Vorgänge. Den Reiter **Sanierung** sehen intern nur Benutzer mit der Rolle Sanierung oder Admin.

![Kennzahlen intern](bilder/30-kennzahlen-anfragen.jpg)

Zusätzlich:
* Filter **RD / VD** und **Vertriebsweg**.
* Aus der Vorgangsliste geht es per Klick direkt in die Anfrage bzw. Maßnahme.
* **Ansicht testen als:** zeigt die Kennzahlen so, wie eine bestimmte Führungskraft oder Agentur sie sieht
  (Auswahl in der Liste oder **oder als Agentur** mit Suche). So kannst du prüfen, was jemand sieht, bevor du
  Fragen beantwortest. Die Testansicht zeigt nie mehr, als du selbst sehen darfst.

## 6. Agenturansicht

![Kennzahlen für Agenturen](bilder/33-kennzahlen-agentur.jpg)

Agenturen sehen dieselben Bereiche, aber nur die eigenen Vorgänge und nur Mengen. Welche Beträge und Quoten
Agenturen künftig sehen dürfen, ist noch nicht entschieden; die Anwendung kann sie ohne Programmänderung
freischalten.

## 7. Häufige Fragen

| Frage | Antwort |
|---|---|
| Mir fehlt eine Anfrage meiner RD/VD. | Die Zuordnung kommt aus dem Vermittler (VD/RD in den Stammdaten), nicht aus dem Freitext der Anfrage. Bitte die Stammdatenpflege prüfen lassen. |
| Ich sehe „ohne Zuordnung“ unter der Tabelle. | Anfragen ohne Vorversicherung oder ohne Beginn lassen sich keinem Segment zuordnen. Sie stehen dort als eigene Zahl. |
| Warum weicht die Trefferquote von meiner Rechnung ab? | „Keine Rückmeldung“ zählt nicht mit. |
| Kann ich eine Anfrage ändern? | Nein. Wende dich an das Underwriting. |
| Ich sehe keine Beträge. | Als Agentur ist das derzeit so vorgesehen. |

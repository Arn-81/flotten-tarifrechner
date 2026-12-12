# Rollenhandbuch Sanierung und Beitragsanpassung

Für Benutzer mit der Rolle **Sanierung** (`SANIERUNG`). Voraussetzung ist das [Grundhandbuch](grundhandbuch.md).
Der Bereich ersetzt die Access-Anwendung der jährlichen Sanierungs- und Beitragsanpassungsaktion (BAP/iBAP).

**Deine Aufgabe in einem Satz:** Die Aktion eines Jahres von der AKK-Excel über die Vermittler-Mails und deren
Antworten bis zur Übergabe an Bot Sandra steuern.

## 1. Überblick: die sieben Schritte

![Übersicht Sanierung](bilder/20-sanierung-uebersicht.jpg)

Die Startseite **Sanierung** zeigt den Jahresablauf als Kacheln. Die Zahl oben rechts in einer Kachel sagt,
wie viele Maßnahmen dort offen sind. Gelb umrandete Kacheln sind fällig. Oben steht unter **Als Nächstes**
genau ein nächster Schritt; **Weiter** führt dorthin.

| Nr. | Schritt (Leiste oben) | Was passiert |
|---|---|---|
| 1 | **Einlesen** | AKK-Excel prüfen und übernehmen → Maßnahmen entstehen |
| 2 | **Informieren** | Erstinformation: je Vermittler eine Mail mit Excel-Gesamtübersicht aller Kunden dieses Vermittlers |
| 3 | **Nachträge** | Aktionsmail je Rahmenvertrag: Angebot, Alternativen, Nachtrag, Frist |
| 4 | **Antworten** | Antworten der Vermittler in die Maßnahme übernehmen |
| 5 | **Fristen** | Erinnerungen schicken, nach Fristablauf die Folge ausführen |
| 6 | **Entscheiden** | Maßnahmen prüfen und erledigen |
| 7 | **Übergeben** | Entschiedene Maßnahmen an Bot Sandra / Host übergeben |

Rechts in der Leiste: **Alle Maßnahmen** und **Einstellungen**. Darunter auf der Übersicht: Anzahl
Maßnahmen **Nach Aktion** und **Nach Stand**.

## 2. Begriffe der Sanierung

**Maßnahme:** ein Rahmenvertrag in einem Jahr mit einer Aktion. Eindeutig über Rahmenpolice + Jahr + Aktion.

**Aktionen** und was nach Ablauf der Frist ohne Antwort passiert:

| Nr. | Aktion | Mail mit Nachtrag und Frist? | Folge ohne Antwort |
|---|---|---|---|
| 1 | Einführung iBAP-Klausel | ja | Kündigung „keine Rückmeldung“ |
| 2 | Sanierung (iBAP bereits vereinbart) | ja | Kündigung „keine Rückmeldung“ |
| 3 | Sanierung mit Einführung iBAP | ja | Kündigung „keine Rückmeldung“ (Hinweis: die Mail 2026 enthält keinen Kündigungssatz) |
| 4 | Beitragsanpassung (BAP) | nein | Umsetzung wie angeboten |
| 5 | Beitragsanpassung nach iBAP (Klausel vorhanden) | nein | Umsetzung wie angeboten |
| 6 | Sanierung (nur 2023) | nein | keine |
| 7 | Keine Aktion | nein | keine |
| 8 | Umstellung auf Sammelabrechnung | nein | keine |

**Stand** einer Maßnahme:

| Stand | Phase | Bedeutung |
|---|---|---|
| Offen, In Bearbeitung | Vorbereiten | wir sind am Zug |
| Beim Vermittler | Beim Vermittler | Aktionsmail ist raus, wir warten auf Antwort |
| Erledigt | Entschieden | entschieden, wartet auf Bot Sandra |
| Geschlossen | Im Host umgesetzt | Bot Sandra hat umgesetzt (oder von Hand bestätigt) |

## 3. Schritt 1: AKK-Excel einlesen

![Einlesen](bilder/21-sanierung-import.jpg)

1. **Excel-Datei auswählen …** und die Datei der AKK wählen.
2. **Datei prüfen**: zeigt je Zeile, was passieren würde. **Es wird noch nichts gespeichert.**
3. Ergebnis je Zeile prüfen:

| Ergebnis | Bedeutung |
|---|---|
| Neu | Maßnahme wird angelegt (fehlt der Rahmenvertrag, wird er aus VN-Name und Vermittlernummer angelegt) |
| Aktion umstellen | eine Maßnahme „keine Aktion“ oder „Sammelabrechnung“ bekommt die Zielaktion |
| Aktualisieren | bestehende Maßnahme wird geändert |
| Unverändert | nichts zu tun |
| Konflikt | z. B. Maßnahme mit anderer Aktion oder bereits abgeschlossen; wird nicht übernommen |
| Fehler | Zeile ist fehlerhaft (Klartext steht dabei); wird nicht übernommen |

4. **Übernehmen** übernimmt alle Zeilen ohne Fehler und Konflikt.
5. Fehler und Konflikte in der Excel korrigieren und die Datei erneut prüfen und übernehmen.

**Regeln für die Excel:**
* Spalten werden über ihren Namen erkannt (alte Access-Namen und Klartext). Unbekannte Spalten werden gemeldet.
* Leere Zelle = keine Änderung. `#NULL#` = Wert löschen.
* Prozentwerte: 10 = 10 %. Ein Wert zwischen 0 und 1 ohne Prozentformat gilt als Bruch (0,15 → 15 %); das
  steht als Hinweis in der Zeile.
* Im Blatt `00_Hinweise` steht u. a. der **ImportModus**: *Erstimport/Aktionsstart* legt neue Maßnahmen an,
  *Nachpflege* ändert nur bestehende.
* Gibt es mehrere passende Maßnahmen, verlangt der Import die Spalte `MassnahmeID`.

**Vorlage mit Bestand herunterladen** liefert die Excel mit Hinweisen, Auswahllisten und dem aktuellen Bestand.

**Weitere Funktionen → Jahresanlage „keine Aktion“ ausführen** legt für alle aktiven Rahmenverträge ohne
Maßnahme im Jahr eine Maßnahme „keine Aktion“ an. Der AKK-Import stellt sie dann auf die Zielaktion um.

## 4. Maßnahmen prüfen und bearbeiten

**Alle Maßnahmen** zeigt die Liste mit Filtern *In Vorbereitung*, *Beim Vermittler*, *Antwort liegt vor*,
*Entschieden*, *Kündigungen* und einer Suche nach Rahmenpolice, Kunde oder Vermittler. Ein Klick öffnet die
Maßnahme.

![Alle Maßnahmen](bilder/23-sanierung-liste.jpg)

![Maßnahme](bilder/24-sanierung-massnahme.jpg)

Die Maßnahme hat oben eine Phasenleiste (*Vorbereiten → Beim Vermittler → Entschieden → Im Host umgesetzt*)
und folgende Bereiche:

* **Allgemein:** Vermittler, Hauptfälligkeit, **Umsetzung zum** (Tag und Monat müssen zur Hauptfälligkeit
  passen), **Sachbearbeitung**, **Signatur der Mail** (persönlich oder Team Flottensanierung), *Umstellung auf
  Sammelabrechnung*, *Versand über Vermittler*.
* **Sanierung / BAP:** Maßnahme (aus der Auswahlliste) *oder* Begründung, warum nicht; Zuschlag %,
  Selbstbeteiligungen, Ersparnis, Schadenrückkauf, Gewinnbeteiligung, Bemerkung.
* **Alternativen für den Kunden:** **Alternative hinzufügen** legt eine Zeile mit Zuschlag, SB und Ersparnis an;
  das Ergebnis rechnet die Anwendung.
* **Schadenverlauf (Renta):** JBB, verdienter Beitrag, Schadenaufwand und -quote (1 Jahr, mehrjährig),
  Ergebnis bei Storno.
* **Budget und Abweichung:** eingesetztes Budget und Begründung einer Abweichung vom erwarteten Ergebnis.
* Rechts: **Nächster Schritt** mit Mehrbeitrag und Gesamtergebnis, **Mails**, **Verlauf und Bemerkungen**.

Änderungen speicherst du mit **Änderungen speichern** (oder **Verwerfen**). Der Knopf unter **Nächster Schritt**
speichert vorher automatisch.

**Weitere Aktionen** (rechts aufklappen):
* **Kündigen …**: Kündigungsart wählen (Württembergische kündigt: keine Rückmeldung / Kunde widerspricht / ohne
  Angebot; Kunde kündigt selbst). Für eine Kündigung braucht es das Stornoergebnis aus der Renta.
* **Aktion ändern …**: nur solange die Maßnahme *Offen* oder *In Bearbeitung* ist.
* **Wieder öffnen …**: für entschiedene Maßnahmen, mit Begründung. Nicht möglich, solange die Maßnahme beim Bot
  liegt.

**Gründe statt Freitext:** Begründungen wählst du aus Listen. Welche Folgen ein Grund hat (z. B. Kündigung, kein
Bot-Export, Zuschlag Pflicht), ist in den Einstellungen am Grund hinterlegt, nicht am Wortlaut.

## 5. Schritt 2 und 3: Mails an Vermittler

![Vermittler-Mails](bilder/22-sanierung-mails.jpg)

Die Seite **Vermittler-Mails** hat drei Reiter:

| Mail | Wofür |
|---|---|
| **Erstinformation** | Eine Mail je Vermittler mit Excel-Gesamtübersicht aller Kunden dieses Vermittlers in der Aktion. |
| **Aktionsmail mit Nachtrag** | Je Rahmenvertrag: Angebot, Alternativen, Nachtrag und Frist. Nur für Aktionen, die die Zustimmung des Kunden brauchen (Aktion 1 bis 3). |
| **Erinnerung** | Für Maßnahmen beim Vermittler ohne Antwort. Setzt eine neue Frist. |

So gehst du vor:

1. Reiter wählen. Die Liste zeigt die Maßnahmen, die diese Mail bekommen können. Mit **auch die anderen zeigen
   (mit Grund)** siehst du, warum andere fehlen (z. B. Pflichtangaben).
2. Maßnahmen anhaken (Haken im Kopf = alle).
3. **Vorschau für N Auswahl**: Mit `‹` und `›` blätterst du durch jede einzelne Mail und prüfst Empfänger,
   Betreff, Frist, Anlagen und Text.
4. Unten auf **N Mails versenden** klicken (im Testsystem: *als .eml-Datei ablegen* bzw. *an das Test-Postfach
   senden*).
5. Das **Ergebnis** zeigt je Mail ✓ oder ✗ mit Meldung.

Nach der Aktionsmail steht die Maßnahme auf **Beim Vermittler**, mit Frist.

**Anlagen** kommen nach Regeln je Aktion und Jahr: Nachtrag zur Unterschrift (mit oder ohne Gewinnbeteiligung),
Klauseltext, Informationen zum Rahmenvertrag, Schadenverlauf als PDF, Gesamtübersicht als Excel. Fehlt eine
Anlage, wird das im Testbetrieb nur gemeldet; im Echtbetrieb geht die Mail dann nicht hinaus.

**Rückmelde-Link:** Jede Aktionsmail enthält einen persönlichen Link. Darüber antwortet der Vermittler ohne
Anmeldung. Der Link zeigt nur diese eine Maßnahme (Kunde, Angebot, Alternativen) und bietet die Antworten *Kunde stimmt zu*,
*Alternative*, *lehnt ab*, *kündigt selbst* oder *Rückfrage*. Den unterschriebenen Nachtrag schickt der
Vermittler weiterhin per Mail. Die Antwort erscheint an der Maßnahme als „Antwort liegt vor“.

## 6. Schritt 4: Antworten übernehmen

Antworten kommen auf zwei Wegen:

* **Über den Rückmelde-Link** (siehe oben): Sie stehen schon an der Maßnahme.
* **Per Mail oder Telefon:** Maßnahme öffnen → **Antwort des Vermittlers erfassen** → Antwort wählen (bei
  *Alternative* welche), ggf. Text → **Erfassen**.

Danach unter **Nächster Schritt**: **Antwort übernehmen: …**. Das übernimmt die Antwort und erledigt die
Maßnahme. Der Schritt **Antworten** in der Leiste führt direkt zur Liste *Antwort liegt vor*.

Eine **Rückfrage** des Vermittlers entscheidet nichts: Kläre sie und erfasse danach die eigentliche Antwort.

## 7. Schritt 5: Fristen

![Fristen](bilder/25-sanierung-fristen.jpg)

Die Seite zeigt alle Maßnahmen beim Vermittler, gruppiert nach Lage:

| Gruppe | Was du tust |
|---|---|
| **Antwort liegt vor** | Maßnahme öffnen und Antwort übernehmen. |
| **Erinnerung fällig** | Erste Frist ist abgelaufen. **N Erinnerungen vorbereiten** führt zum Reiter *Erinnerung*. |
| **Frist abgelaufen – Folge ausführen** | Auch die Erinnerungsfrist ist abgelaufen. Maßnahmen anhaken → **Folge für N ausführen** → bestätigen. |
| **Frist läuft** | Nichts zu tun. |

Die Folge (siehe Tabelle in Abschnitt 2) wird **nie automatisch** ausgeführt, nur per Knopf für die ausgewählten
Maßnahmen. Danach ist die Maßnahme erledigt. Sie lässt sich wieder öffnen, solange sie nicht beim Bot liegt.

Fristen stellst du in den Einstellungen ein: **Rückmeldefrist (Tage)** und **Frist nach Erinnerung (Tage)**.

## 8. Schritt 6: Entscheiden und erledigen

Maßnahmen ohne Mail an den Vermittler (z. B. BAP, Beitragsanpassung nach iBAP) und alle anderen, die noch
offen sind, erledigst du selbst:

1. Schritt **Entscheiden** öffnet die offenen Maßnahmen.
2. Maßnahme öffnen, Werte prüfen.
3. **Entscheiden und erledigen**. Die Anwendung prüft die Pflichtangaben, danach geht die Maßnahme an Bot
   Sandra.

Typische Pflichtprüfungen:
* Sachbearbeitung muss zugeordnet sein.
* Tag und Monat von „Umsetzung zum“ müssen zur Hauptfälligkeit passen.
* Bei „keine Umsetzung“ darf kein positives Ergebnis stehen.
* Ersparnis KH-SB nur mit KH-Selbstbeteiligung, Ersparnis Kasko-SB nur mit VK- oder TK-Selbstbeteiligung.
* Bei Kündigung keine Sammelabrechnung; das Stornoergebnis aus der Renta muss da sein.

## 9. Schritt 7: An den Host übergeben

![Übergabe an den Host](bilder/26-sanierung-host.jpg)

* Die Tabelle zeigt die **bereiten** Vorgänge. Reihenfolge: Kündigungen zuerst, dann nach Umsetzungstermin.
* Eine Maßnahme wird erst **bereit**, wenn ihr Vorlauf erreicht ist (Einstellung *Vorlauf für Bot Sandra*,
  z. B. 30 Tage vor „Umsetzung zum“). Kündigungen gehen sofort.
* **Nächsten Vorgang bereitstellen** übergibt genau einen Vorgang an Bot Sandra. Solange die vorige Übergabe
  noch nicht abgeholt ist, entsteht kein neuer Vorgang.
* **Rückmeldungen vom Bot:** **Rückmeldungen aus dem Ordner einlesen** bzw. **Rückmeldedatei hochladen …**
  übernimmt die Antworten des Bots. *Erfolgreich* schließt die Maßnahme (Stand *Geschlossen*).
* **Fehler klären:** Bei einem Importfehler des Bots hast du zwei Wege:
  * **Erneut übergeben**: Vorgang verwerfen, Maßnahme ggf. korrigieren; sie erscheint wieder unter „bereit“.
  * **Von Hand umgesetzt**: Du hast die Änderung selbst im Host gemacht. Kurz beschreiben, wie; die Maßnahme
    wird geschlossen.

Technische Einzelheiten (Vorgangsnummer, JSON-Datei) stehen im Bereich **Betrieb** in der Seitenleiste.

## 10. Einstellungen

![Einstellungen](bilder/27-sanierung-einstellungen.jpg)

| Abschnitt | Inhalt |
|---|---|
| **Aktionsrunde** | Bezeichnung, Basis Mehrbeitrag (Jahresbruttobeitrag oder verdienter Beitrag), Hauptfälligkeit im laufenden Jahr ab Monat, Rückmeldefrist, Frist nach Erinnerung, Rückmelde-Postfach, Absender |
| **Vertriebsbudget** | Budgetrahmen je RD/VD bzw. Vertriebsweg für die Kennzahl „Budget und Verwendung“ |
| **Gründe je Aktion** | Gründekatalog mit Merkmalen: Standard, Nicht an den Bot, Zuschlag Pflicht, Aktiv, Kündigung. Die Texte bleiben wie bisher, weil der Host sie so erwartet. |
| **Vorlauf für Bot Sandra** | Je Aktion: Tage vor „Umsetzung zum“ und ob die Regel aktiv ist. Ohne aktive Regel geht die Aktion nicht an den Bot. |

**Aktionsrunde 2027 anlegen** (oben rechts) bereitet das nächste Jahr vor.

## 11. Kennzahlen zur Sanierung

Unter **Kennzahlen → Sanierung** siehst du Stand im Zeitverlauf, Rückmeldequote, Ergebnisse je Aktion, Budget
und Verwendung, Abweichungen, Kündigungen und den Stand bei Bot Sandra. Jede unterstrichene Zahl öffnet die
Maßnahmen dahinter; **Als Excel herunterladen** exportiert alles. Siehe auch
[Rollenhandbuch Kennzahlen](rolle-fuehrung-agentur.md#5-für-interne-benutzer).

## 12. Häufige Meldungen

| Meldung | Lösung |
|---|---|
| Konflikt beim Import | Maßnahme hat eine andere Aktion oder ist abgeschlossen. Aktion in der Maßnahme prüfen oder Zeile aus der Excel nehmen. |
| Unbekannte Spalte | Spaltennamen mit der Vorlage abgleichen. |
| Mehrere passende Maßnahmen, Spalte MassnahmeID fehlt | `MassnahmeID` in der Excel ergänzen. |
| Sachbearbeitung ist nicht zugeordnet | In der Maßnahme unter *Allgemein* eintragen. |
| Tag und Monat von „Umsetzung zum“ müssen zur Hauptfälligkeit passen | Datum korrigieren. |
| Für die Kündigung fehlt das Stornoergebnis aus der Renta | Unter *Schadenverlauf (Renta)* „Ergebnis bei Storno“ eintragen. |
| Maßnahme fehlt in der Mail-Liste | **auch die anderen zeigen (mit Grund)** anhaken und den Grund lesen. |
| Kein neuer Vorgang für den Bot | Die vorige Übergabe ist noch nicht abgeholt, oder der Vorlauf ist nicht erreicht. |

## 13. Auf einen Blick: das Jahr

1. **Einstellungen** prüfen (Fristen, Gründe, Vorlauf), ggf. **Aktionsrunde anlegen**
2. **Einlesen**: AKK-Excel → **Datei prüfen** → **Übernehmen**
3. **Informieren**: Erstinformation an alle Vermittler
4. Maßnahmen prüfen → **Nachträge**: Aktionsmails verschicken
5. **Antworten** übernehmen, sobald sie eingehen
6. **Fristen**: Erinnerungen, danach Folge ausführen
7. **Entscheiden**: übrige Maßnahmen erledigen
8. **Übergeben**: Vorgänge an Bot Sandra, Rückmeldungen einlesen, Fehler klären

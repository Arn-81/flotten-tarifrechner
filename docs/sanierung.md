# Modul Sanierung und Beitragsanpassung (BAP / iBAP)

Paket `de.flotte.app.sanierung` in `flotte-app`, Oberfläche unter „Sanierung“ (`webui/src/gesamt/sanierung`).
Es löst die Access-Anwendung der jährlichen Sanierungs- und Beitragsanpassungsaktion ab und nutzt die
vorhandenen Stammdaten (Rahmenverträge, Vermittler), den Postausgang, das Audit-Log und die Anmeldung.
Reporting/Dashboard und der SB-Rechner sind **nicht** Teil dieses Moduls.

## Ablauf

Die Startseite zeigt die Schritte des Jahres mit Zählern und genau einem „nächsten Schritt“:

1. **AKK-Datei einlesen** – Excel aus der AKK hochladen, erst *prüfen* (nichts wird gespeichert), dann
   *übernehmen*. Je Zeile: Neu, Aktion umstellen, Aktualisieren, Unverändert, Konflikt, Fehler – mit Klartext.
   Eine leere Vorlage mit Hinweisen und Auswahllisten gibt es als Download.
2. **Maßnahmen prüfen** – Liste mit Filter, Detail mit Kennzahlen, Gründen (Auswahllisten statt Freitext),
   Angebot und Alternativen, Bemerkungen und Historie. Pflichtprüfung vor dem Versand.
3. **Mails an Vermittler** – Aktionsmail, Erinnerung, Erstinformation. Vorschau vor dem Versand, Anlagen nach
   Regeln (Nachtrag, Klausel, Schadenverlauf als PDF, Gesamtübersicht als Excel). Ausgang wie bisher als `.eml`.
4. **Rückmeldungen** – die Sachbearbeitung trägt die Antwort ein (Zustimmung, Alternative, Ablehnung, Kündigung
   durch Vermittler …), oder der Vermittler antwortet selbst über den Link in der Mail (siehe unten).
5. **Fristen** – nach Ablauf der Rückmeldefrist zeigt die Seite, was je Maßnahme fällig ist (Rückmeldung
   übernehmen, Erinnerung senden, Folge ausführen) und führt die Folge nach Regel aus (Annahme A-SAN-01).
6. **Export für Bot Sandra / Host** – nächster Auftrag als `BotExport_<Bot>.json` im bisherigen Format oder per
   REST, Rückmeldungen des Bots einlesen, Aufträge als erledigt markieren oder verwerfen.
7. **Einstellungen** – Aktionsrunde je Jahr (Fristen, Texte, Schwellen), Gründekatalog, Bot-Regeln, neues Jahr.

## Datenmodell (Flyway `V2__sanierung.sql`)

| Tabelle | Inhalt | Access-Vorbild |
|---|---|---|
| `aktionsrunde` | Parameter je Jahr (Fristen, Mailtermine, Bot, Schwellen) | `AdminParameter`, `tblMailtermine…` |
| `sanierung_grund` | Gründekatalog je Jahr/Aktion/Bereich mit **strukturierten Merkmalen** | `tblGruende…` |
| `massnahme` | eine Maßnahme je Rahmenvertrag, Jahr und Aktion, Kennzahlen, Rückmeldung, Status | `tblSanierung` |
| `massnahme_variante` | Angebot und Alternativen (Zuschlag, SB, Ersparnis) | Alternativen-Felder |
| `massnahme_historie`, `massnahme_bemerkung` | Statuswechsel, Bemerkungen | `tblHistorie`, Bemerkungsfelder |
| `massnahme_mail` | versandte Mails mit Art, Zeitpunkt, Nachricht | Versandkennzeichen |
| `bot_exportregel`, `hostauftrag` | Regeln je Aktion, Aufträge mit Status und JSON | `AdminBotParameter`, Exportordner |

* **Eindeutigkeit:** In den Altdaten ist eine Maßnahme erst über **Rahmenpolice + Jahr + Aktion** eindeutig,
  und es gibt doppelte Maßnahmen. Das Schema erlaubt deshalb mehrere Maßnahmen je Rahmenvertrag und Jahr (kein
  Unique-Index auf Jahr + Rahmenvertrag). Der Import sucht eine bestehende Maßnahme über Rahmenpolice + Jahr +
  Aktion; gibt es mehrere passende, verlangt er die Spalte `MassnahmeID` statt zu raten.
* **Prozentwerte** stehen überall in Prozentpunkten (10 = 10 %). Der Import liest Prozentformat (`0%`) richtig
  und nimmt einen Wert zwischen 0 und 1 ohne Prozentformat als Bruch (0,15 → 15 %). Das steht als Hinweis in
  der Zeile, damit es sichtbar bleibt.
* **Gründe statt Wortlaut:** In Access steuern Kündigung und Bot-Export über den Text des Grundes (z. B.
  „kein bot“). Hier hat jeder Grund Merkmale: *führt zur Kündigung* (Art), *kein Bot-Export*, *fachlich leer*,
  *Zuschlag Pflicht*. Sie werden beim Anlegen des Katalogs einmal aus dem Text abgeleitet und sind danach in den
  Einstellungen pflegbar. Kein Ablauf hängt mehr am Wortlaut.
* Optimistische Sperre (`version`) auf Maßnahme und Rahmenvertrag; jede Änderung landet in Historie bzw. Audit.

## AKK-Import

* Spalten werden über ihre Namen erkannt (Access-Namen und Klartext, z. B. `SanierungBapZuschlagProzent` oder
  „Zuschlag Sanierung/BAP %“). Unbekannte Spalten werden gemeldet, nicht still ignoriert.
* Parameter im Blatt `00_Hinweise` bzw. `tblImportParameter`: `ImportModus` (Erstimport/Aktionsstart oder
  Nachpflege), `ImportJahr`, `AktionsJahr`, `AllgemeineImportBemerkung`, `JbbEinJahreszahl`.
* Leere Zelle = keine Änderung, `#NULL#` = Wert löschen. Rückmeldetermine je Hauptfälligkeit aus
  `tblMailtermineHauptfaelligkeit`.
* Fehlender Rahmenvertrag wird aus `VnName` + `VermittlerNummer` angelegt.
* Eine bestehende Maßnahme mit anderer Aktion wird nur umgestellt, wenn sie „keine Aktion“ oder
  „Sammelabrechnung“ ist; sonst Konflikt. Abgeschlossene Maßnahmen werden nicht überschrieben.
* „Alle übrigen Verträge“ legt für jeden aktiven Rahmenvertrag ohne Maßnahme „keine Aktion“ an.

## Rückmelde-Link (neu)

Jede Aktionsmail enthält einen persönlichen Link (`#/rueckmeldung/<Token>`). Der Vermittler sieht dort ohne
Anmeldung nur die eigene Maßnahme (Kunde, Angebot, Alternativen) und wählt eine Antwort. Die Antwort steht dann
als Rückmeldung „durch Vermittler“ an der Maßnahme; die Sachbearbeitung übernimmt sie wie gewohnt. Der Token ist
48 Hex-Zeichen lang; ist die Maßnahme entschieden, zeigt der Link nur noch den Stand.

## Schnittstelle zu Bot Sandra / Host

* **Dateiweg wie bisher:** „Nächsten Auftrag erzeugen“ schreibt `BotExport_<Bot>.json` (UTF-8 mit BOM, CRLF,
  Feldreihenfolge wie im Access-Export) in den Exportordner. Solange die vorige Datei noch liegt, wird kein neuer
  Auftrag erzeugt. Rückmeldungen des Bots (`*.json` im Rückmeldeordner) werden eingelesen und danach ins
  Historienverzeichnis verschoben. Ordner unter `flotte.sanierung.bot` in `application.yml`.
* **REST (neu, optional):** Benutzer mit Rolle `BOT`, HTTP Basic:
  `GET /api/bot/naechster` (200 mit JSON bzw. 204 wenn nichts ansteht), `POST /api/bot/rueckmeldung`.
* Reihenfolge: Kündigung durch Versicherer zuerst, dann nach Umsetzungsdatum, dann Aktion 5, dann ID.
  Gesperrt ist eine Maßnahme, solange ein offener Auftrag für sie besteht.
* Rückmeldung „erfolgreich“ schließt die Maßnahme; sonst bleibt sie offen mit Meldung „Import-Fehler“.

## REST `/api/sanierung` (Rolle `SANIERUNG`)

| Methode | Pfad | Zweck |
|---|---|---|
| GET | `/uebersicht?jahr=` | Schritte, Zähler, nächster Schritt |
| GET/PUT | `/massnahmen`, `/massnahmen/{id}` | Liste, Detail, speichern (mit Version) |
| POST | `/massnahmen/{id}/rueckmeldung`, `/uebernehmen`, `/kuendigen`, `/erledigen`, `/oeffnen`, `/bemerkung`, `/aktion` | Bearbeitung |
| POST | `/import/pruefen`, `/import/uebernehmen` | AKK-Datei (multipart `datei`) |
| GET | `/import/vorlage` | Excel-Vorlage |
| POST | `/jahresanlage` | „keine Aktion“ für übrige Verträge |
| GET/POST | `/mails/kandidaten`, `/mails/vorschau`, `/mails/senden`, `/mails/{nachrichtId}/eml` | Mailversand |
| GET/POST | `/fristen`, `/fristen/ausfuehren` | Fristen und Folge |
| GET/POST | `/host`, `/host/naechster`, `/host/rueckmeldungen-einlesen`, `/host/rueckmeldung`, `/host/auftraege/{id}/…` | Bot/Host |
| GET/PUT/POST | `/einstellungen`, `/einstellungen/runde`, `/einstellungen/gruende/{id}`, `/einstellungen/regeln`, `/einstellungen/jahr` | Pflege |

Öffentlich (ohne Anmeldung): `GET/POST /api/oeffentlich/rueckmeldung/{token}`.

## Demo

Beim ersten Start mit Demo-Daten: Aktionsrunde 2026, Gründekatalog, Bot-Regeln und fünf **erfundene**
Rahmenverträge (`Demo Logistik GmbH`, `Demo Gartenbau Beispiel KG`, `Demo Pflegedienst Sonnenschein e.V.`,
`Demo Bauunternehmen Muster AG`, `Demo Backstube Beispiel GmbH`) mit je einer Maßnahme. Anmeldung `uw1` oder
`sv1` / `flotte123` (Rolle `SANIERUNG`), Bot-Benutzer `sandra` / `flotte123` (Rolle `BOT`). Es sind keine Daten
aus den Access-Datenbanken im Repository; Mailadressen sind Platzhalter unter `flotte.test`.

## Annahmen (bitte im Termin bestätigen)

| Nr. | Annahme |
|---|---|
| A-SAN-01 | **Folge nach Fristablauf** ohne Rückmeldung: Aktion 1, 2, 3 → Kündigung „keine Rückmeldung“; Aktion 4, 5 → Umsetzung wie angeboten; Aktion 6, 7, 8 → keine Folge. Für Aktion 3 enthält die Mail 2026 keinen Kündigungssatz; die Fristseite weist darauf hin. Die Folge wird nie automatisch, sondern per Knopf für die ausgewählten Maßnahmen ausgeführt. |
| A-SAN-02 | Bei Aktionen, die eine Zustimmung brauchen, ist nach Fristablauf zuerst eine Erinnerung fällig; die Folge kommt erst nach Ablauf der Erinnerungsfrist. |
| A-SAN-03 | Eine **inaktive Bot-Regel** heißt: kein Vorlauf, die Maßnahme wird für den Bot nicht exportiert. |
| A-SAN-04 | **Sperre** für den Bot = offener Hostauftrag zur Maßnahme. |
| A-SAN-05 | **Vertriebsweg** im Export: Wert aus dem Bestand (`vertriebswegBestand`), sonst Makler → „Makler“, Außendienst → „WV Stamm-Orga“. |
| A-SAN-06 | Der **Rückmelde-Link** für Vermittler ist neu und ergänzt die Mail; die Übernahme bleibt bei der Sachbearbeitung. |
| A-SAN-07 | Import-Modus **Nachpflege** ändert nur bestehende Maßnahmen und legt keine neuen an. |
| A-SAN-08 | Prozentwerte zwischen 0 und 1 ohne Prozentformat sind Brüche (0,15 = 15 %). |
| A-SAN-09 | Eindeutig ist eine Maßnahme über Rahmenpolice + Jahr + Aktion; mehrere Maßnahmen je Rahmenpolice und Jahr sind erlaubt. |

## Offene Punkte

* **Datenmigration** der Altjahre (inkl. der 103 doppelten Maßnahmen und uneinheitlicher Prozentwerte) ist nicht
  Teil dieses Moduls; das Schema und der Import sind darauf vorbereitet.
* Blatt „Alternativen“ der AKK-Datei wird nicht importiert; Alternativen werden in der Maßnahme gepflegt.
* Sonderexport, Vertriebsbudget, Datenlage-Auswertung und Reporting sind nicht gebaut.
* Echte Anlagen (Nachtrag, Klauseltext, Flyer) müssen im Anlagenordner liegen; im Modus `ECHT` blockiert der
  Versand, wenn eine Pflichtanlage fehlt.

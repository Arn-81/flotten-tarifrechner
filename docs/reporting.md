# Reporting und Dashboards

Bereich **Kennzahlen** der Gesamtanwendung (`#/kennzahlen`, Paket `de.flotte.app.reporting`). Er bildet die
Auswertungen aus Access nach und erweitert sie:

* **Anfragen und Angebote** nach REP-01 (`modAuswertung.GetKennzahlen`, Excel „Flottenberechnungen - Auswertung“
  und VD-RD-Bericht).
* **Sanierung** nach REP-02 (`modReporting`, Excel „Reporting Sanierung iBAP“ mit Übersicht, Budget,
  Abweichungsanalyse, Statuszeitreihe, BOT).

**Rein additiv:** Der heutige Weg (Access erzeugt Excel, manueller Upload ins Intranet) bleibt unverändert.
Nichts daran wurde angefasst.

## Sichten und Rechte

| Wer | Rolle | Sieht | Filter |
|---|---|---|---|
| Zentrale (Underwriting, Sachbearbeitung, Admin) | alle internen Rollen | alles; Sanierung nur mit `SANIERUNG` oder `ADMIN` | Jahr, RD/VD, Vertriebsweg, Aktion |
| Führungskraft RD/VD | `FUEHRUNG` + RD/VD am Benutzer | nur Vorgänge der eigenen RD/VD; beim Budget nur das eigene RD-/VD-Budget (wie die Einzeldateien des heutigen Reportings) | Jahr, Vertriebsweg, Aktion |
| Agentur | `AGENTUR` + Vermittler am Benutzer | nur eigene Anfragen und Sanierungsfälle, nur Mengen (siehe Annahme A-REP-01) | Jahr, Aktion |

* Die Einschränkung entsteht immer auf dem Server (`SichtDienst`, `Maskierung`). Ein Parameter wie `rdvd=` oder
  `ansichtAls=` kann sie nicht aufheben.
* `FUEHRUNG` und `AGENTUR` sind reine Dashboard-Rollen: Sie lassen sich nicht mit anderen Rollen kombinieren, und
  alle Schnittstellen außer `/api/dashboard/**` und `/api/sitzung` antworten mit 403.
* **Ansicht testen als:** Interne Benutzer können die Kennzahlen so ansehen, wie eine Führungskraft oder Agentur sie
  sieht. Das ersetzt bis zum Firmen-Login den echten Agentur-Login (nicht im Umfang). Die Testansicht zeigt nie mehr,
  als der Benutzer selbst sehen darf.
* Benutzer `FUEHRUNG`/`AGENTUR` werden unter **Benutzer** angelegt (Felder „RD / VD“ und „Agentur / Vermittler“).

## Kennzahlen Anfragen und Angebote

Grundlage: Anfragen mit Eingangsdatum im gewählten Jahr („alle Jahre“ = ohne Einschränkung).

| Kennzahl | Definition |
|---|---|
| Status-Matrix | Anzahl und Summe Angebotspreis je Statusgruppe × Segment (Neugeschäft / Umstellungsangebot WV Bestand) × Beginn (unterjährig / 01.01.). Zeilen und Spalten wie die Access-Auswertung. |
| Segment | ANB-10: Vorversicherung enthält „wuertt“, „württ“ oder „w.v.“ → Umstellung, sonst Neugeschäft. |
| Beginn | 01.01. → Jahresbeginn, sonst unterjährig. |
| ohne Zuordnung | Anfragen ohne Vorversicherung oder Beginn. Access lässt sie weg; hier stehen sie als eigene Zahl unter der Tabelle. |
| Trefferquote | angenommen ÷ (angenommen + nicht angenommen). „Keine Rückmeldung“ zählt nicht mit. |
| Durchlaufzeit | Median der Tage vom Eingang bis zur ersten Abgabe eines Angebots. |
| Offene Anfragen nach Fälligkeit | alle Jahre; „Beginn erreicht, Angebot fehlt“ (überfällig), „Beginn in 30 Tagen“, „später“, „Beginn vorbei, Angebot liegt beim Kunden“, „ohne Beginn“. |
| Gewinn/Verlust | abgegebene Angebote nach Segment, Vertriebsweg, Preisband, Flottengröße, Beginn, Branche. |
| Gründe für Absagen | neuer optionaler Grund beim Statuswechsel auf „nicht angenommen“ oder „Abgabe abgelehnt“. |

## Kennzahlen Sanierung

Grundlage: Maßnahmen der Aktionsrunde des gewählten Jahres.

* **Stand und Zeitreihe:** In Vorbereitung (Offen, In Bearbeitung), Beim Vermittler, Entschieden (Erledigt,
  Geschlossen); wöchentlich aus dem Statusverlauf.
* **Rückmeldequote:** Vermittler mit Antwort ÷ angeschriebene Vermittler (Aktionsmail verschickt).
* **Kündigungen** nach Art, **Bot-Status** aus den Hostaufträgen.
* **Budget und Verwendung:** Rahmen je Jahr (Sanierung → Einstellungen → Vertriebsbudget) gegen eingesetztes Budget
  je Maßnahme (Maßnahme → „Budget und Abweichung“). Wie `AdminVertriebsbudget` in Access: RD-/VD-Budget je
  Organisationseinheit, Budget Direktionsbeauftragter je Vertriebsweg.
* **Abweichungsanalyse:** Gesamtergebnis minus ursprüngliche Erwartung der Sparte; Begründungen mit den Access-Gründen
  (Reserveauflösung, Datenlage, Beitragsabsenkung, Einmalzahlung, Mehrbeiträge, Portfoliosanierung, Verschiebung) und
  den eingesetzten Budgets.

## Drilldown und Excel

* Jede Zahl mit Unterstrich und jede Kachel öffnet die Liste der Vorgänge dahinter; interne Benutzer kommen von dort
  in die Anfrage bzw. Maßnahme. Die Liste lässt sich als Excel laden.
* **Als Excel herunterladen** exportiert die ganze Ansicht mit den aktuellen Filtern:
  * Anfragen: Blatt „Auswertung“ im Layout von `modAuswertung` (Titel, Kopfzeilen 2–4, Statuszeilen ab Zeile 5,
    Spalten B–M), „Daten“ mit den Spalten des VD-RD-Berichts, dazu Gewinn/Verlust, Gründe, Offene Anfragen.
  * Sanierung: Übersicht, Je Aktion, Datenbasis, Offene Vorgänge, Statuszeitreihe, Budget, Abweichungsanalyse,
    Abweichungsgründe, Rückmeldungen, BOT.
* Jeder Export wird im Audit-Protokoll vermerkt.

## Annahmen und offene Punkte

* **A-REP-01 (offen für Arn, Q-A8):** Welche Kennzahlen Agenturen sehen dürfen (z. B. Beträge, Quoten,
  Schadenquote), ist nicht entschieden. Bis dahin sehen Agenturen nur eigene Vorgänge und Mengen, keine Beträge,
  keine Quoten, keine Absagegründe, kein Budget. Freischalten ohne Codeänderung:
  `flotte.reporting.agentur.betraege` und `flotte.reporting.agentur.quoten` in `application.yml`.
* **A-REP-02:** Ein Agentur-Benutzer gehört zu genau einem Vermittler.
* **A-REP-03:** Vertriebsweg und RD/VD kommen aus den Vermittler-Stammdaten (nicht aus dem Freitext der Anfrage).
* **A-REP-04:** Das Sanierungs-Dashboard sehen intern nur `SANIERUNG`/`ADMIN`; Führungskräfte und Agenturen sehen
  ihre eigenen Sanierungsfälle.
* Demo-Daten (`flotte.start.demo-daten`, abschaltbar mit `flotte.reporting.demo-daten=false`): sechs erfundene
  Vermittler, rund 90 Anfragen, 30 Maßnahmen, Budgets und die Benutzer `rd1` (Führungskraft WV RD Süd), `vd1`
  (Führungskraft Makler VD Mitte), `ag1` (Agentur Sonnenberg), Passwort `flotte123`. Keine Daten aus den Access-DBs.

## Schnittstelle

| Methode | Pfad | Zweck |
|---|---|---|
| GET | `/api/dashboard/sicht` | eigene Sicht, Filterwerte, Optionen „Ansicht testen als“ |
| GET | `/api/dashboard/anbahnung` · `/sanierung` | Bericht; Parameter `jahr` (0 = alle), `rdvd`, `weg`, `aktion`, `ansichtAls` |
| GET | `…/vorgaenge` | Drilldown; weitere Parameter wählen die Vorgänge (z. B. `status`, `segment`, `beginn`, `stand`) |
| GET | `…/excel` · `…/vorgaenge/excel` | Excel-Export |
| GET/POST/PUT/DELETE | `/api/sanierung/budget[/{id}]` | Vertriebsbudget je Jahr (`SANIERUNG`) |
| GET/POST/DELETE | `/api/sanierung/massnahmen/{id}/budget`, `…/abweichungen` | Budget und Abweichung je Maßnahme |
| GET | `/api/ergebnisgruende` | Absagegründe für den Statuswechsel |

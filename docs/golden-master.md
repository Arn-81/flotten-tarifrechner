# Golden-Master-Verfahren

Ziel: Nachweis, dass der Java-Kern centgenau dasselbe rechnet wie das Excel.

## Referenz erzeugen

`tools/golden/golden.py` öffnet den Rechner in LibreOffice (headless, UNO), schreibt die Eingaben eines Falls
(`tools/golden/faelle/*.json`) in die Blätter und führt die **Original-Makros** aus. Dafür wird eine Kopie von
`Modul1` minimal angepasst; jede Anpassung bildet Excel-Verhalten nach, das LibreOffice anders umsetzt:

| Anpassung | Grund |
|---|---|
| Sortierung `SortierenWKZ` durch `HarnessSort` ersetzt | LibreOffice kennt das Excel-Sort-Objekt nicht; Excel-Regeln (Zahlen vor Text, leere zuletzt, ohne Groß-/Kleinschreibung, stabil) nachgebildet |
| `MsgBox` → `HMsgBox` | protokolliert Texte; Ja/Nein wie die Standard-Bestätigungen (violett = „Nein“, sonst „Ja“) |
| `IsNumeric/IsEmpty/Trim…(Cells(..))` → `(Cells(..).Value)` | Excel wertet die Standardeigenschaft aus, LibreOffice nicht |
| Datums- und `IsDate`-Hilfen, `End(xlDown)`, `Max/Min` | API-Unterschiede |
| Schutz-Aufrufe entfernt, alle Blätter sichtbar | LibreOffice kann ausgeblendete Blätter nicht aktivieren |
| Benutzer-ID-Listen und Kennwort durch Testfall-Flags ersetzt | keine IDs/Kennwörter im Repository |
| Kunden-Ausgabe (Output-Blätter, neue Arbeitsmappe) übersprungen, Ergebnis protokolliert | Phase 2 |

Der Ablauf folgt der Oberfläche: Makro für die Fahrzeuge erst nach erfolgreicher Gesamt-Prüfung, Tableau-Prüfung bei
nicht konstanter Struktur, Volumen-Kontrolle nur nach Weiterleitung.

Aufruf (LibreOffice muss mit `--accept=socket,host=localhost,port=2002;urp;` laufen):

```bash
cd tools/golden && python3 golden.py <rechner.xlsm> faelle/<fall>.json <fall>.erwartet.json
```

Die Excel-Datei liegt nicht im Repository.

## Vergleich

`GoldenMasterTest` rechnet jeden Fall unter `tarifkern/src/test/resources/golden/` mit dem Java-Kern und vergleicht
Fahrzeugzeilen A–V, Summen, Istgröße, Rahmenpolice, Durchschnitts-SB, Stempel, Credibility, Angebotstabelle,
Zellfarben, Meldungstexte (Reihenfolge) und Status.

## Fälle (anonymisiert)

| Fall | Inhalt |
|---|---|
| f01 | Mittelflotte Handwerk, Plausibilitätsfrage, Rahmenpolice-Abweichung |
| f02 | Großflotte Kurier, Zuschlag, Agenturrabatt, Wachstum, Sfv, Gefahrgut |
| f03 | Mittelflotte, fehlende Fahrzeugmerkmale (Fehlerfall) |
| f04 | SB manuell, abweichende Durchschnitts-SB, Schäden nur gesamt |
| f05 | Gesamt-Flotte fehlerhaft (PLZ, Schadenanzahl) |
| f06 | Fahrzeugzeilen fehlerhaft (Segment, Saison, Bus ohne Plätze) |
| f07 | Fahrzeugnachlass ohne Berechtigung |
| f08 | Underwriter, erweiterte Version, Honorarmakler-Nachlass, Saison, Typklassen, Fahrzeugnachlass |
| f09 | Fahrzeugzuschlag über Grenze |
| f10 | Supervisor, hoher Nachlass, Großflotte |
| f11 | Bestands-Struktur nicht konstant, ein Tableau |
| f12 | Großflotte, Tableau je Jahr |
| f13 | Tableau widersprüchlich |
| f14 | Neugründung |
| f15 | Migrationsnachlässe |

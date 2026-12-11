# Architektur

## Grundidee

Der Rechner wird nicht fachlich „neu erfunden“, sondern ausführbar nachgebildet:

1. **Tarifdaten** (`tarifkern/src/main/resources/tarifdaten/FT2026-V01.json.gz`): alle rechenrelevanten Blätter des
   Excel (Faktortabellen, Typklassen, PLZ, Rechen-Tableau, Angebotsblätter …) mit Werten *und* Formeln, die
   Niveau-Parameter aus den VBA-Konstanten und die Dropdown-Listen. Erzeugt mit `tools/tarifdaten/extract_tarifdaten.py`,
   inklusive SHA-256 der Quelldatei. Eine neue Tarifversion ist eine neue Datei, kein Code.
2. **Virtuelle Arbeitsmappe** (`mappe`): unveränderliche Vorlage je Blatt plus Schreibschicht je Berechnung.
3. **Formel-Engine** (`formel`): Parser und Auswerter für die im Rechner verwendeten Excel-Funktionen, mit Excel-Semantik
   (ROUND kaufmännisch auf 15 Stellen, Fehlerwerte, Vergleichsregeln). Formeln werden bei Bedarf berechnet; jede
   Schreiboperation verwirft den Zwischenspeicher.
4. **VBA-Port** (`rechner`): `Modul1` wörtlich nach Java übertragen, mit den Original-Bezeichnern. VBA-Eigenheiten sind
   nachgebildet (Banker's Rounding in `Round`/`CLng`/`CInt`, Variant-Vergleiche, `Single` bei SBCode, lokale Variablen,
   die über Schleifendurchläufe erhalten bleiben). `Exit Sub` wird als Ausgang (`Ausgang`) gemeldet.
5. **Fachliche API** (`api`): `Flottenanfrage` (typisiert) → `FeldKatalog` → Zellbelegung; `Ergebnis` mit Status, Befunden
   (Zellfarben), Meldungen, Beiträgen, Angebotstabelle, Volumen-Kontrolle.

Dialoge des Originals (MsgBox) werden zu `Meldung`en; Ja/Nein-Fragen beantwortet ein `Antwortgeber` aus den
`Bestaetigungen`. Damit ist der Kern frei von UI.

## Ablauf (wie die Navigation im Excel)

`RechenLauf`: Gesamt-Flotte prüfen → bei nicht konstanter Bestands-Struktur Tableau bzw. Tableaus prüfen →
`Ergänzen_Prüfen` → ggf. Volumen-Kontrolle bestätigen und erneut rechnen.

## Service und Oberfläche

* `tarifkern-service`: dünne REST-Schicht, keine Rechenlogik. Rollen aus der Konfiguration werden in eine
  `Berechtigung` übersetzt.
* `webui`: Formulare aus dem Feldkatalog (Beschriftungen, Hinweise und Auswahllisten aus dem Excel), Fahrzeugtabelle,
  Bestands-Struktur/Migration, Dialoge für die Rückfragen, Ergebnisansicht. Befunde färben die Felder wie im Excel.

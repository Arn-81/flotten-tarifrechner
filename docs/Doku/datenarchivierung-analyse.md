# Analyse: Datenbestand ausmisten und archivieren

Stand: 13.12.2026 · Autor: Arn · Status: **Vorschlag, nicht umgesetzt**

Etwa zwei Drittel der Datenbank werden im Alltag nicht gebraucht. Die Analyse hat nichts verändert. Gelesen wurde eine Kopie der Sicherung vom 12.12.2026, 13:00 Uhr, weil die Live-Datei gesperrt ist, solange die App läuft. Die Mengen stimmen mit dem Migrationsbericht überein.

## Größe

Die Datei ist 683 MB groß, enthält aber nur rund 233 MB Daten.

| Bereich | Größe | Bemerkung |
| --- | ---: | --- |
| Fachdaten | 76 MB | |
| Archiv-Rohtabellen (Schema `archiv`) | 113 MB | 44 Tabellen |
| Migrationsprotokoll (Schema `mig`) | 44 MB | allein `mig.schluessel` hat 461.289 Zeilen |
| Leerraum | ca. 450 MB | wird erst durch Verdichten frei |

## Was wirklich gebraucht wird

| Bestand | Befund |
| --- | --- |
| **Vermittler** | Nur 4.275 von 129.291 (3,3 %) hängen an einer Anfrage oder einem Rahmenvertrag. 79.535 sind weder aktiv noch verknüpft, 45.497 sind aktiv, aber ohne Bezug. |
| **Anfragen** | 6.655 von 11.639 (57 %) stammen aus 2022 bis 2024 und sind fast alle abgeschlossen. Nur 23 Altfälle stehen noch auf „Angebot abgegeben“ oder „Eingegangen“. |
| **Maßnahmen** | Von 32.405 sind nur 52 offen, alle aus 2026. 2023 und 2024 umfassen 14.128 erledigte Maßnahmen. 9.349 Rahmenverträge haben aber Maßnahmen aus mehreren Jahren, deshalb sollte die Historie lesbar bleiben. |
| **Rahmenverträge** | 3.967 von 16.689 haben weder eine Anfrage noch eine Maßnahme. 3.311 sind schon vor 2025 storniert. |
| **Hostaufträge (Bot)** | 30.971 Aufträge, davon nur 480 offen. Die gespeicherten JSON-Inhalte aus 2026 belegen allein 21 MB. |
| **Änderungsprotokoll** | 44.044 von 114.486 Einträgen (38 %) sind reine „Migriert“-Vermerke, einer je Anfrage und Maßnahme, ohne Feldinhalt. |

## Vorschlag in drei Stufen

1. **Technisch, ohne Risiko für die Fachlichkeit:** Nach dem Cut-over die Schemata `archiv` und `mig` in eine eigene, schreibgeschützte Archivdatei verschieben und die Datenbank verdichten. Das bringt etwa 683 MB auf unter 80 MB. Die 44.044 „Migriert“-Vermerke durch eine Kennzeichnung am Datensatz ersetzen.
2. **Stammdaten:** Die 79.535 inaktiven, unverknüpften Vermittler kommen ins Archiv. Die aktiven ohne Bezug bleiben als Nachschlagebestand für neue Anfragen. Stornierte Rahmenverträge ohne Bezug kommen ebenfalls ins Archiv.
3. **Bewegungsdaten mit der Regel „laufendes Jahr + Vorjahr aktiv“:** Anfragen und Maßnahmen aus 2022 bis 2024 werden schreibgeschützt und in der Liste ausgeblendet, sind in der Detailansicht aber weiter abrufbar. Vorher werden die 23 offenen Altfälle bereinigt. Bei Hostaufträgen wird der JSON-Inhalt nach 90 Tagen gelöscht, der Status bleibt erhalten.

```mermaid
flowchart LR
  DB["Datenbank heute<br/>683 MB"] --> S1["Stufe 1<br/>archiv + mig auslagern,<br/>verdichten"]
  S1 --> K["Kern unter 80 MB"]
  S1 --> A[("Archivdatei<br/>schreibgeschützt")]
  K --> S2["Stufe 2<br/>Stammdaten ohne Bezug<br/>ins Archiv"]
  S2 --> S3["Stufe 3<br/>laufendes Jahr + Vorjahr aktiv,<br/>Ältere nur lesend"]
  S2 --> A
```

## Felder

Echte Leichen gibt es kaum. `vermittler.anrede` ist nur 23-mal befüllt, `massnahme.mitwirker_nr` nur 34-mal. Die leeren Rückmeldefelder und `ergebnis_grund` gehören zu neuen Funktionen der App und sollten bleiben.

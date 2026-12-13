# Flottenanwendung – Fachliches Reengineering

**Heutige Lösung (Access, Excel, VBA), neue Flotten-App und offene Punkte**
Stand: 13.12.2026 · Grundlage: alle Dateien im Projektordner (nur lesend ausgewertet)

> **Lesehinweis zur Belegung**
> - **[B]** = belegt aus Code, Tabellen oder Dateien. Die Quelle steht dahinter (Datei › Modul/Tabelle › Prozedur bzw. Zeile).
> - **[A]** = abgeleitet bzw. interpretiert. Plausibel, aber nicht direkt im Code nachgewiesen.
> - **[F]** = Angabe des Fachbereichs (Begleittext von Arn vom 11.12.2026).
>
> Personenbezogene Daten (Kunden-, Vermittler-, Mitarbeiternamen, User-IDs, Mailadressen) werden in diesem Dokument bewusst **nicht** zitiert. Beispiele sind anonymisiert.

---

## Inhalt

- Stand der Umsetzung
- **Teil A · Heutige Lösung (Access / Excel):** A1 Überblick · A2 Systemlandkarte · A3 Schnittstellen · A4 Datenmodell (Ist) · A5 Prozesse (Ist) · A6 Regelkatalog · A7 Hardcodings · A8 Schwachstellen · A9 Mengengerüst
- **Teil B · Neue Lösung (Flotten-App):** B1 Was gebaut ist · B2 Zielbild und Domänenmodell · B3 Technik · B4 Rollen und Audit · B5 Abläufe · B6 Migration und Ablösung · B7 Qualität · B8 Gelöste Schwachstellen
- **Teil C · Offen: fertigbauen und optimieren:** C1 Muss vor dem Echtbetrieb · C2 Optimierungen danach · C3 Archivierung · C4 Fragen an den Fachbereich · C5 Annahmen · C6 Was wir selbst nachziehen
- Anhang: Methodik

---

## Stand der Umsetzung (13.12.2026, abends)

| Schritt | Stand |
|---|---|
| 1 Tarifkern und Angebotsstrecke | **Fertig, im Hauptstand** (PR 1). 1:1-Nachbau als Java-Rechenkern, 15 anonymisierte Testfälle centgenau wie das Excel. Login/Rollen, PostgreSQL, Stammdaten, Anfrage, Rechnen, Alternativangebote, Angebots-PDF, Angebotsmail (vorerst .eml). |
| 2 Sanierung und Beitragsanpassung | **Fertig, im Hauptstand** (PR 2). AKK-Import mit Vorschau, Gründe-Katalog mit Merkmalen statt Textsuche (behebt W-02), Ergebnisrechnung, Pflichtprüfung, Vermittler-Mails (.eml), Fristen, Export an Bot Sandra im bisherigen Format, Rückmeldungen vom Host. |
| 3 Reporting, Dashboards, Oberfläche | **Fertig, im Hauptstand** (PR 3 und PR 4). Kennzahlen mit Rollenrechten, Drilldown, Excel-Export und Budgetpflege, zusätzlich zum Intranet-Weg. Neue Oberfläche mit Seitenleiste, technische Details unter „Betrieb“, Statusnamen unverändert. |
| 4 Migration, Tempo, Bedienung | **Fertig, im Hauptstand** (PR 5 und PR 6), alle 46 Tests grün. Migration Variante C im Probelauf auf dem Arbeitsplatzrechner: alle Zählungen und Summen stimmen. Ladezeiten: Vermittlerliste 66 s → 0,3 s, Rahmenverträge 6,3 s → 0,1 s, Kennzahlen 2,8 s → 0,2 s; Suchfelder für Vermittler, Versionsanzeige, klarere Seitenleiste. |
| Ebenfalls in PR 6 | Bedienung Tarifrechner: „Neue Rechnung …“ (Anfrage, neue Anfrage oder Proberechnung), „Als Angebot speichern …“, Kontext-Kopfzeile mit Speicherhinweis, „Rechnen“ in der Anfrageliste, umbenannter Export/Import; „Anwendung beenden“ unter Betrieb. Ergebnisse unverändert. Anleitung für die echte Datenübernahme: `Reengineering/Migration/Anleitung_saubere_Migration_Echtdaten.md`. |
| 5 Design, Handbuch, Anfragenliste | **Fertig, im Hauptstand** (PR 7 bis PR 13), alle 47 Tests grün. Apple-Design mit Dark Mode und Diagramme im gleichen Stil (PR 7 und 8). Benutzerhandbuch: Grundhandbuch und sechs Rollenhandbücher mit Bildschirmfotos, als Markdown und als Word mit echtem Inhaltsverzeichnis (PR 10 bis 12). Anfragenliste nach Arbeit gegliedert: In Arbeit, Warten auf Kunde, Abgeschlossen, Schalter „Nur meine“, seitenweise geladen (PR 13). Ergebnisse unverändert. „Nächsten Vorgang bereitstellen“ im Host-Schritt: vorher mehrere Minuten Volllast je Klick, jetzt eine Abfrage; der Knopf ist gesperrt, solange er läuft (PR 9). |
| Danach | Sichere Grundkonfiguration (Demo-Benutzer standardmäßig aus), automatische Build-Pipeline, Eingang Bot Ali in der App. Danach Kundenausgabe wie die heutigen Excel-Blätter (braucht 2–3 echte Angebots-PDFs als Vorlage) und SB-Rechner. |
| Entschieden | G-01: Angebotspreis = Netto des Hauptangebots. G-02: Statuswechsel an Pflichtdaten statt fester Reihenfolge; Endstatus nur durch Supervisor mit Begründung wieder öffnen. |
| Zu klären | Migration: Grenze Bot-Import, 480 offene Bot-Vorgänge, Passwörter/Rollen der Benutzer, Nachzählung gegen Produktion, Aufbewahrungsfristen. Außerdem: Lizenz WWType, Statusnamen, Beträge und Sätze für Agenturen, Rolle „Betrieb“, Fristablauf ohne Rückmeldung (Q-A7), AO-Nachlassgrenze. Getestet wurde lokal, noch keine CI. Neu: Archivierung nach dem Cut-over (Vorschlag in drei Stufen, Kap. C3) und Umgang mit den 23 offenen Altfällen 2022–2024. |
| Qualität und Daten | Codequalität (13.12.): Quality Gate nach Sonar-Maßstab bestanden, Sicherheit A, Wartbarkeit A, Zuverlässigkeit B, Java-Abdeckung 79 %, Oberfläche ohne Tests. Datenbestand: 683 MB, davon rund zwei Drittel im Alltag unnötig; nur 4.275 von 129.291 Vermittlern sind verknüpft (Kap. C3). |

---

---

# Teil A · Heutige Lösung (Access / Excel)

Wie die heutige Flottenanwendung aufgebaut ist und arbeitet: Systeme, Daten, Prozesse, Regeln und Schwachstellen.

## A1. Überblick: die drei Säulen

Die heutige „Flottenanwendung“ besteht fachlich aus **drei Säulen**, die über Dateien, Netzlaufwerke, Outlook und zwei Software-Roboter (Bot Ali, Bot Sandra) lose gekoppelt sind:

| Säule | Heutige Umsetzung | Kernaufgabe | Größe |
|---|---|---|---|
| **A. Tarifierung / Angebotsrechnung** | Excel „Rechner Flottentarif 2026“ (xlsm, 26 Blätter, ~8.700 Zeilen VBA, ~4.100 Formeln im Rechen-Tableau) + Excel-Add-in „Flottenangebot_Core.xlam“ (Versand/Ablage) | Beitragsberechnung je Fahrzeug und Sparte (KH, KV, KT, Schutzbrief) inkl. Schadenverlaufs-Credibility, Nachlässe, Angebotsausgabe | 1 Rechenkern, fachlich hochkomplex |
| **B. Anbahnung / Antragsstrecke** | Access „AnbahnungsDB“ (Backend 10 Tabellen, Frontend 12 Formulare, 28 Module, ~27.700 Zeilen VBA) | Erfassen und Nachverfolgen von Angebotsanfragen inkl. Status, Vermittler, Konditionen; Import aus KI-Underwriting (JSON via Bot Ali); Reporting je VD/RD | ~11.600 Angebote seit 2022 |
| **C. Sanierung / Beitragsanpassung (BAP, iBAP)** | Access „BAP-Sanierung“ (Backend 36 Tabellen, Frontend 51 Formulare, 29 Module, ~85.000 Zeilen VBA ohne Dubletten) + „BotSandraExport“ (Robot-Frontend) + zwei Rückmeldemasken | Jährliche Aktionen auf Rahmenverträgen: Import AKK-Liste, Vermittler-Mails, Bearbeitung (Sanierung, iBAP, Kündigung), Export an Bot Sandra → Host, Rückmeldung, umfangreiches Reporting | ~32.400 Maßnahmen (2023–2026) |

**Kernaussagen**

1. **Die Fachlichkeit ist gut rekonstruierbar.** Der jüngere Code ist ausführlich kommentiert (Zweck, Regeln, Änderungshistorie). Die wichtigsten Regeln (Validierung, Exportfähigkeit, Ergebnisberechnung, Import-Semantik) sind in diesem Dokument als Regelkatalog mit Quellen erfasst.
2. **Die Fachlogik steckt zu großen Teilen in UI-Code und Texten.** Beispiele: Berechnung des Sanierungsergebnisses im Formular-Ereignis; fachliche Steuerung über Textvergleiche auf Gründe („kein bot“, „Kündigung durch Württembergische“, „keine Relevanz“); Aktionslogik über Aktionsnamen; jahresbezogene Mail-Module (Mail2024/2025/2026) mit fest codierten Texten.
3. **Mehrbenutzerbetrieb ist nachgerüstet, nicht eingebaut.** Frontend-Kopie pro Benutzer, eigene Sperrtabelle (BotSperreAktiv), Heartbeat-Sessions, Umgebungserkennung über Dateipfade. Das funktioniert, ist aber fragil.
4. **Rollen sind teilweise fest im Code verdrahtet** (z. B. Underwriter-Liste mit User-IDs im Tarifrechner, Maximal-Nachlässe je „Version“/Kennwort).
5. **Beide Datenbanken teilen dieselben Stammdaten** (Vermittler, Rahmenpolicen, Benutzer), pflegen sie aber getrennt. Eine Zusammenführung zu **einer Anwendung** ist fachlich sinnvoll [F] und technisch naheliegend.
6. **Größter fachlicher Brocken ist der Tarifrechner.** Seine Tarifformel und Faktorlogik müssen 1:1 als versionierter, testbarer Rechenkern nachgebaut werden. Empfehlung: Rechenkern als eigenständiger Service mit Regressionstests gegen den Excel-Rechner (Golden-Master-Tests).

## A2. Systemlandkarte und Bestandsinventar

### A2.1 Systemlandkarte (Ist)

```mermaid
flowchart LR
  subgraph Extern
    KI[KI im Underwriting]
    AKK[AKK: jährliche Excel-Liste Rahmenverträge]
    VST[Vermittlerstammdaten Excel monatlich]
    RPX[Rahmenpolicen-Bestand Excel]
    HOST[(Host-System Kfz)]
    VM[Agenturen / Makler]
    INTRA[Intranet Ordner mit Berechtigungen]
  end

  subgraph A[Säule A: Tarifierung]
    RECH[Excel Rechner Flottentarif 2026 .xlsm]
    CORE[Add-in Flottenangebot_Core.xlam]
    LW[(Netzlaufwerk Angebote + DB-Importkopien)]
  end

  subgraph B[Säule B: Anbahnung]
    ALI[Bot Ali]
    JSONIN[(Ordner ImportBot: JSON, Archiv, Fehler)]
    ANBFE[Access Erfasstool Anbahnung]
    ANBBE[(Access Backend AnbahnungsDB)]
  end

  subgraph C[Säule C: Sanierung / BAP / iBAP]
    BAPFE[Access Erfasstool BAP-Sanierung]
    BAPBE[(Access Backend BAP-Sanierung)]
    SANDRAFE[Access BotSandraExport]
    JSONEX[(Ordner Export / Historie JSON)]
    SANDRA[Bot Sandra]
    KUM[Access KU-Maske / Rückmeldemaske]
  end

  OUT[Outlook]
  XLSREP[Excel-Reportings]

  KI -->|JSON| ALI --> JSONIN --> ANBFE --> ANBBE
  KI -->|befüllt| RECH
  RECH --> CORE
  CORE -->|PDF + Excel| LW
  CORE -->|Mailentwurf + Anlagen| OUT --> VM
  CORE -->|Importkopie| LW -.-> ALI
  VST --> ANBFE
  VST --> BAPFE
  AKK --> BAPFE
  RPX --> BAPFE
  BAPFE <--> BAPBE
  BAPFE -->|Vermittler-Mails| OUT
  SANDRAFE <--> BAPBE
  SANDRAFE -->|Export JSON| JSONEX --> SANDRA --> HOST
  SANDRA -->|Rückmeldung JSON| JSONEX --> SANDRAFE
  KUM --> BAPBE
  ANBFE --> XLSREP
  BAPFE --> XLSREP
  XLSREP -->|manueller Upload| INTRA --> VM
```

[B] für die Access-/Excel-Bausteine, Ordner und Bot-Dateien (Objektinventar Kap. A9). [F] für KI, AKK, Intranet und Agenturen. [A] für die genaue Rolle der Importkopie auf dem Netzlaufwerk (siehe offene Frage Q-A3).

### A2.2 Bestandsinventar (fachlich relevante Dateien)

| Datei / Ordner | Typ | Zweck | Beleg |
|---|---|---|---|
| `Rechner Flottentarif 2026 V01 Sonderversion ohne Passwort.xlsm` | Excel + VBA | Tarifrechner Flotte (Mittel- und Großflotten), Angebotsausgabe | [B] Modul1, Blätter |
| `ExcelMakro/Releases/1.0.x/Flottenangebot_Core.xlam` | Excel-Add-in | Angebotsdatei speichern, PDF-Export, Outlook-Mailentwurf (Makler / Außendienst), Importkopie für Datenbank | [B] Modul `makro_flottenangebot_ki` |
| `ExcelMakro/Releases/1.0.x/Vorlagen/*.htm`, `Dateianhänge/*.pdf` | HTML/PDF | Mailtexte und Standardanlagen (Leistungsübersicht, Bedingungen, Handzettel, SEPA) | [B] |
| `ExcelMakro/makro_flottenangebot_KI.xlam` | Excel-Add-in | Vorgängerversion des Core-Add-ins | [B] |
| `AnbahnungsDB/Start-Anbahnung-DB.accdb` | Access | Starter: kopiert Frontend lokal, öffnet es | [B] Modul `Aufruf` |
| `AnbahnungsDB/Admin/Datenbank/AnbahnungsDBEntwicklung.accdb` | Access Backend | Daten Anbahnung | [B] 10 Tabellen |
| `AnbahnungsDB/Admin/Erfassdatei/…accdb` | Access Frontend | Erfassung, Selektion, Reporting, Admin | [B] |
| `AnbahnungsDB/Admin/ImportBot/…accdb` + `Archiv/`, `Fehler/` | Access Frontend (Bot-Kopie) + Dateiablage | JSON-Import durch Bot Ali (Start per Verknüpfung mit Parameter) | [B] `modImportBOT_*` |
| `AnbahnungsDB/Admin/Import/Gesamt20xx.xlsx`, `ImportLog_*.csv` | Excel/CSV | Altdatenimport der Jahreslisten 2023–2026 | [B] `modImportAltdaten` |
| `AnbahnungsDB/Admin/MailAnhang/Vorlage_*.xlsx` | Excel-Vorlagen | Angebotsliste und VD/RD-Bericht (Dashboard + Pivots) | [B] `modExcelExport*` |
| `DBNeu/Start-DB.accdb`, `Start-KU-Entwicklung.accdb` | Access | Starter (Frontend-Kopie, Umgebungserkennung über Pfad) | [B] Modul `Aufruf` |
| `DBNeu/Admin/Datenbank/BAP-Sanierung_Database-Entwicklung.accdb` | Access Backend | Daten Sanierung/BAP/iBAP, Bot-Steuerung | [B] 36 Tabellen |
| `DBNeu/Admin/Erfassdatei/BAP-Sanierung-Erfasstool…accdb` | Access Frontend | Bearbeitung Maßnahmen, Mails, Selektion, Massenkündigung, Reporting, Admin, Bot-Kontrolle | [B] |
| `DBNeu/Admin/BOTSandra/BotSandraExport.accdb` | Access Frontend (Robot) | Kandidatenauswahl, Sperre, JSON-Export, Rückmeldeimport, Fehler-Mails | [B] `modBotRuntime` |
| `DBNeu/Admin/BOTSandra/Export/`, `Historie/` | JSON | Export an Bot Sandra, Rückmeldungen | [B] |
| `DBNeu/Admin/ErfassmaskeBotRückmeldung.accdb`, `KuMaske/BotSandraKuMaske.accdb` | Access | Manuelle Rückmeldung bzw. erneute Weitergabe an Bot | [B] |
| `DBNeu/Admin/Import/Konzept_Excel_Aktionsimport_Fachbereich.docx` | Word | Konzept Excel-Aktionsimport (Erstimport/Nachpflege) | [B] |
| `DBNeu/Admin/MailAnhang/20xx/Aktion…/*.docx|pdf` | Word/PDF | Anlagen je Aktion und Jahr (Nachtrag zur Unterschrift, Klauseltext, Informationen Rahmenvertrag, Gewinnbeteiligung) | [B] |
| `DBNeu/Admin/MailAnhang/Vorlage_Reporting_Sanierung_iBAP_{Intern,Vertrieb}.xlsx` | Excel-Vorlagen | Reporting Sanierung/iBAP (31 bzw. 18 Blätter) | [B] `modReporting` |
| `…/Archiv/*`, `*_2026120x_*`-Formularkopien, `- Kopie`-Dateien | Altlasten | Sicherungen, Testdateien, Formularkopien | [B] – für den Neubau irrelevant |

## A3. Schnittstellen und Datenflüsse

| ID | Von → Nach | Format / Kanal | Inhalt | Auslöser | Beleg |
|---|---|---|---|---|---|
| IF-01 | KI-Underwriting → Bot Ali → AnbahnungsDB | JSON-Datei je Angebot im Ordner `ImportBot` | Rahmenpolice, Flottenname, Branche, Anzahl Risiken, Versicherungsbeginn, Vorversicherung, VermittlerNr, Angebotspreis, Nachlass/Zuschlag/Closing-Nachlass in %, Bemerkungen, Zuständiger, Weiterleitung KU, Status, Eingangsdatum, Datensatzänderer | Bot startet Import-Frontend per Verknüpfung; Fertig-Signal `ImportBOT_Fertig.json` | [B] JSON-Beispiele, `modImportBOT_JSON/Kern/Dateien` |
| IF-02 | KI-Underwriting → Tarifrechner | Befüllung der Excel-Eingabeblätter | Flottenliste (Fahrzeuge), Gesamt-Flotten-Merkmale, Schadenvergangenheit | KI-Lauf | [F]; Mechanik nicht im Bestand sichtbar (Q-A1) |
| IF-03 | Tarifrechner/Angebotsdatei → Netzlaufwerk | xlsx/xlsm + PDF (Output, Flotte, Angebote, Nettoisiert) | Angebot | Add-in-Aufruf durch Anwender | [B] `ExportiereFlottenangebot` |
| IF-04 | Angebotsdatei → Outlook → Vermittler | Mailentwurf (HTML-Vorlage) + Anlagen | Angebot, Bedingungen, ggf. SEPA-Mandat | Anwender, manueller Versand | [B] `ErzeugeMail` |
| IF-05 | Angebotsdatei → Netzlaufwerk (Importkopie) | Kopie der Angebotsdatei | Daten für Bot Ali (Abschnitt „Angaben für Angebotsdatenbank“ im Blatt Spezifikationen) | Add-in, optional | [B] `SpeichereDatenbankimportKopie`, [A] Weiterverarbeitung |
| IF-06 | Vermittlerstammdaten (Excel) → beide DBs | Excel-Import, Upsert über VermittlerNr | Vermittler inkl. RD/VD, Vertriebsweg, Inkassoart, Maklersammelnummer, Betreuer, Mail | monatlich | [B] `modVertreterdatenimport`, `ImportVertreterstammdaten` |
| IF-07 | Rahmenpolicen-Bestand (Excel) → BAP-DB | Excel-Import | Rahmenpolice, Status, Beginn/Storno, Hauptfälligkeit, iBAP-Klausel ja/nein, VN-Kundennr., Risikozahlen, Vermittler, RD/VD, Servicebereich | jährlich/bei Bedarf | [B] `ImportRahmenpolicen` |
| IF-08 | AKK-Liste → BAP-DB | Excel (Blätter 00_Hinweise, 01_Importdaten, 02_Renta, 03_MailEinstellung, 90_Lookups, 99_ImportPruefung) | Zielaktion je Rahmenpolice, Renta-Kennzahlen, Mail-Einstellungen | jährlich je Aktionsrunde | [B] Konzept-docx, `modAktionsimportExcel`; [F] |
| IF-09 | BAP-DB → Outlook → Vermittler | Mailentwurf je Maßnahme bzw. gruppiert je Vermittler; Anlagen je Aktion/Jahr | Erstinformation, aktionsspezifische Mail, Erinnerung | Sachbearbeitung, Massenmail | [B] `Mail2026`, `MassenMail*`, `MassenMailErstinformation` |
| IF-10 | BAP-DB → Bot Sandra | JSON-Datei je Vorgang (`BotExport_<BotUser>.json`), Feldliste siehe 4.4 | Umsetzungsauftrag für den Host | Bot ruft Robot-Frontend auf, Kandidat wird ermittelt und gesperrt | [B] `modBotRuntime`, Export-JSON |
| IF-11 | Bot Sandra → BAP-DB | JSON-Rückmeldung je Vorgang (Historie) | BotStatus, Host-Rückmeldung, Zeitstempel | nach Bearbeitung im Host | [B] `Bot_ImportiereRueckmeldungen`, Rückmelde-JSON |
| IF-12 | BAP-DB / AnbahnungsDB → Excel-Reportings → Intranet | xlsx aus Vorlagen | Dashboards, Pivots, Detaillisten | manuell | [B] `modReporting`, `modExcelExport*`; [F] Upload ins Intranet |
| IF-13 | Bot/Import → Fehler-Mails | SMTP (ohne Outlook) | Import-, Technik-, „kein Kandidat“-Fehler | automatisch | [B] `modImportBOT_Mail`, `Bot_SendBotMail`, `AdminBotParameter` |

## A4. Datenmodell (Ist) und Wertelisten

### A4.1 Ist-Datenmodell AnbahnungsDB [B]

```mermaid
erDiagram
  tbl_Angebot }o--|| tbl_Vermittler : VermittlerID
  tbl_Angebot }o--|| tbl_Status : AktuellerStatusID
  tbl_Angebot }o--o| tbl_Branche : BrancheID
  tbl_Angebot }o--o| tbl_Vorversicherung : VorversicherungID
  tbl_Angebot }o--o| tbl_Person : ZustaendigePersonID
  tbl_AngebotStatusHistorie }o--|| tbl_Angebot : AngebotID
  tbl_AngebotStatusHistorie }o--|| tbl_Status : StatusID
  tbl_AngebotStatusHistorie }o--|| tbl_Person : StatusVonPersonID
  tbl_PersonRDVD }o--|| tbl_Person : PersonID
  tbl_Aenderungsprotokoll }o--o| tbl_Person : GeaendertVonPersonID
  tbl_Aenderungsprotokoll }o--o| tbl_ImportBOT_Protokoll : ImportBOT_ProtokollID

  tbl_Angebot {
    long AngebotID PK
    text RahmenpolicenNr
    text Flottenname
    long AnzahlFlottenrisiken
    double NachlassProzent
    double ZuschlagProzent
    double ClosingNachlassProzent
    currency Angebotspreis
    date VersBeginnAenderungsdatum
    date WeiterleitungKuAm
    memo BemerkungVeroeffentlicht
    memo BemerkungIntern
    date ErstelltAm
  }
  tbl_Vermittler {
    long VermittlerID PK
    text VermittlerNr
    text RD_VD_LD
    text Vertriebsweg
    text Inkassoart
    text MaklerSammelnummer
  }
  tbl_Person {
    long PersonID PK
    text UserID
    text AngebotRW
    text AdminRW
  }
```

Besonderheiten: Stammdaten-Tabellen haben `GueltigVon/GueltigBis` (zeitliche Gültigkeit). Prozentwerte werden als Dezimalbruch gespeichert (7 % = 0,07). Das Eingangsdatum der Anfrage steht nicht im Angebot, sondern als Statushistorien-Eintrag mit StatusID 1 [B] `modValidierung.Validierung_GetEingangsdatumAnfrage`. Die Tabelle `tbl_ImportBOT_Protokoll` speichert jede Rohdatei vollständig (`Import_Rohdaten`) [B].

### A4.2 Ist-Datenmodell BAP-Sanierung [B]

Zentrale Entität ist die **Maßnahme** (eine Aktion für eine Rahmenpolice in einem Jahr). Fast alle Detailtabellen sind 1:1 oder 1:n an `MassnahmeID` gehängt, Referenzen sind überwiegend **nicht** als Fremdschlüssel deklariert (nur 3 Beziehungen im Backend).

```mermaid
erDiagram
  Massnahme }o--|| AdminAktion : Aktion
  Massnahme }o--|| AdminJahr : Jahr
  Massnahme }o--|| AdminStatus : Status
  Massnahme }o..|| Rahmenpolicen : "Rahmenpolice (Text)"
  Rahmenpolicen }o..|| Vertreterstammdaten : "VermittlerNummer (Text)"
  Vertreterstammdaten ||..o| VertreterMailZusatz : VermittlerNummer
  Massnahme ||--|| MassnahmeAlternativAngebote : "1:1 (4 Alternativen als Spaltenblöcke)"
  Massnahme ||--|| MassnahmeRenta : "1:1"
  Massnahme ||--|| MassnahmeMailEinstellung : "1:1"
  Massnahme ||--o{ MassnahmeMailVersand : "1:n"
  Massnahme ||--o{ MassnahmeBemerkung : "1:n"
  Massnahme ||--o{ MassnahmeStatusHistorie : "1:n"
  Massnahme ||--o{ MassnahmeChangeLog : "1:n"
  Massnahme ||--o{ MassnahmeDatenlage : "1:n"
  Massnahme ||--o{ MassnahmeErgebnisbeeinflussungVertriebsbudget : "1:n"
  Massnahme ||--o{ MassnahmeBotBearbeitung : "1:n"
  Massnahme ||--o{ BotLog : "1:n"
  Massnahme ||--o| BotSperreAktiv : "0..1"
  Massnahme }o--o| AdminSanierungBapGruende : SanierungBapGruende
  Massnahme }o--o| AdminSanierungBapNeinGruende : SanierungBapNeinGruende
  Massnahme }o--o| AdminIbapKlauselGruende : IbapKlauselGruende
  Massnahme }o--o| AdminIbapKlauselNeinGruende : IbapKlauselNeinGruende
  Massnahme }o--o| AdminIbapUmsetzungGruende : IbapUmsetzungGruende
  Massnahme }o--o| AdminIbapUmsetzungNeinGruende : IbapUmsetzungNeinGruende

  Massnahme {
    long MassnahmeID PK
    long Aktion
    long Jahr
    long Status
    bool ZusaetzlicheMassnahme
    text Rahmenpolice
    text SachbearbeiterUserId
    text UwZuordnungUserId
    text MitwirkerNummer
    date UmsetzungZum
    bool Kuendigung
    currency Gesamtergebnis
    double SanierungBapZuschlagProzent
    currency SanierungBapMehrbeitragEuro
    currency SanierungBapSchadenrueckkaufEuro
    currency SanierungBapErsparnisKhSbEuro
    currency SanierungBapErsparnisKaskoSbEuro
    currency SanierungBapKhSbEuro
    currency SanierungBapVollkaskoSbEuro
    currency SanierungBapTeilkaskoSbEuro
    text SanierungBapGewinnbeteiligung
    double IbapUmsetzungZuschlagProzent
    currency IbapUmsetzungMehrbeitragEuro
    date ErledigtTimeStamp
    date ErneuteWeitergabeBot
  }
  MassnahmeRenta {
    double SchadenquoteMehrereJahreProzent
    currency VerdienterBeitragEinJahrEuro
    currency JbbEinJahrEuro
    long ErwartungSparteinProzentUrspruenglich
    currency ErwartungSparteinEuroUrspruenglich
    currency ErgebnisStornoEuro
  }
```

Admin-/Steuerungstabellen: `AdminBotParameter`, `AdminBotExportAktionRegel`, `AdminBotPriorisierung`, `AdminBotSonderexport`, `tbl_AktionswechselMapping`, `AdminVertriebsbudget`, `AdminPfadHilfe`, `AdminAktiveSessions`, `Benutzer` [B].

### A4.3 Wertelisten (fachlich relevant) [B]

**Status Anbahnung** (`tbl_Status`): 1 Angebotsanfrage eingegangen · 2 fehlende Daten angefordert · 3 Angebot abgegeben · 4 Abgabe Angebot abgelehnt (abschließend) · 5 Angebot angenommen (abschließend) · 6 Angebot nicht angenommen (abschließend) · 7 keine Rückmeldung · 8 Datensatz angelegt.

**Branchen**: Transport, Agrar, Handwerk, Leasing, Kurier, Sonstige. **Vorversicherung**: ~97 Versicherer plus „Sonstige“, „Neugründung“, „Diverse“, „Unbekannt“.

**Aktionen BAP-DB** (`AdminAktion`): 1 iBAP-Ankündigung mit Einführung iBAP · 2 Sanierung (iBAP bereits vereinbart) · 3 Sanierung mit Einführung iBAP · 4 BAP · 5 iBAP-Ankündigung (iBAP bereits vereinbart) · 6 Sanierung nur 2023 · 7 keine Aktion · 8 Sammelabrechnung.

**Status Maßnahme** (`AdminStatus`): 1 Offen · 2 in Bearbeitung · 3 Weitergabe an Vertrieb · 4 Erledigt · 5 Geschlossen.

**Gründe-Kataloge** (je Jahr und Aktion gepflegt): Sanierung/BAP-Gründe und Nein-Gründe, iBAP-Klausel-Gründe und Nein-Gründe, iBAP-Umsetzungs-Gründe und Nein-Gründe, Datenlage-Gründe (Datenlage, Reserveauflösung, Portfoliosanierung, Verschoben), Vertriebsbudget-Gründe. `tbl_AktionswechselMapping` legt je Aktion/Jahr den Default-Grund fest.

**Fahrzeugsegmente Tarifrechner** (Blatt „Segmente“): ~35 WKZ-Segmente, z. B. Pkw (112), Miet-Pkw (140), Taxi (150), Lieferwagen Werk-/Güterverkehr (251/261), Lkw (351/359/361/382), Zugmaschinen (401/411), Schlepper (451), Anhänger (532–591), Busse (621/651/661), Sonderfahrzeuge (701–720). Risikosegmente: Pkw, Miet-Pkw & Taxen, Lieferwagen, Lkw, Zugmaschinen, Schlepper, Anhänger & Auflieger, Omnibusse, Sonderfahrzeuge.

### A4.4 Austauschformate [B]

**Import Anbahnung (Bot Ali, JSON)**: `RahmenpolicenNr, Flottenname, Branche, BrancheInfo, AnzahlFlottenrisiken, VersBeginn, Vorversicherung, VermittlerNr, Angebotspreis, NachlassProzent, ZuschlagProzent, ClosingNachlassProzent, BemerkungOeffentlich, BemerkungIntern, UserIDZustaendig, WeiterleitungKU, Status, Eingangsdatum, Datensatzaenderer`. Referenzen werden über Namen aufgelöst (Branche, Vorversicherung, Status als Klartext), Personen über User-ID oder Mail.

**Export Bot Sandra (JSON)**: Kopf `BotVorgangGuid, BotUserId, ExportTimeStamp, MassnahmeID`; Daten `VorgangsID, ErstmaligErledigtInDatenbank, ErneuteWeitergabeAnBOTInDatenbank, BotErledigungTeil1, Jahr, Aktion, VermittlerNr, Servicebereich, BearbeiterInDatenbank, KundenNr, Tarifart, Hauptfaelligkeit, VSNrRahmenpolice1, UmsetzungZum, UmstellungAufSammelabrechnung, KeineUmsetzung, Vertriebsweg, Inkassoart, BegruendungKeineUmsetzungBapSanierung, MassnahmeBapSanierung, ZuschlagBapSanierungProzent, MehrbeitragEuro, KHSB, VollkaskoSB, TeilkaskoSB, BemerkungMassnahmeBapSanierung, BegruendungKeineIBAPKlausel, UmsetzungIBAPKlauselStaffel, BemerkungIBAPKlausel, BegruendungKeineIBAPUmsetzung, MassnahmeIBAPUmsetzung, ZuschlagsatzIBAPProzent, BemerkungIBAPUmsetzung, Gewinnbeteiligung, MitwirkerNummer, Versandweg`.

**Rückmeldung Bot Sandra (JSON)**: `BotVorgangGuid, BotUserId, MassnahmeID, RueckmeldungTimeStamp, BotStatus, BotRueckmeldung, BotErledigungTeil1TimeStamp, BearbeitungBot, Status, Status2, RueckmeldungHost, Rueckmeldung2, EMail, Bot`.

## A5. Prozesse Ende-zu-Ende (Ist)

### A5.1 Anfrage → Angebot → Abschluss (Säule A + B)

```mermaid
sequenceDiagram
  autonumber
  participant VM as Vermittler (AO/Makler)
  participant KI as KI-Underwriting
  participant ALI as Bot Ali
  participant DB as AnbahnungsDB
  participant UW as Underwriter
  participant R as Tarifrechner (Excel)
  participant C as Core-Add-in
  participant OL as Outlook
  VM->>KI: Anfrage (Flottenliste, Schadenverlauf)
  KI->>ALI: JSON (Kopfdaten, Status)
  ALI->>DB: Import (Insert/Update, Statushistorie, Änderungsprotokoll)
  KI->>R: Befüllung Eingabeblätter
  UW->>R: Prüfen & rechnen, Nachlässe, Darstellungen
  R->>R: Ergebnisdatei (Output, Flotte, Angebote, Nettoisiert)
  UW->>C: Flottenangebote_Makler_KI / _AO_KI
  C->>C: Speichern + PDFs (Netzlaufwerk), Importkopie
  C->>OL: Mailentwurf mit Vorlage + Anlagen
  UW->>OL: manueller Versand
  OL->>VM: Angebot
  VM-->>UW: Annahme / Ablehnung / keine Rückmeldung
  UW->>DB: Statuspflege (Formular oder erneuter JSON-Import)
  Note over DB: Status 5 "angenommen" → Weiterleitung KU
```

[B] Schritte 3, 5–10, 13; [F] Schritte 1–2, 4; [A] Rücklauf Schritt 12.

**Statusmodell Anfrage/Angebot (Ist)** [B]

```mermaid
stateDiagram-v2
  [*] --> Eingegangen: Neuanlage (Default StatusID 1)
  Eingegangen --> DatenAngefordert
  DatenAngefordert --> Eingegangen
  Eingegangen --> Abgegeben
  DatenAngefordert --> Abgegeben
  Eingegangen --> AbgabeAbgelehnt
  DatenAngefordert --> AbgabeAbgelehnt
  Abgegeben --> Angenommen
  Abgegeben --> NichtAngenommen
  Abgegeben --> KeineRueckmeldung
  KeineRueckmeldung --> Angenommen
  KeineRueckmeldung --> NichtAngenommen
  AbgabeAbgelehnt --> [*]
  Angenommen --> [*]: Weiterleitung KU
  NichtAngenommen --> [*]
```

Hinweis [A]: Im Code sind keine erlaubten Übergänge erzwungen, nur Pflicht- und Sperrfelder je Zielstatus (Regeln ANB-04 ff.). Die Übergänge oben sind die fachlich plausible Lesart.

### A5.2 Jahresaktion Sanierung / BAP / iBAP (Säule C)

```mermaid
flowchart TD
  S0[Rahmenpolicen-Bestand + Vermittlerstammdaten importieren] --> S1[Jahresmaßnahmen 'keine Aktion' für alle aktiven Rahmenpolicen anlegen]
  S1 --> S2[AKK-Liste / Excel-Aktionsimport: Zielaktion, Renta, Mail-Einstellungen je Rahmenpolice]
  S2 --> S3{Konflikt? andere Aktion vorhanden}
  S3 -- ja --> S3a[Konfliktliste, manuelle Klärung]
  S3 -- nein --> S4[Maßnahme Status Offen]
  S4 --> S5[Erstinformation / aktionsspezifische Mail an Vermittler, Rückmeldefrist]
  S5 --> S6[Status Weitergabe an Vertrieb]
  S6 --> S7{Rückmeldung Vermittler bis Frist?}
  S7 -- nein --> S7a[Erinnerungsmail] --> S7b{weiterhin keine Rückmeldung}
  S7b -- ja --> S8a[Kündigung setzen - einzeln oder Massenkündigung]
  S7 -- ja --> S8[Bearbeitung: Sanierung / BAP / iBAP-Klausel / iBAP-Umsetzung, Alternativen, Ergebnisbeeinflussung, Datenlage]
  S8a --> S9
  S8 --> S9[Pflichtfeld- und Konsistenzprüfung → Status Erledigt, ErledigtTimeStamp]
  S9 --> S10{exportfähig für Bot? Regeln BOT-01..BOT-10}
  S10 -- nein / später --> S10a[zukünftige Freigabe nach Frist]
  S10 -- ja --> S11[Bot Sandra: Kandidat sperren, JSON exportieren]
  S11 --> S12[Host-Umsetzung durch Bot]
  S12 --> S13[Rückmeldung importieren, Sperre aufheben]
  S13 --> S14{Fehler?}
  S14 -- ja --> S14a[Admin-Bot-Kontrolle: manuell erledigen / erneut weitergeben]
  S14 -- nein --> S15[abgeschlossen, Reporting]
```

[B] S0–S2, S4–S6, S8–S15 (Module `modMassnahmenAnlage`, `modAktionsimportExcel`, `Mail2026`, `MassenMail2026`, `modMassenKuendigung`, `modPflichtfelderpruefung`, `modBotExportSqlShared`, `modBotRuntime`, `Form_AdminBotKontrolle`). [F] Kündigung bzw. regelbasierte Umsetzung bei ausbleibender Rückmeldung. [A] exakte Reihenfolge Status 1→3→4.

### A5.3 Bot-Sandra-Zyklus (technisch-fachlich) [B]

```mermaid
sequenceDiagram
  participant BOT as Bot Sandra
  participant FE as BotSandraExport (Access)
  participant DB as BAP-Backend
  participant FS as Ordner Export/Historie
  BOT->>FE: Start mit Parameter (Bot-User, Umgebung)
  FE->>DB: Startvoraussetzungen prüfen, Tagesbereinigung eigener Sperren
  FE->>DB: nächsten exportfähigen Kandidaten ermitteln (Priorisierung, Sonderexport)
  FE->>DB: BOT-Sperre atomar setzen, Kandidat erneut prüfen
  FE->>DB: BotLog anlegen (EXPORT_VORBEREITET)
  FE->>FS: BotExport_<Bot>.json schreiben
  FE->>DB: BotLog EXPORTIERT, Export-JSON speichern
  BOT->>BOT: Umsetzung im Host
  BOT->>FS: BotRueckmeldung_<RP>_<ID>_<Zeit>.json
  FE->>FS: Rückmeldungen einlesen
  FE->>DB: BotLog per GUID aktualisieren, IMPORT_OK, Sperre aufheben
  alt Fehler
    FE->>DB: IMPORT_FEHLER, Fehler-Mail (SMTP)
  end
  alt kein Kandidat
    FE->>DB: KEIN_KANDIDAT protokollieren, optional Mail
  end
```

### A5.4 Reporting (Ist)

| Bericht | Quelle | Inhalt | Empfänger | Beleg |
|---|---|---|---|---|
| Angebotsliste | AnbahnungsDB, Selektion | Dashboard + Pivots Gesamt / Neugeschäft / Umstellungsangebot, Unterjährig vs. Jahresbeginn | intern | [B] `modExcelExportAngebotsliste`, Vorlage |
| VD/RD-Bericht | AnbahnungsDB | je RD/VD/LD eine Datei, zusätzlich Segmente WV, Makler, „Wuero“ und Gesamt | Vertrieb (VD/RD) über Intranet | [B] `modExcelExportVDRDBericht2`; [F] Intranet |
| Kennzahlen Anbahnung | AnbahnungsDB | Anzahl und Beitrag je Status × (Neugeschäft/Umstellung) × (unterjährig/Folgejahr) | intern | [B] `modAuswertung` |
| Reporting Sanierung/iBAP intern | BAP-DB | Übersicht, Detail, Zeitreihe, Vertrieb AO/Makler (offene Vorgänge, Maßnahmen, Budget, Budgetverwendung), Bot-Status, Bot-Vorgänge, Abweichungsanalyse | Management, Fachbereich | [B] `modReporting.ReportingInternErstellen`, Vorlage (31 Blätter) |
| Reporting Sanierung/iBAP Vertrieb | BAP-DB | Übersicht, Detail, Zeitreihe, Maßnahmen, offene Vorgänge, Budget(-verwendung) je Vertriebseinheit | Vertrieb über Intranet | [B] `modReporting.ReportingErstellen`, Vorlage (18 Blätter); [F] |

## A6. Regelkatalog

Spalten: **ID · Regel · Quelle · Beleg/Beispiel**. Präfixe: TAR = Tarifrechner, ANG = Angebotsausgabe, ANB = Anbahnung/Validierung, IMP = Importe, SAN = Sanierung/BAP/iBAP, MAIL = Kommunikation, BOT = Bot-Sandra-Steuerung, REP = Reporting, SYS = Querschnitt.

### A6.1 Tarifrechner (TAR)

| ID | Regel | Quelle | Beleg |
|---|---|---|---|
| TAR-01 | **Tarifformel je Fahrzeug und Sparte**: `Beitrag = Runde( max(Grundbeitrag_s × Vorfaktoren × Credibility-Faktor_s + Summand_s ; Mindestbeitrag_s,typ) × Nachfaktoren )`. Sparten s ∈ {KH, KV, KT}. | Rechner › Modul1 › `Ergänzen_Prüfen` (ca. Zeile 4590 ff.) | [B] Kommentar „Das ist die entscheidende Flottentarif-Formel!“ |
| TAR-02 | Niveau-Parameter FT 2026: Grundbeitrag KH 606,95 / KV 922,29 / KT 473,60; Summand KH 25 / KV 21 / KT 14; Mindest-Zwischenergebnis Anhänger KH 30 / KV 40 / KT 25, sonst KH 65 / KV 75 / KT 35. | Modul1 › Konstanten | [B] |
| TAR-03 | Vorfaktoren stammen aus Faktortabellen je Sparte (Blätter PHBA = KH, PVBA = KV, PTBA = KT) je **Merkmal × Ausprägung** mit drei Faktor-Zwecken: SH_Basis, SD_Basis, Tariffaktor. Merkmale: Größe, Branche, Lastschrift (lsv), KH-Deckung, WKZ, Selbstfahrervermietung (sfv), Stärke, Gefahrgut, Linienfernverkehr, SB-Kombination, Fahrerschutz, Neuwert, GAP, kW, PenZeitr, Anpassung_GF. | Modul1 › `holfaktor` | [B] |
| TAR-04 | Regionalfaktor über PLZ der Firmenzentrale (Blatt PLZ, 6 Risikosegmente × 3 Sparten × 3 Zwecke). | Modul1 › `get_Zeile_PLZ`, `get_Faktor_PLZ` | [B] |
| TAR-05 | Typklassen über Hersteller-/Typschlüssel (HSN/TSN) aus Blatt typkl (KH/KV/KT-Typklasse, kW, ccm), ~33.800 Zeilen. | Modul1 › `get_Zeile_typkl` | [B] |
| TAR-06 | **Schadenverlauf (Experience Rating)**: beobachtete vs. erwartete Schadenanzahl/-aufwand je Sparte; Quotient begrenzt auf [0,125 ; 8]; gedämpft mit Gewicht `E^(2−p)·J^(p−1)` (Power-Parameter p) und Qualitätsparameter κ; Großschäden über Exzess-Anteil separat; Ergebnis = Credibility-Faktor (Faktor_schver). | Blatt Rechen-Tableau Zeilen 7–15 | [B] Formeln H9, H11, H13 |
| TAR-07 | Schadenvergangenheit 4–5 Jahre (nur jüngstes Jahr unvollständig, z. B. 4,75); ohne Vergangenheit (Neugründung) kein Credibility-Effekt. | Blatt Gesamt-Flotte D25–D27 | [B] |
| TAR-08 | Inflations- und Schadenhäufigkeits-Trendbereinigung je Jahr auf ein Normjahr (Indexreihen 2020–2030). | Blatt Inflation+SH-Trend | [B] |
| TAR-09 | Kupierung: Großschäden werden an Quantilen gekappt (KH 98,5 % / Kasko 99,5 % Basis; Exzess KH 95 % / Kasko 98 %) und umgelegt; Plausi-Check muss „ja“ liefern. | Blatt Kupierung; Konstante `PlausiCheck1` | [B] |
| TAR-10 | Bestandsstruktur Vergangenheit = Gegenwart? Wenn nein: Struktur je Risikosegment und Jahr erfassen; sonst Hochrechnung über Wachstumsrate und Monatsversatz. | Gesamt-Flotte A46–A53, Blätter Tableau/Tableaus | [B] |
| TAR-11 | Nachfaktoren: Paket-Nachlass/Zuschlag (außertariflich), Agentur-Flotten-Rabatt (AFR, inkl. Schutzbrief), Honorarmakler-Nachlass, Migrationsnachlass je Risikosegment, PenZeitr; Miet-Pkw bei Neugründung +20 %. | Modul1 ~Zeile 1409–1465, 3821–3828 | [B] |
| TAR-12 | Grenzen: außertariflicher Nachlass max. 10 % (Standard), 13 % (AO-Version), 20 % (UW-Version), 60 % (Supervisor); fahrzeugbezogen max. 20 % (nur UW); Zuschlag max. 100 %; AFR max. 10 %; Honorarmakler-Nachlass 0–25 % nur UW-Version. Prüfung auch auf **Ist-Nachlass der Gesamtflotte**: `1 − (1−Paket)·Σ(Beitrag)/Σ(Beitrag vor Fzg-Nachlass)`. | Modul1 Konstanten, Zeile 4665 ff. | [B] |
| TAR-13 | Schutzbrief fix je Fahrzeug: Pkw 16 €, Lieferwagen 35 € (vor AFR). | Modul1 Konstanten | [B] |
| TAR-14 | Versicherungsteuer 19 % (Darstellung brutto/netto). | Modul1 Konstante `Steuer` | [B] |
| TAR-15 | Saisonkennzeichen: Saisonbeitrag = Jahresbeitrag × Saisonmonate / 12. | Modul1 ~Zeile 4637 | [B] |
| TAR-16 | Flottengröße „Mittel“ bis 25, „Groß“ ab 26 Fahrzeugen; unterschiedliche Angebots- und Output-Logik (Mittel: Segmentpreise; Groß: Preise je Segment und Sparte inkl. SB/GAP). | Gesamt-Flotte D9; `Befüllung_Output_Mittel/Groß` | [B] |
| TAR-17 | SB-Rundung auf angebotene SB-Stufen; Darzustellende SB automatisch nach Mehrheit oder manuell (bis zu 2 KH-, 4 KV-Kombinationen, 3 KT-SB). | `SB_Rundung`, `Code_SBKasko`, Gesamt-Flotte A61–A76 | [B] |
| TAR-18 | Rahmenpolice Format 11-stellig mit Gliederung; Vermittler-Nr. `xxxx-xxxx-x` mit Prüfziffer. | Gesamt-Flotte D6, D91; `Rahmenpolice_prüfen` | [B] |
| TAR-19 | Nutzergruppen „Underwriter“, „Underwriter eng“ (Migrationsnachlass), AO-User, Supervisor werden über **fest codierte User-ID-Listen** und ein Kennwort bestimmt. | `Underwriter_schreibenlesen` | [B] → Konfiguration/Rollen |

### A6.2 Angebotsausgabe und Versand (ANG)

| ID | Regel | Quelle | Beleg |
|---|---|---|---|
| ANG-01 | Vertriebsweg Makler: Mailvorlage Makler; Anlagen Output-PDF, Flotte-PDF, Handzettel Flotte; Angebote-PDF wird nur gespeichert. | Core-Add-in › Modulkopf | [B] |
| ANG-02 | Vertriebsweg Außendienst (AO): Mailvorlage AO; Anlagen Output-, Flotte- **und** Angebote-PDF; kein Handzettel. | Core-Add-in › Modulkopf | [B] |
| ANG-03 | Immer angehängt: Leistungsübersicht, Besondere Bedingungen/Risikobeschreibungen; SEPA-Lastschriftmandat nur bei Zahlungsart „Lastschrift“ (Spezifikationen!B13). | `IstZahlungsartLastschrift` | [B] |
| ANG-04 | Ablage: Angebotsdatei und PDFs mit gemeinsamem Zeitstempel `yyyymmdd_hhnnss`, Unterordner „Angebote“, kein Überschreiben (Abbruch bei Kollision); Ursprungsdatei wird nach erfolgreichem Export gelöscht. | `ExportiereFlottenangebot`, `EntferneUrsprungsdatei` | [B] |
| ANG-05 | Mail wird nur als Entwurf angezeigt (kein Autoversand); CC an zentrales Import-Postfach, BCC an Archivierungs-Postfach. | Konstanten `CC_EMPFAENGER`, `BCC_EMPFAENGER` | [B] |
| ANG-06 | Mailempfänger aus Output-Blatt (Zelle H9), VS-Nummer aus D6. | Konstanten | [B] |

### A6.3 Anbahnung / Validierung (ANB)

| ID | Regel | Quelle | Beleg |
|---|---|---|---|
| ANB-01 | Pflicht für alle Status: Flottenname, Rahmenpolice (Format `40-` + 7 Ziffern + `-` + 2 Ziffern), Eingangsdatum der Anfrage (aktuell übergeben oder Statushistorie StatusID 1 vorhanden). | `modValidierung.Validierung_PruefeAngebot`, `IsValidRahmenpolice` | [B] |
| ANB-02 | Vorversicherung ist Pflicht für jeden Status außer 1; unbekannt → „Sonstige“. | dto. | [B] |
| ANB-03 | Status 1/2: Vermittler Pflicht. | dto. | [B] |
| ANB-04 | Status 3, 5, 6, 7: Vermittler, Branche, Anzahl Flottenrisiken (≥ 10), Angebotspreis, Versicherungsbeginn Pflicht. | dto. | [B] |
| ANB-05 | Status 4 (Abgabe abgelehnt): Nachlass, Zuschlag, Closing-Nachlass und Angebotspreis dürfen **nicht** gefüllt sein. | dto. | [B] |
| ANB-06 | „Weiterleitung KU“ darf nur bei Status 5 (angenommen) gefüllt sein; bei Status 5 ohne Weiterleitung → nicht blockierender Hinweis. | dto., `Validierung_PruefeAngebotHinweise` | [B] |
| ANB-07 | Nachlass und Zuschlag schließen sich aus; Closing-Nachlass ist mit beiden kombinierbar. Wert 0 gilt als „nicht gefüllt“. | dto. | [B] |
| ANB-08 | Hinweise (nicht blockierend): Status 1/2 mit Angebotspreis; Status 1/2 mit Anzahl < 10. | `Validierung_PruefeAngebotHinweise` | [B] |
| ANB-09 | Fachschlüssel/Dublettenregel ab 2026: Kombination Rahmenpolice + Vermittler + Jahr(ErstelltAm) eindeutig; dieselbe Rahmenpolice darf im selben Jahr für verschiedene Vermittler vorkommen. | `Validierung_FindeAngebotNachFachschluessel`, `Validierung_PruefeKombinationsDuplikat` | [B] |
| ANB-10 | Segmentierung im Reporting: **Umstellungsangebot**, wenn Vorversicherung „Württ…“/„Wuertt…“/„W.V.“ enthält, sonst **Neugeschäft**; leer → „nicht zugeordnet“. | `modExcelExportEngine` (Formel Spalte 14) | [B] → besser als Flag |
| ANB-11 | Vertriebssegmente: WV = RD_VD_LD beginnt mit „WV“, Makler = beginnt mit „Makler“, „Wuero“ = alles andere inkl. leer. | `modExcelExportVDRDBericht2` Konstanten | [B] |
| ANB-12 | Statuswechsel atomar: Insert Statushistorie + Update Angebot (aktueller Status, Zuständiger) in einer Transaktion. | `modStatus.ApplyStatusChange` | [B] |
| ANB-13 | Jede tatsächliche Feldänderung wird mit Tabelle, Datensatz, Feld, alt, neu, Zeit, Person, Quelle (FORMULAR / JSON_IMPORT) protokolliert. | `modChangeLog`, `BOT_LogAndSet` | [B] |

### A6.4 Importe (IMP)

| ID | Regel | Quelle | Beleg |
|---|---|---|---|
| IMP-01 | JSON-Import Anbahnung, Semantik: **fehlender Schlüssel** = Wert beim Update beibehalten; **vorhandener leerer/Null-Schlüssel** = optionales Feld auf NULL setzen. | `modImportBOT_Kern` Modulkopf | [B] |
| IMP-02 | Status leer/fehlend: Update unverändert, Neuanlage StatusID 1. | dto. | [B] |
| IMP-03 | Prozentwerte im JSON 0–100, Speicherung /100; > 100 → Fehler; Exponentialschreibweise → Fehler. | dto., Fehler-JSONs 07/08 | [B] |
| IMP-04 | Datumsformate nur `YYYY-MM-DD` oder `DD.MM.YYYY`, Rückprüfung gegen Originaltext (keine automatische Normalisierung). | `BOT_ParseDate` | [B] |
| IMP-05 | Eingangsdatum bei Neuanlage Pflicht, beim Update nicht löschbar. | Modulkopf | [B] |
| IMP-06 | Neuanlage vs. Update über Fachschlüssel (ANB-09); Mehrdeutigkeit → Fehler „MEHRDEUTIG“. | `BOT_FindOffer`; Protokoll | [B] |
| IMP-07 | Doppelte JSON-Schlüssel → Fehler; unbekannte Schlüssel → Fehler. | Fehler-JSONs 04/05 | [B] |
| IMP-08 | Neuanlage ohne Datensatzänderer und Zuständigen → Fehler; Zuständiger fehlt bei Neuanlage → Datensatzänderer wird übernommen. | `BOT_ResolveOptionalPerson`; Fehler-JSON 09 | [B] |
| IMP-09 | Konditionswechsel: geliefertes Nachlass ersetzt vorhandenen Zuschlag und umgekehrt; Closing-Nachlass bleibt; widersprüchliches JSON (beides > 0) → Fehler, keine stille Priorisierung. | `BOT_NormalisiereKonditionswechsel` | [B] |
| IMP-10 | Ganze Verarbeitung in einer Transaktion inkl. Validierung des Ergebnis-Datensatzes; bei Fehler Rollback, Datei nach `Fehler/`, Fehler-Mail; bei Erfolg Datei nach `Archiv/`, Protokoll mit Rohdaten. | `BOT_VerarbeiteDaten`, `modImportBOT_Dateien` | [B] |
| IMP-11 | Verarbeitungsmodus: je Lauf nur die älteste JSON-Datei (Default) oder alle; Reihenfolge nach Änderungsdatum, dann Dateiname. | `modImportBOT_JSON` Konfiguration | [B] |
| IMP-12 | Fehlercodes Import: JSON_FORMAT, REFERENZ, VALIDIERUNG, MEHRDEUTIG, TECHNIK. | `tbl_ImportBOT_Protokoll` | [B] |
| IMP-13 | Vermittlerstammdaten: Upsert über VermittlerNr; VermittlerID bleibt stabil; Vermittler mit Storno vor Stichtag werden ausgeschlossen. | `modVertreterdatenimport`, `ImportVertreterstammdaten` | [B] |
| IMP-14 | Excel-Aktionsimport: leere Zelle = nicht ändern; `#NULL#` = bewusst löschen; Pflichtfeld leer = Fehler; keine Maßnahme für Rahmenpolice+Jahr → anlegen; Maßnahme „keine Aktion“ → auf Zielaktion umstellen; gleiche Aktion → aktualisieren; andere Aktion → **Konflikt**. Modi ERSTIMPORT_AKTIONSSTART / NACHPFLEGE_BESTEHENDER_MASSNAHMEN. Feldrollen KEY/KONTEXT/PFLICHT/KANN/LEER/SYSTEM. | Konzept-docx Kap. 4–5; `modAktionsimportExcel` | [B] |
| IMP-15 | Altdatenimport Jahreslisten: Vermittler nicht gefunden → Hinweis, Zeile wird trotzdem importiert. | `ImportLog_*.csv` | [B] |

### A6.5 Sanierung / BAP / iBAP (SAN)

| ID | Regel | Quelle | Beleg |
|---|---|---|---|
| SAN-01 | Je Rahmenpolice und Jahr gibt es eine Maßnahme; Jahresanlage erzeugt „keine Aktion“ für alle aktiven Rahmenpolicen. Zusätzliche Maßnahmen sind möglich (`ZusaetzlicheMassnahme`). | `modMassnahmenAnlage`; Tabelle | [B] |
| SAN-02 | Aktionsgruppen: **iBAP** = Aktionen 1, 5; **Sanierung/BAP** = Aktionen 2, 3, 4, 6; „mit Einführung iBAP“ (1, 3) → Bereich iBAP-Klausel ist Pflicht. | `modPflichtfelderpruefung` (Helfer `AktionIst…`) | [B] |
| SAN-03 | **Sanierungs-Mehrbeitrag** = Beitragsbasis × Zuschlag % / 100. Beitragsbasis = verdienter Beitrag 1 Jahr (nur Aktionsjahr 2023), sonst JBB 1 Jahr. | Form_MassnahmeBearbeitungsformular ~Z. 7430 | [B] |
| SAN-04 | **iBAP-Mehrbeitrag** = JBB 1 Jahr × iBAP-Zuschlag % / 100. | dto. ~Z. 7470 | [B] |
| SAN-05 | **Neutrale Maßnahmenwirkung** = Schadenrückkauf + Ersparnis KH-SB + Ersparnis Kasko-SB. Sie wird genau einmal zugeordnet: bei positivem Sanierungsgrund zur Sanierung, sonst bei positivem iBAP-Umsetzungsgrund zum iBAP-Anteil. | dto. ~Z. 7380–7500 | [B] |
| SAN-06 | Bei Grund „…Kündigung…“ (Sanierung bzw. iBAP-Umsetzung): Felder werden geleert, Ergebnis = **Stornoergebnis** aus Renta. | dto. | [B] (Textvergleich `Like "*Kündigung*"`) |
| SAN-07 | **Gesamtergebnis** = Sanierungsanteil + iBAP-Anteil; 0 wird als leer gespeichert. `SanierungBapGesamtergebnis` nur bei Sanierungskontext. Keine Neuberechnung bei Status 4 (Erledigt). | dto. | [B] |
| SAN-08 | Rentabilitätshinweis: Vergleich Gesamtergebnis + Ergebnisbeeinflussung (Vertriebsbudget, Einmalzahlung, Beitragsabsenkung, Datenlage UW) gegen ursprüngliche Erwartung der Sparte; Ausgabe erforderlicher Zuschlagssatz. | `AktualisiereRentaZuschlagHinweis`, `BuildMsgErforderlicherZuschlag` | [B] |
| SAN-09 | Ergebnisbeeinflussung (Vertriebsbudget + Datenlage) darf die Sanierungserwartung nicht überschreiten (Prüfung entfällt bei Kündigungshinweis). | `PruefeErgebnisbeeinflussungGegenSanierungserwartung` | [B] |
| SAN-10 | Widerspruchsprüfungen je Bereich (Sanierung/BAP, iBAP-Klausel, iBAP-Umsetzung): „Nein-Grund“ und „Ja-Grund“ dürfen nicht gleichzeitig gesetzt sein. | `PruefeSanierungBapWiderspruch`, `PruefeIbapKlauselWiderspruch`, `PruefeIbapUmsetzungWiderspruch` | [B] |
| SAN-11 | Anpassungssatz Pflicht bei gewähltem Maßnahmenbereich; bei 0 % oder negativem Satz ist eine Bemerkung Pflicht. | `PruefeAnpassungssatzUndBemerkung` | [B] |
| SAN-12 | SB-Vollständigkeit: KH-Ersparnis nur mit KH-SB; Kasko-Ersparnis nur mit VK- oder TK-SB. | `IstKhSbVollstaendig`, `IstKaskoSbVollstaendig` | [B] |
| SAN-13 | Alternativangebote (bis 4) mit eigenem Zuschlag, SB KH/VK/TK, Ersparnissen, Schadenrückkauf, Gewinnbeteiligung, Mehrbeitrag, Ergebnis; Prüfung nur, wenn Alternativen fachlich aktiv. | `Form_…AlternativAngebote`, `PruefeAlternative` | [B] |
| SAN-14 | „keine Relevanz“ als Grundtext gilt fachlich als leer. | `TextIstFachlichLeer` | [B] → Flag |
| SAN-15 | Massenkündigung: ausgewählte Maßnahmen gesammelt auf Kündigung und erledigt setzen, Kündigungsgrund je Jahr, Historie und ChangeLog set-basiert, gesperrte Maßnahmen werden gemeldet und ausgelassen. | `modMassenKuendigung` | [B] |
| SAN-16 | Statusereignisse zentral mit Quelle (FORMULAR, SYSTEM, INITIALISIERUNG) historisieren. | `modMassnahmeStatusHistorie` | [B] |
| SAN-17 | Vertriebsbudget je Jahr, Grund und RD/VD; bei VD/RD-Budget ist RD/VD Pflicht, Betrag ≥ 0. | `Form_AdminVertriebsbudget` | [B] |
| SAN-18 | Bearbeitung nur mit eigener USER-Sperre auf der Maßnahme; ohne Sperre werden Änderungen in Unterformularen verworfen. | `Form_…Bemerkung`, `BotSperreAktiv` | [B] |

### A6.6 Kommunikation (MAIL)

| ID | Regel | Quelle | Beleg |
|---|---|---|---|
| MAIL-01 | Mailtexte je Jahr und Aktion: 2026 „Nur Sanierung“, „Sanierung mit Einführung iBAP“, „Einführung iBAP (mit optionalem Umsetzungsabsatz bei Zuschlag)“, „Erinnerung“. | `Mail2026.ErstelleMailtext2026*` | [B] |
| MAIL-02 | Hauptfälligkeit Aktion 2026: Monat Oktober–Dezember → Jahr 2026; Januar–September → 2027. | `ErmittleHauptfaelligkeit2026` | [B] → Regel je Aktionsrunde konfigurieren |
| MAIL-03 | Anlagen je Aktion und Jahr aus Ordner `MailAnhang/<Jahr>/<Aktion>/` (z. B. Nachtrag zur Unterschrift mit/ohne Gewinnbeteiligung, Klauseltext, Informationsbroschüre). | Ordnerstruktur, `modMail` | [B] |
| MAIL-04 | Signatur: „Sachbearbeiter“ → persönliche Daten aus Benutzer; sonst Team-Signatur. | `Mailsignatur` | [B] |
| MAIL-05 | Empfänger: abweichende Anrede/Mailadresse/CC je Vermittler (`VertreterMailZusatz`) haben Vorrang. | Tabelle, Mail-Module | [B] |
| MAIL-06 | Erstinformation gruppiert je Vermittler (eine Mail mit mehreren Rahmenpolicen). | `MassenMailErstinformation` | [B] |
| MAIL-07 | Versandprotokoll `MassnahmeMailVersand` wird beim **Anzeigen** in Outlook geschrieben, nicht beim tatsächlichen Versand. | Modulkopf `MassenMailErstinformation` | [B] → Schwachstelle |
| MAIL-08 | Rückmeldefrist und Erinnerungsdatum je Maßnahme (`MassnahmeMailEinstellung`), Selektion nach Fristen. | Tabelle, Selektionsformular | [B] |

### A6.7 Bot-Sandra-Steuerung (BOT)

| ID | Regel | Quelle | Beleg |
|---|---|---|---|
| BOT-01 | Exportfähig nur bei Status „Erledigt“ und `ErledigtTimeStamp ≥ TimeStampImportGrenze` (Parameter je Umgebung). | `BotShared_BuildWhereExportfaehig` | [B] |
| BOT-02 | Es muss ein Exportgrund vorliegen: ein Ja-Grund (Sanierung/BAP, iBAP-Klausel oder iBAP-Umsetzung) **oder** eine erneute Erledigung nach letzter erfolgreicher Rückmeldung mit relevantem Nein-Grund (≠ „keine Relevanz“). | `…ExportgrundOderKeineUmsetzung` | [B] |
| BOT-03 | Kein Export, wenn ein gewählter Grund „kein bot“ enthält. | `BotShared_BuildWhereKeinBot` | [B] → Flag |
| BOT-04 | Keine aktive Sperre (USER oder BOT) auf der Maßnahme. | `…KeineAktiveSperre` | [B] |
| BOT-05 | Kein blockierender offener Importfehler. | `…KeinBlockierenderImportfehler` | [B] |
| BOT-06 | Erneuter Export nur, wenn `ErledigtTimeStamp` nach letzter erfolgreicher Rückmeldung liegt. | `…RueckmeldungErlaubt` | [B] |
| BOT-07 | **Vorlauffrist**: `UmsetzungZum ≤ heute + TageVorUmsetzung` je Aktion und Umgebung (Produktion aktuell 60 Tage für Aktionen 1, 2, 3, 5; Sammelabrechnung inaktiv). Ausnahme ohne Frist: Kündigung oder relevante Nicht-Umsetzung. Ohne aktive Regel → keine Frist. | `…UmsetzungZum`, `AdminBotExportAktionRegel` | [B] |
| BOT-08 | Priorisierung konfigurierbar je Umgebung (Rang, Kriterium, Richtung): Produktion 1) Kündigung durch Württembergische, 2) UmsetzungZum aufsteigend, 3) Aktion 5; Tie-Breaker MassnahmeID. | `AdminBotPriorisierung`, `BotShared_BuildOrderByPriorisierung` | [B] |
| BOT-09 | Sonderexport: einzelne Maßnahmen können für einen bestimmten Bot reserviert und vorgezogen werden. | `AdminBotSonderexport` | [B] |
| BOT-10 | Sperre atomar setzen, Kandidat danach erneut prüfen; bei zwischenzeitlicher Unzulässigkeit eigene Sperre sofort aufheben. Tagesbereinigung eigener Restsperren. | `Bot_ErmittleNaechstenKandidatenUndSperre`, `Bot_Tagesbereinigung` | [B] |
| BOT-11 | Lebenszyklus BotLog: EXPORT_VORBEREITET → EXPORTIERT → (OFFEN) → IMPORT_OK / IMPORT_FEHLER → IMPORT_MANUELL_ERLEDIGT; Sonderfälle KEIN_KANDIDAT, FEHLER, MANUELL_BEREINIGT. | `modBotRuntime`, `Form_AdminBotKontrolle`, Daten BotLog | [B] |
| BOT-12 | Fehler-/Info-Mails je Art an konfigurierte Empfänger (ImportFehler, TechnikFehler, KeinKandidat – letzteres abschaltbar). | `AdminBotParameter`, `Bot_SendBotMail` | [B] |
| BOT-13 | Manuelle erneute Weitergabe an Bot: `ErneuteWeitergabeBot` leeren und `ErledigtTimeStamp` aktualisieren (KU-Maske). | `BotSandraKuMaske › KuRueckmeldung` | [B] |

### A6.8 Querschnitt (SYS) und Reporting (REP)

| ID | Regel | Quelle | Beleg |
|---|---|---|---|
| SYS-01 | Umgebungen Entwicklung / Test / BotTest / Produktion, erkannt über Dateipfad bzw. Pfadtabelle; Umgebungsfarben in Formularen. | `modEnvironment`, Starter `Aufruf` | [B] |
| SYS-02 | Jeder Benutzer arbeitet mit einer lokalen Frontend-Kopie (Starter kopiert und öffnet). | Starter `Aufruf` | [B] |
| SYS-03 | Aktive Sessions per Heartbeat (60 s) nur zur Anzeige, keine fachliche Sperre. | `modAktiveSessions` | [B] |
| SYS-04 | Rechte: Lesen/Schreiben je Fachbereich (`AngebotRW`/`SanierungRW`) und Admin (`AdminRW`). | Tabellen `tbl_Person`, `Benutzer` | [B] |
| REP-01 | Kennzahlen Anbahnung: Anzahl und Summe Angebotspreis je Status × Segment (Neugeschäft/Umstellung) × Beginnklasse (unterjährig/Folgejahr bzw. Jahresbeginn). | `modAuswertung.GetKennzahlen` | [B] |
| REP-02 | Reporting Sanierung: Status-Zeitreihe, offene Vorgänge, Budget vs. Budgetverwendung je Vertriebsweg (AO/Makler) und RD/VD, Abweichungsanalyse, Bot-Status und -Freigaben. | `modReporting`, Vorlagenblätter | [B] |
| REP-03 | Ein Reporting-Lauf setzt eine eigene Frontend-Datei je Benutzer und keine parallelen Läufe voraus. | `modReporting` Modulkopf | [B] |

## A7. Hardcodings

| Bereich | Beispiel (Ist) | Fundort | Ziel |
|---|---|---|---|
| Tarifniveau | Grundbeiträge, Summanden, Mindestbeiträge, Schutzbrief, Steuer | Rechner Modul1 Konstanten | **Tarifversion** (Parameter) |
| Tarif-Faktortabellen | PHBA/PVBA/PTBA, PLZ, Typklassen, Inflations-/Trendindizes, Quantile | versteckte Excel-Blätter | **Tarifversion** (Tabellen, Import) |
| Nachlassgrenzen | 10/13/20/60 %, AFR 10 %, HM 25 % | Modul1 | Rolle × Grenzwert |
| Nutzergruppen | User-ID-Listen Underwriter, Kennwort Backoffice | `Underwriter_schreibenlesen` | Rollen/Rechte |
| Ablagepfade | UNC-Pfade Angebote und Importkopie | Core-Add-in | entfällt (Dokumentenablage in der App) |
| Mail-Adressen | CC-/BCC-Postfächer, Fehlerempfänger | Core-Add-in, `AdminBotParameter` | Kommunikationskonfiguration |
| Mailtexte | HTML-Vorlagen, Mailtexte je Jahr im VBA (Mail2024/25/26) | Vorlagen, Module | **Vorlagenverwaltung** mit Platzhaltern und Versionen |
| Anlagen | Ordner je Jahr/Aktion | MailAnhang | Dokumentenbibliothek je Aktionsrunde |
| Aktionslogik | Aktionsnamen als Konstanten, Gruppierung iBAP/Sanierung | `modPflichtfelderpruefung` | **Aktionstyp**-Eigenschaften |
| Gründe mit Wirkung | „kein bot“, „Kündigung…“, „keine Relevanz“ als Textmuster | Bot-SQL, Formularlogik | **Grund-Flags** |
| Jahreslogik | Beitragsbasis 2023 vs. Folgejahre; Hauptfälligkeit 2026 | Formular, Mail2026 | Parameter je Aktionsrunde |
| Fristen | TageVorUmsetzung, Importgrenze | Admin-Tabellen (bereits konfigurierbar) | übernehmen |
| Priorisierung | Rang/Kriterium (teilweise mit `AKTION_ID_<n>`) | Admin-Tabelle | übernehmen, typisiert |
| Segmentierung Reporting | Umstellung über Text „Württ“, Vertriebssegment über Präfix „WV“/„Makler“ | Excel-Formel, Konstanten | Stammdatenattribute |
| Validierungsgrenzen | Mindestanzahl Fahrzeuge 10, Policenformat | `modValidierung` | Regelparameter |
| Flottengrenze | Mittel ≤ 25 < Groß | Rechner | Tarifparameter |

## A8. Schwachstellen der heutigen Lösung

| Nr. | Schwachstelle | Auswirkung | Beleg |
|---|---|---|---|
| W-01 | Fachlogik in Formular-Ereignissen (z. B. Ergebnisberechnung im Bearbeitungsformular, ~10.700 Zeilen) | schwer testbar, Abweichungen zwischen Einzel- und Massenverarbeitung möglich | [B] |
| W-02 | Steuerung über Textinhalte von Gründen und Aktionsnamen | Umbenennen eines Grundes ändert Bot-Verhalten oder Berechnung | [B] BOT-03, SAN-06, SAN-14 |
| W-03 | Jahresspezifischer Code (Mail2024/2025/2026, MassenMail*, „Sanierung nur 2023“) | Code wächst jedes Jahr, Altjahre bleiben im Code | [B] |
| W-04 | Mehrbenutzerbetrieb über Access-Backend auf Netzlaufwerk, Frontend-Kopien, eigene Sperrtabelle | Sperrkonflikte, Korruptionsrisiko, 2-GB-Grenze (Backend BAP bereits ~185 MB, Anbahnung ~70 MB) | [B] |
| W-05 | Redundante Stammdaten (Vermittler, Benutzer) in zwei DBs | Inkonsistenzen, doppelte Pflege | [B] |
| W-06 | Fehlende referenzielle Integrität (nur 3 FK im BAP-Backend) | verwaiste Datensätze, Diagnosemodul nötig | [B] `modMassnahmeDatenDiagnose` |
| W-07 | Rollen/Benutzer im Tarifrechner hart codiert, Supervisor über Kennwort, „Geheimcode“ weiß auf weiß im Blatt | Sicherheit, Wartung bei Personalwechsel | [B] |
| W-08 | Tarifrechner als lokale Excel-Datei je Angebot | keine zentrale Tarifversion, Ergebnisdateien als Kopien auf Laufwerk, Medienbruch zur DB | [B]/[F] |
| W-09 | Mail-Versandstatus = „in Outlook angezeigt“ | kein Nachweis des tatsächlichen Versands | [B] MAIL-07 |
| W-10 | Datei-basierte Bot-Schnittstellen (Ordner, Fertig-Flags, Dateinamen als Information) | Race Conditions, Fehlerbehandlung über Dateiverschiebung | [B] |
| W-11 | Reporting als Excel-Export + manueller Intranet-Upload | Aktualität, Berechtigungen über Ordner, hoher Aufwand | [B]/[F] |
| W-12 | Altlasten: Formularkopien mit Datumsstempel, „- Kopie“-Dateien, mehrere Release-Stände parallel, doppelte Altdatendatei (Gesamt_2023 zweimal) | Verwirrung, Versionsrisiko | [B] |
| W-13 | Personenbezogene Daten in Entwicklungs-/Testdatenbanken und Code (Namen, User-IDs, Mailadressen) | Datenschutz | [B] |
| W-14 | Abhängigkeit von Outlook-COM, Excel-COM, Windows-APIs | Stabilität, keine Server-Ausführung | [B] |
| W-15 | Fehlende erzwungene Statusübergänge (Anbahnung) | inkonsistente Status-Historien möglich | [A] |


Wie die neue App diese Schwachstellen löst, steht in Kap. B8.

## A9. Mengengerüst und Objektinventar

### A9.1 Mengengerüst (aggregiert, keine Personendaten) [B]

| Objekt | Anzahl |
|---|---|
| Angebote Anbahnung | 11.639 (2023: ~3.700, 2024: ~3.000, 2025: ~3.400, 2026: ~1.500) |
| Statushistorie Angebote | 25.368 |
| Änderungsprotokoll Anbahnung | 3.657 (Formular ~2.200, JSON-Import ~1.250) |
| JSON-Importe Bot Ali (Protokoll) | 626 (UPDATE OK 396, INSERT OK 202, Fehler 28) |
| Vermittler (Anbahnung) / Vertreterstammdaten (BAP) | 129.127 / 63.999 |
| Rahmenpolicen | 16.372 |
| Maßnahmen | 32.405 (2023: 1.385; 2024: 12.743; 2025: 9.170; 2026: 9.107); davon Kündigung 3.130 |
| Statushistorie Maßnahmen | 39.540 |
| Bemerkungen / Mailversand / ChangeLog | 38.209 / 22.658 / 66.779 |
| BotLog | 31.087 (EXPORTIERT 11.046; IMPORT_OK 30.345) |
| Verteilung Angebotsstatus | nicht angenommen 4.164 · Abgabe abgelehnt 3.252 · keine Rückmeldung 1.727 · angenommen 1.646 · abgegeben 706 · Daten angefordert 82 · eingegangen 62 |

### A9.2 Objektinventar Access-Frontends [B]

**Anbahnung Erfasstool**: Formulare Startformular, frmAngebot, frmAngebotsListe, frmSelektion, frmAenderungsprotokoll, frmPersonPflege (+ sfrmPersonRDVD), frm_ImportBot_Protokoll (+ Detail), frmAdmin, frmAdminPfadePflegen, sfrmAngebotStatusHistorie · Abfragen qryAngebotSelektion, qryAngebotsListe, qryExportListe, qryAenderungsprotokoll, qryImportBOT_Protokoll_Ansicht, qry_StatusHistorie_Angebot · Module (Auszug) modImportBOT_Kern/JSON/Dateien/Mail/Helfer, modValidierung, modStatus, modChangeLog, modSelektion, modAuswertung, modExcelExportEngine/Angebotsliste/VDRDBericht2/ListeEinfach, modImportAltdaten, modVertreterdatenimport, modPfade, modRelink, modGlobals, JsonConverter (MIT-Bibliothek).

**BAP-Sanierung Erfasstool**: 51 Formulare (davon ~6 Sicherungskopien), u. a. MassnahmeBearbeitungsformular mit Unterformularen (AlternativAngebote, Bemerkung, Bot, BotLogDetail, ChangeLog, Datenlage, Historie, MailEinstellung, MailVersand, MailZusatz, Vertriebsbudget), MassnahmeSelektionsFormular/-Liste, Admin-Formulare für alle Kataloge, AdminBotKontrolle (+ 6 Unterformulare), AdminBotParameter, AdminBotPriorisierung, AdminBotExportAktionRegel, BotLogProtokoll, frmAktiveSessionHeartbeat · 56 Abfragen (BotLog-Sichten, Reporting-Abfragen, Pivots) · 29 Module (siehe Regelkatalog-Quellen).

**BotSandraExport**: Module modBotRuntime, modBotCommon, modBotExportSqlShared (identisch zum Erfasstool zu halten), AutoExec; Abfrage abfBotSandra; 18 verknüpfte Tabellen.

---

# Teil B · Neue Lösung (Flotten-App)

Was gebaut ist, wie die neue App aufgebaut ist, wie sie arbeitet und welche Schwachstellen sie löst.

## B1. Was gebaut ist

Stand main, 13.12.2026: 13 Pull Requests, alle 47 Tests grün. Die Tabelle zeigt je Bereich, was in der neuen Flotten-App gebaut ist.

| Bereich | Was die App heute kann | PR |
|---|---|---|
| Tarifrechner | Rechenkern 1:1 wie das Excel „Rechner Flottentarif 2026“, geführte Eingabe mit Klartext-Auswahl, HSN/TSN-Suche, Fahrzeugliste per Excel/CSV, Proberechnung ohne Anfrage, Rückfragen im Dialog | 1, 6 |
| Anfrage und Angebot | Anfrage mit Statusmodell und Pflichtdaten je Status (G-02), Dublettenprüfung, Hauptangebot und Alternativen, Angebots-PDF und Beitragsblatt, Angebotsmail über den Postausgang, Ergebnis mit Absagegrund; Anfragenliste gegliedert nach In Arbeit, Warten auf Kunde, Abgeschlossen | 1, 6, 13 |
| Sanierung und Beitragsanpassung | AKK-Import mit Vorschau, Gründe-Katalog mit Merkmalen statt Textsuche, Ergebnisrechnung, Pflichtprüfung, Vermittler-Mails mit Anlagen, Rückmelde-Link für Vermittler, Fristen mit Folge per Knopf, Übergabe an Bot Sandra im bisherigen Format und per REST | 2, 9 |
| Reporting | Kennzahlen Anfragen und Sanierung mit Rollenrechten (Führung, Agentur, intern), Drilldown bis zum Vorgang, Excel-Export, Vertriebsbudget je Jahr | 3 |
| Stammdaten | Vermittler mit Prüfziffer und Vertriebsweg, Rahmenverträge, Wertelisten, schnelle Suche (Vermittlerliste 66 s → 0,3 s) | 1, 6 |
| Migration | Übernahme aus Access und Excel nach Variante C: Kerndaten transformiert, Rest 1:1 ins Schema archiv; Probelauf mit stimmenden Zählungen und Summen | 5 |
| Oberfläche und Betrieb | Seitenleiste, Apple-Design mit Dark Mode, Diagramme, Versionsanzeige, Bereich „Betrieb“, sauberes Beenden | 4, 6, 7, 8 |
| Benutzerhandbuch | Grundhandbuch und sechs Rollenhandbücher mit Bildschirmfotos, als Markdown und als Word mit Inhaltsverzeichnis | 10 bis 12 |

## B2. Zielbild, Module und Domänenmodell

**Zielbild in Kürze** (aus der Analyse):

Eine webbasierte, mandanten- und rollenfähige Anwendung „Flotte“ mit den Modulen *Stammdaten*, *Anfrage & Angebot* (inkl. Tarifkern, Alternativangebote, Dokument- und Mailversand), *Aktionen Sanierung/BAP/iBAP*, *Prozessautomatisierung/Integrationen* (KI-Underwriting, Bot Sandra/Host, Mail), *Reporting & Dashboards* (intern und für Agenturen/Makler), *Konfiguration* und perspektivisch *SB-Rechner* für Agenturen. Alle heute fest codierten Parameter (Tarifniveaus, Fristen, Gründe, Texte, Vorlagen, Prioritäten, Empfänger) werden versioniert konfigurierbar.



Grundannahme [F]: Anbahnung/Antragsstrecke und Sanierung/BAP werden **in einer Anwendung** zusammengeführt. Gemeinsame Stammdaten, Kommunikation, Integrationen und Reporting werden geteilt.

```mermaid
flowchart TB
  subgraph Plattform
    IAM[Identität, Rollen, Mandanten/Organisation]
    CFG[Konfiguration & Versionierung]
    AUD[Audit & Historie]
    DOC[Dokumente & Vorlagen]
    COM[Kommunikation Mail]
  end
  subgraph Fach
    STM[Stammdaten: Vermittler, Organisation, Kunde, Rahmenvertrag]
    ANF[Anfrage & Angebot]
    TAR[Tarifkern Flotte]
    AKT[Aktionen Sanierung / BAP / iBAP]
    SBR[SB-Rechner Agenturen - später]
  end
  subgraph Integration
    KIU[Adapter KI-Underwriting]
    HST[Adapter Host via Bot Sandra / später API]
    IMP[Importe: AKK, Bestand, Vermittler]
  end
  subgraph Auswertung
    REP[Reporting & Dashboards intern]
    POR[Agentur-/Makler-Portal]
  end
  KIU --> ANF
  ANF --> TAR
  ANF --> DOC --> COM
  AKT --> COM
  AKT --> HST
  IMP --> STM
  IMP --> AKT
  STM --> ANF
  STM --> AKT
  SBR --> TAR
  ANF --> REP
  AKT --> REP
  REP --> POR
  SBR --> POR
  IAM -.-> Fach
  CFG -.-> Fach
  AUD -.-> Fach
```

### B2.1 Modulbeschreibungen

| Modul | Verantwortung | Entitäten | Regeln | Schnittstellen |
|---|---|---|---|---|
| **Stammdaten** | Vermittler (inkl. Organisation RD/VD/LD, Vertriebsweg, Servicebereich, Mail-Overrides), Kunden, Rahmenverträge, Branchen, Vorversicherer; Historisierung | Vermittler, Organisationseinheit, Kunde, Rahmenvertrag | IMP-13, TAR-18 | Importe Vermittler/Bestand, ggf. später Live-Anbindung an Bestandssysteme |
| **Anfrage & Angebot** | Anfrage annehmen (KI, manuell), Status führen, Angebotsversionen und **Alternativangebote** erzeugen, Konditionen, Annahme/Ablehnung, Weiterleitung KU | Anfrage, Angebot, Angebotsvariante, Fahrzeugposition, Schadenverlauf, Statushistorie | ANB-01…13, IMP-01…12, ANG-01…06 | KI-Adapter, Tarifkern, Dokumente, Kommunikation |
| **Tarifkern Flotte** | Reine Berechnung (zustandslos), versioniert; Eingabe Fahrzeugliste + Flottenmerkmale + Schadenverlauf + Konditionen → Beiträge je Fahrzeug/Sparte, Summen, Darstellungsdaten | Tarifversion, Faktortabellen, Rechenprotokoll | TAR-01…19 | API für Angebot und SB-Rechner; Golden-Master-Tests gegen Excel |
| **Aktionen Sanierung/BAP/iBAP** | Aktionsrunden je Jahr, Massenanlage, Excel-Import AKK, Bearbeitung inkl. Varianten, Ergebnisberechnung, Kündigung (einzeln/masse), Fristen/Erinnerungen, Freigabe zur Host-Umsetzung | Aktionsrunde, Maßnahme, Variante, Renta, Ergebnisbeeinflussung, Datenlage, Bemerkung | SAN-01…18, IMP-14, MAIL-01…08 | Importe, Kommunikation, Host-Adapter |
| **Prozessautomatisierung / Host** | Auftragswarteschlange für Bot Sandra (später direkte Host-API), Exportfähigkeit, Priorisierung, Sperren, Rückmeldungen, Fehlerbearbeitung | Hostauftrag, Rückmeldung, Sperre | BOT-01…13 | Bot Sandra (Datei oder API), Fehler-Mails |
| **Dokumente & Vorlagen** | PDF-Erzeugung Angebot/Nachtrag, Vorlagen mit Platzhaltern, Anlagenregeln, revisionssichere Ablage | Vorlage, Dokument, Anlagenregel | ANG-01…04, MAIL-03 | Kommunikation, Archiv |
| **Kommunikation** | Mailversand (an Agenturen/Makler), Serienmails gruppiert je Vermittler, Versandnachweis, Rückläufer, Fristen | Nachricht, Empfänger, Versandstatus | MAIL-04…08, ANG-05 | Mail-Gateway/Exchange, Portal-Benachrichtigung |
| **Reporting & Dashboards** | Kennzahlen Anbahnung und Sanierung, Zeitreihen, Budget, Bot-Status; Exporte nach Excel bleiben möglich | Lesemodelle/Kennzahlen | REP-01…03, ANB-10/11 | BI-Werkzeug oder eingebettete Dashboards |
| **Agentur-/Makler-Portal** [F] | Eigene Kennzahlen, Angebote und Maßnahmen der eigenen Organisation einsehen, Rückmeldungen zu Aktionen geben, SB-Rechner | Sicht auf Anfrage/Angebot/Maßnahme | Zeilenbasierte Berechtigung | Externe Identität (Agentur-/Makler-Login) |
| **SB-Rechner** [F, später] | Agentur berechnet Beitragswirkung geänderter Selbstbehalte | nutzt Tarifkern bzw. Sanierungsvarianten | TAR-17, SAN-12 | Portal |
| **Plattform** | Identität/Rollen, Konfiguration, Audit, Umgebungen | Benutzer, Rolle, Recht, Konfigurationsobjekt, Audit-Eintrag | SYS-01…04 | SSO |

### B2.2 Bereinigtes fachliches Domänenmodell (Ziel) [A]

```mermaid
classDiagram
  direction LR
  class Vermittler {
    VermittlerNr
    Vertriebsweg (AO/Makler/...)
    Organisationseinheit RD/VD/LD
    Servicebereich
    Inkassoart
    Maklersammelnummer
    Kontaktdaten, Mail-Overrides
    gueltigVon/gueltigBis
  }
  class Kunde {
    KundenNr
    Name
    Branche
    Firmensitz-PLZ
  }
  class Rahmenvertrag {
    Rahmenpolice
    Status, Beginn, Storno
    Hauptfaelligkeit
    iBAPKlausel
    Tarifart
    Risikozahlen
  }
  class Anfrage {
    Eingangsdatum
    Quelle (KI, manuell, Import)
    Status
    Zustaendiger
  }
  class Angebot {
    Version
    Tarifversion
    Konditionen (Nachlass/Zuschlag/Closing/AFR)
    Angebotspreis
    Vorversicherung
    VersBeginn
    istAlternative
  }
  class Fahrzeugposition {
    Anzahl, Segment/WKZ
    Merkmale (kW, Typklasse, Neuwert...)
    Deckungen + SB je Sparte
    Bausteine (Schutzbrief, FS, GAP)
    Saisonmonate
    Beitrag je Sparte
  }
  class Schadenverlauf {
    Zeitraum, juengstes Jahr
    Aufwand/Anzahl KH, Kasko
    Grossschaeden
    Bestandsstruktur Vergangenheit
  }
  class Aktionsrunde {
    Jahr
    Aktionstyp
    Fristen, Vorlagen, Gruende
  }
  class Massnahme {
    Aktionstyp, Status
    Sachbearbeiter, UW-Zuordnung
    UmsetzungZum
    Ergebnis (Sanierung, iBAP, Storno)
  }
  class Massnahmenvariante {
    Hauptvorschlag oder Alternative 1..n
    Zuschlag %, SB KH/VK/TK
    Schadenrueckkauf, Ersparnisse
    Gewinnbeteiligung
    Mehrbeitrag, Ergebnis
  }
  class Renta {
    Schadenquote, verdienter Beitrag
    JBB, Erwartung Sparte
    Stornoergebnis
  }
  class Kommunikation {
    Kanal Mail
    Vorlage + Version
    Empfaenger, Anlagen
    Rueckmeldefrist, Erinnerung
    Versandstatus
  }
  class Hostauftrag {
    Vorgang-GUID
    Exportdaten (Snapshot)
    Status, Rueckmeldung
    Sperre
  }
  Vermittler "1" -- "*" Anfrage
  Kunde "1" -- "*" Rahmenvertrag
  Anfrage "1" -- "*" Angebot
  Angebot "1" -- "*" Fahrzeugposition
  Angebot "1" -- "0..1" Schadenverlauf
  Rahmenvertrag "1" -- "*" Massnahme
  Aktionsrunde "1" -- "*" Massnahme
  Massnahme "1" -- "1..*" Massnahmenvariante
  Massnahme "1" -- "0..1" Renta
  Massnahme "1" -- "*" Kommunikation
  Angebot "1" -- "*" Kommunikation
  Massnahme "1" -- "*" Hostauftrag
  Vermittler "1" -- "*" Rahmenvertrag
```

Wesentliche Bereinigungen gegenüber dem Ist:

| Ist | Ziel | Begründung |
|---|---|---|
| Vermittler doppelt gepflegt (`tbl_Vermittler`, `Vertreterstammdaten` + `VertreterMailZusatz`) | Ein Stammdatenobjekt `Vermittler` mit Historisierung | Redundanz, gleiche Quelle (IF-06) |
| Benutzer doppelt (`tbl_Person`, `Benutzer`) mit Rechten als Textfelder (`AngebotRW`, `SanierungRW`, `AdminRW`) | Zentrale Identität (SSO) + Rollenmodell | Rechteverwaltung, Sicherheit |
| Rahmenpolice als Textschlüssel ohne FK in `Massnahme` | `Rahmenvertrag` als Entität, Kunde getrennt | Referenzielle Integrität |
| `MassnahmeAlternativAngebote` mit 4 festen Spaltenblöcken | `Massnahmenvariante` als 1:n | beliebig viele Alternativen, gleiches Schema wie Hauptvorschlag |
| Gründe in 6 getrennten Tabellen, fachliche Wirkung über Textinhalt | Ein generischer Katalog `Grund` (Bereich, Jahr, Aktion) mit **expliziten Flags** (z. B. `loestKuendigungAus`, `keinBotExport`, `fachlichLeer`, `prioritaet`) | Textvergleiche sind fehleranfällig |
| Aktion als ID, Logik über Aktionsnamen | `Aktionstyp` mit Eigenschaften (`hatSanierung`, `hatIbapKlausel`, `hatIbapUmsetzung`, `mailVorlage`, `fristTageVorUmsetzung`) | Konfigurierbarkeit |
| BotLog mit ~50 Spalten (Export + Rückmeldung + Mail + Sperre in einer Zeile) | `Hostauftrag` (Snapshot) + `Hostrueckmeldung` + `Sperre` + Ereignislog | Trennung der Verantwortlichkeiten |
| `MassnahmeChangeLog` nur Zeit/Benutzer, `tbl_Aenderungsprotokoll` mit Feldwerten | Einheitliches Audit (Feld, alt, neu, Quelle, Benutzer, Zeit) für alle Aggregate | Revisionssicherheit |
| Eingangsdatum als Statushistorie-Eintrag | Eigenes Feld `Anfrage.eingangsdatum` + Statushistorie | Verständlichkeit |

## B3. Technik und Konfiguration

Die Technik ist gebaut und läuft (Stand main, 13.12.2026). Details stehen im Architekturkonzept vom 13.12.2026. Betrieb im eigenen Netz, die Daten liegen in einer H2-Datei oder in einer PostgreSQL-Datenbank im Haus.

| Schicht | Umgesetzt | Stand / Lücke |
|---|---|---|
| Bauform | Modularer Monolith: ein Spring-Boot-JAR (Java 21) mit acht fachlichen Paketen (plattform, stammdaten, angebot, dokumente, kommunikation, sanierung, reporting, migration) | läuft lokal ohne Installation |
| Tarifkern | eigene Java-Bibliothek, 1:1 aus Excel/VBA übertragen, Tarifdaten als versionierte Datei, abgesichert durch Golden-Master-Fälle | sehr komplexe Methoden aus dem Original (Modul1), Umbau nur schrittweise |
| Oberfläche | React/TypeScript (Vite), im JAR mit ausgeliefert, Apple-Stil mit Dark Mode | keine Frontend-Tests, kein Linter im Build |
| Datenbank | H2-Datei (Standard) oder PostgreSQL (Profil postgres), Schema über Flyway V1 bis V4; nach der Migration zusätzlich Schemata mig und archiv | 683-MB-Datei, davon rund zwei Drittel im Alltag unnötig (Kap. C3) |
| Mail | gemeinsamer Postausgang mit Modus DATEI (.eml), TEST (Testpostfach) oder ECHT (nur nach Freigabe), Versandnachweis je Nachricht | Echtversand erst nach Freigabe |
| Bot Sandra / Host | Ordner im bisherigen Access-Format oder REST unter /api/bot, ein Hostauftrag je Maßnahme, Vergabe synchronisiert | unverändert für den Bot nutzbar |
| Bot Ali (Eingang Anfragen) | noch nicht gebaut: Bot Ali legt weiter JSON-Dateien für das Access-Erfasstool ab | Lücke für die Ablösung der Anbahnungs-DB (G-07, Idee Z-09) |
| Reporting | Kennzahlen Anfragen und Sanierung in der App, Sichten für Führung und Agentur, Excel-Export | ersetzt Excel-Export und Intranet-Upload |
| Identität | Anmeldung und Rollen in der App; Firmen-Login (SSO) vorbereitet | Demo-Benutzer sind standardmäßig aktiv (Z-23) |
| Qualität | 47 Tests grün, Java-Abdeckung 79 %, Quality Gate nach Sonar-Maßstab bestanden: Sicherheit A, Wartbarkeit A, Zuverlässigkeit B | noch keine automatische Build-Pipeline (Z-01) |


### B3.1 Konfigurationsmodell (Vorschlag) [A]

```mermaid
classDiagram
  class Tarifversion {
    id, name (FT 2026 V01)
    gueltigAb, gueltigBis, status (Entwurf/Freigegeben/Archiv)
    Niveauparameter je Sparte
    Grenzwerte (Flottengroesse, Mindestanzahl)
  }
  class Faktortabelle {
    sparte, merkmal, auspraegung
    faktorSHBasis, faktorSDBasis, tariffaktor
  }
  class Referenztabelle {
    typ (PLZ, Typklasse, Index, Quantil)
    schluessel, werte
  }
  class Rollengrenze {
    rolle, maxNachlass, maxNachlassFzg, maxZuschlag, maxAFR, maxHonorarmakler
  }
  class Aktionsrunde {
    jahr, aktionstyp
    beitragsbasis (VerdienterBeitrag/JBB)
    hauptfaelligkeitsregel
    fristTageVorUmsetzung je Umgebung
    rueckmeldefristTage, erinnerungNachTagen
  }
  class Aktionstyp {
    name, hatSanierung, hatIbapKlausel, hatIbapUmsetzung
    botExportAktiv
  }
  class Grund {
    bereich, jahr, aktionstyp, text
    istPositiv, istKuendigung, keinBotExport, fachlichLeer
    istDefault, sortierung
  }
  class Vorlage {
    kanal (Mail/Dokument), zweck, vertriebsweg, aktionsrunde
    version, platzhalter, anlagenregeln
  }
  class Anlagenregel {
    bedingung (z. B. Zahlungsart = Lastschrift, Vertriebsweg = Makler)
    dokument
  }
  class Integrationsparameter {
    umgebung, schluessel, wert, typ
  }
  class Priorisierungsregel {
    umgebung, rang, kriterium, richtung, aktiv
  }
  Tarifversion "1" -- "*" Faktortabelle
  Tarifversion "1" -- "*" Referenztabelle
  Tarifversion "1" -- "*" Rollengrenze
  Aktionsrunde "*" -- "1" Aktionstyp
  Aktionsrunde "1" -- "*" Grund
  Aktionsrunde "1" -- "*" Vorlage
  Vorlage "1" -- "*" Anlagenregel
```

Grundsätze: jede Konfiguration ist **versioniert und datiert** (gültig ab), Änderungen laufen über einen **Freigabe-Workflow** (Vier-Augen-Prinzip für Tarif und Grenzwerte), alle Änderungen sind auditiert, Tarifversionen sind über **Regressionstests** abgesichert, bevor sie produktiv gehen.

## B4. Rollen, Rechte, Mehrbenutzerbetrieb, Audit

### B4.1 Rollen (Vorschlag) [A]

| Rolle | Rechte (Auszug) | Ist-Entsprechung |
|---|---|---|
| Underwriter Flotte | Anfragen/Angebote bearbeiten, Tarifkern nutzen, Nachlass bis Grenze „UW“ | Underwriter-Liste im Rechner, `AngebotRW` |
| Underwriter erweitert / Backoffice | zusätzlich Migrations- und Honorarmakler-Nachlass | „Underwriter eng“, Kennwort |
| Supervisor | Nachlass bis Höchstgrenze, Freigaben | Supervisor-Version |
| Außendienst (AO) intern | Angebote rechnen mit AO-Grenze, eigene Vorgänge | AO-User |
| Sachbearbeitung Aktionen | Maßnahmen bearbeiten, Mails versenden, Kündigungen | `SanierungRW` |
| Fachadministrator | Gründe, Aktionsrunden, Vorlagen, Fristen, Priorisierung, Budget | `AdminRW` |
| Tarifverantwortlicher | Tarifversionen pflegen und freigeben (4-Augen) | Entwickler des Rechners |
| Vertrieb RD/VD | Lesend: Reporting der eigenen Organisationseinheit | Intranet-Ordner |
| Agentur / Makler (extern) | Portal: eigene Angebote/Maßnahmen, Kennzahlen, Rückmeldung, SB-Rechner | – (neu) |
| Technischer Benutzer Bot | Host-Aufträge abholen/zurückmelden | Bot Sandra, Bot Ali |

Berechtigungen zusätzlich **zeilenbasiert** über Organisationseinheit (RD/VD/LD, Vermittlernummer, Maklersammelnummer).

### B4.2 Mehrbenutzerbetrieb

- Zentrale Datenbank mit Transaktionen statt Netzlaufwerk-Backend.
- **Optimistisches Sperren** (Versionsnummer je Datensatz) für normale Bearbeitung; explizite, zeitlich begrenzte Bearbeitungssperre nur dort, wo heute fachlich nötig (Maßnahme während Host-Export).
- Warteschlange für Host-Aufträge mit „claim“-Semantik ersetzt Datei-Sperren (BOT-10).
- Massenoperationen (Massenkündigung, Serienmail, Import) als Hintergrundjobs mit Fortschritt und Ergebnisprotokoll.

### B4.3 Audit und Historisierung

- Einheitliches Audit-Log (Feld, alt, neu, Benutzer, Zeit, Quelle: UI, Import, KI, Bot, System) für alle Aggregate (ANB-13, SAN-16 verallgemeinert).
- Statushistorien bleiben als fachliche Ereignisse erhalten.
- Unveränderliche **Snapshots**: gerechnetes Angebot inkl. Tarifversion und Eingaben; exportierter Host-Auftrag; versendete Mail inkl. Anlagen.

## B5. Abläufe in der neuen App

Wie die wichtigsten Abläufe in der neuen App laufen. B5.1 und B5.2 sind die Zielprozesse aus der Analyse; B5.3 und B5.4 beschreiben den gebauten Stand nach dem Architekturkonzept vom 13.12.2026.

### B5.1 Zielprozess Angebot (Soll) [A]

```mermaid
sequenceDiagram
  participant VM as Agentur/Makler
  participant KI as KI-Underwriting
  participant APP as Flotten-App
  participant UW as Underwriter
  KI->>APP: Anfrage + Fahrzeugliste + Schadenverlauf (API statt JSON-Datei/Excel)
  APP->>APP: Validierung, Dublettenprüfung, Status "eingegangen"
  APP->>APP: Tarifkern rechnet Vorschlag (Tarifversion X)
  UW->>APP: prüft, passt Konditionen an, erzeugt Alternativen
  APP->>APP: Grenzwertprüfung je Rolle, ggf. Freigabe 4-Augen
  UW->>APP: Angebot freigeben
  APP->>VM: Mail mit PDF + Anlagen (Versandnachweis), Portal-Eintrag
  VM->>APP: Annahme/Ablehnung im Portal oder per Rückmeldung
  APP->>APP: Status, Weiterleitung KU, Reporting in Echtzeit
```

### B5.2 Zielprozess Aktion (Soll) [A]

Aktionsrunde anlegen (Typ, Jahr, Fristen, Vorlagen, Gründe) → Bestand/AKK-Liste importieren (Vorschau, Konfliktliste) → Serienkommunikation an Vermittler (gruppiert, mit Frist; Rückmeldung optional direkt im Portal) → automatische Erinnerung → nach Fristablauf **regelbasierter Vorschlag** (Kündigung oder Standard-Umsetzung gemäß Aktionsregel [F]) mit Sammelbestätigung → Freigabe zur Host-Umsetzung (Warteschlange) → Rückmeldung → Reporting/Dashboard.


### B5.3 Übergabe an Bot Sandra

Nach der Entscheidung einer Maßnahme legt die App genau einen Hostauftrag an, übergibt ihn als JSON an Bot Sandra und sperrt die Maßnahme, bis der Bot zurückmeldet. Format und Ordnerlogik entsprechen dem bisherigen Access-Export, der Bot arbeitet unverändert weiter. Zusätzlich kann der Bot Aufträge per REST abholen (`/api/bot/naechster`) und zurückmelden (`/api/bot/rueckmeldung`).

Reihenfolge: Kündigung durch die Württembergische zuerst, dann Umsetzungsdatum, dann iBAP-Ankündigung. Nicht übergeben werden Maßnahmen vor der Importgrenze, mit Grund „kein Bot“, ohne Umsetzung im Host, mit offenem Auftrag oder vor dem Vorlauf der Bot-Regel. Die Vergabe ist synchronisiert, ein Doppelklick erzeugt keinen zweiten Auftrag.


### B5.4 Mailversand

Alle Mails laufen über einen gemeinsamen Postausgang. Sein Modus entscheidet: DATEI legt eine .eml-Datei zum Öffnen in Outlook ab (Standard), TEST schickt alles an ein Testpostfach, ECHT versendet wirklich und nur nach Freigabe. Vor dem Versand zeigt eine Vorschau Empfänger, Anlagen und fehlende Pflichtangaben; fehlt etwas, ist der Versand gesperrt. Jede Nachricht wird mit Inhalt, Zeitpunkt und Ergebnis gespeichert.

## B6. Migration und Ablösung

**Stand 13.12.2026:** Die Migration (Variante C) ist gebaut und im Hauptstand (PR 5). Im Probelauf stimmen alle Zählungen und Summen. Die Datenanalyse vom 13.12.2026 zeigt, dass ein Großteil des migrierten Bestands im Alltag nicht gebraucht wird. Dafür gibt es einen Archivierungsvorschlag in Kap. C3.

> **Inzwischen detailliert ausgearbeitet:** `Reengineering/Migration/Datenmigration_Analyse_und_Vorgehen.md` (Stand 11.12.2026). Kernpunkte:
> - **Operativ migrieren:** Anbahnung komplett (11.639 Angebote, 25.368 Statushistorien), Sanierung/BAP/iBAP komplett (32.405 Maßnahmen), 16.372 Rahmenpolicen, rund 49.900 aktive oder referenzierte Vermittler statt 129.291, rund 140 Benutzerkennungen ohne Passwort, Kataloge (6 Gründe-Tabellen werden 1 Katalog mit Flags). [B]
> - **Nur archivieren:** Bot-Protokolle, ImportBot-Protokoll, Maßnahmen-ChangeLog, Jahres-Excel, Angebotsdateien und Mail-Anlagen. **Verwerfen:** Sperren, Sessions, Pfadtabellen, Kopien, Testdateien. [A]
> - **Datenqualität:** 10.526 Angebote ohne Eingangsdatum (Altdatenimport), drei Konventionen für Prozentwerte, Steuerung über Freitext in Gründen, 97 Fachschlüssel-Dubletten, 643 Angebote mit Status ungleich Historie. [B]
> - **Testmigration:** wiederholbarer ETL-Lauf (Staging, Transformation per SQL, Schlüsseltabelle Alt-ID → Neu-ID), zuerst gegen eine anonymisierte Testkopie mit automatischem Abgleich, mindestens drei Testläufe und eine Generalprobe. [A]
> - **Fallback:** Cut-over je Modul (Anbahnung zuerst, Sanierung zwischen zwei Aktionsrunden ohne offene Bot-Vorgänge), Snapshots beider Seiten, Access bleibt bis Ende der Rückfallfrist schreibgeschützt erhalten, Delta-Rückweg über das Audit-Log. [A]

### B6.1 Datenmigration [A]

| Schritt | Inhalt | Hinweise |
|---|---|---|
| M1 Stammdaten | Vermittler aus beiden DBs zusammenführen (Schlüssel VermittlerNr), Organisation, Mail-Overrides; Benutzer → IAM | Konfliktregeln definieren (jüngeres `GeaendertAm` gewinnt) |
| M2 Kataloge | Status, Branchen, Vorversicherer, Aktionen, Jahre, alle Gründe (6 Tabellen → 1 Katalog) | Flags aus Textmustern ableiten (kein bot, Kündigung, keine Relevanz), fachlich bestätigen lassen |
| M3 Rahmenverträge/Kunden | aus `Rahmenpolicen` | Kundenname nur, wo fachlich nötig |
| M4 Anbahnung | `tbl_Angebot` → Anfrage + Angebot; Eingangsdatum aus Statushistorie StatusID 1; Statushistorie; Änderungsprotokoll → Audit | Prozent-Darstellung beibehalten (Dezimal) |
| M5 Maßnahmen | `Massnahme` + 1:1-Tabellen; Alternativen 1–4 → Varianten; Bemerkungen, Statushistorie, ChangeLog, Mailversand, Datenlage, Vertriebsbudget | Plausibilitätsreport vorab (Diagnosemodul-Logik übernehmen) |
| M6 Bot-Historie | `BotLog`, `MassnahmeBotBearbeitung` → Hostauftrag/Rückmeldung (nur lesend archiviert) | Sperrtabelle nicht migrieren |
| M7 Dokumente | Angebots-Excel/PDF vom Netzlaufwerk nur verlinkt/archiviert | Umfang klären (Q-A3) |
| M8 Abgleich | Mengen- und Summenabgleich (Anzahl, Beitragssummen, Ergebnisse je Jahr/Aktion/Status) gegen Altsystem | Abnahmekriterium |

### B6.2 Ablösung (Stand 13.12.2026)

1. **Umgesetzt:** Tarifrechner, Angebotsstrecke, Sanierung/BAP, Reporting und Migration laufen in der neuen App.
2. **Vor dem Cut-over:** sichere Grundkonfiguration (Demo-Benutzer aus), 23 offene Altfälle 2022–2024 und die 480 offenen Bot-Vorgänge klären, Nachzählung gegen Produktion.
3. **Cut-over je Modul** nach der Anleitung `Reengineering/Migration/Anleitung_saubere_Migration_Echtdaten.md`: Anbahnung zuerst, Sanierung zwischen zwei Aktionsrunden. Access bleibt bis Ende der Rückfallfrist schreibgeschützt.
4. **Eingang Bot Ali** in die App holen, damit das Access-Erfasstool entfallen kann (Z-09).
5. **Nach dem Cut-over:** Archivierung in drei Stufen (Kap. C3), danach Abschaltung von Access und Excel.

## B7. Qualität

Grundlage ist der Codequalitätsbericht vom 13.12.2026 (Stand main, Commit 6b7af5d). Ein SonarQube-Server lief nicht; die Bewertung stammt aus den Werkzeugen, auf denen Sonar beruht (JaCoCo, SpotBugs, FindSecBugs, PMD, ESLint), mit Sonars Schwellen.

| Dimension | Ergebnis | Bewertung |
|---|---|---|
| Quality Gate | nach Sonar-Maßstab bestanden | – |
| Sicherheit | keine Schwachstelle; 3 Konfigurations-Hotspots für den Echtbetrieb (Demo-Benutzer aktiv, Fallback-Passwort, Admin-Passwort im Log) | A |
| Wartbarkeit | Schuldquote 0,9 %, rund 130 h; geballt im Tarifkern (22 Methoden mit sehr hoher Komplexität, Erbe aus Excel/VBA) | A |
| Zuverlässigkeit | kein nachgewiesener Fehler; 4 mögliche Null-Pfade | B |
| Duplikate | rund 0,3 % | A |
| Testabdeckung Java | 79 % Zeilen, 47 von 47 Tests grün, dazu Golden-Fälle gegen Excel | – |
| Testabdeckung Oberfläche | 0 %, keine Tests, kein Linter im Build | – |

Die Empfehlungen daraus stehen als Z-23 (Grundkonfiguration), Z-01 (CI mit Quality Gate), Z-24 (Frontend-Tests), Z-25 (Tests Stammdaten und tarifkern-web) und Z-26 (Tarifkern entflechten) in Teil C.

## B8. Schwachstellen: was die neue App löst

Die Schwachstellen W-01 bis W-15 aus Kap. A8 im Vergleich mit dem Stand der neuen App.

| Nr. | Schwachstelle heute | In der neuen App | Stand |
|---|---|---|---|
| W-01 | Fachlogik in Formular-Ereignissen | Fachlogik in Diensten, mit Integrationstests abgesichert | gelöst |
| W-02 | Steuerung über Textinhalte von Gründen | Gründe tragen Merkmale (z. B. „kein Bot“, „führt zur Kündigung“); kein Ablauf hängt am Wortlaut | gelöst |
| W-03 | Jahresspezifischer Code | Aktionsrunde je Jahr als Daten, Anlagen je Jahr und Aktion im Ordner | teilweise: Mailvorlagen noch im Code (G-04) |
| W-04 | Access-Backend auf Netzlaufwerk, Sperrtabelle | eine zentrale Datenbank (H2 oder PostgreSQL), Versionsnummer je Datensatz gegen gleichzeitige Änderungen | gelöst; Zielserver offen |
| W-05 | Redundante Stammdaten in zwei DBs | ein gemeinsames Stammdatenmodul für Anbahnung und Sanierung | gelöst |
| W-06 | Fehlende referenzielle Integrität | relationales Schema mit Fremdschlüsseln über Flyway | gelöst |
| W-07 | Rollen und Geheimcode im Code | Benutzer und Rollen in der App, Tarifrolle aus der Anmeldung | teilweise: Demo-Benutzer standardmäßig aktiv (Z-23), Firmen-Login offen (Z-19) |
| W-08 | Excel-Datei je Angebot | zentraler Tarifkern, Angebote als Snapshot in der Datenbank | gelöst |
| W-09 | Versandstatus = in Outlook angezeigt | Postausgang mit Versandnachweis je Nachricht | teilweise: Echtversand erst nach Freigabe (Z-10) |
| W-10 | Datei-basierte Bot-Schnittstellen | Bot Sandra wahlweise über Ordner oder REST, Vergabe synchronisiert | teilweise: Bot Ali noch über Access (Z-09) |
| W-11 | Reporting per Excel-Export und Intranet-Upload | Dashboards in der App mit Rollenrechten und Excel-Export | gelöst |
| W-12 | Altlasten, Kopien, doppelte Dateien | Migration übernimmt nur den Kern, Rohdaten schreibgeschützt im Schema archiv | gelöst; Archivierung nach dem Cut-over in C3 |
| W-13 | Personendaten in Test-DBs und Code | erfundene Demo-Daten; Migration mit Anonymisierung für Testkopien | gelöst |
| W-14 | Abhängigkeit von Outlook-, Excel-COM | Java-Server, Mail als Datei oder per SMTP, keine COM-Aufrufe | gelöst |
| W-15 | Fehlende erzwungene Statusübergänge | Statuswechsel an Pflichtdaten des Zielstatus (G-02) | gelöst |

---

# Teil C · Offen: fertigbauen und optimieren

Was bis zum Echtbetrieb noch fehlt, was danach kommt und welche Fragen und Annahmen der Fachbereich klären muss.

## C1. Muss vor dem Echtbetrieb

Diese Punkte braucht die neue Lösung, bevor sie Access und Excel im Echtbetrieb ablöst. Aufwand grob: S = einige Tage, M = 1–2 Wochen, L = mehrere Wochen.

| Nr. | Idee | Bereich | Nutzen | Aufwand | Bezug | Stand |
|---|---|---|---|---|---|---|
| Z-23 | Sichere Grundkonfiguration: Demo-Benutzer standardmäßig aus, kein Fallback-Passwort für die Datenbank, Admin-Passwort nicht ins Log | Betrieb/Qualität | Voraussetzung für jeden Echtbetrieb; heute starten Demo-Benutzer mit bekanntem Passwort | S | Codequalitätsbericht, Prio 1 | offen |
| Z-01 | Automatischer Build mit Tests und Quality Gate (CI) | Betrieb/Qualität | Build, Tests, ESLint und Abdeckungsprüfung (80 % auf neuem Code) bei jedem Pull Request | S–M | Codequalitätsbericht, Prio 4 | offen |
| Z-09 | Eingang Bot Ali in der App statt im Access-Erfasstool, später KI-Schnittstelle | Automatisierung | Anfragen landen direkt in der App, mit denselben Pflicht- und Dublettenregeln; letzte Lücke für die Ablösung der Anbahnungs-DB | M | G-07, Q-A1, Architekturkonzept | offen |
| Z-04 | Kundenausgabe: Angebots-PDF wie das Original | Fachlich | größter noch fehlender Baustein für den Echtbetrieb | M–L | O-01, G-03 (braucht 2–3 echte Angebots-PDFs) | offen |
| Z-19 | Firmen-Login (SSO) und Rechte je RD/VD | Betrieb/Qualität | Voraussetzung für den Echtbetrieb | M | G-05, O-06 | vorbereitet, nicht umgesetzt |
| Z-28 | Offene Altfälle vor dem Cut-over bereinigen (23 Anfragen 2022–2024, 480 Bot-Vorgänge) | Fachlich | sauberer Startbestand, keine Leichen in „In Arbeit“ | S | Kap. B6.2, C3 | offen |
| Z-16 | Paralleltest Excel gegen Rechenkern, Stichprobe mit Microsoft Excel | Betrieb/Qualität | Abweichungen im Betrieb protokolliert | M | O-03, O-08 | offen |

**Empfohlene Reihenfolge:** Z-23 → Z-01 → Z-09, parallel Z-28; Z-04 und Z-19 warten auf Input aus C4 (UW-01 bzw. IT), Z-16 läuft in den ersten Wochen nach dem Umstieg.

## C2. Optimierungen danach

Verbesserungen, die den Echtbetrieb nicht blockieren, sortiert nach Nutzen. Darunter stehen die ausführlichen Beschreibungen der Ideen 1 bis 11 aus der Analyse; die Idee 10 „Live-Dashboards“ ist umgesetzt (B1) und entfällt hier.

| Nr. | Idee | Bereich | Nutzen | Aufwand | Bezug | Stand |
|---|---|---|---|---|---|---|
| Z-24 | Frontend-Tests (Vitest) und Hook-Befunde beheben | Betrieb/Qualität | Oberfläche hat 0 % Testabdeckung; 3 fehlende Hook-Abhängigkeiten können veraltete Werte zeigen | M | Codequalitätsbericht, Prio 2 und 3 | offen |
| Z-27 | Archivierung nach dem Cut-over in drei Stufen | Betrieb/Daten | Datenbank von 683 MB auf unter 80 MB, Listen nur noch mit laufendem Jahr und Vorjahr | M | Kap. C3 | offen |
| Z-03 | Nachfass-Automatik zur Bindefrist | Automatisierung | keine liegengebliebenen Angebote, Status nach G-02 | S–M | Idee 4 | teilweise: Ansicht „Nachfassen“ ab 6 Wochen in der Anfragenliste (PR 13); Erinnerung und automatischer Status fehlen |
| Z-05 | SB-Rechner | Fachlich | Ersparnis bei höherer Selbstbeteiligung sofort gerechnet, auch für Gegenvorschläge | M | Idee 7, Q-A9 | offen |
| Z-06 | Simulation vor der Sanierungsaktion | Fachlich | Wirkung von Zuschlägen und Schwellen vor dem Versand bekannt | M | Idee 6 | offen |
| Z-07 | Eine Sicht pro Rahmenvertrag | Fachlich | Anfragen, Angebote, Sanierungen, Mails und Bot-Aufträge auf einer Seite | M | Idee 9 | offen |
| Z-08 | Bot-Übersicht unter „Betrieb“ | Automatisierung | offene Aufträge, Fehler, Alter, erneut anstoßen; hilft beim Abbau der 480 offenen Bot-Vorgänge | S–M | W-10, Migration | offen; „Nächsten Vorgang bereitstellen“ ist seit PR 9 schnell |
| Z-10 | Echter Mailversand mit Nachweis, Vorlagenverwaltung mit Versionen | Automatisierung | belegbarer Versand statt .eml-Datei | M | W-09, G-04, Q-A6 | teilweise: Postausgang mit Modus TEST/ECHT und Versandnachweis vorhanden; Echtversand und Vorlagenverwaltung fehlen |
| Z-25 | Tests für Stammdaten und tarifkern-web | Betrieb/Qualität | Abdeckung dort heute 40 % bzw. 0 % | S | Codequalitätsbericht, Prio 5 | offen |
| Z-13 | Gewinn- und Verlustanalyse | Reporting | sichtbar, in welchen Segmenten, Branchen und Preisbereichen verloren wird | S–M | Idee 5 | offen |
| Z-14 | Sonderexport und Auswertung der Datenlage Sanierung | Reporting | fehlende Auswertungen aus der Access-Welt | S | Modul Sanierung | offen |
| Z-15 | Monatsbericht automatisch per Mail an RD/VD | Reporting | kein manueller Intranet-Upload | S | W-11 (nach Z-10) | offen |
| Z-17 | Weitere Golden-Fälle (700er, Omnibus, Leasing) | Betrieb/Qualität | mehr Sicherheit beim Rechenkern, ohne Programmierung | S | O-04 | offen |
| Z-18 | Änderungsprotokoll je Vorgang sichtbar | Betrieb/Qualität | wer hat wann was geändert | S | Kap. B4 | teilweise: Audit-Log vorhanden |
| Z-26 | Tarifkern schrittweise entflechten | Betrieb/Qualität | 22 Methoden mit sehr hoher Komplexität (vor allem Modul1) werden wartbar; nur mit grünen Golden-Fällen | L | Codequalitätsbericht, Prio 7 | offen |
| Z-20 | Globale Suche (⌘K) nach Kunde, Rahmenpolice, Vermittler | Bedienung | schneller zum Vorgang | S | – | offen |
| Z-21 | Startseite „Meine Aufgaben“ | Bedienung | fällige Fristen, Rückfragen und Bot-Fehler auf einen Blick | S–M | – | teilweise: Anfragenliste „In Arbeit“ mit „Nur meine“ und Dringlichkeit (PR 13) |
| Z-11 | Dunkelverarbeitung einfacher Mittelflotten | Automatisierung | Underwriter sehen nur Ausnahmen | L | Idee 2 (Schwellen vom Fachbereich) | offen |
| Z-12 | Direkte Host-Schnittstelle statt Bot Sandra | Automatisierung | sofort und robust statt dateibasiert | L | Idee 11, Q-A10 | offen |
| Z-22 | Vermittler-Portal mit Annahme per Klick | Bedienung | Vermittler stellen Anfragen selbst ein; der Rückmelde-Link ist der erste Schritt | L | Ideen 1, 3, 7 | offen |


> **Status: Ideen zur Diskussion, nicht beschlossen.** Die folgenden Vorschläge gehen über den 1:1-Nachbau hinaus. Sie sind aus der Analyse abgeleitet [A] und sollen im Termin mit dem Fachbereich bewertet werden [F]. Die drei Ideen mit dem voraussichtlich größten Nutzen sind mit ★ markiert (1, 2 und 7), weil dort heute die meiste Handarbeit steckt.

### C2.1 Überblick

| Nr. | Idee | Bereich | Hauptnutzen | Bezug in der Analyse |
|---|---|---|---|---|
| ★ 1 | Vermittler-Portal statt Mail-Pingpong | Antragsstrecke | weniger Rückfragen, vollständige Unterlagen beim Eingang | W-08, W-09, IF-01, IF-02, IF-04, Q-A1 |
| ★ 2 | Dunkelverarbeitung für einfache Fälle | Antragsstrecke | Underwriter sehen nur noch Ausnahmen | TAR-12, TAR-16, ANB-04, W-08 |
| 3 | Angebot annehmen per Klick | Antragsstrecke | Antrag ohne Medienbruch, direkte Weiterleitung an die KU | ANB-06, IF-04, W-09, Q-A4 |
| 4 | Nachfass-Automatik zur Bindefrist | Antragsstrecke | keine vergessenen Angebote, sauberer Status | W-15, ANB-01..08, MAIL-08 |
| 5 | Gewinn- und Verlustanalyse | Antragsstrecke | sichtbar, bei welchen Segmenten oder Preisen verloren wird | REP-01, ANB-05, W-11 |
| 6 | Simulation vor der Aktion | Sanierung/BAP | Wirkung der Regeln vor dem Versand bekannt | SAN-03..09, MAIL-02, Q-A7 |
| ★ 7 | Rückmeldung des Vermittlers im Portal | Sanierung/BAP | strukturierte Antworten, Gegenvorschläge sofort gerechnet | SAN-10..13, MAIL-07, MAIL-08, W-09, Q-A9 |
| 8 | Ganzjähriges Frühwarnsystem | Sanierung/BAP | Sanierung früher und gleichmäßiger statt Jahresspitze | IF-08, SAN-01, W-03 |
| 9 | Eine Sicht pro Rahmenvertrag | Übergreifend | alle Informationen an einem Ort | W-05, W-06, Kap. B2.2 |
| 11 | Host-Anbindung per Schnittstelle | Übergreifend | robuster und sofort statt dateibasiert | W-10, BOT-01..13, IMP-10..12, Q-A10 |

### C2.2 Antragsstrecke

**★ 1. Vermittler-Portal statt Mail-Pingpong.** Agenturen und Makler stellen Anfragen selbst ein, laden Flottenliste und Schadenverlauf hoch und sehen jederzeit den Bearbeitungsstand. Die KI prüft die Unterlagen schon beim Eingang auf Vollständigkeit (z. B. Mindestanzahl Fahrzeuge nach ANB-04, gültiges Format der Rahmenpolice nach ANB-01 und TAR-18, Schadenvergangenheit nach TAR-07).
- *Nutzen:* weniger Rückfragen per Mail, keine Excel-Kopien je Anfrage (W-08), keine Abhängigkeit von Outlook-Entwürfen (W-09, W-14).
- *Voraussetzung:* klären, welche Felder die KI heute liefert (Q-A1) und wie Vermittler sich anmelden.

**★ 2. Dunkelverarbeitung für einfache Fälle.** Mittelflotten (bis 25 Fahrzeuge, TAR-16) ohne Auffälligkeiten und innerhalb der Nachlassgrenzen (TAR-12) laufen automatisch bis zum Angebot durch. Underwriter sehen nur noch Ausnahmen, z. B. Nachlass über der Standardgrenze, auffälligen Schadenverlauf oder fehlende Daten.
- *Nutzen:* deutlich weniger manuelle Arbeit pro Angebot, schnellere Antwort an den Vermittler.
- *Voraussetzung:* der Fachbereich legt fest, was „unauffällig“ heißt (Schwellen für Schadenquote, Credibility, Branche). Die Grenzen gehören ins Konfigurationsmodell (Kap. B3.1), nicht in den Code.

**3. Angebot annehmen per Klick.** Der Vermittler nimmt das Angebot online an statt per Mail. Daraus entsteht direkt der Antrag, Status 5 wird gesetzt und die Weiterleitung an die KU (ANB-06) erfolgt ohne Medienbruch.
- *Nutzen:* keine Abschrift aus Mails, Annahme mit Zeitstempel nachweisbar.
- *Voraussetzung:* Q-A4 (was passiert nach „angenommen“) muss beantwortet sein.

**4. Nachfass-Automatik.** Vor Ablauf der Bindefrist erhält der Vermittler automatisch eine Erinnerung. Ohne Rückmeldung bis Fristende wird der Status „keine Rückmeldung“ gesetzt, natürlich nach den neuen Statusregeln (G-02).
- *Nutzen:* keine liegengebliebenen Angebote, vollständige Status-Historie (W-15).

**5. Gewinn- und Verlustanalyse.** Gründe für abgelehnte oder nicht angenommene Angebote werden als feste Auswahl erfasst (z. B. Preis, Wettbewerber, Deckung, keine Rückmeldung) statt als Freitext.
- *Nutzen:* sichtbar, in welchen Segmenten, Branchen oder Preisbereichen verloren wird. Ergänzt die Kennzahlen aus REP-01 und fließt ins Dashboard (Idee 10).

### C2.3 Sanierung / Beitragsanpassung

**6. Simulation vor der Aktion.** Vor dem Versand der Erstinformation lässt sich durchrechnen, was die Regeln für Mehrbeitrag (SAN-03, SAN-04), Kündigungen (SAN-06), Gesamtergebnis (SAN-07) und Schadenquote im Bestand bedeuten, auch mit veränderten Zuschlägen oder Schwellen.
- *Nutzen:* die Aktion wird vor dem Start bewertet und nicht erst im Nachhinein im Reporting.
- *Voraussetzung:* Regeln für ausbleibende Rückmeldung (Q-A7) festlegen.

**★ 7. Rückmeldung des Vermittlers im Portal.** Statt per Mail wählt der Vermittler online zwischen Sanierung annehmen, Gegenvorschlag und Kündigung. Ein Gegenvorschlag, etwa eine höhere Selbstbeteiligung, wird sofort mit dem SB-Rechner durchgerechnet (Ersparnis KH-/Kasko-SB nach SAN-05 und SAN-12, Alternativen nach SAN-13).
- *Nutzen:* strukturierte Antworten statt Mailtext, Fristen (MAIL-08) automatisch überwacht, echter Nachweis der Zustellung und Antwort (behebt MAIL-07 und W-09), Widerspruchsprüfungen (SAN-10) schon bei der Eingabe.
- *Voraussetzung:* Q-A9 (worauf rechnet der SB-Rechner) und Q-A6 (Absender, Direktversand).

**8. Ganzjährig statt Jahresaktion.** Ein Frühwarnsystem auf Basis des laufenden Schadenverlaufs meldet auffällige Rahmenverträge laufend, statt einmal im Jahr über die AKK-Liste (IF-08) zu arbeiten.
- *Nutzen:* gleichmäßigere Arbeitslast, frühere Sanierung, kein jahresspezifischer Code mehr (W-03).
- *Hinweis:* größere fachliche Änderung, da sie die Jahreslogik (SAN-01, MAIL-02) ablöst. Eher für eine spätere Ausbaustufe.

### C2.4 Übergreifend

**9. Eine Sicht pro Rahmenvertrag.** Anfrage, Angebot, Vertrag, Schäden, Sanierungen und Kommunikation stehen an einem Ort. Das setzt das bereinigte Domänenmodell um (Kap. B2.2) und beseitigt doppelte Stammdaten (W-05) und fehlende Verknüpfungen (W-06).

**11. Host-Anbindung per Schnittstelle.** Langfristig ersetzt eine direkte Schnittstelle zum Host die Bots Ali und Sandra. Ordner, Fertig-Flags und Dateinamen als Informationsträger entfallen (W-10). Export- und Sperrregeln (BOT-01..10) bleiben fachlich erhalten, laufen aber sofort statt im Dateizyklus.
- *Voraussetzung:* Q-A10 (gibt es eine Host-API).

**Fragen für den Termin:** Welche Ideen sollen weiterverfolgt werden? Wer legt die Schwellen für die Dunkelverarbeitung fest? Ist ein Vermittler-Zugang (Portal) organisatorisch und rechtlich möglich?

## C3. Archivierung nach dem Cut-over

Grundlage ist eine Analyse der migrierten Datenbank (Kopie der Sicherung vom 12.12.2026, nur gelesen). Die Datei ist 683 MB groß, enthält aber nur rund 233 MB Daten: 76 MB Fachdaten, 113 MB Archiv-Rohtabellen (44 Tabellen) und 44 MB Migrationsprotokoll. Der Rest ist Leerraum.

| Bestand | Befund | Vorschlag |
|---|---|---|
| Vermittler | nur 4.275 von 129.291 (3,3 %) hängen an einer Anfrage oder einem Rahmenvertrag; 79.535 sind weder aktiv noch verknüpft | inaktive, unverknüpfte Vermittler ins Archiv; aktive ohne Bezug bleiben als Nachschlagebestand |
| Anfragen | 6.655 von 11.639 (57 %) stammen aus 2022 bis 2024 und sind fast alle abgeschlossen; 23 Altfälle sind noch offen | Altfälle bereinigen, danach 2022–2024 schreibgeschützt und in Listen ausgeblendet |
| Maßnahmen | von 32.405 sind nur 52 offen (alle 2026); 9.349 Rahmenverträge haben Maßnahmen aus mehreren Jahren | Altjahre schreibgeschützt, Historie in der Detailansicht lesbar |
| Rahmenverträge | 3.967 von 16.689 ohne Anfrage und ohne Maßnahme, 3.311 schon vor 2025 storniert | stornierte ohne Bezug ins Archiv |
| Hostaufträge | 30.971 Aufträge, davon 480 offen; JSON-Inhalte 2026 allein 21 MB | JSON-Inhalt nach 90 Tagen löschen, Status bleibt |
| Änderungsprotokoll | 44.044 von 114.486 Einträgen sind reine „Migriert“-Vermerke ohne Feldinhalt | durch eine Kennzeichnung am Datensatz ersetzen |
| Schemata archiv und mig | 113 MB Rohtabellen und 44 MB Migrationsprotokoll | in eine eigene, schreibgeschützte Archivdatei verschieben, Datenbank verdichten |

**Drei Stufen:** 1. technisch (Schemata archiv und mig auslagern, verdichten: von 683 MB auf unter 80 MB), 2. Stammdaten (inaktive Vermittler und stornierte Rahmenverträge ohne Bezug ins Archiv), 3. Bewegungsdaten nach der Regel „laufendes Jahr + Vorjahr aktiv“. Echte Feldleichen gibt es kaum; leere Felder wie die Rückmeldefelder gehören zu neuen Funktionen der App und bleiben.

## C4. Fragen und Entscheidungen an den Fachbereich

Stand 12.12.2026. 39 Punkte für 7 Empfänger, davon **13 blockierend** und 17 wichtig. Interaktive Fassung als eigene Seite „Flottenanwendung – Input vom Fachbereich“.

Prioritäten: blockierend = ohne diesen Input geht der Teil nicht live · wichtig = geht mit Annahme, vorher bestätigen · nice-to-have = hält nichts auf.

### C4.1 Aktuariat (Sanierungsliste (AKK))

Liefert jährlich die Liste der Rahmenverträge mit Zielaktion und Renta-Kennzahlen. Die neue Anwendung liest sie im Modul Sanierung → AKK-Datei einlesen (erst prüfen, dann übernehmen).

| Nr | Input und Format | Schaltet frei | Priorität |
|---|---|---|---|
| AK-01 | **Echte AKK-Liste der Runde 2026, einmal roh und einmal final**. Zwei .xlsx unverändert: (a) die Datei, wie sie vom Aktuariat kommt, (b) die Importdatei, die 2026 tatsächlich in Access ging. Bleibt auf deinem Rechner, wir testen lokal. Falls nur anonymisiert möglich: Namen ersetzen, Spaltenköpfe, Formate und Zahlen unverändert lassen. | Echter Test des AKK-Imports (Spaltenerkennung, Prozentformate, Datumsformate, Konflikte). Zeigt, ob der Weg Rohliste → Importdatei in der Anwendung ganz entfallen kann. | blockierend |
| AK-02 | **Feldrollen je Aktion: Pflicht, Kann, Leer**. Die Spalte „Rückmeldung Fachbereich“ im Dokument Konzept_Excel_Aktionsimport_Fachbereich.docx (Stand 08.05.2026) ist noch leer. Am einfachsten als Excel: Zeilen = Felder, Spalten = Aktion 1–8, Zellen P / K / L. | Pflichtprüfung beim Import je Aktion, statt sie erst in der Maßnahme zu bemerken. Klärt, welche Spalten wir zusätzlich erkennen müssen (siehe Befund unten). | blockierend |
| AK-03 | **Definition der Renta-Kennzahlen und Einheiten**. Eine Seite: JBB, verdienter Beitrag 1 Jahr und mehrere Jahre, Schadenaufwand, Schadenquote (Basis, Bezugsjahre), Erwartung Sparte in % und €, Ergebnis bei Storno. Je Feld: Einheit (Prozentpunkte oder Bruch), Nachkommastellen. Dazu eine Beispielzeile mit den erwarteten Werten. | Richtige Übernahme und Anzeige; bestätigt Annahme A-SAN-08 (0,15 ohne Prozentformat = 15 %). Grundlage für Ergebnisrechnung und Abweichungsanalyse. | blockierend |
| AK-04 | **Termine der Runde 2027**. Liefertermin der AKK-Liste 2027 und Termin der Erstinformation. Dazu die Rückmeldetermine je Hauptfälligkeit als Tabelle mit den Spalten Hauptfaelligkeit, MailRueckmeldeDatum, MailRueckmeldeErinnerungDatum. | Legt den spätesten Umstiegstermin fest (Umstieg nur zwischen zwei Runden) und füllt die Fristen der Aktionsrunde 2027. | blockierend |
| AK-05 | **Zuschläge: wer setzt sie und welche Grenzen gelten**. Kurze Regel: Vorschlag Aktuariat oder Entscheidung Sachbearbeitung; zulässige Spanne. Dazu Antwort auf F-01: sind 142 Zuschläge über 100 % (bis 800 %) korrekt? | Plausibilitätsprüfung beim Import; Klärliste der Migration. | wichtig |
| AK-06 | **Tarif 2027: gibt es einen neuen Rechnerstand?**. Ja/Nein und Termin. Falls ja: die neue .xlsm, sobald freigegeben, und wer Tarifversionen freigibt (Q-A2). | Neue Tarifversion im Kern anlegen und mit Golden-Master gegenprüfen. Der Kern kennt heute nur FT 2026 V01. | wichtig |
| AK-07 | **SB-Rechner: Grundlage und erlaubte Stufen**. Antwort auf Q-A9: rechnet er auf dem Flottentarif (Neugeschäft) oder auf Bestandsverträgen in Sanierung (Ersparnis KH- und Kasko-SB)? Liste der erlaubten SB-Stufen je Sparte. | Bau des SB-Rechners (zuerst intern). Hält den Rest nicht auf. | nice-to-have |
| AK-08 | **Alternativen in der AKK-Liste?**. Soll das Blatt „Alternativen“ künftig mitkommen (SB-Varianten je Rahmenvertrag)? Wenn ja: eine Beispieldatei. | Import der Alternativen statt Pflege von Hand in der Maßnahme. | nice-to-have |

### C4.2 Fachbereich Sanierung (BAP / iBAP)

Arbeitet die Maßnahmen ab, schreibt Vermittler an und gibt an Bot Sandra weiter.

| Nr | Input und Format | Schaltet frei | Priorität |
|---|---|---|---|
| SAN-01 | **Folge nach Fristablauf ohne Rückmeldung bestätigen**. Tabelle Aktion 1–8 → Folge (Kündigung, Umsetzung wie angeboten, keine), Erinnerung vorher ja/nein, Erinnerungsfrist. Heute angenommen (A-SAN-01/02, Q-A7): Aktion 1–3 Kündigung, 4–5 Umsetzung, 6–8 keine; immer erst Erinnerung; nie automatisch, nur per Knopf. Offen: Aktion 3 hat in der Mail 2026 keinen Kündigungssatz. | Fristenseite und Folgen im Echtbetrieb. | blockierend |
| SAN-02 | **Mail-Anlagen und Texte 2027**. Finale Dateien in der Ordnerstruktur wie MailAnhang/2026 (Nachtrag mit/ohne Gewinnbeteiligung, Klauseltext, Info-PDF), Regel wann „mit“ und wann „ohne“ Gewinnbeteiligung, Mailtexte und Signaturen 2027. | Versand im Modus ECHT; dort blockiert eine fehlende Pflichtanlage den Versand. | blockierend |
| SAN-03 | **Offene Bot-Vorgänge vor dem Umstieg abarbeiten**. Zusage und Datum: offene Vorgänge (Probelauf 480) und aktive Sperren (4) auf 0. Alternativ Liste der Vorgänge, die im neuen System verworfen werden dürfen. | Umstieg der Sanierung ohne doppelte Host-Aufträge (DQ-S23). Bot-Importgrenze = Umstiegszeitpunkt. | blockierend |
| SAN-04 | **Gründe-Katalog 2027 und seine Merkmale**. Export aus Sanierung → Einstellungen → Gründe; je Grund ankreuzen: führt zur Kündigung, kein Bot-Export, fachlich leer, Zuschlag Pflicht. Dazu Q-A11: gibt es weitere Texte mit Steuerungswirkung außer „kein bot“, „Kündigung durch Württembergische“, „keine Relevanz“? | Steuerung über Merkmale statt Wortlaut für die Runde 2027. | wichtig |
| SAN-05 | **Klärfälle der Migration (Sanierung)**. Entscheidung je Liste, nicht je Fall: 23 + 1 Widersprüche Kündigungsgrund ↔ Kündigungsflag (F-02), 103 Mehrfach-Maßnahmen und „Aktion 2 Teil 1/Teil 2“ 2024 (F-03), 317 Rahmenpolicen ungültig/unbekannt. Wer gibt frei, bis wann (F-06)? | Go für die Migration; Rest später über Arbeitsliste. | wichtig |
| SAN-06 | **Rückmelde-Link für Vermittler ja oder nein**. Entscheidung: Vermittler antwortet per persönlichem Link ohne Anmeldung, die Sachbearbeitung übernimmt (A-SAN-06). Braucht zusätzlich DS-02 und IT-06. | Link in der Aktionsmail ein- oder ausschalten. | wichtig |
| SAN-07 | **Restliche Annahmen abzeichnen**. Ein Häkchen je Zeile: A-SAN-03 (inaktive Bot-Regel = kein Export), A-SAN-04 (Sperre = offener Auftrag), A-SAN-05 (Vertriebsweg im Export), A-SAN-07 (Nachpflege legt nichts an), A-SAN-09 (mehrere Maßnahmen je Rahmenpolice und Jahr). | Dokumentierte Abnahme. | nice-to-have |

### C4.3 Fachbereich Anbahnung und Underwriting (Anfrage, Angebot, Tarif)

Rechnet Angebote, verschickt sie und pflegt den Status.

| Nr | Input und Format | Schaltet frei | Priorität |
|---|---|---|---|
| UW-01 | **2–3 echte Angebote, wie sie beim Kunden ankommen**. Je Fall das PDF bzw. die Kunden-Excel genau so, wie verschickt, und die zugehörige Rechner-Datei (.xlsm). Mischung: eine Mittelflotte über den Außendienst, eine Großflotte über Makler, eine mit Alternativangebot. Dazu Pflichttexte (Rechtshinweise, Bindefrist, Unterschrift). | Nachbau der Kundenausgabe (O-01, G-03) statt des heutigen Vorschlag-PDFs; gleichzeitig zusätzliche Golden-Fälle. | blockierend |
| UW-02 | **Rollenmatrix**. Excel: Person (Kennung) × Rollen (LESEN, SACHBEARBEITUNG, STAMMDATEN, ADMIN, SANIERUNG) × Tarifrolle (vertrieb, underwriter, underwriter-eng, backoffice, supervisor). Dazu: wer bekommt „Betrieb“ (technische Sicht), wer öffnet abgeschlossene Anfragen wieder (Supervisor, G-02). | Go-live: migrierte Benutzer sind ohne Passwort und Rollen (DQ-V07). | blockierend |
| UW-03 | **Statusnamen bestätigen**. Die acht Namen der Anfrage (Eingegangen, Daten angefordert, Angebot abgegeben, Keine Rückmeldung, Angenommen, Vom Kunden abgelehnt, Kein Angebot, Importiert) so lassen oder neue Wörter nennen. Dazu die Liste der Absagegründe für die Gewinn-/Verlustanalyse. | Endgültige Oberfläche und Kennzahlen. | wichtig |
| UW-04 | **Nachlassgrenzen: AO-Fehler im Original**. Entscheidung zu A-01: die erweiterte AO-Nachlassgrenze wirkt im Excel nur in der Gesamtprüfung, nicht beim Ergänzen. Fehler beheben oder 1:1 behalten? Und: sollen Grenzen künftig je Rolle gelten (O-07)? | Rechner-Regel festschreiben. | wichtig |
| UW-05 | **KI-Anbindung statt Bot Ali**. Zwei bis drei echte JSON-Dateien aus der KI bzw. Bot Ali (anonymisiert reicht) und die Feldliste. Antworten auf Q-A1 (welche Felder, gibt es eine KI-Anfrage-ID) und Q-A3 (Rolle der Datenbankimportkopie). | Neue Schnittstelle KI → Anfrage (G-07); bis dahin manuelle Anlage. | wichtig |
| UW-06 | **Klärfälle der Migration (Anbahnung)**. Entscheidung je Liste: 50 Rahmenpolicen leer/ungültig, 24 Flottennamen leer, 97 Dubletten-Gruppen, 5 Testdatensätze. F-07: Bedeutet das Datum der Excel-Spalte „Anfrage eingegangen bzw. Abgabe/Ablehnung“ Eingang oder Abgabe? F-08: werden „DBV im Maklervertrieb“ und „Herkunftsblatt“ noch gebraucht? | Eingangsdatum der 10.526 Altanfragen richtig kennzeichnen; Go für die Migration. | wichtig |
| UW-07 | **Weitere Prüffälle für den Rechner**. 5–10 echte gerechnete Fälle als .xlsm, gezielt: Sonderfahrzeuge (700er), Omnibus 651 Fern-/Nahverkehr, Leasing, gesetzliche Deckung mit Mittelflotte, „Nein“ auf Rückfragen. Ein Teil davon in echtem Microsoft Excel nachgerechnet (O-03). | Mehr Sicherheit, dass der Kern centgenau rechnet. | nice-to-have |
| UW-08 | **Nach „Angebot angenommen“**. Q-A4: Was heißt KU, was passiert nach der Annahme (Antrag, Policierung), gehört das zur neuen Strecke? Q-A5: Wie sehen Alternativangebote fachlich aus? | Ausbau Annahme per Klick und Nachfass-Automatik. | nice-to-have |

### C4.4 Vertrieb und Führung (Dashboards, Agenturen)

Sieht die Kennzahlen: Führungskräfte die eigene RD/VD, Agenturen nur ihre eigenen Fälle.

| Nr | Input und Format | Schaltet frei | Priorität |
|---|---|---|---|
| VT-01 | **Was Agenturen sehen dürfen**. Je Kennzahl ja/nein: Beträge, Annahmequote, Schadenquote, Absagegründe, Budget (Q-A8, A-REP-01). Heute: nur Mengen, alles andere aus; freischaltbar ohne Codeänderung. | Agentur-Sicht im Echtbetrieb. | wichtig |
| VT-02 | **Zuordnung Benutzer ↔ Vermittler und RD/VD**. Liste: Führungskraft → RD/VD; Agentur-Benutzer → Vermittlernummer bzw. Maklersammelnummer. Ist „ein Agentur-Benutzer = genau ein Vermittler“ richtig (A-REP-02)? | Zeilenrechte in den Dashboards. | wichtig |
| VT-03 | **Vertriebsbudget 2027**. Budget je RD/VD und Budget Direktionsbeauftragter je Vertriebsweg für 2027 (wie AdminVertriebsbudget). | Budget und Verwendung im Sanierungs-Dashboard 2027. | wichtig |
| VT-04 | **Vertriebsweg: 6 Werte oder 3**. Das Altsystem kennt WV Stamm-Orga, Makler, Wüstenrot, Bako, Sonstige, unbekannt; die Anwendung gruppiert in Makler, Außendienst, Sonstige und behält den Originalwert. Reicht das fürs Reporting, oder braucht ihr Wüstenrot und Bako getrennt (E-05, Q-A14 „Wuero“)? | Filter im Reporting. | nice-to-have |

### C4.5 IT und Betrieb (Plattform, Mail, Bots)

Stellt die Umgebung bereit. Heute läuft alles lokal auf dem Arbeitsplatzrechner, ohne CI.

| Nr | Input und Format | Schaltet frei | Priorität |
|---|---|---|---|
| IT-01 | **Zielumgebung**. Konzernstandard (Q-A12) und ein Ansprechpartner. Konkret: Server oder Container mit Java 21, PostgreSQL-Datenbank (Name, Benutzer), interne URL mit TLS, Datensicherung, Zugang für Updates. | Echtbetrieb statt Arbeitsplatzrechner. | blockierend |
| IT-02 | **Mailserver und Absender**. SMTP-Host, Port, Anmeldung, Absenderadresse (persönlich oder Team-Postfach, Q-A6), ein Testpostfach. Freigabe, dass die Anwendung direkt versendet statt Outlook-Entwürfe zu erzeugen. | Mailmodus TEST und danach ECHT; bis dahin nur .eml-Dateien. | blockierend |
| IT-03 | **Pfade der Produktions-Backends und Lesezugriff**. Netzpfade von AnbahnungsDB-Backend und BAP-Sanierung-Backend, Ordner der Gesamt*.xlsx, Zeitfenster ohne aktive Sitzungen für die Kopie. Für Altangebote: Pfad des Laufwerks und grobe Menge (Anzahl Dateien, GB). | Nachzählung gegen Produktion (K-02), Generalprobe, Umstieg. | blockierend |
| IT-04 | **Bot Sandra im neuen System**. RPA-Team: Export- und Rückmeldeordner in der neuen Umgebung oder REST mit Bot-Benutzer; eine Bot-Testumgebung für einen Testvorgang. Langfristig Q-A10: gibt es eine Host-API? | Go-Kriterium Sanierung: ein erfolgreicher Testvorgang. | wichtig |
| IT-05 | **Firmen-Login**. App-Registrierung in Entra ID (Tenant-ID, Client-ID, Redirect-URI) und welche AD-Gruppen auf welche Rolle zeigen. | Anmeldung ohne eigene Passwörter (G-05). Start geht auch mit lokalen Passwörtern. | wichtig |
| IT-06 | **Zugang für Vermittler von außen**. Ob und wie Agenturen und Makler die Anwendung erreichen (Internet, Reverse Proxy, Login für Externe). | Rückmelde-Link, Agentur-Dashboards, später Portal und SB-Rechner. | wichtig |
| IT-07 | **Build und Tests auf einem Server**. Ein Build-Server (z. B. GitHub Actions oder interner Jenkins) für die 47 Tests. | Jede Änderung automatisch geprüft statt nur lokal. | nice-to-have |

### C4.6 Datenschutz und Recht (Fristen, Freigaben)

Eine Migration ist eine neue Verarbeitung und braucht Rechtsgrundlage und Frist.

| Nr | Input und Format | Schaltet frei | Priorität |
|---|---|---|---|
| DS-01 | **Aufbewahrungsfristen und Löschregeln**. Tabelle Datenart → Frist → ab welchem Ereignis → was danach passiert. Mindestens für: nicht zustande gekommene Angebote (7.416), stornierte Vermittler (79.570), ausgeschiedene Benutzer, Maßnahmen und Mails, Bot-Protokolle, Altangebotsdateien (Q-A13, F-04, K-07). | Was überhaupt migriert wird. Abgelaufenes bleibt nur im eingefrorenen Access-Stand bis zur Löschung. | blockierend |
| DS-02 | **Freigabe Rückmelde-Link und Agentur-Sicht**. Prüfung: persönlicher Link ohne Anmeldung (48 Zeichen Zufall, zeigt nur die eigene Maßnahme) und Kennzahlen für Agenturen. | SAN-06 und VT-01 einschalten. | wichtig |
| DS-03 | **Kontaktdaten ausgeschiedener Benutzer**. Entscheidung E-09: nur Kennung und Name übernehmen (Empfehlung), Telefon und Anschrift bleiben im Access-Stand. | Benutzer-Migration. | wichtig |
| DS-04 | **Echtdaten auf dem Arbeitsplatz für Tests**. Ist die Generalprobe mit Produktionskopien auf dem Arbeitsplatzrechner erlaubt, oder nur die anonymisierte Kopie (gibt es schon) bzw. nur auf dem Server? | Wo und womit getestet wird. | nice-to-have |

### C4.7 Marke und Kommunikation (Erscheinungsbild)

Die Oberfläche folgt dem Auftritt der Württembergischen.

| Nr | Input und Format | Schaltet frei | Priorität |
|---|---|---|---|
| MK-01 | **Hausschrift WWType**. Lizenz für interne Webanwendungen und die Dateien als .woff2 (Regular, Semibold, Bold). | Hausschrift statt Ersatzschrift Source Sans 3; die Einbindung ist vorbereitet. | nice-to-have |

### C4.8 Migrationspfad

**Empfehlung: übernehmen (Variante C), ein gemeinsamer Umstieg zwischen zwei Aktionsrunden** – nach dem letzten Bot-Vorgang der Runde 2026, vor dem Import der AKK-Liste 2027. Die Migration ist gebaut; im Probelauf stimmten alle Mengen und Summen auf den Cent. Ein Neustart nur mit neuen Fällen macht die Dublettenprüfung blind, lässt laufende Anfragen monatelang in Access und nimmt der Sanierung die Vorjahre. Vorher nötig: Fristen (DS-01), Generalprobe mit Produktionskopie (K-02), ca. 60 Klärfälle Schwere K, offene Bot-Vorgänge auf 0, Abnahme 20 + 20 Stichproben, Rückfallfrist festlegen.

### C4.9 Frühere Fragen Q-A1 bis Q-A14

Die Fragen aus der ersten Analyse stecken jetzt in den Punkten oben. Die Tabelle zeigt, wo.

| Frage | Kurz | jetzt in |
|---|---|---|
| Q-A1 | Wie befüllt die KI den Tarifrechner heute technisch (Excel direkt, Vorlage, Copy-Paste)? Welche Felder liefert die KI genau, und ist die … | UW-05 |
| Q-A2 | Geklärt: 1:1-Nachbau (umgesetzt, siehe Stand der Umsetzung). Offen bleibt: Wer verantwortet Tarifversionen und deren Freigabe? | AK-06 |
| Q-A3 | Welche Rolle hat die „Datenbankimportkopie“ des Core-Add-ins? Erzeugt Bot Ali aus dieser Excel-Kopie die JSON-Datei? | UW-05 |
| Q-A4 | Wofür steht „KU“ (Weiterleitung KU, KU-Maske) und was passiert nach „Angebot angenommen“ (Policierung, Antrag)? Gehört die Policierung … | UW-08 |
| Q-A5 | Wie sollen Alternativangebote im Anbahnungsprozess fachlich aussehen (andere SB, andere Konditionen, andere Fahrzeugauswahl)? | UW-08 |
| Q-A6 | Sollen Mails direkt aus der Anwendung versendet werden (statt Entwurf), und mit welchem Absender (persönlich oder Team-Postfach)? | IT-02 |
| Q-A7 | Welche Regeln gelten bei ausbleibender Rückmeldung genau (Kündigung vs. Standard-Sanierung/-Anpassung je Aktion)? Soll das automatisch … | SAN-01 |
| Q-A8 | Welche Kennzahlen sollen Agenturen/Makler sehen dürfen (eigene Angebote, Annahmequote, Sanierungsergebnisse, Budget)? Wie ist die … | VT-01 |
| Q-A9 | SB-Rechner: Soll er auf dem Flottentarif (Neugeschäft) oder auf Bestandsverträgen in Sanierung (Ersparnis KH-/Kasko-SB) rechnen? Welche … | AK-07 |
| Q-A10 | Bleibt Bot Sandra mittelfristig, oder gibt es eine Host-API? Gleiches für Bot Ali. | IT-04 |
| Q-A11 | Sind die Gründe-Kataloge mit den Wörtern „kein bot“, „Kündigung durch Württembergische“, „keine Relevanz“ vollständig, oder gibt es … | SAN-04 |
| Q-A12 | Welche Konzernstandards gelten für Technik (Java/.NET, DB, BI)? Teilweise beantwortet: Java 21/Spring Boot mit H2 oder PostgreSQL im … | IT-01 |
| Q-A13 | Aufbewahrungsfristen und Löschkonzept für Angebote, Maßnahmen, Mails und Bot-Protokolle? | DS-01 |
| Q-A14 | Reporting „Wuero“: was ist das Segment fachlich, und ist die Präfixlogik (WV/Makler) verlässlich? | VT-04 |

## C5. Annahmen zur Bestätigung

Die neue Lösung arbeitet an diesen Stellen mit Annahmen. Sie sind gebaut, sollten aber vom Fachbereich bestätigt werden.

### C5.1 Annahmen aus der Analyse der heutigen Lösung

- [A] Die Entwicklungs-Datenbanken entsprechen strukturell der Produktion (BotLog enthält nur Umgebung „Produktion“, also Produktivdaten-Kopie).
- [A] Die Release-Stände 1.0.1–1.0.6 des Core-Add-ins unterscheiden sich nur technisch; 1.0.6 ist maßgeblich (version.txt).
- [A] Formularkopien mit Datumsstempel und `Archiv`-Dateien sind Sicherungen ohne eigene Fachlichkeit.
- [A] Die Tarif-Faktortabellen in den versteckten Blättern sind die maßgebliche Quelle und gehören zur Tarifversion FT 2026 V01.


### C5.2 Annahmen in der neuen App

| ID | Annahme | Quelle |
|---|---|---|
| A-SAN-01 | Folge nach Fristablauf ohne Rückmeldung: Aktion 1–3 Kündigung „keine Rückmeldung“, Aktion 4–5 Umsetzung wie angeboten, Aktion 6–8 keine Folge; immer per Knopf, nie automatisch | Modul Sanierung, Q-A7 |
| A-SAN-02 | Bei Aktionen mit Zustimmung ist nach Fristablauf zuerst eine Erinnerung fällig, die Folge kommt nach der Erinnerungsfrist | Modul Sanierung |
| A-SAN-03 | Eine inaktive Bot-Regel heißt: kein Vorlauf, die Maßnahme wird nicht exportiert | Modul Sanierung |
| A-SAN-05 | Vertriebsweg im Export: Wert aus dem Bestand, sonst Makler → „Makler“, Außendienst → „WV Stamm-Orga“ | Modul Sanierung |
| A-SAN-07 | Import-Modus Nachpflege ändert nur bestehende Maßnahmen | Modul Sanierung |
| A-SAN-08 | Prozentwerte zwischen 0 und 1 ohne Prozentformat sind Brüche (0,15 = 15 %) | Modul Sanierung |
| A-SAN-09 | Eine Maßnahme ist über Rahmenpolice, Jahr und Aktion eindeutig; mehrere je Rahmenpolice und Jahr sind erlaubt | Modul Sanierung |
| A-REP-01 | Agenturen sehen bis zur Entscheidung nur eigene Vorgänge und Mengen, keine Beträge und Quoten | Reporting, Q-A8 |
| A-REP-02 | Ein Agentur-Benutzer gehört zu genau einem Vermittler | Reporting |
| A-REP-03 | Vertriebsweg und RD/VD kommen aus den Vermittler-Stammdaten | Reporting |
| G-03 | Das Angebots-PDF ist ein erster Vorschlag aus den Ergebnisdaten, kein 1:1-Nachbau der Output-Blätter | Angebotsstrecke, Z-04 |
| O-05 | Fehler im Original (AONuser): beheben oder beibehalten? | Tarifkern |
| O-07 | Nachlassgrenzen bleiben Tarifparameter je Version, nicht je Rolle | Tarifkern |

## C6. Was wir selbst nachziehen

Der AKK-Import erkennt `SanierungBapVollkaskoSbEuro` und `SanierungBapTeilkaskoSbEuro` (Access-Namen) nicht, ebenso u. a. Mehrbeitrag, Gesamtergebnis, Kündigung, Bemerkungen je Grund, Ergebnisbeeinflussung und Mailadressen. Wird mit der echten AKK-Datei (AK-01/AK-02) ergänzt und getestet.

---

# Anhang

## Methodik

- Access: Tabellen, Abfragen, Beziehungen und Objektlisten mit mdbtools ausgelesen; VBA-Quelltext aus `MSysAccessStorage` rekonstruiert und mit oletools dekomprimiert (alle Module vollständig lesbar).
- Excel: Blattstruktur und Formeln mit openpyxl, VBA mit olevba.
- Word: Konzept mit pandoc.
- Daten nur aggregiert ausgewertet; keine Personendaten in dieses Dokument übernommen.
- Extrahierter Quelltext liegt als Arbeitsgrundlage für die nächsten Schritte vor und kann bei Bedarf als Anhang bereitgestellt werden.

# Datenmigration aus den Access-Datenbanken (Variante C)

Schritt-für-Schritt-Anleitung für den echten Lauf unter Windows: [migration-anleitung.md](migration-anleitung.md).

Grundlage ist die Analyse „Datenmigration – Analyse und Vorgehen“, Kapitel 13 (Projektordner, nicht im Repository).
Variante C bedeutet:

- **Der Kern wird transformiert.** Das sind Stammdaten, Anfragen mit Statushistorie und Änderungsprotokoll,
  Maßnahmen mit allen Fachtabellen sowie die Konfiguration (Aktionsrunden, Gründe-Katalog, Vertriebsbudget).
- **Alles andere wird 1:1 archiviert.** Jede Access-Tabelle und die Jahres-Excel „Gesamt*.xlsx“ landen als
  Rohtabellen im Schema `archiv` derselben Datenbank. Nur Laufzeittabellen werden nicht archiviert (aktive Sessions,
  Pfadhilfe, Bot-Sperre).
- **Die Access-Dateien werden nur gelesen**, über Jackcess ohne ODBC-Treiber. Kopien reichen.

## Kurz: so läuft ein Probelauf

```bash
mvn -DskipTests package
java -jar flotte-app/target/flotte-app-0.1.0-SNAPSHOT.jar --spring.profiles.active=migration \
  --flotte.migration.anbahnung=/pfad/AnbahnungsDB_BE.accdb \
  --flotte.migration.sanierung=/pfad/BAP_Database_BE.accdb \
  --flotte.migration.excel-ordner=/pfad/AnbahnungsDB/Admin/Import
```

Das Profil `migration` sorgt für Folgendes:

- **Eigene Datenbank.** Es schreibt in eine eigene H2-Datei `./daten-migration/flotte`, nie in `./daten`.
- **Keine Demo-Daten.** Demo-Daten sind ausgeschaltet.
- **Beenden nach dem Lauf.** Die Anwendung beendet sich danach mit diesen Exitcodes:
  - `0`: Abgleich ohne Abweichung
  - `2`: Abweichung im Abgleich
  - `1`: Fehler, die Transaktion des Kerns ist zurückgerollt

Der Bericht steht unter `./daten-migration/berichte/migration-<lauf>.md`. Er enthält nur Zahlen: Mengen, Summen,
Archivzeilen und Befunde je Regel.

Nach einem erfolgreichen Lauf kann man die Anwendung auf der migrierten Datenbank ansehen:

```bash
java -jar flotte-app/target/flotte-app-0.1.0-SNAPSHOT.jar --flotte.start.demo-daten=false \
  "--spring.datasource.url=jdbc:h2:file:./daten-migration/flotte;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;AUTO_SERVER=TRUE"
```

Die migrierten Benutzer haben keine Rollen und kein Passwort. Anmelden kann man sich mit dem Administrator. Rollen
werden in der Benutzerverwaltung neu vergeben (DQ-V07).

### Einstellungen (`flotte.migration.*`)

| Einstellung | Bedeutung |
|---|---|
| `anbahnung`, `sanierung` | Pfade der beiden Access-Backends (Pflicht) |
| `excel-ordner` | Ordner mit `Gesamt*.xlsx`; optional, nur Archiv. Inhaltsgleiche Dateien werden über SHA-256 nur einmal geladen |
| `modus` | `TEST`, `GENERALPROBE` oder `PRODUKTION`; dient nur der Kennzeichnung im Protokoll |
| `anonymisieren` | Personendaten beim Lesen ersetzen (Testkopie, siehe unten) |
| `schluessel` | Geheimer Schlüssel für die Anonymisierung, mindestens 12 Zeichen. Besser über die Umgebungsvariable `FLOTTE_MIGRATION_SCHLUESSEL` setzen |
| `neu-aufbauen` | Daten früherer Läufe zuerst entfernen (siehe Wiederholen) |
| `danach-starten` | Nach dem Lauf weiterlaufen statt beenden |
| `bericht-ordner` | Ablage der Berichte |

Für PostgreSQL setzt man `FLOTTE_MIGRATION_DB_URL`, zum Beispiel auf
`jdbc:postgresql://localhost:5432/flotte_migration`. Der Benutzer kommt aus `FLOTTE_DB_USER` und `FLOTTE_DB_PASSWORT`.

## Sicherheitsnetz und Rückweg

1. **Code:** Die Migration liegt nur im Branch `claude/project-thread-a1vltm`. `main` bleibt unverändert.
   - Solange der Pull Request nicht gemergt ist, ist der alte Stand einfach `main`.
   - Wer den Stand zusätzlich festhalten will, legt auf GitHub unter Releases einen Tag
     `stand-vor-migration-c` auf den heutigen `main` an.
2. **Datenbank:** Die Migration läuft nur in eine eigene, leere Datenbank.
   - Ein Schutz bricht ab, wenn Anfragen, Maßnahmen, Vermittler, Rahmenverträge, Hostaufträge oder Vertriebsbudgets
     vorhanden sind, die nicht aus der Migration stammen.
   - Die produktive Datei `./daten/flotte.mv.db` wird nie angefasst.
3. **Kompatibilität:** Es gibt **kein neues Flyway-Skript**.
   - Das Werkzeug legt nur die Schemata `mig` (Protokoll) und `archiv` (Rohdaten) selbst an.
   - Eine migrierte Datenbank lässt sich deshalb auch mit dem Stand von `main` öffnen.
   - Fachlich nutzen die migrierten Daten nur Werte, die `main` schon kennt. Anfragen bekommen zum Beispiel die
     Quelle `IMPORT`, keine neue Quelle `MIGRATION`.
4. **Sicherung vor jedem Lauf:**
   - H2: Anwendung beenden und den Ordner `daten-migration` kopieren.
   - PostgreSQL: `pg_dump -Fc flotte_migration > vor-lauf.dump`.
   - Zurück geht es durch Zurückkopieren bzw. `pg_restore --clean`.
5. **Alte Access-Lösung:** Sie bleibt bis zum Cut-over je Modul führend und unverändert nutzbar.

## Wiederholen und Zurücknehmen

Jeder geschriebene Satz steht mit Alt-ID in `mig.schluessel`:

- `ANGELEGT` bedeutet neu angelegt.
- `ZUGEORDNET` bedeutet einem schon vorhandenen Satz zugeordnet, etwa dem Administrator, einem Wert der Werteliste,
  einem Grund aus dem Katalog 2026 oder der Aktionsrunde 2026.

Ein zweiter Lauf in dieselbe Datenbank bricht ab, solange `neu-aufbauen` nicht gesetzt ist. Mit
`--flotte.migration.neu-aufbauen=true` passiert Folgendes:

- Alles, was als `ANGELEGT` registriert ist, wird gelöscht.
- Zuordnungen werden gelöst.
- Das Schema `archiv` wird entfernt.
- Danach läuft die Migration neu.

Der Test `MigrationTest` prüft, dass danach dieselben Mengen herauskommen.

## Was wohin geht (Kern)

| Ziel | Quelle | Regeln |
|---|---|---|
| `benutzer` | `tbl_Person` ∪ `Benutzer` (UserID ohne Groß-/Kleinschreibung) | Tarifrolle `vertrieb`, keine Rollen, kein Passwort. `aktiv` aus `GueltigBis` (vor 2001 = unbegrenzt). E-Mail nur bei aktiven |
| `werteliste` | `tbl_Branche`, `tbl_Vorversicherung` | Werte, die es in der Werteliste der Tarifversion nicht gibt, werden **inaktiv** angelegt. Altdaten zeigen sie an, neue Anfragen bieten sie nicht an |
| `vermittler` | `tbl_Vermittler` + `Vertreterstammdaten` + `VertreterMailZusatz` | Das jüngere `GeaendertAm` gewinnt, einseitig gefüllte Werte werden immer übernommen (DQ-V01). Vertriebsweg: Makler → MAKLER, WV… → AUSSENDIENST, sonst SONSTIGE. Der Wortlaut bleibt in `vertriebsweg_bestand`. Ohne Namen: „(ohne Namen)“ |
| `rahmenvertrag` | `Rahmenpolicen` | Status 0 → AKTIV, 90 → STORNIERT. Hauptfälligkeit `TT.MM.` → `TT.MM`. Tarifart aus `Rahmennr`. Fehlende Rahmenpolicen von Maßnahmen bekommen einen Platzhalter mit Status `UNBEKANNT` (DQ-S03) |
| `anfrage` | `tbl_Angebot` | **ID = AngebotID**, Quelle `IMPORT`. Eingangsdatum: Status 1 → Status 8 → `ErstelltAm` (DQ-A01). Leere Rahmenpolice → `UNBEKANNT-<ID>`, leerer Flottenname → „(ohne Namen)“ |
| `anfrage_status_historie` | `tbl_AngebotStatusHistorie` | Weicht der aktuelle Status von der Historie ab oder fehlt sie, entsteht ein Eintrag des Benutzers `MIGRATION` (DQ-A07/A08) |
| `audit_eintrag` | `tbl_Aenderungsprotokoll`, `MassnahmeChangeLog` | Quelle FORMULAR → UI, JSON_IMPORT → IMPORT, sonst SYSTEM. Dazu je Anfrage und Maßnahme ein Vermerk `MIGRIERT` |
| `aktionsrunde` | `AdminJahr` | 2023 mit Beitragsbasis „verdienter Beitrag“. 2026 wird der vorhandenen Runde zugeordnet |
| `grund` | die sechs Admin-Gründe-Tabellen + `tbl_AktionswechselMapping` | Gleicher Wortlaut (Jahr, Aktion, Bereich, Ja/Nein) wird dem Katalog 2026 zugeordnet, sonst neu angelegt. Merkmale über `GrundKatalog.merkmale`. Der **leere Grund** des Altsystems (Vorbelegung „nichts gewählt“) wird im Ziel zu NULL (DQ-S25) |
| `massnahme` | `Massnahme` + `MassnahmeRenta` + `MassnahmeMailEinstellung` | **ID = MassnahmeID**. Prozentwerte bleiben Prozentpunkte. Gesamtergebnis 0 → leer (DQ-S13). Signatur Taskforce → TEAM. Erledigt ohne Zeitstempel: letzter echter Wechsel auf Erledigt, sonst leer (DQ-S14) |
| `massnahme_variante` | `MassnahmeAlternativAngebote` | Je belegtem Block eine Variante. Bei Dubletten gewinnt die jüngere ID |
| `massnahme_status_historie` | `MassnahmeStatusHistorie` | FORMULAR → UI, SYSTEM → REGEL, INITIALISIERUNG → IMPORT |
| `massnahme_bemerkung` | `MassnahmeBemerkung` | Leere und verwaiste Bemerkungen bleiben im Archiv |
| `massnahme_abweichung` | `MassnahmeDatenlage` + Einmalzahlung/Beitragsabsenkung der Maßnahme | Grund aus dem Text des Datenlage-Katalogs. „Technischer Platzhalter“ wird mit Befund übernommen |
| `massnahme_budget`, `vertriebsbudget` | `MassnahmeErgebnisbeeinflussungVertriebsbudget`, `AdminVertriebsbudget` | „VD/RD-Budget“ → RD_VD, „Direktionsbeauftragter-Budget“ → DIREKTIONSBEAUFTRAGTER (WV → AUSSENDIENST, Makler → MAKLER) |
| `nachricht` + `massnahme_mail` | `MassnahmeMailVersand` | Status `ANGEZEIGT_ALTSYSTEM` (in Outlook angezeigt, nicht nachweislich versendet), Inhalt als Platzhalter. Mails ohne Maßnahme bleiben im Archiv |
| `hostauftrag` | `BotLog` | IMPORT_OK → IMPORT_OK. Manuell bereinigt/erledigt → MANUELL_ERLEDIGT. FEHLER, KEIN_KANDIDAT und nicht exportierte Vorbereitung → VERWORFEN. Offene Exporte → EXPORTIERT; sie **sperren** die Maßnahme, bis sie im neuen System erledigt oder verworfen sind (DQ-S23) |

Nicht im Kern, nur im Archiv:

- Felder ohne Ziel: Sanierungserwartung des Sachbearbeiters, `ZuschlagssatzUmgesetztGefordertProzent`,
  `AktionsabschlussTimeStamp`, `UwZuordnungUserId`
- ImportBOT-Protokoll
- Bot-Parameter und Priorisierung
- `MassnahmeBotBearbeitung` (in `BotLog` enthalten)

Werte, die nicht in eine Zielspalte passen, bleiben im Archiv vollständig erhalten. Im Ziel werden sie leer (Zahl)
oder gekürzt (Text), jeweils mit Befund `UEBERLAUF` bzw. `LAENGE`.

## Befunde und Abgleich

`mig.befund` enthält je Abweichung Regel (DQ-Nummern der Analyse), Schwere (K/H/M/N), Quelltabelle und Alt-ID. Das
ist die Klärliste für den Fachbereich. Nichts wird stillschweigend repariert.

`mig.abgleich` und der Bericht prüfen vier Dinge:

1. **Mengen:** gelesen = geladen + übersprungen (+ zusammengeführt).
2. **Existenz:** Jeder registrierte Satz steht in seiner Zieltabelle.
3. **Summen:** Angebotspreis, Gesamtergebnis, Mehrbeiträge, Datenlage, Budgets, Soll gegen Ist auf den Cent.
4. **Archiv:** Zeilen je Archivtabelle gegen die Quelle.

Die Ergebnisse bedeuten:

- **GELB:** Es fehlt nichts, aber Sätze wurden mit Befund nur ins Archiv übernommen.
- **ROT:** Unerklärte Abweichung, Exitcode 2.

## Anonymisierte Testkopie

Mit `anonymisieren=true` werden Personendaten **beim Lesen** ersetzt, sowohl im Kern als auch im Archiv:

- Namen, Kennungen, Mailadressen, Telefonnummern und Freitexte
- Rahmenpolicen und Vermittlernummern mit gültiger Prüfziffer und eindeutig

Gleiche Originale ergeben überall denselben Ersatz (HMAC-SHA-256 mit dem geheimen Schlüssel). Dadurch bleiben
Verknüpfungen und Dubletten erhalten. Beträge, Daten, Status und Kataloge bleiben unverändert, damit der
Summenabgleich identisch ist.

## Cut-over je Modul (Kurzfassung)

1. Generalprobe mit Echtdaten in eine eigene Datenbank (`modus=GENERALPROBE`). Den Bericht und die Klärliste mit dem
   Fachbereich durchgehen.
2. Offene Bot-Vorgänge im Altsystem abarbeiten (DQ-S23).
3. Access-Frontends schließen. Backends kopieren und Prüfsumme notieren (sie steht im Bericht).
4. Lauf mit `modus=PRODUKTION` in die neue, leere Produktivdatenbank, danach Sicherung.
5. **`flotte.sanierung.bot.importgrenze` auf den Cut-over-Zeitpunkt setzen.** Dann übergibt das neue System nur
   Maßnahmen an Bot Sandra, die nach der Umstellung erledigt werden. Ohne diese Einstellung würden im Probelauf 124
   Maßnahmen aus 2026 als „bereit“ gelten, die das Altsystem vielleicht schon anders behandelt hat.
6. Fallback bis zur Freigabe: Die Access-Backends bleiben unverändert liegen. Ein Rückweg heißt, mit den Kopien
   weiterzuarbeiten und die neue Datenbank zu verwerfen.

## Probelauf mit den Entwicklungskopien (Stand Daten bis 03.12.2026)

Der Lauf im Container auf H2 dauerte 23 s, mit Anonymisierung 57 s. Die Mengen und Summen waren ohne Abweichung,
das Gesamtergebnis GELB.

| Ziel | geladen | nur Archiv / Hinweis |
|---|---:|---|
| Benutzer | 140 | |
| Vermittler | 129.291 | 63.835 in beiden Backends zusammengeführt |
| Rahmenverträge | 16.372 + 317 Platzhalter | |
| Anfragen / Historie / Audit | 11.639 / 25.368 (+673 synthetisch) / 3.657 | |
| Gründe | 270 | 79 leere Gründe → NULL |
| Maßnahmen | 32.405 | |
| Varianten / Historie / Änderungen | 898 / 39.540 / 66.779 | |
| Bemerkungen | 17.284 | 20.924 ohne Text, 1 ohne Maßnahme |
| Mails | 19.198 | 3.460 ohne Maßnahme |
| Hostaufträge | 30.971 | 116 ohne Maßnahme; 480 offen (EXPORTIERT) |
| Abweichungen / Budgets / Vertriebsbudget | 799 / 2.298 / 19 | |
| Archiv | 44 Tabellen inkl. Excel (10.627 Zeilen aus 4 Dateien) | alle Zeilen vollständig |

Summen Soll = Ist:

- Angebotspreis 454.619.018,23 €
- Gesamtergebnis 126.336.787,20 €
- Sanierungs-Mehrbeitrag 55.672.529,18 €
- iBAP-Mehrbeitrag 38.663.793,66 €
- Datenlage 873.748,31 €
- Budgetverwendung 3.605.817,48 €
- Vertriebsbudget 3.756.008,00 €

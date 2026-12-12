# Anleitung: Saubere Migration mit Echtdaten (Windows)

Mit dieser Anleitung löschst du nach der Demo alles und lädst die Daten einmal sauber aus den aktuellen
Access-Datenbanken und den Jahres-Excel. Sie ist für deinen Rechner geschrieben. Alle Befehle stehen für
**PowerShell**.

Die Pfade gehen von dieser Ordnerstruktur aus:

```
C:\Users\<du>\Downloads\Flottenrechner\
├── flotten-tarifrechner\     alte Version (main) mit Ordner daten   → wird NICHT angefasst
├── flotte-migration-c\       neue Version mit Migration (Branch aus PR 5)
├── migration-quelle\         Kopien der Access-Datenbanken
└── migration-lauf\           Arbeitsordner: neue Datenbank, Logs, Berichte
```

Am Anfang setzt du einmal ein paar Variablen. Dann musst du die Pfade später nicht jedes Mal abtippen:

```powershell
$F    = "$env:USERPROFILE\Downloads\Flottenrechner"
$JAR  = "$F\flotte-migration-c\flotte-app\target\flotte-app-0.1.0-SNAPSHOT.jar"
$DBURL = "jdbc:h2:file:./daten-migration/flotte;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;AUTO_SERVER=TRUE"
```

---

## Schritt 1: Laufende Anwendung beenden

Alle laufenden Flotte-Anwendungen müssen aus sein. Sonst ist die Datenbankdatei gesperrt.

```powershell
Get-Process java -ErrorAction SilentlyContinue | Select-Object Id, StartTime, Path
Stop-Process -Id <Id aus der Liste>
```

Prüfen: http://localhost:8080 darf nicht mehr antworten.

## Schritt 2: Sichern, was es gerade gibt

Dabei wird nichts gelöscht, nur umbenannt. So kommst du jederzeit zurück.

```powershell
$stempel = Get-Date -Format "yyyyMMdd-HHmm"
if (Test-Path "$F\migration-lauf") { Rename-Item "$F\migration-lauf" "migration-lauf-demo-$stempel" }
if (Test-Path "$F\migration-quelle") { Rename-Item "$F\migration-quelle" "migration-quelle-demo-$stempel" }
```

Die Demo-Datenbank samt Bericht liegt danach in `migration-lauf-demo-<Datum>`. Brauchst du sie nicht mehr, löschst
du den Ordner später von Hand. Der Ordner `flotten-tarifrechner\daten` der alten Version bleibt, wie er ist.

## Schritt 3: Neuesten Programmstand holen und bauen

```powershell
cd "$F\flotte-migration-c"
git pull
mvn -DskipTests package
```

Prüfen: Die Ausgabe endet mit `BUILD SUCCESS`, und `$JAR` existiert (`Test-Path $JAR` liefert `True`).

## Schritt 4: Die aktuellen Quelldateien kopieren

Wichtig: Nimm die **aktuellen Produktiv-Backends**, nicht die Entwicklungskopien (`…Entwicklung.accdb`).

1. Alle Kolleginnen und Kollegen schließen die Access-Frontends. Bei einer Generalprobe reicht ein ruhiger Zeitpunkt.
2. Kopiere beide Backends in einen neuen Ordner:

```powershell
New-Item -ItemType Directory "$F\migration-quelle" | Out-Null
Copy-Item "<Pfad>\AnbahnungsDB_BE.accdb"           "$F\migration-quelle\anbahnung.accdb"
Copy-Item "<Pfad>\BAP-Sanierung_Database.accdb"    "$F\migration-quelle\sanierung.accdb"
```

3. Kopiere die Jahres-Excel `Gesamt*.xlsx` (AnbahnungsDB → Admin → Import) in einen eigenen Unterordner:

```powershell
New-Item -ItemType Directory "$F\migration-quelle\excel" | Out-Null
Copy-Item "<Pfad>\AnbahnungsDB\Admin\Import\Gesamt*.xlsx" "$F\migration-quelle\excel\"
```

Die Originale werden nie verändert. Die Migration liest nur die Kopien.

## Schritt 5: Migration ausführen

Lege das Admin-Passwort selbst fest. Dann musst du es nicht aus dem Log suchen:

```powershell
New-Item -ItemType Directory "$F\migration-lauf" | Out-Null
cd "$F\migration-lauf"
$env:FLOTTE_ADMIN_PASSWORT = Read-Host "Neues Admin-Passwort"
java -jar $JAR --spring.profiles.active=migration --flotte.migration.modus=PRODUKTION `
  --flotte.migration.anbahnung="$F\migration-quelle\anbahnung.accdb" `
  --flotte.migration.sanierung="$F\migration-quelle\sanierung.accdb" `
  --flotte.migration.excel-ordner="$F\migration-quelle\excel" *> migration.log
"Exitcode: $LASTEXITCODE"
```

Das dauert etwa eine halbe Minute. Danach beendet sich das Programm von selbst.

| Exitcode | Bedeutung | Was tun |
|---|---|---|
| 0 | Abgleich ohne Abweichung (GRÜN oder GELB) | weiter mit Schritt 6 |
| 2 | Abweichung im Abgleich (ROT) | Bericht ansehen, nicht produktiv nehmen, melden |
| 1 | Fehler, nichts wurde übernommen | Ende von `migration.log` ansehen und melden |

Hinweis: Lässt du `FLOTTE_ADMIN_PASSWORT` leer, wird ein Zufallspasswort erzeugt. Es steht dann in `migration.log`
(Zeile „Erster Start: Benutzer 'admin' mit Passwort …“).

## Schritt 6: Bericht prüfen

```powershell
Get-ChildItem "$F\migration-lauf\daten-migration\berichte" | Select-Object Name
notepad (Get-ChildItem "$F\migration-lauf\daten-migration\berichte\*.md" | Select-Object -Last 1).FullName
```

Was die Ergebnisse oben im Bericht bedeuten:

- **GRÜN:** Alles ist vollständig übernommen.
- **GELB:** Alles stimmt, einzelne Sätze gingen aber mit Begründung nur ins Archiv. Im Probelauf war das normal:
  - leere Gründe (79), sie werden im Ziel zu „keine Auswahl“
  - Bemerkungen ohne Text
  - Mails ohne Maßnahme
  - Bot-Vorgänge ohne Maßnahme
- **ROT:** Eine Menge oder eine Summe weicht ab. Diesen Stand nicht verwenden.

Zusätzlich prüfen:

- **Summen:** Alle Zeilen „Summe“ zeigen Differenz `0.00`.
- **Archiv:** Alle Zeilen „Archiv“ sind GRÜN.
- **Befunde je Regel:** Das ist die Klärliste für den Fachbereich. Einzelheiten mit Alt-ID stehen in der Tabelle
  `mig.befund`. Sie ist erreichbar über die H2-Konsole oder auf Nachfrage als Auswertung.

## Schritt 7: Anwendung auf der neuen Datenbank starten

Setze die **Bot-Importgrenze auf den heutigen Umstellungszeitpunkt**. Dann übergibt die neue Anwendung nur
Maßnahmen an Bot Sandra, die ab jetzt erledigt werden. Ohne diese Einstellung könnten bereits umgesetzte Maßnahmen
ein zweites Mal an den Host gehen.

```powershell
cd "$F\migration-lauf"
$grenze = Get-Date -Format "yyyy-MM-ddTHH:mm:ss"
Start-Process java -ArgumentList "-jar", $JAR, "--flotte.start.demo-daten=false", `
  "--spring.datasource.url=$DBURL", "--flotte.sanierung.bot.importgrenze=$grenze" `
  -RedirectStandardOutput app.log -RedirectStandardError app-fehler.log -PassThru | Select-Object Id
```

Notiere dir die angezeigte **Id**, damit du die Anwendung später beenden kannst.

Nach etwa 10 Sekunden ist die Anwendung unter http://localhost:8080 erreichbar. Melde dich mit Kennung `admin` und
dem Passwort aus Schritt 5 an.

Wichtig: Die Importgrenze muss **bei jedem Start** mitgegeben werden. Alternativ trägst du sie einmal fest in
`application.yml` ein.

## Schritt 8: Benutzer freischalten

Die Benutzer aus dem Altsystem sind vorhanden, aber **ohne Passwort und ohne Rollen**. Die Rechte aus Access werden
bewusst nicht übernommen.

1. Als `admin` die Benutzerverwaltung öffnen.
2. Je Person die Rollen setzen. Für die Sanierung ist das zum Beispiel SACHBEARBEITUNG und SANIERUNG, für
   Stammdatenpflege STAMMDATEN, für Lesende LESEN. Dazu ein Startpasswort vergeben.
3. Benutzer, die nicht mehr im Team sind, bleiben inaktiv.

## Schritt 9: Offene Punkte vor dem Echtbetrieb

- **Offene Bot-Vorgänge:** Im Probelauf waren es 480 (Regel DQ-S23).
  - Am besten werden sie vor Schritt 4 im Altsystem abgearbeitet.
  - Sonst sperren sie ihre Maßnahme in der neuen Anwendung, bis jemand sie dort erledigt oder verwirft.
- **Klärliste aus den Befunden mit dem Fachbereich durchgehen.** Wichtig sind vor allem:
  - Dubletten
  - Rahmenpolicen im falschen Format
  - Platzhalter-Rahmenverträge
- **Sicherung direkt nach der Migration:** Anwendung beenden, dann
  `Copy-Item "$F\migration-lauf\daten-migration" "$F\sicherung-nach-migration-$stempel" -Recurse`.

---

## Zurück, wenn etwas schiefgeht

| Situation | Rückweg |
|---|---|
| Migration bricht ab (Exitcode 1) | Es wurde nichts übernommen. Ursache beheben, dann den Ordner `migration-lauf` löschen oder umbenennen und ab Schritt 5 wiederholen |
| Migration noch einmal komplett neu | Anwendung beenden, `migration-lauf` umbenennen, ab Schritt 5. Alternativ im selben Ordner mit zusätzlich `--flotte.migration.neu-aufbauen=true` (entfernt alle migrierten Daten und lädt neu) |
| Neue Anwendung soll gar nicht genutzt werden | Anwendung beenden (`Stop-Process -Id <Id>`). Die Access-Datenbanken sind unverändert, ihr arbeitet dort einfach weiter |
| Alte Version (main) starten | Neue Anwendung beenden, dann `cd "$F\flotten-tarifrechner"` und `java -jar flotte-app\target\flotte-app-0.1.0-SNAPSHOT.jar`. Sie nutzt ihren eigenen Ordner `daten` |
| Zurück zur Demo-Datenbank | Anwendung beenden, `migration-lauf` umbenennen, `migration-lauf-demo-<Datum>` wieder in `migration-lauf` umbenennen, Schritt 7 |

## Beenden

```powershell
Stop-Process -Id <Id aus Schritt 7>
```

Weitere technische Details (Regeln je Tabelle, Abgleich, Anonymisierung) stehen in `docs/migration.md`.

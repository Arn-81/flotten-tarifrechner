# Betrieb auf einem Firmenrechner ohne Adminrechte

Die Gesamtanwendung läuft als einzelne JAR mit eigener, nur entpackter Java-21-Laufzeit. Es wird nichts installiert,
nichts in die Registry geschrieben und nichts aus dem Internet geladen. Alle Daten liegen im Unterordner `daten`.

## Profil `firmenrechner`

Gesetzt von `tools/firmenrechner/Flotte-starten.cmd` (`--spring.profiles.active=firmenrechner`):

| Einstellung | Wert | Grund |
|---|---|---|
| `server.address` | `127.0.0.1` | nur lokal erreichbar, daher kein Windows-Firewall-Dialog (der Adminrechte bräuchte) |
| Datenbank-URL | H2-Datei `./daten/flotte` **ohne** `AUTO_SERVER` | `AUTO_SERVER` öffnet einen zweiten TCP-Port auf allen Netzwerkkarten |
| `server.port` | `FLOTTE_PORT`, Standard 8080 | falls 8080 auf dem Firmenrechner belegt ist |
| `logging.file.name` | `./daten/flotte.log` | Admin-Passwort des ersten Starts und Fehler nachlesbar, auch wenn das Fenster zu ist |

Ohne `AUTO_SERVER` kann nur ein Prozess die Datenbankdatei öffnen. Migrationsläufe und Auswertungen mit externen
Werkzeugen deshalb nur bei beendeter Anwendung.

## Paket bauen

Auf einem Rechner mit Internetzugang:

```powershell
mvn package
.\tools\firmenrechner\paket-bauen.ps1      # lädt das Temurin-21-JRE und schreibt target\Flotte-Firmenrechner.zip
```

Liegt das JRE-ZIP schon vor: `-Jre <pfad-zum-zip>`. Inhalt des Pakets und Bedienung: `tools/firmenrechner/LIESMICH.txt`.

## Was trotzdem die IT braucht

* **AppLocker/WDAC:** Verbietet die Firmenrichtlinie Programme aus dem Benutzerprofil, startet `jre\bin\java.exe`
  nicht. Dann muss die IT den Ordner oder die signierte `java.exe` (Eclipse Adoptium) freigeben.
* **Echter Mailversand** (`flotte.mail.modus: ECHT`) braucht den SMTP-Server der Firma; standardmäßig werden Mails als
  `.eml` unter `daten\postausgang` abgelegt.

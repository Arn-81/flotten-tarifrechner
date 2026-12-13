# Codequalitätsbericht Flotten-Tarifrechner

Stand: 13.12.2026 · Autor: Arn

## Zusammenfassung

Die Codequalität ist gut: Nach SonarQube-Maßstäben würde das Quality Gate bestanden, mit den Ratings Zuverlässigkeit B, Sicherheit A und Wartbarkeit A. Alle 47 Tests sind grün, die Java-Zeilenabdeckung liegt bei 79 % und Duplikate gibt es kaum (0,3 %).

Die Schwächen sind klar eingrenzbar. Erstens ist der Tarifkern sehr komplex: 22 Methoden liegen über einer kognitiven Komplexität von 50, die meisten in `Modul1`. Das stammt weitgehend aus dem Excel/VBA-Original. Zweitens fehlen Tests für die Web-Oberfläche und für `tarifkern-web` vollständig. Drittens sind die Standardeinstellungen nicht auf den Echtbetrieb ausgelegt (Demo-Benutzer, Fallback-Passwort).

Analysiert wurde der Stand von `main` (Commit `6b7af5d`, „Anfragenliste fachlich gegliedert“). Am Code wurde nichts geändert.

## Vorgehen und Werkzeuge

Ein SonarQube-Server ließ sich in der Analyseumgebung nicht starten. Deshalb liefen die Werkzeuge, auf denen Sonars Regeln größtenteils beruhen, direkt, und die Ratings wurden nach Sonars Schwellen daraus abgeleitet.

| Bereich | Werkzeug | Umfang |
| --- | --- | --- |
| Build und Tests | Maven, JUnit 5 | alle 5 Module |
| Testabdeckung | JaCoCo 0.8.14 | Java-Module |
| Bugs, schlechte Praxis | SpotBugs 4.9.8 (Aufwand max., Schwelle niedrig) | Java-Bytecode |
| Sicherheit | FindSecBugs 1.14.0 | Java-Bytecode |
| Code Smells, Komplexität | PMD 7.19 (Quickstart-Regeln plus Komplexitätsregeln) | Java-Quellcode |
| Duplikate | PMD CPD (ab 50 bzw. 100 Tokens) | Java und TypeScript |
| Funktionslängen | Lizard | Java und TypeScript |
| Frontend | ESLint 9 mit SonarJS-, typescript-eslint- und React-Hooks-Regeln, `tsc` | `webui/src` |
| Abhängigkeiten | npm audit | Frontend |

Technische Schuld wurde wie bei Sonar geschätzt: 5 Minuten je Hinweis, bei zu komplexen Methoden zusätzlich 1 Minute je Punkt über 15. Die Entwicklungskosten setzt Sonar mit 30 Minuten je Codezeile an. Eine Prüfung der Maven-Abhängigkeiten gegen CVE-Datenbanken war mangels Zugang nicht möglich.

## Kennzahlen und Ratings

| Dimension | Ergebnis | Rating |
| --- | --- | --- |
| Zuverlässigkeit | keine nachgewiesenen Fehler; 4 mögliche Null-Pfade, die Sonar als „Major“ zählen würde | B (streng gezählt C) |
| Sicherheit | 0 Schwachstellen, 3 Hotspots zu prüfen | A |
| Hotspot-Prüfung | alle SQL- und XML-Treffer geprüft, Konfiguration offen | B |
| Wartbarkeit | Schuld ca. 130 h (16 Personentage), Schuldquote 0,9 % | A |
| Duplikate | 7 Blöcke, 59 Zeilen, ca. 0,3 % | A |
| Testabdeckung Java | 79 % Zeilen, 58–68 % Zweige | – |
| Testabdeckung Frontend | 0 %, keine Tests vorhanden | – |
| Tests | 47 von 47 grün | – |

| Modul | Codezeilen | Testzeilen | Zeilenabdeckung |
| --- | --- | --- | --- |
| `flotte-app` | 14.098 | 1.130 | 80 % |
| `tarifkern` | 5.971 | 304 plus 30 Golden-Fälle | 80 % |
| `tarifkern-web` | 268 | 0 | 0 % |
| `tarifkern-service` | 11 | 85 | – |
| `webui` (TypeScript) | 6.848 | 0 | 0 % |

Codezeilen ohne Leer- und Kommentarzeilen. Rechnet man das Frontend wie Sonar in die Gesamtabdeckung ein, sinkt sie auf etwa 55 %. Damit würde Sonars Standard-Gate (80 % auf neuem Code) bei neuen Frontend-Änderungen scheitern.

## Zuverlässigkeit

SpotBugs findet keinen nachgewiesenen Fehler; die Treffer sind mögliche Fehlerquellen oder bewusst aus dem VBA-Original übernommen. SpotBugs meldet insgesamt 555 Hinweise, davon 392 zu veränderlichen Feldern in Records (`EI_EXPOSE_REP`), die Sonar so nicht zählt.

| Befund | Anzahl | Fundstelle (Beispiel) | Bewertung |
| --- | --- | --- | --- |
| möglicher Null-Wert aus `getFileName()` | 4 | `migration/ExcelQuelle.java:48`, `migration/ArchivLader.java:90` | nur bei Wurzelpfaden; mit `Objects.requireNonNull` absichern |
| Kommazahlen mit `==` verglichen | 14 | `formel/Auswerter.java:146`, `rechner/Modul1.java:1903`, `:2219` | Rundungsrisiko; Vergleich mit Toleranz prüfen |
| `&` statt `&&` in Bedingungen | 3 | `rechner/Modul1.java:408`, `:1957`, `Modul1Basis.java:557` | entspricht VBA-Logik (wertet beide Seiten aus); kommentieren |
| Feld wird gelesen, aber nie gesetzt | 1 | `rechner/Modul1.java:1812` | prüfen, ob Wert fehlt |
| identische Zweige in `if`/`else` | 1 | `rechner/Modul1.java:1715` | toter Unterschied, vereinfachen |
| `Boolean`-Methode gibt `null` zurück | 1 | `sanierung/AkkImport.java:881` | gewollt (drei Zustände); besser `Optional` oder Enum |
| Strings mit `==` verglichen | 1 | `sanierung/AkkImport.java:386` | gewollter Platzhalter-Vergleich; kommentieren |
| Rückgabewert ignoriert | 1 | `dokumente/DokumentDienst.java:128` | prüfen |
| `System.exit` im Anwendungscode | 2 | `plattform/Beenden.java:103`, `migration/MigrationsStart.java:49` | über Spring-Shutdown lösen |
| Ungenutzte oder nie gelesene Felder | 13 | `Modul1Basis.java:130`, `:146`, `Modul1.java:156` | Reste aus der Portierung; aufräumen |

Pfade relativ zu `de/flotte/app` bzw. `de/flotte/tarif/kern`.

## Sicherheit

Es gibt keine ausnutzbare Schwachstelle; offen sind drei Konfigurations-Hotspots für den Echtbetrieb. FindSecBugs meldet 191 Treffer. Davon sind 128 reine Hinweise auf Spring-Endpunkte und Unicode-Umwandlungen; die übrigen wurden einzeln geprüft.

**Offene Hotspots (Handlung nötig)**

| Hotspot | Fundstelle | Risiko | Empfehlung |
| --- | --- | --- | --- |
| Demo-Daten standardmäßig aktiv: Benutzer `uw1`, `sv1`, `sandra` u. a. mit Passwort `flotte123` | `application.yml:58`, `plattform/StartDaten.java` | hoch, falls ohne Profil `postgres` produktiv gestartet | Standard auf `false`, nur im Entwicklungsprofil einschalten |
| Fallback-Passwort `flotte` für die Datenbank | `application.yml:18`, `:109` | mittel | ohne Fallback, Start abbrechen, wenn `FLOTTE_DB_PASSWORT` fehlt |
| Zufälliges Admin-Passwort im Klartext im Log | `plattform/StartDaten.java:89` | mittel (Logdateien werden oft weitergegeben) | einmalig auf Konsole oder in geschützte Datei schreiben, Passwortänderung erzwingen |

**Geprüft und unbedenklich**

- **SQL-Injection (13 Treffer):** in `migration/Abgleich`, `ArchivLader`, `KernMigration`, `MigrationsDienst`, `Protokoll` und `Stapel` werden nur konstante Tabellennamen eingesetzt. In `ArchivLader` werden Spaltennamen über `bezeichner()` auf `[a-z0-9_]` bereinigt. Alle Werte laufen über Parameter.
- **CSRF abgeschaltet (`Sicherheit.java:43`):** betrifft nur die zustandslose Bot-Schnittstelle unter `/api/bot/**` mit HTTP Basic. Die Web-Oberfläche nutzt CSRF-Schutz im SPA-Modus.
- **XML-Injection (17 Treffer) in `SanierungsTexte`:** das HTML für PDF-Anlagen wird gebaut, aber alle Nutzerwerte laufen durch `esc()`.
- **ReDoS (2 Treffer):** `FeldKatalog.java:208` und `Vba.java:78` haben keine verschachtelten Wiederholungen; kein realistisches Risiko.
- **Beenden-Endpunkt ohne Anmeldung:** prüft lokale Herkunft und einen zufälligen Schlüssel aus einer Datei, mit zeitkonstantem Vergleich.
- **Log-Injection (13 Treffer):** geloggt werden nur interne Werte, keine Nutzereingaben.

**Hinweis:** `AnfrageController.java:217` gibt JPA-Entitäten (`AuditEintrag`) direkt als JSON zurück. Das ist kein Leck, koppelt aber die API an das Datenbankschema; ein DTO wäre sauberer.

Frontend: `npm audit` meldet 0 bekannte Schwachstellen.

## Wartbarkeit

Die Wartbarkeit ist rechnerisch A (Schuldquote 0,9 %), aber die Schuld ballt sich im Tarifkern: 79 Java-Methoden liegen über Sonars Grenze von 15 für die kognitive Komplexität, 22 davon über 50. Allein diese Methoden machen rund 49 der 130 Stunden technischer Schuld aus. Die durchschnittliche Funktion ist dagegen schlank (9,7 Zeilen, zyklomatische Komplexität 3,6).

**Komplexeste Methoden (kognitive Komplexität, Grenze 15)**

| Methode | Datei:Zeile | Wert |
| --- | --- | --- |
| `zeileFaktoren(int)` | `rechner/Modul1.java:881` | 198 |
| `konstanzUndSb()` | `rechner/Modul1Gesamtflotte.java:825` | 155 |
| `rechentableau()` | `rechner/Modul1.java:1531` | 141 |
| `angebotsZeile(int)` | `rechner/Modul1.java:1954` | 139 |
| `zeile(...)` | `sanierung/AkkImport.java:289` | 120 |
| `funktion(Funktion, String)` | `formel/Auswerter.java:252` | 120 |
| `massnahmen(...)` | `reporting/ReportingDemo.java:267` | 116 |
| `angebote()` | `rechner/Modul1.java:1839` | 111 |
| `stammdaten()` | `rechner/Modul1Gesamtflotte.java:131` | 108 |
| `massnahmen()` | `migration/KernMigration.java:866` | 95 |
| `sparteUndSb(int)` | `rechner/Modul1.java:699` | 93 |
| `faktorenSparte(int, int, int)` | `rechner/Modul1.java:1155` | 92 |

**Große Klassen:** PMD stuft 18 Klassen als „God Class“ ein. Die größten sind `Modul1` (2.424 Zeilen), `KernMigration` (1.625), `Modul1Gesamtflotte` (1.193), `Modul1Basis` (1.041), `AkkImport` (965) und `SanierungController` (876). Sechs Methoden haben 10 bis 17 Parameter, etwa der Konstruktor von `SanierungController` und `ReportingDemo` (je 17).

**Code Smells (523 Quickstart-Hinweise plus Komplexitätsregeln, Auswahl)**

| Regel | Anzahl | Einordnung |
| --- | --- | --- |
| Literal zuerst vergleichen (`"x".equals(...)`) | 110 | Stilfrage, schützt vor NullPointer |
| Variablen-, Methoden- und Parameternamen (z. B. `Istgröße`, `Spalte_AKZ`) | 182 | bewusst aus VBA übernommen; für den Abgleich mit Excel nützlich |
| Feld könnte lokale Variable sein | 48 | Aufräumen |
| mehrere Deklarationen in einer Zeile | 29 | VBA-Stil |
| `if` ohne geschweifte Klammern | 23 | Fehlerquelle bei späteren Änderungen |
| Zuweisung innerhalb einer Bedingung | 20 | schwer lesbar |
| `toUpperCase`/`toLowerCase` ohne `Locale` | 14 | kann auf türkischen Systemen falsch umwandeln |
| Stacktrace beim Weiterwerfen verloren | 10 | erschwert Fehlersuche im Betrieb |
| generische `Exception` gefangen | 13 | verdeckt Fehlerursachen |
| leere `catch`-Blöcke | 2 | Fehler werden verschluckt |
| doppelte String-Literale | 112 | Konstanten einführen, wo fachlich sinnvoll |

Die Komplexität im Tarifkern ist zum Großteil der Preis der 1:1-Portierung aus Excel/VBA. Die 30 Golden-Fälle sichern das Rechenergebnis gegen das Original ab. Ein Umbau ist deshalb machbar, sollte aber schrittweise und nur mit grünen Golden-Tests erfolgen.

## Duplikate und Testabdeckung

Duplikate sind praktisch kein Thema, die Testabdeckung ist im Backend gut und im Frontend null.

**Duplikate:** CPD findet ab 100 Tokens keinen einzigen doppelten Block. Ab 50 Tokens sind es 7 Blöcke mit 59 Zeilen. Der größte liegt zwischen `stammdaten/Rahmenvertrag.java` und `stammdaten/Vermittler.java` (20 Zeilen), danach `Tarifkern.java` und `Modul1Basis.java` (12 Zeilen) sowie `AnfrageController` und `AnfrageUebersicht`.

**Abdeckung je Paket (Zeilen)**

| Paket | Abdeckung | Zeilen gesamt |
| --- | --- | --- |
| `app.dokumente` | 93 % | 149 |
| `app.reporting` | 92 % | 1.774 |
| `kern.daten` | 90 % | 79 |
| `app.kommunikation` | 89 % | 239 |
| `app.angebot` | 84 % | 783 |
| `kern.api` | 82 % | 182 |
| `app.migration` | 82 % | 1.830 |
| `kern.rechner` | 79 % | 2.868 |
| `kern.formel` | 77 % | 465 |
| `app.sanierung` | 75 % | 2.872 |
| `app.plattform` | 75 % | 391 |
| `kern.vba` | 65 % | 84 |
| `app.stammdaten` | 40 % | 271 |
| `tarif.web` (Modul `tarifkern-web`) | 0 % | ca. 150 |

Zweigabdeckung: `tarifkern` 68 %, `flotte-app` 58 %. Die Tests sind überwiegend Integrationstests über die ganze Anwendung (Spring-Kontext, H2, GreenMail), plus 30 Golden-Fälle, die den Rechner gegen Excel-Ergebnisse prüfen. Echte Lücken sind `stammdaten` (40 %), der REST-Adapter `tarifkern-web` und die Sonderfälle in `sanierung` (rund 730 ungetestete Zeilen).

## Frontend

Das React-Frontend kompiliert fehlerfrei (`tsc --noEmit`) und hat keine bekannten Schwachstellen, aber keinen einzigen Test und keinen Linter im Build. ESLint mit den SonarJS-Regeln findet 94 Hinweise.

| Regel | Anzahl | Bedeutung |
| --- | --- | --- |
| verschachtelte Bedingungsoperatoren (`a ? b : c ? d : e`) | 54 | schwer lesbar; durch Hilfsfunktion oder Tabelle ersetzen |
| `setState` direkt in `useEffect` | 16 | zusätzliche Render-Durchläufe, mögliches Flackern |
| zu hohe kognitive Komplexität | 9 | Spitze `FahrzeugListe.tsx:173` mit 49, außerdem `App.tsx:512` (22) und `fahrzeugimport.ts:90` (21) |
| fehlende Hook-Abhängigkeiten | 3 | veraltete Werte möglich: `App.tsx:154` (`rolle`), `AnfrageFormular.tsx:68`, `AngebotRechnen.tsx:46` |
| mehrzeilige Blöcke ohne Klammern | 4 | Fehlerquelle bei Änderungen |
| sonstige (ungenutzte Variable, doppelte Funktion, unsichtbares Leerzeichen) | 8 | Aufräumen |

`App.tsx` ist mit 769 Zeilen die größte Datei und bündelt Navigation, Rollenlogik und mehrere Ansichten. Die fehlenden Hook-Abhängigkeiten sind die einzigen Befunde mit möglicher Auswirkung auf das Verhalten.

## Empfehlungen

Am meisten bringen eine sichere Grundkonfiguration und Frontend-Tests; der Umbau des Tarifkerns lohnt sich erst danach und nur schrittweise.

| Priorität | Maßnahme | Aufwand (geschätzt) |
| --- | --- | --- |
| 1 | Demo-Daten standardmäßig aus, DB-Passwort ohne Fallback, Admin-Passwort nicht ins Log | unter 1 Tag |
| 2 | Fehlende Hook-Abhängigkeiten und `setState` in Effects im Frontend beheben | 1 Tag |
| 3 | Frontend-Tests mit Vitest und React Testing Library für Rollenlogik, `fahrzeugregeln.ts` und `fahrzeugimport.ts` | 3–5 Tage |
| 4 | ESLint und JaCoCo fest in den Build aufnehmen, Quality Gate für neuen Code (80 % Abdeckung) | 1 Tag |
| 5 | Tests für `stammdaten` und `tarifkern-web` ergänzen | 2 Tage |
| 6 | Kleinere Zuverlässigkeitsbefunde: Null-Prüfungen, `Locale.ROOT`, Stacktraces erhalten, Kommazahlen-Vergleiche prüfen | 1–2 Tage |
| 7 | Die fünf komplexesten Methoden in `Modul1` und `Modul1Gesamtflotte` in Teilschritte zerlegen, abgesichert durch die Golden-Fälle | 5–10 Tage |
| 8 | Große Dienste aufteilen (`SanierungController`, `AkkImport`, `KernMigration`) | nach Bedarf |

Für eine dauerhafte Messung bietet sich SonarQube Community Build per Docker oder SonarQube Cloud an. Der Maven-Build braucht dafür nur das JaCoCo-Plugin; in dieser Analyse lief es ohne Änderung an der \`pom.xml\` von außen.

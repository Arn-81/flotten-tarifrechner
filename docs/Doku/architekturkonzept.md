# Architekturkonzept Flotten-App

Stand: 13.12.2026 · Autor: Arn

## Zielbild und Leitentscheidungen

Die Flotten-App ist ein modularer Monolith: ein einziges Spring-Boot-JAR (Java 21), das lokal ohne Installation läuft und Access-Datenbanken, Excel-Rechner und Outlook-Makros für Anbahnung, Angebot und Sanierung ablöst. Ein Cloud-Betrieb ist kein Ziel. Die Anwendung bleibt im eigenen Netz, ihre Daten liegen in einer H2-Datei oder in einer PostgreSQL-Datenbank im Haus.

| Entscheidung | Festlegung | Begründung |
| --- | --- | --- |
| Bauform | Ein JAR mit fachlichen Paketen (`plattform`, `stammdaten`, `angebot`, `dokumente`, `kommunikation`, `sanierung`, `reporting`, `migration`) | Ein Prozess, ein Deployment, keine verteilten Fehlerbilder |
| Rechenkern | `tarifkern` als reine Java-Bibliothek, 1:1 aus Excel und VBA übertragen, abgesichert durch 15 Golden-Master-Fälle | Gleiches Ergebnis wie der alte Rechner, ohne UI-Abhängigkeit |
| Datenhaltung | H2-Datei unter `./daten` (Standard) oder PostgreSQL (Profil `postgres`), Schema über Flyway V1 bis V4 | Lokal sofort startbar, im Zielbetrieb ein echter Datenbankserver |
| Oberfläche | React/TypeScript (Vite), vom JAR mit ausgeliefert, Apple-Stil laut Designsystem | Kein separater Webserver |
| Außenwelt | Dateien in lokalen Ordnern (`postausgang`, `anlagen`, `bot/*`) und REST unter `/api/bot` | Bot Sandra und Outlook arbeiten weiter wie bisher |
| Mail | Modus `DATEI` (.eml), `TEST` (SMTP an Testpostfach) oder `ECHT` (nur nach Freigabe) | Kein unbeabsichtigter Echtversand |
| Altdaten | Access-Backends nur lesen (Jackcess), Kern transformieren, Rest 1:1 ins Schema `archiv` | Nichts geht verloren, nichts wird still repariert |

Grundlage sind das Repository `flotten-tarifrechner` (Stand `main`, 13.12.2026) und die Projektordner `DBNeu/Admin/BOTSandra` und `AnbahnungsDB/Admin/ImportBot`.

## Systemkontext

Die Flotten-App ist der einzige Knoten, über den Mitarbeitende, Vermittler, Bots und Altdaten miteinander verbunden sind; es gibt keine Direktzugriffe auf die Datenbank von außen.

![Systemkontext · Flotten-App mit sieben Partnern](bilder/architektur-1-systemkontext.png)

*Systemkontext · Flotten-App mit sieben Partnern*

| Partner | Richtung | Weg | Format |
| --- | --- | --- | --- |
| Mitarbeitende | beidseitig | Browser, REST `/api/**` mit Sitzung | JSON |
| Vermittler | eingehend | öffentlicher Link `/api/oeffentlich/rueckmeldung/{token}` | JSON |
| Vermittler | ausgehend | Mail über Postausgang | .eml bzw. SMTP |
| Bot Sandra / Host | beidseitig | Ordner `daten/bot/*` oder `/api/bot/naechster`, `/api/bot/rueckmeldung` | JSON im Access-Format |
| Bot Ali | eingehend | heute Ordner `AnbahnungsDB/Admin/ImportBot` an Access | JSON je Anfrage |
| Access und Excel | eingehend, einmalig | Migration über Jackcess und Apache POI | .accdb, .xlsx |

## Bausteinsicht

Die Anwendung besteht aus vier Maven-Modulen und einer Oberfläche; die Fachlogik liegt in acht Paketen von `flotte-app`, die über Spring-Dienste miteinander sprechen und dieselbe Datenbank nutzen.

![Bausteine · Oberfläche, acht Fachmodule, drei Grundlagen](bilder/architektur-2-bausteine.png)

*Bausteine · Oberfläche, acht Fachmodule, drei Grundlagen*

| Baustein | Aufgabe | Nutzt |
| --- | --- | --- |
| `plattform` | Anmeldung, Sicherheitsketten, Rollen, Benutzer, Audit-Log, Erststart, sauberes Beenden | Datenbank |
| `stammdaten` | Vermittler mit Prüfziffer und Vertriebsweg, Rahmenverträge, Wertelisten, Vermittler-Abgleich | plattform |
| `angebot` | Anfrage mit Statusmodell und Pflichtfeldregeln, Dublettenregel, Angebote als Snapshot von Eingabe und Ergebnis | Tarifkern, stammdaten |
| `dokumente` | Angebots-PDF und Beitragsblatt (Thymeleaf, OpenHTMLtoPDF), Ablage mit SHA-256 | angebot |
| `kommunikation` | gemeinsamer Postausgang (DATEI, TEST, ECHT), Angebotsmail, Anlagenregeln, Versandnachweis | dokumente, Dateisystem |
| `sanierung` | AKK-Import, Maßnahmen, Vermittlermails, Rückmelde-Link, Fristen, Bot-Schnittstelle | stammdaten, kommunikation, Dateisystem |
| `reporting` | Kennzahlen Anfragen und Sanierung, Sichten Führung und Agentur, Excel-Export, Budgetpflege | angebot, sanierung |
| `migration` | einmalige Übernahme aus Access und Excel, Archiv, Abgleich, Anonymisierung | alle Tabellen |
| `tarifkern` | Formel-Engine, wörtlicher VBA-Port von `Modul1`, Tarifdaten als versionierte Datei | keine Abhängigkeit zu Spring |
| `tarifkern-web` | REST-Schnittstelle des Rechners als Bibliothek, Rechte über `BerechtigungsQuelle` | tarifkern |

Der eigenständige `tarifkern-service` liefert nur den Rechner ohne Datenbank aus und ist für Abnahme und Vergleich gedacht. Gleichzeitige Änderungen schützt eine Versionsnummer je Datensatz.

## Datenmodell und Persistenz

Alle Fachdaten liegen in einer relationalen Datenbank mit 23 Tabellen aus vier Flyway-Skripten; Anbahnung und Sanierung teilen sich die Stammdaten, die Benutzer, das Audit-Log und die Tabelle `nachricht` für Mails.

![Datenmodell · Kernentitäten und Beziehungen](bilder/architektur-3-datenmodell.png)

*Datenmodell · Kernentitäten und Beziehungen*

| Skript | Inhalt |
| --- | --- |
| `V1__fundament.sql` | benutzer, benutzer\_rolle, werteliste, vermittler, rahmenvertrag, anfrage, anfrage\_status\_historie, angebot, dokument, nachricht, audit\_eintrag |
| `V2__sanierung.sql` | aktionsrunde, grund, massnahme mit Varianten, Historie, Bemerkungen, Mails, bot\_exportregel, hostauftrag |
| `V3__reporting.sql` | vertriebsbudget, massnahme\_budget, massnahme\_abweichung |
| `V4__stammdaten_indizes.sql` | Indizes für die Vermittlersuche |

- **Gleiches Schema für H2 und PostgreSQL:** H2 läuft im PostgreSQL-Modus, deshalb gelten dieselben Skripte. Hibernate erzeugt kein Schema (`ddl-auto: none`).
- **Fachliche Schlüssel:** Anfrage-Dublette über Rahmenpolice, Vermittler und Jahr. Maßnahmen sind über Rahmenpolice, Jahr und Aktion eindeutig; mehrere je Rahmenvertrag und Jahr sind erlaubt, weil die Altdaten Dubletten enthalten.
- **Snapshots:** Ein Angebot speichert Eingabe, Rückfrage-Antworten und Ergebnis des Rechners; versendete Angebote sind unveränderlich. Dokumente liegen als Bytes mit SHA-256 in der Datenbank.
- **Prozentwerte** stehen überall in Prozentpunkten (10 = 10 %).
- **Gründe statt Wortlaut:** Gründe tragen Merkmale wie „führt zur Kündigung“ oder „kein Bot-Export“; kein Ablauf hängt mehr am Text.
- **Nach der Migration** kommen die Schemata `mig` und `archiv` hinzu; sie entstehen ohne neues Flyway-Skript, sodass die Datenbank auch mit dem Stand von `main` lesbar bleibt.

## Ablauf: Übergabe an Bot Sandra und Rückmeldung

Nach der Entscheidung einer Maßnahme legt die App genau einen Hostauftrag an, übergibt ihn als JSON an Bot Sandra und sperrt die Maßnahme, bis der Bot zurückmeldet. Format und Ordnerlogik entsprechen dem bisherigen Access-Export (`DBNeu/Admin/BOTSandra`), sodass der Bot unverändert weiterarbeiten kann.

![Bot-Übergabe · drei Beteiligte, ein Hostauftrag je Vorgang](bilder/architektur-4-bot-uebergabe.png)

*Bot-Übergabe · drei Beteiligte, ein Hostauftrag je Vorgang*

**Wer ist bereit?** Kandidaten sind Maßnahmen im Status „Erledigt“. Nicht übergeben werden sie, wenn sie vor der `importgrenze` erledigt wurden, ein Grund „kein Bot“ trägt, nichts im Host umzusetzen ist, schon ein offener Auftrag besteht, sie bereits umgesetzt sind oder der Vorlauf der Bot-Regel noch nicht erreicht ist. Reihenfolge: Kündigung durch die Württembergische zuerst, dann Umsetzungsdatum, dann Aktion iBAP-Ankündigung, dann ID. Die Vergabe ist synchronisiert, ein Doppelklick erzeugt keinen zweiten Auftrag.

| Weg | Auslöser | Ablage bzw. Aufruf | Schutz |
| --- | --- | --- | --- |
| Datei (wie bisher) | Knopf „Nächsten Auftrag erzeugen“ | `daten/bot/export/BotExport_<Bot>.json`, UTF-8 mit BOM, CRLF, Feldreihenfolge wie Access | Kein neuer Auftrag, solange die vorige Datei noch liegt |
| REST (neu) | Bot ruft ab | `GET /api/bot/naechster` → 200 mit JSON oder 204 | HTTP Basic, Rolle `BOT`, keine Sitzung |
| Rückmeldung Datei | Knopf „Rückmeldungen einlesen“ | `*.json` aus `daten/bot/rueckmeldung`, danach nach `daten/bot/historie` | ungültige Dateien bleiben mit Fehlermeldung |
| Rückmeldung REST | Bot sendet | `POST /api/bot/rueckmeldung` | gleiche Prüfung wie Datei |

**Export** (Kopf und `Daten`): `BotVorgangGuid`, `BotUserId`, `ExportTimeStamp`, `MassnahmeID`; in `Daten` u. a. `Jahr`, `Aktion`, `VermittlerNr`, `KundenNr`, `Tarifart`, `Hauptfaelligkeit`, `VSNrRahmenpolice1`, `UmsetzungZum`, `Vertriebsweg`, `Inkassoart`, Zuschlag und Mehrbeitrag, `KHSB`, `VollkaskoSB`, `TeilkaskoSB`, iBAP-Staffel und -Maßnahme, `Gewinnbeteiligung`.

**Rückmeldung:** `BotVorgangGuid`, `BotUserId`, `MassnahmeID`, `RueckmeldungTimeStamp`, `BotStatus` (`ERFOLGREICH` oder Fehler), `BotRueckmeldung`, `RueckmeldungHost`, `Rueckmeldung2`. Die App lehnt ab, wenn die GUID unbekannt ist, Bot oder Maßnahme nicht passen oder der Auftrag schon beantwortet ist.

| Status Hostauftrag | Bedeutung | Maßnahme |
| --- | --- | --- |
| `EXPORTIERT` | beim Bot, Rückmeldung offen | gesperrt |
| `IMPORT_OK` | Bot meldet erfolgreich | „Geschlossen“ |
| `IMPORT_FEHLER` | Bot meldet Fehler | bleibt „Erledigt“, Bemerkung, erneut übergebbar |
| `MANUELL_ERLEDIGT` | Sachbearbeitung bestätigt Umsetzung von Hand | „Geschlossen“ |
| `VERWORFEN` | Auftrag zurückgenommen | wieder frei |

Wird eine bereits umgesetzte Maßnahme später mit Nein-Grund neu entschieden, übergibt die App einen Auftrag „Keine Umsetzung“, damit der Bot die Umsetzung zurücknimmt.

## Ablauf: Anbahnung und Angebotsstrecke

Eine Anfrage durchläuft ein Statusmodell, dessen Wechsel an die Pflichtdaten des Zielstatus gekoppelt sind; gerechnet wird mit dem portierten Tarifkern, versendet über den gemeinsamen Postausgang.

![Statusmodell der Anfrage · sieben fachliche Status](bilder/architektur-5-anfrage-statusmodell.png)

*Statusmodell der Anfrage · sieben fachliche Status*

1. **Anfrage anlegen** (Status „Eingegangen“): Pflichtfelder nach ANB-01 bis 08, Dublettenprüfung über Rahmenpolice, Vermittler und Jahr, Prüfziffer der Rahmenpolice als Hinweis.
2. **Angebot rechnen:** Der Rechner öffnet sich vorbelegt mit Kopfdaten der Anfrage und des Vermittlers. Flottenname, Rahmenpolice, Ersteller und Vermittlernummer setzt der Server, die Tarifrolle kommt aus der Anmeldung. Rückfragen (Plausibilität, Rahmenpolice, Volumenkontrolle) beantwortet der Benutzer im Dialog.
3. **Speichern:** Die erste Berechnung wird Hauptangebot, weitere werden Alternativen. Entwürfe lassen sich neu rechnen, verwerfen oder zum Hauptangebot machen.
4. **PDF und Mail:** Angebots-PDF und Beitragsblatt erzeugen, Vorschau prüfen, versenden (siehe Mailversand). Danach sind die Angebote unveränderlich, die Anfrage steht auf „Angebot abgegeben“ mit Angebotspreis (Jahresbeitrag netto) und Nachlass bzw. Zuschlag des Hauptangebots.
5. **Ergebnis erfassen:** angenommen, vom Kunden abgelehnt oder keine Rückmeldung, optional mit Absagegrund für das Reporting.

**Eingang über Bot Ali (Vorschlag, noch nicht gebaut):** Heute legt Bot Ali je Anfrage eine JSON-Datei in `AnbahnungsDB/Admin/ImportBot`; das Access-Erfasstool importiert sie und verschiebt sie nach `Archiv` oder mit Präfix `Fehler_` nach `Fehler`. Die Felder sind `RahmenpolicenNr`, `Flottenname`, `Branche`, `AnzahlFlottenrisiken`, `VersBeginn`, `Vorversicherung`, `VermittlerNr`, `Angebotspreis`, `NachlassProzent`, `ZuschlagProzent`, `BemerkungOeffentlich`, `BemerkungIntern`, `UserIDZustaendig`, `Status`, `Eingangsdatum`, `Datensatzaenderer`. Die App sollte diesen Weg nach dem Muster von Bot Sandra übernehmen: Ordner `daten/bot/anbahnung/eingang` einlesen, gleiche Pflicht- und Dublettenregeln wie in der Oberfläche anwenden, Quelle `KI` setzen, Erfolg nach `archiv`, Fehler mit Grund nach `fehler`, optional derselbe Inhalt per `POST` unter `/api/bot`. Die Fehlerfälle aus dem Ordner `Fehler` (unbekannter Schlüssel, doppelter Schlüssel, ungültiges Datum, Prozent über 100, Exponentialzahl, fehlender Zuständiger) eignen sich direkt als Testfälle.

## Ablauf: Sanierung und Beitragsanpassung

Die jährliche Sanierungs- und iBAP-Aktion läuft in sechs Schritten vom AKK-Import bis zur Umsetzung im Host; die Startseite zeigt je Jahr Zähler und genau einen nächsten Schritt.

![Sanierungsablauf · sechs Schritte und Jahreseinstellungen](bilder/architektur-6-sanierungsablauf.png)

*Sanierungsablauf · sechs Schritte und Jahreseinstellungen*

| Schritt | Was passiert | Regeln |
| --- | --- | --- |
| 1 AKK-Import | Excel aus der AKK hochladen, Spalten über Namen erkennen, erst prüfen, dann übernehmen | Leere Zelle = keine Änderung, `#NULL#` = löschen; fehlender Rahmenvertrag wird angelegt; abgeschlossene Maßnahmen werden nicht überschrieben; Modus Nachpflege legt nichts Neues an |
| 2 Prüfen | Kennzahlen, Gründe je Bereich (Sanierung, iBAP-Klausel, iBAP-Umsetzung), Angebot und Varianten, Bemerkungen | Pflichtprüfung vor dem Versand |
| 3 Mails | Aktionsmail, Erinnerung, Erstinformation mit Anlagen aus `sanierung-anlagen/<Jahr>/<Aktion>` und Rückmelde-Link | Vorschau vor Versand, Ausgang über den Postausgang |
| 4 Rückmeldung | Sachbearbeitung trägt ein oder Vermittler antwortet über den Link; Übernahme bleibt bei der Sachbearbeitung | Link zeigt nur die eigene Maßnahme, nach Entscheidung nur den Stand |
| 5 Fristen | Nach Fristablauf zeigt die App je Maßnahme, was fällig ist, und führt die Folge per Knopf aus | Aktion 1 bis 3: Kündigung „keine Rückmeldung“; 4 und 5: Umsetzung wie angeboten; 6 bis 8: keine Folge (Annahme A-SAN-01) |
| 6 Bot | Übergabe an Bot Sandra wie im Abschnitt Bot-Übergabe | Importgrenze, Bot-Regeln, Sperre durch offenen Auftrag |
| 7 Einstellungen | Aktionsrunde je Jahr, Gründekatalog mit Merkmalen, Bot-Regeln, neues Jahr anlegen | „Alle übrigen Verträge“ erzeugt „keine Aktion“ für Rahmenverträge ohne Maßnahme |

Status einer Maßnahme: Offen, In Bearbeitung, Beim Vermittler, Erledigt, Geschlossen. Jede Änderung landet in der Historie, Mails mit Art und Zeitpunkt in `massnahme_mail`.

## Ablauf: Mailversand

Alle Mails der Anwendung laufen über einen gemeinsamen `Postausgang`; sein Modus entscheidet, ob eine Mail als Datei liegen bleibt, ins Testpostfach geht oder echt versendet wird. Angebotsmails und Sanierungsmails nutzen denselben Weg, dieselbe Vorschau und denselben Versandnachweis.

1. Sachbearbeitung wählt „per Mail versenden“ (Anfrage) bzw. Kandidaten unter „Mails an Vermittler“ (Sanierung).
2. Der Server baut die Mail aus der Vorlage für Vertriebsweg bzw. Aktion und hängt Anlagen nach Regel an.
3. Die **Vorschau** zeigt Empfänger, CC/BCC, Anlagen und fehlende Pflichtangaben. Fehlt etwas, ist der Versand gesperrt.
4. Der Postausgang verarbeitet die Mail je Modus (Tabelle).
5. Die Nachricht wird mit Inhalt, Zeitpunkt und Ergebnis (ok oder fehlgeschlagen) in `nachricht` gespeichert und im Audit vermerkt. Bei Angeboten wechselt die Anfrage auf „Angebot abgegeben“, bei Sanierung die Maßnahme auf „Beim Vermittler“.

| Modus `flotte.mail.modus` | Wirkung | Einsatz |
| --- | --- | --- |
| `DATEI` | `.eml` unter `daten/postausgang`, in Outlook öffnen und von dort senden | Standard lokal |
| `TEST` | SMTP-Versand, alle Empfänger auf `flotte.mail.testpostfach` umgeleitet, Betreff mit `[TEST]` | Profil `postgres`, Abnahme mit Mailpit |
| `ECHT` | Echter SMTP-Versand; fehlende Pflichtanlagen blockieren | Erst nach Freigabe |

| Anlagen | Ordner | Regel |
| --- | --- | --- |
| Angebot: Leistungsübersicht, Besondere Bedingungen | `daten/anlagen` | immer |
| Angebot: Handzettel Flotte | `daten/anlagen` | nur Vertriebsweg Makler |
| Angebot: SEPA-Lastschriftmandat | `daten/anlagen` | nur Zahlungsart Lastschrift |
| Angebot: Angebots-PDF, Beitragsblatt | aus der Datenbank erzeugt | Beitragsblatt nur an Außendienst, bei Maklern nur abgelegt |
| Sanierung: Nachtrag (mit/ohne Gewinnbeteiligung), Klauseltext, Information Rahmenvertrag | `daten/sanierung-anlagen/<Jahr>/<Aktionsordner>` | je Aktion, Aufbau wie `DBNeu/Admin/MailAnhang` |
| Sanierung: Schadenverlauf (PDF), Gesamtübersicht (Excel) | erzeugt | je Maßnahme |

Jede Aktionsmail der Sanierung trägt zusätzlich einen persönlichen Rückmelde-Link (`#/rueckmeldung/<Token>`, 48 Hex-Zeichen), über den der Vermittler ohne Anmeldung antwortet.

## Ablauf: Migration aus Access und Excel

Die Migration (Variante C) transformiert den fachlichen Kern in die neuen Tabellen und archiviert alles Übrige 1:1 im Schema `archiv`. Sie läuft immer in eine eigene, leere Datenbank (`./daten-migration`), liest die Access-Backends nur (Jackcess, ohne ODBC) und endet mit einem Abgleich.

1. **Vorbereiten:** Kopien von `AnbahnungsDB…accdb` und `BAP-Sanierung_Database…accdb`, optional der Ordner mit `Gesamt*.xlsx`. Sicherung des Zielordners bzw. `pg_dump`.
2. **Starten:** `java -jar flotte-app.jar --spring.profiles.active=migration` mit den Pfaden unter `flotte.migration.*`; Modus `TEST`, `GENERALPROBE` oder `PRODUKTION`, optional `anonymisieren=true` (HMAC-SHA-256, Verknüpfungen bleiben erhalten).
3. **Kern laden:** Benutzer, Wertelisten, Vermittler, Rahmenverträge, Anfragen mit Historie und Audit, Aktionsrunden, Gründe, Maßnahmen mit Varianten, Historie, Bemerkungen, Abweichungen, Budgets, Mails und Hostaufträge. IDs bleiben erhalten (AngebotID, MassnahmeID). Jeder Satz steht mit Alt-ID in `mig.schluessel`.
4. **Archiv laden:** jede Access-Tabelle und die Jahres-Excel als Rohtabelle in `archiv` (außer Laufzeittabellen).
5. **Abgleich:** Mengen, Existenz, Summen auf den Cent und Archivzeilen. Exitcode `0` ohne Abweichung, `2` bei Abweichung, `1` bei Fehler (Kern zurückgerollt). Befunde mit DQ-Regel in `mig.befund`, Bericht unter `daten-migration/berichte`.
6. **Wiederholen:** `neu-aufbauen=true` löscht alle als `ANGELEGT` registrierten Sätze und das Archiv und lädt neu.

**Cut-over je Modul:** Generalprobe mit Echtdaten und Klärliste mit dem Fachbereich, offene Bot-Vorgänge im Altsystem abarbeiten, Access-Frontends schließen, Lauf `PRODUKTION` in die leere Produktivdatenbank, danach `flotte.sanierung.bot.importgrenze` auf den Umstellungszeitpunkt setzen. Bis zur Freigabe bleiben die Access-Backends unverändert als Rückweg liegen.

Der Probelauf mit den Entwicklungskopien (Daten bis 03.12.2026) dauerte 23 s auf H2: 11.639 Anfragen, 32.405 Maßnahmen, 30.971 Hostaufträge (480 davon offen), Summen Soll gleich Ist, Ergebnis GELB.

Noch nicht gebaut ist der laufende Import der Anbahnungs-Jahresdateien und Vermittlerstammdaten aus Excel (G-06); der Endpunkt `POST /api/stammdaten/vermittler/abgleich` nimmt Vermittler bereits als JSON an.

## Rollen, Login und Berechtigungen

Jeder Benutzer meldet sich mit Kennung und Passwort an und erhält eine Sitzung (8 Stunden, CSRF-geschützt); was er darf, ergibt sich aus seinen Anwendungsrollen und genau einer Tarifrolle. Ein Firmen-Login (SSO, z. B. Entra ID per OIDC) ersetzt später nur die Anmeldung, Rollen bleiben in der Anwendung.

| Rolle | Darf | Zugang |
| --- | --- | --- |
| `LESEN` | Anfragen, Angebote, Stammdaten ansehen | Sitzung |
| `SACHBEARBEITUNG` | Anfragen bearbeiten, rechnen, PDFs erzeugen, versenden | Sitzung |
| `STAMMDATEN` | Vermittler, Rahmenverträge, Wertelisten pflegen | Sitzung |
| `SANIERUNG` | Modul Sanierung/BAP inkl. Import, Mails, Fristen, Host-Export | Sitzung |
| `ADMIN` | Benutzer und Rollen, Betrieb (sauber beenden) | Sitzung |
| `FUEHRUNG` | nur Dashboards der eigenen RD/VD | Sitzung, nur `/api/dashboard/**` |
| `AGENTUR` | nur Dashboards des eigenen Vermittlers, nur Mengen | Sitzung, nur `/api/dashboard/**` |
| `BOT` | nur Bot-Schnittstelle | HTTP Basic, zustandslos, nur `/api/bot/**` |
| öffentlich | Rückmeldung zu genau einer Maßnahme | Token im Link, `/api/oeffentlich/**` |

**Tarifrolle** (`vertrieb`, `underwriter`, `underwriter-eng`, `backoffice`, `supervisor`): Sie steuert die Rechte im Rechner, etwa Nachlassgrenzen und die erweiterte Version. Der Server nimmt sie aus der Anmeldung; die Oberfläche kann sie nicht wählen. Damit entfallen die User-ID-Listen und das Kennwort des Excel-Rechners.

**Sicherheitsketten:** Spring Security mit zwei Ketten. Kette 1 schützt `/api/bot/**` mit HTTP Basic ohne Sitzung. Kette 2 regelt alles andere: Anmeldung unter `/api/anmeldung`, Dashboard-Rollen dürfen nur `/api/dashboard/**`, alle übrigen `/api/**` verlangen eine Anmeldung ohne reine Dashboard-Rolle. Zeilenbasierte Einschränkung (RD/VD, Vermittler) setzt der Server in `SichtDienst` durch, kein Parameter hebt sie auf.

**Erststart:** Der Benutzer `admin` wird angelegt, sein Passwort kommt aus `FLOTTE_ADMIN_PASSWORT` oder steht einmalig im Log. Migrierte Benutzer haben weder Rollen noch Passwort; der Admin vergibt sie neu.

**Nachvollziehbarkeit:** Jede Änderung landet im Audit-Log, Datensätze tragen eine Versionsnummer (optimistische Sperre, bei Konflikt HTTP 409).

## Betrieb, Sicherung und Logging

Die Anwendung läuft als ein Java-Prozess auf einem Rechner oder Server im Haus; zum Start genügt `java -jar flotte-app.jar`, Oberfläche unter `http://localhost:8080`. Alle Laufzeitdaten liegen unter einem Arbeitsverzeichnis, das als Ganzes gesichert wird.

| Ordner / Ressource | Inhalt | Sicherung |
| --- | --- | --- |
| `daten/flotte.mv.db` | H2-Datenbank (sofortiges Schreiben, `WRITE_DELAY=0`) | Anwendung sauber beenden, dann Datei kopieren |
| PostgreSQL `flotte` | Datenbank im Profil `postgres` | `pg_dump -Fc` |
| `daten/postausgang` | .eml-Dateien im Modus `DATEI` | mit dem Ordner |
| `daten/anlagen`, `daten/sanierung-anlagen` | feste Mailanlagen (nicht im Repository) | Quelle bleibt die Fachabteilung |
| `daten/bot/export`, `rueckmeldung`, `historie` | Austausch mit Bot Sandra | `historie` ist das Protokoll |
| `daten-migration` | Migrationsdatenbank und Berichte | vor jedem Lauf kopieren |

- **Profile:** Standard (H2, Mail als Datei, Demo-Daten), `postgres` (PostgreSQL, Mail an Testpostfach, keine Demo-Daten), `migration` (eigene Datenbank, beendet sich nach dem Lauf).
- **Konfiguration:** `application.yml`, überschreibbar per Umgebungsvariablen (`FLOTTE_DB_*`, `FLOTTE_SMTP_*`, `FLOTTE_ADMIN_PASSWORT`, `FLOTTE_MIGRATION_*`) oder Startparameter.
- **Schema:** Flyway-Skripte V1 (Fundament) bis V4 (Stammdaten-Indizes), gleich für H2 und PostgreSQL; Updates laufen beim Start.
- **Sauber beenden:** Admin-Knopf unter „Betrieb“ oder `tools/betrieb/beenden.ps1` mit dem Schlüssel aus `flotte.beenden-schluessel`. Ein hartes Beenden kann die letzten Speicherungen kosten.
- **Logging:** Spring-Boot-Log auf der Konsole bzw. in eine Datei per Startparameter; fachliche Nachweise stehen im Audit-Log, in den Historientabellen und in `hostauftrag`.
- **Gleichzeitige Nutzer:** mehrere Browser auf denselben Server; die H2-Datei erlaubt mit `AUTO_SERVER` auch Zugriffe eines zweiten Prozesses. Für den Mehrbenutzerbetrieb ist PostgreSQL das Ziel.
- **Updates:** neues JAR ablegen, Anwendung sauber beenden und neu starten. Eine neue Tarifversion ist eine neue Datendatei, kein Code.

## Offene Punkte und Risiken

Die größten offenen Punkte sind die Ablösung von Bot Ali in der Anbahnung, der Firmen-Login und die Freigabe des Echtversands; alles andere ist gebaut oder als Annahme dokumentiert.

| Nr | Punkt | Wirkung | Vorschlag |
| --- | --- | --- | --- |
| G-07 | Eingang Anbahnung per JSON (Bot Ali, heute `AnbahnungsDB/Admin/ImportBot`) ist in der App nicht gebaut | Anfragen aus dem Bot landen weiter in Access | Ordner-Import wie bei Sandra: JSON je Anfrage, Erfolg nach `Archiv`, Fehler nach `Fehler`, Quelle `KI`; optional `POST /api/bot/anfragen` |
| G-06 | Laufender Import der Anbahnungs-Jahresdateien und Vermittlerstammdaten aus Excel | Stammdaten nur per Migration oder JSON-Abgleich | Excel-Upload auf den vorhandenen Abgleich setzen |
| G-05 | Firmen-Login (SSO) und zeilenbasierte Rechte | Passwörter in der Anwendung | OIDC an `BenutzerAnmeldung` anschließen |
| ECHT | Echtversand freigeben | Bis dahin .eml oder Testpostfach | Abnahme mit Mailpit, dann Modus umstellen |
| A-SAN-01 bis 09 | Annahmen Sanierung (Folge nach Frist, Bot-Sperre, Vertriebsweg im Export) | fachlich zu bestätigen | Termin mit Fachbereich |
| DQ-S23 | 480 offene Bot-Aufträge aus dem Altsystem sperren Maßnahmen | Maßnahmen gehen nicht an den Bot | vor Cut-over im Altsystem abarbeiten, `importgrenze` setzen |
| Risiko | H2 bei vielen gleichzeitigen Nutzern | Sperren, Datenverlust bei hartem Beenden | Zielbetrieb auf PostgreSQL, Beenden nur sauber |
| Risiko | Ordneraustausch mit dem Bot (Datei liegt noch, Rechte, Netzlaufwerk) | Kein neuer Auftrag, Stau | REST-Weg `/api/bot` bevorzugen, Ordner überwachen |
| O-08 | Paralleltest Rechner Excel gegen Kern im Betrieb | Restrisiko Abweichungen | neue Anfragen eine Zeit doppelt rechnen und protokollieren |

**Nächste Schritte**

- [ ] Annahmen A-SAN-01 bis 09 und das JSON-Format für den Eingang aus Bot Ali mit dem Fachbereich festziehen
- [ ] Generalprobe der Migration mit Echtdaten und Klärliste
- [ ] Entscheidung Bot-Weg: Ordner oder REST, je Bot
- [ ] Zielserver und PostgreSQL im Haus bereitstellen

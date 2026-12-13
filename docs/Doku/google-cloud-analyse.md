# Analyse: Betrieb der Anwendung in Google Cloud

Stand: 13.12.2026 · Autor: Arn

> **Status: verworfen.** Die Idee, die Flotten-App in Google Cloud zu betreiben, wird nicht weiterverfolgt. Die Anwendung bleibt im eigenen Netz (siehe [Architekturkonzept](architekturkonzept.md), „Ein Cloud-Betrieb ist kein Ziel“). Die Analyse bleibt hier nur als Nachweis der geprüften Option stehen.

**Kurz:** Technisch wäre der Umzug leicht, weil die App schon fast cloudfähig ist. Das eigentliche Hindernis ist der Datenschutz, nicht der Code. Es wurde nur analysiert, nichts geändert.

## Was der Code schon mitbringt

- Es gibt bereits ein Profil `postgres`. Datenbank-Host, Benutzer, Passwort und SMTP kommen aus Umgebungsvariablen (`application.yml`). Der Wechsel von H2 zu Cloud SQL für PostgreSQL wäre reine Konfiguration. Flyway legt das Schema an, und die Migration aus Access kann über `FLOTTE_MIGRATION_DB_URL` direkt in Cloud SQL schreiben.
- Der Login läuft über Spring Security mit verschlüsselten Passwörtern und CSRF-Schutz. Das könnte so bleiben.
- Die Ordner (Postausgang, Anlagen, Bot-Export und -Rückmeldung) ließen sich bei Cloud Run als Cloud-Storage-Bucket einbinden. Der Code müsste dafür nicht umgebaut werden, nur die Pfade ändern sich.

## Was noch nötig wäre (etwa 2 bis 4 Tage)

- Ein Dockerfile oder Jib für die JAR.
- Die Anmeldesitzungen liegen im Arbeitsspeicher. Deshalb nur eine Instanz betreiben oder Spring Session JDBC einbauen (etwa ein halber Tag).
- Für echte Mails einen SMTP-Relay über Port 587 anbinden. Port 25 ist in Google Cloud gesperrt.
- `oeffentliche-adresse` auf die neue URL setzen. Der Rückmelde-Link für Vermittler muss öffentlich erreichbar bleiben, alles andere sollte zusätzlich geschützt werden, etwa durch IAP oder eine IP-Freigabe nur fürs Firmennetz.
- Klären, wie Bot Sandra an die Dateien kommt, wenn sie nicht mehr in einem lokalen Ordner liegen. Die App hat dafür schon `/api/bot`.
- Die Endpunkte zum Beenden und zur H2-Sicherung bräuchte man in der Cloud nicht mehr. Die Sicherung übernähme Cloud SQL.

## Geprüfte Optionen

| Option | Aufwand | Kosten (grob) | Bewertung |
| --- | --- | --- | --- |
| Cloud Run mit Cloud SQL und Cloud Storage | 2 bis 4 Tage | 60 bis 120 € im Monat (eine dauerhaft laufende Instanz, kleine Cloud-SQL-Instanz in Frankfurt) | technisch beste Lösung: Updates, HTTPS und Backups verwaltet |
| VM mit Compute Engine | ca. 1 Tag (JAR und H2 kopieren) | 25 bis 50 € im Monat | Updates, Backups und HTTPS in Eigenregie; für echte Kundendaten schwächer |
| App Engine | – | – | kein Vorteil gegenüber Cloud Run |

```mermaid
flowchart LR
  U["Mitarbeitende<br/>Browser"] -->|IAP / IP-Freigabe| CR["Cloud Run<br/>flotte-app.jar"]
  V["Vermittler<br/>Rückmelde-Link"] --> CR
  CR --> SQL[("Cloud SQL<br/>PostgreSQL, europe-west3")]
  CR --> GCS[("Cloud Storage<br/>Postausgang, Anlagen, Bot")]
  CR -->|Port 587| SMTP["SMTP-Relay"]
  B["Bot Sandra"] -->|/api/bot| CR
```

*Skizze der geprüften Zielarchitektur (nicht umgesetzt).*

## Datenschutz (ausschlaggebender Punkt)

Es geht um rund 11.600 Anfragen und 129.000 Vermittler mit echten Versicherungsdaten. Region Frankfurt (`europe-west3`) und ein Auftragsverarbeitungsvertrag mit Google wären Pflicht. Handelt es sich um Daten des Arbeitgebers, also eines Versicherers, gelten zusätzlich die BaFin-Regeln zur Auslagerung (VAIT und DORA). Dann darf die Anwendung **nicht in einem privaten Google-Konto** laufen, sondern nur in einer von der IT freigegebenen Cloud-Umgebung des Unternehmens. Bis dahin käme in der Cloud nur ein Betrieb mit anonymisierten Daten in Frage (Migrationsoption `anonymisieren`).

## Quellen

- [Cloud-SQL-Preise](https://cloud.google.com/sql/pricing/?hl=de)
- [Cloud-Run-Preise](https://cloud.google.com/run/pricing)
- [Cloud-Storage-Volumes in Cloud Run](https://docs.cloud.google.com/run/docs/configuring/services/cloud-storage-volume-mounts?hl=en)

<#
.SYNOPSIS
  Beendet die laufende Flotte-Anwendung sauber (Datenbank wird ordentlich geschlossen).

.DESCRIPTION
  Liest den Schlüssel aus der Datei "flotte.beenden-schluessel", die die Anwendung beim Start in ihr
  Arbeitsverzeichnis schreibt, und ruft damit /api/betrieb/beenden-lokal auf. Wartet, bis der Port frei ist.
  Statt Stop-Process verwenden: ein hartes Beenden kann die letzten Speicherungen kosten.

.EXAMPLE
  .\beenden.ps1 -Arbeitsverzeichnis C:\Users\ich\Downloads\Flottenrechner\migration-lauf
#>
param(
  [string]$Arbeitsverzeichnis = (Get-Location).Path,
  [int]$Port = 8080,
  [int]$WartezeitSekunden = 60
)
$datei = Join-Path $Arbeitsverzeichnis "flotte.beenden-schluessel"
if (-not (Test-Path $datei)) {
  Write-Error "Schlüsseldatei nicht gefunden: $datei (Arbeitsverzeichnis der laufenden Anwendung angeben)"
  exit 1
}
$schluessel = (Get-Content $datei -Raw).Trim()
try {
  Invoke-RestMethod -Method Post -Uri "http://localhost:$Port/api/betrieb/beenden-lokal" `
    -Headers @{ "X-Beenden-Schluessel" = $schluessel } | Out-Null
} catch {
  Write-Error "Anwendung hat das Beenden abgelehnt oder ist nicht erreichbar: $($_.Exception.Message)"
  exit 1
}
Write-Host "Anwendung wird beendet ..."
$ende = (Get-Date).AddSeconds($WartezeitSekunden)
while ((Get-Date) -lt $ende) {
  if (-not (Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue)) {
    Write-Host "Beendet. Port $Port ist frei."
    exit 0
  }
  Start-Sleep -Milliseconds 500
}
Write-Error "Die Anwendung läuft nach $WartezeitSekunden Sekunden noch."
exit 1

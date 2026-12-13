<#
.SYNOPSIS
  Schnürt das portable Paket „Flotte für den Firmenrechner“ (ZIP mit Anwendung, Java-21-Laufzeit und Startdateien).

.DESCRIPTION
  Auf einem Rechner mit Internetzugang ausführen (nicht auf dem Firmenrechner), nachdem „mvn package“ gelaufen ist.
  Lädt das Java-21-JRE (Eclipse Temurin, Windows x64, ZIP) von api.adoptium.net, legt es als Ordner „jre“ neben
  die Anwendung und packt alles nach target\Flotte-Firmenrechner.zip. Ist -Jre angegeben, wird kein Download gemacht.

.EXAMPLE
  .\tools\firmenrechner\paket-bauen.ps1
  .\tools\firmenrechner\paket-bauen.ps1 -Jre C:\Downloads\OpenJDK21U-jre_x64_windows_hotspot.zip
#>
param(
  [string]$Jar = (Join-Path $PSScriptRoot "..\..\flotte-app\target\flotte-app-0.1.0-SNAPSHOT.jar"),
  [string]$Jre = "",
  [string]$Ziel = (Join-Path $PSScriptRoot "..\..\target\Flotte-Firmenrechner.zip")
)
$ErrorActionPreference = "Stop"
if (-not (Test-Path $Jar)) { throw "Anwendung nicht gefunden: $Jar (vorher 'mvn package' ausführen)" }

$arbeit = Join-Path ([IO.Path]::GetTempPath()) ("flotte-paket-" + [guid]::NewGuid())
$ordner = Join-Path $arbeit "Flotte"
New-Item -ItemType Directory -Force $ordner | Out-Null
try {
  if (-not $Jre) {
    $Jre = Join-Path $arbeit "jre.zip"
    Write-Host "Lade Java-21-JRE (Temurin, Windows x64) ..."
    Invoke-WebRequest -UseBasicParsing -OutFile $Jre `
      "https://api.adoptium.net/v3/binary/latest/21/ga/windows/x64/jre/hotspot/normal/eclipse"
  }
  Expand-Archive $Jre -DestinationPath (Join-Path $arbeit "jre-entpackt")
  $wurzel = Get-ChildItem (Join-Path $arbeit "jre-entpackt") -Directory | Select-Object -First 1
  if (-not (Test-Path (Join-Path $wurzel.FullName "bin\java.exe"))) { throw "Im JRE-ZIP fehlt bin\java.exe" }
  Move-Item $wurzel.FullName (Join-Path $ordner "jre")

  Copy-Item $Jar (Join-Path $ordner "flotte-app.jar")
  foreach ($d in "Flotte-starten.cmd", "Flotte-beenden.cmd", "LIESMICH.txt") {
    Copy-Item (Join-Path $PSScriptRoot $d) $ordner
  }
  New-Item -ItemType Directory -Force (Split-Path $Ziel) | Out-Null
  if (Test-Path $Ziel) { Remove-Item $Ziel }
  Compress-Archive -Path $ordner -DestinationPath $Ziel
  Write-Host "Fertig: $((Resolve-Path $Ziel).Path)"
} finally {
  Remove-Item -Recurse -Force $arbeit -ErrorAction SilentlyContinue
}

@echo off
rem Beendet die Flotte-Anwendung sauber (Datenbank wird ordentlich geschlossen). Braucht kein PowerShell.
setlocal
cd /d "%~dp0"
if "%FLOTTE_PORT%"=="" set "FLOTTE_PORT=8080"
if not exist flotte.beenden-schluessel (
  echo Die Anwendung laeuft nicht ^(keine Schluesseldatei gefunden^).
  timeout /t 5 >nul
  exit /b 0
)
set /p SCHLUESSEL=<flotte.beenden-schluessel
curl.exe -s -o nul -X POST -H "X-Beenden-Schluessel: %SCHLUESSEL%" "http://localhost:%FLOTTE_PORT%/api/betrieb/beenden-lokal"
if errorlevel 1 (
  echo Die Anwendung hat nicht geantwortet.
) else (
  echo Flotte wird beendet ...
)
timeout /t 5 >nul

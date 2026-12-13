@echo off
rem Startet die Flotte-Anwendung ohne Installation und ohne Adminrechte.
rem Daten liegen im Unterordner "daten" neben dieser Datei. Fenster offen lassen, solange gearbeitet wird.
setlocal
cd /d "%~dp0"
if "%FLOTTE_PORT%"=="" set "FLOTTE_PORT=8080"
if /i "%~1"==":browser" goto browser

rem Java suchen: zuerst die mitgelieferte Laufzeit im Ordner "jre", sonst JAVA_HOME, sonst PATH
set "JAVA=%~dp0jre\bin\java.exe"
if not exist "%JAVA%" if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "JAVA=%JAVA_HOME%\bin\java.exe"
if not exist "%JAVA%" (
  where java >nul 2>nul && (set "JAVA=java") || (
    echo.
    echo  Java 21 wurde nicht gefunden.
    echo  Bitte das Java-21-JRE als ZIP entpacken und den Ordner in "jre" umbenennen,
    echo  so dass es "%~dp0jre\bin\java.exe" gibt. Siehe LIESMICH.txt.
    echo.
    pause
    exit /b 1
  )
)

rem Laeuft die Anwendung schon? Dann nur den Browser oeffnen.
curl.exe -s -o nul --max-time 2 "http://localhost:%FLOTTE_PORT%/" >nul 2>nul && (
  start "" "http://localhost:%FLOTTE_PORT%/"
  exit /b 0
)

title Flotte (Port %FLOTTE_PORT%) - dieses Fenster offen lassen
if not exist daten mkdir daten
echo.
echo  Flotte startet ... der Browser oeffnet sich gleich von selbst.
echo  Beenden: in der Anwendung "Betrieb > Anwendung beenden" oder Flotte-beenden.cmd.
echo  Protokoll: daten\flotte.log
echo.
start "Flotte - Browser" /min cmd /c ""%~f0" :browser"
"%JAVA%" -Xmx1g -Dfile.encoding=UTF-8 -jar "%~dp0flotte-app.jar" --spring.profiles.active=firmenrechner
echo.
echo  Flotte wurde beendet.
timeout /t 5 >nul
exit /b 0

:browser
rem Wartet bis zu zwei Minuten, bis die Anwendung antwortet, und oeffnet dann den Browser.
for /l %%i in (1,1,120) do (
  curl.exe -s -o nul --max-time 2 "http://localhost:%FLOTTE_PORT%/" >nul 2>nul && (
    start "" "http://localhost:%FLOTTE_PORT%/"
    exit /b 0
  )
  timeout /t 1 /nobreak >nul
)
start "" "http://localhost:%FLOTTE_PORT%/"
exit /b 0

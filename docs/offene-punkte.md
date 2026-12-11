# Offene Punkte

| Nr | Punkt | Stand |
|---|---|---|
| O-01 | Kunden-Ausgabe (Phase 2): Output-Blätter Mittel/Groß, `Befüllung_Output_Mittel/Groß`, Kopie Angebote/Spezifikationen/Struktur, Host-Übertrag | nicht portiert; die Daten dafür liefert das `Ergebnis` (Angebote, Spezifikationen, Beiträge). Ausgabe künftig über Template-Engine (PDF/DOCX), siehe Analyse Kap. 11 |
| O-02 | Makro `Befüllung` (Pflege der Angebote-Spalten Y/Z) | Pflegewerkzeug, nicht portiert |
| O-03 | Abgleich mit echtem Excel | Referenzwerte stammen aus LibreOffice mit den Original-Makros. Ein Stichprobenabgleich mit Microsoft Excel (einige Fälle) ist zu empfehlen |
| O-04 | Weitere Golden-Fälle | z. B. Sonderfahrzeuge (700er), Omnibus 651 Fern-/Nahverkehr, Leasing, gesetzliche Deckung mit Mittelflotte, Antwort „Nein“ auf Rückfragen. Fälle lassen sich mit `tools/golden` ohne Programmierung ergänzen |
| O-05 | A-01 (`AONuser`) fachlich klären | Fehler im Original beheben oder beibehalten? Entscheidung Fachbereich |
| O-06 | Rollen aus dem Identitätsdienst | Bis dahin wählt die Oberfläche die Rolle (nur Test/Abnahme) |
| O-07 | Nachlassgrenzen je Rolle | Die Grenzen sind heute Tarifparameter je Version (wie im Original). Rollenabhängige Grenzen über das Original hinaus wären eine fachliche Erweiterung |
| O-08 | Paralleltest im Betrieb | Analyse Kap. 12.2: neue Anfragen parallel im Excel und im Kern rechnen und Abweichungen protokollieren |

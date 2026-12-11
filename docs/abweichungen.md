# Abweichungen zum Original und Auffälligkeiten

Grundsatz: Das Verhalten des Excel wird 1:1 übernommen, auch wo es fragwürdig ist. Was sich nicht klären ließ, steht
hier offen, statt geraten zu werden.

## Im Original vorgefunden und bewusst nachgebaut

| ID | Thema | Beschreibung |
|---|---|---|
| A-01 | `AONuser` | In `Gesamtflotte_einlesen` ist `AONuser` lokal deklariert. Die Modulvariable bleibt deshalb in `Ergänzen_Prüfen` immer `False`; die erweiterte AO-Grenze wirkt nur in der Gesamt-Prüfung. Nachgebaut; fachlich klären. |
| A-02 | Rahmenpolice-Prüfung hängt von der Reihenfolge ab | Die Prüfung vergleicht jede Zeile mit der darüber. Nach dem ersten Lauf stehen Kürzel als WKZ in der Liste, ein zweiter Lauf sortiert dadurch anders und kann zu einem anderen Ergebnis kommen. Im Excel genauso. |
| A-03 | Vorgabewerte der Fahrzeugzeilen | Die Vorlage enthält in allen 1.000 Fahrzeugzeilen A = 1 und K = 0. Der Kern übernimmt das; das Ergebnis gibt nur die erfassten Zeilen aus. |
| A-04 | `Header:=xlGuess` bei der Sortierung | Excel rät, ob Zeile 6 eine Überschrift ist. Nachgebaut als „keine Überschrift“ (bei Zahlen in A6 rät Excel genauso). Bei ungewöhnlichen Eingaben theoretisch abweichend. |

## Bewusste Abweichungen (Anforderung oder Technik)

| ID | Thema | Beschreibung |
|---|---|---|
| B-01 | Kennwort, Benutzer-ID-Listen, Namensprüfung | ersetzt durch `Berechtigung` aus konfigurierbaren Rollen (TAR-19). Das Kennwortfeld (B22) gibt es in der API nicht; seine Zelle wird im Ergebnis immer „normal“ gefärbt. |
| B-02 | Underwriter-Rückfrage | Die Wahl „Underwriter- oder Normal-Fassung“ für einzelne Benutzer entfällt; sie folgt aus der Rolle. |
| B-03 | Manuelle Neuberechnung | Das Original schaltet zeitweise auf manuelle Berechnung. Der Kern rechnet immer mit aktuellen Werten. In allen Testfällen ohne Unterschied; ein Fall, in dem Excel mit veralteten Werten rechnet, ist nicht bekannt. |
| B-04 | Volumen-Kontrolle | Excel merkt sich bestätigte Volumina im Blatt und fragt nur bei Änderung erneut. Die API ist zustandslos: Die Bestätigung wird je Anfrage mitgegeben; die Oberfläche fragt nach jeder Eingabeänderung erneut. |
| B-05 | Stempel-Datum | Format `TT.MM.JJJJ` (deutsches Excel). Die LibreOffice-Referenz liefert `MM/TT/JJJJ`; der Test rechnet um. |
| B-06 | Ganzzahlüberlauf | VBA-Überläufe bei `Integer` (z. B. > 32.767 Fahrzeuge) werden nicht nachgebildet. |
| B-07 | Kunden-Ausgabe | Die Erzeugung der Excel-Kundendatei (Angebotsblatt-Kopie, Output-Blätter, Host-Übertrag) ist nicht Teil des Kerns, siehe offene Punkte. Die Abschlussmeldung des Originals („…separate Excel-Datei…“) wird trotzdem 1:1 ausgegeben. |
| B-08 | Eingaben typisiert | Die API nimmt typisierte Werte (Zahl, Datum, Auswahl). Ziffernfolgen in Segment/Hersteller/Typ werden wie bei der Excel-Eingabe zu Zahlen. Werte mit `null` behalten die Vorbelegung des Excel. |

## Harness (nur Testumgebung)

Die Anpassungen der Original-Makros für LibreOffice sind in [golden-master.md](golden-master.md) beschrieben. Sie
betreffen nur die Erzeugung der Referenzwerte, nicht den Kern.

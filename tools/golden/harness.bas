Public HarnessLast As String
Function HMsgBox(Prompt, Optional Buttons = 0, Optional Title = "") As Integer
  HarnessLog "MSG: " & Prompt
  If InStr(Prompt, "violett") > 0 Then
    HMsgBox = 7
  ElseIf (Buttons And 4) = 4 Then
    HMsgBox = 6
  Else
    HMsgBox = 1
  End If
End Function
Function Ping()
  Ping = "pong"
End Function
Sub RunPruef()
  On Error GoTo EH
  HarnessLog "startPruef"
  Sheets("Gesamt-Flotte").Visible = True
  Gesamtflotte_einlesen True
  If Not Sheets("Gesamt-Flotte").Visible Then HarnessLog "GESAMT_OK"
  HarnessLog "endPruef"
  Exit Sub
EH:
  HarnessLog "ERR Pruef at " & HarnessLast & " " & Err.Number & " " & Err.Description & " line " & Erl
End Sub
Sub RunMain()
  On Error GoTo EH
  HarnessLog "start"
  Sheets("VolumenKontrolle").Visible = False
  Ergänzen_Prüfen
  If Sheets("VolumenKontrolle").Visible Then HarnessLog "VOLUMENKONTROLLE"
  HarnessLog "end"
  Exit Sub
EH:
  HarnessLog "ERR " & Err.Number & " " & Err.Description & " line " & Erl
End Sub
Sub RunVK()
  On Error GoTo EH
  HarnessLog "startVK"
  VolumenKontrolle
  HarnessLog "endVK"
  Exit Sub
EH:
  HarnessLog "ERR VK at " & HarnessLast & " " & Err.Number & " " & Err.Description & " line " & Erl
End Sub
Sub HarnessLog(t)
  Dim r As Long
  r = 1
  Do While ThisComponent.Sheets.getByName("Vermerk").getCellByPosition(25, r).String <> ""
    r = r + 1
  Loop
  ThisComponent.Sheets.getByName("Vermerk").getCellByPosition(25, r).String = t
End Sub

Function HarnessEndDown(shName, r0, c0) As Long
  ' Excel-Semantik von Range.End(xlDown) fuer eine Startzelle
  Dim sh, r As Long
  Set sh = ThisComponent.Sheets.getByName(shName)
  r = r0
  If sh.getCellByPosition(c0 - 1, r - 1).getType() <> com.sun.star.table.CellContentType.EMPTY And sh.getCellByPosition(c0 - 1, r).getType() <> com.sun.star.table.CellContentType.EMPTY Then
    Do While sh.getCellByPosition(c0 - 1, r).getType() <> com.sun.star.table.CellContentType.EMPTY
      r = r + 1
    Loop
  Else
    r = r + 1
    Do While r < 1048576 And sh.getCellByPosition(c0 - 1, r - 1).getType() = com.sun.star.table.CellContentType.EMPTY
      r = r + 1
    Loop
  End If
  HarnessEndDown = r
End Function

Function HNum(v) As Double
  If IsEmpty(v) Then
    HNum = 0
  ElseIf VarType(v) = vbString Then
    If v = "" Then HNum = 0 Else HNum = CDbl(v)
  Else
    HNum = v
  End If
End Function
Function HMax(a, b) As Double
  If HNum(a) >= HNum(b) Then HMax = HNum(a) Else HMax = HNum(b)
End Function
Function HMin(a, b) As Double
  If HNum(a) <= HNum(b) Then HMin = HNum(a) Else HMin = HNum(b)
End Function

Function HIsDate(v) As Boolean
  If VarType(v) = vbDouble Or VarType(v) = vbDate Then
    HIsDate = (v >= 1)
  Else
    HIsDate = IsDate(v)
  End If
End Function
' Excel-Sortierung von Flotte!A6:Q3005 (Ersatz für das in LibreOffice nicht unterstützte Sort-Objekt).
' Schlüssel: D auf, E ab, F auf, L ab, M ab. Zahlen vor Text, Text ohne Groß-/Kleinschreibung,
' leere Zellen immer zuletzt, stabil (Einfügesortierung).
Function HSortRang(v) As Integer
  If VarType(v) = 8 Then
    If v = "" Then
      HSortRang = 2
    Else
      HSortRang = 1
    End If
  Else
    HSortRang = 0
  End If
End Function
Function HSortVgl(a, b, absteigend As Boolean) As Integer
  Dim ra As Integer, rb As Integer, c As Integer
  ra = HSortRang(a) : rb = HSortRang(b)
  If ra = 2 Or rb = 2 Then
    If ra = rb Then
      HSortVgl = 0
    ElseIf ra = 2 Then
      HSortVgl = 1
    Else
      HSortVgl = -1
    End If
    Exit Function
  End If
  If ra <> rb Then
    If ra < rb Then c = -1 Else c = 1
  ElseIf ra = 0 Then
    If a < b Then
      c = -1
    ElseIf a > b Then
      c = 1
    Else
      c = 0
    End If
  Else
    c = StrComp(LCase(a), LCase(b), 0)
  End If
  If absteigend Then c = -c
  HSortVgl = c
End Function
Function HSortZeileVgl(x, y) As Integer
  Dim k, d, i As Integer, c As Integer
  k = Array(3, 4, 5, 11, 12)
  d = Array(False, True, False, True, True)
  For i = 0 To 4
    c = HSortVgl(x(k(i)), y(k(i)), d(i))
    If c <> 0 Then
      HSortZeileVgl = c
      Exit Function
    End If
  Next i
  HSortZeileVgl = 0
End Function
Sub HarnessSort()
  Dim sh, rng, daten, n As Long, i As Long, j As Long, s As Long, z, t, cell
  sh = ThisComponent.Sheets.getByName("Flotte")
  rng = sh.getCellRangeByName("A6:Q3005")
  daten = rng.getDataArray()
  n = 0
  For i = 0 To UBound(daten)
    For s = 0 To 16
      If Not (VarType(daten(i)(s)) = 8 And daten(i)(s) = "") Then n = i + 1
    Next s
  Next i
  If n < 2 Then Exit Sub
  Dim zeilen(n - 1)
  For i = 0 To n - 1
    zeilen(i) = daten(i)
  Next i
  For i = 1 To n - 1
    t = zeilen(i)
    j = i - 1
    Do While j >= 0
      If HSortZeileVgl(zeilen(j), t) <= 0 Then Exit Do
      zeilen(j + 1) = zeilen(j)
      j = j - 1
    Loop
    zeilen(j + 1) = t
  Next i
  For i = 0 To n - 1
    z = zeilen(i)
    For s = 0 To 16
      cell = sh.getCellByPosition(s, 5 + i)
      If VarType(z(s)) = 8 Then
        If z(s) = "" Then
          cell.clearContents(1 + 2 + 4 + 16)
        Else
          cell.setString(z(s))
        End If
      Else
        cell.setValue(z(s))
      End If
    Next s
  Next i
End Sub
' Berechtigungen des Testfalls (statt Benutzer-ID-Listen und Kennwort des Originals), aus Vermerk!Y2
Function HarnessFlag(name As String) As Boolean
  HarnessFlag = InStr("," & ThisComponent.Sheets.getByName("Vermerk").getCellByPosition(24, 1).String & ",", "," & name & ",") > 0
End Function
Sub RunTableau()
  On Error GoTo EH
  HarnessLog "startTableau"
  Sheets("Tableau").Visible = True
  schv_Gesamtjahre_prüfen
  If Not Sheets("Tableau").Visible Then HarnessLog "STRUKTUR_OK"
  HarnessLog "endTableau"
  Exit Sub
EH:
  HarnessLog "ERR Tableau " & Err.Number & " " & Err.Description & " line " & Erl
End Sub
Sub RunTableaus()
  On Error GoTo EH
  HarnessLog "startTableaus"
  Sheets("Tableaus").Visible = True
  schv_Einzeljahre_prüfen
  If Not Sheets("Tableaus").Visible Then HarnessLog "STRUKTUR_OK"
  HarnessLog "endTableaus"
  Exit Sub
EH:
  HarnessLog "ERR Tableaus " & Err.Number & " " & Err.Description & " line " & Erl
End Sub

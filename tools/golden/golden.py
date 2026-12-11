"""Golden-Master-Generator: fuellt den Original-Rechner in LibreOffice, fuehrt die Original-VBA-Makros aus
und liest die Ergebnisse. Aufruf: python3 golden.py <rechner.xlsm> <case.json> <out.json>"""
import uno, sys, time, json
from com.sun.star.beans import PropertyValue
def prop(n,v):
    p=PropertyValue(); p.Name=n; p.Value=v; return p
def connect():
    local=uno.getComponentContext()
    r=local.ServiceManager.createInstanceWithContext("com.sun.star.bridge.UnoUrlResolver",local)
    for _ in range(60):
        try: return r.resolve("uno:socket,host=localhost,port=2002;urp;StarOffice.ComponentContext")
        except Exception: time.sleep(1)
    raise SystemExit("no LO")
def col2n(c):
    n=0
    for ch in c: n=n*26+ord(ch)-64
    return n
def a1(ref):
    i=0
    while ref[i].isalpha(): i+=1
    return col2n(ref[:i])-1, int(ref[i:])-1
def setc(sh,ref,v):
    c,r=a1(ref); cell=sh.getCellByPosition(c,r)
    if v is None: cell.setString("")
    elif isinstance(v,(int,float)) and not isinstance(v,bool): cell.setValue(v)
    else: cell.setString(str(v))
def getc(sh,c,r):
    cell=sh.getCellByPosition(c,r)
    t=cell.Type.value
    if t=="EMPTY": return None
    if t=="VALUE": return cell.Value
    if t=="TEXT": return cell.String
    # FORMULA
    frt=cell.FormulaResultType2
    if frt==1: return cell.Value   # VALUE
    if frt==4: return "#ERR:"+cell.String
    return cell.String
ctx=connect(); smgr=ctx.ServiceManager
desktop=smgr.createInstanceWithContext("com.sun.star.frame.Desktop",ctx)
src,casef,outf=sys.argv[1:4]
case=json.load(open(casef))
doc=desktop.loadComponentFromURL(uno.systemPathToFileUrl(src),"_blank",0,(prop("Hidden",False),prop("MacroExecutionMode",4)))
S=doc.Sheets
for sh in ("Gesamt-Flotte","Flotte","Migration","Vermerk","Tableau","Tableaus"): S.getByName(sh).unprotect("")
for _n in S.ElementNames: S.getByName(_n).IsVisible=True
g=S.getByName("Gesamt-Flotte")
for k,v in case["gesamt"].items(): setc(g,k,v)
fl=S.getByName("Flotte")
import functools
def _key(v, desc):
    # Excel-Sortierreihenfolge: Zahlen < Text < (leer immer zuletzt)
    if v is None or v=="": return None
    if isinstance(v,(int,float)) and not isinstance(v,bool): return (0,v)
    return (1,str(v).lower())
def _cmp(a,b):
    for idx,desc in ((3,False),(4,True),(5,False),(11,True),(12,True)):
        ka=_key(a[idx] if idx<len(a) else None,desc); kb=_key(b[idx] if idx<len(b) else None,desc)
        if ka==kb: continue
        if ka is None: return 1
        if kb is None: return -1
        if ka[0]!=kb[0]:
            r=-1 if ka[0]<kb[0] else 1
        else:
            r=-1 if ka[1]<kb[1] else 1
        return -r if desc else r
    return 0
# Sortierung erfolgt im Makrolauf (HarnessSort), Eingabe bleibt in Erfassungsreihenfolge
cols="ABCDEFGHIJKLMNOPQ"
for i,row in enumerate(case["flotte"]):
    for j,v in enumerate(row):
        if v is not None and v!="": setc(fl,f"{cols[j]}{6+i}",v)
for k,v in case.get("migration",{}).items(): setc(S.getByName("Migration"),k,v)
_b=case.get("berechtigung",{})
S.getByName("Vermerk").getCellByPosition(24,1).setString(",".join(k for k,v in _b.items() if v is True))
doc.calculateAll()
import re
doc.BasicLibraries.loadLibrary("VBAProject")
m1=doc.BasicLibraries.getByName("VBAProject").getByName("Modul1")
m1=re.sub(r"Private Declare PtrSafe Function apiGetUserName[^\n]*_\n[^\n]*\n","",m1)
m1=re.sub(r"Function getOSUserName\(\) As String.*?End Function","Function getOSUserName() As String\n  getOSUserName = \"TEST01\"\nEnd Function",m1,flags=re.S)
m1=m1.replace("= xlThemeColorAccent3","= 7").replace("= xlThemeColorAccent1","= 5")
m1=re.sub(r"\s*_\r?\n\s*(?=\.)","",m1)
m1=re.sub(r" _\r?\n\s*"," ",m1)
m1=re.sub(r"(?m)^(\s*)([^'\n]*?)\.Protect\b.*$",r"\1' harness: protect entfernt",m1)
m1=re.sub(r"(Sheets\(\"[^\"]+\"\)\.|ActiveSheet\.)?Cells\(([^()]+),\s*([^()]+)\)\.End\(xlDown\)\.Row",
          lambda mm: f"HarnessEndDown({chr(34)+mm.group(1)[8:-3]+chr(34) if mm.group(1) and mm.group(1).startswith('Sheets') else 'ActiveSheet.Name'}, {mm.group(2)}, {mm.group(3)})", m1)
# Datumswerte: Eingaben liegen als Excel-Seriennummer vor (in Excel: Datumszelle -> IsDate = True)
m1=m1.replace('Datum = "26.04.1968"','Datum = DateSerial(1968, 4, 26)').replace("IsDate(Cells(","HIsDate(Cells(")
m1=m1.replace("Application.WorksheetFunction.Max(","HMax(").replace("Application.WorksheetFunction.Min(","HMin(")
# Standardeigenschaft: Excel wertet Funktion(Cells(..)) mit .Value aus, LibreOffice nicht immer (z. B. IsNumeric, IsEmpty)
m1=re.sub(r'(\b(?:IsNumeric|IsEmpty|Trim\$?|LCase|UCase|Val|CStr|Len|CDbl|CLng|CInt|Int)\()((?:Sheets\("[^"]*"\)\.)?Cells\([^()]*\))\)',r'\1\2.Value)',m1)
# Berechtigungen: Benutzer-ID-Listen und Kennwortpruefung des Originals durch Testfall-Flags ersetzen (keine IDs/Kennwoerter im Repo)
m1=re.sub(r"Sub Underwriter_schreibenlesen\(auchschreiben As Boolean\).*?\nEnd Sub",
          "Sub Underwriter_schreibenlesen(auchschreiben As Boolean)\n  Underwriter = HarnessFlag(\"underwriter\")\n  Underwriter_eng = HarnessFlag(\"underwriterEng\")\nEnd Sub",m1,count=1,flags=re.S)
_kw="  ' Fzg-Nachlass-Spalte auf dem Flotten-Blatt genau dann anzeigen"
assert _kw in m1, "Kennwort-Block nicht gefunden"
m1=m1.replace(_kw,"  If HarnessFlag(\"erweiterteVersion\") Then UWKBVersion = True\n  If HarnessFlag(\"supervisor\") Then\n    UWKBVersion = True\n    SupervisorVersion = True\n  End If\n"+_kw,1)
# MsgBox: LibreOffice bevorzugt die eingebaute Funktion, daher explizit auf die Harness-Variante umleiten
m1=re.sub(r"\bMsgBox\b","HMsgBox",m1)
_ls=m1.split("\n")
_sub="?"; _start=0
for _i,_l in enumerate(_ls):
    _m=re.match(r"\s*(?:Private |Public )?(?:Sub|Function) (\w+)",_l)
    if _m: _sub=_m.group(1); _start=_i
    if re.search(r"\bFatal_Error\s*$",_l) and "Sub Fatal_Error" not in _l:
        _ls[_i]=_l.replace("Fatal_Error",f"HarnessLog \"FE@{_sub}+{_i-_start}\": Fatal_Error")
m1="\n".join(_ls)
m1=m1.replace("Sub holfaktor(Sparte As Byte, Merkmal As String, Ausprägung_num As Long, Ausprägung_char As String)","Sub holfaktor(Sparte As Byte, Merkmal As String, Ausprägung_num As Long, Ausprägung_char As String)\n  HarnessLast = \"holfaktor \" & Sparte & \" \" & Merkmal & \" \" & Ausprägung_num & \" \" & Ausprägung_char")
# Phase 1: Kunden-Output-Blaetter und Kopie in neue Arbeitsmappe nicht ausfuehren, stattdessen Endergebnisse protokollieren
_out_block=re.compile(r'ThisWorkbook\.Worksheets\("Output_ " & Art\)\.Copy.*?Befüllung_Output_Groß\s*\n\s*End If', re.S)
assert _out_block.search(m1), "Output-Block nicht gefunden"
m1=_out_block.sub("' harness: Output-Blaetter (Phase 2) uebersprungen", m1, count=1)
_kopie='  Sheets("Angebote " & Art).Copy\n'
assert _kopie in m1, "Kopie-Zeile nicht gefunden"
# Abschlussmeldungen des Originals (stehen hinter dem Output-Teil) vor dem Abbruch ausgeben
_schluss=re.search(r"  ' Hinweis über Nicht-Integration Fzg-spezifischer Nachlässe:\n(.*?\n  End If\n.*?\n  End If\n)", m1, re.S)
assert _schluss, "Abschlussmeldungen nicht gefunden"
_kopie_neu_prefix=_schluss.group(1).replace('  Sheets("Spezifikationen").Select\n','')
m1=m1.replace(_kopie,'  HarnessLog "ERGEBNIS|" & Str(BeitragGesamt_KH) & "|" & Str(BeitragGesamt_Kasko) & "|" & Str(BeitragGesamt_VSV) & "|" & Str(BeitragGesamt_Gesamt) & "|" & Str(BeitragGesamt_Saison) & "|" & Str(Istgröße) & "|" & Prüf_Rahm & "|" & Str(DSBKH) & "|" & Str(DSBKV) & "|" & Str(DSBKT) & "|" & Stempel\n'+_kopie_neu_prefix+'  Exit Sub\n',1)
m1=re.sub(r"Sub SortierenWKZ\(\).*?End Sub","Sub SortierenWKZ()\n  ' Harness: LibreOffice kennt das Excel-Sort-Objekt nicht, Excel-Regeln in HarnessSort nachgebildet\n  HarnessSort\nEnd Sub",m1,flags=re.S)
m1=m1.replace("Sub Fatal_Error()","Sub Fatal_Error()\n  HarnessLog HarnessLast\n  HarnessLog \"FATAL_ERROR\"",1)
if case.get("trace"):
    _ls=m1.split("\n"); _out=[]; _inproc=False; _prev=""
    for _i,_l in enumerate(_ls):
        _t=_l.strip()
        if _t.startswith("Sub Ergänzen_Prüfen"): _inproc=True
        elif _inproc and _t.startswith("End Sub"): _inproc=False
        if _inproc and _t and not re.match(r"(?i)^(case|else|elseif|end|loop|next|do|for|if|select|dim|const|with|'|\.|#|rem|sub|private|public)\b",_t) and not _prev.lower().startswith("select case") and not _t.startswith("."):
            _out.append(f"HarnessLast = \"L{_i}\"")
        _out.append(_l)
        if _t: _prev=_t
    m1="\n".join(_out)
open("/tmp/m1_patched.bas","w").write(m1)
harness = """Option VBASupport 1\n"""+open("harness.bas").read()
lib=doc.BasicLibraries.createLibrary("Harn")
lib.insertByName("Modul1",m1)
lib.insertByName("Harness",harness)
sp=doc.getScriptProvider()
log=[]
def run(name, mod="Harness"):
    try:
        sp.getScript(f"vnd.sun.star.script:Harn.{mod}.{name}?language=Basic&location=document").invoke((),(),())
        log.append(name+": ok")
    except Exception as e:
        log.append(name+": "+str(e)[:300])
def vermerk():
    vm=S.getByName("Vermerk"); r=1; l=[]
    while vm.getCellByPosition(25,r).String!="":
        l.append(vm.getCellByPosition(25,r).String); r+=1
    return l
run("Ping"); run("RunPruef")
# Wie in der Oberflaeche: Flotten-Blatt erst nach erfolgreicher Pruefung der Gesamt-Flotte erreichbar
_weiter="GESAMT_OK" in vermerk()
# Bestands-Struktur nicht konstant: wie in der Oberflaeche erst Tableau (Gesamtjahre) oder Tableaus (Einzeljahre) pruefen
if _weiter and (case.get("tableaus") or case.get("tableau")):
    for _n in S.ElementNames: S.getByName(_n).IsVisible=True
    if case.get("tableaus"):
        for k,v in case["tableaus"].items(): setc(S.getByName("Tableaus"),k,v)
        run("RunTableaus")
    else:
        for k,v in case["tableau"].items(): setc(S.getByName("Tableau"),k,v)
        run("RunTableau")
    _weiter="STRUKTUR_OK" in vermerk()
if _weiter:
    for _n in S.ElementNames: S.getByName(_n).IsVisible=True
    run("RunMain")
    for _n in S.ElementNames: S.getByName(_n).IsVisible=True
    # VolumenKontrolle nur, wenn das Original dorthin weitergeleitet hat
    if case.get("volumenkontrolle",True) and any(x.startswith("VOLUMENKONTROLLE") for x in vermerk()):
        run("RunVK")
doc.calculateAll()
vm=S.getByName("Vermerk")
r=1
while vm.getCellByPosition(25,r).String!="":
    log.append(vm.getCellByPosition(25,r).String); r+=1
out={"log":log}
n=len(case["flotte"])
out["flotte"]=[[getc(fl,c,r) for c in range(0,22)] for r in range(5,5+n)]
rt=S.getByName("Rechen-Tableau")
out["cred"]={"KH":getc(rt,11,12),"KV":getc(rt,21,12),"KT":getc(rt,21,12)}
out["rechen_tableau_7_15"]={f"{chr(65+c) if c<26 else 'A'+chr(39+c)}{r+1}":getc(rt,c,r) for r in range(6,15) for c in range(7,22)}
art=case["gesamt"].get("B9","Mittel")
ang=S.getByName("Angebote "+art)
out["angebote"]=[[getc(ang,c,r) for c in range(0,26)] for r in range(13,320)]
sp_=S.getByName("Spezifikationen")
out["spezifikationen"]=[[getc(sp_,c,r) for c in range(0,4)] for r in range(0,54)]
tab=S.getByName("Tableau")
out["tableau"]=[[getc(tab,c,r) for c in range(1,4)] for r in range(8,17)]
# Faerbungen (Excel-Farben sind BGR, LibreOffice liefert RGB)
def _bgr(c): return ((c & 0xFF) << 16) | (c & 0xFF00) | ((c >> 16) & 0xFF)
_farben={_bgr(13311):"WIDERSPRUCH",_bgr(49407):"ERGAENZEN",_bgr(6750207):"GGF_EINGEBEN",_bgr(5296274):"NORMAL",
         _bgr(12632256):"KEINE_EINGABE",_bgr(10027161):"RAHMENPOLICE_ABWEICHUNG"}
def _farbe(sh,c,r):
    return _farben.get(sh.getCellByPosition(c,r).CellBackColor)
gf=S.getByName("Gesamt-Flotte")
out["farben"]={"Gesamt-Flotte":{f"B{r+1}":_farbe(gf,1,r) for r in range(4,101)},
               "Flotte":{f"{cols[c] if c<17 else 'RSTUV'[c-17]}{r+1}":_farbe(fl,c,r) for r in range(5,5+n) for c in range(0,22)}}
open(outf,"w").write(json.dumps(out,ensure_ascii=False,indent=1,default=str))
doc.close(True)
print("\n".join(log))

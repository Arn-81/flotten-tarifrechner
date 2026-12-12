# Erzeugt die Word-Fassung des Benutzerhandbuchs (docs/handbuch/word) aus den Markdown-Dateien.
# Voraussetzung: pandoc, python-docx und LibreOffice (füllt das Inhaltsverzeichnis mit Seitenzahlen). Aufruf: python3 tools/handbuch/word/word_erzeugen.py
import re, subprocess, sys, os, shutil, tempfile, docx
from docx.shared import Pt, RGBColor, Cm
from docx.oxml.ns import qn
from docx.oxml import OxmlElement
HIER = os.path.dirname(os.path.abspath(__file__))
QUELLE = os.path.join(HIER, "../../../docs/handbuch")
ZIEL = sys.argv[1] if len(sys.argv) > 1 else os.path.join(QUELLE, "word")
os.makedirs(ZIEL, exist_ok=True)
STAND = "Stand 12.12.2026 · Version 0.1.0 · Tarif FT2026-V01"
DATEIEN = [
  ("README.md", "00_Übersicht"),
  ("grundhandbuch.md", "01_Grundhandbuch"),
  ("rolle-underwriting.md", "02_Rollenhandbuch_Underwriting_und_Sachbearbeitung"),
  ("rolle-vertrieb.md", "03_Rollenhandbuch_Vertrieb_und_Außendienst"),
  ("rolle-sanierung.md", "04_Rollenhandbuch_Sanierung_und_Beitragsanpassung"),
  ("rolle-stammdaten.md", "05_Rollenhandbuch_Stammdaten"),
  ("rolle-fuehrung-agentur.md", "06_Rollenhandbuch_Kennzahlen_Führung_und_Agentur"),
  ("rolle-administration.md", "07_Rollenhandbuch_Administration_und_Betrieb"),
]
NAMEN = {"README.md":"Übersicht","grundhandbuch.md":"Grundhandbuch","rolle-underwriting.md":"Rollenhandbuch Underwriting",
 "rolle-vertrieb.md":"Rollenhandbuch Vertrieb","rolle-sanierung.md":"Rollenhandbuch Sanierung","rolle-stammdaten.md":"Rollenhandbuch Stammdaten",
 "rolle-fuehrung-agentur.md":"Rollenhandbuch Kennzahlen","rolle-administration.md":"Rollenhandbuch Administration"}

def vorbereiten(text, datei):
    if datei == "README.md":
        text = text.split("## Bildschirmfotos aktualisieren")[0]
    # Links auf andere Handbücher: als Hinweis im Text (Word-Dateien sind getrennt)
    def link(m):
        t, ziel = m.group(1), m.group(2)
        f = ziel.split("#")[0].split("/")[-1]
        if f in NAMEN and t.strip() != NAMEN[f]:
            return f"*{t}* ({NAMEN[f]})" if "Rollenhandbuch" not in t and "handbuch" not in t.lower() else f"*{t}*"
        return f"*{t}*"
    text = re.sub(r"(?<!!)\[([^\]]+)\]\(([^)\s]+\.md[^)]*)\)", link, text)
    text = re.sub(r"(?<!!)\[([^\]]+)\]\((#[^)]*)\)", r"*\1*", text)
    text = re.sub(r"(!\[[^\]]*\]\(bilder/[^)]+\))", r"\1{width=16.5cm}", text)
    # Leerzeile vor Listen, die direkt an einen Absatz anschließen (GitHub erlaubt das, Pandoc nicht)
    zeilen, vorher = [], ""
    for z in text.split("\n"):
        liste = re.match(r"^(\* |- |\d+\. )", z)
        if liste and vorher.strip() and not re.match(r"^\s*(\* |- |\d+\. )", vorher) and not vorher.startswith(("|", ">", "    ")) and not vorher.startswith(" "):
            zeilen.append("")
        zeilen.append(z); vorher = z
    return "\n".join(zeilen)

def tabellen(pfad):
    d = docx.Document(pfad)
    for t in d.tables:
        tbl = t._tbl
        tblPr = tbl.tblPr
        for alt in tblPr.findall(qn('w:tblBorders')): tblPr.remove(alt)
        b = OxmlElement('w:tblBorders')
        for k in ['top','bottom','insideH']:
            e = OxmlElement(f'w:{k}'); e.set(qn('w:val'),'single'); e.set(qn('w:sz'),'4'); e.set(qn('w:color'),'D2D2D7'); b.append(e)
        for k in ['left','right','insideV']:
            e = OxmlElement(f'w:{k}'); e.set(qn('w:val'),'nil'); b.append(e)
        tblPr.append(b)
        w = tblPr.find(qn('w:tblW'))
        if w is None: w = OxmlElement('w:tblW'); tblPr.append(w)
        w.set(qn('w:type'),'pct'); w.set(qn('w:w'),'5000')
        mar = OxmlElement('w:tblCellMar')
        for k,v in [('top','60'),('bottom','60'),('left','100'),('right','100')]:
            e=OxmlElement(f'w:{k}'); e.set(qn('w:w'),v); e.set(qn('w:type'),'dxa'); mar.append(e)
        tblPr.append(mar)
        for i,row in enumerate(t.rows):
            if i == 0:
                trPr = row._tr.get_or_add_trPr(); h = OxmlElement('w:tblHeader'); trPr.append(h)
            for c in row.cells:
                if i == 0:
                    tcPr = c._tc.get_or_add_tcPr(); sh = OxmlElement('w:shd')
                    sh.set(qn('w:val'),'clear'); sh.set(qn('w:color'),'auto'); sh.set(qn('w:fill'),'F5F5F7'); tcPr.append(sh)
                for p in c.paragraphs:
                    p.paragraph_format.space_after = Pt(0); p.paragraph_format.space_before = Pt(0)
                    for r in p.runs:
                        r.font.size = Pt(9.5)
                        if i == 0: r.font.bold = True
    # Abstand nach Tabellen
    body = d.element.body
    for t in d.tables:
        nxt = t._tbl.getnext()
        if nxt is not None and nxt.tag == qn('w:p'):
            pPr = nxt.find(qn('w:pPr'))
            if pPr is None: pPr = OxmlElement('w:pPr'); nxt.insert(0, pPr)
            sp = pPr.find(qn('w:spacing'))
            if sp is None: sp = OxmlElement('w:spacing'); pPr.append(sp)
            sp.set(qn('w:before'), '160')
    d.save(pfad)

W = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"

def _ueberschriften(d):
    """(Ebene, Text, Textmarke) aller Überschriften 1 und 2; Pandoc setzt die Textmarke direkt davor."""
    erg, vorher = [], None
    for el in d.element.body:
        if el.tag == qn('w:p'):
            st = el.find(qn('w:pPr') + '/' + qn('w:pStyle'))
            if st is not None and st.get(qn('w:val')) in ('Heading1', 'Heading2') \
                    and vorher is not None and vorher.tag == qn('w:bookmarkStart'):
                text = "".join(t.text or "" for t in el.iter(qn('w:t')))
                erg.append((1 if st.get(qn('w:val')) == 'Heading1' else 2, text, vorher.get(qn('w:name'))))
        vorher = el
    return erg

def _run(text=None, tab=False, fld=None, instr=None):
    r = OxmlElement('w:r')
    if fld:
        e = OxmlElement('w:fldChar'); e.set(qn('w:fldCharType'), fld); r.append(e)
    elif instr:
        e = OxmlElement('w:instrText'); e.set(qn('xml:space'), 'preserve'); e.text = instr; r.append(e)
    elif tab:
        r.append(OxmlElement('w:tab'))
    else:
        e = OxmlElement('w:t'); e.set(qn('xml:space'), 'preserve'); e.text = text; r.append(e)
    return r

def _verzeichnis_schreiben(pfad, seiten):
    """Schreibt das Word-Inhaltsverzeichnis (TOC-Feld) mit Einträgen, Links und Seitenzahlen aus."""
    d = docx.Document(pfad)
    sdt = d.element.body.find('.//' + qn('w:sdt'))
    inhalt = sdt.find(qn('w:sdtContent'))
    absaetze = inhalt.findall(qn('w:p'))
    for p in absaetze[1:]:
        inhalt.remove(p)
    eintraege = _ueberschriften(d)
    for i, (ebene, text, marke) in enumerate(eintraege):
        p = OxmlElement('w:p'); pPr = OxmlElement('w:pPr'); ps = OxmlElement('w:pStyle')
        ps.set(qn('w:val'), f'toc{ebene}'); pPr.append(ps); p.append(pPr)
        if i == 0:
            p.append(_run(fld='begin')); p.append(_run(instr='TOC \\o "1-2" \\h \\z \\u')); p.append(_run(fld='separate'))
        h = OxmlElement('w:hyperlink'); h.set(qn('w:anchor'), marke); h.set(qn('w:history'), '1')
        h.append(_run(text)); h.append(_run(tab=True))
        h.append(_run(fld='begin')); h.append(_run(instr=f' PAGEREF {marke} \\h ')); h.append(_run(fld='separate'))
        h.append(_run(str(seiten.get(marke, 1)))); h.append(_run(fld='end'))
        p.append(h)
        if i == len(eintraege) - 1:
            p.append(_run(fld='end'))
        inhalt.append(p)
    # Abstand zwischen Verzeichnis und Text
    nach = sdt.getnext()
    if nach is not None and nach.tag == qn('w:p'):
        pPr = nach.find(qn('w:pPr'))
        if pPr is None: pPr = OxmlElement('w:pPr'); nach.insert(0, pPr)
        sp = pPr.find(qn('w:spacing'))
        if sp is None: sp = OxmlElement('w:spacing'); pPr.append(sp)
        sp.set(qn('w:before'), '360')
    d.save(pfad)
    return eintraege

def _seiten_ermitteln(pfad, eintraege):
    """Rendert das Dokument mit LibreOffice (Arial ~ Liberation Sans) und sucht die Seite jeder Überschrift."""
    tmp = tempfile.mkdtemp()
    subprocess.run(["soffice", "--headless", "--convert-to", "pdf", "--outdir", tmp, pfad], check=True, capture_output=True)
    pdf = os.path.join(tmp, os.path.splitext(os.path.basename(pfad))[0] + ".pdf")
    text = subprocess.run(["pdftotext", "-layout", pdf, "-"], capture_output=True, text=True, check=True).stdout
    seiten = [re.sub(r"\s+", " ", s) for s in text.split("\f")]
    norm = lambda t: re.sub(r"\s+", " ", t).strip()
    # Das Verzeichnis endet auf der ersten Seite, die den letzten Eintrag enthält. Auf dieser Seite
    # zählt eine Überschrift nur, wenn ihr Text dort zweimal steht (Verzeichnis und Überschrift).
    ende = next(i for i, s in enumerate(seiten) if norm(eintraege[-1][1]) in s)
    erg, pos = {}, ende
    for ebene, t, marke in eintraege:
        for k in range(pos, len(seiten)):
            if seiten[k].count(norm(t)) >= (2 if k == ende else 1):
                erg[marke] = k + 1; pos = k
                break
    shutil.rmtree(tmp, ignore_errors=True)
    return erg

def verzeichnis_fuellen(pfad):
    eintraege = _verzeichnis_schreiben(pfad, {})          # Durchgang 1: Platz für das Verzeichnis
    seiten = _seiten_ermitteln(pfad, eintraege)
    _verzeichnis_schreiben(pfad, seiten)                  # Durchgang 2: echte Seitenzahlen

def pandoc(md, ausgabe, ref, titel=None, einzeln=True):
    args = ["pandoc", "-f", "markdown-implicit_figures+implicit_figures", "-o", ausgabe, f"--reference-doc={ref}",
            "--resource-path", QUELLE, "--toc", "--toc-depth=2", "-M", "toc-title=Inhalt", "-M", f"subtitle={STAND}", "-M", "lang=de-DE"]
    if einzeln: args += ["--shift-heading-level-by=-1"]
    else: args += ["-M", f"title={titel}"]
    subprocess.run(args, input=md, text=True, check=True)
    tabellen(ausgabe)
    verzeichnis_fuellen(ausgabe)

alle = []
for datei, name in DATEIEN:
    md = vorbereiten(open(os.path.join(QUELLE, datei), encoding="utf-8").read(), datei)
    pandoc(md, os.path.join(ZIEL, name + ".docx"), os.path.join(HIER, "vorlage.docx"))
    alle.append(md)
    print(name)
# Gesamtausgabe: jedes Handbuch als Kapitel mit Seitenumbruch
gesamt = "\n\n".join(alle)
pandoc(gesamt, os.path.join(ZIEL, "Benutzerhandbuch_Flotte_komplett.docx"), os.path.join(HIER, "vorlage-gesamt.docx"), "Benutzerhandbuch Flotte", einzeln=False)
print("komplett")

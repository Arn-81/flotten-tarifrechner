# Erzeugt die Word-Fassung des Benutzerhandbuchs (docs/handbuch/word) aus den Markdown-Dateien.
# Voraussetzung: pandoc und python-docx. Aufruf: python3 tools/handbuch/word/word_erzeugen.py
import re, subprocess, sys, os, shutil, docx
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

def inhalt(text, ebene):
    """Statisches Inhaltsverzeichnis (Word-Felder müssten erst aktualisiert werden)."""
    zeilen = [re.sub(r"^(\d+)\.", r"\1\\.", l[ebene+1:].strip()) for l in text.splitlines() if l.startswith("#"*ebene+" ")]
    if not zeilen: return text
    verz = "::: {custom-style=\"Inhalt\"}\n**Inhalt**\n\n" + "\\\n".join(zeilen) + "\n:::\n\n"
    teile = text.split("\n", 1)
    return teile[0] + "\n\n" + verz + (teile[1] if len(teile) > 1 else "")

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

def pandoc(md, ausgabe, ref, titel=None, einzeln=True):
    args = ["pandoc", "-f", "markdown-implicit_figures+implicit_figures", "-o", ausgabe, f"--reference-doc={ref}",
            "--resource-path", QUELLE, "-M", f"subtitle={STAND}", "-M", "lang=de-DE"]
    if einzeln: args += ["--shift-heading-level-by=-1"]
    else: args += ["-M", f"title={titel}"]
    subprocess.run(args, input=md, text=True, check=True)
    tabellen(ausgabe)

alle = []
for datei, name in DATEIEN:
    md = vorbereiten(open(os.path.join(QUELLE, datei), encoding="utf-8").read(), datei)
    pandoc(inhalt(md, 2), os.path.join(ZIEL, name + ".docx"), os.path.join(HIER, "vorlage.docx"))
    alle.append(md)
    print(name)
# Gesamtausgabe: jedes Handbuch als Kapitel mit Seitenumbruch
gesamt = "\n\n".join(alle)
zeilen = [l[2:].strip() for l in gesamt.splitlines() if l.startswith("# ")]
gesamt = "::: {custom-style=\"Inhalt\"}\n**Inhalt**\n\n" + "\\\n".join(zeilen) + "\n:::\n\n" + gesamt
pandoc(gesamt, os.path.join(ZIEL, "Benutzerhandbuch_Flotte_komplett.docx"), os.path.join(HIER, "vorlage-gesamt.docx"), "Benutzerhandbuch Flotte", einzeln=False)
print("komplett")

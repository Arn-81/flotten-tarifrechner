#!/usr/bin/env python3
"""Extrahiert die Tarifdaten (Faktortabellen, Referenztabellen, Formelblaetter, Niveau-Parameter)
aus dem Excel-Rechner "Rechner Flottentarif <Jahr> ... .xlsm" in eine versionierte JSON-Datei.

Die Datei ist die einzige Quelle fuer Tarifwerte im Java-Rechenkern: Es wird nichts hartcodiert.

Aufruf:
  python3 -I extract_tarifdaten.py <rechner.xlsm> <ausgabe.json.gz> [--id FT2026-V01]

Ausgelassen werden Blaetter ohne Rechenrelevanz bzw. mit Personenbezug
(Vermerk, Anleitung, Farb-Legende, Host-Uebertrag, KAP). Vom Blatt PLZ werden nur die Spalten A..BC
(1..55) uebernommen, die der Rechner liest (get_Faktor_PLZ: Spalte = 18*Zweck + 3*RisSeg + Sparte - 20).
"""
import argparse, datetime, gzip, hashlib, json, re, sys, zipfile

import openpyxl
from openpyxl.utils import get_column_letter

AUSGESCHLOSSEN = {"Vermerk", "Anleitung", "Farb-Legende", "Host-Übertrag", "KAP"}
SPALTEN_LIMIT = {"PLZ": 55}
EXCEL_EPOCH = datetime.datetime(1899, 12, 30)


def anonymisiert(s):
    """Entfernt Bearbeiter-Kuerzel/Namen aus Pflegevermerken (keine Personendaten in Tarifdaten)."""
    return re.sub(r"(Letzte Aktualisierung:.*?\d\d\.\d\d\.\d{4})\s*/\s*\S+$", r"\1", s)


def zellwert(v):
    if isinstance(v, bool):
        return v
    if isinstance(v, (int, float)):
        return v
    if isinstance(v, datetime.datetime):
        return (v - EXCEL_EPOCH).total_seconds() / 86400.0
    if isinstance(v, datetime.date):
        return (datetime.datetime(v.year, v.month, v.day) - EXCEL_EPOCH).days
    if isinstance(v, datetime.time):
        return (v.hour * 3600 + v.minute * 60 + v.second) / 86400.0
    if v is None:
        return None
    return anonymisiert(str(v))


def vba_text(pfad):
    """VBA-Quelltext von Modul1 (fuer die Niveau-Parameter)."""
    try:
        from oletools.olevba import VBA_Parser
    except ImportError:
        sys.exit("oletools fehlt: pip install oletools")
    p = VBA_Parser(pfad)
    for (_f, _s, name, code) in p.extract_macros():
        if name.startswith("Modul1"):
            return code
    sys.exit("Modul1 nicht gefunden")


PARAMETER = {
    # Name im VBA        -> Schluessel in den Tarifdaten
    "GrundbeitragKH": "grundbeitrag.KH", "GrundbeitragKV": "grundbeitrag.KV", "GrundbeitragKT": "grundbeitrag.KT",
    "SummandKH": "summand.KH", "SummandKV": "summand.KV", "SummandKT": "summand.KT",
    "Mindest_Anh_KH": "mindestAnhaenger.KH", "Mindest_Anh_KV": "mindestAnhaenger.KV", "Mindest_Anh_KT": "mindestAnhaenger.KT",
    "Mindest_Son_KH": "mindestSonstige.KH", "Mindest_Son_KV": "mindestSonstige.KV", "Mindest_Son_KT": "mindestSonstige.KT",
    "Schutzbrief_Pkw": "schutzbriefPkw", "Schutzbrief_Lfw": "schutzbriefLfw",
    "Maximal_Nachlass": "maximalNachlass.standard", "Maximal_Nachlass_AON": "maximalNachlass.ao",
    "Maximal_Nachlass_UWKB": "maximalNachlass.underwriter", "Maximal_Nachlass_Supervisor": "maximalNachlass.supervisor",
    "Maximal_Nachlass_Fzg": "maximalNachlassFahrzeug", "MietPkwNeugr": "zuschlagMietPkwNeugruendung",
    "Steuer": "versicherungsteuer", "Version": "versionsname",
}


def parameter_aus_vba(code):
    erg = {}
    for vba_name, ziel in PARAMETER.items():
        m = re.search(r"^Const\s+" + re.escape(vba_name) + r"\s*=\s*([^'\r\n]+)", code, re.M)
        if not m:
            sys.exit(f"Konstante {vba_name} nicht im VBA gefunden")
        roh = m.group(1).strip()
        wert = roh.strip('"') if roh.startswith('"') else float(roh)
        knoten = erg
        teile = ziel.split(".")
        for t in teile[:-1]:
            knoten = knoten.setdefault(t, {})
        knoten[teile[-1]] = wert
    return erg


def auswahllisten(pfad, blatt="Gesamt-Flotte"):
    """Dropdown-Listen (Datenueberpruefung) eines Eingabeblatts: Zelle -> erlaubte Werte.
    Beruecksichtigt einfache Listen ("a,b") und Excel-2010-Erweiterungen mit Bezug auf andere Blaetter
    (z. B. Vermerk!$E$3:$E$98). Es werden nur die Listenwerte uebernommen, nicht das Bezugsblatt."""
    wb = openpyxl.load_workbook(pfad, data_only=True)
    with zipfile.ZipFile(pfad) as z:
        wbx = z.read("xl/workbook.xml").decode("utf-8")
        rels = z.read("xl/_rels/workbook.xml.rels").decode("utf-8")
        rid = re.search(r'<sheet [^>]*name="%s"[^>]*r:id="(rId\d+)"' % re.escape(blatt), wbx).group(1)
        ziel = re.search(r'<Relationship [^>]*Id="%s"[^>]*/>' % rid, rels).group(0)
        ziel = re.search(r'Target="([^"]+)"', ziel).group(1).lstrip("/")
        xml = z.read(ziel if ziel.startswith("xl/") else "xl/" + ziel).decode("utf-8")

    def werte_aus(formel):
        formel = formel.strip()
        if formel.startswith('"'):
            return formel.strip('"').split(",")
        m = re.match(r"'?([^'!]+)'?!\$?([A-Z]+)\$?(\d+):\$?([A-Z]+)\$?(\d+)", formel)
        if not m:
            return None
        ws = wb[m.group(1)]
        return [c.value for row in ws[f"{m.group(2)}{m.group(3)}:{m.group(4)}{m.group(5)}"] for c in row
                if c.value is not None]

    listen = {}
    for m in re.finditer(r'<dataValidation [^>]*type="list"[^>]*sqref="([^"]+)"[^>]*>.*?<formula1>(.*?)</formula1>',
                         xml, re.S):
        w = werte_aus(m.group(2).replace("&quot;", '"').replace("&amp;", "&"))
        for zelle in m.group(1).split():
            if w:
                listen[zelle] = w
    for m in re.finditer(r"<x14:dataValidation .*?</x14:dataValidation>", xml, re.S):
        f = re.search(r"<xm:f>(.*?)</xm:f>", m.group(0))
        r = re.search(r"<xm:sqref>(.*?)</xm:sqref>", m.group(0))
        w = werte_aus(f.group(1)) if f else None
        if w and r:
            for zelle in r.group(1).split():
                listen[zelle] = w
    return {blatt: dict(sorted(listen.items(), key=lambda kv: int(kv[0][1:])))}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("xlsm")
    ap.add_argument("ausgabe")
    ap.add_argument("--id", default="FT2026-V01")
    a = ap.parse_args()

    sha = hashlib.sha256(open(a.xlsm, "rb").read()).hexdigest()
    wb = openpyxl.load_workbook(a.xlsm, data_only=False)
    blaetter = {}
    for ws in wb.worksheets:
        if ws.title in AUSGESCHLOSSEN:
            continue
        maxc = min(ws.max_column, SPALTEN_LIMIT.get(ws.title, 10**6))
        zeilen = []
        for row in ws.iter_rows(min_row=1, max_row=ws.max_row, max_col=maxc):
            zellen = []
            for c in row:
                v = c.value
                if v is None:
                    continue
                if isinstance(v, str) and v.startswith("="):
                    zellen.append([c.column, {"f": v}])
                elif hasattr(v, "text") and not isinstance(v, str):  # ArrayFormula o. ae.
                    zellen.append([c.column, {"f": str(v.text)}])
                else:
                    zellen.append([c.column, zellwert(v)])
            if zellen:
                zeilen.append([row[0].row, zellen])
        blaetter[ws.title] = {"zeilen": zeilen}

    daten = {
        "format": 1,
        "id": a.id,
        "quelle": {"datei": a.xlsm.split("/")[-1], "sha256": sha,
                   "extrahiertAm": datetime.date.today().isoformat()},
        "parameter": parameter_aus_vba(vba_text(a.xlsm)),
        "auswahllisten": auswahllisten(a.xlsm),
        "blaetter": blaetter,
    }
    with gzip.open(a.ausgabe, "wt", encoding="utf-8") as f:
        json.dump(daten, f, ensure_ascii=False, separators=(",", ":"))
    print("ok", a.ausgabe, {k: len(v["zeilen"]) for k, v in blaetter.items()})


if __name__ == "__main__":
    main()

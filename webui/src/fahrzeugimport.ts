// Fahrzeugliste aus Excel (.xlsx) oder CSV übernehmen und eine Vorlage zum Ausfüllen anbieten.

import readXlsxFile from "read-excel-file/browser";
import { normalisiereSegment } from "./fahrzeugregeln";
import { zahlLesen } from "./format";
import type { Fahrzeug, FahrzeugSegment } from "./types";

type Spalte = keyof Fahrzeug;
type Zelle = string | number | boolean | Date | null;

/** Spalten der Vorlage; die Kopfzeile wird beim Einlesen über die Kürzel in ALIASSE erkannt. */
const VORLAGE: { name: Spalte; kopf: string; beispiel: [string, string] }[] = [
  { name: "anzahl", kopf: "Anzahl", beispiel: ["6", "2"] },
  { name: "segment", kopf: "Segment (WKZ oder Kürzel)", beispiel: ["112", "W-Lkw"] },
  { name: "sfv", kopf: "Selbstfahrervermietung (x)", beispiel: ["", ""] },
  { name: "gefahrgut", kopf: "Gefahrgut (x) / Bus 651: f oder n", beispiel: ["", "x"] },
  { name: "hersteller", kopf: "HSN", beispiel: ["7656", ""] },
  { name: "typ", kopf: "TSN bzw. Masse in t", beispiel: ["AAV", ""] },
  { name: "leistung", kopf: "kW bzw. Neuwert", beispiel: ["", "150"] },
  { name: "plaetze", kopf: "Plätze (Bus)", beispiel: ["", ""] },
  { name: "sbKH", kopf: "SB KH", beispiel: ["0", "0"] },
  { name: "sbKV", kopf: "SB KV", beispiel: ["500", ""] },
  { name: "sbKT", kopf: "SB KT", beispiel: ["150", "150"] },
  { name: "schutzbrief", kopf: "Schutzbrief (x)", beispiel: ["x", ""] },
  { name: "fahrerschutz", kopf: "Fahrerschutz (x)", beispiel: ["", ""] },
  { name: "gap", kopf: "GAP (x)", beispiel: ["", ""] },
  { name: "saisonMonate", kopf: "Saison (Monate)", beispiel: ["", ""] },
  { name: "akz", kopf: "Kennzeichen", beispiel: ["", ""] },
];

/** Erkennung der Kopfzeile (kleingeschrieben, ohne Sonderzeichen); spezifischere zuerst. */
const ALIASSE: [string, Spalte][] = [
  ["sbkh", "sbKH"], ["sbkv", "sbKV"], ["sbkt", "sbKT"], ["selbstbehaltkh", "sbKH"], ["selbstbehaltkv", "sbKV"],
  ["selbstbehaltkt", "sbKT"], ["anzahl", "anzahl"], ["fzge", "anzahl"], ["stück", "anzahl"], ["saison", "saisonMonate"],
  ["kennzeichen", "akz"], ["akz", "akz"], ["segment", "segment"], ["wkz", "segment"], ["selbstfahrer", "sfv"],
  ["sfv", "sfv"], ["gefahrgut", "gefahrgut"], ["hsn", "hersteller"], ["hersteller", "hersteller"], ["tsn", "typ"],
  ["typ", "typ"], ["masse", "typ"], ["kw", "leistung"], ["leistung", "leistung"], ["neuwert", "leistung"],
  ["plätze", "plaetze"], ["plaetze", "plaetze"], ["sitzplätze", "plaetze"], ["schutzbrief", "schutzbrief"],
  ["fahrerschutz", "fahrerschutz"], ["gap", "gap"], ["nachlass", "nachlass"], ["kh", "sbKH"], ["kv", "sbKV"], ["kt", "sbKT"],
];

/** Reihenfolge der Spalten A–Q im Blatt „Flotte“ des Excel-Rechners. */
const EXCEL_FLOTTE: Spalte[] = ["anzahl", "saisonMonate", "akz", "segment", "sfv", "gefahrgut", "hersteller", "typ",
  "leistung", "plaetze", "sbKH", "sbKV", "sbKT", "schutzbrief", "fahrerschutz", "gap", "nachlass"];

const LEER: Fahrzeug = {
  anzahl: null, saisonMonate: null, akz: null, segment: null, sfv: null, gefahrgut: null, hersteller: null,
  typ: null, leistung: null, plaetze: null, sbKH: null, sbKV: null, sbKT: null, schutzbrief: null,
  fahrerschutz: null, gap: null, nachlass: null,
};

const norm = (s: unknown) => String(s ?? "").toLowerCase().replace(/[^a-z0-9äöüß]/g, "");

function spalteZu(kopf: Zelle): Spalte | null {
  const k = norm(kopf);
  if (!k) return null;
  const exakt = ALIASSE.find(([a]) => k === a);
  if (exakt) return exakt[1];
  const anfang = ALIASSE.find(([a]) => k.startsWith(a));
  return anfang ? anfang[1] : null;
}

function wert(name: Spalte, z: Zelle, segmente: FahrzeugSegment[]): unknown {
  if (z === null || z === undefined || (typeof z === "string" && z.trim() === "")) return null;
  switch (name) {
    case "sfv": case "schutzbrief": case "fahrerschutz": case "gap":
      return z === true || ["x", "ja", "j", "1", "true", "wahr"].includes(String(z).trim().toLowerCase()) ? true : null;
    case "segment":
      return normalisiereSegment(z, segmente);
    case "akz": case "gefahrgut": case "typ":
      return String(z).trim();
    case "hersteller":
      return typeof z === "number" ? String(Math.round(z)) : String(z).trim();
    case "nachlass": {
      const n = typeof z === "number" ? z : zahlLesen(String(z).replace("%", ""));
      if (n === null) return null;
      return Math.abs(n) > 1 ? n / 100 : n;
    }
    default:
      return typeof z === "number" ? z : zahlLesen(String(z));
  }
}

export interface ImportErgebnis {
  fahrzeuge: Fahrzeug[];
  hinweise: string[];
}

/** Tabelle (Zeilen × Zellen) in Fahrzeuge umsetzen: mit Kopfzeile oder im Layout des Blatts „Flotte“. */
export function ausTabelle(zeilen: Zelle[][], segmente: FahrzeugSegment[], blattFlotte = false): ImportErgebnis {
  const hinweise: string[] = [];
  let zuordnung: (Spalte | null)[] | null = null;
  let start = 0;
  if (!blattFlotte) {
    for (let i = 0; i < Math.min(zeilen.length, 15); i++) {
      const z = zeilen[i].map(spalteZu);
      if (z.includes("segment") && z.filter(Boolean).length >= 2) {
        zuordnung = z;
        start = i + 1;
        break;
      }
    }
  }
  if (!zuordnung) {
    // Ohne erkennbare Kopfzeile: Spalten A–Q wie im Excel-Rechner, ab der ersten Zeile mit Anzahl
    zuordnung = EXCEL_FLOTTE;
    start = zeilen.findIndex((z) => typeof z[0] === "number" || /^\d+$/.test(String(z[0] ?? "").trim()));
    if (start < 0) return { fahrzeuge: [], hinweise: ["Keine Kopfzeile mit „Segment“ und keine Fahrzeugzeilen gefunden."] };
    hinweise.push("Keine Kopfzeile erkannt: Spalten wie im Excel-Blatt „Flotte“ (A bis Q) gelesen.");
  }
  const unbekannt = zuordnung === EXCEL_FLOTTE ? [] : zeilen[start - 1].filter((k, i) => k !== null && String(k).trim() && !zuordnung![i]);
  if (unbekannt.length) hinweise.push(`Nicht zugeordnete Spalten ignoriert: ${unbekannt.join(", ")}`);
  const fahrzeuge: Fahrzeug[] = [];
  let ohneSegment = 0;
  for (const z of zeilen.slice(start)) {
    const f: Record<string, unknown> = { ...LEER };
    zuordnung.forEach((sp, i) => {
      if (sp) f[sp] = wert(sp, z[i] ?? null, segmente);
    });
    const leer = Object.values(f).every((v) => v === null);
    if (leer) continue;
    if (f.segment === null) {
      ohneSegment++;
      continue;
    }
    if (f.anzahl === null) f.anzahl = 1;
    fahrzeuge.push(f as unknown as Fahrzeug);
  }
  if (ohneSegment && !blattFlotte) hinweise.push(`${ohneSegment} Zeile(n) ohne Segment übersprungen.`);
  return { fahrzeuge, hinweise };
}

function csvZeilen(text: string): Zelle[][] {
  const t = text.replace(/^﻿/, "");
  const erste = t.split(/\r?\n/, 1)[0];
  const trenner = (erste.match(/;/g)?.length ?? 0) >= (erste.match(/,/g)?.length ?? 0) ? ";" : ",";
  const zeilen: string[][] = [];
  let zeile: string[] = [], feld = "", inQ = false;
  for (let i = 0; i < t.length; i++) {
    const c = t[i];
    if (inQ) {
      if (c === '"' && t[i + 1] === '"') { feld += '"'; i++; }
      else if (c === '"') inQ = false;
      else feld += c;
    } else if (c === '"') inQ = true;
    else if (c === trenner) { zeile.push(feld); feld = ""; }
    else if (c === "\n" || c === "\r") {
      if (c === "\r" && t[i + 1] === "\n") i++;
      zeile.push(feld); zeilen.push(zeile); zeile = []; feld = "";
    } else feld += c;
  }
  if (feld || zeile.length) { zeile.push(feld); zeilen.push(zeile); }
  return zeilen.map((z) => z.map((x) => (x.trim() === "" ? null : x.trim())));
}

/** Datei lesen: .xlsx/.xlsm (Blatt „Flotte“ bevorzugt, sonst das erste) oder .csv. */
export async function leseDatei(datei: File, segmente: FahrzeugSegment[]): Promise<ImportErgebnis> {
  if (/\.csv$|\.txt$/i.test(datei.name)) return ausTabelle(csvZeilen(await datei.text()), segmente);
  const blaetter = await readXlsxFile(datei);
  const flotte = blaetter.find((b) => b.sheet.trim().toLowerCase() === "flotte");
  const blatt = flotte ?? blaetter[0];
  if (!blatt) return { fahrzeuge: [], hinweise: ["Die Datei enthält kein Tabellenblatt."] };
  const e = ausTabelle(blatt.data as Zelle[][], segmente, !!flotte);
  if (flotte) e.hinweise.unshift("Blatt „Flotte“ des Excel-Rechners übernommen.");
  return e;
}

/** Vorlage als CSV (Excel öffnet sie direkt) mit zwei Beispielzeilen. */
export function vorlageHerunterladen() {
  const zeilen = [VORLAGE.map((v) => v.kopf), VORLAGE.map((v) => v.beispiel[0]), VORLAGE.map((v) => v.beispiel[1])];
  const text = "﻿" + zeilen.map((z) => z.map((x) => (/[;"\n]/.test(x) ? `"${x.replace(/"/g, '""')}"` : x)).join(";")).join("\r\n");
  const a = document.createElement("a");
  a.href = URL.createObjectURL(new Blob([text], { type: "text/csv;charset=utf-8" }));
  a.download = "Fahrzeugliste-Vorlage.csv";
  a.click();
}

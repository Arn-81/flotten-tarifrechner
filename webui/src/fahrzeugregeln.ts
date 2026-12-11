// Eingabehilfen für die Fahrzeugliste: welche Spalte für welches Segment gilt, erlaubte Werte, Klartexte.
// Die Regeln spiegeln die Prüfungen des Rechners (Modul1, Ergänzen_Prüfen) nur zur Führung der Eingabe;
// verbindlich bleibt die Prüfung beim Rechnen.

import type { Fahrzeug, FahrzeugSegment } from "./types";

export type Gruppe = "PKW" | "TAXI" | "LFW" | "LKW" | "ZUG" | "SCHLEPPER" | "ANHAENGER" | "BUS" | "SONDER";

export const GRUPPEN_TEXT: Record<Gruppe, string> = {
  PKW: "Pkw",
  TAXI: "Miet-Pkw und Taxi",
  LFW: "Lieferwagen",
  LKW: "Lkw",
  ZUG: "Zugmaschinen",
  SCHLEPPER: "Schlepper",
  ANHAENGER: "Anhänger und Aufbauten",
  BUS: "Omnibusse",
  SONDER: "Sonderfahrzeuge (WKZ 7xx)",
};

/** Selbstbehalte, die der Rechner annimmt. */
export const SB_KH = [0, 150, 200, 300, 400, 500, 750, 1000, 1500, 2500];
export const SB_KASKO = [...SB_KH, 5000, 10000];

/** WKZ als Zahl (720-1 → 721), sonst null. */
export function wkzZahl(segment: string | null | undefined, segmente: FahrzeugSegment[]): number | null {
  const s = normalisiereSegment(segment, segmente);
  if (!s) return null;
  const m = s.match(/^(\d{3})(?:-(\d))?$/);
  if (!m) return null;
  return m[2] ? Number(m[1]) + Number(m[2]) : Number(m[1]);
}

export function gruppeVon(wkz: number | null): Gruppe | null {
  if (wkz === null) return null;
  if (wkz === 112) return "PKW";
  if (wkz === 140 || wkz === 150) return "TAXI";
  if (wkz === 251 || wkz === 261) return "LFW";
  if (wkz >= 351 && wkz <= 382) return "LKW";
  if (wkz === 401 || wkz === 411) return "ZUG";
  if (wkz === 451) return "SCHLEPPER";
  if (wkz >= 532 && wkz <= 591) return "ANHAENGER";
  if (wkz >= 621 && wkz <= 661) return "BUS";
  if (wkz >= 701 && wkz <= 723) return "SONDER";
  return null;
}

/**
 * Segment-Eingabe (WKZ, Kürzel oder Klartext, beliebige Schreibweise) auf den WKZ-Code des Segment-Blatts
 * abbilden; Unbekanntes bleibt unverändert, damit der Rechner es markiert.
 */
export function normalisiereSegment(eingabe: unknown, segmente: FahrzeugSegment[]): string | null {
  if (eingabe === null || eingabe === undefined) return null;
  const t = String(eingabe).trim();
  if (!t) return null;
  const k = t.toUpperCase().replace(/\s+/g, "");
  const s =
    segmente.find((x) => x.wkz.toUpperCase() === k || x.kuerzel.toUpperCase() === k) ??
    segmente.find((x) => x.bezeichnung.toUpperCase().replace(/\s+/g, "") === k) ??
    segmente.find((x) => `WKZ${x.wkz}` === k);
  return s ? s.wkz : t;
}

export interface Spaltenregeln {
  saison: boolean;
  akz: boolean;
  sfv: boolean;
  gefahrgut: { wert: string; text: string }[] | null;
  gefahrgutPflicht: boolean;
  hsnTsn: boolean;
  masse: boolean;
  leistung: "kW" | "Neuwert" | null;
  leistungPflicht: boolean;
  plaetze: boolean;
  sbKH: boolean;
  schutzbrief: boolean;
  fahrerschutz: boolean;
  gap: "inklusive" | "waehlbar" | null;
  nachlass: boolean;
}

/** Welche Eingaben für diese Zeile sinnvoll sind (ohne Segment: alles offen). */
export function regeln(f: Fahrzeug, wkz: number | null, grossflotte: boolean): Spaltenregeln {
  const g = gruppeVon(wkz);
  const sfv = f.sfv === true;
  const mittel = !grossflotte;
  const kv = f.sbKV !== null && f.sbKV !== undefined;
  if (!g) {
    return {
      saison: mittel, akz: (f.anzahl ?? 1) === 1, sfv: true, gefahrgut: null, gefahrgutPflicht: false,
      hsnTsn: false, masse: false, leistung: null, leistungPflicht: false, plaetze: false, sbKH: true,
      schutzbrief: false, fahrerschutz: false, gap: null, nachlass: false,
    };
  }
  let gefahrgut: Spaltenregeln["gefahrgut"] = null;
  if (wkz === 651) gefahrgut = [{ wert: "f", text: "Fernverkehr" }, { wert: "n", text: "Nahverkehr" }];
  else if (!(g === "PKW" || g === "TAXI" || g === "BUS" || wkz === 571)) gefahrgut = [{ wert: "x", text: "Gefahrgut" }];
  let leistung: Spaltenregeln["leistung"] = null;
  if (mittel) {
    if (g === "PKW" || g === "TAXI" || g === "LFW" || g === "LKW" || g === "ZUG" || g === "SCHLEPPER") leistung = "kW";
    else if (g === "BUS") leistung = "Neuwert";
  }
  return {
    saison: mittel,
    akz: (f.anzahl ?? 1) === 1,
    sfv: g !== "TAXI",
    gefahrgut,
    gefahrgutPflicht: wkz === 651,
    hsnTsn: mittel && (g === "PKW" || g === "TAXI"),
    masse: mittel && (wkz === 532 || wkz === 581 || wkz === 591),
    leistung,
    leistungPflicht: mittel && g !== "PKW" && g !== "TAXI" && leistung !== null,
    plaetze: mittel && g === "BUS",
    sbKH: wkz !== 571,
    schutzbrief: (wkz === 112 || wkz === 251) && !sfv,
    fahrerschutz: (g === "PKW" || wkz === 251) && !sfv,
    gap: g === "PKW" && !sfv && kv ? "inklusive" : kv && g !== "PKW" && g !== "SONDER" ? "waehlbar" : null,
    nachlass: g === "PKW",
  };
}

/** Werte entfernen, die für das (neue) Segment nicht gelten, damit der Rechner keinen Widerspruch meldet. */
export function bereinigen(f: Fahrzeug, wkz: number | null, grossflotte: boolean): Fahrzeug {
  const r = regeln(f, wkz, grossflotte);
  if (!gruppeVon(wkz)) return f;
  const n: Fahrzeug = { ...f };
  if (!r.saison) n.saisonMonate = null;
  if (!r.akz) n.akz = null;
  if (!r.sfv) n.sfv = null;
  if (!r.gefahrgut || !r.gefahrgut.some((o) => o.wert === String(n.gefahrgut ?? "").toLowerCase())) n.gefahrgut = null;
  if (!r.hsnTsn) n.hersteller = null;
  if (!r.hsnTsn && !r.masse) n.typ = null;
  if (!r.leistung) n.leistung = null;
  if (!r.plaetze) n.plaetze = null;
  if (!r.sbKH) n.sbKH = null;
  if (!r.schutzbrief) n.schutzbrief = null;
  if (!r.fahrerschutz) n.fahrerschutz = null;
  if (r.gap !== "waehlbar") n.gap = null;
  if (!r.nachlass) n.nachlass = null;
  return n;
}

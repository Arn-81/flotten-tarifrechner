// Führung der Eingabe „Gesamt-Flotte“: welcher Schritt, welche Felder gerade relevant sind.
// Nur Anzeige; verbindlich prüft weiterhin der Rechner (markierte Felder werden immer gezeigt).

import type { Farbe } from "./types";

export type Schritt = "kunde" | "schaden" | "fahrzeuge" | "ergebnis";

/** Felder, die in der Gesamtanwendung aus der Anfrage kommen (Kopfdaten und Teil 5 „Angebotsdatenbank“). */
export const ANFRAGE_FELDER = new Set(["flottenname", "rahmenpolice", "benutzerId", "vermittlerNr"]);

export function schrittVonGruppe(gruppe: string): Schritt {
  return gruppe.trim().startsWith("2") ? "schaden" : "kunde";
}

export function wichtig(f: Farbe | undefined): boolean {
  return f === "ERGAENZEN" || f === "WIDERSPRUCH" || f === "RAHMENPOLICE_ABWEICHUNG";
}

/** „c.1) Schadenaufwand KH“ → „Schadenaufwand KH“. */
export function bezeichnungOhneNummer(b: string): string {
  return b.replace(/^[a-z](\.\d+)*\.?\)\s*/, "");
}

const SCHADEN_DETAIL = ["juengstesJahr", "aufwandKH", "aufwandKasko", "aufwandGesamt", "anzahlKH", "anzahlKasko",
  "anzahlGesamt", "grossschadenAufwandKH", "grossschadenAufwandKasko", "grossschadenAnzahlKH", "grossschadenAnzahlKasko"];
const AGENTUR = ["agenturName", "agenturStrasse", "agenturOrt", "agenturTelefon", "agenturEmail"];

export interface Kontext {
  eingebettet: boolean;
  summeAufwand: boolean;
  summeAnzahl: boolean;
}

export function sichtbar(name: string, wert: (n: string) => unknown, k: Kontext, farbe?: Farbe): boolean {
  if (name === "benutzerId") return false; // wird beim Rechnen automatisch gesetzt
  if (k.eingebettet) {
    if (ANFRAGE_FELDER.has(name)) return false;
    // Teil 5 kommt aus der Anfrage und dem Vermittler: nur zeigen, was dort fehlt oder der Rechner bemängelt
    if (["angebotsdatum", "versicherungsbeginn", "vorversicherer", "vdRd", "maklerbetreuer", "servicebereich", "status",
      "bemerkungOeffentlich", "bemerkungIntern", "zustaendigUserId", "weiterleitungKU", "eingangsdatum"].includes(name)) {
      return wichtig(farbe) || (["vorversicherer", "versicherungsbeginn", "vdRd", "servicebereich", "zustaendigUserId", "eingangsdatum"].includes(name) && !wert(name));
    }
  }
  if (wichtig(farbe)) return true;
  const zahl = (n: string) => Number(wert(n) ?? 0) || 0;
  if (SCHADEN_DETAIL.includes(name) && wert("dauerJahre") !== null && zahl("dauerJahre") === 0) return false;
  if (name === "aufwandKH" || name === "aufwandKasko") return !k.summeAufwand;
  if (name === "aufwandGesamt") return k.summeAufwand;
  if (name === "anzahlKH" || name === "anzahlKasko") return !k.summeAnzahl;
  if (name === "anzahlGesamt") return k.summeAnzahl;
  if (name === "wachstumsrate" || name === "durchschnittAnzahlFzg") return wert("bestandsstrukturKonstant") === "ja";
  if (name === "monateLuecke") return wert("bestandsstrukturKonstant") === "ja" && zahl("wachstumsrate") !== 0;
  if (name.startsWith("durchschnittSb")) return wert("selbstbehalteKonstant") === "nein";
  if (/^sbK[HVT]\d$/.test(name) || name.startsWith("sbKombi")) return wert("sbDarstellung") === "manuell";
  if (AGENTUR.includes(name)) return wert("agenturdatenEingeben") === "ja";
  return true;
}

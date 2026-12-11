// Spiegel der Java-Schnittstelle (de.flotte.tarif.kern.api, de.flotte.tarif.service)

export type Feldtyp = "TEXT" | "ZAHL" | "PROZENT" | "DATUM" | "AUSWAHL";

export interface Feld {
  name: string;
  zelle: string;
  typ: Feldtyp;
  gruppe: string;
  bezeichnung: string;
  hinweis: string | null;
  optionen: string[];
  vorgabe: unknown;
}

export interface FahrzeugSpalte {
  name: keyof Fahrzeug;
  spalte: string;
  bezeichnung: string;
  typ: Feldtyp;
}

export interface Katalog {
  tarifversion: string;
  felder: Feld[];
  fahrzeugSpalten: FahrzeugSpalte[];
  risikosegmente: { name: string; bezeichnung: string }[];
  fahrzeugSegmente: FahrzeugSegment[];
}

/** Segment aus dem Blatt „Segmente“ (Kürzel, WKZ, Klartext). */
export interface FahrzeugSegment {
  kuerzel: string;
  wkz: string;
  bezeichnung: string;
}

/** Zeile des Typklassenverzeichnisses Pkw. */
export interface Typklasse {
  hsn: string;
  tsn: string;
  kw: number | null;
  hubraum: number | null;
  klasseKH: number | null;
  klasseKV: number | null;
  klasseKT: number | null;
}

export interface Rolle {
  bezeichnung: string;
  underwriter: boolean;
  underwriterEng: boolean;
  erweiterteVersion: boolean;
  supervisor: boolean;
  aoBerechtigt: boolean;
}

export interface Fahrzeug {
  anzahl: number | null;
  saisonMonate: number | null;
  akz: string | null;
  segment: string | null;
  sfv: boolean | null;
  gefahrgut: string | null;
  hersteller: string | null;
  typ: string | null;
  leistung: number | null;
  plaetze: number | null;
  sbKH: number | null;
  sbKV: number | null;
  sbKT: number | null;
  schutzbrief: boolean | null;
  fahrerschutz: boolean | null;
  gap: boolean | null;
  nachlass: number | null;
}

export interface Vertraege {
  kh: number | null;
  kv: number | null;
  kt: number | null;
}

export interface Bestandsstruktur {
  segmente: Vertraege[];
}

export interface Migrationsnachlass {
  segment: string;
  kh: number | null;
  kasko: number | null;
}

export type GesamtFlotte = Record<string, string | number | null>;

export interface Flottenanfrage {
  gesamtFlotte: GesamtFlotte;
  fahrzeuge: Fahrzeug[];
  bestandsstruktur: Bestandsstruktur | null;
  bestandsstrukturJeJahr: Bestandsstruktur[];
  migrationsnachlaesse: Migrationsnachlass[];
}

export interface Bestaetigungen {
  rahmenpoliceAbweichungUebernehmen: boolean;
  plausibilitaetsHinweiseBestaetigen: boolean;
  volumenKontrolleBestaetigt: boolean;
}

export type Farbe =
  | "NORMAL"
  | "ERGAENZEN"
  | "WIDERSPRUCH"
  | "GGF_EINGEBEN"
  | "KEINE_EINGABE"
  | "RAHMENPOLICE_ABWEICHUNG";

export interface Befund {
  bereich: string;
  feld: string;
  zeile: number;
  spalte: number;
  farbe: Farbe;
}

export interface Meldung {
  art: "INFO" | "FEHLER" | "FRAGE";
  text: string;
  antwortJa: boolean | null;
}

export interface Fahrzeugergebnis {
  zeile: number;
  eingabe: unknown[];
  beitragKH: number | null;
  beitragKasko: number | null;
  schutzbrief: number | null;
  gesamt: number | null;
  saison: number | null;
}

export interface Summen {
  kh: number;
  kasko: number;
  schutzbrief: number;
  gesamt: number;
  saison: number;
  bruttoKh: number;
  bruttoKasko: number;
  bruttoSchutzbrief: number;
  bruttoGesamt: number;
  bruttoSaison: number;
}

export interface Ergebnis {
  status: string;
  tarifdatenId: string;
  befunde: Befund[];
  meldungen: Meldung[];
  fahrzeuge: Fahrzeugergebnis[];
  summen: Summen | null;
  credibility: number[] | null;
  istNachlass: number | null;
  angebote: unknown[][] | null;
  spezifikationen: Record<string, unknown> | null;
  stempel: string | null;
  rahmenpoliceKonform: boolean | null;
  nettoisiert: { hmnl: number; zeilen: number[][]; netto: number[]; brutto: number[] } | null;
  angeboteKopf: unknown[] | null;
  volumenKontrolle: { segment: string; kh: number | null; kv: number | null; kt: number | null }[];
}

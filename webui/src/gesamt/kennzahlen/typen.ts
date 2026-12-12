// Antworten der Dashboard-Schnittstelle (/api/dashboard/...)

export type Auswahl = Record<string, string>;

export interface Sicht {
  art: "ZENTRALE" | "ORGANISATION" | "AGENTUR";
  organisationseinheit: string | null;
  vermittlerId: number | null;
  bezeichnung: string;
  vorschau: boolean;
  betraege: boolean;
  quoten: boolean;
  sanierung: boolean;
  detailLinks: boolean;
}

export interface SichtInfo {
  sicht: Sicht;
  anbahnung: { organisationen: string[]; jahre: string[] };
  sanierung: { aktionen: string[]; jahre: string[]; organisationen: string[] } | null;
  ansichtAls: { wert: string; text: string }[];
  standardJahrAnbahnung: number;
  standardJahrSanierung: number;
}

export interface Kachel {
  schluessel: string;
  titel: string;
  wert: number | null;
  einheit: "anzahl" | "prozent" | "euro" | "tage";
  betrag: number | null;
  unterzeile: string | null;
  auswahl: Auswahl | null;
}

export interface Zelle { anzahl: number; summe: number | null; auswahl: Auswahl }
export interface Spalte { segment: string; segmentText: string; beginn: string | null; beginnText: string }
export interface MatrixZeile { titel: string; summe: boolean; davon: boolean; zellen: Zelle[] }

export interface GvZeile {
  merkmal: string;
  entschieden: number;
  gewonnen: number;
  verloren: number;
  keineRueckmeldung: number;
  trefferquote: number | null;
  volumenGewonnen: number | null;
  volumenVerloren: number | null;
  auswahlGewonnen: Auswahl;
  auswahlVerloren: Auswahl;
}

export interface AnfrageVorgang {
  id: number;
  rahmenpolice: string | null;
  flottenname: string | null;
  vermittler: string | null;
  organisation: string;
  vertriebsweg: string;
  status: string;
  statusName: string;
  amZug: string;
  eingang: string | null;
  beginn: string | null;
  angebotspreis: number | null;
  segment: string;
  beginnklasse: string;
  branche: string | null;
  fahrzeuge: number | null;
  grund: string | null;
  wartetTage: number | null;
  tageBisBeginn: number | null;
  naechsterSchritt: string | null;
  abgegebenAm: string | null;
  ergebnisAm: string | null;
  faelligkeit: string;
}

export interface AnbahnungBericht {
  filter: { jahr: number };
  kacheln: Kachel[];
  matrix: { spalten: Spalte[]; zeilen: MatrixZeile[]; ohneZuordnung: Zelle };
  faellig: AnfrageVorgang[];
  gewinnVerlust: { schluessel: string; titel: string; zeilen: GvZeile[] }[];
  gruende: { grund: string; seite: string; anzahl: number; volumen: number | null; auswahl: Auswahl }[];
  verlauf: { monat: string; eingegangen: number; abgegeben: number; angenommen: number; verloren: number }[];
  anzahlImZeitraum: number;
}

export interface MassnahmeVorgang {
  id: number;
  rahmenpolice: string;
  kunde: string;
  vermittler: string | null;
  organisation: string;
  vertriebsweg: string;
  aktion: string;
  status: string;
  statusName: string;
  frist: string | null;
  tageBisFrist: number | null;
  antwort: string | null;
  kuendigung: boolean;
  kuendigungsart: string | null;
  jbb: number | null;
  gesamtergebnis: number | null;
  erwartung: number | null;
  budget: number | null;
  sachbearbeiter: string | null;
  umsetzungZum: string | null;
}

export interface Anteil { schluessel: string; text: string; anzahl: number; auswahl: Auswahl }

export interface SanierungBericht {
  kacheln: Kachel[];
  statusReihenfolge: string[];
  zeitreihe: { datum: string; jeStatus: Record<string, number> }[];
  offen: MassnahmeVorgang[];
  jeAktion: {
    aktion: string; aktionName: string; anzahl: number; offen: number; beimVermittler: number; entschieden: number;
    kuendigungen: number; jbb: number | null; mehrbeitrag: number | null; gesamtergebnis: number | null; auswahl: Auswahl;
  }[];
  budget: {
    vertriebsweg: string; einheit: string; art: string; rahmen: number; verbrauch: number; rest: number;
    quote: number | null; massnahmen: number; auswahl: Auswahl;
  }[];
  abweichungen: {
    id: number; rahmenpolice: string; kunde: string; sachbearbeiter: string | null; erwartung: number | null;
    gesamtergebnis: number | null; abweichung: number; richtung: string; gruende: string[];
  }[];
  abweichungsgruende: { grund: string; anzahl: number; betrag: number; auswahl: Auswahl }[];
  rueckmeldungen: { angeschrieben: number; mitAntwort: number; quote: number | null; ueberfaellig: number; jeAntwort: Anteil[]; jeWeg: Anteil[] };
  kuendigungen: Anteil[];
  bot: { jeStatus: Anteil[]; wartend: number; fehler: number; letzteRueckmeldung: string | null } | null;
}

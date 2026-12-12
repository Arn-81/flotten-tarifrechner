import type { Ergebnis, Flottenanfrage } from "../types";

export interface Sitzung {
  gesamtanwendung: boolean;
  angemeldet: boolean;
  kennung: string | null;
  name: string | null;
  rollen: string[];
  tarifrolle: string | null;
  tarifrolleBezeichnung: string | null;
  mailVersandmodus: string;
  version?: Version | null;
}

/** Welche Fassung der Anwendung läuft (aus dem Build). */
export interface Version {
  version: string | null;
  buildZeit: string | null;
  commit: string | null;
  branch: string | null;
  commitZeit: string | null;
  geaendert: boolean;
  tarifversionen: string[];
}

export type Phase = "EINGANG" | "KLAEREN" | "ABGEGEBEN" | "ERGEBNIS";
export type AmZug = "WIR" | "WARTEN" | "GEWONNEN" | "VERLOREN" | "NEUTRAL";

export interface StatusInfo {
  name: string;
  code: number;
  bezeichnung: string;
  abschliessend: boolean;
  phase: Phase;
  amZug: AmZug;
}

/** Möglicher Statuswechsel; fehlt = Angaben, die dafür noch fehlen. */
export interface StatusWahl {
  status: StatusInfo;
  fehlt: string[];
}

export type Vertriebsweg = "MAKLER" | "AUSSENDIENST" | "SONSTIGE";

export interface Vermittler {
  id: number | null;
  vermittlerNr: string;
  name: string;
  vertriebsweg: Vertriebsweg;
  organisationseinheit: string | null;
  servicebereich: string | null;
  inkassoart: string | null;
  maklersammelnummer: string | null;
  betreuer: string | null;
  anrede: string | null;
  email: string | null;
  emailCc: string | null;
  gueltigVon: string | null;
  gueltigBis: string | null;
  aktiv: boolean;
  version: number | null;
}

export interface Rahmenvertrag {
  id: number | null;
  rahmenpolice: string;
  kundeName: string;
  kundenNr: string | null;
  vermittlerId: number | null;
  vermittlerNr: string | null;
  branche: string | null;
  status: string | null;
  beginn: string | null;
  storno: string | null;
  hauptfaelligkeit: string | null;
  ibapKlausel: boolean;
  tarifart: string | null;
  anzahlRisiken: number | null;
  version: number | null;
}

export interface Wert {
  id: number;
  typ: string;
  wert: string;
  sortierung: number;
  aktiv: boolean;
}

export interface BenutzerSicht {
  id: number | null;
  kennung: string;
  name: string;
  email: string | null;
  telefon: string | null;
  tarifrolle: string;
  organisationseinheit: string | null;
  aktiv: boolean;
  rollen: string[];
  version: number | null;
  passwort?: string | null;
  vermittlerId: number | null;
}

export interface AnfrageZeile {
  id: number;
  rahmenpolice: string;
  flottenname: string;
  vermittlerNr: string | null;
  vermittlerName: string | null;
  status: StatusInfo;
  eingangsdatum: string;
  versicherungsbeginn: string | null;
  anzahlFlottenrisiken: number | null;
  angebotspreis: number | null;
  zustaendig: string | null;
  geaendertAm: string;
  statusSeit: string | null;
  zustaendigName: string | null;
}

export type Bereich = "ARBEIT" | "WARTEN" | "ABGESCHLOSSEN" | "ALLE";

/** Seite der gegliederten Anfragenliste (GET /api/anfragen/uebersicht). */
export interface AnfrageUebersicht {
  zeilen: AnfrageZeile[];
  gesamt: number;
  seite: number;
  groesse: number;
  bereiche: Record<Bereich, number>;
  unter: Record<string, number>;
  jahre: { jahr: number; anzahl: number }[];
  nachfassenTage: number;
  altbestandTage: number;
}

export interface AngebotZeile {
  id: number;
  nummer: number;
  bezeichnung: string;
  hauptangebot: boolean;
  status: "ENTWURF" | "VERSENDET" | "VERWORFEN";
  tarifversion: string;
  tarifrolle: string;
  beitragNetto: number | null;
  beitragBrutto: number | null;
  nachlass: number | null;
  zuschlag: number | null;
  agenturRabatt: number | null;
  anzahlFahrzeuge: number | null;
  stichtag: string;
  berechnetAm: string;
  berechnetVon: string;
  version: number;
}

export interface DokumentZeile {
  id: number;
  art: string;
  dateiname: string;
  groesse: number;
  angebote: string;
  erzeugtAm: string;
  erzeugtVon: string;
}

export interface NachrichtZeile {
  id: number;
  vorlage: string;
  an: string;
  anFachlich: string;
  cc: string | null;
  betreff: string;
  anlagen: string;
  versandmodus: string;
  status: string;
  fehler: string | null;
  ablage: string | null;
  versandtAm: string;
  versandtVon: string;
}

export interface AnfrageDaten {
  rahmenpolice: string | null;
  flottenname: string | null;
  vermittlerId: number | null;
  branche: string | null;
  brancheInfo: string | null;
  vorversicherer: string | null;
  anzahlFlottenrisiken: number | null;
  versicherungsbeginn: string | null;
  eingangsdatum: string | null;
  zustaendigId: number | null;
  nachlass: number | null;
  zuschlag: number | null;
  closingNachlass: number | null;
  angebotspreis: number | null;
  weiterleitungKuAm: string | null;
  bemerkungOeffentlich: string | null;
  bemerkungIntern: string | null;
  version?: number | null;
}

export interface AnfrageDetail extends AnfrageDaten {
  id: number;
  vermittler: Vermittler | null;
  rahmenvertragId: number | null;
  quelle: string;
  status: StatusInfo;
  statusSeit: string | null;
  folgestatus: StatusWahl[];
  zustaendig: string | null;
  version: number;
  angelegtAm: string;
  angelegtVon: string;
  geaendertAm: string;
  geaendertVon: string;
  hinweise: string[];
  historie: { status: StatusInfo; zeitpunkt: string; benutzer: string; bemerkung: string | null }[];
  angebote: AngebotZeile[];
  dokumente: DokumentZeile[];
  nachrichten: NachrichtZeile[];
  ergebnisGrund: string | null;
  ergebnisGrundBezeichnung: string | null;
}

/** Grund für eine Absage (Gewinn-/Verlustanalyse). */
export interface Ergebnisgrund {
  name: string;
  bezeichnung: string;
  status: string[];
}

export interface RechenAntwort {
  gespeichert: boolean;
  angebot: AngebotZeile | null;
  ergebnis: Ergebnis;
}

export interface AngebotDetail {
  angebot: AngebotZeile;
  eingabe: Flottenanfrage;
  ergebnis: Ergebnis;
}

export interface MailEntwurf {
  vorlage: string;
  versandmodus: string;
  absender: string;
  an: string[];
  cc: string[];
  bcc: string[];
  tatsaechlichAn: string[];
  betreff: string;
  html: string;
  anlagen: { dateiname: string; herkunft: string; vorhanden: boolean }[];
  warnungen: string[];
  fehlendeAngaben: string[];
}

export interface VersandErgebnis {
  versendet: boolean;
  nachrichtId: number;
  status: string;
  fehler: string | null;
  ablage: string | null;
}

export interface AuditZeile {
  id: number;
  aktion: string;
  feld: string | null;
  alt: string | null;
  neu: string | null;
  quelle: string;
  benutzer: string;
  zeitpunkt: string;
}

/** Eine Seite einer serverseitig geblätterten Liste. */
export interface Seite<T> {
  eintraege: T[];
  gesamt: number;
  seite: number;
  groesse: number;
}

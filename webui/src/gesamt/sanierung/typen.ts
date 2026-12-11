// Datentypen des Moduls Sanierung und Beitragsanpassung (wie die Records im SanierungController).

export interface Auswahl { wert: string; text: string }

export interface Schritt { schluessel: string; titel: string; text: string; anzahl: number; ziel: string; faellig: boolean }

export interface Uebersicht {
  jahr: number;
  jahre: number[];
  mailmodus: string;
  gesamt: number;
  jeStatus: Record<string, number>;
  jeAktion: Record<string, number>;
  schritte: Schritt[];
}

export interface Zeile {
  id: number;
  rahmenpolice: string;
  kunde: string;
  vermittler: string | null;
  aktion: string;
  status: string;
  phase: string;
  umsetzungZum: string | null;
  rueckmeldung: string | null;
  frist: string | null;
  gesamtergebnis: number | null;
  kuendigung: boolean;
  sachbearbeiter: string | null;
}

export interface GrundSicht { id: number; text: string; standard: boolean; kuendigung: boolean }

export interface BereichSicht {
  bereich: string;
  titel: string;
  aktiv: boolean;
  jaGrundId: number | null;
  neinGrundId: number | null;
  bemerkung: string | null;
  neinBemerkung: string | null;
  ja: GrundSicht[];
  nein: GrundSicht[];
}

export interface VarianteDaten {
  nummer: number | null;
  zuschlag: number | null;
  khSb: number | null;
  vkSb: number | null;
  tkSb: number | null;
  ersparnisKhSb: number | null;
  ersparnisKaskoSb: number | null;
  schadenrueckkauf: number | null;
  gewinnbeteiligung: boolean | null;
  mehrbeitrag?: number | null;
  ergebnis?: number | null;
}

export interface Werte {
  umsetzungZum: string | null;
  sammelabrechnung: boolean | null;
  versandUeberVermittler: boolean | null;
  signatur: string | null;
  sachbearbeiterId: number | null;
  sanZuschlag: number | null;
  sanKhSb: number | null;
  sanVkSb: number | null;
  sanTkSb: number | null;
  sanErsparnisKhSb: number | null;
  sanErsparnisKaskoSb: number | null;
  sanSchadenrueckkauf: number | null;
  sanGewinnbeteiligung: boolean | null;
  ibapuZuschlag: number | null;
  rentaJbbEinjahr: number | null;
  rentaVbEinjahr: number | null;
  rentaVbMehrjahre: number | null;
  rentaSqEinjahr: number | null;
  rentaSqMehrjahre: number | null;
  rentaSqMehrjahreJahre: string | null;
  rentaAufwandEinjahr: number | null;
  rentaAufwandMehrjahre: number | null;
  rentaErgebnisStorno: number | null;
  rueckmeldeDatum: string | null;
  jaGrund: Record<string, number | null>;
  neinGrund: Record<string, number | null>;
  bemerkung: Record<string, string | null>;
  neinBemerkung: Record<string, string | null>;
  varianten: VarianteDaten[];
  version: number;
}

export interface Eintrag { zeitpunkt: string; benutzer: string; text: string }
export interface MailSicht { nachrichtId: number | null; art: string; versandtAm: string; frist: string | null; betreff: string | null; ablage: string | null }
export interface AuftragSicht {
  id: number;
  guid: string;
  bot: string;
  status: string;
  exportZeit: string;
  rueckmeldungZeit: string | null;
  hostRueckmeldung: string | null;
  fehler: string | null;
  datei: string | null;
}

export interface Detail {
  kopf: Zeile;
  aktionCode: string;
  jahr: number;
  statusCode: string;
  bearbeitbar: boolean;
  folge: string;
  zustimmungNoetig: boolean;
  werte: Werte;
  bereiche: BereichSicht[];
  sanMehrbeitrag: number | null;
  sanErgebnis: number | null;
  ibapuMehrbeitrag: number | null;
  gesamtergebnis: number | null;
  erforderlicherZuschlag: number | null;
  rueckmeldungCode: string | null;
  rueckmeldungVariante: number | null;
  rueckmeldungText: string | null;
  rueckmeldungAm: string | null;
  rueckmeldungQuelle: string | null;
  rueckmeldungUebernommen: boolean;
  rueckmeldeLink: string | null;
  fehltFuerErledigt: string[];
  historie: Eintrag[];
  bemerkungen: Eintrag[];
  mails: MailSicht[];
  hostauftraege: AuftragSicht[];
  hauptaktion: "UEBERNEHMEN" | "AKTIONSMAIL" | "WARTEN" | "ERLEDIGEN" | "HOST" | "KEINE";
  sachbearbeiter: Auswahl[];
  vermittlerMail: string | null;
  hauptfaelligkeit: string | null;
}

export type ZeilenStatus = "NEU" | "UMSTELLEN" | "AKTUALISIEREN" | "UNVERAENDERT" | "KONFLIKT" | "FEHLER";

export interface ImportZeile {
  blatt: string;
  zeile: number;
  rahmenpolice: string;
  kunde: string;
  status: ZeilenStatus;
  aktion: string;
  aenderungen: string[];
  meldungen: string[];
}

export interface ImportErgebnis {
  uebernommen: boolean;
  datei: string;
  jahr: number;
  modus: string;
  anzahl: Partial<Record<ZeilenStatus, number>>;
  zeilen: ImportZeile[];
  hinweise: string[];
  unbekannteSpalten: string[];
}

export type MailArt = "ERSTINFORMATION" | "AKTIONSMAIL" | "ERINNERUNG";

export interface MailKandidat { id: number; rahmenpolice: string; kunde: string; vermittler: string | null; aktion: string; status: string; hindernis: string }

export interface Entwurf {
  art: MailArt;
  modus: string;
  absender: string;
  an: string[];
  cc: string[];
  betreff: string;
  html: string;
  anlagen: { dateiname: string; herkunft: string; vorhanden: boolean }[];
  warnungen: string[];
  massnahmen: number[];
  frist: string | null;
  empfaenger: string;
}

export interface Versandergebnis { empfaenger: string; betreff: string; massnahmen: number[]; ok: boolean; meldung: string; ablage: string | null }

export interface FristZeile { massnahme: Zeile; lage: string; lageCode: string; frist: string | null; folge: string; hinweis: string | null }
export interface Ausfuehrung { massnahmeId: number; rahmenpolice: string; ok: boolean; meldung: string }

export interface KandidatSicht { massnahme: Zeile; bereit: boolean; grund: string; kuendigung: boolean; keineUmsetzung: boolean }
export interface HostSicht { standardBot: string; kandidaten: KandidatSicht[]; auftraege: AuftragSicht[] }
export interface Rueckmeldeergebnis { quelle: string; ok: boolean; meldung: string; massnahmeId: number | null }

export interface RundeDaten {
  jahr: number;
  bezeichnung: string;
  beitragsbasis: string;
  hfStichmonat: number;
  rueckmeldefristTage: number;
  erinnerungsfristTage: number;
  rueckmeldeAdresse: string | null;
  absender: string | null;
  version: number;
}
export interface GrundDaten {
  id: number;
  aktion: string;
  aktionText: string;
  bereich: string;
  nein: boolean;
  text: string;
  kuendigung: string;
  keinBotExport: boolean;
  fachlichLeer: boolean;
  zuschlagPflicht: boolean;
  standard: boolean;
  aktiv: boolean;
}
export interface RegelDaten { aktion: string; aktionText: string; tageVorUmsetzung: number | null; aktiv: boolean }
export interface Einstellungen { runde: RundeDaten; gruende: GrundDaten[]; regeln: RegelDaten[]; aktionen: Auswahl[] }

export const RUECKMELDUNGEN: Auswahl[] = [
  { wert: "ZUSTIMMUNG", text: "Kunde stimmt zu" },
  { wert: "ALTERNATIVE", text: "Kunde wählt eine Alternative" },
  { wert: "ABLEHNUNG", text: "Kunde lehnt ab" },
  { wert: "KUENDIGUNG_KUNDE", text: "Kunde kündigt selbst" },
  { wert: "RUECKFRAGE", text: "Rückfrage des Vermittlers" },
];

export const KUENDIGUNGSARTEN: Auswahl[] = [
  { wert: "KEINE_RUECKMELDUNG", text: "Württembergische kündigt – keine Rückmeldung" },
  { wert: "WIDERSPRUCH", text: "Württembergische kündigt – Kunde widerspricht" },
  { wert: "OHNE_ANGEBOT", text: "Württembergische kündigt – ohne Angebot" },
  { wert: "DURCH_KUNDE", text: "Kunde kündigt selbst" },
];

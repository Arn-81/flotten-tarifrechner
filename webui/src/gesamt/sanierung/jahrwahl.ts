// Gewählte Aktionsrunde im Bereich Sanierung. Ohne Wahl zeigt der Server die neueste Runde.
// Die Wahl gilt für alle Seiten des Bereichs und bleibt im Tab erhalten (sessionStorage).

const SCHLUESSEL = "flotte.sanierung.jahr";

export function gewaehltesJahr(): number | null {
  const w = sessionStorage.getItem(SCHLUESSEL);
  const n = w ? Number(w) : NaN;
  return Number.isInteger(n) ? n : null;
}

export function jahrWaehlen(jahr: number | null) {
  if (jahr == null) sessionStorage.removeItem(SCHLUESSEL);
  else sessionStorage.setItem(SCHLUESSEL, String(jahr));
}

/** Hängt `jahr=` an eine Adresse der Sanierungs-Schnittstelle, wenn eine Runde gewählt ist. */
export function mitJahr(url: string): string {
  const j = gewaehltesJahr();
  if (j == null) return url;
  return url + (url.includes("?") ? "&" : "?") + "jahr=" + j;
}

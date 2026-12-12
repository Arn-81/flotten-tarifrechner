import type { ReactNode } from "react";
import { zeitpunkt } from "./hilfen";
import type { AmZug, Phase, StatusInfo, StatusWahl } from "./typen";

export const AM_ZUG_TEXT: Record<AmZug, string> = {
  WIR: "wir sind am Zug",
  WARTEN: "wartet auf Vermittler/Kunde",
  GEWONNEN: "gewonnen",
  VERLOREN: "verloren",
  NEUTRAL: "kein Angebot / Import",
};

/** Zweites Merkmal neben der Farbe (Barrierefreiheit: Bedeutung nie nur über Farbe). */
export const AM_ZUG_SYMBOL: Record<AmZug, string> = {
  WIR: "●",
  WARTEN: "○",
  GEWONNEN: "✓",
  VERLOREN: "✕",
  NEUTRAL: "–",
};

const PHASEN: { phase: Phase; text: string }[] = [
  { phase: "EINGANG", text: "Eingang" },
  { phase: "KLAEREN", text: "Daten klären" },
  { phase: "ABGEGEBEN", text: "Angebot abgegeben" },
  { phase: "ERGEBNIS", text: "Ergebnis" },
];

/** Tage seit dem letzten Statuswechsel (ganze Tage). */
export function tageSeit(iso: string | null | undefined): number | null {
  if (!iso) return null;
  return Math.max(0, Math.floor((Date.now() - new Date(iso).getTime()) / 86400000));
}

/** Statusmarke: Farbe nach „wer ist am Zug“, bei wartenden Anfragen mit Wartezeit. */
export function StatusMarke({ status, seit }: { status: StatusInfo; seit?: string | null }) {
  const tage = status.amZug === "WARTEN" ? tageSeit(seit) : null;
  return (
    <span className={`status z-${status.amZug.toLowerCase()}`} title={AM_ZUG_TEXT[status.amZug]}>
      <span className="symbol" aria-hidden="true">{AM_ZUG_SYMBOL[status.amZug]}</span>
      {status.bezeichnung}
      <span className="unsichtbar"> ({AM_ZUG_TEXT[status.amZug]})</span>
      {tage !== null && <span className="seit"> · {tage === 0 ? "seit heute" : `seit ${tage} Tag${tage === 1 ? "" : "en"}`}</span>}
    </span>
  );
}

export function Legende() {
  return (
    <span className="legende-status" aria-label="Bedeutung der Statusfarben">
      <span className="klein leise">Wer ist dran?</span>
      {(["WIR", "WARTEN", "GEWONNEN", "VERLOREN", "NEUTRAL"] as AmZug[]).map((z) => (
        <span key={z} className={`status z-${z.toLowerCase()}`}><span className="symbol" aria-hidden="true">{AM_ZUG_SYMBOL[z]}</span>{AM_ZUG_TEXT[z]}</span>
      ))}
    </span>
  );
}

/** Phasenleiste: Eingang → Daten klären → Angebot abgegeben → Ergebnis. */
export function Phasenleiste({ status, besucht }: { status: StatusInfo; besucht: Phase[] }) {
  const aktiv = PHASEN.findIndex((p) => p.phase === status.phase);
  return (
    <ol className="phasen">
      {PHASEN.map((p, i) => (
        <li key={p.phase} className={i < aktiv ? (besucht.includes(p.phase) ? "erledigt" : "uebersprungen") : i === aktiv ? `aktiv z-${status.amZug.toLowerCase()}` : ""}
          title={i < aktiv && !besucht.includes(p.phase) ? "nicht nötig gewesen" : undefined}>
          <span className="punkt">{i < aktiv ? (besucht.includes(p.phase) ? "✓" : "–") : i + 1}</span>
          <span>
            {p.text}
            {i === aktiv && (p.phase === "ERGEBNIS" || status.name === "KEINE_RUECKMELDUNG" || status.name === "DATENSATZ_ANGELEGT") && (
              <b>: {status.bezeichnung}</b>
            )}
          </span>
        </li>
      ))}
    </ol>
  );
}

/** Knopf für einen Statuswechsel; fehlen Angaben, ist er gesperrt und nennt sie. */
export function WechselKnopf(props: { wahl: StatusWahl; haupt?: boolean; laeuft: boolean; onWechsel: (name: string) => void; text?: ReactNode }) {
  const { wahl } = props;
  const gesperrt = wahl.fehlt.length > 0;
  return (
    <div className="wechsel">
      <button className={props.haupt ? "haupt" : ""} disabled={props.laeuft || gesperrt} onClick={() => props.onWechsel(wahl.status.name)}>
        {props.text ?? wahl.status.bezeichnung}
      </button>
      {gesperrt && <div className="klein warn-text">fehlt: {wahl.fehlt.join("; ")}</div>}
    </div>
  );
}

/** Verlauf „von → nach“ mit Zeitpunkt, Benutzer und Bemerkung (neueste oben). */
export function Verlauf({ historie }: { historie: { status: StatusInfo; zeitpunkt: string; benutzer: string; bemerkung: string | null }[] }) {
  return (
    <ol className="historie">
      {historie.map((h, i) => ({ h, vorher: i > 0 ? historie[i - 1].status : null })).reverse().map(({ h, vorher }, i) => (
        <li key={i}>
          <span className="klein leise">{vorher ? `${vorher.bezeichnung} → ` : "angelegt als "}</span>
          <StatusMarke status={h.status} />
          <div className="klein leise">{zeitpunkt(h.zeitpunkt)} · {h.benutzer}</div>
          {h.bemerkung && <div className="klein">„{h.bemerkung}“</div>}
        </li>
      ))}
    </ol>
  );
}

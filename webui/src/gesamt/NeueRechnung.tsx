import { useEffect, useState } from "react";
import type { Flottenanfrage } from "../types";
import { holen } from "./schnittstelle";
import { gehe } from "./Shell";
import type { AnfrageZeile } from "./typen";
import { useVerzoegert } from "./vermittlerwahl";

/** Merkt sich die Eingaben einer Proberechnung für diese Browser-Sitzung. */
export const PROBE_SCHLUESSEL = "flotte.proberechnung";
/** Übergabe einer Proberechnung an eine Anfrage (wird beim Öffnen des Rechners der Anfrage gelesen). */
export const UEBERNAHME_SCHLUESSEL = "flotte.proberechnung.uebernahme";

/** Startet eine leere Proberechnung (verwirft die gemerkte). */
export function neueProberechnung() {
  sessionStorage.removeItem(PROBE_SCHLUESSEL);
  gehe(`rechner?neu=${Date.now()}`);
}

function zuAnfrage(id: number, uebernahme?: Flottenanfrage) {
  if (uebernahme) {
    sessionStorage.setItem(UEBERNAHME_SCHLUESSEL, JSON.stringify(uebernahme));
    gehe(`anfragen/${id}/rechnen?aus=probe`);
  } else {
    gehe(`anfragen/${id}/rechnen`);
  }
}

function neueAnfrage(uebernahme?: Flottenanfrage) {
  if (uebernahme) sessionStorage.setItem(UEBERNAHME_SCHLUESSEL, JSON.stringify(uebernahme));
  gehe(`anfragen/neu?rechnen=${uebernahme ? "probe" : "1"}`);
}

/**
 * Knopf „Neue Rechnung“ mit Auswahl: zu einer bestehenden Anfrage, als neue Anfrage (beides wird gespeichert) oder
 * als Proberechnung (wird nicht gespeichert). Mit {@code uebernahme}: Proberechnung als Angebot übernehmen.
 */
export function NeueRechnungKnopf(props: { schreiben: boolean; uebernahme?: () => Flottenanfrage; text?: string; haupt?: boolean }) {
  const [offen, setOffen] = useState(false);
  return (
    <>
      <button className={props.haupt ? "haupt" : "neben"} onClick={() => setOffen(true)}>{props.text ?? "Neue Rechnung …"}</button>
      {offen && <NeueRechnungDialog schreiben={props.schreiben} uebernahme={props.uebernahme?.()} onSchliessen={() => setOffen(false)} />}
    </>
  );
}

function NeueRechnungDialog(props: { schreiben: boolean; uebernahme?: Flottenanfrage; onSchliessen: () => void }) {
  const [wahl, setWahl] = useState<"anfrage" | null>(null);
  const ueb = props.uebernahme;
  useEffect(() => {
    const zu = (e: KeyboardEvent) => { if (e.key === "Escape") props.onSchliessen(); };
    document.addEventListener("keydown", zu);
    return () => document.removeEventListener("keydown", zu);
  }, [props]);
  return (
    <div className="dialog-hintergrund" onMouseDown={(e) => { if (e.target === e.currentTarget) props.onSchliessen(); }}>
      <div className="dialog neue-rechnung" role="dialog" aria-modal="true" aria-labelledby="nr-titel">
        <h2 id="nr-titel">{ueb ? "Proberechnung als Angebot speichern" : "Neue Rechnung"}</h2>
        {ueb && <p className="leise">Die Eingaben werden übernommen. Flottenname, Rahmenpolice und Vermittler kommen aus der Anfrage. Gespeichert wird, sobald du dort „Prüfen &amp; rechnen“ klickst.</p>}
        {!props.schreiben && <p className="hinweis warn">Angebote speichern dürfen nur Benutzer mit der Rolle Sachbearbeitung. Du kannst eine Proberechnung machen.</p>}
        {wahl === "anfrage" ? (
          <AnfrageWahl onWahl={(id) => zuAnfrage(id, ueb)} onZurueck={() => setWahl(null)} />
        ) : (
          <div className="wahlen">
            <button className="wahl" disabled={!props.schreiben} onClick={() => setWahl("anfrage")}>
              <b>Zu einer bestehenden Anfrage</b>
              <span>Anfrage suchen; das Ergebnis wird dort als Angebot gespeichert.</span>
            </button>
            <button className="wahl" disabled={!props.schreiben} onClick={() => neueAnfrage(ueb)}>
              <b>Als neue Anfrage</b>
              <span>Erst die Anfrage anlegen (Flotte, Rahmenpolice, Vermittler), dann rechnen und speichern.</span>
            </button>
            {!ueb && (
              <button className="wahl" onClick={neueProberechnung}>
                <b>Proberechnung</b>
                <span>Leer beginnen und frei rechnen. <em>Wird nicht gespeichert.</em></span>
              </button>
            )}
          </div>
        )}
        <div className="knoepfe">
          <button onClick={props.onSchliessen}>Abbrechen</button>
        </div>
      </div>
    </div>
  );
}

/** Anfrage suchen (Rahmenpolice, Flotte, Vermittler) und auswählen. */
function AnfrageWahl(props: { onWahl: (id: number) => void; onZurueck: () => void }) {
  const [suche, setSuche] = useState("");
  const begriff = useVerzoegert(suche.trim());
  const [treffer, setTreffer] = useState<AnfrageZeile[] | null>(null);
  useEffect(() => {
    if (begriff.length < 2) { setTreffer(null); return; }
    let aktuell = true;
    holen<AnfrageZeile[]>(`/api/anfragen?suche=${encodeURIComponent(begriff)}`)
      .then((l) => { if (aktuell) setTreffer(l); }).catch(() => { if (aktuell) setTreffer([]); });
    return () => { aktuell = false; };
  }, [begriff]);
  return (
    <div className="anfrage-wahl">
      <input autoFocus placeholder="Rahmenpolice, Flotte oder Vermittler (mind. 2 Zeichen)" value={suche} onChange={(e) => setSuche(e.target.value)} />
      <ul className="treffer">
        {treffer === null ? <li className="leise">Suchbegriff eingeben …</li>
          : treffer.length === 0 ? <li className="leise">Keine Anfrage gefunden</li>
          : treffer.slice(0, 15).map((a) => (
            <li key={a.id}>
              <button onClick={() => props.onWahl(a.id)}>
                <b>{a.flottenname}</b> <span className="leise">{a.rahmenpolice}</span>
                <span className="leise klein"> · {a.status.bezeichnung}{a.vermittlerName ? ` · ${a.vermittlerName}` : ""}</span>
              </button>
            </li>
          ))}
        {treffer && treffer.length > 15 && <li className="leise klein">{treffer.length - 15} weitere: Suche genauer eingeben</li>}
      </ul>
      <button className="leise-knopf" onClick={props.onZurueck}>← andere Auswahl</button>
    </div>
  );
}

/** Kennzeichen „wird gespeichert“ / „wird nicht gespeichert“ für die Kopfzeile des Rechners. */
export function Speicherkennzeichen({ gespeichert, text }: { gespeichert: boolean; text?: string }) {
  return <span className={`speicher-kennz ${gespeichert ? "ja" : "nein"}`}>{text ?? (gespeichert ? "wird gespeichert" : "wird nicht gespeichert")}</span>;
}

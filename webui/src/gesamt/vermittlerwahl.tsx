import { useEffect, useRef, useState } from "react";
import { holen } from "./schnittstelle";
import type { Seite, Vermittler } from "./typen";

/** Gibt den Wert erst weiter, wenn er sich eine Weile nicht mehr geändert hat (Tipp-Pause). */
export function useVerzoegert<T>(wert: T, ms = 300): T {
  const [v, setV] = useState(wert);
  useEffect(() => {
    const t = setTimeout(() => setV(wert), ms);
    return () => clearTimeout(t);
  }, [wert, ms]);
  return v;
}

/**
 * Liste mit Suche, die seitenweise vom Server kommt. Die Suche startet erst nach einer kurzen Tipp-Pause,
 * ein neuer Suchbegriff springt auf die erste Seite zurück.
 */
export function useSeitenListe<T>(pfad: string, suche: string, groesse = 50) {
  const begriff = useVerzoegert(suche.trim());
  const [seite, setSeite] = useState(0);
  const [daten, setDaten] = useState<Seite<T> | null>(null);
  const [laedt, setLaedt] = useState(false);
  const [stand, setStand] = useState(0);
  useEffect(() => setSeite(0), [begriff]);
  useEffect(() => {
    let aktuell = true;
    setLaedt(true);
    holen<Seite<T>>(`${pfad}?suche=${encodeURIComponent(begriff)}&seite=${seite}&groesse=${groesse}`)
      .then((d) => { if (aktuell) setDaten(d); })
      .finally(() => { if (aktuell) setLaedt(false); });
    return () => { aktuell = false; };
  }, [pfad, begriff, seite, groesse, stand]);
  return { daten, laedt, seite, setSeite, neuLaden: () => setStand((s) => s + 1) };
}

const zahl = (n: number) => n.toLocaleString("de-DE");

/** Anzeige „1–50 von 129.291“ mit Zurück/Weiter. */
export function Blaettern(props: { daten: Seite<unknown> | null; laedt: boolean; onSeite: (s: number) => void }) {
  const d = props.daten;
  if (!d) return <div className="blaettern leise">{props.laedt ? "Lade …" : ""}</div>;
  const von = d.gesamt === 0 ? 0 : d.seite * d.groesse + 1;
  const bis = Math.min(d.gesamt, (d.seite + 1) * d.groesse);
  const letzte = Math.max(0, Math.ceil(d.gesamt / d.groesse) - 1);
  return (
    <div className="blaettern">
      <span className="leise">{d.gesamt === 0 ? "Keine Treffer" : `${zahl(von)}–${zahl(bis)} von ${zahl(d.gesamt)}`}{props.laedt ? " · lade …" : ""}</span>
      <button disabled={d.seite === 0} onClick={() => props.onSeite(0)} title="Erste Seite">«</button>
      <button disabled={d.seite === 0} onClick={() => props.onSeite(d.seite - 1)}>Zurück</button>
      <button disabled={d.seite >= letzte} onClick={() => props.onSeite(d.seite + 1)}>Weiter</button>
      <button disabled={d.seite >= letzte} onClick={() => props.onSeite(letzte)} title="Letzte Seite">»</button>
    </div>
  );
}

export const vermittlerText = (v: Vermittler) => `${v.vermittlerNr} · ${v.name}`;
export const vertriebswegText = (v: Vermittler) =>
  v.vertriebsweg === "MAKLER" ? "Makler" : v.vertriebsweg === "AUSSENDIENST" ? "Außendienst" : "sonstiger Vertriebsweg";

/** Lädt den gewählten Vermittler einzeln (statt der ganzen Liste), z. B. für die Anzeige im Formular. */
export function useVermittler(id: number | null): Vermittler | null {
  const [v, setV] = useState<Vermittler | null>(null);
  useEffect(() => {
    if (id == null) { setV(null); return; }
    let aktuell = true;
    holen<Vermittler>(`/api/stammdaten/vermittler/${id}`).then((x) => { if (aktuell) setV(x); }).catch(() => { if (aktuell) setV(null); });
    return () => { aktuell = false; };
  }, [id]);
  return v;
}

/**
 * Suchfeld für Vermittler: ab zwei Zeichen schlägt der Server die ersten 20 Treffer zu Nummer oder Name vor.
 * Ersetzt die Auswahllisten mit allen Vermittlern.
 */
export function VermittlerSuche(props: {
  id: number | null;
  onChange: (id: number | null, v: Vermittler | null) => void;
  nurLesen?: boolean;
  platzhalter?: string;
  /** Text unter dem Feld zum gewählten Vermittler */
  hinweis?: (v: Vermittler) => string;
}) {
  const gewaehlt = useVermittler(props.id);
  const [text, setText] = useState("");
  const [offen, setOffen] = useState(false);
  const [treffer, setTreffer] = useState<Vermittler[]>([]);
  const [markiert, setMarkiert] = useState(0);
  const begriff = useVerzoegert(text.trim());
  const rahmen = useRef<HTMLDivElement>(null);

  // Nur übernehmen, wenn ein Vermittler gewählt ist; sonst bleibt der getippte Text stehen.
  useEffect(() => { if (gewaehlt) setText(vermittlerText(gewaehlt)); }, [gewaehlt]);
  useEffect(() => {
    if (!offen || begriff.length < 2 || (gewaehlt && begriff === vermittlerText(gewaehlt))) { setTreffer([]); return; }
    let aktuell = true;
    holen<Vermittler[]>(`/api/stammdaten/vermittler/auswahl?suche=${encodeURIComponent(begriff)}&anzahl=20`)
      .then((l) => { if (aktuell) { setTreffer(l); setMarkiert(0); } })
      .catch(() => { if (aktuell) setTreffer([]); });
    return () => { aktuell = false; };
  }, [begriff, offen, gewaehlt]);
  useEffect(() => {
    const zu = (e: MouseEvent) => { if (rahmen.current && !rahmen.current.contains(e.target as Node)) setOffen(false); };
    document.addEventListener("mousedown", zu);
    return () => document.removeEventListener("mousedown", zu);
  }, []);

  function waehlen(v: Vermittler | null) {
    setOffen(false);
    setText(v ? vermittlerText(v) : "");
    props.onChange(v?.id ?? null, v);
  }
  function eingabe(t: string) {
    setText(t);
    setOffen(true);
    if (props.id != null) props.onChange(null, null);
  }
  function taste(e: React.KeyboardEvent) {
    if (!offen || treffer.length === 0) return;
    if (e.key === "ArrowDown") { e.preventDefault(); setMarkiert((m) => Math.min(treffer.length - 1, m + 1)); }
    else if (e.key === "ArrowUp") { e.preventDefault(); setMarkiert((m) => Math.max(0, m - 1)); }
    else if (e.key === "Enter") { e.preventDefault(); waehlen(treffer[markiert]); }
    else if (e.key === "Escape") setOffen(false);
  }

  const zuKurz = text.trim().length < 2;
  return (
    <div className="vermittler-suche" ref={rahmen}>
      <input value={text} readOnly={props.nurLesen} placeholder={props.platzhalter ?? "Nummer oder Name eingeben …"}
        onChange={(e) => eingabe(e.target.value)} onFocus={() => !props.nurLesen && setOffen(true)} onKeyDown={taste} />
      {offen && !props.nurLesen && !(gewaehlt && text === vermittlerText(gewaehlt)) && (
        <ul className="vorschlaege">
          {zuKurz ? <li className="leise">Mindestens 2 Zeichen eingeben</li>
            : treffer.length === 0 ? <li className="leise">Keine Treffer</li>
            : treffer.map((v, i) => (
              <li key={v.id!} className={i === markiert ? "markiert" : ""} onMouseDown={(e) => { e.preventDefault(); waehlen(v); }} onMouseEnter={() => setMarkiert(i)}>
                <b>{v.vermittlerNr}</b> · {v.name}
                <span className="leise klein"> {vertriebswegText(v)}{v.organisationseinheit ? ` · ${v.organisationseinheit}` : ""}</span>
              </li>
            ))}
          {treffer.length === 20 && <li className="leise klein">Weitere Treffer: Suche genauer eingeben</li>}
        </ul>
      )}
      {props.hinweis && (
        <small className={gewaehlt ? "leise" : text ? "warn-text" : "leise"}>
          {gewaehlt ? props.hinweis(gewaehlt) : text ? "Noch kein Vermittler gewählt – bitte aus den Vorschlägen wählen" : ""}
        </small>
      )}
    </div>
  );
}

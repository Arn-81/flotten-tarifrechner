import { useEffect, useState } from "react";
import { prozentZeigen, zahlLesen } from "../format";
import { holen } from "./schnittstelle";
import type { Wert } from "./typen";

export function datum(iso: string | null | undefined): string {
  if (!iso) return "";
  const [j, m, t] = iso.slice(0, 10).split("-");
  return `${t}.${m}.${j}`;
}

export function zeitpunkt(iso: string | null | undefined): string {
  if (!iso) return "";
  return `${datum(iso)} ${iso.slice(11, 16)}`;
}

export function prozent(n: number | null | undefined): string {
  return n === null || n === undefined || n === 0 ? "" : `${prozentZeigen(n)} %`;
}

/** Werteliste (Branche, Vorversicherer, ...) einmal laden. */
export function useWerteliste(typ: string): string[] {
  const [werte, setWerte] = useState<string[]>([]);
  useEffect(() => {
    holen<Wert[]>(`/api/stammdaten/wertelisten/${typ}`)
      .then((w) => setWerte(w.filter((x) => x.aktiv).map((x) => x.wert)))
      .catch(() => setWerte([]));
  }, [typ]);
  return werte;
}

/** Textfeld mit Beschriftung. */
export function Feld(props: {
  label: string;
  wert: string | number | null | undefined;
  onChange?: (v: string | null) => void;
  typ?: string;
  liste?: string;
  pflicht?: boolean;
  breit?: boolean;
  nurLesen?: boolean;
  platzhalter?: string;
}) {
  return (
    <label className={`efeld ${props.breit ? "breit" : ""}`}>
      <span>
        {props.label}
        {props.pflicht && <b className="pflicht"> *</b>}
      </span>
      <input
        type={props.typ ?? "text"}
        list={props.liste}
        value={props.wert ?? ""}
        placeholder={props.platzhalter}
        readOnly={props.nurLesen || !props.onChange}
        onChange={(e) => props.onChange?.(e.target.value === "" ? null : e.target.value)}
      />
    </label>
  );
}

/** Zahl im deutschen Format; bei prozent wird in % angezeigt und als Dezimalbruch geliefert. */
export function ZahlEingabe(props: {
  label: string;
  wert: number | null | undefined;
  onChange?: (v: number | null) => void;
  prozent?: boolean;
  pflicht?: boolean;
}) {
  const zeigen = (w: number | null | undefined) =>
    w === null || w === undefined ? "" : props.prozent ? prozentZeigen(w) : String(w).replace(".", ",");
  const [text, setText] = useState(zeigen(props.wert));
  useEffect(() => {
    const n = zahlLesen(text);
    const intern = n === null ? null : props.prozent ? n / 100 : n;
    if (intern !== (props.wert ?? null)) setText(zeigen(props.wert));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [props.wert]);
  return (
    <label className="efeld">
      <span>
        {props.label}
        {props.prozent && " (%)"}
        {props.pflicht && <b className="pflicht"> *</b>}
      </span>
      <input
        className="zahl"
        value={text}
        readOnly={!props.onChange}
        onChange={(e) => {
          setText(e.target.value);
          const n = zahlLesen(e.target.value);
          props.onChange?.(n === null ? null : props.prozent ? Math.round(n * 1e6) / 1e8 : n);
        }}
      />
    </label>
  );
}

export function Meldungen({ fehler, meldungen }: { fehler: string | null; meldungen?: string[] }) {
  if (!fehler) return null;
  return (
    <div className="hinweis fehler">
      <div>
        <strong>{fehler}</strong>
        {meldungen && meldungen.length > 0 && (
          <ul>
            {meldungen.map((m) => (
              <li key={m}>{m}</li>
            ))}
          </ul>
        )}
      </div>
    </div>
  );
}

/**
 * Macht eine Tabellenzeile auch per Tastatur bedienbar (Tab, dann Enter oder Leertaste). Ohne aktiv bleibt die
 * Zeile eine normale Zeile.
 */
export function klickZeile(aktion: () => void, aktiv = true) {
  if (!aktiv) return {};
  return {
    className: "klickbar",
    tabIndex: 0,
    onClick: aktion,
    onKeyDown: (e: React.KeyboardEvent) => {
      if (e.target !== e.currentTarget) return;
      if (e.key === "Enter" || e.key === " ") {
        e.preventDefault();
        aktion();
      }
    },
  };
}

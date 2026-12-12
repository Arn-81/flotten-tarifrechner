import { useEffect, useState } from "react";
import { prozentZeigen, zahlLesen, zahlZeigen } from "./format";

/** Zahlenfeld mit deutschem Format; Prozentfelder werden in % angezeigt und als Dezimalbruch gespeichert. */
export function ZahlFeld(props: { id?: string; beschreibung?: string; wert: number | null; prozent?: boolean; className?: string; placeholder?: string; disabled?: boolean; title?: string; onChange: (v: number | null) => void }) {
  const anzeige = (w: number | null) => (props.prozent ? prozentZeigen(w) : zahlZeigen(w));
  const [text, setText] = useState(anzeige(props.wert));
  useEffect(() => {
    const aktuell = zahlLesen(text);
    const intern = aktuell === null ? null : props.prozent ? aktuell / 100 : aktuell;
    if (intern !== props.wert) setText(anzeige(props.wert));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [props.wert]);
  return (
    <input
      id={props.id}
      aria-describedby={props.beschreibung}
      className={`zahl ${props.className ?? ""}`}
      value={text}
      placeholder={props.placeholder}
      disabled={props.disabled}
      title={props.title}
      onChange={(e) => {
        setText(e.target.value);
        const n = zahlLesen(e.target.value);
        props.onChange(n === null ? null : props.prozent ? Math.round(n * 1e6) / 1e8 : n);
      }}
    />
  );
}


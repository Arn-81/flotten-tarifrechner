import { useRef, useState } from "react";
import { zahlZeigen } from "../../format";

/** Kategorische Farben in fester Reihenfolge (farbfehlsichtig geprüft), höchstens drei Reihen je Diagramm. */
export const REIHENFARBEN = ["var(--diagramm-1)", "var(--diagramm-2)", "var(--diagramm-3)"];

export interface Reihe {
  name: string;
  werte: number[];
}

/**
 * Liniendiagramm (oder mit art="saeule" gruppierte Säulen, besser für kleine Monatszahlen) mit Tooltip. Ein Klick auf einen Zeitpunkt ruft onWahl auf
 * (Drilldown auf die Vorgänge dieses Zeitpunkts).
 */
export function Linien(props: {
  reihen: Reihe[];
  achse: string[];
  tooltipTitel?: (i: number) => string;
  tooltipZusatz?: (i: number) => { text: string; wert: number }[];
  onWahl?: (i: number) => void;
  hoehe?: number;
  beschreibung: string;
  art?: "linie" | "saeule";
}) {
  const saeule = props.art === "saeule";
  const { reihen, achse } = props;
  const breite = 640;
  const hoehe = props.hoehe ?? 220;
  const rand = { l: 40, r: 12, o: 10, u: 26 };
  const innenB = breite - rand.l - rand.r;
  const innenH = hoehe - rand.o - rand.u;
  const max = Math.max(1, ...reihen.flatMap((r) => r.werte));
  const schritt = feineSkala(max);
  const oben = Math.ceil(max / schritt) * schritt;
  const n = achse.length;
  const band = innenB / Math.max(1, n);
  const x = (i: number) => saeule ? rand.l + band * (i + 0.5) : rand.l + (n <= 1 ? innenB / 2 : (i * innenB) / (n - 1));
  const y = (v: number) => rand.o + innenH - (v / oben) * innenH;
  const [aktiv, setAktiv] = useState<number | null>(null);
  const svgRef = useRef<SVGSVGElement>(null);

  const ticks: number[] = [];
  for (let t = 0; t <= oben; t += schritt) ticks.push(t);
  const beschriftungAlle = Math.max(1, Math.ceil(n / 8));

  function punktAus(e: React.MouseEvent) {
    const svg = svgRef.current;
    if (!svg || n === 0) return;
    const r = svg.getBoundingClientRect();
    const px = ((e.clientX - r.left) / r.width) * breite;
    const i = saeule ? Math.floor((px - rand.l) / band) : n <= 1 ? 0 : Math.round(((px - rand.l) / innenB) * (n - 1));
    setAktiv(Math.min(n - 1, Math.max(0, i)));
  }

  return (
    <div className="diagramm">
      {reihen.length > 1 && (
        <div className="legende">
          {reihen.map((r, k) => (
            <span key={r.name}><i style={{ background: REIHENFARBEN[k] }} />{r.name}</span>
          ))}
        </div>
      )}
      <div className="diagramm-flaeche">
        <svg
          ref={svgRef}
          viewBox={`0 0 ${breite} ${hoehe}`}
          role="img"
          aria-label={props.beschreibung}
          onMouseMove={punktAus}
          onMouseLeave={() => setAktiv(null)}
          onClick={() => aktiv !== null && props.onWahl?.(aktiv)}
          style={{ cursor: props.onWahl ? "pointer" : "default" }}
        >
          {ticks.map((t) => (
            <g key={t}>
              <line x1={rand.l} x2={breite - rand.r} y1={y(t)} y2={y(t)} style={{ stroke: "var(--diagramm-gitter)" }} />
              <text x={rand.l - 6} y={y(t) + 4} textAnchor="end" className="achse">{zahlZeigen(t)}</text>
            </g>
          ))}
          {achse.map((a, i) => i % beschriftungAlle === 0 && (
            <text key={a + i} x={x(i)} y={hoehe - 6} textAnchor="middle" className="achse">{a}</text>
          ))}
          {aktiv !== null && saeule && <rect x={x(aktiv) - band / 2} y={rand.o} width={band} height={innenH} style={{ fill: "var(--diagramm-wahl)" }} />}
          {aktiv !== null && !saeule && <line x1={x(aktiv)} x2={x(aktiv)} y1={rand.o} y2={rand.o + innenH} style={{ stroke: "var(--diagramm-hilfslinie)" }} strokeDasharray="3 3" />}
          {saeule && reihen.map((r, k) => {
            const b = (band * 0.76) / reihen.length;
            return (
              <g key={r.name}>
                {r.werte.map((v, i) => (
                  <rect key={i} x={x(i) - (band * 0.76) / 2 + k * b} y={y(v)} width={Math.max(1, b - 1)} height={Math.max(0, rand.o + innenH - y(v))} style={{ fill: REIHENFARBEN[k] }} rx={1} />
                ))}
              </g>
            );
          })}
          {!saeule && reihen.map((r, k) => (
            <g key={r.name}>
              <polyline
                fill="none"
                style={{ stroke: REIHENFARBEN[k] }}
                strokeWidth={2}
                strokeLinejoin="round"
                points={r.werte.map((v, i) => `${x(i)},${y(v)}`).join(" ")}
              />
              {aktiv !== null && (
                <circle cx={x(aktiv)} cy={y(r.werte[aktiv] ?? 0)} r={4.5} style={{ fill: REIHENFARBEN[k], stroke: "var(--karte)" }} strokeWidth={2} />
              )}
            </g>
          ))}
        </svg>
        {aktiv !== null && (
          <div
            className="tooltip"
            style={{ left: `${(x(aktiv) / breite) * 100}%`, transform: x(aktiv) > breite * 0.6 ? "translateX(calc(-100% - 12px))" : "translateX(12px)" }}
          >
            <strong>{props.tooltipTitel ? props.tooltipTitel(aktiv) : achse[aktiv]}</strong>
            {reihen.map((r, k) => (
              <div key={r.name}><i style={{ background: REIHENFARBEN[k] }} />{r.name}<b>{zahlZeigen(r.werte[aktiv])}</b></div>
            ))}
            {props.tooltipZusatz?.(aktiv).map((z) => (
              <div key={z.text} className="zusatz">{z.text}<b>{zahlZeigen(z.wert)}</b></div>
            ))}
            {props.onWahl && <div className="zusatz">Klicken zeigt die Vorgänge</div>}
          </div>
        )}
      </div>
    </div>
  );
}

function feineSkala(max: number): number {
  const roh = max / 4;
  const p = Math.pow(10, Math.floor(Math.log10(roh)));
  const f = roh / p;
  return Math.max(1, (f <= 1 ? 1 : f <= 2 ? 2 : f <= 5 ? 5 : 10) * p);
}

/** Waagrechte Anteilsbalken (eine Farbe), jede Zeile anklickbar. */
export function Anteile(props: {
  zeilen: { text: string; anzahl: number; zusatz?: string; onWahl?: () => void }[];
  leer?: string;
}) {
  const max = Math.max(1, ...props.zeilen.map((z) => z.anzahl));
  if (props.zeilen.length === 0) return <p className="leise">{props.leer ?? "Keine Daten im gewählten Zeitraum."}</p>;
  return (
    <ul className="anteile">
      {props.zeilen.map((z) => (
        <li key={z.text}>
          <button type="button" className="anteil" onClick={z.onWahl} disabled={!z.onWahl || z.anzahl === 0}>
            <span className="text">{z.text}</span>
            <span className="balken"><span style={{ width: `${(z.anzahl / max) * 100}%` }} /></span>
            <span className="zahl">{zahlZeigen(z.anzahl)}</span>
            {z.zusatz !== undefined && <span className="zusatz">{z.zusatz}</span>}
          </button>
        </li>
      ))}
    </ul>
  );
}

/** Fortschrittsbalken Budget: verbraucht von Rahmen; über Rahmen wird rot markiert. */
export function Verbrauch({ rahmen, verbrauch }: { rahmen: number; verbrauch: number }) {
  const anteil = rahmen > 0 ? Math.min(1, verbrauch / rahmen) : verbrauch > 0 ? 1 : 0;
  const ueber = verbrauch > rahmen;
  return (
    <span className={`verbrauch ${ueber ? "ueber" : ""}`} title={ueber ? "Rahmen überschritten" : undefined}>
      <span style={{ width: `${anteil * 100}%` }} />
    </span>
  );
}

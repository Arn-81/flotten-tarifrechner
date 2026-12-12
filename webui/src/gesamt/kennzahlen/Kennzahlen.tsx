import { useEffect, useState } from "react";
import { euro, prozentZeigen, zahlZeigen } from "../../format";
import { datum, Meldungen, klickZeile } from "../hilfen";
import { fehlerText, holen } from "../schnittstelle";
import { VermittlerSuche } from "../vermittlerwahl";
import { gehe } from "../Shell";
import { StandMarke } from "../sanierung/Sanierung";
import AnbahnungSicht from "./AnbahnungSicht";
import SanierungSicht from "./SanierungSicht";
import type { AnfrageVorgang, Auswahl, Kachel, MassnahmeVorgang, Sicht, SichtInfo } from "./typen";

export type Bereich = "anfragen" | "sanierung";

/** Filter der Seite; leere Werte bedeuten „alle“. */
export interface Filter {
  jahr: string;
  rdvd: string;
  weg: string;
  aktion: string;
  ansichtAls: string;
}

/** Drilldown: Titel und Auswahl der Vorgänge hinter einer Zahl. */
export interface Drill {
  titel: string;
  auswahl: Auswahl;
}

export function abfrage(f: Filter, bereich: Bereich, zusatz: Record<string, string> = {}): string {
  const p = new URLSearchParams();
  p.set("jahr", f.jahr || "0");
  if (f.rdvd) p.set("rdvd", f.rdvd);
  if (f.weg) p.set("weg", f.weg);
  if (bereich === "sanierung" && f.aktion) p.set("aktion", f.aktion);
  if (f.ansichtAls) p.set("ansichtAls", f.ansichtAls);
  Object.entries(zusatz).forEach(([k, v]) => v && p.set(k, v));
  return p.toString();
}

const API: Record<Bereich, string> = { anfragen: "/api/dashboard/anbahnung", sanierung: "/api/dashboard/sanierung" };

/** Bereich „Kennzahlen“: Dashboards zur Antragsstrecke und zur Sanierung, je nach Rolle eingeschränkt. */
export default function Kennzahlen({ teile }: { teile: string[] }) {
  const bereich: Bereich = teile[0] === "sanierung" ? "sanierung" : "anfragen";
  const [ansichtAls, setAnsichtAls] = useState("");
  const [info, setInfo] = useState<SichtInfo | null>(null);
  const [fehler, setFehler] = useState<string | null>(null);
  const [filter, setFilter] = useState<Filter | null>(null);
  const [drill, setDrill] = useState<Drill | null>(null);

  useEffect(() => {
    holen<SichtInfo>(`/api/dashboard/sicht${ansichtAls ? `?ansichtAls=${encodeURIComponent(ansichtAls)}` : ""}`)
      .then((i) => {
        setInfo(i);
        setFilter((f) => ({
          jahr: f?.jahr ?? String(i.standardJahrAnbahnung),
          rdvd: i.sicht.art === "ZENTRALE" ? (f?.rdvd ?? "") : "",
          weg: f?.weg ?? "",
          aktion: f?.aktion ?? "",
          ansichtAls,
        }));
      })
      .catch((e) => setFehler(fehlerText(e)));
  }, [ansichtAls]);

  // Beim Wechsel zur Sanierung das dort sinnvolle Standardjahr nehmen, falls das Jahr dort nicht vorkommt.
  useEffect(() => {
    if (!info || !filter || bereich !== "sanierung" || !info.sanierung) return;
    if (filter.jahr !== "0" && !info.sanierung.jahre.includes(filter.jahr)) {
      setFilter({ ...filter, jahr: String(info.standardJahrSanierung) });
    }
  }, [bereich, info]); // eslint-disable-line react-hooks/exhaustive-deps

  if (fehler) return <Meldungen fehler={fehler} />;
  if (!info || !filter) return <div className="laden">Lade …</div>;
  const sicht = info.sicht;
  const sanierungErlaubt = sicht.sanierung && info.sanierung !== null;
  const aktiverBereich: Bereich = bereich === "sanierung" && sanierungErlaubt ? "sanierung" : "anfragen";
  const jahre = aktiverBereich === "sanierung" ? info.sanierung!.jahre : info.anbahnung.jahre;
  const organisationen = aktiverBereich === "sanierung" ? info.sanierung!.organisationen : info.anbahnung.organisationen;
  const setze = (k: keyof Filter) => (v: string) => setFilter({ ...filter, [k]: v });
  const excelName = aktiverBereich === "sanierung" ? "Reporting Sanierung" : "Auswertung Anfragen";

  return (
    <>
      <div className="seitenkopf">
        <h2>Kennzahlen</h2>
        {sanierungErlaubt && (
          <div className="reiter">
            <button className={aktiverBereich === "anfragen" ? "aktiv" : ""} onClick={() => gehe("kennzahlen")}>Anfragen und Angebote</button>
            <button className={aktiverBereich === "sanierung" ? "aktiv" : ""} onClick={() => gehe("kennzahlen/sanierung")}>Sanierung</button>
          </div>
        )}
        <span className="luecke" />
        <a className="knopf" href={`${API[aktiverBereich]}/excel?${abfrage(filter, aktiverBereich)}`} download title={`${excelName} als Excel-Datei, im Aufbau der bisherigen Excel-Berichte`}>
          Als Excel herunterladen
        </a>
      </div>

      <SichtHinweis sicht={sicht} />

      <div className="filterleiste kennzahlen-filter">
        <label>
          <span>Jahr</span>
          <select value={filter.jahr} onChange={(e) => setze("jahr")(e.target.value)}>
            {jahre.map((j) => <option key={j} value={j}>{j}</option>)}
            <option value="0">alle Jahre</option>
          </select>
        </label>
        {sicht.art === "ZENTRALE" && (
          <label>
            <span>RD / VD</span>
            <select value={filter.rdvd} onChange={(e) => setze("rdvd")(e.target.value)}>
              <option value="">alle</option>
              {organisationen.map((o) => <option key={o} value={o}>{o}</option>)}
            </select>
          </label>
        )}
        {sicht.art !== "AGENTUR" && (
          <label>
            <span>Vertriebsweg</span>
            <select value={filter.weg} onChange={(e) => setze("weg")(e.target.value)}>
              <option value="">alle</option>
              <option value="AUSSENDIENST">Außendienst / Agentur (AO)</option>
              <option value="MAKLER">Makler</option>
              <option value="SONSTIGE">Sonstige</option>
            </select>
          </label>
        )}
        {aktiverBereich === "sanierung" && (
          <label>
            <span>Aktion</span>
            <select value={filter.aktion} onChange={(e) => setze("aktion")(e.target.value)}>
              <option value="">alle</option>
              {info.sanierung!.aktionen.map((a) => {
                const [wert, text] = a.split("|");
                return <option key={wert} value={wert}>{text}</option>;
              })}
            </select>
          </label>
        )}
        <span className="luecke" />
        {info.ansichtAls.length > 0 && (
          <label title="Zeigt die Kennzahlen so, wie eine Führungskraft oder Agentur sie sieht. Nur zum Testen der Rechte.">
            <span>Ansicht testen als</span>
            <select value={ansichtAls} onChange={(e) => { setAnsichtAls(e.target.value); setDrill(null); }}>
              {info.ansichtAls.map((o) => <option key={o.wert} value={o.wert}>{o.text}</option>)}
            </select>
          </label>
        )}
        {info.ansichtAls.length > 0 && (
          <div className="agentur-wahl" title="Agentur über Nummer oder Name suchen und die Kennzahlen so ansehen, wie diese Agentur sie sieht.">
            <span>oder als Agentur</span>
            <VermittlerSuche id={ansichtAls.startsWith("agentur:") ? Number(ansichtAls.slice(8)) : null}
              platzhalter="Agentur suchen …"
              onChange={(id) => { if (id != null) { setAnsichtAls(`agentur:${id}`); setDrill(null); } }} />
          </div>
        )}
      </div>

      {aktiverBereich === "anfragen" && <AnbahnungSicht key={ansichtAls} filter={filter} sicht={sicht} onDrill={setDrill} />}
      {aktiverBereich === "sanierung" && <SanierungSicht key={ansichtAls} filter={filter} sicht={sicht} onDrill={setDrill} />}

      {drill && <Drilldown bereich={aktiverBereich} filter={filter} sicht={sicht} drill={drill} onSchliessen={() => setDrill(null)} />}
    </>
  );
}

function SichtHinweis({ sicht }: { sicht: Sicht }) {
  if (sicht.art === "ZENTRALE") return null;
  const text = sicht.art === "AGENTUR"
    ? `Sie sehen nur die Vorgänge Ihrer Agentur (${sicht.bezeichnung}).${sicht.betraege ? "" : " Beträge und Quoten werden für Agenturen derzeit nicht angezeigt."}`
    : `Sie sehen nur die Zahlen von ${sicht.organisationseinheit}.`;
  return (
    <div className={`hinweis ${sicht.vorschau ? "warn" : "info"} sicht-hinweis`}>
      {sicht.vorschau && <strong>Testansicht:</strong>} {text}
    </div>
  );
}

/** Eine Kennzahl als Kachel; ist eine Auswahl hinterlegt, öffnet ein Klick die Vorgänge. */
export function Kacheln({ kacheln, onDrill }: { kacheln: Kachel[]; onDrill: (d: Drill) => void }) {
  return (
    <div className="kacheln">
      {kacheln.map((k) => {
        const klickbar = k.auswahl !== null && (k.wert ?? 0) !== 0;
        const inhalt = (
          <>
            <span className="titel">{k.titel}</span>
            <span className="wert">{kachelWert(k)}</span>
            {k.betrag !== null && <span className="betrag">{euroRund(k.betrag)}</span>}
            {k.unterzeile && <span className="unterzeile">{k.unterzeile}</span>}
          </>
        );
        return klickbar ? (
          <button key={k.schluessel} type="button" className="kachel" onClick={() => onDrill({ titel: k.titel, auswahl: k.auswahl ?? {} })} title="Vorgänge anzeigen">
            {inhalt}
          </button>
        ) : (
          <div key={k.schluessel} className="kachel">{inhalt}</div>
        );
      })}
    </div>
  );
}

function kachelWert(k: Kachel): string {
  if (k.wert === null) return "–";
  switch (k.einheit) {
    case "prozent": return `${zahlZeigen(Math.round(k.wert * 10) / 10)} %`;
    case "euro": return euroRund(k.wert);
    case "tage": return `${zahlZeigen(Math.round(k.wert))} Tage`;
    default: return k.wert.toLocaleString("de-DE");
  }
}

export function euroRund(n: number | null | undefined): string {
  if (n === null || n === undefined) return "";
  return n.toLocaleString("de-DE", { style: "currency", currency: "EUR", maximumFractionDigits: 0 });
}

export function anzahl(n: number | null | undefined): string {
  return n === null || n === undefined ? "" : n.toLocaleString("de-DE");
}

export function quote(n: number | null | undefined): string {
  return n === null || n === undefined ? "–" : `${prozentZeigen(Math.round(n * 10) / 1000)} %`;
}

/** Klickbare Zahl (Drilldown). Null wird nicht verlinkt. */
export function Zahl(props: { wert: number; text?: string; titel: string; auswahl: Auswahl; onDrill: (d: Drill) => void }) {
  if (props.wert === 0) return <span className="leise">{props.text ?? "0"}</span>;
  return (
    <button type="button" className="zahl-link" onClick={() => props.onDrill({ titel: props.titel, auswahl: props.auswahl })} title="Vorgänge anzeigen">
      {props.text ?? anzahl(props.wert)}
    </button>
  );
}

function Drilldown(props: { bereich: Bereich; filter: Filter; sicht: Sicht; drill: Drill; onSchliessen: () => void }) {
  const { bereich, filter, sicht, drill } = props;
  const [liste, setListe] = useState<(AnfrageVorgang | MassnahmeVorgang)[] | null>(null);
  const [fehler, setFehler] = useState<string | null>(null);
  const q = abfrage(filter, bereich, drill.auswahl);

  useEffect(() => {
    setListe(null);
    holen<(AnfrageVorgang | MassnahmeVorgang)[]>(`${API[bereich]}/vorgaenge?${q}`).then(setListe).catch((e) => setFehler(fehlerText(e)));
  }, [q, bereich]);

  useEffect(() => {
    const esc = (e: KeyboardEvent) => e.key === "Escape" && props.onSchliessen();
    window.addEventListener("keydown", esc);
    return () => window.removeEventListener("keydown", esc);
  }, [props]);

  const oeffnen = (id: number) => {
    if (!sicht.detailLinks) return;
    gehe(bereich === "sanierung" ? `sanierung/m/${id}` : `anfragen/${id}`);
  };

  return (
    <div className="dialog-hintergrund" onClick={props.onSchliessen}>
      <div className="dialog breit drilldown" onClick={(e) => e.stopPropagation()} role="dialog" aria-label={drill.titel}>
        <div className="karte-kopf">
          <h2>{drill.titel}</h2>
          <span className="leise">{liste ? `${liste.length} Vorgang${liste.length === 1 ? "" : "e"}` : ""}</span>
        </div>
        {fehler && <Meldungen fehler={fehler} />}
        {!liste && !fehler && <div className="laden">Lade …</div>}
        {liste && bereich === "anfragen" && <AnfrageTabelle liste={liste as AnfrageVorgang[]} sicht={sicht} onOeffnen={oeffnen} />}
        {liste && bereich === "sanierung" && <MassnahmeTabelle liste={liste as MassnahmeVorgang[]} sicht={sicht} onOeffnen={oeffnen} />}
        <div className="knoepfe">
          <a className="knopf" href={`${API[bereich]}/vorgaenge/excel?${q}&titel=${encodeURIComponent(drill.titel)}`} download>Liste als Excel</a>
          <button className="haupt" onClick={props.onSchliessen}>Schließen</button>
        </div>
      </div>
    </div>
  );
}

export function AnfrageTabelle(props: { liste: AnfrageVorgang[]; sicht: Sicht; onOeffnen?: (id: number) => void; kurz?: boolean }) {
  const { liste, sicht, kurz } = props;
  const klickbar = sicht.detailLinks && props.onOeffnen;
  return (
    <div className="tabellen-rahmen">
      <table className="liste">
        <thead>
          <tr>
            <th>Flotte</th>
            {!kurz && <th>Vermittler</th>}
            {!kurz && <th>RD / VD</th>}
            <th>Status</th>
            {!kurz && <th>Eingang</th>}
            <th>Beginn</th>
            {!kurz && sicht.betraege && <th className="r">Angebotspreis</th>}
            {!kurz && sicht.quoten && <th>Grund</th>}
            {!kurz && <th>Nächster Schritt</th>}
          </tr>
        </thead>
        <tbody>
          {liste.map((v) => (
            <tr key={v.id} {...klickZeile(() => props.onOeffnen!(v.id), !!klickbar)}>
              <td>{v.flottenname}<div className="klein leise">{kurz ? v.vermittler : v.rahmenpolice}</div></td>
              {!kurz && <td className="klein">{v.vermittler}</td>}
              {!kurz && <td className="klein">{v.organisation}</td>}
              <td><span className={`status z-${v.amZug.toLowerCase()}`}>{v.status}</span></td>
              {!kurz && <td>{datum(v.eingang)}</td>}
              <td className="nowrap">{datum(v.beginn)}{v.tageBisBeginn !== null && <div className={`klein ${faelligKlasse(v)}`}>{faelligText(v)}</div>}</td>
              {!kurz && sicht.betraege && <td className="r">{euro(v.angebotspreis)}</td>}
              {!kurz && sicht.quoten && <td className="klein">{v.grund}</td>}
              {!kurz && <td className="klein">{v.naechsterSchritt}</td>}
            </tr>
          ))}
          {liste.length === 0 && <tr><td colSpan={9} className="leer">Keine Vorgänge</td></tr>}
        </tbody>
      </table>
    </div>
  );
}

export function faelligText(v: AnfrageVorgang): string {
  const t = v.tageBisBeginn;
  if (t === null) return "";
  if (v.faelligkeit === "ueberfaellig") return t === 0 ? "Beginn heute, Angebot fehlt" : `Beginn seit ${-t} Tagen, Angebot fehlt`;
  if (v.faelligkeit === "vorbei") return t === 0 ? "Beginn heute" : `Beginn seit ${-t} Tagen vorbei`;
  return t === 0 ? "heute" : t === 1 ? "morgen" : `in ${t} Tagen`;
}

export function faelligKlasse(v: AnfrageVorgang): string {
  if (v.faelligkeit === "ueberfaellig") return "rot";
  if (v.faelligkeit === "bald") return "warn-text";
  return "leise";
}

function MassnahmeTabelle(props: { liste: MassnahmeVorgang[]; sicht: Sicht; onOeffnen: (id: number) => void }) {
  const { liste, sicht } = props;
  return (
    <div className="tabellen-rahmen">
      <table className="liste">
        <thead>
          <tr>
            <th>Kunde</th>
            <th>Vermittler</th>
            <th>RD / VD</th>
            <th>Aktion</th>
            <th>Stand</th>
            <th>Frist / Antwort</th>
            {sicht.betraege && <th className="r">Jahresbeitrag</th>}
            {sicht.betraege && <th className="r">Ergebnis</th>}
            {sicht.betraege && <th className="r">Budget</th>}
          </tr>
        </thead>
        <tbody>
          {liste.map((v) => (
            <tr key={v.id} {...klickZeile(() => props.onOeffnen(v.id))} className={sicht.detailLinks ? "klickbar" : ""}>
              <td>{v.kunde}<div className="klein leise">{v.rahmenpolice}</div></td>
              <td className="klein">{v.vermittler}</td>
              <td className="klein">{v.organisation}</td>
              <td className="klein">{v.aktion}</td>
              <td><StandMarke status={v.status} />{v.kuendigung && <span className="marke-klein">Kündigung</span>}</td>
              <td className="klein">
                {v.antwort ?? (v.frist ? <>Frist {datum(v.frist)}{v.tageBisFrist !== null && v.tageBisFrist < 0 && <span className="rot"> · abgelaufen</span>}</> : "")}
              </td>
              {sicht.betraege && <td className="r">{euroRund(v.jbb)}</td>}
              {sicht.betraege && <td className="r">{euroRund(v.gesamtergebnis)}</td>}
              {sicht.betraege && <td className="r">{euroRund(v.budget)}</td>}
            </tr>
          ))}
          {liste.length === 0 && <tr><td colSpan={9} className="leer">Keine Vorgänge</td></tr>}
        </tbody>
      </table>
    </div>
  );
}

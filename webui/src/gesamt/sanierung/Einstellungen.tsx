import { useEffect, useState } from "react";
import { Meldungen } from "../hilfen";
import { fehlerText, holen, senden } from "../schnittstelle";
import { mitJahr } from "./jahrwahl";
import { VertriebsbudgetKarte } from "./Budget";
import type { Einstellungen as Daten, GrundDaten, RegelDaten, RundeDaten } from "./typen";

/** Was sich je Jahr ändert: Fristen, Absender, Gründe-Katalog und Vorlauf für den Bot. */
/** neuesteRunde: höchstes angelegtes Jahr; angelegt: meldet eine neu angelegte Runde an den Bereich. */
export default function Einstellungen({ neuesteRunde, angelegt }: { neuesteRunde?: number; angelegt?: (jahr: number) => void }) {
  const [d, setD] = useState<Daten | null>(null);
  const [runde, setRunde] = useState<RundeDaten | null>(null);
  const [regeln, setRegeln] = useState<RegelDaten[]>([]);
  const [aktion, setAktion] = useState("");
  const [fehler, setFehler] = useState<string | null>(null);
  const [ok, setOk] = useState<string | null>(null);

  function laden() {
    holen<Daten>(mitJahr("/api/sanierung/einstellungen"))
      .then((x) => { setD(x); setRunde(x.runde); setRegeln(x.regeln); setAktion((a) => a || x.aktionen[1]?.wert || ""); })
      .catch((e) => setFehler(fehlerText(e)));
  }
  useEffect(laden, []);

  async function versuch(text: string, f: () => Promise<unknown>) {
    setFehler(null);
    setOk(null);
    try {
      await f();
      setOk(text);
      laden();
    } catch (e) {
      setFehler(fehlerText(e));
    }
  }

  if (!d || !runde) return fehler ? <Meldungen fehler={fehler} /> : <div className="laden">Lade …</div>;
  const gruende = d.gruende.filter((g) => g.aktion === aktion);
  const naechste = Math.max(neuesteRunde ?? runde.jahr, runde.jahr) + 1;
  const zahl = (v: string) => (v === "" ? 0 : Number(v));

  async function grund(g: GrundDaten, aenderung: Partial<GrundDaten>) {
    await versuch("Gespeichert.", () => senden("PUT", `/api/sanierung/einstellungen/gruende/${g.id}`, { ...g, ...aenderung }));
  }

  return (
    <>
      <div className="seitenkopf">
        <h2>Einstellungen {runde.jahr}</h2>
        <span className="luecke" />
        <button onClick={() => versuch(`Aktionsrunde ${naechste} angelegt.`, async () => {
          await senden("POST", "/api/sanierung/einstellungen/jahr", { jahr: naechste });
          angelegt?.(naechste);
        })}>
          Aktionsrunde {naechste} anlegen
        </button>
      </div>
      <Meldungen fehler={fehler} />
      {ok && <div className="hinweis ok">{ok}</div>}

      <section className="karte">
        <h3>Aktionsrunde</h3>
        <div className="eraster">
          <label className="efeld breit"><span>Bezeichnung</span><input value={runde.bezeichnung} onChange={(e) => setRunde({ ...runde, bezeichnung: e.target.value })} /></label>
          <label className="efeld"><span>Basis Mehrbeitrag</span>
            <select value={runde.beitragsbasis} onChange={(e) => setRunde({ ...runde, beitragsbasis: e.target.value })}>
              <option value="JBB">Jahresbruttobeitrag</option>
              <option value="VERDIENTER_BEITRAG">Verdienter Beitrag</option>
            </select>
          </label>
          <label className="efeld"><span>Hauptfälligkeit im laufenden Jahr ab Monat</span><input type="number" min={1} max={12} value={runde.hfStichmonat} onChange={(e) => setRunde({ ...runde, hfStichmonat: zahl(e.target.value) })} /></label>
          <label className="efeld"><span>Rückmeldefrist (Tage)</span><input type="number" min={1} value={runde.rueckmeldefristTage} onChange={(e) => setRunde({ ...runde, rueckmeldefristTage: zahl(e.target.value) })} /></label>
          <label className="efeld"><span>Frist nach Erinnerung (Tage)</span><input type="number" min={1} value={runde.erinnerungsfristTage} onChange={(e) => setRunde({ ...runde, erinnerungsfristTage: zahl(e.target.value) })} /></label>
          <label className="efeld breit"><span>Rückmelde-Postfach (leer = Standard)</span><input value={runde.rueckmeldeAdresse ?? ""} onChange={(e) => setRunde({ ...runde, rueckmeldeAdresse: e.target.value })} /></label>
          <label className="efeld breit"><span>Absender (leer = Standard)</span><input value={runde.absender ?? ""} onChange={(e) => setRunde({ ...runde, absender: e.target.value })} /></label>
        </div>
        <div className="knoepfe links"><button className="haupt" onClick={() => versuch("Aktionsrunde gespeichert.", () => senden("PUT", "/api/sanierung/einstellungen/runde", runde))}>Speichern</button></div>
      </section>

      <VertriebsbudgetKarte jahr={runde.jahr} />

      <section className="karte">
        <div className="karte-kopf">
          <h3>Gründe je Aktion</h3>
          <select value={aktion} onChange={(e) => setAktion(e.target.value)}>
            {d.aktionen.map((a) => <option key={a.wert} value={a.wert}>{a.text}</option>)}
          </select>
        </div>
        <p className="klein leise">Die Texte bleiben wie im bisherigen Katalog (der Host erwartet sie so). Gesteuert wird über die Merkmale.</p>
        <table className="liste">
          <thead><tr><th>Bereich</th><th>Grund</th><th>Standard</th><th>Nicht an den Bot</th><th>Zuschlag Pflicht</th><th>Aktiv</th></tr></thead>
          <tbody>
            {gruende.map((g) => (
              <tr key={g.id} className={g.aktiv ? "" : "verworfen"}>
                <td className="klein">{g.bereich}{g.nein ? " (nein)" : ""}</td>
                <td>{g.text}{g.kuendigung !== "KEINE" && <span className="marke-klein">Kündigung</span>}</td>
                <td><input type="checkbox" checked={g.standard} onChange={(e) => grund(g, { standard: e.target.checked })} /></td>
                <td><input type="checkbox" checked={g.keinBotExport} onChange={(e) => grund(g, { keinBotExport: e.target.checked })} /></td>
                <td><input type="checkbox" checked={g.zuschlagPflicht} onChange={(e) => grund(g, { zuschlagPflicht: e.target.checked })} /></td>
                <td><input type="checkbox" checked={g.aktiv} onChange={(e) => grund(g, { aktiv: e.target.checked })} /></td>
              </tr>
            ))}
            {gruende.length === 0 && <tr><td colSpan={6} className="leer">Für diese Aktion gibt es keine Gründe.</td></tr>}
          </tbody>
        </table>
      </section>

      <section className="karte">
        <h3>Vorlauf für Bot Sandra</h3>
        <p className="klein leise">Eine Maßnahme geht frühestens so viele Tage vor „Umsetzung zum“ an den Bot. Kündigungen gehen sofort. Ohne aktive Regel gibt es keinen Vorlauf.</p>
        <table className="liste">
          <thead><tr><th>Aktion</th><th>Tage vorher</th><th>Regel aktiv</th></tr></thead>
          <tbody>
            {regeln.map((r, i) => (
              <tr key={r.aktion}>
                <td>{r.aktionText}</td>
                <td><input type="number" min={0} value={r.tageVorUmsetzung ?? ""} onChange={(e) => setRegeln(regeln.map((x, j) => j === i ? { ...x, tageVorUmsetzung: e.target.value === "" ? null : Number(e.target.value) } : x))} /></td>
                <td><input type="checkbox" checked={r.aktiv} onChange={(e) => setRegeln(regeln.map((x, j) => j === i ? { ...x, aktiv: e.target.checked } : x))} /></td>
              </tr>
            ))}
          </tbody>
        </table>
        <div className="knoepfe links"><button className="haupt" onClick={() => versuch("Regeln gespeichert.", () => senden("PUT", "/api/sanierung/einstellungen/regeln", regeln))}>Speichern</button></div>
      </section>
    </>
  );
}

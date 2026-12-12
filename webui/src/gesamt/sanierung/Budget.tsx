import { useEffect, useState } from "react";
import { euro, zahlLesen } from "../../format";
import { datum, Meldungen } from "../hilfen";
import { fehlerText, holen, senden } from "../schnittstelle";

interface Wahl { name: string; bezeichnung: string }

interface BudgetSicht {
  id: number; jahr: number; art: string; artText: string; organisationseinheit: string | null;
  vertriebsweg: string | null; vertriebswegText: string | null; betrag: number; bemerkung: string | null; version: number;
}

interface BudgetListe { jahr: number; budgets: BudgetSicht[]; organisationen: string[]; arten: Wahl[]; vertriebswege: Wahl[] }

const NEU = { art: "RD_VD", organisationseinheit: "", vertriebsweg: "MAKLER", betrag: "", bemerkung: "" };

/** Budgetrahmen je Jahr: RD-/VD-Budget und Budget Direktionsbeauftragter (wie AdminVertriebsbudget in Access). */
export function VertriebsbudgetKarte({ jahr }: { jahr: number }) {
  const [l, setL] = useState<BudgetListe | null>(null);
  const [neu, setNeu] = useState({ ...NEU });
  const [fehler, setFehler] = useState<string | null>(null);
  const [aendern, setAendern] = useState<Record<number, string>>({});

  const laden = () => holen<BudgetListe>(`/api/sanierung/budget?jahr=${jahr}`).then(setL).catch((e) => setFehler(fehlerText(e)));
  useEffect(() => { laden(); }, [jahr]); // eslint-disable-line react-hooks/exhaustive-deps

  async function versuch(f: () => Promise<unknown>) {
    setFehler(null);
    try {
      await f();
      await laden();
      return true;
    } catch (e) {
      setFehler(fehlerText(e));
      return false;
    }
  }

  if (!l) return null;
  const summe = l.budgets.reduce((s, b) => s + b.betrag, 0);

  return (
    <section className="karte">
      <div className="karte-kopf">
        <h3>Vertriebsbudget {jahr}</h3>
        <span className="klein leise">zusammen {euro(summe)}</span>
      </div>
      <p className="klein leise">Rahmen für die Kennzahl „Budget und Verwendung“. Die Verwendung wird je Maßnahme erfasst.</p>
      <Meldungen fehler={fehler} />
      <table className="liste">
        <thead><tr><th>Budget</th><th>RD / VD bzw. Vertriebsweg</th><th className="r">Betrag</th><th>Bemerkung</th><th /></tr></thead>
        <tbody>
          {l.budgets.map((b) => (
            <tr key={b.id}>
              <td>{b.artText}</td>
              <td>{b.art === "RD_VD" ? b.organisationseinheit : b.vertriebswegText}</td>
              <td className="r">
                <input className="zahl" value={aendern[b.id] ?? String(b.betrag).replace(".", ",")}
                  onChange={(e) => setAendern({ ...aendern, [b.id]: e.target.value })}
                  onBlur={async () => {
                    const v = aendern[b.id];
                    if (v === undefined) return;
                    const ok = await versuch(() => senden("PUT", `/api/sanierung/budget/${b.id}`, { ...b, art: b.art, betrag: zahlLesen(v), version: b.version }));
                    if (ok) setAendern(({ [b.id]: _, ...rest }) => rest);
                  }} />
              </td>
              <td className="klein">{b.bemerkung}</td>
              <td className="aktionen"><button onClick={() => versuch(() => senden("DELETE", `/api/sanierung/budget/${b.id}`))}>Entfernen</button></td>
            </tr>
          ))}
          {l.budgets.length === 0 && <tr><td colSpan={5} className="leer">Für {jahr} ist noch kein Budget hinterlegt.</td></tr>}
          <tr>
            <td>
              <select value={neu.art} onChange={(e) => setNeu({ ...neu, art: e.target.value })}>
                {l.arten.map((a) => <option key={a.name} value={a.name}>{a.bezeichnung}</option>)}
              </select>
            </td>
            <td>
              {neu.art === "RD_VD" ? (
                <>
                  <input list="budget-oe" placeholder="RD / VD" value={neu.organisationseinheit} onChange={(e) => setNeu({ ...neu, organisationseinheit: e.target.value })} />
                  <datalist id="budget-oe">{l.organisationen.map((o) => <option key={o} value={o} />)}</datalist>
                </>
              ) : (
                <select value={neu.vertriebsweg} onChange={(e) => setNeu({ ...neu, vertriebsweg: e.target.value })}>
                  {l.vertriebswege.map((w) => <option key={w.name} value={w.name}>{w.bezeichnung}</option>)}
                </select>
              )}
            </td>
            <td className="r"><input className="zahl" placeholder="0" value={neu.betrag} onChange={(e) => setNeu({ ...neu, betrag: e.target.value })} /></td>
            <td><input placeholder="optional" value={neu.bemerkung} onChange={(e) => setNeu({ ...neu, bemerkung: e.target.value })} /></td>
            <td className="aktionen">
              <button onClick={async () => {
                const ok = await versuch(() => senden("POST", "/api/sanierung/budget", {
                  jahr, art: neu.art, betrag: zahlLesen(neu.betrag), bemerkung: neu.bemerkung || null,
                  organisationseinheit: neu.art === "RD_VD" ? neu.organisationseinheit : null,
                  vertriebsweg: neu.art === "RD_VD" ? null : neu.vertriebsweg,
                }));
                if (ok) setNeu({ ...NEU });
              }}>Hinzufügen</button>
            </td>
          </tr>
        </tbody>
      </table>
    </section>
  );
}

interface Eintrag { id: number; art?: string; artText?: string; grund?: string; grundText?: string; betrag: number; bemerkung: string | null; erfasstAm: string; erfasstVon: string }

interface MassnahmeBudget {
  massnahmeId: number; erwartung: number | null; gesamtergebnis: number | null; abweichung: number | null;
  verwendungen: Eintrag[]; abweichungen: Eintrag[]; budgetarten: Wahl[]; gruende: Wahl[];
}

/** Je Maßnahme: eingesetztes Budget und Begründung einer Abweichung vom erwarteten Ergebnis. */
export function MassnahmeBudgetKarte({ id }: { id: number }) {
  const [d, setD] = useState<MassnahmeBudget | null>(null);
  const [fehler, setFehler] = useState<string | null>(null);
  const [v, setV] = useState({ art: "RD_VD", betrag: "", bemerkung: "" });
  const [a, setA] = useState({ grund: "", betrag: "", bemerkung: "" });

  const laden = () => holen<MassnahmeBudget>(`/api/sanierung/massnahmen/${id}/budget`).then(setD).catch((e) => setFehler(fehlerText(e)));
  useEffect(() => { laden(); }, [id]); // eslint-disable-line react-hooks/exhaustive-deps

  async function versuch(f: () => Promise<unknown>) {
    setFehler(null);
    try {
      await f();
      await laden();
      return true;
    } catch (e) {
      setFehler(fehlerText(e));
      return false;
    }
  }

  if (!d) return fehler ? <Meldungen fehler={fehler} /> : null;
  const abw = d.abweichung;

  return (
    <section className="karte">
      <h3>Budget und Abweichung</h3>
      <p className="klein">
        Erwartung der Sparte {d.erwartung === null ? <span className="leise">nicht hinterlegt</span> : euro(d.erwartung)}
        {" · "}Gesamtergebnis {euro(d.gesamtergebnis ?? 0)}
        {abw !== null && Math.abs(abw) > 0.01 && <> · Abweichung <b className={abw < 0 ? "rot" : "gruen"}>{euro(abw)}</b></>}
      </p>
      <Meldungen fehler={fehler} />

      <h4 className="verlauf-titel">Eingesetztes Budget</h4>
      <table className="liste">
        <tbody>
          {d.verwendungen.map((x) => (
            <tr key={x.id}>
              <td>{x.artText}</td><td className="r">{euro(x.betrag)}</td><td className="klein">{x.bemerkung}</td>
              <td className="klein leise">{datum(x.erfasstAm)} {x.erfasstVon}</td>
              <td className="aktionen"><button onClick={() => versuch(() => senden("DELETE", `/api/sanierung/massnahmen/${id}/budget/${x.id}`))}>Entfernen</button></td>
            </tr>
          ))}
          <tr>
            <td><select value={v.art} onChange={(e) => setV({ ...v, art: e.target.value })}>{d.budgetarten.map((b) => <option key={b.name} value={b.name}>{b.bezeichnung}</option>)}</select></td>
            <td className="r"><input className="zahl" placeholder="Betrag" value={v.betrag} onChange={(e) => setV({ ...v, betrag: e.target.value })} /></td>
            <td><input placeholder="Bemerkung" value={v.bemerkung} onChange={(e) => setV({ ...v, bemerkung: e.target.value })} /></td>
            <td />
            <td className="aktionen"><button onClick={async () => {
              if (await versuch(() => senden("POST", `/api/sanierung/massnahmen/${id}/budget`, { art: v.art, betrag: zahlLesen(v.betrag), bemerkung: v.bemerkung || null }))) setV({ ...v, betrag: "", bemerkung: "" });
            }}>Erfassen</button></td>
          </tr>
        </tbody>
      </table>

      <h4 className="verlauf-titel">Begründung der Abweichung</h4>
      <table className="liste">
        <tbody>
          {d.abweichungen.map((x) => (
            <tr key={x.id}>
              <td>{x.grundText}</td><td className="r">{euro(x.betrag)}</td><td className="klein">{x.bemerkung}</td>
              <td className="klein leise">{datum(x.erfasstAm)} {x.erfasstVon}</td>
              <td className="aktionen"><button onClick={() => versuch(() => senden("DELETE", `/api/sanierung/massnahmen/${id}/abweichungen/${x.id}`))}>Entfernen</button></td>
            </tr>
          ))}
          <tr>
            <td>
              <select value={a.grund} onChange={(e) => setA({ ...a, grund: e.target.value })}>
                <option value="">– Grund wählen –</option>
                {d.gruende.map((g) => <option key={g.name} value={g.name}>{g.bezeichnung}</option>)}
              </select>
            </td>
            <td className="r"><input className="zahl" placeholder="Betrag" value={a.betrag} onChange={(e) => setA({ ...a, betrag: e.target.value })} /></td>
            <td><input placeholder="Bemerkung" value={a.bemerkung} onChange={(e) => setA({ ...a, bemerkung: e.target.value })} /></td>
            <td />
            <td className="aktionen"><button disabled={!a.grund} onClick={async () => {
              if (await versuch(() => senden("POST", `/api/sanierung/massnahmen/${id}/abweichungen`, { grund: a.grund, betrag: zahlLesen(a.betrag), bemerkung: a.bemerkung || null }))) setA({ grund: "", betrag: "", bemerkung: "" });
            }}>Erfassen</button></td>
          </tr>
        </tbody>
      </table>
    </section>
  );
}

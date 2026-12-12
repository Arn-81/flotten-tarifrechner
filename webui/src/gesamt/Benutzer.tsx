import { useEffect, useState } from "react";
import type { Rolle } from "../types";
import { Feld, Meldungen } from "./hilfen";
import { AppFehler, fehlerText, holen, senden } from "./schnittstelle";
import type { BenutzerSicht, Vermittler } from "./typen";

const LEER: BenutzerSicht = {
  id: null, kennung: "", name: "", email: null, telefon: null, tarifrolle: "underwriter", organisationseinheit: null,
  aktiv: true, rollen: ["LESEN"], version: null, passwort: null, vermittlerId: null,
};

/** Benutzer und Rollen (nur ADMIN). Später kommt die Anmeldung aus dem Firmen-Login; Rollen bleiben hier. */
export default function BenutzerSeite() {
  const [liste, setListe] = useState<BenutzerSicht[]>([]);
  const [rollen, setRollen] = useState<{ name: string; beschreibung: string }[]>([]);
  const [tarifrollen, setTarifrollen] = useState<{ name: string; rolle: Rolle }[]>([]);
  const [form, setForm] = useState<BenutzerSicht | null>(null);
  const [vermittler, setVermittler] = useState<Vermittler[]>([]);
  const [fehler, setFehler] = useState<{ text: string; meldungen: string[] } | null>(null);
  const laden = () => holen<BenutzerSicht[]>("/api/benutzer").then(setListe);
  useEffect(() => {
    laden();
    holen<{ name: string; beschreibung: string }[]>("/api/benutzer/rollen").then(setRollen);
    holen<{ name: string; rolle: Rolle }[]>("/api/tarifrollen").then(setTarifrollen).catch(() => setTarifrollen([]));
    holen<Vermittler[]>("/api/stammdaten/vermittler").then(setVermittler).catch(() => setVermittler([]));
  }, []);

  async function speichern() {
    if (!form) return;
    try {
      await senden(form.id ? "PUT" : "POST", form.id ? `/api/benutzer/${form.id}` : "/api/benutzer", form);
      setForm(null);
      setFehler(null);
      laden();
    } catch (e) {
      setFehler({ text: fehlerText(e), meldungen: e instanceof AppFehler ? e.meldungen : [] });
    }
  }
  const set = (f: keyof BenutzerSicht) => (v: unknown) => setForm({ ...form!, [f]: v });

  return (
    <>
      <div className="seitenkopf">
        <h2>Benutzer</h2>
        <span className="luecke" />
        {!form && <button className="haupt" onClick={() => setForm({ ...LEER })}>Neuer Benutzer</button>}
      </div>
      {form && (
        <section className="karte">
          <h3>{form.id ? `Benutzer ${form.kennung}` : "Neuer Benutzer"}</h3>
          <div className="eraster">
            <Feld label="Kennung (User-ID)" pflicht wert={form.kennung} onChange={form.id ? undefined : set("kennung")} />
            <Feld label="Name" pflicht breit wert={form.name} onChange={set("name")} />
            <Feld label="Mail (Signatur)" breit wert={form.email} onChange={set("email")} />
            <Feld label="Telefon (Signatur)" wert={form.telefon} onChange={set("telefon")} />
            <label className="efeld breit">
              <span>Rolle im Tarifrechner</span>
              <select value={form.tarifrolle} onChange={(e) => set("tarifrolle")(e.target.value)}>
                {tarifrollen.map((t) => <option key={t.name} value={t.name}>{t.rolle.bezeichnung}</option>)}
              </select>
            </label>
            <Feld label={form.id ? "Neues Passwort (leer = unverändert)" : "Passwort"} typ="password" pflicht={!form.id} wert={form.passwort ?? ""} onChange={set("passwort")} />
            <label className="efeld breit">
              <span>RD / VD {form.rollen.includes("FUEHRUNG") && <b className="pflicht">*</b>}</span>
              <input list="organisationseinheiten" value={form.organisationseinheit ?? ""} onChange={(e) => set("organisationseinheit")(e.target.value || null)} />
              <datalist id="organisationseinheiten">
                {[...new Set(vermittler.map((v) => v.organisationseinheit).filter(Boolean))].sort().map((o) => <option key={o!} value={o!} />)}
              </datalist>
              <small>Führungskräfte sehen nur die Kennzahlen dieser RD/VD.</small>
            </label>
            {form.rollen.includes("AGENTUR") && (
              <label className="efeld breit">
                <span>Agentur / Vermittler <b className="pflicht">*</b></span>
                <select value={form.vermittlerId ?? ""} onChange={(e) => set("vermittlerId")(e.target.value ? Number(e.target.value) : null)}>
                  <option value="">– bitte wählen –</option>
                  {vermittler.map((v) => <option key={v.id!} value={v.id!}>{v.name} ({v.vermittlerNr})</option>)}
                </select>
                <small>Die Agentur sieht nur die Anfragen und Sanierungsfälle dieses Vermittlers.</small>
              </label>
            )}
            <label className="efeld"><span>aktiv</span><input type="checkbox" checked={form.aktiv} onChange={(e) => set("aktiv")(e.target.checked)} /></label>
            <div className="efeld voll">
              <span>Rollen in der Anwendung</span>
              {rollen.map((r) => (
                <label key={r.name} className="haken">
                  <input type="checkbox" checked={form.rollen.includes(r.name)}
                    onChange={(e) => set("rollen")(e.target.checked ? [...form.rollen, r.name] : form.rollen.filter((x) => x !== r.name))} />
                  <b>{r.name}</b> – {r.beschreibung}
                </label>
              ))}
            </div>
          </div>
          <Meldungen fehler={fehler?.text ?? null} meldungen={fehler?.meldungen} />
          <div className="knoepfe">
            <button onClick={() => { setForm(null); setFehler(null); }}>Abbrechen</button>
            <button className="haupt" onClick={speichern}>Speichern</button>
          </div>
        </section>
      )}
      <div className="tabelle-rahmen">
        <table className="liste">
          <thead><tr><th>Kennung</th><th>Name</th><th>Tarifrolle</th><th>Rollen</th><th>RD / VD</th><th>Mail</th><th>aktiv</th></tr></thead>
          <tbody>
            {liste.map((b) => (
              <tr key={b.id!} className="klickbar" onClick={() => setForm({ ...b, passwort: null })}>
                <td>{b.kennung}</td><td>{b.name}</td><td>{b.tarifrolle}</td><td>{b.rollen.join(", ")}</td><td>{b.organisationseinheit}</td><td>{b.email}</td><td>{b.aktiv ? "ja" : "nein"}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  );
}

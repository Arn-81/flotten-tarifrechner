import { useEffect, useState } from "react";
import { datum, Feld, Meldungen, useWerteliste } from "./hilfen";
import { AppFehler, fehlerText, holen, senden } from "./schnittstelle";
import type { Rahmenvertrag, Sitzung, Vermittler } from "./typen";

const LEERER_VERMITTLER: Vermittler = {
  id: null, vermittlerNr: "", name: "", vertriebsweg: "MAKLER", organisationseinheit: null, servicebereich: null,
  inkassoart: null, maklersammelnummer: null, betreuer: null, anrede: null, email: null, emailCc: null,
  gueltigVon: null, gueltigBis: null, aktiv: true, version: null,
};

const LEERER_VERTRAG: Rahmenvertrag = {
  id: null, rahmenpolice: "", kundeName: "", kundenNr: null, vermittlerId: null, vermittlerNr: null, branche: null,
  status: "ANGEBOT", beginn: null, storno: null, hauptfaelligkeit: null, ibapKlausel: false, tarifart: null,
  anzahlRisiken: null, version: null,
};

export default function Stammdaten({ sitzung }: { sitzung: Sitzung }) {
  const [reiter, setReiter] = useState<"vermittler" | "vertraege">("vermittler");
  return (
    <>
      <div className="seitenkopf">
        <h2>Stammdaten</h2>
        <div className="reiter">
          <button className={reiter === "vermittler" ? "aktiv" : ""} onClick={() => setReiter("vermittler")}>Vermittler</button>
          <button className={reiter === "vertraege" ? "aktiv" : ""} onClick={() => setReiter("vertraege")}>Rahmenverträge</button>
        </div>
      </div>
      {reiter === "vermittler" ? <VermittlerListe pflegen={sitzung.rollen.includes("STAMMDATEN")} /> : <VertragsListe pflegen={sitzung.rollen.includes("STAMMDATEN")} />}
    </>
  );
}

function VermittlerListe({ pflegen }: { pflegen: boolean }) {
  const [liste, setListe] = useState<Vermittler[]>([]);
  const [suche, setSuche] = useState("");
  const [form, setForm] = useState<Vermittler | null>(null);
  const [fehler, setFehler] = useState<{ text: string; meldungen: string[] } | null>(null);
  const oes = useWerteliste("ORGANISATIONSEINHEIT");
  const sbs = useWerteliste("SERVICEBEREICH");
  const laden = () => holen<Vermittler[]>(`/api/stammdaten/vermittler?suche=${encodeURIComponent(suche)}`).then(setListe);
  useEffect(() => {
    laden();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [suche]);

  async function speichern() {
    if (!form) return;
    try {
      await senden(form.id ? "PUT" : "POST", form.id ? `/api/stammdaten/vermittler/${form.id}` : "/api/stammdaten/vermittler", form);
      setForm(null);
      setFehler(null);
      laden();
    } catch (e) {
      setFehler({ text: fehlerText(e), meldungen: e instanceof AppFehler ? e.meldungen : [] });
    }
  }
  const set = (f: keyof Vermittler) => (v: unknown) => setForm({ ...form!, [f]: v });

  return (
    <>
      <div className="seitenkopf">
        <input placeholder="Suche: Nummer oder Name" value={suche} onChange={(e) => setSuche(e.target.value)} />
        <span className="luecke" />
        {pflegen && !form && <button className="haupt" onClick={() => setForm({ ...LEERER_VERMITTLER })}>Neuer Vermittler</button>}
      </div>
      {form && (
        <section className="karte">
          <h3>{form.id ? `Vermittler ${form.vermittlerNr}` : "Neuer Vermittler"}</h3>
          <div className="eraster">
            <Feld label="Vermittlernummer" pflicht wert={form.vermittlerNr} platzhalter="xxxx-xxxx-x" onChange={set("vermittlerNr")} />
            <Feld label="Name" pflicht breit wert={form.name} onChange={set("name")} />
            <label className="efeld">
              <span>Vertriebsweg</span>
              <select value={form.vertriebsweg} onChange={(e) => set("vertriebsweg")(e.target.value)}>
                <option value="MAKLER">Makler</option>
                <option value="AUSSENDIENST">Außendienst / Agentur (AO)</option>
                <option value="SONSTIGE">Sonstige</option>
              </select>
            </label>
            <Feld label="VD / RD" wert={form.organisationseinheit} liste="oes" onChange={set("organisationseinheit")} />
            <datalist id="oes">{oes.map((o) => <option key={o} value={o} />)}</datalist>
            <Feld label="Servicebereich" wert={form.servicebereich} liste="sbs" onChange={set("servicebereich")} />
            <datalist id="sbs">{sbs.map((o) => <option key={o} value={o} />)}</datalist>
            <Feld label="Inkassoart" wert={form.inkassoart} onChange={set("inkassoart")} />
            <Feld label="Maklersammelnummer" wert={form.maklersammelnummer} onChange={set("maklersammelnummer")} />
            <Feld label="Betreuer" wert={form.betreuer} onChange={set("betreuer")} />
            <Feld label="Mailadresse" breit wert={form.email} onChange={set("email")} />
            <Feld label="CC (mit ; trennen)" breit wert={form.emailCc} onChange={set("emailCc")} />
            <Feld label="Abweichende Anrede" breit wert={form.anrede} onChange={set("anrede")} />
            <Feld label="gültig von" typ="date" wert={form.gueltigVon} onChange={set("gueltigVon")} />
            <Feld label="gültig bis" typ="date" wert={form.gueltigBis} onChange={set("gueltigBis")} />
            <label className="efeld"><span>aktiv</span><input type="checkbox" checked={form.aktiv} onChange={(e) => set("aktiv")(e.target.checked)} /></label>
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
          <thead><tr><th>Nummer</th><th>Name</th><th>Vertriebsweg</th><th>VD/RD</th><th>Servicebereich</th><th>Mail</th><th>aktiv</th></tr></thead>
          <tbody>
            {liste.map((v) => (
              <tr key={v.id!} className={pflegen ? "klickbar" : ""} onClick={() => pflegen && setForm(v)}>
                <td>{v.vermittlerNr}</td><td>{v.name}</td>
                <td>{v.vertriebsweg === "MAKLER" ? "Makler" : v.vertriebsweg === "AUSSENDIENST" ? "Außendienst" : "Sonstige"}</td>
                <td>{v.organisationseinheit}</td><td>{v.servicebereich}</td><td>{v.email}</td><td>{v.aktiv ? "ja" : "nein"}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  );
}

function VertragsListe({ pflegen }: { pflegen: boolean }) {
  const [liste, setListe] = useState<Rahmenvertrag[]>([]);
  const [vermittler, setVermittler] = useState<Vermittler[]>([]);
  const [suche, setSuche] = useState("");
  const [form, setForm] = useState<Rahmenvertrag | null>(null);
  const [fehler, setFehler] = useState<{ text: string; meldungen: string[] } | null>(null);
  const branchen = useWerteliste("BRANCHE");
  const laden = () => holen<Rahmenvertrag[]>(`/api/stammdaten/rahmenvertraege?suche=${encodeURIComponent(suche)}`).then(setListe);
  useEffect(() => {
    laden();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [suche]);
  useEffect(() => {
    holen<Vermittler[]>("/api/stammdaten/vermittler").then(setVermittler);
  }, []);

  async function speichern() {
    if (!form) return;
    try {
      await senden(form.id ? "PUT" : "POST", form.id ? `/api/stammdaten/rahmenvertraege/${form.id}` : "/api/stammdaten/rahmenvertraege", form);
      setForm(null);
      setFehler(null);
      laden();
    } catch (e) {
      setFehler({ text: fehlerText(e), meldungen: e instanceof AppFehler ? e.meldungen : [] });
    }
  }
  const set = (f: keyof Rahmenvertrag) => (v: unknown) => setForm({ ...form!, [f]: v });

  return (
    <>
      <div className="seitenkopf">
        <input placeholder="Suche: Rahmenpolice oder Kunde" value={suche} onChange={(e) => setSuche(e.target.value)} />
        <span className="luecke" />
        {pflegen && !form && <button className="haupt" onClick={() => setForm({ ...LEERER_VERTRAG })}>Neuer Rahmenvertrag</button>}
      </div>
      {form && (
        <section className="karte">
          <h3>{form.id ? `Rahmenvertrag ${form.rahmenpolice}` : "Neuer Rahmenvertrag"}</h3>
          <div className="eraster">
            <Feld label="Rahmenpolice" pflicht wert={form.rahmenpolice} platzhalter="40-nnnnnnn-nn" onChange={set("rahmenpolice")} />
            <Feld label="Kunde" pflicht breit wert={form.kundeName} onChange={set("kundeName")} />
            <Feld label="Kundennummer" wert={form.kundenNr} onChange={set("kundenNr")} />
            <label className="efeld breit">
              <span>Vermittler</span>
              <select value={form.vermittlerId ?? ""} onChange={(e) => set("vermittlerId")(e.target.value ? Number(e.target.value) : null)}>
                <option value="">–</option>
                {vermittler.map((v) => <option key={v.id!} value={v.id!}>{v.vermittlerNr} · {v.name}</option>)}
              </select>
            </label>
            <label className="efeld">
              <span>Branche</span>
              <select value={form.branche ?? ""} onChange={(e) => set("branche")(e.target.value || null)}>
                <option value="">–</option>
                {branchen.map((b) => <option key={b}>{b}</option>)}
              </select>
            </label>
            <label className="efeld">
              <span>Vertragsstand</span>
              <select value={form.status ?? "ANGEBOT"} onChange={(e) => set("status")(e.target.value)}>
                <option value="ANGEBOT">im Angebot (noch kein Vertrag)</option><option value="AKTIV">Vertrag aktiv</option><option value="STORNIERT">storniert</option>
              </select>
            </label>
            <Feld label="Beginn" typ="date" wert={form.beginn} onChange={set("beginn")} />
            <Feld label="Storno" typ="date" wert={form.storno} onChange={set("storno")} />
            <Feld label="Hauptfälligkeit (TT.MM)" wert={form.hauptfaelligkeit} onChange={set("hauptfaelligkeit")} />
            <Feld label="Tarifart" wert={form.tarifart} onChange={set("tarifart")} />
            <label className="efeld"><span>iBAP-Klausel</span><input type="checkbox" checked={form.ibapKlausel} onChange={(e) => set("ibapKlausel")(e.target.checked)} /></label>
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
          <thead><tr><th>Rahmenpolice</th><th>Kunde</th><th>Vermittler</th><th>Branche</th><th>Vertragsstand</th><th>Beginn</th><th>iBAP</th></tr></thead>
          <tbody>
            {liste.map((r) => (
              <tr key={r.id!} className={pflegen ? "klickbar" : ""} onClick={() => pflegen && setForm(r)}>
                <td>{r.rahmenpolice}</td><td>{r.kundeName}</td><td>{r.vermittlerNr}</td><td>{r.branche}</td><td>{({ ANGEBOT: "im Angebot", AKTIV: "Vertrag aktiv", STORNIERT: "storniert" } as Record<string, string>)[r.status ?? ""] ?? r.status}</td>
                <td>{datum(r.beginn)}</td><td>{r.ibapKlausel ? "ja" : ""}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  );
}

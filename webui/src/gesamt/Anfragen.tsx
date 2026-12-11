import { useEffect, useState } from "react";
import { euro } from "../format";
import AnfrageFormular, { LEERE_ANFRAGE } from "./AnfrageFormular";
import { datum, Meldungen } from "./hilfen";
import { AppFehler, fehlerText, holen, senden } from "./schnittstelle";
import { gehe } from "./Shell";
import { Legende, StatusMarke } from "./StatusBereich";
import type { AnfrageDaten, AnfrageDetail, AnfrageZeile, Phase, Sitzung } from "./typen";

const PHASEN: { wert: Phase | ""; text: string }[] = [
  { wert: "", text: "Alle" },
  { wert: "EINGANG", text: "Eingang" },
  { wert: "KLAEREN", text: "Daten klären" },
  { wert: "ABGEGEBEN", text: "Angebot abgegeben" },
  { wert: "ERGEBNIS", text: "Ergebnis" },
];

export default function Anfragen({ sitzung, neu: neuStart }: { sitzung: Sitzung; neu?: boolean }) {
  const [zeilen, setZeilen] = useState<AnfrageZeile[] | null>(null);
  const [phase, setPhase] = useState<Phase | "">("");
  const [suche, setSuche] = useState("");
  const [neu, setNeu] = useState<AnfrageDaten | null>(neuStart && sitzung.rollen.includes("SACHBEARBEITUNG") ? { ...LEERE_ANFRAGE } : null);
  const [fehler, setFehler] = useState<{ text: string; meldungen: string[] } | null>(null);
  const schreiben = sitzung.rollen.includes("SACHBEARBEITUNG");

  useEffect(() => {
    const t = setTimeout(() => {
      const q = new URLSearchParams();
      if (suche.trim()) q.set("suche", suche.trim());
      holen<AnfrageZeile[]>(`/api/anfragen?${q}`).then(setZeilen).catch((e) => setFehler({ text: fehlerText(e), meldungen: [] }));
    }, 200);
    return () => clearTimeout(t);
  }, [suche]);

  async function anlegen() {
    if (!neu) return;
    setFehler(null);
    try {
      const a = await senden<AnfrageDetail>("POST", "/api/anfragen", neu);
      gehe(`anfragen/${a.id}`);
    } catch (e) {
      setFehler({ text: fehlerText(e), meldungen: e instanceof AppFehler ? e.meldungen : [] });
    }
  }

  return (
    <>
      <div className="seitenkopf">
        <h2>Anfragen</h2>
        <input placeholder="Suche: Rahmenpolice, Flotte, Vermittler" value={suche} onChange={(e) => setSuche(e.target.value)} size={36} />
        <span className="luecke" />
        {schreiben && !neu && <button className="haupt" onClick={() => setNeu({ ...LEERE_ANFRAGE })}>Neue Anfrage</button>}
      </div>

      {neu && (
        <section className="karte">
          <h3>Neue Anfrage</h3>
          <AnfrageFormular daten={neu} onChange={setNeu} neu />
          <Meldungen fehler={fehler?.text ?? null} meldungen={fehler?.meldungen} />
          <div className="knoepfe">
            <button onClick={() => { setNeu(null); setFehler(null); }}>Abbrechen</button>
            <button className="haupt" onClick={anlegen}>Anlegen</button>
          </div>
        </section>
      )}
      {!neu && <Meldungen fehler={fehler?.text ?? null} />}

      <div className="filterleiste">
        {PHASEN.map((p) => (
          <button key={p.wert} className={`chip ${phase === p.wert ? "aktiv" : ""}`} onClick={() => setPhase(p.wert)}>
            {p.text} <span className="anzahl">{(zeilen ?? []).filter((z) => !p.wert || z.status.phase === p.wert).length}</span>
          </button>
        ))}
        <span className="luecke" />
        <Legende />
      </div>

      <div className="tabelle-rahmen">
        <table className="liste">
          <thead>
            <tr>
              <th>Nr.</th><th>Eingang</th><th>Rahmenpolice</th><th>Flotte</th><th>Vermittler</th><th>Status</th>
              <th>Beginn</th><th className="r">Risiken</th><th className="r">Angebotspreis</th><th>Zuständig</th>
            </tr>
          </thead>
          <tbody>
            {zeilen?.filter((z) => !phase || z.status.phase === phase).map((z) => (
              <tr key={z.id} className="klickbar" onClick={() => gehe(`anfragen/${z.id}`)}>
                <td>{z.id}</td>
                <td>{datum(z.eingangsdatum)}</td>
                <td>{z.rahmenpolice}</td>
                <td>{z.flottenname}</td>
                <td>{z.vermittlerNr ? `${z.vermittlerNr} · ${z.vermittlerName}` : ""}</td>
                <td><StatusMarke status={z.status} seit={z.statusSeit} /></td>
                <td>{datum(z.versicherungsbeginn)}</td>
                <td className="betrag">{z.anzahlFlottenrisiken ?? ""}</td>
                <td className="betrag">{euro(z.angebotspreis)}</td>
                <td>{z.zustaendig}</td>
              </tr>
            ))}
            {zeilen && zeilen.filter((z) => !phase || z.status.phase === phase).length === 0 && (
              <tr><td colSpan={10} className="leer">Keine Anfragen gefunden.</td></tr>
            )}
          </tbody>
        </table>
      </div>
    </>
  );
}

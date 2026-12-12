import { useEffect, useState } from "react";
import { euro } from "../format";
import AnfrageFormular, { LEERE_ANFRAGE } from "./AnfrageFormular";
import { datum, Meldungen, klickZeile } from "./hilfen";
import { AppFehler, fehlerText, holen, senden } from "./schnittstelle";
import { gehe } from "./Shell";
import { NeueRechnungKnopf } from "./NeueRechnung";
import { Legende, StatusMarke } from "./StatusBereich";
import type { AnfrageDaten, AnfrageDetail, AnfrageZeile, Phase, Sitzung } from "./typen";

const PHASEN: { wert: Phase | ""; text: string }[] = [
  { wert: "", text: "Alle" },
  { wert: "EINGANG", text: "Eingang" },
  { wert: "KLAEREN", text: "Daten klären" },
  { wert: "ABGEGEBEN", text: "Angebot abgegeben" },
  { wert: "ERGEBNIS", text: "Ergebnis" },
];

type Spalte = "id" | "eingangsdatum" | "rahmenpolice" | "flottenname" | "vermittlerName" | "status" | "versicherungsbeginn" | "anzahlFlottenrisiken" | "angebotspreis" | "zustaendig";

const SPALTEN: { s: Spalte; text: string; r?: boolean }[] = [
  { s: "id", text: "Nr." },
  { s: "eingangsdatum", text: "Eingang" },
  { s: "rahmenpolice", text: "Rahmenpolice" },
  { s: "flottenname", text: "Flotte" },
  { s: "vermittlerName", text: "Vermittler" },
  { s: "status", text: "Status" },
  { s: "versicherungsbeginn", text: "Beginn" },
  { s: "anzahlFlottenrisiken", text: "Risiken", r: true },
  { s: "angebotspreis", text: "Angebotspreis", r: true },
  { s: "zustaendig", text: "Zuständig" },
];

function sortwert(z: AnfrageZeile, s: Spalte): string | number {
  if (s === "status") return z.status.bezeichnung;
  if (s === "zustaendig") return z.zustaendigName ?? z.zustaendig ?? "";
  const v = z[s];
  return v === null || v === undefined ? "" : v;
}

export default function Anfragen({ sitzung, neu: neuStart, danachRechnen }: { sitzung: Sitzung; neu?: boolean; danachRechnen?: string | null }) {
  const [zeilen, setZeilen] = useState<AnfrageZeile[] | null>(null);
  const [phase, setPhase] = useState<Phase | "">("");
  const [suche, setSuche] = useState("");
  const [neu, setNeu] = useState<AnfrageDaten | null>(neuStart && sitzung.rollen.includes("SACHBEARBEITUNG") ? { ...LEERE_ANFRAGE } : null);
  const [fehler, setFehler] = useState<{ text: string; meldungen: string[] } | null>(null);
  const schreiben = sitzung.rollen.includes("SACHBEARBEITUNG");
  const [sortierung, setSortierung] = useState<{ s: Spalte; ab: boolean } | null>(null);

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
      // Aus „Neue Rechnung“: direkt weiter in den Rechner (ggf. mit den Eingaben der Proberechnung)
      gehe(danachRechnen ? `anfragen/${a.id}/rechnen${danachRechnen === "probe" ? "?aus=probe" : ""}` : `anfragen/${a.id}`);
    } catch (e) {
      setFehler({ text: fehlerText(e), meldungen: e instanceof AppFehler ? e.meldungen : [] });
    }
  }

  return (
    <>
      <div className="seitenkopf">
        <h2>Anfragen</h2>
        <input aria-label="Anfragen durchsuchen" placeholder="Suche: Rahmenpolice, Flotte, Vermittler" value={suche} onChange={(e) => setSuche(e.target.value)} size={36} />
        <span className="luecke" />
        {!neu && <NeueRechnungKnopf schreiben={schreiben} />}
        {schreiben && !neu && <button className="haupt" onClick={() => setNeu({ ...LEERE_ANFRAGE })}>Neue Anfrage</button>}
      </div>

      {neu && (
        <section className="karte">
          <h3>Neue Anfrage</h3>
          {danachRechnen && <p className="leise">Nach dem Anlegen geht es direkt in den Rechner{danachRechnen === "probe" ? ", mit den Eingaben der Proberechnung" : ""}.</p>}
          <AnfrageFormular daten={neu} onChange={setNeu} neu />
          <Meldungen fehler={fehler?.text ?? null} meldungen={fehler?.meldungen} />
          <div className="knoepfe">
            <button onClick={() => { setNeu(null); setFehler(null); }}>Abbrechen</button>
            <button className="haupt" onClick={anlegen}>{danachRechnen ? "Anlegen und rechnen" : "Anlegen"}</button>
          </div>
        </section>
      )}
      {!neu && <Meldungen fehler={fehler?.text ?? null} />}

      <div className="filterleiste">
        {PHASEN.map((p) => (
          <button key={p.wert} className={`chip ${phase === p.wert ? "aktiv" : ""}`} aria-pressed={phase === p.wert} onClick={() => setPhase(p.wert)}>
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
              {SPALTEN.map((sp) => {
                const aktiv = sortierung?.s === sp.s;
                return (
                  <th key={sp.s} className={sp.r ? "r" : ""} aria-sort={aktiv ? (sortierung!.ab ? "ascending" : "descending") : "none"}>
                    <button type="button" className="sortierer" onClick={() => setSortierung(aktiv && sortierung!.ab ? { s: sp.s, ab: false } : aktiv ? null : { s: sp.s, ab: true })}>
                      {sp.text}<span className="pfeil" aria-hidden="true">{aktiv ? (sortierung!.ab ? "▲" : "▼") : ""}</span>
                    </button>
                  </th>
                );
              })}
              {schreiben && <th><span className="sr-only">Aktion</span></th>}
            </tr>
          </thead>
          <tbody>
            {sortiert(zeilen?.filter((z) => !phase || z.status.phase === phase) ?? [], sortierung).map((z) => (
              <tr key={z.id} {...klickZeile(() => gehe(`anfragen/${z.id}`))}>
                <td className="nummer leise">{z.id}</td>
                <td className="nummer">{datum(z.eingangsdatum)}</td>
                <td className="nummer">{z.rahmenpolice}</td>
                <td><a href={`#/anfragen/${z.id}`} tabIndex={-1} className="zeilenlink">{z.flottenname}</a></td>
                <td>{z.vermittlerNr && <>{z.vermittlerName}<div className="klein leise nummer">{z.vermittlerNr}</div></>}</td>
                <td><StatusMarke status={z.status} seit={z.statusSeit} /></td>
                <td className="nummer">{datum(z.versicherungsbeginn)}</td>
                <td className="betrag">{z.anzahlFlottenrisiken ?? ""}</td>
                <td className="betrag">{euro(z.angebotspreis)}</td>
                <td className="nowrap" title={z.zustaendig ?? undefined}>{z.zustaendigName ?? z.zustaendig}</td>
                {schreiben && (
                  <td className="aktion">
                    {!z.status.abschliessend && (
                      <button className="klein-knopf" title={`Angebot für ${z.flottenname} rechnen (wird gespeichert)`}
                        onClick={(e) => { e.stopPropagation(); gehe(`anfragen/${z.id}/rechnen`); }}
                        onKeyDown={(e) => e.stopPropagation()}>Rechnen</button>
                    )}
                  </td>
                )}
              </tr>
            ))}
            {zeilen && zeilen.filter((z) => !phase || z.status.phase === phase).length === 0 && (
              <tr><td colSpan={schreiben ? 11 : 10} className="leer">Keine Anfragen gefunden.</td></tr>
            )}
          </tbody>
        </table>
      </div>
    </>
  );
}

function sortiert(liste: AnfrageZeile[], sortierung: { s: Spalte; ab: boolean } | null): AnfrageZeile[] {
  if (!sortierung) return liste;
  const { s, ab } = sortierung;
  return [...liste].sort((a, b) => {
    const x = sortwert(a, s);
    const y = sortwert(b, s);
    const v = typeof x === "number" && typeof y === "number" ? x - y : String(x).localeCompare(String(y), "de", { numeric: true });
    return ab ? v : -v;
  });
}

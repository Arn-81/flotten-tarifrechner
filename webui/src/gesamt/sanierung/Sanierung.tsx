import { useEffect, useState } from "react";
import { euro } from "../../format";
import { datum, Meldungen } from "../hilfen";
import { fehlerText, holen } from "../schnittstelle";
import { gehe } from "../Shell";
import Einstellungen from "./Einstellungen";
import Fristen from "./Fristen";
import Host from "./Host";
import Import from "./Import";
import Mails from "./Mails";
import MassnahmeDetail from "./MassnahmeDetail";
import type { MailArt, Uebersicht, Zeile } from "./typen";

/** Bereich „Sanierung“: Übersicht mit dem Jahresablauf, darunter je Schritt eine eigene Seite. */
export default function Sanierung({ teile }: { teile: string[] }) {
  const seite = teile[0] ?? "";
  return (
    <>
      <nav className="unternav">
        <a className={seite === "" ? "aktiv" : ""} href="#/sanierung">Ablauf</a>
        <a className={seite === "import" ? "aktiv" : ""} href="#/sanierung/import">AKK-Import</a>
        <a className={seite === "mails" ? "aktiv" : ""} href="#/sanierung/mails/AKTIONSMAIL">Vermittler-Mails</a>
        <a className={seite === "fristen" ? "aktiv" : ""} href="#/sanierung/fristen">Fristen</a>
        <a className={seite === "liste" || seite === "m" ? "aktiv" : ""} href="#/sanierung/liste">Maßnahmen</a>
        <a className={seite === "host" ? "aktiv" : ""} href="#/sanierung/host">Host / Bot Sandra</a>
        <span className="luecke" />
        <a className={seite === "einstellungen" ? "aktiv" : ""} href="#/sanierung/einstellungen">Einstellungen</a>
      </nav>
      {seite === "" && <Ablauf />}
      {seite === "import" && <Import />}
      {seite === "mails" && <Mails key={teile[1]} art={(teile[1] ?? "AKTIONSMAIL") as MailArt} />}
      {seite === "fristen" && <Fristen />}
      {seite === "liste" && <Liste key={teile[1] ?? ""} filter={teile[1] ?? ""} />}
      {seite === "m" && teile[1] && <MassnahmeDetail key={teile[1]} id={Number(teile[1])} />}
      {seite === "host" && <Host />}
      {seite === "einstellungen" && <Einstellungen />}
    </>
  );
}

function Ablauf() {
  const [u, setU] = useState<Uebersicht | null>(null);
  const [fehler, setFehler] = useState<string | null>(null);
  useEffect(() => {
    holen<Uebersicht>("/api/sanierung/uebersicht").then(setU).catch((e) => setFehler(fehlerText(e)));
  }, []);
  if (fehler) return <Meldungen fehler={fehler} />;
  if (!u) return <div className="laden">Lade …</div>;
  const naechster = u.schritte.find((s) => s.faellig);
  return (
    <>
      <div className="seitenkopf">
        <h2>Sanierung und Beitragsanpassung {u.jahr}</h2>
        <span className="leise">{u.gesamt} Maßnahmen</span>
      </div>
      {naechster && (
        <section className="karte naechster-schritt">
          <div className="karte-kopf">
            <div>
              <div className="klein leise">Als Nächstes</div>
              <h3>{naechster.titel}</h3>
              <div>{naechster.text}</div>
            </div>
            <button className="haupt" onClick={() => gehe("sanierung/" + naechster.ziel)}>Weiter</button>
          </div>
        </section>
      )}
      <ol className="ablauf">
        {u.schritte.map((s) => (
          <li key={s.schluessel} className={s.faellig ? "faellig" : ""} onClick={() => gehe("sanierung/" + s.ziel)}>
            <div className="titel">{s.titel}</div>
            <div className="klein leise">{s.text}</div>
            {s.anzahl > 0 && <span className="anzahl">{s.anzahl}</span>}
          </li>
        ))}
      </ol>
      <div className="spalten">
        <section className="karte">
          <h3>Nach Aktion</h3>
          <table className="liste">
            <tbody>
              {Object.entries(u.jeAktion).map(([a, n]) => (
                <tr key={a}><td>{a}</td><td className="r">{n}</td></tr>
              ))}
              {Object.keys(u.jeAktion).length === 0 && <tr><td className="leer">Noch keine Maßnahmen</td></tr>}
            </tbody>
          </table>
        </section>
        <section className="karte">
          <h3>Nach Stand</h3>
          <table className="liste">
            <tbody>
              {Object.entries(u.jeStatus).map(([s, n]) => (
                <tr key={s}><td>{s}</td><td className="r">{n}</td></tr>
              ))}
            </tbody>
          </table>
        </section>
      </div>
    </>
  );
}

const FILTER: { wert: string; text: string }[] = [
  { wert: "", text: "Alle" },
  { wert: "offen", text: "In Vorbereitung" },
  { wert: "vermittler", text: "Beim Vermittler" },
  { wert: "antwort", text: "Antwort liegt vor" },
  { wert: "erledigt", text: "Entschieden" },
  { wert: "kuendigung", text: "Kündigungen" },
];

function Liste({ filter }: { filter: string }) {
  const [zeilen, setZeilen] = useState<Zeile[] | null>(null);
  const [suche, setSuche] = useState("");
  const [fehler, setFehler] = useState<string | null>(null);
  useEffect(() => {
    const t = setTimeout(() => {
      const q = new URLSearchParams({ filter });
      if (suche.trim()) q.set("suche", suche.trim());
      holen<Zeile[]>(`/api/sanierung/massnahmen?${q}`).then(setZeilen).catch((e) => setFehler(fehlerText(e)));
    }, 200);
    return () => clearTimeout(t);
  }, [filter, suche]);
  return (
    <>
      <div className="seitenkopf">
        <h2>Maßnahmen</h2>
        <input placeholder="Suche: Rahmenpolice, Kunde, Vermittler" value={suche} onChange={(e) => setSuche(e.target.value)} size={36} />
      </div>
      <div className="filterleiste">
        {FILTER.map((f) => (
          <button key={f.wert} className={`chip ${filter === f.wert ? "aktiv" : ""}`} onClick={() => gehe("sanierung/liste" + (f.wert ? "/" + f.wert : ""))}>
            {f.text}
          </button>
        ))}
      </div>
      <Meldungen fehler={fehler} />
      <section className="karte">
        <MassnahmenTabelle zeilen={zeilen} />
      </section>
    </>
  );
}

export function MassnahmenTabelle({ zeilen }: { zeilen: Zeile[] | null }) {
  if (!zeilen) return <div className="laden">Lade …</div>;
  return (
    <table className="liste">
      <thead>
        <tr><th>Rahmenpolice</th><th>Kunde</th><th>Vermittler</th><th>Aktion</th><th>Stand</th><th>Umsetzung zum</th><th>Antwort</th><th className="r">Gesamtergebnis</th></tr>
      </thead>
      <tbody>
        {zeilen.map((z) => (
          <tr key={z.id} className="klickbar" onClick={() => gehe(`sanierung/m/${z.id}`)}>
            <td>{z.rahmenpolice}</td>
            <td>{z.kunde}</td>
            <td className="klein">{z.vermittler}</td>
            <td>{z.aktion}{z.kuendigung && <span className="marke-klein">Kündigung</span>}</td>
            <td><span className={`status ${standKlasse(z.status)}`}>{z.status}</span></td>
            <td>{datum(z.umsetzungZum)}</td>
            <td className="klein">{z.rueckmeldung ?? (z.frist ? `Frist ${datum(z.frist)}` : "")}</td>
            <td className="r">{euro(z.gesamtergebnis)}</td>
          </tr>
        ))}
        {zeilen.length === 0 && <tr><td colSpan={8} className="leer">Keine Maßnahmen</td></tr>}
      </tbody>
    </table>
  );
}

export function standKlasse(status: string): string {
  if (status === "Beim Vermittler") return "z-warten";
  if (status === "Erledigt" || status === "Geschlossen") return "z-gewonnen";
  return "z-wir";
}

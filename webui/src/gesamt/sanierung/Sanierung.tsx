import { useEffect, useState } from "react";
import { euro } from "../../format";
import { datum, Meldungen, klickZeile } from "../hilfen";
import { fehlerText, holen } from "../schnittstelle";
import { gehe } from "../Shell";
import Einstellungen from "./Einstellungen";
import Fristen from "./Fristen";
import Host from "./Host";
import Import from "./Import";
import Mails from "./Mails";
import MassnahmeDetail from "./MassnahmeDetail";
import { gewaehltesJahr, jahrWaehlen, mitJahr } from "./jahrwahl";
import type { MailArt, Uebersicht, Zeile } from "./typen";

/** Die sieben Schritte des Jahresablaufs; die Navigation zeigt sie in derselben Reihenfolge wie die Übersicht. */
const SCHRITTE: { schluessel: string; nr: number; text: string; ziel: string; aktiv: (teile: string[]) => boolean }[] = [
  { schluessel: "import", nr: 1, text: "Einlesen", ziel: "import", aktiv: (t) => t[0] === "import" },
  { schluessel: "erstinformation", nr: 2, text: "Informieren", ziel: "mails/ERSTINFORMATION", aktiv: (t) => t[0] === "mails" && t[1] === "ERSTINFORMATION" },
  { schluessel: "aktionsmail", nr: 3, text: "Nachträge", ziel: "mails/AKTIONSMAIL", aktiv: (t) => t[0] === "mails" && (t[1] ?? "AKTIONSMAIL") === "AKTIONSMAIL" },
  { schluessel: "rueckmeldung", nr: 4, text: "Antworten", ziel: "liste/antwort", aktiv: (t) => t[0] === "liste" && t[1] === "antwort" },
  { schluessel: "fristen", nr: 5, text: "Fristen", ziel: "fristen", aktiv: (t) => t[0] === "fristen" || (t[0] === "mails" && t[1] === "ERINNERUNG") },
  { schluessel: "pruefen", nr: 6, text: "Entscheiden", ziel: "liste/offen", aktiv: (t) => (t[0] === "liste" && !!t[1] && t[1] !== "antwort") || t[0] === "m" },
  { schluessel: "host", nr: 7, text: "Übergeben", ziel: "host", aktiv: (t) => t[0] === "host" },
];

/** Bereich „Sanierung“: Übersicht mit dem Jahresablauf, darunter je Schritt eine eigene Seite. */
export default function Sanierung({ teile }: { teile: string[] }) {
  const seite = teile[0] ?? "";
  const [anzahl, setAnzahl] = useState<Record<string, number>>({});
  const [jahre, setJahre] = useState<number[]>([]);
  const [jahr, setJahr] = useState<number | null>(gewaehltesJahr());
  useEffect(() => {
    holen<Uebersicht>(mitJahr("/api/sanierung/uebersicht"))
      .then((u) => {
        setJahre(u.jahre);
        if (!u.jahre.includes(u.jahr)) { wechseln(null); return; } // gewählte Runde gibt es nicht mehr
        setAnzahl(Object.fromEntries(u.schritte.map((s) => [s.schluessel, s.anzahl])));
      })
      .catch(() => { setAnzahl({}); if (gewaehltesJahr() != null) wechseln(null); });
  }, [teile.join("/"), jahr]); // eslint-disable-line react-hooks/exhaustive-deps
  /** Andere Runde wählen; null = neueste Runde. Die Seiten werden über ihren key neu geladen. */
  function wechseln(j: number | null) {
    jahrWaehlen(j);
    setJahr(j);
  }
  const neueste = jahre[0];
  return (
    <>
      <nav className="schrittnav" aria-label="Ablauf Sanierung">
        <a className={seite === "" ? "aktiv" : ""} href="#/sanierung" aria-current={seite === "" ? "page" : undefined}>Übersicht</a>
        {seite !== "" && <ol>
          {SCHRITTE.map((s) => {
            const aktiv = s.aktiv(teile);
            return (
              <li key={s.schluessel}>
                <a className={aktiv ? "aktiv" : ""} href={`#/sanierung/${s.ziel}`} aria-current={aktiv ? "page" : undefined}>
                  <span className="nr" aria-hidden="true">{s.nr}</span>
                  {s.text}
                  {(anzahl[s.schluessel] ?? 0) > 0 && <span className="zaehl" aria-label={`${anzahl[s.schluessel]} offen`}>{anzahl[s.schluessel]}</span>}
                </a>
              </li>
            );
          })}
        </ol>}
        <span className="luecke" />
        {jahre.length > 1 && (
          <label className="jahrwahl">
            <span className="unsichtbar">Aktionsrunde</span>
            <select value={jahr ?? neueste} onChange={(e) => wechseln(Number(e.target.value) === neueste ? null : Number(e.target.value))}>
              {jahre.map((j) => <option key={j} value={j}>Aktionsrunde {j}</option>)}
            </select>
          </label>
        )}
        <a className={seite === "liste" && !teile[1] ? "aktiv" : ""} href="#/sanierung/liste">Alle Maßnahmen</a>
        <a className={seite === "einstellungen" ? "aktiv" : ""} href="#/sanierung/einstellungen">Einstellungen</a>
      </nav>
      {seite === "" && <Ablauf key={jahr ?? ""} />}
      {seite === "import" && <Import key={jahr ?? ""} />}
      {seite === "mails" && <Mails key={`${teile[1]}-${jahr ?? ""}`} art={(teile[1] ?? "AKTIONSMAIL") as MailArt} />}
      {seite === "fristen" && <Fristen key={jahr ?? ""} />}
      {seite === "liste" && <Liste key={`${teile[1] ?? ""}-${jahr ?? ""}`} filter={teile[1] ?? ""} />}
      {seite === "m" && teile[1] && <MassnahmeDetail key={teile[1]} id={Number(teile[1])} />}
      {seite === "host" && <Host />}
      {seite === "einstellungen" && <Einstellungen key={jahr ?? ""} neuesteRunde={neueste} angelegt={(j) => { wechseln(null); setJahre((a) => [j, ...a]); }} />}
    </>
  );
}

function Ablauf() {
  const [u, setU] = useState<Uebersicht | null>(null);
  const [fehler, setFehler] = useState<string | null>(null);
  useEffect(() => {
    holen<Uebersicht>(mitJahr("/api/sanierung/uebersicht")).then(setU).catch((e) => setFehler(fehlerText(e)));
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
          <li key={s.schluessel} className={s.faellig ? "faellig" : ""}>
            <a href={`#/sanierung/${s.ziel}`}>
              <div className="titel">{s.titel}</div>
              <div className="klein leise">{s.text}</div>
              {s.anzahl > 0 && <span className="anzahl">{s.anzahl}<span className="unsichtbar"> offen</span></span>}
            </a>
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
      holen<Zeile[]>(mitJahr(`/api/sanierung/massnahmen?${q}`)).then(setZeilen).catch((e) => setFehler(fehlerText(e)));
    }, 200);
    return () => clearTimeout(t);
  }, [filter, suche]);
  return (
    <>
      <div className="seitenkopf">
        <h2>Maßnahmen</h2>
        <input aria-label="Maßnahmen durchsuchen" placeholder="Suche: Rahmenpolice, Kunde, Vermittler" value={suche} onChange={(e) => setSuche(e.target.value)} size={36} />
      </div>
      <div className="filterleiste">
        {FILTER.map((f) => (
          <button key={f.wert} className={`chip ${filter === f.wert ? "aktiv" : ""}`} aria-pressed={filter === f.wert} onClick={() => gehe("sanierung/liste" + (f.wert ? "/" + f.wert : ""))}>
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
          <tr key={z.id} {...klickZeile(() => gehe(`sanierung/m/${z.id}`))}>
            <td className="nummer"><a href={`#/sanierung/m/${z.id}`} tabIndex={-1} className="zeilenlink">{z.rahmenpolice}</a></td>
            <td>{z.kunde}</td>
            <td className="klein">{z.vermittler}</td>
            <td>{z.aktion}{z.kuendigung && <span className="marke-klein">Kündigung</span>}</td>
            <td><StandMarke status={z.status} /></td>
            <td>{datum(z.umsetzungZum)}</td>
            <td className="klein">{z.rueckmeldung ?? (z.frist ? `Frist ${datum(z.frist)}` : "")}</td>
            <td className="betrag">{euro(z.gesamtergebnis)}</td>
          </tr>
        ))}
        {zeilen.length === 0 && <tr><td colSpan={8} className="leer">Keine Maßnahmen</td></tr>}
      </tbody>
    </table>
  );
}

/** Stand einer Maßnahme als Marke mit Symbol (Bedeutung nicht nur über die Farbe). */
export function StandMarke({ status }: { status: string }) {
  const k = standKlasse(status);
  const symbol = k === "z-warten" ? "○" : k === "z-gewonnen" ? "✓" : "●";
  return <span className={`status ${k}`}><span className="symbol" aria-hidden="true">{symbol}</span>{status}</span>;
}

export function standKlasse(status: string): string {
  if (status === "Beim Vermittler") return "z-warten";
  if (status === "Erledigt" || status === "Geschlossen") return "z-gewonnen";
  return "z-wir";
}

import { useEffect, useRef, useState } from "react";
import { motion } from "motion/react";
import { ChevronLeft, ChevronRight, Layers } from "lucide-react";
import { euro } from "../format";
import AnfrageFormular, { LEERE_ANFRAGE } from "./AnfrageFormular";
import { datum, Meldungen, klickZeile } from "./hilfen";
import { AppFehler, fehlerText, holen, senden } from "./schnittstelle";
import { gehe } from "./Shell";
import { NeueRechnungKnopf } from "./NeueRechnung";
import { FEDER } from "./erscheinung";
import { Legende, StatusMarke, tageSeit } from "./StatusBereich";
import type { AnfrageDaten, AnfrageDetail, AnfrageUebersicht, Bereich, Sitzung } from "./typen";

/** Arbeitsbereiche der Liste; „Alle“ ist ein Sonderfall ausserhalb der Segmentleiste. */
const BEREICHE: { wert: Exclude<Bereich, "ALLE">; text: string }[] = [
  { wert: "ARBEIT", text: "In Arbeit" },
  { wert: "WARTEN", text: "Warten auf Kunde" },
  { wert: "ABGESCHLOSSEN", text: "Abgeschlossen" },
];

const ALLE_TEXT: Record<Bereich, string> = {
  ARBEIT: "Alle in Arbeit",
  WARTEN: "Alle wartenden",
  ABGESCHLOSSEN: "Alle Ergebnisse",
  ALLE: "Alle",
};

function unterText(u: string, ueb: AnfrageUebersicht | null): string {
  const n = ueb?.nachfassenTage ?? 42;
  const alt = ueb?.altbestandTage ?? 365;
  return ({
    EINGANG: "Eingang",
    KLAEREN: "Daten klären",
    OFFEN: "Rückmeldung offen",
    NACHFASSEN: `Nachfassen (ab ${Math.round(n / 7)} Wochen)`,
    ALT: `Altbestand (ab ${Math.round(alt / 30)} Monaten)`,
    ANGENOMMEN: "Angenommen",
    NICHT_ANGENOMMEN: "Vom Kunden abgelehnt",
    ABGABE_ABGELEHNT: "Kein Angebot",
  } as Record<string, string>)[u] ?? u;
}

const zahl = (n: number | undefined) => (n ?? 0).toLocaleString("de-DE");
const GROESSE = 50;
const DIESES_JAHR = new Date().getFullYear();
const NUR_MEINE_SCHLUESSEL = "flotte.anfragen.nurMeine";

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

/** Tage bis zum Versicherungsbeginn (negativ = schon begonnen). */
function tageBis(iso: string | null): number | null {
  if (!iso) return null;
  const heute = new Date();
  heute.setHours(0, 0, 0, 0);
  return Math.round((new Date(`${iso.slice(0, 10)}T00:00:00`).getTime() - heute.getTime()) / 86400000);
}

export default function Anfragen({ sitzung, neu: neuStart, danachRechnen }: { sitzung: Sitzung; neu?: boolean; danachRechnen?: string | null }) {
  const schreiben = sitzung.rollen.includes("SACHBEARBEITUNG");
  const [ueb, setUeb] = useState<AnfrageUebersicht | null>(null);
  const [laedt, setLaedt] = useState(false);
  const [bereich, setBereich] = useState<Bereich>("ARBEIT");
  const [unter, setUnter] = useState<string | null>(null);
  const [jahr, setJahr] = useState<number | null>(null);
  const [nurMeine, setNurMeine] = useState<boolean>(() => {
    const g = localStorage.getItem(NUR_MEINE_SCHLUESSEL);
    return g === null ? schreiben : g === "1";
  });
  const [suche, setSuche] = useState("");
  const [seite, setSeite] = useState(0);
  const [sortierung, setSortierung] = useState<{ s: Spalte; ab: boolean } | null>(null);
  const [neu, setNeu] = useState<AnfrageDaten | null>(neuStart && schreiben ? { ...LEERE_ANFRAGE } : null);
  const [fehler, setFehler] = useState<{ text: string; meldungen: string[] } | null>(null);
  const abruf = useRef(0);

  const sucht = suche.trim() !== "";

  useEffect(() => {
    const nr = ++abruf.current;
    const t = setTimeout(() => {
      const q = new URLSearchParams({ bereich, seite: String(seite), groesse: String(GROESSE), nurMeine: String(nurMeine) });
      if (unter) q.set("unter", unter);
      if (jahr !== null && !sucht) q.set("jahr", String(jahr));
      if (sucht) q.set("suche", suche.trim());
      if (sortierung) { q.set("sortierung", sortierung.s); q.set("aufsteigend", String(sortierung.ab)); }
      setLaedt(true);
      holen<AnfrageUebersicht>(`/api/anfragen/uebersicht?${q}`)
        .then((u) => { if (nr === abruf.current) { setUeb(u); setFehler(null); } })
        .catch((e) => { if (nr === abruf.current) setFehler({ text: fehlerText(e), meldungen: [] }); })
        .finally(() => { if (nr === abruf.current) setLaedt(false); });
    }, sucht ? 250 : 0);
    return () => clearTimeout(t);
  }, [bereich, unter, jahr, nurMeine, suche, sucht, seite, sortierung]);

  function bereichWaehlen(b: Bereich) {
    setBereich(b);
    setUnter(null);
    setJahr(b === "ABGESCHLOSSEN" ? DIESES_JAHR : null);
    setSortierung(null);
    setSeite(0);
  }

  function nurMeineSetzen(v: boolean) {
    localStorage.setItem(NUR_MEINE_SCHLUESSEL, v ? "1" : "0");
    setNurMeine(v);
    setSeite(0);
  }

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

  const zeilen = ueb?.zeilen ?? [];
  const mitJahren = bereich === "ABGESCHLOSSEN" || bereich === "ALLE";
  const jahre = (() => {
    const j = new Map((ueb?.jahre ?? []).map((x) => [x.jahr, x.anzahl]));
    if (bereich === "ABGESCHLOSSEN" && !j.has(DIESES_JAHR)) j.set(DIESES_JAHR, 0);
    return [...j.entries()].sort((a, b) => b[0] - a[0]);
  })();
  const seiten = ueb ? Math.max(1, Math.ceil(ueb.gesamt / ueb.groesse)) : 1;
  const spalten = SPALTEN.length + (schreiben ? 1 : 0);

  return (
    <>
      <div className="seitenkopf">
        <h2>Anfragen</h2>
        <input aria-label="Anfragen durchsuchen" placeholder="Suche über alle Jahre: Rahmenpolice, Flotte, Vermittler" value={suche}
          onChange={(e) => { setSuche(e.target.value); setSeite(0); }} size={44} />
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

      <div className="bereichsleiste">
        <div className="segmente" role="tablist" aria-label="Arbeitsbereich">
          {BEREICHE.map((b) => (
            <button key={b.wert} role="tab" aria-selected={bereich === b.wert} className={bereich === b.wert ? "aktiv" : ""} onClick={() => bereichWaehlen(b.wert)}>
              {bereich === b.wert && <motion.span layoutId="anfragen-bereich" className="segment-marke" transition={FEDER} />}
              {b.text} <span className="anzahl">{ueb ? zahl(ueb.bereiche[b.wert]) : ""}</span>
            </button>
          ))}
        </div>
        <button className={`sonderfall ${bereich === "ALLE" ? "aktiv" : ""}`} aria-pressed={bereich === "ALLE"}
          title="Sonderansicht: alle Anfragen ohne Gliederung, seitenweise" onClick={() => bereichWaehlen(bereich === "ALLE" ? "ARBEIT" : "ALLE")}>
          <Layers size={15} strokeWidth={1.75} aria-hidden="true" />Alle Anfragen <span className="anzahl">{ueb ? zahl(ueb.bereiche.ALLE) : ""}</span>
        </button>
        <span className="luecke" />
        <label className="schalter">
          <input type="checkbox" role="switch" checked={nurMeine} onChange={(e) => nurMeineSetzen(e.target.checked)} />
          <span className="spur" aria-hidden="true" />
          Nur meine
        </label>
      </div>

      {bereich === "ALLE" && (
        <p className="leise klein bereich-hinweis">Sonderansicht mit allen Anfragen, {GROESSE} je Seite. Mit Jahr und Suche eingrenzen.</p>
      )}

      <div className="filterleiste">
        {ueb && Object.keys(ueb.unter).length > 0 && (
          <>
            <button className={`chip ${unter === null ? "aktiv" : ""}`} aria-pressed={unter === null} onClick={() => { setUnter(null); setSeite(0); }}>
              {ALLE_TEXT[bereich]} <span className="anzahl">{zahl(Object.values(ueb.unter).reduce((a, b) => a + b, 0))}</span>
            </button>
            {Object.entries(ueb.unter).map(([u, n]) => (
              <button key={u} className={`chip ${unter === u ? "aktiv" : ""}`} aria-pressed={unter === u} onClick={() => { setUnter(u); setSeite(0); }}>
                {unterText(u, ueb)} <span className="anzahl">{zahl(n)}</span>
              </button>
            ))}
          </>
        )}
        {mitJahren && (
          <span className="jahre" aria-label="Eingangsjahr">
            {sucht ? <span className="klein leise">Suche über alle Jahre</span> : (
              <>
                <button className={`chip ${jahr === null ? "aktiv" : ""}`} aria-pressed={jahr === null} onClick={() => { setJahr(null); setSeite(0); }}>Alle Jahre</button>
                {jahre.map(([j, n]) => (
                  <button key={j} className={`chip ${jahr === j ? "aktiv" : ""}`} aria-pressed={jahr === j} onClick={() => { setJahr(j); setSeite(0); }}>
                    {j} <span className="anzahl">{zahl(n)}</span>
                  </button>
                ))}
              </>
            )}
          </span>
        )}
        <span className="luecke" />
        <Legende />
      </div>

      <div className={`tabelle-rahmen ${laedt ? "laedt" : ""}`} aria-busy={laedt}>
        <table className="liste">
          <thead>
            <tr>
              {SPALTEN.map((sp) => {
                const aktiv = sortierung?.s === sp.s;
                return (
                  <th key={sp.s} className={sp.r ? "r" : ""} aria-sort={aktiv ? (sortierung!.ab ? "ascending" : "descending") : "none"}>
                    <button type="button" className="sortierer" onClick={() => { setSortierung(aktiv && sortierung!.ab ? { s: sp.s, ab: false } : aktiv ? null : { s: sp.s, ab: true }); setSeite(0); }}>
                      {sp.text}<span className="pfeil" aria-hidden="true">{aktiv ? (sortierung!.ab ? "▲" : "▼") : ""}</span>
                    </button>
                  </th>
                );
              })}
              {schreiben && <th><span className="sr-only">Aktion</span></th>}
            </tr>
          </thead>
          <tbody>
            {zeilen.map((z) => {
              const bis = z.status.abschliessend ? null : tageBis(z.versicherungsbeginn);
              // Beginn steht bevor; „begonnen“ nur, solange wir noch am Zug sind
              const wirAmZug = z.status.phase === "EINGANG" || z.status.phase === "KLAEREN";
              const bald = bis !== null && bis <= 30 && (bis >= 0 || wirAmZug);
              const warten = z.status.phase === "ABGEGEBEN" ? tageSeit(z.statusSeit ?? z.geaendertAm) : null;
              const nachfassen = warten !== null && ueb !== null && warten >= ueb.nachfassenTage && warten < ueb.altbestandTage;
              return (
                <tr key={z.id} {...klickZeile(() => gehe(`anfragen/${z.id}`))}>
                  <td className="nummer leise">{z.id}</td>
                  <td className="nummer">{datum(z.eingangsdatum)}</td>
                  <td className="nummer">{z.rahmenpolice}</td>
                  <td><a href={`#/anfragen/${z.id}`} tabIndex={-1} className="zeilenlink">{z.flottenname}</a></td>
                  <td>{z.vermittlerNr && <>{z.vermittlerName}<div className="klein leise nummer">{z.vermittlerNr}</div></>}</td>
                  <td>
                    <StatusMarke status={z.status} seit={z.statusSeit} />
                    {nachfassen && <span className="hinweis-marke warn" title="Lange keine Rückmeldung auf das Angebot">nachfassen</span>}
                  </td>
                  <td className="nummer nowrap">
                    {datum(z.versicherungsbeginn)}
                    {bald && <span className="hinweis-marke fehler" title="Versicherungsbeginn steht bevor">{bis! < 0 ? "begonnen" : bis === 0 ? "heute" : `in ${bis} Tag${bis === 1 ? "" : "en"}`}</span>}
                  </td>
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
              );
            })}
            {ueb && zeilen.length === 0 && (
              <tr><td colSpan={spalten} className="leer">
                {nurMeine ? "Keine eigenen Anfragen in dieser Ansicht. Schalte „Nur meine“ aus, um die des ganzen Teams zu sehen." : "Keine Anfragen gefunden."}
              </td></tr>
            )}
          </tbody>
        </table>
      </div>

      {ueb && ueb.gesamt > 0 && (
        <div className="blaettern">
          <span className="klein leise nummer">
            {zahl(ueb.seite * ueb.groesse + 1)}–{zahl(Math.min((ueb.seite + 1) * ueb.groesse, ueb.gesamt))} von {zahl(ueb.gesamt)}
          </span>
          {seiten > 1 && (
            <>
              <button className="symbolknopf" aria-label="Vorherige Seite" disabled={ueb.seite === 0} onClick={() => setSeite(ueb.seite - 1)}>
                <ChevronLeft size={16} strokeWidth={1.75} />
              </button>
              <span className="klein nummer">Seite {zahl(ueb.seite + 1)} von {zahl(seiten)}</span>
              <button className="symbolknopf" aria-label="Nächste Seite" disabled={ueb.seite + 1 >= seiten} onClick={() => setSeite(ueb.seite + 1)}>
                <ChevronRight size={16} strokeWidth={1.75} />
              </button>
            </>
          )}
        </div>
      )}
    </>
  );
}

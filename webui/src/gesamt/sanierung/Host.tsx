import { useEffect, useState } from "react";
import { datum, Meldungen, zeitpunkt } from "../hilfen";
import { fehlerText, hochladen, holen, senden } from "../schnittstelle";
import type { AuftragSicht, HostSicht, Rueckmeldeergebnis } from "./typen";

/**
 * Übergabe an Bot Sandra: nächsten Vorgang bereitstellen, Rückmeldungen einlesen, Fehler klären.
 * Die technische Sicht (Vorgangsnummern, JSON-Dateien, Protokoll aller Übergaben) steht im Bereich „Betrieb“
 * (ansicht = "betrieb"), die fachliche Sicht im Sanierungsablauf.
 */
export default function Host({ ansicht = "fach" }: { ansicht?: "fach" | "betrieb" }) {
  const [h, setH] = useState<HostSicht | null>(null);
  const [alle, setAlle] = useState(false);
  const [meldung, setMeldung] = useState<string | null>(null);
  const [rueck, setRueck] = useState<Rueckmeldeergebnis[] | null>(null);
  const [fehler, setFehler] = useState<string | null>(null);
  const [klaeren, setKlaeren] = useState<{ a: AuftragSicht; art: "erledigt" | "verwerfen" } | null>(null);
  const [text, setText] = useState("");
  const [laeuft, setLaeuft] = useState(false);

  function laden() {
    holen<HostSicht>(`/api/sanierung/host?alle=${alle}`).then(setH).catch((e) => setFehler(fehlerText(e)));
  }
  useEffect(laden, [alle]);

  async function versuch(f: () => Promise<void>) {
    setFehler(null);
    setMeldung(null);
    try {
      await f();
      laden();
    } catch (e) {
      setFehler(fehlerText(e));
    }
  }

  if (!h) return fehler ? <Meldungen fehler={fehler} /> : <div className="laden">Lade …</div>;
  const bereit = h.kandidaten.filter((k) => k.bereit);
  const fehlerAuftraege = h.auftraege.filter((a) => a.status === "Fehler");
  const offen = h.auftraege.filter((a) => a.status === "Beim Bot");

  return (
    <>
      {ansicht === "fach" && (
        <div className="seitenkopf">
          <h2>7. An den Host übergeben</h2>
        </div>
      )}
      <Meldungen fehler={fehler} />
      {meldung && <div className="hinweis ok">{meldung}</div>}
      {ansicht === "fach" && (
        <>

      <div className="spalten">
        <section className="karte">
          <div className="karte-kopf">
            <h3>{bereit.length} Vorgänge bereit</h3>
            <button className="haupt" disabled={bereit.length === 0 || laeuft} onClick={() => {
              setLaeuft(true);
              versuch(async () => {
                const a = await senden<AuftragSicht>("POST", "/api/sanierung/host/naechster");
                setMeldung(`Vorgang an Bot ${a.bot.charAt(0) + a.bot.slice(1).toLowerCase()} übergeben.`);
              }).finally(() => setLaeuft(false));
            }}>{laeuft ? "Wird bereitgestellt …" : "Nächsten Vorgang bereitstellen"}</button>
          </div>
          <p className="klein leise">Reihenfolge: Kündigungen zuerst, dann nach Umsetzungstermin. Technische Einzelheiten stehen unter „Betrieb“.</p>
          <table className="liste">
            <thead><tr><th>Rahmenpolice</th><th>Kunde</th><th>Aktion</th><th>Umsetzung zum</th><th>Stand</th></tr></thead>
            <tbody>
              {h.kandidaten.map((k) => (
                <tr key={k.massnahme.id}>
                  <td className="nummer"><a href={`#/sanierung/m/${k.massnahme.id}`}>{k.massnahme.rahmenpolice}</a></td>
                  <td>{k.massnahme.kunde}</td>
                  <td>{k.massnahme.aktion}{k.kuendigung && <span className="marke-klein">Kündigung</span>}{k.keineUmsetzung && <span className="marke-klein">keine Umsetzung</span>}</td>
                  <td>{datum(k.massnahme.umsetzungZum)}</td>
                  <td className={k.bereit ? "ok-text" : "klein leise"}>{k.grund}</td>
                </tr>
              ))}
              {h.kandidaten.length === 0 && <tr><td colSpan={5} className="leer">Keine erledigten Maßnahmen offen.</td></tr>}
            </tbody>
          </table>
          <label className="haken klein"><input type="checkbox" checked={alle} onChange={(e) => setAlle(e.target.checked)} /> auch bereits umgesetzte und nicht relevante zeigen</label>
        </section>

        <section className="karte">
          <h3>Rückmeldungen vom Bot</h3>
          <p className="klein leise">{offen.length} Vorgänge liegen beim Bot.</p>
          <div className="naechster">
            <button onClick={() => versuch(async () => {
              const r = await senden<Rueckmeldeergebnis[]>("POST", "/api/sanierung/host/rueckmeldungen-einlesen");
              setRueck(r);
              if (r.length === 0) setMeldung("Im Rückmeldeordner liegen keine Dateien.");
            })}>Rückmeldungen aus dem Ordner einlesen</button>
            <label className="datei">
              Rückmeldedatei hochladen …
              <input type="file" accept=".json" onChange={(e) => {
                const f = e.target.files?.[0];
                if (!f) return;
                const d = new FormData();
                d.append("datei", f);
                versuch(async () => setRueck([await hochladen<Rueckmeldeergebnis>("/api/sanierung/host/rueckmeldung", d)]));
                e.target.value = "";
              }} />
            </label>
          </div>
          {rueck && rueck.map((r, i) => (
            <div key={i} className={`klein ${r.ok ? "ok-text" : "rot"}`}>{r.ok ? "✓" : "✗"} {r.quelle}: {r.meldung}</div>
          ))}
          {fehlerAuftraege.length > 0 && (
            <>
              <h4 className="verlauf-titel rot">Fehler klären ({fehlerAuftraege.length})</h4>
              {fehlerAuftraege.map((a) => (
                <div key={a.id} className="hinweis warn klein">
                  <div>
                    <div>{a.fehler}</div>
                    <div className="leise">{zeitpunkt(a.rueckmeldungZeit)}</div>
                  </div>
                  <button onClick={() => { setText(""); setKlaeren({ a, art: "verwerfen" }); }}>Erneut übergeben</button>
                  <button onClick={() => { setText(""); setKlaeren({ a, art: "erledigt" }); }}>Von Hand umgesetzt</button>
                </div>
              ))}
            </>
          )}
        </section>
      </div>

        </>
      )}
      {ansicht === "betrieb" && (
      <section className="karte">
        <h3>Übergaben an den Bot</h3>
        <p className="klein leise">Je Bot wird eine Datei BotExport_&lt;Bot&gt;.json abgelegt; der Bot kann den Vorgang auch direkt über die Schnittstelle abholen.</p>
        <table className="liste">
          <thead><tr><th>Übergeben</th><th>Bot</th><th>Vorgang</th><th>Stand</th><th>Rückmeldung</th><th /></tr></thead>
          <tbody>
            {h.auftraege.map((a) => (
              <tr key={a.id}>
                <td>{zeitpunkt(a.exportZeit)}</td>
                <td>{a.bot}</td>
                <td className="klein">{a.guid}</td>
                <td>{a.status}</td>
                <td className="klein">{a.hostRueckmeldung ?? a.fehler ?? ""}</td>
                <td className="aktionen">
                  <a href={`/api/sanierung/host/auftraege/${a.id}/export`}><button>JSON</button></a>
                  {a.status === "Beim Bot" && <button onClick={() => { setText(""); setKlaeren({ a, art: "erledigt" }); }}>Von Hand umgesetzt</button>}
                </td>
              </tr>
            ))}
            {h.auftraege.length === 0 && <tr><td colSpan={6} className="leer">Noch nichts übergeben.</td></tr>}
          </tbody>
        </table>
      </section>

      )}
      {klaeren && (
        <div className="dialog-hintergrund">
          <div className="dialog">
            <h3>{klaeren.art === "erledigt" ? "Umsetzung von Hand bestätigen" : "Vorgang verwerfen und erneut übergeben"}</h3>
            <p className="klein">{klaeren.art === "erledigt"
              ? "Bitte kurz angeben, wie die Änderung im Host erfolgt ist. Die Maßnahme wird damit abgeschlossen."
              : "Der Vorgang wird verworfen; die Maßnahme erscheint wieder unter „bereit“. Vorher ggf. die Maßnahme korrigieren."}</p>
            <label className="efeld"><span>Bemerkung</span><textarea value={text} onChange={(e) => setText(e.target.value)} /></label>
            <div className="knoepfe">
              <button onClick={() => setKlaeren(null)}>Abbrechen</button>
              <button className="haupt" onClick={() => versuch(async () => {
                await senden("POST", `/api/sanierung/host/auftraege/${klaeren.a.id}/${klaeren.art}`, { text });
                setKlaeren(null);
              })}>Bestätigen</button>
            </div>
          </div>
        </div>
      )}
    </>
  );
}

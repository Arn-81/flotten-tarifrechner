import { useEffect, useMemo, useState } from "react";
import { datum, Meldungen } from "../hilfen";
import { AppFehler, fehlerText, holen, senden } from "../schnittstelle";
import { mitJahr } from "./jahrwahl";
import { gehe } from "../Shell";
import type { Entwurf, MailArt, MailKandidat, Versandergebnis } from "./typen";

const ARTEN: { art: MailArt; titel: string; text: string }[] = [
  { art: "ERSTINFORMATION", titel: "Erstinformation", text: "Eine Mail je Vermittler mit Excel-Gesamtübersicht aller seiner Kunden in der Aktion." },
  { art: "AKTIONSMAIL", titel: "Aktionsmail mit Nachtrag", text: "Je Rahmenvertrag: Angebot, Alternativen, Nachtrag und Frist. Nur für Aktionen, die die Zustimmung des Kunden brauchen." },
  { art: "ERINNERUNG", titel: "Erinnerung", text: "Für Maßnahmen beim Vermittler ohne Antwort. Setzt eine neue Frist." },
];

/** Vermittler-Mails: auswählen → Vorschau prüfen → als Datei ablegen bzw. versenden. */
export default function Mails({ art }: { art: MailArt }) {
  const [kandidaten, setKandidaten] = useState<MailKandidat[] | null>(null);
  const [gewaehlt, setGewaehlt] = useState<Set<number>>(new Set());
  const [alleZeigen, setAlleZeigen] = useState(false);
  const [vorschau, setVorschau] = useState<Entwurf[] | null>(null);
  const [index, setIndex] = useState(0);
  const [ergebnis, setErgebnis] = useState<Versandergebnis[] | null>(null);
  const [laeuft, setLaeuft] = useState(false);
  const [fehler, setFehler] = useState<{ text: string; meldungen: string[] } | null>(null);

  function laden() {
    holen<MailKandidat[]>(mitJahr(`/api/sanierung/mails/kandidaten?art=${art}`))
      .then((k) => {
        setKandidaten(k);
        setGewaehlt(new Set(k.filter((x) => !x.hindernis).map((x) => x.id)));
      })
      .catch((e) => setFehler({ text: fehlerText(e), meldungen: [] }));
  }
  useEffect(laden, [art]);

  const moeglich = useMemo(() => (kandidaten ?? []).filter((k) => !k.hindernis), [kandidaten]);
  const sichtbar = alleZeigen ? kandidaten ?? [] : moeglich;
  const beschreibung = ARTEN.find((a) => a.art === art)!;

  async function zeigen() {
    setFehler(null);
    setLaeuft(true);
    try {
      setVorschau(await senden<Entwurf[]>("POST", "/api/sanierung/mails/vorschau", { art, ids: [...gewaehlt] }));
      setIndex(0);
    } catch (e) {
      setFehler({ text: fehlerText(e), meldungen: e instanceof AppFehler ? e.meldungen : [] });
    } finally {
      setLaeuft(false);
    }
  }

  async function verschicken() {
    setFehler(null);
    setLaeuft(true);
    try {
      setErgebnis(await senden<Versandergebnis[]>("POST", "/api/sanierung/mails/senden", { art, ids: [...gewaehlt] }));
      setVorschau(null);
      laden();
    } catch (e) {
      setFehler({ text: fehlerText(e), meldungen: e instanceof AppFehler ? e.meldungen : [] });
    } finally {
      setLaeuft(false);
    }
  }

  const e = vorschau?.[index];
  const modusText = (m: string) => (m === "DATEI" ? "als .eml-Datei ablegen" : m === "TEST" ? "an das Test-Postfach senden" : "versenden");

  return (
    <>
      <div className="seitenkopf">
        <h2>Vermittler-Mails</h2>
        <div className="reiter">
          {ARTEN.map((a) => (
            <button key={a.art} className={a.art === art ? "aktiv" : ""} onClick={() => gehe("sanierung/mails/" + a.art)}>{a.titel}</button>
          ))}
        </div>
      </div>
      <p className="leise">{beschreibung.text}</p>

      {ergebnis && (
        <section className="karte">
          <h3>Ergebnis</h3>
          <table className="liste">
            <tbody>
              {ergebnis.map((r, i) => (
                <tr key={i}>
                  <td>{r.ok ? <span className="ok-text">✓</span> : <span className="rot">✗</span>}</td>
                  <td>{r.empfaenger}</td>
                  <td className="klein">{r.betreff}</td>
                  <td className="klein">{r.meldung}</td>
                </tr>
              ))}
            </tbody>
          </table>
          <button onClick={() => setErgebnis(null)}>Schließen</button>
        </section>
      )}

      <section className="karte">
        <div className="karte-kopf">
          <h3>{moeglich.length} Maßnahmen können eine {beschreibung.titel} bekommen</h3>
          <label className="haken klein"><input type="checkbox" checked={alleZeigen} onChange={(x) => setAlleZeigen(x.target.checked)} /> auch die anderen zeigen (mit Grund)</label>
        </div>
        {!kandidaten ? <div className="laden">Lade …</div> : (
          <table className="liste">
            <thead>
              <tr>
                <th><input type="checkbox" checked={moeglich.length > 0 && moeglich.every((k) => gewaehlt.has(k.id))}
                  onChange={(x) => setGewaehlt(new Set(x.target.checked ? moeglich.map((k) => k.id) : []))} /></th>
                <th>Rahmenpolice</th><th>Kunde</th><th>Vermittler</th><th>Aktion</th><th>Stand</th>
              </tr>
            </thead>
            <tbody>
              {sichtbar.map((k) => (
                <tr key={k.id}>
                  <td>
                    <input type="checkbox" disabled={!!k.hindernis} checked={gewaehlt.has(k.id)}
                      onChange={(x) => { const n = new Set(gewaehlt); if (x.target.checked) n.add(k.id); else n.delete(k.id); setGewaehlt(n); }} />
                  </td>
                  <td><a href={`#/sanierung/m/${k.id}`}>{k.rahmenpolice}</a></td>
                  <td>{k.kunde}</td>
                  <td className="klein">{k.vermittler}</td>
                  <td>{k.aktion}</td>
                  <td className="klein">{k.hindernis ? <span className="leise">{k.hindernis}</span> : k.status}</td>
                </tr>
              ))}
              {sichtbar.length === 0 && <tr><td colSpan={6} className="leer">Für diese Mail ist gerade nichts zu tun.</td></tr>}
            </tbody>
          </table>
        )}
        <Meldungen fehler={fehler?.text ?? null} meldungen={fehler?.meldungen} />
        <div className="knoepfe links">
          <button className="haupt" disabled={gewaehlt.size === 0 || laeuft} onClick={zeigen}>Vorschau für {gewaehlt.size} Auswahl</button>
        </div>
      </section>

      {vorschau && e && (
        <div className="dialog-hintergrund">
          <div className="dialog breit">
            <div className="karte-kopf">
              <h3>Vorschau {index + 1} von {vorschau.length}</h3>
              <div>
                <button disabled={index === 0} onClick={() => setIndex(index - 1)}>‹</button>
                <button disabled={index === vorschau.length - 1} onClick={() => setIndex(index + 1)}>›</button>
              </div>
            </div>
            <table className="kopfdaten">
              <tbody>
                <tr><th>An</th><td>{e.an.join("; ")} <span className="leise">({e.empfaenger})</span></td></tr>
                {e.cc.length > 0 && <tr><th>Cc</th><td>{e.cc.join("; ")}</td></tr>}
                <tr><th>Betreff</th><td>{e.betreff}</td></tr>
                {e.frist && <tr><th>Frist</th><td>{datum(e.frist)}</td></tr>}
                <tr><th>Anlagen</th><td>{e.anlagen.map((a) => <div key={a.dateiname} className={a.vorhanden ? "" : "warn-text"}>{a.dateiname}{!a.vorhanden && " – fehlt"}</div>)}</td></tr>
              </tbody>
            </table>
            {e.warnungen.length > 0 && <div className="hinweis warn klein">Fehlende Anlagen werden im Testbetrieb nur gemeldet; im Echtbetrieb wird die Mail nicht verschickt.</div>}
            <div className="mailvorschau" dangerouslySetInnerHTML={{ __html: e.html }} />
            <div className="knoepfe">
              <button onClick={() => setVorschau(null)}>Abbrechen</button>
              <button className="haupt" disabled={laeuft} onClick={verschicken}>
                {vorschau.length} Mail{vorschau.length === 1 ? "" : "s"} {modusText(e.modus)}
              </button>
            </div>
          </div>
        </div>
      )}
    </>
  );
}

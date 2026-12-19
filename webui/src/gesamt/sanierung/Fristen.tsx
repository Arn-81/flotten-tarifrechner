import { useEffect, useState } from "react";
import { datum, Meldungen } from "../hilfen";
import { fehlerText, holen, senden } from "../schnittstelle";
import { mitJahr } from "./jahrwahl";
import { gehe } from "../Shell";
import type { Ausfuehrung, FristZeile } from "./typen";

const LAGEN: { code: string; titel: string; text: string }[] = [
  { code: "FOLGE_FAELLIG", titel: "Frist abgelaufen – Folge ausführen", text: "Keine Antwort bis zum Ende der (Erinnerungs-)Frist. Die Folge wird wie im bisherigen Verfahren gesetzt und die Maßnahme erledigt." },
  { code: "ERINNERUNG_FAELLIG", titel: "Erinnerung fällig", text: "Die erste Frist ist abgelaufen. Als Nächstes geht eine Erinnerung an den Vermittler." },
  { code: "RUECKMELDUNG_UEBERNEHMEN", titel: "Antwort liegt vor", text: "Der Vermittler hat geantwortet. Bitte in der Maßnahme übernehmen." },
  { code: "WARTEN", titel: "Frist läuft", text: "" },
];

/** Fristen der Vermittler-Rückmeldung und Folge nach Fristablauf (Sammelbestätigung). */
export default function Fristen() {
  const [zeilen, setZeilen] = useState<FristZeile[] | null>(null);
  const [gewaehlt, setGewaehlt] = useState<Set<number>>(new Set());
  const [ergebnis, setErgebnis] = useState<Ausfuehrung[] | null>(null);
  const [bestaetigen, setBestaetigen] = useState(false);
  const [laeuft, setLaeuft] = useState(false);
  const [fehler, setFehler] = useState<string | null>(null);

  function laden() {
    holen<FristZeile[]>(mitJahr("/api/sanierung/fristen"))
      .then((z) => {
        setZeilen(z);
        setGewaehlt(new Set(z.filter((x) => x.lageCode === "FOLGE_FAELLIG").map((x) => x.massnahme.id)));
      })
      .catch((e) => setFehler(fehlerText(e)));
  }
  useEffect(laden, []);

  async function ausfuehren() {
    setLaeuft(true);
    setFehler(null);
    try {
      setErgebnis(await senden<Ausfuehrung[]>("POST", mitJahr("/api/sanierung/fristen/ausfuehren"), { ids: [...gewaehlt] }));
      setBestaetigen(false);
      laden();
    } catch (e) {
      setFehler(fehlerText(e));
    } finally {
      setLaeuft(false);
    }
  }

  if (!zeilen) return fehler ? <Meldungen fehler={fehler} /> : <div className="laden">Lade …</div>;
  const erinnerungen = zeilen.filter((z) => z.lageCode === "ERINNERUNG_FAELLIG").length;

  return (
    <>
      <div className="seitenkopf">
        <h2>Fristen</h2>
        <span className="leise">{zeilen.length} Maßnahmen liegen beim Vermittler</span>
      </div>
      <Meldungen fehler={fehler} />
      {ergebnis && (
        <section className="karte">
          <h3>Ausgeführt</h3>
          {ergebnis.map((r) => (
            <div key={r.massnahmeId} className={r.ok ? "" : "rot"}>
              {r.ok ? "✓" : "✗"} {r.rahmenpolice}: {r.meldung}
            </div>
          ))}
          <button onClick={() => setErgebnis(null)}>Schließen</button>
        </section>
      )}
      {LAGEN.map((l) => {
        const z = zeilen.filter((x) => x.lageCode === l.code);
        if (z.length === 0) return null;
        const folge = l.code === "FOLGE_FAELLIG";
        return (
          <section key={l.code} className="karte">
            <div className="karte-kopf">
              <h3>{l.titel} ({z.length})</h3>
              {l.code === "ERINNERUNG_FAELLIG" && <button className="haupt" onClick={() => gehe("sanierung/mails/ERINNERUNG")}>{erinnerungen} Erinnerungen vorbereiten</button>}
              {folge && <button className="haupt" disabled={gewaehlt.size === 0} onClick={() => setBestaetigen(true)}>Folge für {gewaehlt.size} ausführen</button>}
            </div>
            {l.text && <p className="klein leise">{l.text}</p>}
            <table className="liste">
              <thead>
                <tr>{folge && <th />}<th>Rahmenpolice</th><th>Kunde</th><th>Aktion</th><th>Frist</th><th>{folge ? "Folge" : "Hinweis"}</th></tr>
              </thead>
              <tbody>
                {z.map((x) => (
                  <tr key={x.massnahme.id}>
                    {folge && (
                      <td><input type="checkbox" checked={gewaehlt.has(x.massnahme.id)} onChange={(e) => { const n = new Set(gewaehlt); if (e.target.checked) n.add(x.massnahme.id); else n.delete(x.massnahme.id); setGewaehlt(n); }} /></td>
                    )}
                    <td><a href={`#/sanierung/m/${x.massnahme.id}`}>{x.massnahme.rahmenpolice}</a></td>
                    <td>{x.massnahme.kunde}</td>
                    <td>{x.massnahme.aktion}</td>
                    <td>{datum(x.frist)}</td>
                    <td className="klein">{folge ? x.folge : x.massnahme.rueckmeldung ?? ""}{x.hinweis && <div className="warn-text">{x.hinweis}</div>}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </section>
        );
      })}
      {zeilen.length === 0 && <div className="karte leise">Zurzeit liegt keine Maßnahme beim Vermittler.</div>}

      {bestaetigen && (
        <div className="dialog-hintergrund">
          <div className="dialog">
            <h3>Folge ausführen?</h3>
            <p>Für {gewaehlt.size} Maßnahmen wird die Folge gesetzt (Kündigung bzw. Umsetzung wie angekündigt) und die Maßnahme erledigt. Danach geht sie an Bot Sandra.</p>
            <p className="klein leise">Eine Maßnahme kann bei Bedarf wieder geöffnet werden, solange sie nicht beim Bot liegt.</p>
            <div className="knoepfe">
              <button onClick={() => setBestaetigen(false)}>Abbrechen</button>
              <button className="haupt" disabled={laeuft} onClick={ausfuehren}>Ausführen</button>
            </div>
          </div>
        </div>
      )}
    </>
  );
}

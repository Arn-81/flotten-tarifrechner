import { useEffect, useState } from "react";
import { datum, Meldungen } from "../hilfen";
import { fehlerText, holen, senden } from "../schnittstelle";

interface Spalte { titel: string; zuschlag: string; khSb: string; vkSb: string; tkSb: string; gewinnbeteiligung: string; variante: number | null }
interface Sicht {
  rahmenpolice: string;
  kunde: string;
  vermittler: string | null;
  aktion: string;
  umsetzungZum: string | null;
  frist: string | null;
  angebot: Spalte[];
  offen: boolean;
  bisherigeAntwort: string | null;
  bisherigerText: string | null;
  antworten: { wert: string; text: string }[];
}

/** Seite für Vermittler hinter dem Link aus der Aktionsmail. Ohne Anmeldung, eine Frage, eine Antwort. */
export default function Rueckmeldung({ token }: { token: string }) {
  const [s, setS] = useState<Sicht | null>(null);
  const [antwort, setAntwort] = useState("");
  const [variante, setVariante] = useState<number | null>(null);
  const [text, setText] = useState("");
  const [fehler, setFehler] = useState<string | null>(null);
  const [gesendet, setGesendet] = useState(false);
  const [laeuft, setLaeuft] = useState(false);
  const pfad = `/api/oeffentlich/rueckmeldung/${encodeURIComponent(token)}`;

  useEffect(() => {
    // Sitzung abfragen, damit das CSRF-Cookie gesetzt ist
    fetch("/api/sitzung", { credentials: "same-origin" }).finally(() =>
      holen<Sicht>(pfad).then(setS).catch((e) => setFehler(fehlerText(e))));
  }, [pfad]);

  async function absenden() {
    setLaeuft(true);
    setFehler(null);
    try {
      setS(await senden<Sicht>("POST", pfad, { antwort, variante, text }));
      setGesendet(true);
    } catch (e) {
      setFehler(fehlerText(e));
    } finally {
      setLaeuft(false);
    }
  }

  const zeilen: { titel: string; wert: (x: Spalte) => string }[] = [
    { titel: "Beitragsanpassung", wert: (x) => x.zuschlag },
    { titel: "Selbstbeteiligung Kfz-Haftpflicht", wert: (x) => x.khSb },
    { titel: "Selbstbeteiligung Vollkasko", wert: (x) => x.vkSb },
    { titel: "Selbstbeteiligung Teilkasko", wert: (x) => x.tkSb },
    { titel: "Gewinnbeteiligung", wert: (x) => x.gewinnbeteiligung },
  ];

  return (
    <div className="rueckmeldeseite">
      <div className="karte">
        <img className="logo" src="/logo-wuerttembergische.png" alt="Württembergische" onError={(e) => (e.currentTarget.style.display = "none")} />
        {!s && !fehler && <div className="laden">Lade …</div>}
        {!s && fehler && <Meldungen fehler={fehler} />}
        {s && (
          <>
            <h2>Rückmeldung zum Kfz-Flotten-Rahmenvertrag</h2>
            <p><b>{s.rahmenpolice}</b> · {s.kunde}<br /><span className="leise">{s.aktion}{s.umsetzungZum && ` zum ${datum(s.umsetzungZum)}`}</span></p>
            <table className="liste">
              <thead><tr><th />{s.angebot.map((a) => <th key={a.titel} className="r">{a.titel}</th>)}</tr></thead>
              <tbody>
                {zeilen.filter((z) => s.angebot.some((a) => z.wert(a))).map((z) => (
                  <tr key={z.titel}><td>{z.titel}</td>{s.angebot.map((a) => <td key={a.titel} className="r">{z.wert(a)}</td>)}</tr>
                ))}
              </tbody>
            </table>
            {gesendet && <div className="hinweis ok">Vielen Dank, Ihre Rückmeldung ist bei uns eingegangen. Den unterschriebenen Nachtrag senden Sie bitte weiterhin per E-Mail.</div>}
            {!s.offen && !gesendet && <div className="hinweis">Zu diesem Vertrag ist bereits entschieden. Bei Fragen wenden Sie sich bitte an Ihren Ansprechpartner.</div>}
            {s.offen && !gesendet && (
              <>
                {s.bisherigeAntwort && <p className="klein leise">Bisher gemeldet: {s.bisherigeAntwort}. Eine neue Antwort ersetzt sie.</p>}
                <h3>Wie hat sich Ihr Kunde entschieden?</h3>
                {s.antworten.map((a) => (
                  <label key={a.wert} className="haken"><input type="radio" name="antwort" checked={antwort === a.wert} onChange={() => setAntwort(a.wert)} /> {a.text}</label>
                ))}
                {antwort === "ALTERNATIVE" && (
                  <label className="efeld"><span>Welche Alternative?</span>
                    <select value={variante ?? ""} onChange={(e) => setVariante(e.target.value ? Number(e.target.value) : null)}>
                      <option value="">– bitte wählen –</option>
                      {s.angebot.filter((a) => a.variante).map((a) => <option key={a.titel} value={a.variante!}>{a.titel}</option>)}
                    </select>
                  </label>
                )}
                <label className="efeld"><span>{antwort === "RUECKFRAGE" ? "Ihre Frage" : "Nachricht (optional)"}</span><textarea value={text} onChange={(e) => setText(e.target.value)} /></label>
                {s.frist && <p className="klein leise">Bitte bis {datum(s.frist)}. Den unterschriebenen Nachtrag senden Sie bitte zusätzlich per E-Mail.</p>}
                <Meldungen fehler={fehler} />
                <button className="haupt" disabled={!antwort || laeuft || (antwort === "ALTERNATIVE" && !variante) || (antwort === "RUECKFRAGE" && !text.trim())} onClick={absenden}>Rückmeldung senden</button>
              </>
            )}
          </>
        )}
      </div>
    </div>
  );
}

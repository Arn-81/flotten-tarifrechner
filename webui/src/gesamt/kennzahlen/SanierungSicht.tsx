import { useEffect, useState } from "react";
import { datum, Meldungen, zeitpunkt } from "../hilfen";
import { fehlerText, holen } from "../schnittstelle";
import { gehe } from "../Shell";
import { Anteile, Linien, Verbrauch } from "./Diagramme";
import { abfrage, anzahl, euroRund, Kacheln, quote, Zahl, type Drill, type Filter } from "./Kennzahlen";
import type { SanierungBericht, Sicht } from "./typen";

/** Drei Gruppen für die Zeitreihe; die einzelnen Stände stehen im Tooltip. */
const GRUPPEN = [
  { name: "In Vorbereitung", status: ["Offen", "In Bearbeitung"] },
  { name: "Beim Vermittler", status: ["Beim Vermittler"] },
  { name: "Entschieden", status: ["Erledigt", "Geschlossen"] },
];

/** Kennzahlen der Sanierung (REP-02). */
export default function SanierungSicht({ filter, sicht, onDrill }: { filter: Filter; sicht: Sicht; onDrill: (d: Drill) => void }) {
  const [b, setB] = useState<SanierungBericht | null>(null);
  const [fehler, setFehler] = useState<string | null>(null);
  const q = abfrage(filter, "sanierung");

  useEffect(() => {
    setFehler(null);
    holen<{ bericht: SanierungBericht }>(`/api/dashboard/sanierung?${q}`).then((a) => setB(a.bericht)).catch((e) => setFehler(fehlerText(e)));
  }, [q]);

  if (fehler) return <Meldungen fehler={fehler} />;
  if (!b) return <div className="laden">Lade …</div>;

  const z = b.zeitreihe;
  const r = b.rueckmeldungen;

  return (
    <>
      <Kacheln kacheln={b.kacheln} onDrill={onDrill} />

      <div className="spalten gleich">
        <section className="karte">
          <h3>Stand der Maßnahmen im Zeitverlauf</h3>
          {z.length === 0 ? <p className="leise">Keine Maßnahmen im gewählten Zeitraum.</p> : (
            <Linien
              beschreibung="Anzahl Maßnahmen je Woche: in Vorbereitung, beim Vermittler, entschieden"
              achse={z.map((p) => datum(p.datum).slice(0, 6))}
              reihen={GRUPPEN.map((g) => ({ name: g.name, werte: z.map((p) => g.status.reduce((s, st) => s + (p.jeStatus[st] ?? 0), 0)) }))}
              tooltipTitel={(i) => `Stand ${datum(z[i].datum)}`}
              tooltipZusatz={(i) => b.statusReihenfolge.map((st) => ({ text: `davon ${st}`, wert: z[i].jeStatus[st] ?? 0 }))}
              onWahl={(i) => onDrill({ titel: `Maßnahmen am ${datum(z[i].datum)}`, auswahl: { woche: z[i].datum } })}
            />
          )}
        </section>

        <section className="karte">
          <div className="karte-kopf">
            <h3>Rückmeldungen der Vermittler</h3>
            <span className="klein leise">Quote {quote(r.quote)}</span>
          </div>
          <p className="klein leise">
            {anzahl(r.angeschrieben)} Vermittler angeschrieben, {anzahl(r.mitAntwort)} haben geantwortet.{" "}
            {r.ueberfaellig > 0 && (
              <Zahl wert={r.ueberfaellig} text={`${anzahl(r.ueberfaellig)} mit abgelaufener Frist`} titel="Frist abgelaufen, keine Antwort" auswahl={{ fristAbgelaufen: "ja" }} onDrill={onDrill} />
            )}
          </p>
          <Anteile zeilen={r.jeAntwort.map((a) => ({ text: a.text, anzahl: a.anzahl, onWahl: () => onDrill({ titel: `Rückmeldung: ${a.text}`, auswahl: a.auswahl }) }))} leer="Noch niemand angeschrieben." />
          {r.jeWeg.length > 0 && (
            <p className="klein leise">
              Erfasst {r.jeWeg.map((w, i) => (
                <span key={w.schluessel}>{i > 0 && ", "}<Zahl wert={w.anzahl} titel={`Rückmeldung ${w.text}`} auswahl={w.auswahl} onDrill={onDrill} /> {w.text}</span>
              ))}
            </p>
          )}
        </section>
      </div>

      <section className="karte">
        <div className="karte-kopf">
          <h3>Je Aktion</h3>
        </div>
        <div className="tabellen-rahmen">
          <table className="liste">
            <thead>
              <tr>
                <th>Aktion</th>
                <th className="r">Maßnahmen</th>
                <th className="r">In Vorbereitung</th>
                <th className="r">Beim Vermittler</th>
                <th className="r">Entschieden</th>
                <th className="r">Kündigungen</th>
                {sicht.betraege && <th className="r">Jahresbeitrag</th>}
                {sicht.betraege && <th className="r">Gesamtergebnis</th>}
              </tr>
            </thead>
            <tbody>
              {b.jeAktion.map((a) => (
                <tr key={a.aktionName}>
                  <td>{a.aktion}</td>
                  <td className="r"><Zahl wert={a.anzahl} titel={a.aktion} auswahl={a.auswahl} onDrill={onDrill} /></td>
                  <td className="r"><Zahl wert={a.offen} titel={`${a.aktion} · in Vorbereitung`} auswahl={{ ...a.auswahl, stand: "vorbereiten" }} onDrill={onDrill} /></td>
                  <td className="r"><Zahl wert={a.beimVermittler} titel={`${a.aktion} · beim Vermittler`} auswahl={{ ...a.auswahl, stand: "vermittler" }} onDrill={onDrill} /></td>
                  <td className="r"><Zahl wert={a.entschieden} titel={`${a.aktion} · entschieden`} auswahl={{ ...a.auswahl, stand: "entschieden" }} onDrill={onDrill} /></td>
                  <td className="r"><Zahl wert={a.kuendigungen} titel={`${a.aktion} · Kündigungen`} auswahl={{ ...a.auswahl, kuendigung: "ja" }} onDrill={onDrill} /></td>
                  {sicht.betraege && <td className="r">{euroRund(a.jbb)}</td>}
                  {sicht.betraege && <td className="r">{euroRund(a.gesamtergebnis)}</td>}
                </tr>
              ))}
              {b.jeAktion.length === 0 && <tr><td colSpan={8} className="leer">Keine Maßnahmen im gewählten Zeitraum.</td></tr>}
            </tbody>
          </table>
        </div>
      </section>

      {b.budget.length > 0 && (
        <section className="karte">
          <div className="karte-kopf">
            <h3>Budget und Verwendung</h3>
            {sicht.art === "ZENTRALE" && <span className="klein leise">Rahmen pflegen unter Sanierung, Einstellungen</span>}
          </div>
          <div className="tabellen-rahmen">
            <table className="liste">
              <thead>
                <tr>
                  <th>Vertriebsweg</th>
                  <th>RD / VD</th>
                  <th>Budget</th>
                  <th className="r">Rahmen</th>
                  <th className="r">Verwendet</th>
                  <th className="r">Rest</th>
                  <th>Auslastung</th>
                  <th className="r">Maßnahmen</th>
                </tr>
              </thead>
              <tbody>
                {b.budget.map((x) => (
                  <tr key={`${x.art}|${x.vertriebsweg}|${x.einheit}`}>
                    <td>{x.vertriebsweg}</td>
                    <td>{x.einheit}</td>
                    <td className="klein">{x.art}</td>
                    <td className="r">{euroRund(x.rahmen)}</td>
                    <td className="r">{euroRund(x.verbrauch)}</td>
                    <td className={`r ${x.rest < 0 ? "rot" : ""}`}>{euroRund(x.rest)}</td>
                    <td className="quote-zelle"><Verbrauch rahmen={x.rahmen} verbrauch={x.verbrauch} />{x.quote === null ? (x.verbrauch > 0 ? "ohne Rahmen" : "") : quote(x.quote)}</td>
                    <td className="r"><Zahl wert={x.massnahmen} titel={`Budget ${x.art} · ${x.einheit}`} auswahl={x.auswahl} onDrill={onDrill} /></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      )}

      {sicht.art !== "AGENTUR" && (b.abweichungen.length > 0 || b.abweichungsgruende.length > 0) && (
        <div className="spalten">
          <section className="karte">
            <h3>Abweichung vom erwarteten Ergebnis</h3>
            <p className="klein leise">Maßnahmen, deren Gesamtergebnis von der ursprünglichen Erwartung der Sparte abweicht.</p>
            <div className="tabellen-rahmen kurz">
              <table className="liste">
                <thead>
                  <tr><th>Kunde</th><th className="r">Erwartung</th><th className="r">Ergebnis</th><th className="r">Abweichung</th><th>Begründung</th></tr>
                </thead>
                <tbody>
                  {b.abweichungen.map((a) => (
                    <tr key={a.id} className={sicht.detailLinks ? "klickbar" : ""} onClick={() => sicht.detailLinks && gehe(`sanierung/m/${a.id}`)}>
                      <td>{a.kunde}<div className="klein leise">{a.rahmenpolice}</div></td>
                      <td className="r">{euroRund(a.erwartung)}</td>
                      <td className="r">{euroRund(a.gesamtergebnis)}</td>
                      <td className={`r ${a.abweichung < 0 ? "rot" : "gruen"}`}>{euroRund(a.abweichung)}</td>
                      <td className="klein">{a.gruende.length ? a.gruende.join(", ") : <span className="warn-text">noch nicht begründet</span>}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </section>
          <section className="karte">
            <h3>Begründete Abweichungen</h3>
            <Anteile
              zeilen={b.abweichungsgruende.map((g) => ({ text: g.grund, anzahl: g.anzahl, zusatz: euroRund(g.betrag), onWahl: () => onDrill({ titel: `Abweichung: ${g.grund}`, auswahl: g.auswahl }) }))}
              leer="Noch keine Abweichung begründet."
            />
          </section>
        </div>
      )}

      <div className="spalten gleich">
        <section className="karte">
          <h3>Kündigungen</h3>
          <Anteile zeilen={b.kuendigungen.map((k) => ({ text: k.text, anzahl: k.anzahl, onWahl: () => onDrill({ titel: `Kündigung ${k.text}`, auswahl: k.auswahl }) }))} leer="Keine Kündigungen im gewählten Zeitraum." />
        </section>
        {b.bot && (
          <section className="karte">
            <div className="karte-kopf">
              <h3>Umsetzung im Host (Bot Sandra)</h3>
              {b.bot.letzteRueckmeldung && <span className="klein leise">letzte Rückmeldung {zeitpunkt(b.bot.letzteRueckmeldung)}</span>}
            </div>
            <p className="klein leise">
              {anzahl(b.bot.wartend)} Maßnahmen warten noch auf die Übergabe an den Bot.
              {b.bot.fehler > 0 && <span className="rot"> {anzahl(b.bot.fehler)} mit Fehler.</span>}
            </p>
            <Anteile zeilen={b.bot.jeStatus.map((s) => ({ text: s.text, anzahl: s.anzahl, onWahl: () => onDrill({ titel: `Bot: ${s.text}`, auswahl: s.auswahl }) }))} leer="Noch nichts an den Bot übergeben." />
          </section>
        )}
      </div>

      <section className="karte">
        <div className="karte-kopf">
          <h3>Offene Vorgänge</h3>
          <span className="klein leise">{anzahl(b.offen.length)} offen, älteste Frist zuerst</span>
        </div>
        <div className="tabellen-rahmen kurz">
          <table className="liste">
            <thead>
              <tr><th>Kunde</th><th>Vermittler</th><th>Aktion</th><th>Stand</th><th>Frist</th><th>Sachbearbeitung</th></tr>
            </thead>
            <tbody>
              {b.offen.map((v) => (
                <tr key={v.id} className={sicht.detailLinks ? "klickbar" : ""} onClick={() => sicht.detailLinks && gehe(`sanierung/m/${v.id}`)}>
                  <td>{v.kunde}<div className="klein leise">{v.rahmenpolice}</div></td>
                  <td className="klein">{v.vermittler}</td>
                  <td className="klein">{v.aktion}</td>
                  <td className="klein">{v.status}</td>
                  <td className={v.tageBisFrist !== null && v.tageBisFrist < 0 ? "rot" : ""}>{datum(v.frist)}</td>
                  <td className="klein">{v.sachbearbeiter}</td>
                </tr>
              ))}
              {b.offen.length === 0 && <tr><td colSpan={6} className="leer">Keine offenen Vorgänge.</td></tr>}
            </tbody>
          </table>
        </div>
      </section>
    </>
  );
}

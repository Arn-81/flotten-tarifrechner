import { useEffect, useState } from "react";
import { Meldungen } from "../hilfen";
import { fehlerText, holen } from "../schnittstelle";
import { gehe } from "../Shell";
import { Anteile, Linien } from "./Diagramme";
import { abfrage, AnfrageTabelle, anzahl, euroRund, Kacheln, quote, Zahl, type Drill, type Filter } from "./Kennzahlen";
import type { AnbahnungBericht, Sicht } from "./typen";

const MONATE = ["Jan", "Feb", "Mär", "Apr", "Mai", "Jun", "Jul", "Aug", "Sep", "Okt", "Nov", "Dez"];

const FAELLIG_TOEPFE = [
  { schluessel: "ueberfaellig", text: "Beginn erreicht, Angebot fehlt" },
  { schluessel: "bald", text: "Beginn in den nächsten 30 Tagen" },
  { schluessel: "spaeter", text: "Beginn später" },
  { schluessel: "vorbei", text: "Beginn vorbei, Angebot liegt beim Kunden" },
  { schluessel: "ohne", text: "ohne Versicherungsbeginn" },
];

/** Kennzahlen der Antragsstrecke (REP-01 und Erweiterungen). */
export default function AnbahnungSicht({ filter, sicht, onDrill }: { filter: Filter; sicht: Sicht; onDrill: (d: Drill) => void }) {
  const [b, setB] = useState<AnbahnungBericht | null>(null);
  const [fehler, setFehler] = useState<string | null>(null);
  const [dimension, setDimension] = useState("segment");
  const q = abfrage(filter, "anfragen");

  useEffect(() => {
    setFehler(null);
    holen<{ bericht: AnbahnungBericht }>(`/api/dashboard/anbahnung?${q}`).then((a) => setB(a.bericht)).catch((e) => setFehler(fehlerText(e)));
  }, [q]);

  if (fehler) return <Meldungen fehler={fehler} />;
  if (!b) return <div className="laden">Lade …</div>;

  const m = b.matrix;
  const gruppen = [...new Set(m.spalten.map((s) => s.segmentText))];
  const dim = b.gewinnVerlust.find((d) => d.schluessel === dimension) ?? b.gewinnVerlust[0];
  const toepfe = FAELLIG_TOEPFE.map((t) => ({ ...t, anzahl: b.faellig.filter((v) => v.faelligkeit === t.schluessel).length }));
  const dringend = b.faellig.filter((v) => v.faelligkeit === "ueberfaellig" || v.faelligkeit === "bald").slice(0, 8);
  const jahr = filter.jahr === "0" ? null : filter.jahr;

  const blockMatrix = (
      <section className="karte">
        <div className="karte-kopf">
          <h3>Anfragen nach Status, Segment und Versicherungsbeginn</h3>
          <span className="klein leise">Aufbau wie die bisherige Excel-Auswertung · Zahl anklicken zeigt die Anfragen</span>
        </div>
        <div className="tabellen-rahmen">
          <table className="liste matrix">
            <thead>
              <tr>
                <th rowSpan={2} />
                {gruppen.map((g) => <th key={g} colSpan={3} className="gruppe">{g}</th>)}
              </tr>
              <tr>
                {m.spalten.map((s, i) => <th key={i} className={`r ${s.beginn === null ? "gesamt" : ""}`}>{s.beginnText}</th>)}
              </tr>
            </thead>
            <tbody>
              {m.zeilen.map((z) => (
                <tr key={z.titel} className={z.summe ? "summe" : z.davon ? "davon" : ""}>
                  <td>{z.titel}</td>
                  {z.zellen.map((c, i) => (
                    <td key={i} className={`r ${m.spalten[i].beginn === null ? "gesamt" : ""}`}>
                      <Zahl wert={c.anzahl} titel={`${z.titel} · ${m.spalten[i].segmentText} · ${m.spalten[i].beginnText}`} auswahl={c.auswahl} onDrill={onDrill} />
                      {sicht.betraege && c.anzahl > 0 && <div className="klein leise">{euroRund(c.summe)}</div>}
                    </td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        {m.ohneZuordnung.anzahl > 0 && (
          <p className="klein leise">
            Nicht in der Tabelle:{" "}
            <Zahl wert={m.ohneZuordnung.anzahl} text={`${anzahl(m.ohneZuordnung.anzahl)} Anfragen`} titel="Anfragen ohne Zuordnung" auswahl={m.ohneZuordnung.auswahl} onDrill={onDrill} />{" "}
            ohne Angabe zur Vorversicherung oder zum Versicherungsbeginn. Die Access-Auswertung lässt sie ebenfalls weg.
          </p>
        )}
      </section>
  );
  const blockFaellig = (
        <section className="karte">
          <div className="karte-kopf">
            <h3>Offene Anfragen nach Fälligkeit</h3>
            <span className="klein leise">alle Jahre</span>
          </div>
          <Anteile
            zeilen={toepfe.map((t) => ({ text: t.text, anzahl: t.anzahl, onWahl: () => onDrill({ titel: `Offene Anfragen: ${t.text}`, auswahl: { faellig: t.schluessel } }) }))}
            leer="Keine offenen Anfragen."
          />
          {dringend.length > 0 && (
            <>
              <h4 className="verlauf-titel">Als Nächstes dran</h4>
              <AnfrageTabelle liste={dringend} sicht={sicht} kurz onOeffnen={(id) => gehe(`anfragen/${id}`)} />
            </>
          )}
        </section>
  );
  const blockVerlauf = (
        <section className="karte">
          <h3>Verlauf {jahr ?? "aller Jahre"}</h3>
          {b.verlauf.length === 0 ? <p className="leise">Keine Anfragen im gewählten Zeitraum.</p> : (
            <Linien
              art="saeule"
              beschreibung="Anfragen je Monat: eingegangen, Angebot abgegeben, angenommen"
              achse={b.verlauf.map((v) => monatKurz(v.monat, jahr === null))}
              reihen={[
                { name: "Eingegangen", werte: b.verlauf.map((v) => v.eingegangen) },
                { name: "Angebot abgegeben", werte: b.verlauf.map((v) => v.abgegeben) },
                { name: "Angenommen", werte: b.verlauf.map((v) => v.angenommen) },
              ]}
              tooltipTitel={(i) => monatLang(b.verlauf[i].monat)}
              tooltipZusatz={(i) => [{ text: "Nicht angenommen", wert: b.verlauf[i].verloren }]}
              onWahl={(i) => onDrill({ titel: `Eingegangen im ${monatLang(b.verlauf[i].monat)}`, auswahl: { monat: b.verlauf[i].monat, monatArt: "eingang" } })}
            />
          )}
        </section>
  );
  const blockGewinn = (
      <section className="karte">
        <div className="karte-kopf">
          <h3>Gewonnen und verloren</h3>
          <div className="reiter klein">
            {b.gewinnVerlust.map((d) => (
              <button key={d.schluessel} className={d.schluessel === dim?.schluessel ? "aktiv" : ""} onClick={() => setDimension(d.schluessel)}>{d.titel}</button>
            ))}
          </div>
        </div>
        <p className="klein leise">Abgegebene Angebote mit Ergebnis im gewählten Zeitraum, aufgeteilt nach {dim?.titel}.{sicht.quoten ? " Trefferquote = angenommen geteilt durch entschieden." : ""}</p>
        {dim && (
          <div className="tabellen-rahmen">
            <table className="liste">
              <thead>
                <tr>
                  <th>{dim.titel}</th>
                  <th className="r">Angenommen</th>
                  <th className="r">Nicht angenommen</th>
                  <th className="r">Keine Rückmeldung</th>
                  {sicht.quoten && <th>Trefferquote</th>}
                  {sicht.betraege && <th className="r">Volumen gewonnen</th>}
                  {sicht.betraege && <th className="r">Volumen verloren</th>}
                </tr>
              </thead>
              <tbody>
                {dim.zeilen.map((z) => (
                  <tr key={z.merkmal}>
                    <td>{z.merkmal}</td>
                    <td className="r"><Zahl wert={z.gewonnen} titel={`Angenommen · ${z.merkmal}`} auswahl={z.auswahlGewonnen} onDrill={onDrill} /></td>
                    <td className="r"><Zahl wert={z.verloren} titel={`Nicht angenommen · ${z.merkmal}`} auswahl={z.auswahlVerloren} onDrill={onDrill} /></td>
                    <td className="r">{anzahl(z.keineRueckmeldung)}</td>
                    {sicht.quoten && (
                      <td className="quote-zelle">
                        <span className="quote-balken"><span style={{ width: `${z.trefferquote ?? 0}%` }} /></span>
                        {quote(z.trefferquote)}
                      </td>
                    )}
                    {sicht.betraege && <td className="r">{euroRund(z.volumenGewonnen)}</td>}
                    {sicht.betraege && <td className="r">{euroRund(z.volumenVerloren)}</td>}
                  </tr>
                ))}
                {dim.zeilen.length === 0 && <tr><td colSpan={7} className="leer">Noch keine entschiedenen Angebote im gewählten Zeitraum.</td></tr>}
              </tbody>
            </table>
          </div>
        )}
      </section>
  );

  // Agentur und Führungskraft: zuerst, was offen ist und ansteht; die Excel-Matrix nur noch aufklappbar.
  if (sicht.art !== "ZENTRALE") {
    return (
      <>
        <section className="karte hervor">
          <div className="karte-kopf">
            <h3>Offene Anfragen: was als Nächstes ansteht</h3>
            <span className="klein leise">alle Jahre</span>
          </div>
          <Anteile
            zeilen={toepfe.map((t) => ({ text: t.text, anzahl: t.anzahl, onWahl: () => onDrill({ titel: `Offene Anfragen: ${t.text}`, auswahl: { faellig: t.schluessel } }) }))}
            leer="Keine offenen Anfragen."
          />
          {dringend.length > 0 && (
            <>
              <h4 className="verlauf-titel">Als Nächstes dran</h4>
              <AnfrageTabelle liste={dringend} sicht={sicht} kurz onOeffnen={(id) => gehe(`anfragen/${id}`)} />
            </>
          )}
        </section>
        <Kacheln kacheln={b.kacheln} onDrill={onDrill} />
        <div className="spalten gleich">
        <section className="karte">
          <h3>Verlauf {jahr ?? "aller Jahre"}</h3>
          {b.verlauf.length === 0 ? <p className="leise">Keine Anfragen im gewählten Zeitraum.</p> : (
            <Linien
              art="saeule"
              beschreibung="Anfragen je Monat: eingegangen, Angebot abgegeben, angenommen"
              achse={b.verlauf.map((v) => monatKurz(v.monat, jahr === null))}
              reihen={[
                { name: "Eingegangen", werte: b.verlauf.map((v) => v.eingegangen) },
                { name: "Angebot abgegeben", werte: b.verlauf.map((v) => v.abgegeben) },
                { name: "Angenommen", werte: b.verlauf.map((v) => v.angenommen) },
              ]}
              tooltipTitel={(i) => monatLang(b.verlauf[i].monat)}
              tooltipZusatz={(i) => [{ text: "Nicht angenommen", wert: b.verlauf[i].verloren }]}
              onWahl={(i) => onDrill({ titel: `Eingegangen im ${monatLang(b.verlauf[i].monat)}`, auswahl: { monat: b.verlauf[i].monat, monatArt: "eingang" } })}
            />
          )}
        </section>
          <section className="karte">
            <h3>Ergebnisse</h3>
            <p className="klein leise">Abgegebene Angebote mit Rückmeldung, aufgeteilt nach {dim?.titel}.</p>
            {dim && (
              <table className="liste">
                <thead><tr><th>{dim.titel}</th><th className="r">Angenommen</th><th className="r">Nicht angenommen</th><th className="r">Keine Rückmeldung</th></tr></thead>
                <tbody>
                  {dim.zeilen.map((z) => (
                    <tr key={z.merkmal}><td>{z.merkmal}</td><td className="r"><Zahl wert={z.gewonnen} titel={`Angenommen · ${z.merkmal}`} auswahl={z.auswahlGewonnen} onDrill={onDrill} /></td><td className="r"><Zahl wert={z.verloren} titel={`Nicht angenommen · ${z.merkmal}`} auswahl={z.auswahlVerloren} onDrill={onDrill} /></td><td className="r">{anzahl(z.keineRueckmeldung)}</td></tr>
                  ))}
                  {dim.zeilen.length === 0 && <tr><td colSpan={4} className="leer">Noch keine entschiedenen Angebote im gewählten Zeitraum.</td></tr>}
                </tbody>
              </table>
            )}
          </section>
        </div>
        <details className="karte aufklapp">
          <summary>Detailtabelle wie in der bisherigen Excel-Auswertung</summary>
      <div>
        <div className="karte-kopf">
          <h3>Anfragen nach Status, Segment und Versicherungsbeginn</h3>
          <span className="klein leise">Aufbau wie die bisherige Excel-Auswertung · Zahl anklicken zeigt die Anfragen</span>
        </div>
        <div className="tabellen-rahmen">
          <table className="liste matrix">
            <thead>
              <tr>
                <th rowSpan={2} />
                {gruppen.map((g) => <th key={g} colSpan={3} className="gruppe">{g}</th>)}
              </tr>
              <tr>
                {m.spalten.map((s, i) => <th key={i} className={`r ${s.beginn === null ? "gesamt" : ""}`}>{s.beginnText}</th>)}
              </tr>
            </thead>
            <tbody>
              {m.zeilen.map((z) => (
                <tr key={z.titel} className={z.summe ? "summe" : z.davon ? "davon" : ""}>
                  <td>{z.titel}</td>
                  {z.zellen.map((c, i) => (
                    <td key={i} className={`r ${m.spalten[i].beginn === null ? "gesamt" : ""}`}>
                      <Zahl wert={c.anzahl} titel={`${z.titel} · ${m.spalten[i].segmentText} · ${m.spalten[i].beginnText}`} auswahl={c.auswahl} onDrill={onDrill} />
                      {sicht.betraege && c.anzahl > 0 && <div className="klein leise">{euroRund(c.summe)}</div>}
                    </td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        {m.ohneZuordnung.anzahl > 0 && (
          <p className="klein leise">
            Nicht in der Tabelle:{" "}
            <Zahl wert={m.ohneZuordnung.anzahl} text={`${anzahl(m.ohneZuordnung.anzahl)} Anfragen`} titel="Anfragen ohne Zuordnung" auswahl={m.ohneZuordnung.auswahl} onDrill={onDrill} />{" "}
            ohne Angabe zur Vorversicherung oder zum Versicherungsbeginn. Die Access-Auswertung lässt sie ebenfalls weg.
          </p>
        )}
      </div>
        </details>
      {sicht.quoten && (
        <section className="karte">
          <h3>Gründe für Absagen</h3>
          <p className="klein leise">Wird beim Statuswechsel auf „nicht angenommen“ oder „Abgabe abgelehnt“ erfasst.</p>
          <Anteile
            zeilen={b.gruende.map((g) => ({
              text: `${g.grund} (${g.seite})`,
              anzahl: g.anzahl,
              zusatz: sicht.betraege && g.volumen !== null ? euroRund(g.volumen) : undefined,
              onWahl: () => onDrill({ titel: `${g.seite}: ${g.grund}`, auswahl: g.auswahl }),
            }))}
            leer="Keine Absagen im gewählten Zeitraum."
          />
        </section>
      )}
      </>
    );
  }

  return (
    <>
      <Kacheln kacheln={b.kacheln} onDrill={onDrill} />
      {blockMatrix}
      <div className="spalten gleich">
        {blockFaellig}
        {blockVerlauf}
      </div>
      {blockGewinn}
      {sicht.quoten && (
        <section className="karte">
          <h3>Gründe für Absagen</h3>
          <p className="klein leise">Wird beim Statuswechsel auf „nicht angenommen“ oder „Abgabe abgelehnt“ erfasst.</p>
          <Anteile
            zeilen={b.gruende.map((g) => ({
              text: `${g.grund} (${g.seite})`,
              anzahl: g.anzahl,
              zusatz: sicht.betraege && g.volumen !== null ? euroRund(g.volumen) : undefined,
              onWahl: () => onDrill({ titel: `${g.seite}: ${g.grund}`, auswahl: g.auswahl }),
            }))}
            leer="Keine Absagen im gewählten Zeitraum."
          />
        </section>
      )}
    </>
  );
}

function monatKurz(m: string, mitJahr: boolean): string {
  const [j, mm] = m.split("-");
  return mitJahr ? `${MONATE[Number(mm) - 1]} ${j.slice(2)}` : MONATE[Number(mm) - 1];
}

function monatLang(m: string): string {
  const [j, mm] = m.split("-");
  return `${["Januar", "Februar", "März", "April", "Mai", "Juni", "Juli", "August", "September", "Oktober", "November", "Dezember"][Number(mm) - 1]} ${j}`;
}

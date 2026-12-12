import { useEffect, useState } from "react";
import { euro } from "../../format";
import { datum, Meldungen, ZahlEingabe, zeitpunkt } from "../hilfen";
import { AppFehler, fehlerText, holen, senden } from "../schnittstelle";
import { gehe } from "../Shell";
import { MassnahmeBudgetKarte } from "./Budget";
import { standKlasse } from "./Sanierung";
import { KUENDIGUNGSARTEN, RUECKMELDUNGEN, type Auswahl, type Detail, type VarianteDaten, type Werte } from "./typen";

const PHASEN = [
  { code: ["OFFEN", "IN_BEARBEITUNG"], text: "Vorbereiten" },
  { code: ["WEITERGABE_VERTRIEB"], text: "Beim Vermittler" },
  { code: ["ERLEDIGT"], text: "Entschieden" },
  { code: ["GESCHLOSSEN"], text: "Im Host umgesetzt" },
];

const LEERE_VARIANTE: VarianteDaten = { nummer: null, zuschlag: null, khSb: null, vkSb: null, tkSb: null, ersparnisKhSb: null, ersparnisKaskoSb: null, schadenrueckkauf: null, gewinnbeteiligung: false };

export default function MassnahmeDetail({ id }: { id: number }) {
  const [d, setD] = useState<Detail | null>(null);
  const [w, setW] = useState<Werte | null>(null);
  const [geaendert, setGeaendert] = useState(false);
  const [laeuft, setLaeuft] = useState(false);
  const [fehler, setFehler] = useState<{ text: string; meldungen: string[] } | null>(null);
  const [dialog, setDialog] = useState<null | "rueckmeldung" | "kuendigen" | "oeffnen" | "aktion">(null);

  function uebernehmen(x: Detail) {
    setD(x);
    setW(x.werte);
    setGeaendert(false);
  }
  useEffect(() => {
    holen<Detail>(`/api/sanierung/massnahmen/${id}`).then(uebernehmen).catch((e) => setFehler({ text: fehlerText(e), meldungen: [] }));
  }, [id]);

  async function aufruf(pfad: string, body?: unknown, methode: "POST" | "PUT" = "POST") {
    setLaeuft(true);
    setFehler(null);
    try {
      uebernehmen(await senden<Detail>(methode, `/api/sanierung/massnahmen/${id}${pfad}`, body));
      setDialog(null);
      return true;
    } catch (e) {
      setFehler({ text: fehlerText(e), meldungen: e instanceof AppFehler ? e.meldungen : [] });
      return false;
    } finally {
      setLaeuft(false);
    }
  }

  if (!d || !w) return fehler ? <Meldungen fehler={fehler.text} /> : <div className="laden">Lade …</div>;
  const nurLesen = !d.bearbeitbar;
  const setze = <K extends keyof Werte>(k: K, v: Werte[K]) => { setW({ ...w, [k]: v }); setGeaendert(true); };
  const san = d.bereiche.find((b) => b.bereich === "SANIERUNG")!;
  const ibapu = d.bereiche.find((b) => b.bereich === "IBAP_UMSETZUNG")!;
  const phase = PHASEN.findIndex((p) => p.code.includes(d.statusCode));

  async function speichernDann(pfad?: string, body?: unknown) {
    if (geaendert && !(await aufruf("", w, "PUT"))) return;
    if (pfad) await aufruf(pfad, body);
  }

  const haupt = (() => {
    switch (d.hauptaktion) {
      case "UEBERNEHMEN":
        return { text: `Antwort übernehmen: ${RUECKMELDUNGEN.find((r) => r.wert === d.rueckmeldungCode)?.text}${d.rueckmeldungVariante ? " " + d.rueckmeldungVariante : ""}`, aktion: () => speichernDann("/uebernehmen"), hinweis: "Übernimmt die Antwort in die Maßnahme und erledigt sie." };
      case "AKTIONSMAIL":
        return { text: "Aktionsmail an den Vermittler vorbereiten", aktion: () => speichernDann().then(() => gehe("sanierung/mails/AKTIONSMAIL")), hinweis: "Angebot prüfen, dann Mail mit Nachtrag und Frist verschicken." };
      case "WARTEN":
        return { text: "Antwort des Vermittlers erfassen", aktion: () => setDialog("rueckmeldung"), hinweis: d.kopf.frist ? `Frist bis ${datum(d.kopf.frist)}. ${d.folge !== "keine" ? "Danach: " + d.folge + "." : ""}` : "" };
      case "ERLEDIGEN":
        return { text: "Entscheiden und erledigen", aktion: () => speichernDann("/erledigen"), hinweis: "Prüft die Pflichtangaben; danach geht die Maßnahme an Bot Sandra." };
      case "HOST":
        return { text: "Zur Übergabe an den Host", aktion: () => gehe("sanierung/host"), hinweis: "Die Maßnahme ist entschieden und wartet auf Bot Sandra." };
      default:
        return null;
    }
  })();

  return (
    <>
      <div className="seitenkopf">
        <a href="#/sanierung/liste" className="leise">← Maßnahmen</a>
        <h2>{d.kopf.rahmenpolice} · {d.kopf.kunde}</h2>
        <span className={`status ${standKlasse(d.kopf.status)}`}>{d.kopf.status}</span>
        {d.kopf.kuendigung && <span className="marke-klein">Kündigung</span>}
        <span className="luecke" />
        <span className="leise">{d.kopf.aktion} {d.jahr}</span>
      </div>
      <ol className="phasen">
        {PHASEN.map((p, i) => (
          <li key={p.text} className={i < phase ? "erledigt" : i === phase ? `aktiv ${i === 1 ? "z-warten" : i >= 2 ? "z-gewonnen" : "z-wir"}` : ""}>
            <span className="punkt">{i < phase ? "✓" : i + 1}</span><span>{p.text}</span>
          </li>
        ))}
      </ol>
      <Meldungen fehler={fehler?.text ?? null} meldungen={fehler?.meldungen} />

      <div className="spalten">
        <div>
          <section className="karte">
            <h3>Allgemein</h3>
            <div className="eraster">
              <label className="efeld"><span>Vermittler</span><span className="fest">{d.kopf.vermittler}</span></label>
              <label className="efeld"><span>Hauptfälligkeit</span><span className="fest">{d.hauptfaelligkeit}</span></label>
              <label className="efeld"><span>Umsetzung zum <b className="pflicht">*</b></span>
                <input type="date" value={w.umsetzungZum ?? ""} readOnly={nurLesen} onChange={(e) => setze("umsetzungZum", e.target.value || null)} /></label>
              <Auswahlfeld label="Sachbearbeitung" wert={w.sachbearbeiterId == null ? "" : String(w.sachbearbeiterId)} liste={d.sachbearbeiter} nurLesen={nurLesen}
                onChange={(v) => setze("sachbearbeiterId", v ? Number(v) : null)} />
              <Auswahlfeld label="Signatur der Mail" wert={w.signatur ?? ""} nurLesen={nurLesen} liste={[{ wert: "SACHBEARBEITUNG", text: "Persönlich" }, { wert: "TEAM", text: "Team Flottensanierung" }]}
                onChange={(v) => setze("signatur", v)} />
              <label className="haken"><input type="checkbox" disabled={nurLesen} checked={!!w.sammelabrechnung} onChange={(e) => setze("sammelabrechnung", e.target.checked)} /> Umstellung auf Sammelabrechnung</label>
              <label className="haken"><input type="checkbox" disabled={nurLesen} checked={!!w.versandUeberVermittler} onChange={(e) => setze("versandUeberVermittler", e.target.checked)} /> Versand über Vermittler</label>
            </div>
          </section>

          {d.bereiche.filter((b) => b.aktiv).map((b) => (
            <section className="karte" key={b.bereich}>
              <h3>{b.titel}</h3>
              <div className="eraster">
                <Auswahlfeld label="Maßnahme" breit wert={w.jaGrund[b.bereich] == null ? "" : String(w.jaGrund[b.bereich])} nurLesen={nurLesen}
                  liste={b.ja.map((g) => ({ wert: String(g.id), text: g.text }))} leer="– keine –"
                  onChange={(v) => setze("jaGrund", { ...w.jaGrund, [b.bereich]: v ? Number(v) : null })} />
                <Auswahlfeld label="oder: Begründung, warum nicht" breit wert={w.neinGrund[b.bereich] == null ? "" : String(w.neinGrund[b.bereich])} nurLesen={nurLesen}
                  liste={b.nein.map((g) => ({ wert: String(g.id), text: g.text }))} leer="– keine –"
                  onChange={(v) => setze("neinGrund", { ...w.neinGrund, [b.bereich]: v ? Number(v) : null })} />
                {b.bereich === "SANIERUNG" && (
                  <>
                    <ZahlEingabe label="Zuschlag %" wert={w.sanZuschlag} onChange={nurLesen ? undefined : (v) => setze("sanZuschlag", v)} />
                    <ZahlEingabe label="SB KH €" wert={w.sanKhSb} onChange={nurLesen ? undefined : (v) => setze("sanKhSb", v)} />
                    <ZahlEingabe label="SB Vollkasko €" wert={w.sanVkSb} onChange={nurLesen ? undefined : (v) => setze("sanVkSb", v)} />
                    <ZahlEingabe label="SB Teilkasko €" wert={w.sanTkSb} onChange={nurLesen ? undefined : (v) => setze("sanTkSb", v)} />
                    <ZahlEingabe label="Ersparnis SB KH €" wert={w.sanErsparnisKhSb} onChange={nurLesen ? undefined : (v) => setze("sanErsparnisKhSb", v)} />
                    <ZahlEingabe label="Ersparnis SB Kasko €" wert={w.sanErsparnisKaskoSb} onChange={nurLesen ? undefined : (v) => setze("sanErsparnisKaskoSb", v)} />
                    <ZahlEingabe label="Schadenrückkauf €" wert={w.sanSchadenrueckkauf} onChange={nurLesen ? undefined : (v) => setze("sanSchadenrueckkauf", v)} />
                    <label className="haken"><input type="checkbox" disabled={nurLesen} checked={!!w.sanGewinnbeteiligung} onChange={(e) => setze("sanGewinnbeteiligung", e.target.checked)} /> Gewinnbeteiligung</label>
                  </>
                )}
                {b.bereich === "IBAP_UMSETZUNG" && (
                  <ZahlEingabe label="iBAP-Zuschlag %" wert={w.ibapuZuschlag} onChange={nurLesen ? undefined : (v) => setze("ibapuZuschlag", v)} />
                )}
                <label className="efeld voll"><span>Bemerkung</span>
                  <textarea readOnly={nurLesen} value={(w.neinGrund[b.bereich] ? w.neinBemerkung[b.bereich] : w.bemerkung[b.bereich]) ?? ""}
                    onChange={(e) => w.neinGrund[b.bereich]
                      ? setze("neinBemerkung", { ...w.neinBemerkung, [b.bereich]: e.target.value })
                      : setze("bemerkung", { ...w.bemerkung, [b.bereich]: e.target.value })} /></label>
              </div>
            </section>
          ))}

          {(san.aktiv || ibapu.aktiv) && (
            <section className="karte">
              <div className="karte-kopf">
                <h3>Alternativen für den Kunden</h3>
                {!nurLesen && w.varianten.length < 4 && <button onClick={() => setze("varianten", [...w.varianten, { ...LEERE_VARIANTE }])}>Alternative hinzufügen</button>}
              </div>
              {w.varianten.length === 0 && <div className="klein leise">Keine Alternativen. Der Kunde bekommt nur das Angebot.</div>}
              {w.varianten.length > 0 && (
                <table className="liste">
                  <thead><tr><th>Nr.</th><th>Zuschlag %</th><th>SB KH €</th><th>SB VK €</th><th>SB TK €</th><th>Ersparnis SB €</th><th>GB</th><th className="r">Ergebnis</th><th /></tr></thead>
                  <tbody>
                    {w.varianten.map((v, i) => {
                      const aendern = (k: keyof VarianteDaten, x: number | boolean | null) => setze("varianten", w.varianten.map((y, j) => (j === i ? { ...y, [k]: x } : y)));
                      return (
                        <tr key={i}>
                          <td>{i + 1}</td>
                          <td><Zahl wert={v.zuschlag} nurLesen={nurLesen} onChange={(x) => aendern("zuschlag", x)} /></td>
                          <td><Zahl wert={v.khSb} nurLesen={nurLesen} onChange={(x) => aendern("khSb", x)} /></td>
                          <td><Zahl wert={v.vkSb} nurLesen={nurLesen} onChange={(x) => aendern("vkSb", x)} /></td>
                          <td><Zahl wert={v.tkSb} nurLesen={nurLesen} onChange={(x) => aendern("tkSb", x)} /></td>
                          <td><Zahl wert={v.ersparnisKaskoSb} nurLesen={nurLesen} onChange={(x) => aendern("ersparnisKaskoSb", x)} /></td>
                          <td><input type="checkbox" disabled={nurLesen} checked={!!v.gewinnbeteiligung} onChange={(e) => aendern("gewinnbeteiligung", e.target.checked)} /></td>
                          <td className="r">{euro(v.ergebnis)}</td>
                          <td>{!nurLesen && <button className="klein" onClick={() => setze("varianten", w.varianten.filter((_, j) => j !== i))}>✕</button>}</td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              )}
            </section>
          )}

          <details className="weitere">
            <summary>Schadenverlauf (Renta)</summary>
            <section className="karte">
              <div className="eraster">
                <ZahlEingabe label="JBB €" wert={w.rentaJbbEinjahr} onChange={nurLesen ? undefined : (v) => setze("rentaJbbEinjahr", v)} />
                <ZahlEingabe label="Verdienter Beitrag 1 Jahr €" wert={w.rentaVbEinjahr} onChange={nurLesen ? undefined : (v) => setze("rentaVbEinjahr", v)} />
                <ZahlEingabe label="Schadenaufwand 1 Jahr €" wert={w.rentaAufwandEinjahr} onChange={nurLesen ? undefined : (v) => setze("rentaAufwandEinjahr", v)} />
                <ZahlEingabe label="Schadenquote 1 Jahr %" wert={w.rentaSqEinjahr} onChange={nurLesen ? undefined : (v) => setze("rentaSqEinjahr", v)} />
                <ZahlEingabe label="Verdienter Beitrag mehrjährig €" wert={w.rentaVbMehrjahre} onChange={nurLesen ? undefined : (v) => setze("rentaVbMehrjahre", v)} />
                <ZahlEingabe label="Schadenaufwand mehrjährig €" wert={w.rentaAufwandMehrjahre} onChange={nurLesen ? undefined : (v) => setze("rentaAufwandMehrjahre", v)} />
                <ZahlEingabe label="Schadenquote mehrjährig %" wert={w.rentaSqMehrjahre} onChange={nurLesen ? undefined : (v) => setze("rentaSqMehrjahre", v)} />
                <label className="efeld"><span>Zeitraum mehrjährig</span><input readOnly={nurLesen} value={w.rentaSqMehrjahreJahre ?? ""} onChange={(e) => setze("rentaSqMehrjahreJahre", e.target.value || null)} /></label>
                <ZahlEingabe label="Ergebnis bei Storno €" wert={w.rentaErgebnisStorno} onChange={nurLesen ? undefined : (v) => setze("rentaErgebnisStorno", v)} />
              </div>
            </section>
          </details>
          <MassnahmeBudgetKarte id={id} />
        </div>

        <div>
          <section className="karte">
            <h3>Nächster Schritt</h3>
            {geaendert && !nurLesen && (
              <div className="naechster">
                <button className="haupt" disabled={laeuft} onClick={() => aufruf("", w, "PUT")}>Änderungen speichern</button>
                <button onClick={() => uebernehmen(d)}>Verwerfen</button>
              </div>
            )}
            {haupt && (
              <div className="naechster">
                <button className={geaendert ? "" : "haupt"} disabled={laeuft || (d.hauptaktion === "ERLEDIGEN" && d.fehltFuerErledigt.length > 0 && !geaendert)} onClick={haupt.aktion}>{haupt.text}</button>
                {haupt.hinweis && <div className="klein leise">{haupt.hinweis}</div>}
                {d.hauptaktion === "ERLEDIGEN" && d.fehltFuerErledigt.length > 0 && (
                  <div className="klein warn-text">Es fehlt noch:<ul>{d.fehltFuerErledigt.map((f) => <li key={f}>{f}</li>)}</ul></div>
                )}
              </div>
            )}
            <table className="kopfdaten klein">
              <tbody>
                {san.aktiv && <tr><th>Mehrbeitrag Sanierung</th><td>{euro(d.sanMehrbeitrag)}</td></tr>}
                {ibapu.aktiv && <tr><th>Mehrbeitrag iBAP</th><td>{euro(d.ibapuMehrbeitrag)}</td></tr>}
                <tr><th>Gesamtergebnis</th><td><b>{euro(d.gesamtergebnis)}</b></td></tr>
                {d.erforderlicherZuschlag != null && <tr><th>Nötiger Zuschlag</th><td>{d.erforderlicherZuschlag.toLocaleString("de-DE", { maximumFractionDigits: 2 })} %</td></tr>}
              </tbody>
            </table>
            {d.rueckmeldungCode && (
              <div className="hinweis angebotszeile klein">
                <div>
                  <b>Antwort: {RUECKMELDUNGEN.find((r) => r.wert === d.rueckmeldungCode)?.text}{d.rueckmeldungVariante ? " " + d.rueckmeldungVariante : ""}</b>
                  {d.rueckmeldungText && <div>„{d.rueckmeldungText}“</div>}
                  <div className="leise">{d.rueckmeldungQuelle} · {zeitpunkt(d.rueckmeldungAm)}{d.rueckmeldungUebernommen ? " · übernommen" : ""}</div>
                </div>
              </div>
            )}
            <details className="weitere">
              <summary>Weitere Aktionen</summary>
              {d.bearbeitbar && <button className="voll" onClick={() => setDialog("rueckmeldung")}>Antwort des Vermittlers erfassen</button>}
              {d.bearbeitbar && d.folge.startsWith("Kündigung") && <button className="voll" onClick={() => setDialog("kuendigen")}>Kündigen …</button>}
              {(d.statusCode === "OFFEN" || d.statusCode === "IN_BEARBEITUNG") && <button className="voll" onClick={() => setDialog("aktion")}>Aktion ändern …</button>}
              {!d.bearbeitbar && <button className="voll" onClick={() => setDialog("oeffnen")}>Wieder öffnen …</button>}
              {d.rueckmeldeLink && <div className="klein leise">Rückmelde-Link des Vermittlers: <a href={d.rueckmeldeLink} target="_blank" rel="noreferrer">öffnen</a></div>}
            </details>
          </section>

          <section className="karte">
            <h3>Mails</h3>
            {d.mails.length === 0 && <div className="klein leise">Noch keine Mail verschickt.</div>}
            {d.mails.map((m, i) => (
              <div key={i} className="klein">
                <b>{m.art}</b> · {zeitpunkt(m.versandtAm)}{m.frist && ` · Frist ${datum(m.frist)}`}
                {m.nachrichtId && m.ablage && <> · <a href={`/api/sanierung/mails/${m.nachrichtId}/eml`}>.eml</a></>}
              </div>
            ))}
            {d.hostauftraege.length > 0 && <h4 className="verlauf-titel">Host</h4>}
            {d.hostauftraege.map((a) => (
              <div key={a.id} className="klein">{zeitpunkt(a.exportZeit)} · {a.status}{a.fehler && <span className="rot"> · {a.fehler}</span>}</div>
            ))}
          </section>

          <section className="karte">
            <h3>Verlauf und Bemerkungen</h3>
            <Bemerkung onSenden={(t) => aufruf("/bemerkung", { text: t })} />
            <ol className="historie">
              {[...d.bemerkungen.map((b) => ({ ...b, art: "b" })), ...d.historie.map((h) => ({ ...h, art: "h" }))]
                .sort((a, b) => b.zeitpunkt.localeCompare(a.zeitpunkt))
                .map((e, i) => (
                  <li key={i}>
                    <div className={e.art === "h" ? "" : "klein"}>{e.art === "h" ? <b>{e.text}</b> : e.text}</div>
                    <div className="klein leise">{zeitpunkt(e.zeitpunkt)} · {e.benutzer}</div>
                  </li>
                ))}
            </ol>
          </section>
        </div>
      </div>

      {dialog === "rueckmeldung" && <RueckmeldungDialog d={d} laeuft={laeuft} onAbbrechen={() => setDialog(null)} onSenden={(b) => aufruf("/rueckmeldung", b)} />}
      {dialog === "kuendigen" && (
        <AuswahlDialog titel="Kündigen" text="Setzt den Kündigungsgrund in allen Bereichen der Aktion, leert Zuschläge und Alternativen (die alten Werte werden als Bemerkung festgehalten) und erledigt die Maßnahme."
          liste={KUENDIGUNGSARTEN} knopf="Kündigung setzen" laeuft={laeuft} onAbbrechen={() => setDialog(null)} onWahl={(v) => aufruf("/kuendigen", { art: v })} />
      )}
      {dialog === "aktion" && (
        <AktionDialog laeuft={laeuft} onAbbrechen={() => setDialog(null)} onWahl={(v) => aufruf("/aktion", { aktion: v })} aktuell={d.aktionCode} />
      )}
      {dialog === "oeffnen" && (
        <TextDialog titel="Wieder öffnen" text="Warum wird die Maßnahme wieder geöffnet? Nach erneutem Erledigen geht sie wieder an den Bot." knopf="Wieder öffnen"
          laeuft={laeuft} onAbbrechen={() => setDialog(null)} onSenden={(t) => aufruf("/oeffnen", { text: t })} />
      )}
    </>
  );
}

function Auswahlfeld(props: { label: string; wert: string; liste: Auswahl[]; onChange: (v: string) => void; nurLesen?: boolean; leer?: string; breit?: boolean }) {
  return (
    <label className={`efeld ${props.breit ? "breit" : ""}`}>
      <span>{props.label}</span>
      <select value={props.wert} disabled={props.nurLesen} onChange={(e) => props.onChange(e.target.value)}>
        {(props.leer !== undefined || !props.wert) && <option value="">{props.leer ?? "– bitte wählen –"}</option>}
        {props.liste.map((a) => <option key={a.wert} value={a.wert}>{a.text}</option>)}
      </select>
    </label>
  );
}

function Zahl({ wert, onChange, nurLesen }: { wert: number | null; onChange: (v: number | null) => void; nurLesen: boolean }) {
  const [t, setT] = useState(wert == null ? "" : String(wert).replace(".", ","));
  return <input className="zahl" size={7} readOnly={nurLesen} value={t} onChange={(e) => { setT(e.target.value); const n = Number(e.target.value.replace(/\./g, "").replace(",", ".")); onChange(e.target.value.trim() === "" || !Number.isFinite(n) ? null : n); }} />;
}

function Bemerkung({ onSenden }: { onSenden: (t: string) => Promise<boolean> }) {
  const [t, setT] = useState("");
  return (
    <div className="knoepfe links">
      <input placeholder="Bemerkung hinzufügen" value={t} onChange={(e) => setT(e.target.value)} style={{ flex: 1 }} />
      <button disabled={!t.trim()} onClick={async () => { if (await onSenden(t)) setT(""); }}>Hinzufügen</button>
    </div>
  );
}

function RueckmeldungDialog({ d, laeuft, onAbbrechen, onSenden }: { d: Detail; laeuft: boolean; onAbbrechen: () => void; onSenden: (b: unknown) => void }) {
  const [antwort, setAntwort] = useState("");
  const [variante, setVariante] = useState<number | null>(null);
  const [text, setText] = useState("");
  const liste = RUECKMELDUNGEN.filter((r) => r.wert !== "ALTERNATIVE" || d.werte.varianten.length > 0);
  return (
    <div className="dialog-hintergrund">
      <div className="dialog">
        <h3>Antwort des Vermittlers erfassen</h3>
        {liste.map((r) => (
          <label key={r.wert} className="haken"><input type="radio" name="antwort" checked={antwort === r.wert} onChange={() => setAntwort(r.wert)} /> {r.text}</label>
        ))}
        {antwort === "ALTERNATIVE" && (
          <label className="efeld"><span>Welche Alternative?</span>
            <select value={variante ?? ""} onChange={(e) => setVariante(e.target.value ? Number(e.target.value) : null)}>
              <option value="">– bitte wählen –</option>
              {d.werte.varianten.map((v, i) => <option key={i} value={v.nummer ?? i + 1}>Alternative {v.nummer ?? i + 1}</option>)}
            </select>
          </label>
        )}
        <label className="efeld"><span>Notiz (optional)</span><textarea value={text} onChange={(e) => setText(e.target.value)} /></label>
        <p className="klein leise">Die Antwort wird festgehalten. Übernommen und entschieden wird sie im nächsten Schritt.</p>
        <div className="knoepfe">
          <button onClick={onAbbrechen}>Abbrechen</button>
          <button className="haupt" disabled={!antwort || laeuft || (antwort === "ALTERNATIVE" && !variante)} onClick={() => onSenden({ antwort, variante, text })}>Erfassen</button>
        </div>
      </div>
    </div>
  );
}

function AuswahlDialog(props: { titel: string; text: string; liste: Auswahl[]; knopf: string; laeuft: boolean; onAbbrechen: () => void; onWahl: (v: string) => void }) {
  const [v, setV] = useState(props.liste[0]?.wert ?? "");
  return (
    <div className="dialog-hintergrund">
      <div className="dialog">
        <h3>{props.titel}</h3>
        <p className="klein">{props.text}</p>
        {props.liste.map((a) => <label key={a.wert} className="haken"><input type="radio" checked={v === a.wert} onChange={() => setV(a.wert)} /> {a.text}</label>)}
        <div className="knoepfe">
          <button onClick={props.onAbbrechen}>Abbrechen</button>
          <button className="haupt" disabled={!v || props.laeuft} onClick={() => props.onWahl(v)}>{props.knopf}</button>
        </div>
      </div>
    </div>
  );
}

function AktionDialog(props: { aktuell: string; laeuft: boolean; onAbbrechen: () => void; onWahl: (v: string) => void }) {
  const [liste, setListe] = useState<Auswahl[]>([]);
  useEffect(() => { holen<Auswahl[]>("/api/sanierung/aktionen").then(setListe).catch(() => setListe([])); }, []);
  return (
    <AuswahlDialog titel="Aktion ändern" text="Die Gründe werden auf den Standard der neuen Aktion gesetzt." knopf="Aktion ändern" laeuft={props.laeuft}
      liste={liste.filter((a) => a.wert !== props.aktuell)} onAbbrechen={props.onAbbrechen} onWahl={props.onWahl} />
  );
}

function TextDialog(props: { titel: string; text: string; knopf: string; laeuft: boolean; onAbbrechen: () => void; onSenden: (t: string) => void }) {
  const [t, setT] = useState("");
  return (
    <div className="dialog-hintergrund">
      <div className="dialog">
        <h3>{props.titel}</h3>
        <p className="klein">{props.text}</p>
        <label className="efeld"><span>Grund</span><textarea value={t} onChange={(e) => setT(e.target.value)} /></label>
        <div className="knoepfe">
          <button onClick={props.onAbbrechen}>Abbrechen</button>
          <button className="haupt" disabled={!t.trim() || props.laeuft} onClick={() => props.onSenden(t)}>{props.knopf}</button>
        </div>
      </div>
    </div>
  );
}

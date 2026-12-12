import { useEffect, useState } from "react";
import { euro } from "../format";
import AnfrageFormular from "./AnfrageFormular";
import { datum, Meldungen, prozent, zeitpunkt } from "./hilfen";
import { AppFehler, fehlerText, holen, senden } from "./schnittstelle";
import { gehe } from "./Shell";
import { Phasenleiste, StatusMarke, Verlauf, WechselKnopf } from "./StatusBereich";
import type { AnfrageDaten, AnfrageDetail, AuditZeile, Ergebnisgrund, MailEntwurf, Sitzung, VersandErgebnis } from "./typen";

type Fehlerzustand = { text: string; meldungen: string[] } | null;

function alsFehler(e: unknown): Fehlerzustand {
  return { text: fehlerText(e), meldungen: e instanceof AppFehler ? e.meldungen : [] };
}

function datenVon(a: AnfrageDetail): AnfrageDaten {
  return {
    rahmenpolice: a.rahmenpolice, flottenname: a.flottenname, vermittlerId: a.vermittler?.id ?? null,
    branche: a.branche, brancheInfo: a.brancheInfo, vorversicherer: a.vorversicherer,
    anzahlFlottenrisiken: a.anzahlFlottenrisiken, versicherungsbeginn: a.versicherungsbeginn,
    eingangsdatum: a.eingangsdatum, zustaendigId: a.zustaendigId, nachlass: a.nachlass, zuschlag: a.zuschlag,
    closingNachlass: a.closingNachlass, angebotspreis: a.angebotspreis, weiterleitungKuAm: a.weiterleitungKuAm,
    bemerkungOeffentlich: a.bemerkungOeffentlich, bemerkungIntern: a.bemerkungIntern, version: a.version,
  };
}

export default function AnfrageDetailSeite({ id, sitzung }: { id: number; sitzung: Sitzung }) {
  const [a, setA] = useState<AnfrageDetail | null>(null);
  const [gruende, setGruende] = useState<Ergebnisgrund[]>([]);
  const [grund, setGrund] = useState("");
  useEffect(() => {
    holen<Ergebnisgrund[]>("/api/ergebnisgruende").then(setGruende).catch(() => setGruende([]));
  }, []);
  const [bearbeiten, setBearbeiten] = useState<AnfrageDaten | null>(null);
  const [fehler, setFehler] = useState<Fehlerzustand>(null);
  const [auswahl, setAuswahl] = useState<number[]>([]);
  const [entwurf, setEntwurf] = useState<MailEntwurf | null>(null);
  const [zusatztext, setZusatztext] = useState("");
  const [an, setAn] = useState("");
  const [meldung, setMeldung] = useState<string | null>(null);
  const [laeuft, setLaeuft] = useState(false);
  const [audit, setAudit] = useState<AuditZeile[] | null>(null);
  const [statusBemerkung, setStatusBemerkung] = useState("");
  const schreiben = sitzung.rollen.includes("SACHBEARBEITUNG");

  async function laden() {
    try {
      const d = await holen<AnfrageDetail>(`/api/anfragen/${id}`);
      setA(d);
      setAuswahl(d.angebote.filter((x) => x.status !== "VERWORFEN").map((x) => x.id));
    } catch (e) {
      setFehler(alsFehler(e));
    }
  }
  useEffect(() => {
    laden();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [id]);

  async function aktion<T>(f: () => Promise<T>, erfolg?: string) {
    setFehler(null);
    setMeldung(null);
    setLaeuft(true);
    try {
      const r = await f();
      if (erfolg) setMeldung(erfolg);
      await laden();
      return r;
    } catch (e) {
      setFehler(alsFehler(e));
      return undefined;
    } finally {
      setLaeuft(false);
    }
  }

  async function mailOeffnen() {
    setFehler(null);
    try {
      setEntwurf(await senden<MailEntwurf>("POST", `/api/anfragen/${id}/mail/entwurf`, { angebote: auswahl }));
      setAn("");
    } catch (e) {
      setFehler(alsFehler(e));
    }
  }

  function wechseln(status: string) {
    const g = gruende.find((x) => x.name === grund && x.status.includes(status));
    return aktion(() => senden("POST", `/api/anfragen/${id}/status`, { status, bemerkung: statusBemerkung || null, version: a!.version, ergebnisGrund: g ? g.name : null }),
      "Status geändert.").then(() => { setStatusBemerkung(""); setGrund(""); });
  }

  if (!a) return <Meldungen fehler={fehler?.text ?? "Lade …"} />;
  const aktive = a.angebote.filter((x) => x.status !== "VERWORFEN");
  const offen = !a.status.abschliessend;

  return (
    <>
      <div className="seitenkopf">
        <button onClick={() => gehe("anfragen")}>← Anfragen</button>
        <h2>
          {a.flottenname} <span className="leise">· {a.rahmenpolice} · Anfrage {a.id}</span>
        </h2>
        <StatusMarke status={a.status} seit={a.statusSeit} />
      </div>
      <Phasenleiste status={a.status} besucht={a.historie.map((h) => h.status.phase)} />
      <Meldungen fehler={fehler?.text ?? null} meldungen={fehler?.meldungen} />
      {meldung && <div className="hinweis ok">{meldung}</div>}
      {a.hinweise.length > 0 && (
        <div className="hinweis warn">
          <ul>{a.hinweise.map((h) => <li key={h}>{h}</li>)}</ul>
        </div>
      )}

      <div className="spalten">
        <section className="karte">
          <div className="karte-kopf">
            <h3>Anfrage</h3>
            {schreiben && !bearbeiten && <button onClick={() => setBearbeiten(datenVon(a))}>Bearbeiten</button>}
          </div>
          <AnfrageFormular daten={bearbeiten ?? datenVon(a)} onChange={setBearbeiten} nurLesen={!bearbeiten} />
          {bearbeiten && (
            <div className="knoepfe">
              <button onClick={() => { setBearbeiten(null); setFehler(null); }}>Abbrechen</button>
              <button className="haupt" disabled={laeuft} onClick={async () => {
                const r = await aktion(() => senden("PUT", `/api/anfragen/${id}`, bearbeiten), "Gespeichert.");
                if (r) setBearbeiten(null);
              }}>Speichern</button>
            </div>
          )}
          <p className="klein leise">
            Angelegt {zeitpunkt(a.angelegtAm)} von {a.angelegtVon} · geändert {zeitpunkt(a.geaendertAm)} von {a.geaendertVon} · Quelle {a.quelle}
            {a.vermittler && <> · Vertriebsweg {a.vermittler.vertriebsweg === "MAKLER" ? "Makler" : "Außendienst"} · Mail {a.vermittler.email ?? "fehlt"}</>}
          </p>
        </section>

        <section className="karte schmal">
          <h3>Status</h3>
          {(() => {
            const vorAbgabe = ["EINGEGANGEN", "DATEN_ANGEFORDERT", "DATENSATZ_ANGELEGT"].includes(a.status.name);
            const ergebnisWahl = ["ANGENOMMEN", "NICHT_ANGENOMMEN", "KEINE_RUECKMELDUNG"];
            const haupt = a.status.phase === "ABGEGEBEN" ? a.folgestatus.filter((w) => ergebnisWahl.includes(w.status.name)) : [];
            const weitere = a.folgestatus.filter((w) => !haupt.includes(w));
            return (
              <>
                {vorAbgabe && schreiben && (
                  <div className="naechster">
                    <div className="klein leise">Nächster Schritt</div>
                    {aktive.length === 0 ? (
                      <button className="haupt" onClick={() => gehe(`anfragen/${id}/rechnen`)}>Angebot rechnen</button>
                    ) : (
                      <button className="haupt" disabled={laeuft || auswahl.length === 0} onClick={mailOeffnen}>Angebot per Mail versenden …</button>
                    )}
                    <div className="klein leise">Der Versand setzt den Status auf „Angebot abgegeben“.</div>
                  </div>
                )}
                {haupt.length > 0 && schreiben && (
                  <div className="naechster">
                    <div className="klein leise">Ergebnis erfassen</div>
                    {haupt.map((w) => <WechselKnopf key={w.status.name} wahl={w} haupt={w.status.name === "ANGENOMMEN"} laeuft={laeuft} onWechsel={wechseln} />)}
                  </div>
                )}
                {a.status.abschliessend && <p className="klein leise">Die Anfrage ist abgeschlossen.{weitere.length > 0 && " Als Supervisor kannst du sie mit Begründung wieder öffnen."}</p>}
                {schreiben && gruende.length > 0 && a.folgestatus.some((w) => ["NICHT_ANGENOMMEN", "ABGABE_ABGELEHNT"].includes(w.status.name)) && (
                  <label className="efeld">
                    <span>Grund, falls abgesagt wird (für die Gewinn-/Verlustanalyse)</span>
                    <select value={grund} onChange={(e) => setGrund(e.target.value)}>
                      <option value="">– ohne Angabe –</option>
                      {gruende.filter((g) => a.folgestatus.some((w) => g.status.includes(w.status.name))).map((g) => (
                        <option key={g.name} value={g.name}>{g.bezeichnung}</option>
                      ))}
                    </select>
                  </label>
                )}
                {a.ergebnisGrundBezeichnung && <p className="klein">Grund: {a.ergebnisGrundBezeichnung}</p>}
                {schreiben && (haupt.length > 0 || weitere.length > 0) && (
                  <input placeholder={a.status.abschliessend ? "Begründung (Pflicht beim Wiedereröffnen)" : "Bemerkung zum Statuswechsel (optional)"}
                    value={statusBemerkung} onChange={(e) => setStatusBemerkung(e.target.value)} />
                )}
                {schreiben && weitere.length > 0 && (
                  <details className="weitere" open={a.status.abschliessend}>
                    <summary>{a.status.abschliessend ? "Wieder öffnen" : "Weitere Statuswechsel"}</summary>
                    {weitere.map((w) => <WechselKnopf key={w.status.name} wahl={w} laeuft={laeuft} onWechsel={wechseln} />)}
                  </details>
                )}
              </>
            );
          })()}
          <h4 className="verlauf-titel">Verlauf</h4>
          <Verlauf historie={a.historie} />
        </section>
      </div>

      <section className="karte">
        <div className="karte-kopf">
          <h3>Angebote</h3>
          {schreiben && offen && (
            <span>
              <button className="haupt" onClick={() => gehe(`anfragen/${id}/rechnen`)}>
                {aktive.length ? "Weiteres Angebot / Alternative rechnen" : "Angebot rechnen"}
              </button>
            </span>
          )}
        </div>
        {a.angebote.length === 0 ? (
          <p className="leise">Noch kein Angebot gerechnet. Der Rechner wird mit den Daten der Anfrage vorbelegt.</p>
        ) : (
          <table className="liste">
            <thead>
              <tr>
                <th></th><th>Nr.</th><th>Bezeichnung</th><th>Version</th><th className="r">Fahrzeuge</th>
                <th className="r">Netto</th><th className="r">Brutto</th><th>Nachlass / Zuschlag</th><th>Tarif / Rolle</th><th>Gerechnet</th><th></th>
              </tr>
            </thead>
            <tbody>
              {a.angebote.map((g) => (
                <tr key={g.id} className={g.status === "VERWORFEN" ? "verworfen" : ""}>
                  <td>
                    {g.status !== "VERWORFEN" && (
                      <input type="checkbox" checked={auswahl.includes(g.id)} title="in Dokument und Mail aufnehmen"
                        onChange={(e) => setAuswahl(e.target.checked ? [...auswahl, g.id] : auswahl.filter((x) => x !== g.id))} />
                    )}
                  </td>
                  <td>{g.nummer}</td>
                  <td>{g.bezeichnung} {g.hauptangebot && <span className="marke-klein">Hauptangebot</span>}</td>
                  <td><span className={`version v-${g.status.toLowerCase()}`}>{{ ENTWURF: "Entwurf", VERSENDET: "versendet", VERWORFEN: "verworfen" }[g.status]}</span></td>
                  <td className="betrag">{g.anzahlFahrzeuge}</td>
                  <td className="betrag">{euro(g.beitragNetto)}</td>
                  <td className="betrag">{euro(g.beitragBrutto)}</td>
                  <td>{g.nachlass ? `Nachlass ${prozent(g.nachlass)}` : g.zuschlag ? `Zuschlag ${prozent(g.zuschlag)}` : ""}{g.agenturRabatt ? ` · AFR ${prozent(g.agenturRabatt)}` : ""}</td>
                  <td className="klein">{g.tarifversion} · {g.tarifrolle}</td>
                  <td className="klein">{zeitpunkt(g.berechnetAm)} · {g.berechnetVon}</td>
                  <td className="aktionen">
                    <button onClick={() => gehe(`anfragen/${id}/rechnen?angebot=${g.id}`)}>{g.status === "ENTWURF" && schreiben ? "Öffnen / neu rechnen" : "Ansehen"}</button>
                    {schreiben && g.status === "ENTWURF" && !g.hauptangebot && (
                      <button onClick={() => aktion(() => senden("POST", `/api/angebote/${g.id}/hauptangebot`))}>Zum Hauptangebot</button>
                    )}
                    {schreiben && g.status === "ENTWURF" && (
                      <button onClick={() => aktion(() => senden("DELETE", `/api/angebote/${g.id}`))}>Verwerfen</button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
        {schreiben && aktive.length > 0 && (
          <div className="knoepfe links">
            <button disabled={laeuft || auswahl.length === 0} onClick={() =>
              aktion(() => senden("POST", `/api/anfragen/${id}/dokumente`, { angebote: auswahl }), "Dokumente erzeugt.")}>
              PDF erzeugen
            </button>
            {offen && (
              <button className="haupt" disabled={laeuft || auswahl.length === 0} onClick={mailOeffnen}>
                Angebot per Mail versenden …
              </button>
            )}
            <span className="klein leise">Ausgewählt: {auswahl.length} Angebot(e); das Hauptangebot steht vorn.</span>
          </div>
        )}
      </section>

      <div className="spalten">
        <section className="karte">
          <h3>Dokumente</h3>
          {a.dokumente.length === 0 ? <p className="leise">Noch keine Dokumente.</p> : (
            <ul className="dokumente">
              {a.dokumente.map((d) => (
                <li key={d.id}>
                  <a href={`/api/dokumente/${d.id}`} target="_blank" rel="noreferrer">{d.dateiname}</a>
                  <span className="klein leise"> · {Math.round(d.groesse / 1024)} KB · {zeitpunkt(d.erzeugtAm)} · {d.erzeugtVon}</span>
                </li>
              ))}
            </ul>
          )}
        </section>
        <section className="karte">
          <h3>Versand</h3>
          {a.nachrichten.length === 0 ? <p className="leise">Noch nichts versendet.</p> : (
            <ul className="dokumente">
              {a.nachrichten.map((n) => (
                <li key={n.id}>
                  <b className={n.status === "VERSENDET" ? "gruen" : "rot"}>{n.status === "VERSENDET" ? "Versand ok" : "Versand fehlgeschlagen"}</b>{" "}
                  {zeitpunkt(n.versandtAm)} · {n.versandtVon} · an {n.anFachlich}
                  {n.versandmodus !== "ECHT" && <span className="klein leise"> (Modus {n.versandmodus}: {n.versandmodus === "TEST" ? `umgeleitet an ${n.an}` : n.ablage})</span>}
                  {n.fehler && <div className="klein rot">{n.fehler}</div>}
                </li>
              ))}
            </ul>
          )}
        </section>
      </div>

      <section className="karte">
        <div className="karte-kopf">
          <h3>Änderungsprotokoll</h3>
          {!audit && <button onClick={() => holen<AuditZeile[]>(`/api/anfragen/${id}/audit`).then(setAudit)}>Anzeigen</button>}
        </div>
        {audit && (
          <table className="liste klein">
            <thead><tr><th>Zeit</th><th>Benutzer</th><th>Aktion</th><th>Feld</th><th>alt</th><th>neu</th></tr></thead>
            <tbody>
              {audit.map((x) => (
                <tr key={x.id}><td>{zeitpunkt(x.zeitpunkt)}</td><td>{x.benutzer}</td><td>{x.aktion}</td><td>{x.feld}</td><td>{x.alt}</td><td>{x.neu}</td></tr>
              ))}
            </tbody>
          </table>
        )}
      </section>

      {entwurf && (
        <div className="dialog-hintergrund">
          <div className="dialog breit">
            <h2>Angebotsmail prüfen</h2>
            {entwurf.versandmodus !== "ECHT" && (
              <div className="hinweis warn">
                {entwurf.versandmodus === "DATEI"
                  ? "Testbetrieb: Die Mail wird nicht verschickt, sondern als .eml-Datei im Postausgang-Ordner abgelegt."
                  : `Testbetrieb: Die Mail geht nicht an den Vermittler, sondern an ${entwurf.tatsaechlichAn.join(", ")}.`}
              </div>
            )}
            {entwurf.fehlendeAngaben.length > 0 && (
              <div className="hinweis fehler">
                <div><strong>Vor dem Versand fehlt noch:</strong><ul>{entwurf.fehlendeAngaben.map((f) => <li key={f}>{f}</li>)}</ul></div>
              </div>
            )}
            {entwurf.warnungen.length > 0 && (
              <div className="hinweis warn"><ul>{entwurf.warnungen.map((f) => <li key={f}>{f}</li>)}</ul></div>
            )}
            <table className="kopfdaten">
              <tbody>
                <tr><th>An</th><td><input value={an || entwurf.an.join("; ")} onChange={(e) => setAn(e.target.value)} size={50} /></td></tr>
                {entwurf.cc.length > 0 && <tr><th>CC</th><td>{entwurf.cc.join("; ")}</td></tr>}
                {entwurf.bcc.length > 0 && <tr><th>BCC</th><td>{entwurf.bcc.join("; ")}</td></tr>}
                <tr><th>Betreff</th><td>{entwurf.betreff}</td></tr>
                <tr><th>Vorlage</th><td>{entwurf.vorlage === "ANGEBOT_MAKLER" ? "Makler" : "Außendienst"}</td></tr>
                <tr><th>Anlagen</th><td>{entwurf.anlagen.map((x) => <div key={x.dateiname} className={x.vorhanden ? "" : "rot"}>{x.dateiname}{!x.vorhanden && " (fehlt)"}</div>)}</td></tr>
              </tbody>
            </table>
            <label className="efeld voll">
              <span>Sonstiges (erscheint in der Mail)</span>
              <textarea value={zusatztext} onChange={(e) => setZusatztext(e.target.value)} />
            </label>
            <div className="mailvorschau" dangerouslySetInnerHTML={{ __html: entwurf.html }} />
            <div className="knoepfe">
              <button onClick={() => setEntwurf(null)}>Abbrechen</button>
              <button className="haupt" disabled={laeuft || entwurf.fehlendeAngaben.length > 0} onClick={async () => {
                const empf = an.trim() ? an.split(/[;,]/).map((x) => x.trim()).filter(Boolean) : [];
                const r = await aktion(() => senden<VersandErgebnis>("POST", `/api/anfragen/${id}/mail`,
                  { angebote: auswahl, zusatztext: zusatztext || null, an: empf }));
                if (r) {
                  setEntwurf(null);
                  setMeldung(r.versendet ? (r.ablage ? `Mail abgelegt: ${r.ablage}` : "Mail versendet.") : `Versand fehlgeschlagen: ${r.fehler}`);
                }
              }}>
                {entwurf.versandmodus === "DATEI" ? "Als Datei ablegen" : "Senden"}
              </button>
            </div>
          </div>
        </div>
      )}
      <p className="klein leise">Eingang {datum(a.eingangsdatum)}</p>
    </>
  );
}

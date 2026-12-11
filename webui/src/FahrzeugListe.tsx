import { useEffect, useMemo, useState } from "react";
import { sucheTypklassen } from "./api";
import { ZahlFeld } from "./eingaben";
import { leseDatei, vorlageHerunterladen } from "./fahrzeugimport";
import { bereinigen, GRUPPEN_TEXT, gruppeVon, normalisiereSegment, regeln, SB_KASKO, SB_KH, wkzZahl, type Gruppe } from "./fahrzeugregeln";
import { euro } from "./format";
import type { Ergebnis, Fahrzeug, FahrzeugSegment, Farbe, Typklasse } from "./types";

const FARB_KLASSE: Record<Farbe, string> = {
  NORMAL: "", ERGAENZEN: "f-ergaenzen", WIDERSPRUCH: "f-widerspruch", GGF_EINGEBEN: "f-ggf", KEINE_EINGABE: "",
  RAHMENPOLICE_ABWEICHUNG: "f-rahmen",
};

const SPALTE: Record<string, string> = {
  anzahl: "A", saisonMonate: "B", akz: "C", segment: "D", sfv: "E", gefahrgut: "F", hersteller: "G", typ: "H",
  leistung: "I", plaetze: "J", sbKH: "K", sbKV: "L", sbKT: "M", schutzbrief: "N", fahrerschutz: "O", gap: "P", nachlass: "Q",
};

export const NEUES_FAHRZEUG: Fahrzeug = {
  anzahl: 1, saisonMonate: null, akz: null, segment: null, sfv: null, gefahrgut: null, hersteller: null, typ: null,
  leistung: null, plaetze: null, sbKH: 0, sbKV: null, sbKT: null, schutzbrief: null, fahrerschutz: null, gap: null,
  nachlass: null,
};

/** Typklassen je HSN, einmal je HSN geladen (Eingabehilfe für Pkw/Taxi). */
function useTypklassen(version: string, hsns: (string | null)[]) {
  const [cache, setCache] = useState<Record<string, Typklasse[] | "laedt">>({});
  const schluessel = (hsn: string | null) => {
    const h = (hsn ?? "").trim();
    return /^\d{1,4}$/.test(h) ? String(Number(h)) : null;
  };
  const offen = [...new Set(hsns.map(schluessel).filter((k): k is string => !!k && cache[k] === undefined))];
  useEffect(() => {
    if (!offen.length) return;
    setCache((x) => Object.fromEntries([...Object.entries(x), ...offen.map((k) => [k, "laedt" as const])]));
    offen.forEach((k) =>
      sucheTypklassen(version, k)
        .then((l) => setCache((x) => ({ ...x, [k]: l })))
        .catch(() => setCache((x) => ({ ...x, [k]: [] }))),
    );
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [offen.join(","), version]);
  return (hsn: string | null): Typklasse[] | null => {
    const k = schluessel(hsn);
    const c = k ? cache[k] : undefined;
    return c === undefined || c === "laedt" ? null : c;
  };
}

function SbAuswahl(props: { wert: number | null; werte: number[]; keine: string; disabled?: boolean; klasse: string; onChange: (v: number | null) => void }) {
  const bekannt = props.wert === null || props.werte.includes(props.wert);
  return (
    <select className={props.klasse} disabled={props.disabled} value={props.wert === null ? "" : String(props.wert)}
      onChange={(e) => props.onChange(e.target.value === "" ? null : Number(e.target.value))}>
      <option value="">{props.keine}</option>
      {!bekannt && <option value={String(props.wert)}>{props.wert} (ungültig)</option>}
      {props.werte.map((w) => <option key={w} value={w}>{w.toLocaleString("de-DE")} €</option>)}
    </select>
  );
}

export default function FahrzeugListe(props: {
  version: string;
  segmente: FahrzeugSegment[];
  fahrzeuge: Fahrzeug[];
  farben: Map<string, Farbe>;
  ergebnis: Ergebnis | null;
  nachlassSpalte: boolean;
  grossflotte: boolean;
  onChange: (f: Fahrzeug[]) => void;
}) {
  const { segmente, grossflotte } = props;
  const fertig = props.ergebnis?.status === "FERTIG";
  const typklassen = useTypklassen(props.version, props.fahrzeuge.map((f) => f.hersteller));
  const [meldung, setMeldung] = useState<{ text: string[]; vorher?: Fahrzeug[] } | null>(null);
  const gruppen = useMemo(() => {
    const m = new Map<Gruppe, FahrzeugSegment[]>();
    segmente.forEach((s) => {
      const g = gruppeVon(wkzZahl(s.wkz, segmente));
      if (g) m.set(g, [...(m.get(g) ?? []), s]);
    });
    return [...m.entries()];
  }, [segmente]);

  // Ältere Eingaben (Kürzel, Kleinschreibung) einmalig auf den WKZ-Code bringen, damit die Auswahl greift
  useEffect(() => {
    const neu = props.fahrzeuge.map((f) => {
      const s = normalisiereSegment(f.segment, segmente);
      return s !== f.segment ? { ...f, segment: s } : f;
    });
    if (neu.some((f, i) => f !== props.fahrzeuge[i])) props.onChange(neu);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [segmente]);

  const setze = (i: number, teil: Partial<Fahrzeug>) =>
    props.onChange(props.fahrzeuge.map((f, k) => (k === i ? { ...f, ...teil } : f)));
  const segmentSetzen = (i: number, segment: string | null) => {
    const f = { ...props.fahrzeuge[i], segment };
    props.onChange(props.fahrzeuge.map((x, k) => (k === i ? bereinigen(f, wkzZahl(segment, segmente), grossflotte) : x)));
  };
  const hinzufuegen = () => {
    const letzte = props.fahrzeuge[props.fahrzeuge.length - 1];
    // Vorbelegung: Segment und Selbstbehalte der letzten Zeile übernehmen
    const neu: Fahrzeug = letzte
      ? { ...NEUES_FAHRZEUG, segment: letzte.segment, sbKH: letzte.sbKH, sbKV: letzte.sbKV, sbKT: letzte.sbKT }
      : NEUES_FAHRZEUG;
    props.onChange([...props.fahrzeuge, bereinigen(neu, wkzZahl(neu.segment, segmente), grossflotte)]);
  };

  async function importieren(datei: File) {
    try {
      const e = await leseDatei(datei, segmente);
      if (!e.fahrzeuge.length) {
        setMeldung({ text: ["Keine Fahrzeuge gefunden.", ...e.hinweise] });
        return;
      }
      const vorher = props.fahrzeuge;
      props.onChange(e.fahrzeuge);
      setMeldung({ text: [`${e.fahrzeuge.length} Fahrzeuggruppe(n) aus „${datei.name}“ übernommen.`, ...e.hinweise], vorher: vorher.length ? vorher : undefined });
    } catch (err) {
      setMeldung({ text: [`Datei konnte nicht gelesen werden: ${err instanceof Error ? err.message : String(err)}`] });
    }
  }

  const summe = props.fahrzeuge.reduce((s, f) => s + (f.anzahl ?? 0), 0);

  return (
    <div className="formular">
      <div className="werkzeuge">
        <span><b>{summe}</b> Fahrzeuge in <b>{props.fahrzeuge.length}</b> Gruppen</span>
        <span className="luecke" />
        <button onClick={vorlageHerunterladen}>Vorlage herunterladen</button>
        <label className="datei">
          Excel/CSV hochladen
          <input type="file" accept=".xlsx,.xlsm,.csv,.txt" onChange={(e) => { if (e.target.files?.[0]) importieren(e.target.files[0]); e.target.value = ""; }} />
        </label>
      </div>
      {meldung && (
        <div className="hinweis ok">
          {meldung.text.map((t, i) => <div key={i}>{t}</div>)}
          <div className="knoepfe-klein">
            {meldung.vorher && <button className="klein" onClick={() => { props.onChange(meldung.vorher!); setMeldung(null); }}>Rückgängig</button>}
            <button className="klein" onClick={() => setMeldung(null)}>OK</button>
          </div>
        </div>
      )}
      <div className="tabelle-rahmen">
        <table className="fahrzeuge gefuehrt">
          <thead>
            <tr>
              <th />
              <th title="Anzahl gleichartiger Fahrzeuge in dieser Zeile">Anzahl</th>
              <th title="Fahrzeugart und Verwendung (Wagniskennziffer)">Fahrzeugart</th>
              <th title="Selbstfahrer-Vermietfahrzeug">Selbstfahrer-vermietung</th>
              <th title="Lkw, Zugmaschinen, Anhänger: Gefahrgut. Linienbus (WKZ 651): Fern- oder Nahverkehr">Gefahrgut / Verkehr</th>
              {!grossflotte && <th title="Pkw/Taxi: Hersteller- und Typschlüssel aus dem Fahrzeugschein (Felder 2.1 und 2.2). Anhänger: Masse in t">HSN / TSN bzw. Masse</th>}
              {!grossflotte && <th title="Leistung in kW; bei Bussen der Neuwert in €">kW bzw. Neuwert</th>}
              {!grossflotte && <th title="Sitzplätze (nur Omnibusse)">Plätze</th>}
              <th title="Selbstbehalt Haftpflicht; „keine KH“ nur bei Wechselaufbauten">SB KH</th>
              <th title="Selbstbehalt Vollkasko; leer = keine Vollkasko">SB Vollkasko</th>
              <th title="Selbstbehalt Teilkasko; leer = keine Teilkasko">SB Teilkasko</th>
              <th>Schutz-brief</th>
              <th>Fahrer-schutz</th>
              <th title="GAP-Deckung; bei Pkw mit Vollkasko automatisch enthalten">GAP</th>
              {!grossflotte && <th title="Saisonkennzeichen: Anzahl Monate">Saison</th>}
              <th title="Amtliches Kennzeichen, nur bei einzelnen Fahrzeugen">Kennzeichen</th>
              {props.nachlassSpalte && <th title="Fahrzeugspezifischer Nachlass (−) oder Zuschlag (+), nur Pkw">Nachlass / Zuschlag %</th>}
              {fertig && <><th>KH</th><th>Kasko</th><th>Schutzbrief</th><th>Gesamt</th><th>Saison</th></>}
              <th />
            </tr>
          </thead>
          <tbody>
            {props.fahrzeuge.map((f, i) => {
              const wkz = wkzZahl(f.segment, segmente);
              const r = regeln(f, wkz, grossflotte);
              const kl = (name: string) => FARB_KLASSE[props.farben.get(`${SPALTE[name]}${6 + i}`) ?? "NORMAL"];
              const res = fertig ? props.ergebnis?.fahrzeuge[i] : undefined;
              const bekannt = segmente.some((s) => s.wkz === f.segment);
              const liste = r.hsnTsn ? typklassen(f.hersteller) : null;
              const treffer = liste?.find((t) => t.tsn === String(f.typ ?? "").trim().toUpperCase());
              const ohne = !gruppeVon(wkz);
              const aus = "– entfällt –";
              return (
                <tr key={i}>
                  <td className="nr">{i + 1}</td>
                  <td className={kl("anzahl")}><ZahlFeld className={kl("anzahl")} wert={f.anzahl} onChange={(v) => setze(i, { anzahl: v, akz: v === 1 ? f.akz : null })} /></td>
                  <td className={kl("segment")}>
                    <select className={`segment ${kl("segment")}`} value={f.segment ?? ""} onChange={(e) => segmentSetzen(i, e.target.value || null)}>
                      <option value="">– bitte wählen –</option>
                      {!bekannt && f.segment && <option value={f.segment}>{f.segment} (unbekannt)</option>}
                      {gruppen.map(([g, l]) => (
                        <optgroup key={g} label={GRUPPEN_TEXT[g]}>
                          {l.map((s) => <option key={s.wkz} value={s.wkz}>{s.wkz} · {s.bezeichnung}</option>)}
                        </optgroup>
                      ))}
                    </select>
                  </td>
                  <td className={`mitte ${kl("sfv")}`}>
                    <input type="checkbox" disabled={!r.sfv} checked={f.sfv === true} onChange={(e) => {
                      const n = { ...f, sfv: e.target.checked || null };
                      props.onChange(props.fahrzeuge.map((x, k) => (k === i ? bereinigen(n, wkz, grossflotte) : x)));
                    }} />
                  </td>
                  <td className={kl("gefahrgut")}>
                    {r.gefahrgut ? (
                      <select className={kl("gefahrgut")} value={String(f.gefahrgut ?? "").toLowerCase()} onChange={(e) => setze(i, { gefahrgut: e.target.value || null })}>
                        <option value="">{r.gefahrgutPflicht ? "– bitte wählen –" : "nein"}</option>
                        {r.gefahrgut.map((o) => <option key={o.wert} value={o.wert}>{o.text}</option>)}
                      </select>
                    ) : <span className="entfaellt">{ohne ? "" : aus}</span>}
                  </td>
                  {!grossflotte && (
                    <td className={`${kl("hersteller")} ${kl("typ")}`}>
                      {r.hsnTsn ? (
                        <div className="hsn">
                          <input className={kl("hersteller")} placeholder="HSN" value={f.hersteller ?? ""} size={4}
                            onChange={(e) => setze(i, { hersteller: e.target.value.trim() || null })} />
                          <input className={kl("typ")} placeholder="TSN" value={f.typ ?? ""} size={4} list={`tsn-${i}`}
                            onChange={(e) => {
                              const tsn = e.target.value.trim().toUpperCase() || null;
                              const t = liste?.find((x) => x.tsn === tsn);
                              setze(i, { typ: tsn, ...(t?.kw ? { leistung: t.kw } : {}) });
                            }} />
                          <datalist id={`tsn-${i}`}>
                            {liste?.map((t) => <option key={t.tsn} value={t.tsn}>{`${t.kw ?? "?"} kW, ${t.hubraum ?? "?"} cm³, TK ${t.klasseKH}/${t.klasseKV}/${t.klasseKT}`}</option>)}
                          </datalist>
                          <div className="klein leise">
                            {treffer ? `${treffer.kw} kW · TK ${treffer.klasseKH}/${treffer.klasseKV}/${treffer.klasseKT}`
                              : f.hersteller && liste && liste.length === 0 ? "HSN nicht im Typklassenverzeichnis"
                              : f.hersteller && liste && f.typ ? "TSN zu dieser HSN unbekannt"
                              : f.hersteller && liste ? `${liste.length} Typen, TSN wählen`
                              : "oder kW angeben"}
                          </div>
                        </div>
                      ) : r.masse ? (
                        <ZahlFeld className={kl("typ")} placeholder="t" title="zulässige Gesamtmasse in Tonnen (1–60)" wert={f.typ === null ? null : Number(String(f.typ).replace(",", ".")) || null}
                          onChange={(v) => setze(i, { typ: v === null ? null : String(v) })} />
                      ) : <span className="entfaellt">{ohne ? "" : aus}</span>}
                    </td>
                  )}
                  {!grossflotte && (
                    <td className={kl("leistung")}>
                      {r.leistung ? (
                        <ZahlFeld className={kl("leistung")} wert={treffer?.kw ?? f.leistung} disabled={!!treffer}
                          placeholder={r.leistung === "kW" ? "kW" : "Neuwert €"}
                          title={treffer ? "aus dem Typklassenverzeichnis" : undefined} onChange={(v) => setze(i, { leistung: v })} />
                      ) : <span className="entfaellt">{ohne ? "" : aus}</span>}
                    </td>
                  )}
                  {!grossflotte && (
                    <td className={kl("plaetze")}>
                      {r.plaetze ? <ZahlFeld className={kl("plaetze")} placeholder="9–999" wert={f.plaetze} onChange={(v) => setze(i, { plaetze: v })} />
                        : <span className="entfaellt">{ohne ? "" : aus}</span>}
                    </td>
                  )}
                  <td className={kl("sbKH")}><SbAuswahl klasse={kl("sbKH")} werte={SB_KH} keine={r.sbKH ? "– bitte wählen –" : "keine KH"} disabled={!r.sbKH} wert={f.sbKH} onChange={(v) => setze(i, { sbKH: v })} /></td>
                  <td className={kl("sbKV")}><SbAuswahl klasse={kl("sbKV")} werte={SB_KASKO} keine="keine VK" wert={f.sbKV} onChange={(v) => {
                    const n = { ...f, sbKV: v };
                    props.onChange(props.fahrzeuge.map((x, k) => (k === i ? bereinigen(n, wkz, grossflotte) : x)));
                  }} /></td>
                  <td className={kl("sbKT")}><SbAuswahl klasse={kl("sbKT")} werte={SB_KASKO} keine="keine TK" wert={f.sbKT} onChange={(v) => setze(i, { sbKT: v })} /></td>
                  <td className={`mitte ${kl("schutzbrief")}`}><input type="checkbox" disabled={!r.schutzbrief} checked={f.schutzbrief === true} onChange={(e) => setze(i, { schutzbrief: e.target.checked || null })} /></td>
                  <td className={`mitte ${kl("fahrerschutz")}`}><input type="checkbox" disabled={!r.fahrerschutz} checked={f.fahrerschutz === true} onChange={(e) => setze(i, { fahrerschutz: e.target.checked || null })} /></td>
                  <td className={`mitte ${kl("gap")}`}>
                    {r.gap === "inklusive" ? <span className="klein leise">inkl.</span>
                      : <input type="checkbox" disabled={r.gap !== "waehlbar"} checked={f.gap === true} onChange={(e) => setze(i, { gap: e.target.checked || null })} />}
                  </td>
                  {!grossflotte && (
                    <td className={kl("saisonMonate")}>
                      <select className={kl("saisonMonate")} value={f.saisonMonate ?? ""} onChange={(e) => setze(i, { saisonMonate: e.target.value ? Number(e.target.value) : null })}>
                        <option value="">ganzjährig</option>
                        {Array.from({ length: 11 }, (_, m) => <option key={m + 1} value={m + 1}>{m + 1} Monat{m ? "e" : ""}</option>)}
                      </select>
                    </td>
                  )}
                  <td className={kl("akz")}>
                    {r.akz ? <input className={kl("akz")} size={9} placeholder="optional" value={f.akz ?? ""} onChange={(e) => setze(i, { akz: e.target.value || null })} />
                      : <span className="entfaellt" title="nur bei Anzahl 1">–</span>}
                  </td>
                  {props.nachlassSpalte && (
                    <td className={kl("nachlass")}>
                      {r.nachlass || f.nachlass ? <ZahlFeld className={kl("nachlass")} prozent wert={f.nachlass} onChange={(v) => setze(i, { nachlass: v })} />
                        : <span className="entfaellt">{ohne ? "" : aus}</span>}
                    </td>
                  )}
                  {fertig && (
                    <>
                      <td className="betrag">{euro(res?.beitragKH)}</td>
                      <td className="betrag">{euro(res?.beitragKasko)}</td>
                      <td className="betrag">{euro(res?.schutzbrief)}</td>
                      <td className="betrag">{euro(res?.gesamt)}</td>
                      <td className="betrag">{euro(res?.saison)}</td>
                    </>
                  )}
                  <td>
                    <button className="klein" title="Zeile kopieren" onClick={() => props.onChange([...props.fahrzeuge.slice(0, i + 1), { ...f, akz: null }, ...props.fahrzeuge.slice(i + 1)])}>⧉</button>
                    <button className="klein" title="Zeile entfernen" onClick={() => props.onChange(props.fahrzeuge.filter((_, k) => k !== i))}>✕</button>
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
      <div className="werkzeuge">
        <button onClick={hinzufuegen}>+ Fahrzeuggruppe</button>
        <span className="klein leise">
          Je Zeile eine Gruppe gleichartiger Fahrzeuge. Felder, die für die gewählte Fahrzeugart nicht gelten, sind gesperrt.
          Leere Kasko-Selbstbehalte bedeuten: Sparte nicht gewünscht.
        </span>
      </div>
    </div>
  );
}

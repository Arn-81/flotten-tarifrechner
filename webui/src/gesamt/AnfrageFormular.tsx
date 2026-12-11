import { useEffect, useState } from "react";
import { Feld, ZahlEingabe, useWerteliste } from "./hilfen";
import { holen } from "./schnittstelle";
import type { AnfrageDaten, BenutzerSicht, Rahmenvertrag, Vermittler } from "./typen";

export const LEERE_ANFRAGE: AnfrageDaten = {
  rahmenpolice: null, flottenname: null, vermittlerId: null, branche: null, brancheInfo: null, vorversicherer: null,
  anzahlFlottenrisiken: null, versicherungsbeginn: null, eingangsdatum: new Date().toISOString().slice(0, 10),
  zustaendigId: null, nachlass: null, zuschlag: null, closingNachlass: null, angebotspreis: null,
  weiterleitungKuAm: null, bemerkungOeffentlich: null, bemerkungIntern: null,
};

/** Prüft die Rahmenpolice wie der Rechner: Format 40-nnnnnnn-nn, Prüfziffer (40·10^7 + Mitte) mod 97 oder +1. */
export function rahmenpoliceMeldung(s: string | null): { ok: boolean; text: string } | null {
  const t = (s ?? "").trim();
  if (!t) return null;
  const m = t.match(/^40-(\d{7})-(\d{2})$/);
  if (!m) return { ok: false, text: "Format: 40-nnnnnnn-nn (z. B. 40-1234567-81)" };
  const rest = (400000000 + Number(m[1])) % 97;
  const ende = Number(m[2]);
  if (ende !== rest && ende !== rest + 1) return { ok: false, text: `Prüfziffer passt nicht (erwartet ${String(rest).padStart(2, "0")})` };
  return { ok: true, text: "Nummer gültig" };
}

const vertriebswegText = (v: Vermittler) => (v.vertriebsweg === "MAKLER" ? "Makler" : v.vertriebsweg === "AUSSENDIENST" ? "Außendienst" : "sonstiger Vertriebsweg");
const vermittlerText = (v: Vermittler) => `${v.vermittlerNr} · ${v.name}`;

/** Suchfeld für Vermittler: Nummer oder Name tippen, Vorschläge aus den Stammdaten. */
function VermittlerSuche(props: { liste: Vermittler[]; id: number | null; nurLesen?: boolean; onChange: (id: number | null) => void }) {
  const gewaehlt = props.liste.find((v) => v.id === props.id) ?? null;
  const [text, setText] = useState(gewaehlt ? vermittlerText(gewaehlt) : "");
  useEffect(() => { setText(gewaehlt ? vermittlerText(gewaehlt) : ""); }, [gewaehlt?.id]);
  const suche = (t: string) => {
    setText(t);
    const k = t.trim().toLowerCase();
    const treffer = props.liste.filter((v) => vermittlerText(v).toLowerCase() === k || v.vermittlerNr === t.trim());
    props.onChange(treffer.length === 1 ? treffer[0].id : null);
  };
  return (
    <label className="efeld breit">
      <span>Vermittler <b className="pflicht"> *</b></span>
      <input list="vermittler-liste" value={text} readOnly={props.nurLesen} placeholder="Nummer oder Name eingeben …" onChange={(e) => suche(e.target.value)} />
      <datalist id="vermittler-liste">
        {props.liste.map((v) => <option key={v.id!} value={vermittlerText(v)}>{vertriebswegText(v)}{v.organisationseinheit ? ` · ${v.organisationseinheit}` : ""}</option>)}
      </datalist>
      <small className={gewaehlt ? "leise" : text ? "warn-text" : "leise"}>
        {gewaehlt ? `${vertriebswegText(gewaehlt)} · ${gewaehlt.email ?? "keine Mailadresse hinterlegt"}`
          : text ? "Kein eindeutiger Vermittler – bitte aus der Liste wählen" : `${props.liste.length} Vermittler in den Stammdaten`}
      </small>
    </label>
  );
}

/** Kopfdaten einer Anfrage (Anlage und Bearbeitung). */
export default function AnfrageFormular(props: { daten: AnfrageDaten; onChange: (d: AnfrageDaten) => void; nurLesen?: boolean; neu?: boolean }) {
  const d = props.daten;
  const set = (feld: keyof AnfrageDaten) => (v: unknown) => props.onChange({ ...d, [feld]: v });
  const branchen = useWerteliste("BRANCHE");
  const vorversicherer = useWerteliste("VORVERSICHERER");
  const [vermittler, setVermittler] = useState<Vermittler[]>([]);
  const [benutzer, setBenutzer] = useState<BenutzerSicht[]>([]);
  useEffect(() => {
    holen<Vermittler[]>("/api/stammdaten/vermittler").then(setVermittler).catch(() => setVermittler([]));
    holen<BenutzerSicht[]>("/api/benutzer").then(setBenutzer).catch(() => setBenutzer([]));
  }, []);
  const ro = props.nurLesen;
  const pruefung = ro ? null : rahmenpoliceMeldung(d.rahmenpolice);
  const [rv, setRv] = useState<Rahmenvertrag | null>(null);
  useEffect(() => {
    setRv(null);
    if (!pruefung?.ok) return;
    holen<Rahmenvertrag[]>(`/api/stammdaten/rahmenvertraege?suche=${encodeURIComponent(d.rahmenpolice!.trim())}`)
      .then((l) => setRv(l.find((x) => x.rahmenpolice === d.rahmenpolice!.trim()) ?? null)).catch(() => setRv(null));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [d.rahmenpolice]);
  // Bekannter Rahmenvertrag: leere Felder aus den Stammdaten vorbelegen
  function rahmenvertragUebernehmen(r: Rahmenvertrag | null = rv) {
    if (!r) return;
    props.onChange({
      ...d,
      flottenname: d.flottenname ?? r.kundeName,
      vermittlerId: d.vermittlerId ?? r.vermittlerId,
      branche: d.branche ?? r.branche,
      anzahlFlottenrisiken: d.anzahlFlottenrisiken ?? r.anzahlRisiken,
    });
  }
  useEffect(() => { if (rv && props.neu) rahmenvertragUebernehmen(rv); /* eslint-disable-next-line react-hooks/exhaustive-deps */ }, [rv?.id]);

  return (
    <div className="eraster">
      <label className="efeld">
        <span>Rahmenpolice <b className="pflicht"> *</b></span>
        <input value={d.rahmenpolice ?? ""} placeholder="40-nnnnnnn-nn" readOnly={ro} onChange={(e) => set("rahmenpolice")(e.target.value || null)}
          onBlur={() => !ro && rahmenvertragUebernehmen()} />
        {pruefung && <small className={pruefung.ok ? "ok-text" : "warn-text"}>{rv ? `Rahmenvertrag: ${rv.kundeName}` : pruefung.text}</small>}
      </label>
      <Feld label="Flottenname" pflicht breit wert={d.flottenname} onChange={ro ? undefined : set("flottenname")} />
      <VermittlerSuche liste={vermittler} id={d.vermittlerId} nurLesen={ro} onChange={set("vermittlerId")} />
      <Feld label="Eingangsdatum" typ="date" pflicht wert={d.eingangsdatum} onChange={ro ? undefined : set("eingangsdatum")} />
      <label className="efeld">
        <span>Branche</span>
        <select disabled={ro} value={d.branche ?? ""} onChange={(e) => set("branche")(e.target.value || null)}>
          <option value="">–</option>
          {branchen.map((b) => <option key={b}>{b}</option>)}
        </select>
      </label>
      <Feld label="Branchen-Info" wert={d.brancheInfo} onChange={ro ? undefined : set("brancheInfo")} />
      <Feld label="Vorversicherung" wert={d.vorversicherer} liste="vorversicherer" onChange={ro ? undefined : set("vorversicherer")} />
      <datalist id="vorversicherer">{vorversicherer.map((v) => <option key={v} value={v} />)}</datalist>
      <ZahlEingabe label="Anzahl Flottenrisiken" wert={d.anzahlFlottenrisiken} onChange={ro ? undefined : (v) => set("anzahlFlottenrisiken")(v === null ? null : Math.round(v))} />
      <Feld label="Versicherungsbeginn" typ="date" wert={d.versicherungsbeginn} onChange={ro ? undefined : set("versicherungsbeginn")} />
      <label className="efeld">
        <span>Zuständig</span>
        <select disabled={ro} value={d.zustaendigId ?? ""} onChange={(e) => set("zustaendigId")(e.target.value ? Number(e.target.value) : null)}>
          <option value="">{props.neu ? "(ich)" : "–"}</option>
          {benutzer.filter((b) => b.aktiv).map((b) => <option key={b.id!} value={b.id!}>{b.name} ({b.kennung})</option>)}
        </select>
      </label>
      {!props.neu && (
        <>
          <ZahlEingabe label="Angebotspreis (€ netto)" wert={d.angebotspreis} onChange={ro ? undefined : set("angebotspreis")} />
          <ZahlEingabe label="Nachlass" prozent wert={d.nachlass} onChange={ro ? undefined : set("nachlass")} />
          <ZahlEingabe label="Zuschlag" prozent wert={d.zuschlag} onChange={ro ? undefined : set("zuschlag")} />
          <ZahlEingabe label="Closing-Nachlass" prozent wert={d.closingNachlass} onChange={ro ? undefined : set("closingNachlass")} />
          <Feld label="Weiterleitung KU am" typ="date" wert={d.weiterleitungKuAm} onChange={ro ? undefined : set("weiterleitungKuAm")} />
        </>
      )}
      <label className="efeld voll">
        <span>Bemerkung (öffentlich, erscheint im Angebot)</span>
        <textarea readOnly={ro} value={d.bemerkungOeffentlich ?? ""} onChange={(e) => set("bemerkungOeffentlich")(e.target.value || null)} />
      </label>
      <label className="efeld voll">
        <span>Bemerkung (intern)</span>
        <textarea readOnly={ro} value={d.bemerkungIntern ?? ""} onChange={(e) => set("bemerkungIntern")(e.target.value || null)} />
      </label>
    </div>
  );
}

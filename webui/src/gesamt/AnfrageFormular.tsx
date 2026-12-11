import { useEffect, useState } from "react";
import { Feld, ZahlEingabe, useWerteliste } from "./hilfen";
import { holen } from "./schnittstelle";
import type { AnfrageDaten, BenutzerSicht, Vermittler } from "./typen";

export const LEERE_ANFRAGE: AnfrageDaten = {
  rahmenpolice: null, flottenname: null, vermittlerId: null, branche: null, brancheInfo: null, vorversicherer: null,
  anzahlFlottenrisiken: null, versicherungsbeginn: null, eingangsdatum: new Date().toISOString().slice(0, 10),
  zustaendigId: null, nachlass: null, zuschlag: null, closingNachlass: null, angebotspreis: null,
  weiterleitungKuAm: null, bemerkungOeffentlich: null, bemerkungIntern: null,
};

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

  return (
    <div className="eraster">
      <Feld label="Rahmenpolice" pflicht wert={d.rahmenpolice} platzhalter="40-nnnnnnn-nn" onChange={ro ? undefined : set("rahmenpolice")} />
      <Feld label="Flottenname" pflicht breit wert={d.flottenname} onChange={ro ? undefined : set("flottenname")} />
      <label className="efeld breit">
        <span>Vermittler</span>
        <select disabled={ro} value={d.vermittlerId ?? ""} onChange={(e) => set("vermittlerId")(e.target.value ? Number(e.target.value) : null)}>
          <option value="">–</option>
          {vermittler.map((v) => (
            <option key={v.id!} value={v.id!}>
              {v.vermittlerNr} · {v.name} ({v.vertriebsweg === "MAKLER" ? "Makler" : v.vertriebsweg === "AUSSENDIENST" ? "AO" : "sonst."})
            </option>
          ))}
        </select>
      </label>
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

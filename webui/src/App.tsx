import { useEffect, useMemo, useState, type ReactNode } from "react";
import { berechne, ladeKatalog, ladeRollen, ladeTarifversionen } from "./api";
import { beispiel, leereEingabe } from "./beispiel";
import { euro, isoDatum, prozentZeigen, zahlLesen, zahlZeigen } from "./format";
import { ZahlFeld } from "./eingaben";
import FahrzeugListe from "./FahrzeugListe";
import { bezeichnungOhneNummer, schrittVonGruppe, sichtbar, wichtig, type Schritt } from "./gesamtregeln";
import { motion } from "motion/react";
import { FEDER } from "./gesamt/erscheinung";
import type {
  Befund,
  Bestaetigungen,
  Bestandsstruktur,
  Ergebnis,
  Fahrzeug,
  FahrzeugSpalte,
  Farbe,
  Feld,
  Flottenanfrage,
  Katalog,
  Rolle,
} from "./types";


const KEINE_BESTAETIGUNG: Bestaetigungen = {
  rahmenpoliceAbweichungUebernehmen: false,
  plausibilitaetsHinweiseBestaetigen: false,
  volumenKontrolleBestaetigt: false,
};

const LEERES_FAHRZEUG: Fahrzeug = {
  anzahl: null, saisonMonate: null, akz: null, segment: null, sfv: null, gefahrgut: null, hersteller: null,
  typ: null, leistung: null, plaetze: null, sbKH: null, sbKV: null, sbKT: null, schutzbrief: null,
  fahrerschutz: null, gap: null, nachlass: null,
};

const STATUS_TEXT: Record<string, string> = {
  FERTIG: "Berechnung abgeschlossen",
  VOLUMENKONTROLLE: "Kontrolle von Bestands-Volumen und -Struktur",
  EINGABEFEHLER: "Widersprüchliche oder unvollständige Angaben – bitte Färbungen beachten",
  GESAMTFLOTTE_UNVOLLSTAENDIG: "Angaben zur Gesamt-Flotte unvollständig oder widersprüchlich",
  BESTANDSSTRUKTUR_FEHLT: "Bestands-Struktur der Schadenvergangenheit fehlt oder ist widersprüchlich",
  MIGRATION_OHNE_BERECHTIGUNG: "Migrationsnachlässe ohne Berechtigung",
  KASKO_WIDERSPRUCH: "Kasko-Schäden ohne Kasko-Bestand",
  ANZAHL_KH_VERTRAEGE: "Anzahl KH-Verträge passt nicht",
  RAHMENPOLICE_AENDERN: "Abweichung von der Rahmenpolice",
  PLAUSIBILITAET_VERNEINT: "Plausibilitäts-Rückfrage",
  NACHLASS_ZU_HOCH: "Nachlass zu hoch",
  FATALER_FEHLER: "Interner Fehler im Rechenablauf",
};

const FARB_KLASSE: Record<Farbe, string> = {
  NORMAL: "",
  ERGAENZEN: "f-ergaenzen",
  WIDERSPRUCH: "f-widerspruch",
  GGF_EINGEBEN: "f-ggf",
  KEINE_EINGABE: "",
  RAHMENPOLICE_ABWEICHUNG: "f-rahmen",
};

function farbKarte(befunde: Befund[] | undefined, bereich: string): Map<string, Farbe> {
  const m = new Map<string, Farbe>();
  befunde?.filter((b) => b.bereich === bereich).forEach((b) => m.set(b.feld, b.farbe));
  return m;
}

/** Fahrzeugzeile so, wie sie der Rechner zurückschreibt (sortiert, Kürzel → WKZ), wieder als Eingabe. */
function fahrzeugAus(eingabe: unknown[], spalten: FahrzeugSpalte[]): Fahrzeug {
  const f: Record<string, unknown> = { ...LEERES_FAHRZEUG };
  spalten.forEach((s, i) => {
    const v = eingabe[i];
    if (v === null || v === undefined || v === "") return;
    if (["sfv", "schutzbrief", "fahrerschutz", "gap"].includes(s.name)) f[s.name] = String(v).trim().toLowerCase() === "x";
    else if (["segment", "hersteller", "typ", "akz", "gefahrgut"].includes(s.name))
      f[s.name] = typeof v === "number" ? zahlZeigen(v) : String(v);
    else f[s.name] = typeof v === "number" ? v : zahlLesen(String(v));
  });
  return f as unknown as Fahrzeug;
}

function leereStruktur(): Bestandsstruktur {
  return { segmente: Array.from({ length: 9 }, () => ({ kh: null, kv: null, kt: null })) };
}

/**
 * Einbettung des Rechners in die Gesamtanwendung: Startwerte kommen aus der Anfrage, gerechnet (und gespeichert)
 * wird über die Angebots-Schnittstelle, Rolle und Benutzer kommen aus der Anmeldung.
 */
export interface Einbettung {
  titel: string;
  anfrage: Flottenanfrage;
  rechne: (version: string, anfrage: Flottenanfrage, bestaetigungen: Bestaetigungen, stichtag: string | null) => Promise<Ergebnis>;
  zurueck: () => void;
  kopf?: ReactNode;
  statuszeile?: ReactNode;
  /** Wofür wird gerechnet und wird gespeichert? (Zeile unter dem Titel) */
  kontext?: ReactNode;
  /** Zusätzliche Knöpfe im Kopf, z. B. „Neue Rechnung“ */
  aktionen?: ReactNode;
}

/**
 * Freie Proberechnung in der Gesamtanwendung: wird nicht gespeichert, startet leer und kann als Angebot zu einer
 * Anfrage übernommen werden.
 */
export interface Probe {
  /** Eingaben bleiben für diese Browser-Sitzung erhalten (sessionStorage) */
  speicherSchluessel: string;
  kontext?: ReactNode;
  aktionen: (eingabe: Flottenanfrage) => ReactNode;
}

function gemerkt(schluessel: string | undefined): Flottenanfrage | null {
  if (!schluessel) return null;
  try {
    const t = sessionStorage.getItem(schluessel);
    return t ? (JSON.parse(t) as Flottenanfrage) : null;
  } catch {
    return null;
  }
}

export default function App({ einbettung, kopf, probe }: { einbettung?: Einbettung; kopf?: ReactNode; probe?: Probe } = {}) {
  const [versionen, setVersionen] = useState<{ id: string }[]>([]);
  const [version, setVersion] = useState<string>("");
  const [katalog, setKatalog] = useState<Katalog | null>(null);
  const [rollen, setRollen] = useState<{ name: string; rolle: Rolle }[]>([]);
  const [rolle, setRolle] = useState<string>("vertrieb");
  const [benutzerId, setBenutzerId] = useState<string>("TEST01");
  const [stichtag, setStichtag] = useState<string>("");
  const [anfrage, setAnfrage] = useState<Flottenanfrage>(() => einbettung?.anfrage ?? gemerkt(probe?.speicherSchluessel) ?? leereEingabe());
  const [strukturArt, setStrukturArt] = useState<"durchschnitt" | "jahre">("durchschnitt");
  const [bestaetigungen, setBestaetigungen] = useState<Bestaetigungen>(KEINE_BESTAETIGUNG);
  const [ergebnis, setErgebnis] = useState<Ergebnis | null>(null);
  const [schritt, setSchritt] = useState<Schritt>("kunde");
  const [laeuft, setLaeuft] = useState(false);
  const [fehler, setFehler] = useState<string | null>(null);
  const [dialogOffen, setDialogOffen] = useState(false);

  useEffect(() => {
    ladeTarifversionen()
      .then((v) => {
        setVersionen(v);
        if (v.length) setVersion(v[0].id);
      })
      .catch((e) => setFehler(String(e.message ?? e)));
    ladeRollen()
      .then((r) => {
        setRollen(r);
        // In der Gesamtanwendung liefert der Server nur die eigene Rolle
        if (r.length && !r.some((x) => x.name === rolle)) setRolle(r[0].name);
      })
      .catch((e) => setFehler(String(e.message ?? e)));
  }, []);

  useEffect(() => {
    if (version) ladeKatalog(version).then(setKatalog).catch((e) => setFehler(String(e.message ?? e)));
  }, [version]);

  useEffect(() => {
    if (probe) sessionStorage.setItem(probe.speicherSchluessel, JSON.stringify(anfrage));
  }, [probe, anfrage]);

  const aktiveRolle = rollen.find((r) => r.name === rolle)?.rolle;
  const strukturNoetig = anfrage.gesamtFlotte.bestandsstrukturKonstant === "nein";
  const jahre = Math.max(1, Math.ceil(Number(anfrage.gesamtFlotte.dauerJahre ?? 1) || 1));

  function geaendert(neu: Flottenanfrage) {
    setAnfrage(neu);
    setBestaetigungen(KEINE_BESTAETIGUNG); // wie im Original: nach Änderungen wird erneut nachgefragt
  }

  function setzeFelder(teil: Record<string, string | number | null>) {
    geaendert({ ...anfrage, gesamtFlotte: { ...anfrage.gesamtFlotte, ...teil } });
  }

  async function rechnen(best: Bestaetigungen = bestaetigungen) {
    if (!katalog) return;
    setLaeuft(true);
    setFehler(null);
    try {
      const a: Flottenanfrage = {
        ...anfrage,
        bestandsstruktur: strukturNoetig && strukturArt === "durchschnitt" ? anfrage.bestandsstruktur ?? leereStruktur() : null,
        bestandsstrukturJeJahr: strukturNoetig && strukturArt === "jahre" ? anfrage.bestandsstrukturJeJahr : [],
        migrationsnachlaesse: aktiveRolle?.underwriterEng ? anfrage.migrationsnachlaesse : [],
      };
      const e = einbettung
        ? await einbettung.rechne(version, a, best, stichtag || null)
        : await berechne(version, a, rolle, benutzerId, best, stichtag || null);
      setErgebnis(e);
      setBestaetigungen(best);
      if (e.fahrzeuge.length) {
        // Wie im Excel: Flotten-Blatt wird sortiert und ergänzt zurückgeschrieben
        setAnfrage({ ...a, fahrzeuge: e.fahrzeuge.map((f) => fahrzeugAus(f.eingabe, katalog.fahrzeugSpalten)) });
      }
      const dialog = ["VOLUMENKONTROLLE", "PLAUSIBILITAET_VERNEINT", "RAHMENPOLICE_AENDERN"].includes(e.status);
      setDialogOffen(dialog);
      if (e.status === "FERTIG") setSchritt("ergebnis");
      else if (!dialog) {
        // zum ersten Schritt mit markierten Feldern springen
        const offen = SCHRITTE.find((x) => offeneFelder(e.befunde, katalog, x) > 0);
        setSchritt(offen ?? (e.status === "BESTANDSSTRUKTUR_FEHLT" ? "schaden" : e.status === "GESAMTFLOTTE_UNVOLLSTAENDIG" ? "kunde" : "fahrzeuge"));
      }
    } catch (e) {
      setFehler(e instanceof Error ? e.message : String(e));
    } finally {
      setLaeuft(false);
    }
  }

  function neuStarten(start: Flottenanfrage) {
    geaendert(start);
    setErgebnis(null);
    setDialogOffen(false);
    setSchritt("kunde");
  }

  function exportieren() {
    const blob = new Blob([JSON.stringify(anfrage, null, 2)], { type: "application/json" });
    const a = document.createElement("a");
    a.href = URL.createObjectURL(blob);
    a.download = `${anfrage.gesamtFlotte.flottenname || "flotte"}.json`;
    a.click();
  }

  function importieren(datei: File) {
    datei.text().then((t) => {
      try {
        geaendert(JSON.parse(t));
        setErgebnis(null);
      } catch {
        setFehler("Datei ist keine gültige Flottenanfrage (JSON)");
      }
    });
  }

  if (!katalog) {
    return <div className="laden">{fehler ? `Service nicht erreichbar: ${fehler}` : "Lade Tarifdaten …"}</div>;
  }

  return (
    <div className="app">
      {kopf}
      <header>
        <div className="titel">
          {einbettung && <button onClick={einbettung.zurueck}>← Zurück zur Anfrage</button>}
          <h1>{einbettung ? einbettung.titel : probe ? "Proberechnung" : "Flotten-Tarifrechner"}</h1>
          <span className="version">Tarifversion</span>
          <select aria-label="Tarifversion" value={version} onChange={(e) => setVersion(e.target.value)}>
            {versionen.map((v) => (
              <option key={v.id}>{v.id}</option>
            ))}
          </select>
        </div>
        <div className="kopf-felder">
          {rollen.length > 1 ? (
            <>
              <label>
                Rolle
                <select value={rolle} onChange={(e) => setRolle(e.target.value)}>
                  {rollen.map((r) => (
                    <option key={r.name} value={r.name}>
                      {r.rolle.bezeichnung}
                    </option>
                  ))}
                </select>
              </label>
              <label>
                Benutzer-ID
                <input value={benutzerId} onChange={(e) => setBenutzerId(e.target.value)} size={8} />
              </label>
            </>
          ) : (
            <label>
              Rolle
              <span className="fest">{aktiveRolle?.bezeichnung ?? rolle}</span>
            </label>
          )}
          <label>
            Rechendatum
            <input type="date" value={stichtag} onChange={(e) => setStichtag(e.target.value)} />
          </label>
          <button className="neben" onClick={exportieren} title="Eingaben als JSON-Datei herunterladen (speichert nichts in der Anwendung)">Eingaben exportieren</button>
          <label className="datei neben" title="Eingaben aus einer JSON-Datei laden">
            Eingaben importieren
            <input type="file" accept="application/json" onChange={(e) => { if (e.target.files?.[0]) importieren(e.target.files[0]); e.target.value = ""; }} />
          </label>
          {!einbettung && <button className="neben" onClick={() => neuStarten(leereEingabe())} title="Alle Eingaben löschen und leer beginnen">Neu / Felder leeren</button>}
          {!einbettung && <button className="neben" onClick={() => neuStarten(beispiel)} title="Beispielflotte „Testflotte A“ laden">Beispiel laden</button>}
          {einbettung?.aktionen}
          {probe?.aktionen(anfrage)}
        </div>
      </header>
      {(einbettung?.kontext || probe) && <div className="rechner-kontext">{einbettung ? einbettung.kontext : probe!.kontext}</div>}

      <nav>
        {SCHRITTE.map((x, n) => {
          const offen = offeneFelder(ergebnis?.befunde, katalog, x);
          return (
            <button key={x} className={schritt === x ? "aktiv" : ""} onClick={() => setSchritt(x)} disabled={x === "ergebnis" && ergebnis?.status !== "FERTIG"}>
              {schritt === x && <motion.span layoutId="rechner-reiter" className="reiter-marke" transition={FEDER} />}
              {n + 1}. {SCHRITT_TEXT[x]}
              {offen > 0 && <span className="zaehler" title="Felder prüfen">{offen}</span>}
            </button>
          );
        })}
        <span className="luecke" />
        <button className="haupt" onClick={() => rechnen(KEINE_BESTAETIGUNG)} disabled={laeuft}>
          {laeuft ? "Rechne …" : "Prüfen & rechnen"}
        </button>
      </nav>

      {fehler && <div className="hinweis fehler">{fehler}</div>}
      {einbettung?.statuszeile}
      {ergebnis && (
        <div className={`hinweis ${ergebnis.status === "FERTIG" ? "ok" : "warn"}`}>
          <strong>{STATUS_TEXT[ergebnis.status] ?? ergebnis.status}</strong>
          {ergebnis.status !== "FERTIG" && <FarbLegende />}
        </div>
      )}

      <main id="inhalt" tabIndex={-1}>
        {schritt === "kunde" && (
          <>
            {einbettung && <AusDerAnfrage werte={anfrage.gesamtFlotte} />}
            <GesamtFormular schritt="kunde" felder={katalog.felder} werte={anfrage.gesamtFlotte} eingebettet={!!einbettung}
              farben={farbKarte(ergebnis?.befunde, "Gesamt-Flotte")} onChange={setzeFelder} />
          </>
        )}
        {schritt === "schaden" && (
          <>
            <GesamtFormular schritt="schaden" felder={katalog.felder} werte={anfrage.gesamtFlotte} eingebettet={!!einbettung}
              farben={farbKarte(ergebnis?.befunde, "Gesamt-Flotte")} onChange={setzeFelder} />
            {(strukturNoetig || aktiveRolle?.underwriterEng) && (
              <StrukturFormular
                katalog={katalog}
                anfrage={anfrage}
                strukturNoetig={strukturNoetig}
                art={strukturArt}
                setArt={setStrukturArt}
                jahre={jahre}
                migration={!!aktiveRolle?.underwriterEng}
                befunde={ergebnis?.befunde}
                onChange={geaendert}
              />
            )}
          </>
        )}
        {schritt === "fahrzeuge" && (
          <FahrzeugListe
            version={version}
            segmente={katalog.fahrzeugSegmente ?? []}
            fahrzeuge={anfrage.fahrzeuge}
            farben={farbKarte(ergebnis?.befunde, "Flotte")}
            ergebnis={ergebnis}
            nachlassSpalte={!!aktiveRolle?.erweiterteVersion || !!aktiveRolle?.supervisor}
            grossflotte={(anfrage.gesamtFlotte.flottengroesse ?? katalog.felder.find((f) => f.name === "flottengroesse")?.vorgabe) === "Groß"}
            onChange={(f) => geaendert({ ...anfrage, fahrzeuge: f })}
          />
        )}
        {schritt !== "ergebnis" && (
          <div className="weiter">
            {SCHRITTE.indexOf(schritt) > 0 && <button onClick={() => setSchritt(SCHRITTE[SCHRITTE.indexOf(schritt) - 1])}>← Zurück</button>}
            <span className="luecke" />
            {schritt !== "fahrzeuge" ? (
              <button className="haupt" onClick={() => setSchritt(SCHRITTE[SCHRITTE.indexOf(schritt) + 1])}>Weiter: {SCHRITT_TEXT[SCHRITTE[SCHRITTE.indexOf(schritt) + 1]]} →</button>
            ) : (
              <button className="haupt" onClick={() => rechnen(KEINE_BESTAETIGUNG)} disabled={laeuft}>{laeuft ? "Rechne …" : "Prüfen & rechnen"}</button>
            )}
          </div>
        )}
        {schritt === "ergebnis" && ergebnis?.status === "FERTIG" && <ErgebnisAnsicht e={ergebnis} />}

        {ergebnis && ergebnis.meldungen.length > 0 && (
          <section className="meldungen">
            <h3>Meldungen des Rechners</h3>
            <ul>
              {ergebnis.meldungen.map((m, i) => (
                <li key={i} className={m.art.toLowerCase()}>
                  {m.art === "FRAGE" && <span className="art">Rückfrage{m.antwortJa !== null ? ` (Antwort: ${m.antwortJa ? "Ja" : "Nein"})` : ""}: </span>}
                  {m.text}
                </li>
              ))}
            </ul>
          </section>
        )}
      </main>

      {dialogOffen && ergebnis && (
        <Dialog
          ergebnis={ergebnis}
          onSchliessen={() => setDialogOffen(false)}
          onBestaetigen={(b) => rechnen({ ...bestaetigungen, ...b })}
        />
      )}
    </div>
  );
}

function FarbLegende() {
  return (
    <span className="legende">
      <span className="f-widerspruch">widersprüchlich</span>
      <span className="f-ergaenzen">ergänzen</span>
      <span className="f-ggf">ggf. eingeben</span>
      <span className="f-rahmen">Abweichung Rahmenpolice</span>
    </span>
  );
}

const SCHRITTE: Schritt[] = ["kunde", "schaden", "fahrzeuge", "ergebnis"];
const SCHRITT_TEXT: Record<Schritt, string> = {
  kunde: "Kunde & Konditionen",
  schaden: "Schadenverlauf",
  fahrzeuge: "Fahrzeuge",
  ergebnis: "Ergebnis",
};

/** Anzahl markierter Eingaben (ergänzen, widersprüchlich) je Schritt. */
function offeneFelder(befunde: Befund[] | undefined, katalog: Katalog, schritt: Schritt): number {
  if (!befunde) return 0;
  return befunde.filter((b) => {
    if (!wichtig(b.farbe)) return false;
    if (b.bereich === "Gesamt-Flotte") {
      const f = katalog.felder.find((x) => x.zelle === b.feld);
      return !!f && schrittVonGruppe(f.gruppe) === schritt;
    }
    if (b.bereich === "Tableau" || b.bereich === "Tableaus" || b.bereich === "Migration") return schritt === "schaden";
    if (b.bereich === "Flotte") return schritt === "fahrzeuge";
    return false;
  }).length;
}

/** Daten, die in der Gesamtanwendung aus der Anfrage kommen und hier nicht erneut erfasst werden. */
function AusDerAnfrage({ werte }: { werte: Record<string, string | number | null> }) {
  const zeile = (titel: string, w: unknown) => (w === null || w === undefined || w === "" ? null : <span><b>{titel}:</b> {typeof w === "number" ? isoDatum(w) : String(w)}</span>);
  return (
    <div className="aus-anfrage">
      <span className="klein leise">Aus der Anfrage übernommen (dort ändern):</span>
      {zeile("Flotte", werte.flottenname)}
      {zeile("Rahmenpolice", werte.rahmenpolice)}
      {zeile("Vermittler", werte.vermittlerNr)}
      {zeile("Versicherungsbeginn", werte.versicherungsbeginn)}
      {zeile("Vorversicherer", werte.vorversicherer)}
    </div>
  );
}

function GesamtFormular(props: {
  schritt: Schritt;
  felder: Feld[];
  werte: Record<string, string | number | null>;
  eingebettet: boolean;
  farben: Map<string, Farbe>;
  onChange: (teil: Record<string, string | number | null>) => void;
}) {
  const gruppen = useMemo(() => {
    const g = new Map<string, Feld[]>();
    props.felder.filter((f) => schrittVonGruppe(f.gruppe) === props.schritt).forEach((f) => g.set(f.gruppe, [...(g.get(f.gruppe) ?? []), f]));
    return [...g.entries()];
  }, [props.felder, props.schritt]);
  const vorgaben = useMemo(() => Object.fromEntries(props.felder.map((f) => [f.name, f.vorgabe])), [props.felder]);
  const wert = (name: string) => props.werte[name] ?? (vorgaben[name] as string | number | null) ?? null;
  const [summeAufwand, setSummeAufwand] = useState(props.werte.aufwandGesamt !== null && props.werte.aufwandGesamt !== undefined);
  const [summeAnzahl, setSummeAnzahl] = useState(props.werte.anzahlGesamt !== null && props.werte.anzahlGesamt !== undefined);
  const kontext = { eingebettet: props.eingebettet, summeAufwand, summeAnzahl };
  return (
    <div className="formular">
      {gruppen.map(([gruppe, felder]) => {
        const sichtbare = felder.filter((f) => sichtbar(f.name, wert, kontext, props.farben.get(f.zelle)));
        if (!sichtbare.length) return null;
        return (
          <fieldset key={gruppe}>
            <legend>{gruppe.replace(/^\d+\.\s*/, "")}</legend>
            {sichtbare.map((f) => (
              <div key={f.name} className="feldblock">
                {f.name === "aufwandKH" || f.name === "aufwandGesamt" ? (
                  <Umschalter titel="Schadenaufwand bekannt" summe={summeAufwand} onChange={(x) => {
                    setSummeAufwand(x);
                    props.onChange(x ? { aufwandKH: null, aufwandKasko: null } : { aufwandGesamt: null });
                  }} />
                ) : null}
                {f.name === "anzahlKH" || f.name === "anzahlGesamt" ? (
                  <Umschalter titel="Schadenanzahl bekannt" summe={summeAnzahl} onChange={(x) => {
                    setSummeAnzahl(x);
                    props.onChange(x ? { anzahlKH: null, anzahlKasko: null } : { anzahlGesamt: null });
                  }} />
                ) : null}
                <FeldEingabe feld={f} wert={props.werte[f.name] ?? null} farbe={props.farben.get(f.zelle)} onChange={(v) => props.onChange({ [f.name]: v })} />
              </div>
            ))}
          </fieldset>
        );
      })}
    </div>
  );
}

function Umschalter(props: { titel: string; summe: boolean; onChange: (summe: boolean) => void }) {
  return (
    <div className="feld umschalter-zeile">
      <label>{props.titel}</label>
      <div className="umschalter">
        <label><input type="radio" checked={!props.summe} onChange={() => props.onChange(false)} /> getrennt nach KH und Kasko</label>
        <label><input type="radio" checked={props.summe} onChange={() => props.onChange(true)} /> nur als Summe</label>
      </div>
    </div>
  );
}

function FeldEingabe(props: { feld: Feld; wert: string | number | null; farbe?: Farbe; onChange: (v: string | number | null) => void }) {
  const { feld, wert } = props;
  const klasse = props.farbe ? FARB_KLASSE[props.farbe] : "";
  const vorgabe = feld.vorgabe === null || feld.vorgabe === undefined ? "" : String(feld.vorgabe);
  const id = `feld-${feld.name}`;
  const hilfe = feld.hinweis ? `${id}-hinweis` : undefined;
  let eingabe;
  if (feld.typ === "AUSWAHL") {
    eingabe = (
      <select id={id} aria-describedby={hilfe} className={klasse} value={wert === null ? "" : String(wert)} onChange={(e) => props.onChange(e.target.value === "" ? null : e.target.value)}>
        <option value="">{vorgabe ? `${vorgabe} (Vorgabe)` : "– bitte wählen –"}</option>
        {feld.optionen.map((o) => (
          <option key={o} value={o}>{o}</option>
        ))}
      </select>
    );
  } else if (feld.typ === "DATUM") {
    eingabe = <input id={id} aria-describedby={hilfe} type="date" className={klasse} value={wert === null ? "" : isoDatum(wert)} onChange={(e) => props.onChange(e.target.value || null)} />;
  } else if (feld.typ === "TEXT") {
    eingabe = <input id={id} aria-describedby={hilfe} className={klasse} value={wert === null ? "" : String(wert)} placeholder={vorgabe} onChange={(e) => props.onChange(e.target.value === "" ? null : e.target.value)} />;
  } else {
    eingabe = <ZahlFeld id={id} beschreibung={hilfe} className={klasse} wert={typeof wert === "number" ? wert : null} prozent={feld.typ === "PROZENT"} placeholder={vorgabe ? `Vorgabe ${feld.typ === "PROZENT" ? prozentZeigen(Number(vorgabe)) : vorgabe}` : ""} onChange={props.onChange} />;
  }
  return (
    <div className="feld">
      <label htmlFor={id} title={`Excel-Zelle ${feld.zelle}`}>
        {bezeichnungOhneNummer(feld.bezeichnung)}
        {feld.typ === "PROZENT" && " (%)"}
      </label>
      {eingabe}
      {feld.hinweis && <div className="feldhinweis" id={hilfe}>{feld.hinweis}</div>}
    </div>
  );
}

function StrukturRaster(props: { katalog: Katalog; struktur: Bestandsstruktur; ersteZeile: number; farben: Map<string, Farbe>; onChange: (s: Bestandsstruktur) => void }) {
  const s = props.struktur.segmente.length === 9 ? props.struktur : leereStruktur();
  return (
    <table className="raster">
      <thead>
        <tr><th>Risikosegment</th><th>KH</th><th>KV</th><th>KT</th></tr>
      </thead>
      <tbody>
        {props.katalog.risikosegmente.map((seg, i) => (
          <tr key={seg.name}>
            <td>{seg.bezeichnung}</td>
            {(["kh", "kv", "kt"] as const).map((sp, j) => (
              <td key={sp}>
                <ZahlFeld
                  className={FARB_KLASSE[props.farben.get(`${"BCD"[j]}${props.ersteZeile + i}`) ?? "NORMAL"]}
                  wert={s.segmente[i]?.[sp] ?? null}
                  onChange={(v) => {
                    const neu = s.segmente.map((x, k) => (k === i ? { ...x, [sp]: v } : x));
                    props.onChange({ segmente: neu });
                  }}
                />
              </td>
            ))}
          </tr>
        ))}
      </tbody>
    </table>
  );
}

function StrukturFormular(props: {
  katalog: Katalog;
  anfrage: Flottenanfrage;
  strukturNoetig: boolean;
  art: "durchschnitt" | "jahre";
  setArt: (a: "durchschnitt" | "jahre") => void;
  jahre: number;
  migration: boolean;
  befunde?: Befund[];
  onChange: (a: Flottenanfrage) => void;
}) {
  const { anfrage } = props;
  const jahrBasis = Number(anfrage.gesamtFlotte.juengstesJahr) || null;
  const jeJahr = Array.from({ length: props.jahre }, (_, j) => anfrage.bestandsstrukturJeJahr[j] ?? leereStruktur());
  return (
    <div className="formular">
      {props.strukturNoetig ? (
        <fieldset>
          <legend>Bestands-Struktur im Vergangenheits-Zeitraum</legend>
          <p className="erklaerung">
            Durchschnittliche Anzahl Verträge je Risikosegment und Sparte im Schadenvergangenheits-Zeitraum (Frage g: Bestands-Struktur nicht konstant).
          </p>
          <div className="umschalter">
            <label><input type="radio" checked={props.art === "durchschnitt"} onChange={() => props.setArt("durchschnitt")} /> ein Tableau für den Gesamt-Zeitraum</label>
            <label><input type="radio" checked={props.art === "jahre"} onChange={() => props.setArt("jahre")} /> ein Tableau pro Jahr</label>
          </div>
          {props.art === "durchschnitt" ? (
            <StrukturRaster katalog={props.katalog} struktur={anfrage.bestandsstruktur ?? leereStruktur()} ersteZeile={9} farben={farbKarte(props.befunde, "Tableau")} onChange={(s) => props.onChange({ ...anfrage, bestandsstruktur: s })} />
          ) : (
            <div className="jahre">
              {jeJahr.map((s, j) => (
                <div key={j}>
                  <h4>{jahrBasis ? `Jahr ${jahrBasis - j}` : `Jahr ${j + 1}`}{j === 0 ? " (jüngstes)" : ""}</h4>
                  <StrukturRaster
                    katalog={props.katalog}
                    struktur={s}
                    ersteZeile={9 + 9 * j}
                    farben={farbKarte(props.befunde, "Tableaus")}
                    onChange={(neu) => props.onChange({ ...anfrage, bestandsstrukturJeJahr: jeJahr.map((x, k) => (k === j ? neu : x)) })}
                  />
                </div>
              ))}
            </div>
          )}
        </fieldset>
      ) : (
        <p className="erklaerung">Die Bestands-Struktur ist konstant (Frage g = „ja“); ein Tableau ist nicht nötig.</p>
      )}
      {props.migration && (
        <fieldset>
          <legend>Migrationsnachlässe</legend>
          <table className="raster">
            <thead>
              <tr><th>Risikosegment</th><th>KH (%)</th><th>Kasko (%)</th></tr>
            </thead>
            <tbody>
              {props.katalog.risikosegmente.map((seg) => {
                const m = anfrage.migrationsnachlaesse.find((x) => x.segment === seg.name);
                const setze = (feld: "kh" | "kasko", v: number | null) => {
                  const rest = anfrage.migrationsnachlaesse.filter((x) => x.segment !== seg.name);
                  const neu = { segment: seg.name, kh: m?.kh ?? null, kasko: m?.kasko ?? null, [feld]: v };
                  props.onChange({ ...anfrage, migrationsnachlaesse: [...rest, neu] });
                };
                return (
                  <tr key={seg.name}>
                    <td>{seg.bezeichnung}</td>
                    <td><ZahlFeld prozent wert={m?.kh ?? null} onChange={(v) => setze("kh", v)} /></td>
                    <td><ZahlFeld prozent wert={m?.kasko ?? null} onChange={(v) => setze("kasko", v)} /></td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </fieldset>
      )}
    </div>
  );
}

function ErgebnisAnsicht({ e }: { e: Ergebnis }) {
  const s = e.summen!;
  return (
    <div className="ergebnis">
      <div className="kacheln">
        <Kachel titel="Jahresbeitrag gesamt (netto)" wert={euro(s.gesamt)} unter={`brutto ${euro(s.bruttoGesamt)}`} />
        <Kachel titel="KH" wert={euro(s.kh)} unter={`brutto ${euro(s.bruttoKh)}`} />
        <Kachel titel="Kasko" wert={euro(s.kasko)} unter={`brutto ${euro(s.bruttoKasko)}`} />
        <Kachel titel="Schutzbrief" wert={euro(s.schutzbrief)} unter={`brutto ${euro(s.bruttoSchutzbrief)}`} />
        <Kachel titel="mit Saisonkennzeichen" wert={euro(s.saison)} unter={`brutto ${euro(s.bruttoSaison)}`} />
      </div>
      <table className="kennzahlen">
        <tbody>
          <tr><th>Credibility KH / KV / KT</th><td>{e.credibility?.map((c) => zahlZeigen(c, 4)).join(" / ")}</td></tr>
          <tr><th>Istgröße (Nachlass/Zuschlag gesamt)</th><td>{prozentZeigen(e.istNachlass)} %</td></tr>
          <tr><th>Rahmenpolice</th><td>{e.rahmenpoliceKonform ? "konform" : "Abweichung übernommen (violett markiert)"}</td></tr>
          <tr><th>Stempel</th><td>{e.stempel}</td></tr>
          <tr><th>Tarifversion</th><td>{e.tarifdatenId}</td></tr>
        </tbody>
      </table>
      {e.nettoisiert && (
        <p className="erklaerung">Honorarmakler-Nachlass {prozentZeigen(e.nettoisiert.hmnl)} %: nettoisierte Summe {euro(e.nettoisiert.netto[3])}, brutto {euro(e.nettoisiert.brutto[3])}.</p>
      )}
      {e.angebote && (
        <>
          <h3>Angebote für weitere Fahrzeuge (Jahresbeiträge pro Fahrzeug, ohne Versicherungsteuer)</h3>
          <div className="tabelle-rahmen">
            <table className="angebote">
              <thead>
                <tr>{(e.angeboteKopf ?? []).map((k, i) => <th key={i}>{k === null ? "" : String(k)}</th>)}</tr>
              </thead>
              <tbody>
                {e.angebote.map((z, i) => (
                  <tr key={i} className={i === 0 ? "sb-kopf" : ""}>
                    {z.map((v, j) => (
                      <td key={j} className={typeof v === "number" ? "betrag" : ""}>{typeof v === "number" ? zahlZeigen(v, 0) : v === null ? "" : String(v)}</td>
                    ))}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </>
      )}
    </div>
  );
}

function Kachel(props: { titel: string; wert: string; unter: string }) {
  return (
    <div className="kachel">
      <div className="k-titel">{props.titel}</div>
      <div className="k-wert">{props.wert}</div>
      <div className="k-unter">{props.unter}</div>
    </div>
  );
}

function Dialog(props: { ergebnis: Ergebnis; onSchliessen: () => void; onBestaetigen: (b: Partial<Bestaetigungen>) => void }) {
  const e = props.ergebnis;
  const frage = [...e.meldungen].reverse().find((m) => m.art === "FRAGE");
  return (
    <div className="dialog-hintergrund">
      <div className="dialog">
        {e.status === "VOLUMENKONTROLLE" && (
          <>
            <h2>Kontrolle von Bestands-Volumen und -Struktur</h2>
            <p>
              Aus deinen Angaben zur Schadenvergangenheit folgt diese durchschnittliche Anzahl Verträge der Flotte im Vergangenheits-Zeitraum.
              Bitte bestätige, dass es tatsächlich so war, oder ändere die Angaben.
            </p>
            <table className="raster">
              <thead><tr><th>Risikosegment</th><th>KH</th><th>KV</th><th>KT</th></tr></thead>
              <tbody>
                {e.volumenKontrolle.map((v) => (
                  <tr key={v.segment}>
                    <td>{v.segment}</td>
                    <td className="betrag">{zahlZeigen(v.kh, 2)}</td>
                    <td className="betrag">{zahlZeigen(v.kv, 2)}</td>
                    <td className="betrag">{zahlZeigen(v.kt, 2)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
            <div className="knoepfe">
              <button onClick={props.onSchliessen}>Nicht OK: Angaben ändern</button>
              <button className="haupt" onClick={() => props.onBestaetigen({ volumenKontrolleBestaetigt: true })}>OK, weiter rechnen</button>
            </div>
          </>
        )}
        {e.status === "PLAUSIBILITAET_VERNEINT" && (
          <>
            <h2>Auffälligkeit</h2>
            <p>{frage?.text}</p>
            <div className="knoepfe">
              <button onClick={props.onSchliessen}>Nein, Angaben korrigieren</button>
              <button className="haupt" onClick={() => props.onBestaetigen({ plausibilitaetsHinweiseBestaetigen: true })}>Ja, Angaben sind korrekt</button>
            </div>
          </>
        )}
        {e.status === "RAHMENPOLICE_AENDERN" && (
          <>
            <h2>Abweichung von der Rahmenpolice</h2>
            <p>{frage?.text}</p>
            <div className="knoepfe">
              <button onClick={props.onSchliessen}>Eingaben ändern</button>
              <button className="haupt" onClick={() => props.onBestaetigen({ rahmenpoliceAbweichungUebernehmen: true })}>Abweichung übernehmen</button>
            </div>
          </>
        )}
      </div>
    </div>
  );
}

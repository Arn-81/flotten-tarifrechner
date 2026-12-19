import { useState } from "react";
import { Meldungen } from "../hilfen";
import { AppFehler, fehlerText, hochladen, senden } from "../schnittstelle";
import { mitJahr } from "./jahrwahl";
import { gehe } from "../Shell";
import type { ImportErgebnis, ZeilenStatus } from "./typen";

const STATUS: { s: ZeilenStatus; text: string; klasse: string }[] = [
  { s: "NEU", text: "Neu", klasse: "z-gewonnen" },
  { s: "UMSTELLEN", text: "Aktion umstellen", klasse: "z-wir" },
  { s: "AKTUALISIEREN", text: "Aktualisieren", klasse: "z-wir" },
  { s: "UNVERAENDERT", text: "Unverändert", klasse: "z-neutral" },
  { s: "KONFLIKT", text: "Konflikt", klasse: "z-warten" },
  { s: "FEHLER", text: "Fehler", klasse: "z-verloren" },
];

/** AKK-Excel einlesen: Datei wählen → prüfen (ändert nichts) → übernehmen. */
export default function Import() {
  const [datei, setDatei] = useState<File | null>(null);
  const [pruefung, setPruefung] = useState<ImportErgebnis | null>(null);
  const [ergebnis, setErgebnis] = useState<ImportErgebnis | null>(null);
  const [filter, setFilter] = useState<ZeilenStatus | "">("");
  const [laeuft, setLaeuft] = useState(false);
  const [fehler, setFehler] = useState<{ text: string; meldungen: string[] } | null>(null);
  const [info, setInfo] = useState<string | null>(null);

  async function ausfuehren(art: "pruefen" | "uebernehmen") {
    if (!datei) return;
    setLaeuft(true);
    setFehler(null);
    try {
      const f = new FormData();
      f.append("datei", datei);
      const r = await hochladen<ImportErgebnis>(mitJahr(`/api/sanierung/import/${art}`), f);
      if (art === "pruefen") {
        setPruefung(r);
        setErgebnis(null);
      } else {
        setErgebnis(r);
        setPruefung(null);
      }
    } catch (e) {
      setFehler({ text: fehlerText(e), meldungen: e instanceof AppFehler ? e.meldungen : [] });
    } finally {
      setLaeuft(false);
    }
  }

  async function jahresanlage() {
    setFehler(null);
    try {
      const r = await senden<{ anzahl: number }>("POST", mitJahr("/api/sanierung/jahresanlage"));
      setInfo(r.anzahl === 0 ? "Alle aktiven Rahmenverträge haben bereits eine Maßnahme." : `${r.anzahl} Maßnahmen „keine Aktion“ angelegt.`);
    } catch (e) {
      setFehler({ text: fehlerText(e), meldungen: [] });
    }
  }

  const anzeige = ergebnis ?? pruefung;
  const uebernehmbar = pruefung ? (pruefung.anzahl.NEU ?? 0) + (pruefung.anzahl.UMSTELLEN ?? 0) + (pruefung.anzahl.AKTUALISIEREN ?? 0) : 0;

  return (
    <>
      <div className="seitenkopf">
        <h2>AKK-Excel einlesen</h2>
        <span className="luecke" />
        <a href={mitJahr("/api/sanierung/import/vorlage")}><button>Vorlage mit Bestand herunterladen</button></a>
      </div>
      <section className="karte">
        <ol className="schrittfolge">
          <li className={datei ? "erledigt" : "aktiv"}>
            <b>Datei wählen</b>
            <div className="klein leise">Die Excel der AKK. Erkannt werden die Spalten der bisherigen Importdatei und der neuen Vorlage.</div>
            <label className="datei">
              {datei ? datei.name : "Excel-Datei auswählen …"}
              <input type="file" accept=".xlsx,.xlsm,.xls" onChange={(e) => { setDatei(e.target.files?.[0] ?? null); setPruefung(null); setErgebnis(null); }} />
            </label>
          </li>
          <li className={pruefung || ergebnis ? "erledigt" : datei ? "aktiv" : ""}>
            <b>Prüfen</b>
            <div className="klein leise">Zeigt, was passieren würde. Es wird noch nichts gespeichert.</div>
            <button className={!pruefung && !ergebnis ? "haupt" : ""} disabled={!datei || laeuft} onClick={() => ausfuehren("pruefen")}>
              {laeuft && !pruefung ? "Prüfe …" : "Datei prüfen"}
            </button>
          </li>
          <li className={ergebnis ? "erledigt" : pruefung ? "aktiv" : ""}>
            <b>Übernehmen</b>
            <div className="klein leise">Übernimmt alle Zeilen ohne Fehler und Konflikt.</div>
            <button className="haupt" disabled={!pruefung || uebernehmbar === 0 || laeuft} onClick={() => ausfuehren("uebernehmen")}>
              {uebernehmbar > 0 ? `${uebernehmbar} Zeilen übernehmen` : "Übernehmen"}
            </button>
          </li>
        </ol>
        <Meldungen fehler={fehler?.text ?? null} meldungen={fehler?.meldungen} />
      </section>

      {ergebnis && (
        <div className="hinweis ok">
          <span>Übernommen: {(ergebnis.anzahl.NEU ?? 0)} neu, {(ergebnis.anzahl.UMSTELLEN ?? 0)} umgestellt, {(ergebnis.anzahl.AKTUALISIEREN ?? 0)} aktualisiert.</span>
          <button onClick={() => gehe("sanierung/mails/ERSTINFORMATION")}>Weiter: Vermittler informieren</button>
        </div>
      )}

      {anzeige && (
        <section className="karte">
          <div className="karte-kopf">
            <h3>{ergebnis ? "Ergebnis" : "Vorschau"} · {anzeige.datei}</h3>
            <span className="klein leise">{anzeige.hinweise.join(" ")}</span>
          </div>
          <div className="filterleiste">
            <button className={`chip ${filter === "" ? "aktiv" : ""}`} onClick={() => setFilter("")}>Alle <span className="anzahl">{anzeige.zeilen.length}</span></button>
            {STATUS.filter((x) => anzeige.anzahl[x.s]).map((x) => (
              <button key={x.s} className={`chip ${filter === x.s ? "aktiv" : ""}`} onClick={() => setFilter(x.s)}>
                {x.text} <span className="anzahl">{anzeige.anzahl[x.s]}</span>
              </button>
            ))}
          </div>
          {anzeige.unbekannteSpalten.length > 0 && (
            <div className="klein warn-text">Nicht erkannte Spalten (werden ignoriert): {anzeige.unbekannteSpalten.join(", ")}</div>
          )}
          <table className="liste">
            <thead><tr><th>Zeile</th><th>Rahmenpolice</th><th>Kunde</th><th>Aktion</th><th>Ergebnis</th><th>Was passiert</th></tr></thead>
            <tbody>
              {anzeige.zeilen.filter((z) => !filter || z.status === filter).map((z) => {
                const st = STATUS.find((x) => x.s === z.status)!;
                return (
                  <tr key={z.blatt + z.zeile}>
                    <td className="klein leise">{z.blatt} {z.zeile}</td>
                    <td>{z.rahmenpolice}</td>
                    <td>{z.kunde}</td>
                    <td>{z.aktion}</td>
                    <td><span className={`status ${st.klasse}`}>{st.text}</span></td>
                    <td className="klein">
                      {z.meldungen.map((m) => <div key={m} className="rot">{m}</div>)}
                      {z.aenderungen.map((m) => <div key={m}>{m}</div>)}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </section>
      )}

      <details className="weitere">
        <summary>Weitere Funktionen</summary>
        <div className="karte">
          <p className="klein">Jahresanlage: legt für alle aktiven Rahmenverträge ohne Maßnahme im Jahr eine Maßnahme „keine Aktion“ an. Der AKK-Import stellt diese dann auf die Zielaktion um.</p>
          <button onClick={jahresanlage}>Jahresanlage „keine Aktion“ ausführen</button>
          {info && <div className="klein ok-text">{info}</div>}
        </div>
      </details>
    </>
  );
}

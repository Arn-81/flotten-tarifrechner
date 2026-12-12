import { useEffect, useRef, useState, type ReactNode } from "react";
import App from "../App";
import { euro } from "../format";
import type { Bestaetigungen, Ergebnis, Flottenanfrage } from "../types";
import { fehlerText, holen, senden } from "./schnittstelle";
import { gehe } from "./Shell";
import { NeueRechnungKnopf, Speicherkennzeichen, UEBERNAHME_SCHLUESSEL } from "./NeueRechnung";
import type { AnfrageDetail, AngebotDetail, AngebotZeile, RechenAntwort } from "./typen";

/**
 * Der bekannte Rechner, eingebettet in eine Anfrage. Sobald eine Berechnung fertig ist, wird sie als Angebot
 * (Entwurf) gespeichert; weitere Berechnungen aktualisieren denselben Entwurf. Versendete Angebote sind nur
 * ansehbar; Änderungen daran ergeben ein neues Angebot.
 */
export default function AngebotRechnen(props: { kopf: ReactNode; anfrageId: number; angebotId: number | null; alternative: boolean; ausProbe?: boolean; schreiben?: boolean }) {
  const [start, setStart] = useState<{ eingabe: Flottenanfrage; anfrage: AnfrageDetail; angebot: AngebotZeile | null; ausProbe: boolean } | null>(null);
  const [fehler, setFehler] = useState<string | null>(null);
  const [gespeichert, setGespeichert] = useState<AngebotZeile | null>(null);
  const [bezeichnung, setBezeichnung] = useState("");
  const entwurf = useRef<AngebotZeile | null>(null);

  useEffect(() => {
    (async () => {
      try {
        const anfrage = await holen<AnfrageDetail>(`/api/anfragen/${props.anfrageId}`);
        if (props.angebotId) {
          const d = await holen<AngebotDetail>(`/api/angebote/${props.angebotId}`);
          entwurf.current = d.angebot.status === "ENTWURF" ? d.angebot : null;
          setBezeichnung(d.angebot.bezeichnung);
          setStart({ eingabe: d.eingabe, anfrage, angebot: d.angebot, ausProbe: false });
        } else {
          // Aus einer Proberechnung übernommen: deren Eingaben plus Kopfdaten der Anfrage
          const probe = props.ausProbe ? sessionStorage.getItem(UEBERNAHME_SCHLUESSEL) : null;
          const eingabe = probe
            ? await senden<Flottenanfrage>("POST", `/api/anfragen/${props.anfrageId}/rechner-vorlage`, JSON.parse(probe))
            : await holen<Flottenanfrage>(`/api/anfragen/${props.anfrageId}/rechner-vorlage`);
          if (probe) sessionStorage.removeItem(UEBERNAHME_SCHLUESSEL);
          const aktiv = anfrage.angebote.filter((x) => x.status !== "VERWORFEN").length;
          setBezeichnung(aktiv === 0 ? "Hauptangebot" : `Alternative ${aktiv}`);
          setStart({ eingabe, anfrage, angebot: null, ausProbe: !!probe });
        }
      } catch (e) {
        setFehler(fehlerText(e));
      }
    })();
  }, [props.anfrageId, props.angebotId]);

  if (!start) return <div className="app">{props.kopf}<div className="laden">{fehler ?? "Lade …"}</div></div>;

  const nurAnsehen = start.angebot !== null && start.angebot.status !== "ENTWURF";

  async function rechne(version: string, eingabe: Flottenanfrage, bestaetigungen: Bestaetigungen, stichtag: string | null): Promise<Ergebnis> {
    const auftrag = { bezeichnung: bezeichnung || null, anfrage: eingabe, bestaetigungen, stichtag, tarifversion: version };
    const r = entwurf.current
      ? await senden<RechenAntwort>("PUT", `/api/angebote/${entwurf.current.id}`, { auftrag, version: entwurf.current.version })
      : await senden<RechenAntwort>("POST", `/api/anfragen/${props.anfrageId}/angebote`, auftrag);
    if (r.gespeichert && r.angebot) {
      entwurf.current = r.angebot;
      setGespeichert(r.angebot);
    }
    return r.ergebnis;
  }

  const titel = `${start.anfrage.flottenname} · ${start.anfrage.rahmenpolice}`;
  // Kopfzeile: wofür wird gerechnet, und wird gespeichert?
  const aktuell = gespeichert ?? (nurAnsehen ? null : start.angebot);
  const kontext = (
    <>
      <Speicherkennzeichen gespeichert={!!props.schreiben} text={!props.schreiben ? "wird nicht gespeichert (nur Lesen)" : undefined} />
      <span>
        Anfrage <b>{start.anfrage.flottenname}</b>
        {" · "}
        {nurAnsehen && !gespeichert
          ? <>Angebot {start.angebot!.nummer} „{start.angebot!.bezeichnung}“ ist versendet und bleibt unverändert; eine neue Berechnung wird als <b>neues Angebot</b> gespeichert.</>
          : aktuell
            ? <>Angebot {aktuell.nummer} „{aktuell.bezeichnung}“ (Entwurf): jede Berechnung aktualisiert diesen Entwurf.</>
            : <>neues Angebot „{bezeichnung || "…"}“: wird beim ersten „Prüfen &amp; rechnen“ gespeichert.</>}
        {start.ausProbe && <> Eingaben aus der Proberechnung übernommen.</>}
      </span>
    </>
  );
  return (
    <App
      kopf={props.kopf}
      einbettung={{
        titel,
        kontext,
        aktionen: <NeueRechnungKnopf schreiben={!!props.schreiben} />,
        anfrage: start.eingabe,
        zurueck: () => gehe(`anfragen/${props.anfrageId}`),
        rechne: nurAnsehen
          ? async (v, e, b, s) => {
              // Versendete Angebote: Ergebnis zeigen, aber nicht überschreiben -> als neues Angebot rechnen
              entwurf.current = null;
              return rechne(v, e, b, s);
            }
          : rechne,
        statuszeile: (
          <div className="hinweis angebotszeile">
            <label>
              Bezeichnung des Angebots{" "}
              <input value={bezeichnung} onChange={(e) => setBezeichnung(e.target.value)} size={32} />
            </label>
            {nurAnsehen && <span>Dieses Angebot ist versendet und bleibt unverändert. Eine neue Berechnung wird als neues Angebot gespeichert.</span>}
            {gespeichert ? (
              <span className="gruen">
                Gespeichert als Angebot {gespeichert.nummer} ({gespeichert.bezeichnung}): {euro(gespeichert.beitragNetto)} netto.{" "}
                <button onClick={() => gehe(`anfragen/${props.anfrageId}`)}>Zur Anfrage</button>
              </span>
            ) : (
              <span className="leise">Wird gespeichert, sobald die Berechnung fertig ist („Prüfen &amp; rechnen“).</span>
            )}
          </div>
        ),
      }}
    />
  );
}

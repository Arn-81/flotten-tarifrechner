import { useEffect, useState } from "react";
import App from "../App";
import AnfrageDetailSeite from "./AnfrageDetail";
import Anfragen from "./Anfragen";
import AngebotRechnen from "./AngebotRechnen";
import BenutzerSeite from "./Benutzer";
import Kennzahlen from "./kennzahlen/Kennzahlen";
import Stammdaten from "./Stammdaten";
import Sanierung from "./sanierung/Sanierung";
import { abmelden } from "./schnittstelle";
import type { Sitzung } from "./typen";

/** Einfache Navigation über den Hash (#/anfragen/12), damit Links und „Zurück“ im Browser funktionieren. */
function useRoute(): [string[], URLSearchParams] {
  const [hash, setHash] = useState(window.location.hash);
  useEffect(() => {
    const h = () => setHash(window.location.hash);
    window.addEventListener("hashchange", h);
    return () => window.removeEventListener("hashchange", h);
  }, []);
  const [pfad, abfrage] = hash.replace(/^#\/?/, "").split("?");
  return [pfad.split("/").filter(Boolean), new URLSearchParams(abfrage ?? "")];
}

export function gehe(pfad: string) {
  window.location.hash = "#/" + pfad;
}

export default function Shell({ sitzung, onAbgemeldet }: { sitzung: Sitzung; onAbgemeldet: () => void }) {
  const [teile, abfrage] = useRoute();
  const darf = (r: string) => sitzung.rollen.includes(r);
  // Führungskräfte und Agenturen sehen nur die Kennzahlen (keine Bearbeitung).
  const nurKennzahlen = darf("FUEHRUNG") || darf("AGENTUR");
  const bereich = nurKennzahlen ? "kennzahlen" : (teile[0] ?? "anfragen");

  const kopf = (
    <div className="app-kopf">
      <a className="marke" href={nurKennzahlen ? "#/kennzahlen" : "#/anfragen"} title="Zur Startseite">
        <img src="/logo-wuerttembergische-hell.png" alt="Württembergische" />
        <span>Flotte</span>
      </a>
      {!nurKennzahlen && (
        <>
          <a className={bereich === "anfragen" ? "aktiv" : ""} href="#/anfragen">Anfragen</a>
          <a className={bereich === "rechner" ? "aktiv" : ""} href="#/rechner">Tarifrechner</a>
          {darf("SANIERUNG") && <a className={bereich === "sanierung" ? "aktiv" : ""} href="#/sanierung">Sanierung</a>}
        </>
      )}
      <a className={bereich === "kennzahlen" ? "aktiv" : ""} href="#/kennzahlen">Kennzahlen</a>
      {!nurKennzahlen && <a className={bereich === "stammdaten" ? "aktiv" : ""} href="#/stammdaten">Stammdaten</a>}
      {darf("ADMIN") && <a className={bereich === "benutzer" ? "aktiv" : ""} href="#/benutzer">Benutzer</a>}
      <span className="luecke" />
      {sitzung.mailVersandmodus !== "ECHT" && (
        <span className="modus" title="Mails verlassen die Testumgebung nicht">Mailversand: {sitzung.mailVersandmodus === "DATEI" ? "als Datei" : "Test-Postfach"}</span>
      )}
      <span className="wer" title={sitzung.rollen.join(", ")}>
        {sitzung.name} ({sitzung.kennung}){sitzung.tarifrolleBezeichnung ? ` · ${sitzung.tarifrolleBezeichnung}` : ""}
      </span>
      <button onClick={async () => { await abmelden(); onAbgemeldet(); }}>Abmelden</button>
    </div>
  );

  if (bereich === "anfragen" && teile[1] && teile[2] === "rechnen") {
    return (
      <AngebotRechnen
        key={teile.join("/") + abfrage.toString()}
        kopf={kopf}
        anfrageId={Number(teile[1])}
        angebotId={abfrage.get("angebot") ? Number(abfrage.get("angebot")) : null}
        alternative={abfrage.get("alternative") === "1"}
      />
    );
  }
  if (bereich === "rechner") return <App kopf={kopf} />;

  return (
    <div className="app">
      {kopf}
      <main className="seite">
        {bereich === "anfragen" && (!teile[1] || teile[1] === "neu") && <Anfragen key={teile[1] ?? "liste"} sitzung={sitzung} neu={teile[1] === "neu"} />}
        {bereich === "anfragen" && teile[1] && teile[1] !== "neu" && <AnfrageDetailSeite key={teile[1]} id={Number(teile[1])} sitzung={sitzung} />}
        {bereich === "kennzahlen" && <Kennzahlen teile={nurKennzahlen && teile[0] !== "kennzahlen" ? [] : teile.slice(1)} />}
        {bereich === "stammdaten" && <Stammdaten sitzung={sitzung} />}
        {bereich === "sanierung" && darf("SANIERUNG") && <Sanierung teile={teile.slice(1)} />}
        {bereich === "benutzer" && darf("ADMIN") && <BenutzerSeite />}
      </main>
    </div>
  );
}

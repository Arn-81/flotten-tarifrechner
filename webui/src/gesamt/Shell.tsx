import { useEffect, useState } from "react";
import App from "../App";
import AnfrageDetailSeite from "./AnfrageDetail";
import Anfragen from "./Anfragen";
import AngebotRechnen from "./AngebotRechnen";
import BenutzerSeite from "./Benutzer";
import Kennzahlen from "./kennzahlen/Kennzahlen";
import Versionsanzeige from "./versionsanzeige";
import { NeueRechnungKnopf, PROBE_SCHLUESSEL, Speicherkennzeichen } from "./NeueRechnung";
import Betrieb from "./Betrieb";
import Stammdaten from "./Stammdaten";
import Sanierung from "./sanierung/Sanierung";
import { abmelden } from "./schnittstelle";
import type { Sitzung } from "./typen";
import { Calculator, ChartColumn, Database, Inbox, Settings2, Users, Wrench, type LucideIcon } from "lucide-react";
import { motion } from "motion/react";
import { DarstellungKnopf, FEDER, Logo } from "./erscheinung";

/** Symbole der Hauptnavigation (lucide, Strichstärke 1,75). */
const SYMBOLE: Record<string, LucideIcon> = {
  anfragen: Inbox,
  sanierung: Wrench,
  kennzahlen: ChartColumn,
  rechner: Calculator,
  stammdaten: Database,
  benutzer: Users,
  betrieb: Settings2,
};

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

  // Technische Einzelheiten (Bot, Host, JSON): nur mit der Rolle SANIERUNG, die die Schnittstellen dafür freigibt.
  const betrieb = darf("SANIERUNG") || darf("ADMIN");
  const link = (ziel: string, text: string) => {
    const aktiv = bereich === ziel;
    const Symbol = SYMBOLE[ziel];
    return (
      <a className={aktiv ? "aktiv" : ""} href={`#/${ziel}`} aria-current={aktiv ? "page" : undefined}>
        {aktiv && <motion.span layoutId="nav-marke" className="nav-marke" transition={FEDER} />}
        {Symbol && <Symbol size={18} strokeWidth={1.75} aria-hidden="true" />}
        {text}
      </a>
    );
  };

  const kopf = (
    <>
      <a className="sprung" href="#inhalt" onClick={(e) => { e.preventDefault(); document.getElementById("inhalt")?.focus(); }}>Zum Inhalt springen</a>
      <header className="app-kopf">
        <a className="marke" href={nurKennzahlen ? "#/kennzahlen" : "#/anfragen"} title="Zur Startseite">
          <Logo />
          <span>Flotte</span>
        </a>
        <span className="luecke" />
        {!nurKennzahlen && sitzung.mailVersandmodus !== "ECHT" && (
          <span className="modus" title="Mails verlassen die Testumgebung nicht">Testsystem: Mails {sitzung.mailVersandmodus === "DATEI" ? "als Datei" : "im Test-Postfach"}</span>
        )}
        {nurKennzahlen && <Versionsanzeige version={sitzung.version} className="im-kopf" />}
        <DarstellungKnopf />
        <span className="wer" title={`Kennung ${sitzung.kennung ?? ""}`}>{sitzung.name ?? sitzung.kennung}</span>
        <button className="leise-knopf" onClick={async () => { await abmelden(); onAbgemeldet(); }}>Abmelden</button>
      </header>
      {!nurKennzahlen && (
        <nav className="seitenleiste" aria-label="Hauptnavigation">
          <div className="gruppe">Vorgänge</div>
          {link("anfragen", "Anfragen")}
          {darf("SANIERUNG") && link("sanierung", "Sanierung")}
          <div className="gruppe">Auswertung</div>
          {link("kennzahlen", "Kennzahlen")}
          <div className="gruppe">Werkzeuge</div>
          {link("rechner", "Proberechnung")}
          <div className="gruppe">Daten</div>
          {link("stammdaten", "Stammdaten")}
          {(darf("ADMIN") || betrieb) && <div className="gruppe">Verwaltung</div>}
          {darf("ADMIN") && link("benutzer", "Benutzer")}
          {betrieb && link("betrieb", "Betrieb")}
          <Versionsanzeige version={sitzung.version} className="unten" />
        </nav>
      )}
    </>
  );

  if (bereich === "anfragen" && teile[1] && teile[2] === "rechnen") {
    return (
      <AngebotRechnen
        key={teile.join("/") + abfrage.toString()}
        kopf={kopf}
        anfrageId={Number(teile[1])}
        angebotId={abfrage.get("angebot") ? Number(abfrage.get("angebot")) : null}
        alternative={abfrage.get("alternative") === "1"}
        ausProbe={abfrage.get("aus") === "probe"}
        schreiben={darf("SACHBEARBEITUNG")}
      />
    );
  }
  if (bereich === "rechner") {
    const schreiben = darf("SACHBEARBEITUNG");
    return (
      <App
        key={abfrage.get("neu") ?? "probe"}
        kopf={kopf}
        probe={{
          speicherSchluessel: PROBE_SCHLUESSEL,
          kontext: (
            <>
              <Speicherkennzeichen gespeichert={false} />
              <span>Freie Rechnung ohne Anfrage. Ergebnis und Eingaben werden nicht in der Anwendung gespeichert.{schreiben ? " Zum Speichern: „Als Angebot speichern …“." : ""}</span>
            </>
          ),
          aktionen: (eingabe) => (
            <>
              <NeueRechnungKnopf schreiben={schreiben} />
              {schreiben && <NeueRechnungKnopf schreiben uebernahme={() => eingabe} text="Als Angebot speichern …" haupt />}
            </>
          ),
        }}
      />
    );
  }

  return (
    <div className="app">
      {kopf}
      <main className="seite" id="inhalt" tabIndex={-1}>
        {bereich === "anfragen" && (!teile[1] || teile[1] === "neu") && <Anfragen key={(teile[1] ?? "liste") + abfrage.toString()} sitzung={sitzung} neu={teile[1] === "neu"} danachRechnen={abfrage.get("rechnen")} />}
        {bereich === "anfragen" && teile[1] && teile[1] !== "neu" && <AnfrageDetailSeite key={teile[1]} id={Number(teile[1])} sitzung={sitzung} />}
        {bereich === "kennzahlen" && <Kennzahlen teile={nurKennzahlen && teile[0] !== "kennzahlen" ? [] : teile.slice(1)} />}
        {bereich === "stammdaten" && <Stammdaten sitzung={sitzung} />}
        {bereich === "sanierung" && darf("SANIERUNG") && <Sanierung teile={teile.slice(1)} />}
        {bereich === "benutzer" && darf("ADMIN") && <BenutzerSeite />}
        {bereich === "betrieb" && betrieb && <Betrieb admin={darf("ADMIN")} sanierung={darf("SANIERUNG")} />}
      </main>
    </div>
  );
}

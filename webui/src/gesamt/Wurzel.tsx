import { MotionConfig } from "motion/react";
import { useEffect, useState } from "react";
import App from "../App";
import Anmeldung from "./Anmeldung";
import Rueckmeldung from "./sanierung/Rueckmeldung";
import Shell from "./Shell";
import type { Sitzung } from "./typen";

/**
 * Startpunkt der Oberfläche. Liefert der Server eine Sitzung, läuft die Oberfläche in der Gesamtanwendung
 * (Anmeldung, Anfragen, Angebote, Stammdaten); sonst als eigenständiger Tarifrechner wie bisher.
 */
export default function Wurzel() {
  // Rückmelde-Link für Vermittler aus der Aktionsmail: ohne Anmeldung
  const link = window.location.hash.match(/^#\/rueckmeldung\/([0-9a-f]{48})$/);
  if (link) return <Rueckmeldung token={link[1]} />;
  return (
    <MotionConfig reducedMotion="user">
      <Anwendung />
    </MotionConfig>
  );
}

function Anwendung() {
  const [sitzung, setSitzung] = useState<Sitzung | null | "eigenstaendig">(null);

  async function laden() {
    try {
      const r = await fetch("/api/sitzung", { credentials: "same-origin" });
      if (!r.ok) {
        setSitzung("eigenstaendig");
        return;
      }
      setSitzung((await r.json()) as Sitzung);
    } catch {
      setSitzung("eigenstaendig");
    }
  }

  useEffect(() => {
    laden();
  }, []);

  if (sitzung === null) return <div className="laden">Lade …</div>;
  if (sitzung === "eigenstaendig") return <App />;
  if (!sitzung.angemeldet) return <Anmeldung onAngemeldet={laden} version={sitzung.version} />;
  return <Shell sitzung={sitzung} onAbgemeldet={laden} />;
}

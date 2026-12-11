import { useEffect, useState } from "react";
import App from "../App";
import Anmeldung from "./Anmeldung";
import Shell from "./Shell";
import type { Sitzung } from "./typen";

/**
 * Startpunkt der Oberfläche. Liefert der Server eine Sitzung, läuft die Oberfläche in der Gesamtanwendung
 * (Anmeldung, Anfragen, Angebote, Stammdaten); sonst als eigenständiger Tarifrechner wie bisher.
 */
export default function Wurzel() {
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
  if (!sitzung.angemeldet) return <Anmeldung onAngemeldet={laden} />;
  return <Shell sitzung={sitzung} onAbgemeldet={laden} />;
}

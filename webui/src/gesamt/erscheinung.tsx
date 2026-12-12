import { Monitor, Moon, Sun } from "lucide-react";
import { useEffect, useState } from "react";

/** Federkurve für alle Bewegungen (Projektvorgabe: stiffness 400, damping 30). */
export const FEDER = { type: "spring", stiffness: 400, damping: 30 } as const;

/** Darstellung: folgt dem System oder ist fest hell bzw. dunkel. Gilt nur in diesem Browser. */
export type Darstellung = "system" | "hell" | "dunkel";
const SCHLUESSEL = "flotte-darstellung";

function gespeichert(): Darstellung {
  try {
    const w = localStorage.getItem(SCHLUESSEL);
    if (w === "hell" || w === "dunkel") return w;
  } catch {
    /* ohne Speicher: wie System */
  }
  return "system";
}

function anwenden(d: Darstellung) {
  const wurzel = document.documentElement;
  if (d === "system") delete wurzel.dataset.theme;
  else wurzel.dataset.theme = d === "hell" ? "light" : "dark";
}

const NAECHSTE: Record<Darstellung, Darstellung> = { system: "hell", hell: "dunkel", dunkel: "system" };
const NAME: Record<Darstellung, string> = { system: "wie System", hell: "Hell", dunkel: "Dunkel" };

/** Knopf in der Kopfleiste: wechselt System → Hell → Dunkel. */
export function DarstellungKnopf() {
  const [d, setD] = useState<Darstellung>(gespeichert);
  useEffect(() => {
    anwenden(d);
    try {
      if (d === "system") localStorage.removeItem(SCHLUESSEL);
      else localStorage.setItem(SCHLUESSEL, d);
    } catch {
      /* nicht speicherbar: gilt bis zum Neuladen */
    }
  }, [d]);
  const Symbol = d === "hell" ? Sun : d === "dunkel" ? Moon : Monitor;
  const text = `Darstellung: ${NAME[d]} (wechseln zu ${NAME[NAECHSTE[d]]})`;
  return (
    <button type="button" className="leise-knopf symbol-knopf" onClick={() => setD(NAECHSTE[d])} title={text} aria-label={text}>
      <Symbol size={18} strokeWidth={1.75} aria-hidden="true" />
    </button>
  );
}

/** Logo der Württembergischen: dunkle Schrift im Hellmodus, helle Schrift im Dunkelmodus (Umschaltung per CSS). */
export function Logo({ className }: { className?: string }) {
  const k = className ? className + " " : "";
  return (
    <>
      <img className={k + "logo-hell"} src="/logo-wuerttembergische.png" alt="Württembergische" />
      <img className={k + "logo-dunkel"} src="/logo-wuerttembergische-hell.png" alt="Württembergische" />
    </>
  );
}

import { useState } from "react";
import { anmelden, fehlerText } from "./schnittstelle";
import type { Version } from "./typen";
import Versionsanzeige from "./versionsanzeige";

export default function Anmeldung({ onAngemeldet, version }: { onAngemeldet: () => void; version?: Version | null }) {
  const [kennung, setKennung] = useState("");
  const [passwort, setPasswort] = useState("");
  const [fehler, setFehler] = useState<string | null>(null);
  const [laeuft, setLaeuft] = useState(false);

  async function los(e: React.FormEvent) {
    e.preventDefault();
    if (!kennung.trim() || !passwort) {
      setFehler(!kennung.trim() ? "Bitte geben Sie Ihre Kennung ein." : "Bitte geben Sie Ihr Passwort ein.");
      return;
    }
    setLaeuft(true);
    setFehler(null);
    try {
      await anmelden(kennung.trim(), passwort);
      onAngemeldet();
    } catch (x) {
      setFehler(fehlerText(x));
    } finally {
      setLaeuft(false);
    }
  }

  return (
    <div className="anmeldung">
      <form onSubmit={los}>
        <img className="logo" src="/logo-wuerttembergische.png" alt="Württembergische" />
        <h1>Flotte</h1>
        <p className="erklaerung">Anfragen, Angebote und Tarifrechner Kfz-Flotte</p>
        <label>
          Kennung
          <input autoFocus value={kennung} onChange={(e) => setKennung(e.target.value)} autoComplete="username" />
        </label>
        <label>
          Passwort
          <input type="password" value={passwort} onChange={(e) => setPasswort(e.target.value)} autoComplete="current-password" />
        </label>
        {fehler && <div className="hinweis fehler" role="alert">{fehler}</div>}
        <button className="haupt" disabled={laeuft}>{laeuft ? "Anmelden …" : "Anmelden"}</button>
        <Versionsanzeige version={version} className="anmeldung-version" />
      </form>
    </div>
  );
}

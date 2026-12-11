import { useState } from "react";
import { anmelden, fehlerText } from "./schnittstelle";

export default function Anmeldung({ onAngemeldet }: { onAngemeldet: () => void }) {
  const [kennung, setKennung] = useState("");
  const [passwort, setPasswort] = useState("");
  const [fehler, setFehler] = useState<string | null>(null);
  const [laeuft, setLaeuft] = useState(false);

  async function los(e: React.FormEvent) {
    e.preventDefault();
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
        {fehler && <div className="hinweis fehler">{fehler}</div>}
        <button className="haupt" disabled={laeuft || !kennung || !passwort}>{laeuft ? "Anmelden …" : "Anmelden"}</button>
      </form>
    </div>
  );
}

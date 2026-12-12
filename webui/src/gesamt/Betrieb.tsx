import { useState } from "react";
import Host from "./sanierung/Host";
import { fehlerText, senden } from "./schnittstelle";

/**
 * Bereich „Betrieb“: technische Einzelheiten, die im Tagesgeschäft nicht gebraucht werden (Übergaben an Bot Sandra
 * mit Vorgangsnummer und JSON-Datei, Anwendung sauber beenden). Sichtbar für Administratoren und die
 * Sanierungsverantwortlichen.
 */
export default function Betrieb({ admin, sanierung }: { admin: boolean; sanierung: boolean }) {
  return (
    <>
      <div className="seitenkopf">
        <h2>Betrieb</h2>
        <span className="leise">Technische Einzelheiten für Administratoren und Sanierungsverantwortliche</span>
      </div>
      {admin && <AnwendungBeenden />}
      {sanierung && <Host ansicht="betrieb" />}
    </>
  );
}

/** Sauberes Beenden: die Datenbank wird ordentlich geschlossen, keine Speicherung geht verloren. */
function AnwendungBeenden() {
  const [sicher, setSicher] = useState(false);
  const [stand, setStand] = useState<string | null>(null);
  const [fehler, setFehler] = useState<string | null>(null);
  async function beenden() {
    try {
      await senden("POST", "/api/betrieb/beenden");
      setStand("Die Anwendung wird beendet. Diese Seite funktioniert erst nach einem Neustart wieder.");
    } catch (e) {
      setFehler(fehlerText(e));
    }
  }
  return (
    <section className="karte">
      <h3>Anwendung beenden</h3>
      <p className="leise">
        Beendet die Anwendung sauber: laufende Vorgänge werden abgeschlossen und die Datenbank ordentlich geschlossen.
        Danach ist die Anwendung für alle Benutzer nicht mehr erreichbar, bis sie neu gestartet wird.
        Ohne Anmeldung geht das auf dem Server mit <code>tools\betrieb\beenden.ps1</code>.
      </p>
      {stand ? <div className="hinweis ok">{stand}</div> : (
        <div className="knoepfe" style={{ justifyContent: "flex-start" }}>
          {!sicher ? <button onClick={() => setSicher(true)}>Anwendung beenden …</button> : (
            <>
              <span>Wirklich beenden?</span>
              <button onClick={() => setSicher(false)}>Abbrechen</button>
              <button className="haupt" onClick={beenden}>Ja, jetzt beenden</button>
            </>
          )}
        </div>
      )}
      {fehler && <div className="hinweis fehler">{fehler}</div>}
    </section>
  );
}

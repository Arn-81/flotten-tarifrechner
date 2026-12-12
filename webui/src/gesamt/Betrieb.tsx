import Host from "./sanierung/Host";

/**
 * Bereich „Betrieb“: technische Einzelheiten, die im Tagesgeschäft nicht gebraucht werden (Übergaben an Bot Sandra
 * mit Vorgangsnummer und JSON-Datei). Sichtbar für Administratoren und die Sanierungsverantwortlichen.
 */
export default function Betrieb() {
  return (
    <>
      <div className="seitenkopf">
        <h2>Betrieb</h2>
        <span className="leise">Technische Einzelheiten für Administratoren und Sanierungsverantwortliche</span>
      </div>
      <Host ansicht="betrieb" />
    </>
  );
}

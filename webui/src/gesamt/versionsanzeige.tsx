import type { Version } from "./typen";

const zeit = (iso: string | null) =>
  iso ? new Date(iso).toLocaleString("de-DE", { day: "2-digit", month: "2-digit", year: "numeric", hour: "2-digit", minute: "2-digit" }) : null;

/** Kurze Versionsangabe, z. B. „Version 0.1.0 · Stand ee231c7 · gebaut 12.12.2026, 10:45“; Details im Tooltip. */
export function versionText(v: Version | null | undefined): string {
  if (!v) return "";
  return [v.version && `Version ${v.version.replace(/-SNAPSHOT$/, "")}`,
    v.commit && `Stand ${v.commit}${v.geaendert ? "*" : ""}`,
    v.buildZeit && `gebaut ${zeit(v.buildZeit)}`].filter(Boolean).join(" · ");
}

export default function Versionsanzeige({ version, className }: { version: Version | null | undefined; className?: string }) {
  if (!version) return null;
  const details = [
    version.version && `Version: ${version.version}`,
    version.branch && `Branch: ${version.branch}`,
    version.commit && `Commit: ${version.commit}${version.geaendert ? " (mit nicht eingecheckten Änderungen)" : ""}`,
    version.commitZeit && `Commit vom: ${zeit(version.commitZeit)}`,
    version.buildZeit && `Gebaut: ${zeit(version.buildZeit)}`,
    version.tarifversionen.length > 0 && `Tarif: ${version.tarifversionen.join(", ")}`,
  ].filter(Boolean).join("\n");
  return (
    <div className={`versionsanzeige ${className ?? ""}`} title={details}>
      {versionText(version) || "Version unbekannt"}
      {version.tarifversionen.length > 0 && <div>Tarif {version.tarifversionen[0]}</div>}
    </div>
  );
}

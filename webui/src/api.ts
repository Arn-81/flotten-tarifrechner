import type { Bestaetigungen, Ergebnis, Flottenanfrage, Katalog, Rolle, Typklasse } from "./types";

/** CSRF-Token der Gesamtanwendung (Cookie XSRF-TOKEN); im eigenständigen Rechner nicht vorhanden. */
export function xsrfKopf(): Record<string, string> {
  const m = document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/);
  return m ? { "X-XSRF-TOKEN": decodeURIComponent(m[1]) } : {};
}

export async function json<T>(antwort: Response): Promise<T> {
  if (!antwort.ok) {
    let text = `${antwort.status} ${antwort.statusText}`;
    try {
      const f = await antwort.json();
      if (f && typeof f.fehler === "string") text = f.fehler;
    } catch {
      /* kein JSON */
    }
    throw new Error(text);
  }
  return antwort.json() as Promise<T>;
}

export async function ladeTarifversionen(): Promise<{ id: string; quelleSha256: string }[]> {
  return json(await fetch("/api/tarifversionen"));
}

export async function ladeKatalog(version: string): Promise<Katalog> {
  return json(await fetch(`/api/tarifversionen/${encodeURIComponent(version)}/katalog`));
}

export async function ladeRollen(): Promise<{ name: string; rolle: Rolle }[]> {
  return json(await fetch("/api/rollen"));
}

export async function berechne(
  version: string,
  anfrage: Flottenanfrage,
  rolle: string,
  benutzerId: string,
  bestaetigungen: Bestaetigungen,
  stichtag: string | null,
): Promise<Ergebnis> {
  return json(
    await fetch(`/api/tarifversionen/${encodeURIComponent(version)}/berechnungen`, {
      method: "POST",
      headers: { "Content-Type": "application/json", ...xsrfKopf() },
      body: JSON.stringify({ anfrage, rolle, benutzerId, bestaetigungen, stichtag }),
    }),
  );
}

export async function sucheTypklassen(version: string, hsn: string, tsn?: string): Promise<Typklasse[]> {
  const q = new URLSearchParams({ hsn });
  if (tsn) q.set("tsn", tsn);
  return json(await fetch(`/api/tarifversionen/${encodeURIComponent(version)}/typklassen?${q}`));
}

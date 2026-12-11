import { json, xsrfKopf } from "../api";

/** Fehler der Gesamtanwendung mit Einzelmeldungen (z. B. fehlende Pflichtfelder). */
export class AppFehler extends Error {
  constructor(text: string, public meldungen: string[] = [], public status = 0) {
    super(text);
  }
}

async function antwort<T>(r: Response): Promise<T> {
  if (r.status === 204) return undefined as T;
  if (!r.ok) {
    const standard: Record<number, string> = {
      400: "Die Eingabe wurde nicht angenommen. Bitte die Angaben prüfen.",
      403: "Dafür fehlt die Berechtigung.",
      404: "Nicht gefunden – der Datensatz existiert nicht (mehr).",
      409: "Der Datensatz wurde inzwischen geändert. Bitte neu laden.",
      500: "Interner Fehler auf dem Server. Bitte später erneut versuchen.",
    };
    let text = standard[r.status] ?? `Fehler ${r.status} ${r.statusText}`.trim();
    let meldungen: string[] = [];
    try {
      const f = await r.json();
      if (f && typeof f.fehler === "string") text = f.fehler;
      if (f && Array.isArray(f.meldungen)) meldungen = f.meldungen;
    } catch {
      /* kein JSON */
    }
    if (r.status === 401) text = "Nicht (mehr) angemeldet.";
    throw new AppFehler(text, meldungen, r.status);
  }
  return json<T>(r);
}

export async function holen<T>(pfad: string): Promise<T> {
  return antwort<T>(await fetch(pfad, { credentials: "same-origin" }));
}

export async function senden<T>(methode: "POST" | "PUT" | "DELETE", pfad: string, body?: unknown): Promise<T> {
  return antwort<T>(
    await fetch(pfad, {
      method: methode,
      credentials: "same-origin",
      headers: { "Content-Type": "application/json", ...xsrfKopf() },
      body: body === undefined ? undefined : JSON.stringify(body),
    }),
  );
}

export async function anmelden(kennung: string, passwort: string): Promise<void> {
  const r = await fetch("/api/anmeldung", {
    method: "POST",
    credentials: "same-origin",
    headers: { "Content-Type": "application/x-www-form-urlencoded", ...xsrfKopf() },
    body: new URLSearchParams({ kennung, passwort }),
  });
  if (!r.ok) throw new AppFehler(r.status === 401 ? "Kennung oder Passwort falsch." : `${r.status} ${r.statusText}`);
}

export async function abmelden(): Promise<void> {
  await fetch("/api/abmeldung", { method: "POST", credentials: "same-origin", headers: xsrfKopf() });
}

export function fehlerText(e: unknown): string {
  return e instanceof Error ? e.message : String(e);
}

/** Datei hochladen (multipart) mit CSRF-Schutz. */
export async function hochladen<T>(pfad: string, daten: FormData): Promise<T> {
  return antwort<T>(
    await fetch(pfad, { method: "POST", credentials: "same-origin", headers: xsrfKopf(), body: daten }),
  );
}

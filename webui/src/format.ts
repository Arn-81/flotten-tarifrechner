// Zahlen im deutschen Format ein- und ausgeben.

export function zahlLesen(text: string): number | null {
  const t = text.trim().replace(/\s/g, "");
  if (t === "") return null;
  const normal = t.includes(",") ? t.replace(/\./g, "").replace(",", ".") : t;
  const n = Number(normal);
  return Number.isFinite(n) ? n : null;
}

export function zahlZeigen(n: number | null | undefined, stellen?: number): string {
  if (n === null || n === undefined || !Number.isFinite(n)) return "";
  return n.toLocaleString("de-DE", {
    maximumFractionDigits: stellen ?? 6,
    minimumFractionDigits: stellen ?? 0,
    useGrouping: false,
  });
}

export function euro(n: number | null | undefined): string {
  if (n === null || n === undefined) return "";
  return n.toLocaleString("de-DE", { style: "currency", currency: "EUR", maximumFractionDigits: 2 });
}

export function prozentZeigen(n: number | null | undefined): string {
  if (n === null || n === undefined) return "";
  return zahlZeigen(Math.round(n * 1e8) / 1e6);
}

/** Excel-Datum (Seriennummer) oder ISO-Datum in ISO-Datum (yyyy-mm-dd) */
export function isoDatum(v: unknown): string {
  if (typeof v === "string") return v;
  if (typeof v === "number") {
    const d = new Date(Date.UTC(1899, 11, 30) + v * 86400000);
    return d.toISOString().slice(0, 10);
  }
  return "";
}

export function spaltenIndex(buchstabe: string): number {
  return buchstabe.charCodeAt(0) - 64;
}

// Erzeugt die Bildschirmfotos für das Benutzerhandbuch (docs/handbuch/bilder) aus der laufenden Anwendung.
// Voraussetzung: flotte-app läuft mit Demo-Daten (frische Datenbank) auf http://localhost:8080,
// Admin-Passwort über FLOTTE_ADMIN_PASSWORT gesetzt.
// Aufruf: FLOTTE_ADMIN_PASSWORT=… node tools/handbuch/screenshots.mjs [Basis-URL]
import { createRequire } from "node:module";
import { mkdirSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const require = createRequire(import.meta.url);
const { chromium } = require("playwright");
const BASIS = process.argv[2] ?? "http://localhost:8080";
const ZIEL = join(dirname(fileURLToPath(import.meta.url)), "../../docs/handbuch/bilder");
mkdirSync(ZIEL, { recursive: true });

const browser = await chromium.launch({ args: ["--lang=de-DE"], env: { ...process.env, LANG: "de_DE.UTF-8", LANGUAGE: "de_DE" } });

/** Beantwortet die Rückfragen des Rechners (Volumenkontrolle, Plausibilität, Rahmenpolice) mit „weiter“. */
async function rueckfragenBestaetigen(page) {
  for (let i = 0; i < 6; i++) {
    await page.waitForTimeout(1500);
    let geklickt = false;
    for (const name of ["OK, weiter rechnen", "Ja, Angaben sind korrekt", "Abweichung übernehmen"]) {
      const b = page.getByRole("button", { name });
      if (await b.count() && await b.first().isVisible()) { await b.first().click(); geklickt = true; }
    }
    if (!geklickt) return;
  }
}

async function als(kennung, passwort, arbeit) {
  const ctx = await browser.newContext({ viewport: { width: 1440, height: 900 }, deviceScaleFactor: 2, locale: "de-DE", colorScheme: "light", timezoneId: "Europe/Berlin" });
  const page = await ctx.newPage();
  await page.goto(BASIS + "/");
  await page.getByLabel("Kennung").fill(kennung);
  await page.getByLabel("Passwort").fill(passwort);
  await page.getByRole("button", { name: "Anmelden" }).click();
  await page.waitForSelector(".app-kopf");
  await arbeit(page);
  await ctx.close();
}

async function foto(page, name, { pfad, ganz = false, warte } = {}) {
  if (pfad !== undefined) {
    await page.goto(BASIS + "/#/" + pfad);
  }
  if (warte) await page.waitForSelector(warte, { timeout: 15000 });
  await page.waitForLoadState("networkidle");
  await page.waitForTimeout(600);
  await page.screenshot({ path: join(ZIEL, name + ".jpg"), type: "jpeg", quality: 82, fullPage: ganz });
  console.log("  " + name);
}

// Anmeldeseite
{
  const ctx = await browser.newContext({ viewport: { width: 1440, height: 900 }, deviceScaleFactor: 2, locale: "de-DE" });
  const page = await ctx.newPage();
  await page.goto(BASIS + "/");
  await page.waitForSelector("form");
  await foto(page, "00-anmeldung");
  await ctx.close();
}

await als("uw1", "flotte123", async (page) => {
  await foto(page, "01-anfragen-liste", { pfad: "anfragen", warte: "table.liste tbody tr" });
  const anfragen = await (await page.request.get(BASIS + "/api/anfragen")).json();
  // eine offene Anfrage ohne Angebot
  const offen = anfragen.find((a) => a.status.name === "EINGEGANGEN") ?? anfragen[0];
  await foto(page, "03-anfrage-offen", { pfad: `anfragen/${offen.id}`, warte: ".phasen" });
  await page.goto(BASIS + "/#/anfragen");
  await page.waitForSelector("table.liste tbody tr");
  await page.getByRole("button", { name: "Neue Anfrage" }).click();
  await foto(page, "04-neue-anfrage", { warte: "section.karte .eraster" });
  await page.getByRole("button", { name: "Abbrechen" }).click();
  await page.getByRole("button", { name: "Neue Rechnung …" }).click();
  await foto(page, "05-neue-rechnung-dialog", { warte: ".dialog" });
  await foto(page, "06-rechner-kunde", { pfad: `anfragen/${offen.id}/rechnen`, warte: ".rechner-kontext" });
  await page.getByRole("button", { name: /3\. Fahrzeuge/ }).click();
  await foto(page, "07-rechner-fahrzeuge");

  // Proberechnung mit der Beispielflotte, Rückfrage zeigen, dann rechnen
  await page.goto(BASIS + "/#/rechner?neu=1");
  await page.waitForSelector(".rechner-kontext");
  await page.getByRole("button", { name: "Beispiel laden" }).click();
  await page.getByRole("button", { name: "Prüfen & rechnen" }).first().click();
  await page.waitForTimeout(1500);
  if (await page.locator(".dialog").count()) await foto(page, "09-rechner-rueckfrage");
  await rueckfragenBestaetigen(page);
  await foto(page, "08-rechner-ergebnis");

  // Proberechnung als Angebot zur offenen Anfrage speichern
  await page.getByRole("button", { name: "Als Angebot speichern …" }).click();
  await page.getByRole("button", { name: /Zu einer bestehenden Anfrage/ }).click();
  await page.getByPlaceholder(/Rahmenpolice, Flotte oder Vermittler/).fill(offen.rahmenpolice);
  await page.locator(".treffer li button").first().click();
  await page.waitForSelector(".rechner-kontext");
  await page.getByRole("button", { name: "Prüfen & rechnen" }).first().click();
  await rueckfragenBestaetigen(page);
  await page.waitForSelector(".angebotszeile .gruen", { timeout: 15000 }).catch(() => {});
  await foto(page, "10-rechner-angebot-gespeichert");
  await foto(page, "02-anfrage-detail", { pfad: `anfragen/${offen.id}`, warte: ".phasen", ganz: true });
  const versand = page.getByRole("button", { name: "Angebot per Mail versenden …" }).first();
  if (await versand.count()) {
    await versand.click();
    await foto(page, "11-angebotsmail-vorschau", { warte: ".dialog" });
    await page.getByRole("button", { name: "Abbrechen" }).click();
  }

  // Sanierung
  await foto(page, "20-sanierung-uebersicht", { pfad: "sanierung", warte: ".ablauf", ganz: true });
  await foto(page, "21-sanierung-import", { pfad: "sanierung/import", warte: "h2" });
  await foto(page, "22-sanierung-mails", { pfad: "sanierung/mails/AKTIONSMAIL", warte: "h2" });
  await foto(page, "23-sanierung-liste", { pfad: "sanierung/liste", warte: "table.liste tbody tr" });
  const liste = await (await page.request.get(BASIS + "/api/sanierung/massnahmen?filter=")).json();
  if (liste.length) await foto(page, "24-sanierung-massnahme", { pfad: `sanierung/m/${liste[0].id}`, warte: "h2", ganz: true });
  await foto(page, "25-sanierung-fristen", { pfad: "sanierung/fristen", warte: "h2" });
  await foto(page, "26-sanierung-host", { pfad: "sanierung/host", warte: "h2" });
  await foto(page, "27-sanierung-einstellungen", { pfad: "sanierung/einstellungen", warte: "h2" });

  await foto(page, "30-kennzahlen-anfragen", { pfad: "kennzahlen", warte: "h2" });
  await foto(page, "31-kennzahlen-sanierung", { pfad: "kennzahlen/sanierung", warte: "h2" });
  await foto(page, "40-stammdaten-vermittler", { pfad: "stammdaten", warte: "table.liste" });
});

await als("rd1", "flotte123", async (page) => {
  await foto(page, "32-kennzahlen-fuehrung", { pfad: "kennzahlen", warte: "h2" });
});
await als("ag1", "flotte123", async (page) => {
  await foto(page, "33-kennzahlen-agentur", { pfad: "kennzahlen", warte: "h2" });
});
await als("sv1", "flotte123", async (page) => {
  await page.goto(BASIS + "/#/stammdaten");
  await page.waitForSelector("table.liste tbody tr");
  await page.locator("table.liste tbody tr").first().click();
  await foto(page, "41-stammdaten-vermittler-bearbeiten", { warte: "section.karte .eraster" });
  await page.getByRole("button", { name: "Rahmenverträge" }).click();
  await foto(page, "42-stammdaten-rahmenvertraege", { warte: "table.liste tbody tr" });
});
await als("admin", process.env.FLOTTE_ADMIN_PASSWORT ?? "", async (page) => {
  await foto(page, "50-benutzer", { pfad: "benutzer", warte: "table.liste tbody tr" });
  await page.locator("table.liste tbody tr").first().click();
  await foto(page, "51-benutzer-bearbeiten", { warte: "section.karte .eraster", ganz: true });
  await foto(page, "52-betrieb", { pfad: "betrieb", warte: "h2" });
});

await browser.close();

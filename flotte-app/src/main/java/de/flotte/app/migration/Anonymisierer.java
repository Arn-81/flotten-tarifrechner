package de.flotte.app.migration;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import de.flotte.app.stammdaten.Nummern;

/**
 * Deterministische Pseudonymisierung fuer die Testkopie (Analyse Kap. 8.4 / 11.2). Gleicher Originalwert ergibt in
 * allen Tabellen beider Datenbanken denselben Ersatzwert (HMAC-SHA-256 mit geheimem Schluessel), damit Schluessel,
 * Joins und Dubletten erhalten bleiben. Betraege, Prozente, Daten, Status und Kataloge bleiben unveraendert, damit
 * der Summenabgleich gegen die Sollwerte funktioniert. Formate bleiben erhalten: gueltige Rahmenpolicen und
 * Vermittlernummern bekommen wieder eine gueltige Pruefziffer, ungueltige bleiben ungueltig.
 *
 * <p>Regeln haengen am Spaltennamen (ohne Gross-/Kleinschreibung), damit sie fuer beide Backends und das Archiv gleich
 * wirken. Unbekannte Spalten bleiben unveraendert.
 */
final class Anonymisierer {

    enum Art { RAHMENPOLICE, VERMITTLER_NR, ZIFFERN, KENNUNG, NAME, MAIL, LEEREN, FREITEXT, JSON, DATEI, ANREDE }

    private static final Set<String> RAHMENPOLICE = Set.of("rahmenpolicennr", "rahmenpolice", "exportrahmenpolice1",
            "import_rahmenpolicennr");
    private static final Set<String> VERMITTLER_NR = Set.of("vermittlernr", "vermittlernummer", "exportvermittlernr",
            "import_vermittlernr", "mitwirkernummer", "maklersammelnummer", "maklersammelnr", "betreuungbd");
    private static final Set<String> ZIFFERN = Set.of("vnkdnr", "exportkundennr", "bezirksnr");
    private static final Set<String> KENNUNG = Set.of("userid", "sachbearbeiteruserid", "uwzuordnunguserid",
            "benutzeruserid", "statusvon", "massnahmeaenderungbenutzer", "sperreuserid", "geaendertvon",
            "exportbearbeiter", "import_useridzustaendig", "import_useridaenderer", "erledigtvon");
    private static final Set<String> NAME = Set.of("flottenname", "vnname", "name", "vorname", "vermittlername",
            "agenturvermittlername", "maklersammelbezeichnung", "maklersammelnummername", "betreuungbdname",
            "bezirksname", "import_flottenname", "mailansprechpartnersignatur", "unternehmen", "inkassoname",
            "dbvname", "erfassername");
    private static final Set<String> LEEREN = Set.of("telefon", "mobil", "fax", "postanschrift", "büroanschrift",
            "internet");
    private static final Set<String> FREITEXT = Set.of("bemerkungveroeffentlicht", "bemerkungintern", "notiz",
            "interneBemerkung".toLowerCase(Locale.ROOT), "datenlagekommentar", "botrueckmeldung", "rueckmeldunghost",
            "rueckmeldung2", "fehlerbeschreibung", "importfehlermeldung", "exportfehlermeldung", "alterwert",
            "neuerwert", "import_bemerkungoef", "import_bemerkungint", "brancheinfo", "import_brancheinfo",
            "ergebnisbeeinflussungvertriebsbudgetbemerkung", "ergebnisbeeinflussungeinmalzahlungbemerkung",
            "ergebnisbeeinflussungbeitragsabsenkungbemerkung", "sanierungbapbemerkung", "sanierungbapneinbemerkung",
            "ibapklauselbemerkung", "ibapklauselneinbemerkung", "ibapumsetzungbemerkung", "ibapumsetzungneinbemerkung");
    private static final Set<String> JSON = Set.of("exportjson", "rueckmeldungjson", "import_rohdaten");
    private static final Set<String> DATEI = Set.of("exportdateiname", "rueckmeldungdateiname", "dateiname",
            "originaldateiname", "archivdateiname");

    private static final java.util.regex.Pattern MAIL_IM_TEXT =
            java.util.regex.Pattern.compile("[\\w.+-]+@[\\w-]+\\.[\\w.]+");

    private final Mac mac;

    Anonymisierer(String schluessel) {
        if (schluessel == null || schluessel.length() < 12) {
            throw new IllegalArgumentException("Für die Anonymisierung ist ein geheimer Schlüssel mit mindestens "
                    + "12 Zeichen nötig (flotte.migration.schluessel bzw. FLOTTE_MIGRATION_SCHLUESSEL).");
        }
        try {
            mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(schluessel.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static Art art(String spalte) {
        String s = spalte.toLowerCase(Locale.ROOT);
        if (RAHMENPOLICE.contains(s)) return Art.RAHMENPOLICE;
        if (VERMITTLER_NR.contains(s)) return Art.VERMITTLER_NR;
        if (ZIFFERN.contains(s)) return Art.ZIFFERN;
        if (KENNUNG.contains(s) || s.equals("botuserid") || s.endsWith("vonpersonid_kennung")) return Art.KENNUNG;
        if (NAME.contains(s)) return Art.NAME;
        if (LEEREN.contains(s)) return Art.LEEREN;
        if (JSON.contains(s)) return Art.JSON;
        if (DATEI.contains(s)) return Art.DATEI;
        if (s.equals("mailanrede") || s.equals("vermittlerabweichendeanrede")) return Art.ANREDE;
        if (s.contains("mail") && !s.equals("mailname") && !s.equals("mailart") && !s.equals("mailgesendet")
                && !s.contains("datum") && !s.contains("timestamp") && !s.contains("id")) return Art.MAIL;
        if (FREITEXT.contains(s) || (s.contains("bemerkung") && !s.endsWith("id"))) return Art.FREITEXT;
        return null;
    }

    /** Ersetzt den Wert, wenn die Spalte eine Regel hat; Datum, Zahl und Wahrheitswert bleiben unveraendert. */
    Object anwenden(String spalte, Object wert) {
        if (!(wert instanceof String s) || s.isEmpty()) {
            return wert;
        }
        Art a = art(spalte);
        if (a == null && MAIL_IM_TEXT.matcher(s).find()) {
            a = Art.FREITEXT;   // z. B. Parameterwerte mit Mailadressen
        }
        if (a == null) {
            return wert;
        }
        return switch (a) {
            case RAHMENPOLICE -> rahmenpolice(s);
            case VERMITTLER_NR -> vermittlerNr(s);
            case ZIFFERN -> ziffern(s);
            case KENNUNG -> kennung(s);
            case NAME -> name(s);
            case MAIL -> "x" + hex(s.trim().toLowerCase(Locale.ROOT), 10) + "@example.invalid";
            case LEEREN -> null;
            case FREITEXT -> freitext(s);
            case JSON -> "{\"anonymisiert\":true}";
            case DATEI -> "datei_" + hex(s, 12);
            case ANREDE -> "Sehr geehrte Damen und Herren";
        };
    }

    /**
     * Ersatznummern muessen eindeutig bleiben (Rahmenpolice und Vermittlernummer sind Schluessel). Bei einer Kollision
     * im kleinen Nummernraum wird mit Zaehler neu gehasht; das Ergebnis je Original wird gemerkt.
     */
    private final java.util.Map<String, String> vergeben = new java.util.HashMap<>();
    private final java.util.Set<String> belegt = new java.util.HashSet<>();

    synchronized String rahmenpolice(String s) {
        String t = s.trim();
        if (!Nummern.rahmenpoliceGueltig(t)) {
            return ziffern(s);
        }
        return vergeben.computeIfAbsent("RP|" + t, k -> {
            for (int i = 0; ; i++) {
                long mitte = Long.parseUnsignedLong(hex(i == 0 ? t : t + "#" + i, 12), 16) % 10_000_000L;
                String n = Nummern.rahmenpolice(mitte);
                if (belegt.add("RP|" + n)) {
                    return n;
                }
            }
        });
    }

    synchronized String vermittlerNr(String s) {
        String t = s.trim();
        if (!t.matches("\\d{4}-\\d{4}-\\d")) {
            return ziffern(s);
        }
        return vergeben.computeIfAbsent("VM|" + t, k -> {
            for (int i = 0; ; i++) {
                String acht = String.format("%08d",
                        Long.parseUnsignedLong(hex(i == 0 ? t : t + "#" + i, 12), 16) % 100_000_000L);
                String n = acht.substring(0, 4) + "-" + acht.substring(4, 8) + "-" + Nummern.pruefziffer(acht);
                if (belegt.add("VM|" + n)) {
                    return n;
                }
            }
        });
    }

    /** Jede Ziffer deterministisch ersetzen, Muster (Bindestriche, Laenge, Leerzeichen) bleibt. */
    String ziffern(String s) {
        String h = hex(s, 64);
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            b.append(Character.isDigit(c) ? (char) ('0' + Character.digit(h.charAt(i % h.length()), 16) % 10) : c);
        }
        return b.toString();
    }

    String kennung(String s) {
        String t = s.trim().toLowerCase(Locale.ROOT);
        if (t.endsWith("bot") || t.equals("manuell") || t.equals("unbekannt") || t.equals("migration")) {
            return t;   // technische Kennungen bleiben lesbar
        }
        return "u" + hex(t, 5);
    }

    String name(String s) {
        String t = s.trim();
        String marker = t.toLowerCase(Locale.ROOT).contains("test") ? "Test " : "";
        return marker + "Name " + hex(t, 6);
    }

    String freitext(String s) {
        String basis = "Text " + hex(s, 8) + " ";
        StringBuilder b = new StringBuilder();
        while (b.length() < Math.min(s.length(), 200)) {
            b.append(basis);
        }
        return b.substring(0, Math.max(1, Math.min(s.length(), b.length())));
    }

    private synchronized String hex(String s, int laenge) {
        byte[] h = mac.doFinal(s.getBytes(StandardCharsets.UTF_8));
        StringBuilder b = new StringBuilder();
        for (byte x : h) {
            b.append(String.format("%02x", x));
        }
        return b.substring(0, Math.min(laenge, b.length()));
    }
}

package de.flotte.app.stammdaten;

import java.util.regex.Pattern;

/** Formatpruefungen fuer fachliche Schluessel. */
public final class Nummern {

    private static final Pattern RAHMENPOLICE = Pattern.compile("40-\\d{7}-\\d{2}");
    private static final Pattern VERMITTLER = Pattern.compile("\\d{4}-\\d{4}-\\d");

    private Nummern() {
    }

    /** Rahmenpolice: „40-“ + 7 Ziffern + „-“ + 2 Ziffern (ANB-01). */
    public static boolean rahmenpoliceGueltig(String s) {
        return s != null && RAHMENPOLICE.matcher(s.trim()).matches();
    }

    /**
     * Pruefziffer der Rahmenpolice wie im Tarifrechner: die letzten zwei Ziffern sind (40·10^7 + mittlerer Teil)
     * modulo 97 oder eins mehr.
     */
    public static boolean rahmenpolicePruefzifferOk(String s) {
        if (!rahmenpoliceGueltig(s)) {
            return false;
        }
        String t = s.trim();
        long mitte = Long.parseLong(t.substring(3, 10));
        long ende = Long.parseLong(t.substring(11, 13));
        long rest = (40L * 10_000_000L + mitte) % 97;
        return ende == rest || ende == rest + 1;
    }

    /** Rahmenpolice mit passender Pruefziffer zu einem siebenstelligen mittleren Teil. */
    public static String rahmenpolice(long mitte) {
        return String.format("40-%07d-%02d", mitte, (40L * 10_000_000L + mitte) % 97);
    }

    /**
     * Vermittlernummer xxxx-xxxx-x mit Pruefziffer wie im Tarifrechner (TAR-18): Gewichte 8,9,4,5,6,7,8,9 auf die
     * acht Ziffern, Summe modulo 11 modulo 10.
     */
    public static boolean vermittlerNrGueltig(String s) {
        if (s == null || !VERMITTLER.matcher(s.trim()).matches()) {
            return false;
        }
        String z = s.trim().replace("-", "");
        return pruefziffer(z.substring(0, 8)) == z.charAt(8) - '0';
    }

    /** Pruefziffer zu acht Ziffern. */
    public static int pruefziffer(String achtZiffern) {
        int[] gewichte = {8, 9, 4, 5, 6, 7, 8, 9};
        int summe = 0;
        for (int i = 0; i < 8; i++) {
            summe += gewichte[i] * (achtZiffern.charAt(i) - '0');
        }
        return (summe % 11) % 10;
    }
}

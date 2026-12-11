package de.flotte.tarif.kern.api;

/** Faerbung einer Eingabezelle im Original (Rueckmeldung an den Anwender). */
public enum Farbe {
    /** gruen: in Ordnung */
    NORMAL,
    /** gold: fehlt, bitte ergaenzen */
    ERGAENZEN,
    /** rot: Widerspruch / ungueltig */
    WIDERSPRUCH,
    /** hellgelb: ggf. eingeben */
    GGF_EINGEBEN,
    /** grau: keine Eingabe noetig */
    KEINE_EINGABE,
    /** violett: passt nicht in dieselbe Rahmenpolice wie die Zeile darueber */
    RAHMENPOLICE_ABWEICHUNG
}

package de.flotte.tarif.kern.formel;

import java.util.List;

/** AST einer Excel-Formel. */
public sealed interface Knoten {

    record Zahl(double wert) implements Knoten { }

    record Text(String wert) implements Knoten { }

    record Wahrheitswert(boolean wert) implements Knoten { }

    /** Einzelzellbezug. blatt == null bedeutet: Blatt der Formel. Zeilen/Spalten 1-basiert. */
    record Bezug(String blatt, int zeile, int spalte) implements Knoten { }

    /** Bereich (rechteckig). */
    record Bereich(String blatt, int zeile1, int spalte1, int zeile2, int spalte2) implements Knoten { }

    record Unaer(char op, Knoten operand) implements Knoten { }

    record Binaer(String op, Knoten links, Knoten rechts) implements Knoten { }

    record Funktion(String name, List<Knoten> argumente) implements Knoten { }

    record Prozent(Knoten operand) implements Knoten { }
}

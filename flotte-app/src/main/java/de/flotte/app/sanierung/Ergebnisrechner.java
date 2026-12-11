package de.flotte.app.sanierung;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Ergebnisrechnung einer Massnahme, bisher in Ereignissen des Bearbeitungsformulars (W-01). Regeln:
 * <ul>
 * <li>SAN-03 Sanierungs-Mehrbeitrag = Beitragsbasis × Zuschlag / 100 (Basis je Aktionsrunde: JBB oder verdienter
 * Beitrag)</li>
 * <li>SAN-04 iBAP-Mehrbeitrag = JBB × iBAP-Zuschlag / 100</li>
 * <li>SAN-05 neutrale Wirkung (Schadenrueckkauf + Ersparnis KH-SB + Ersparnis Kasko-SB) genau einmal: bei Sanierung
 * dort, sonst bei der iBAP-Umsetzung</li>
 * <li>SAN-06 Kuendigungsgrund: Werte leer, Ergebnis = Stornoergebnis aus der Renta</li>
 * <li>SAN-07 Gesamtergebnis = Sanierungsanteil + iBAP-Anteil, 0 wird leer</li>
 * <li>SAN-13 Alternativen: Mehrbeitrag und Ergebnis nach derselben Formel</li>
 * </ul>
 */
public final class Ergebnisrechner {

    private Ergebnisrechner() {
    }

    /** Rechnet alle abgeleiteten Betraege der Massnahme neu. Bei Kuendigung wird nur das Stornoergebnis gesetzt. */
    public static void rechnen(Massnahme m, Aktionsrunde runde) {
        if (m.kuendigungsgrund()) {
            m.setKuendigung(true);
            BigDecimal storno = m.getRentaErgebnisStorno();
            boolean nurIbap = !m.getAktionstyp().sanierung();
            m.setSanMehrbeitrag(nurIbap ? null : storno);
            m.setSanErgebnis(nurIbap ? null : storno);
            m.setIbapuMehrbeitrag(nurIbap ? storno : null);
            m.setGesamtergebnis(nullWennNull(storno));
            return;
        }
        m.setKuendigung(false);
        BigDecimal basis = basis(m, runde);
        BigDecimal neutral = summe(m.getSanSchadenrueckkauf(), m.getSanErsparnisKhSb(), m.getSanErsparnisKaskoSb());

        boolean san = m.jaGrund(Bereich.SANIERUNG) != null;
        boolean ibap = m.jaGrund(Bereich.IBAP_UMSETZUNG) != null;

        BigDecimal sanMehr = san ? prozent(basis, m.getSanZuschlag()) : null;
        m.setSanMehrbeitrag(sanMehr);
        BigDecimal sanAnteil = san ? nullWennNull(summe(sanMehr, neutral)) : null;
        m.setSanErgebnis(sanAnteil);

        BigDecimal ibapMehr = ibap ? prozent(m.getRentaJbbEinjahr(), m.getIbapuZuschlag()) : null;
        m.setIbapuMehrbeitrag(ibapMehr);
        BigDecimal ibapAnteil = ibap ? summe(ibapMehr, san ? null : neutral) : null;

        m.setGesamtergebnis(nullWennNull(summe(sanAnteil, ibapAnteil)));

        for (Variante v : m.getVarianten()) {
            BigDecimal vb = m.getAktionstyp().sanierung() ? basis : m.getRentaJbbEinjahr();
            BigDecimal mehr = prozent(vb, v.getZuschlag());
            v.setMehrbeitrag(mehr);
            v.setErgebnis(nullWennNull(summe(mehr, v.getSchadenrueckkauf(), v.getErsparnisKhSb(),
                    v.getErsparnisKaskoSb())));
        }
    }

    /** Beitragsbasis fuer den Sanierungszuschlag (SAN-03). */
    public static BigDecimal basis(Massnahme m, Aktionsrunde runde) {
        return runde != null && runde.getBeitragsbasis() == Aktionsrunde.Beitragsbasis.VERDIENTER_BEITRAG
                ? m.getRentaVbEinjahr() : m.getRentaJbbEinjahr();
    }

    /**
     * Zuschlag, der noetig waere, um die urspruengliche Erwartung der Sparte zu erreichen (SAN-08, Hinweis):
     * (Erwartung − neutrale Wirkung) / Basis × 100. Null, wenn nicht bestimmbar.
     */
    public static BigDecimal erforderlicherZuschlag(Massnahme m, Aktionsrunde runde) {
        BigDecimal erwartung = m.getRentaErwartungEuro();
        BigDecimal basis = basis(m, runde);
        if (erwartung == null || basis == null || basis.signum() == 0) {
            return null;
        }
        BigDecimal neutral = summe(m.getSanSchadenrueckkauf(), m.getSanErsparnisKhSb(), m.getSanErsparnisKaskoSb());
        BigDecimal rest = neutral == null ? erwartung : erwartung.subtract(neutral);
        return rest.multiply(BigDecimal.valueOf(100)).divide(basis, 2, RoundingMode.HALF_UP);
    }

    static BigDecimal prozent(BigDecimal basis, BigDecimal satz) {
        if (basis == null || satz == null) {
            return null;
        }
        return basis.multiply(satz).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    static BigDecimal summe(BigDecimal... werte) {
        BigDecimal s = null;
        for (BigDecimal w : werte) {
            if (w != null) {
                s = s == null ? w : s.add(w);
            }
        }
        return s;
    }

    static BigDecimal nullWennNull(BigDecimal b) {
        return b == null || b.signum() == 0 ? null : b.setScale(2, RoundingMode.HALF_UP);
    }
}

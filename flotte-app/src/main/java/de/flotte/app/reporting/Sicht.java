package de.flotte.app.reporting;

import java.util.Objects;

import de.flotte.app.stammdaten.Vermittler;

/**
 * Was ein Benutzer im Dashboard sieht (ersetzt die Ordnerrechte im Intranet):
 * <ul>
 *   <li>{@code ZENTRALE}: alles, mit Filtern nach RD/VD, Vertriebsweg und Zeitraum.</li>
 *   <li>{@code ORGANISATION}: nur Vorgaenge von Vermittlern der eigenen RD/VD, Budget nur der eigenen RD/VD.</li>
 *   <li>{@code AGENTUR}: nur Vorgaenge des eigenen Vermittlers; Betraege und Quoten nur nach Freigabe (Q-A8).</li>
 * </ul>
 *
 * @param vorschau interne Benutzer koennen eine eingeschraenkte Sicht zum Testen waehlen („Ansicht als“)
 */
public record Sicht(Art art, String organisationseinheit, Long vermittlerId, String bezeichnung, boolean vorschau,
                    boolean betraege, boolean quoten, boolean sanierung, boolean detailLinks) {

    public enum Art { ZENTRALE, ORGANISATION, AGENTUR }

    /** Gehoert ein Vorgang dieses Vermittlers zur Sicht? */
    public boolean umfasst(Vermittler v) {
        return switch (art) {
            case ZENTRALE -> true;
            case ORGANISATION -> v != null && organisationseinheit != null
                    && organisationseinheit.equalsIgnoreCase(Objects.requireNonNullElse(v.getOrganisationseinheit(), ""));
            case AGENTUR -> v != null && v.getId() != null && v.getId().equals(vermittlerId);
        };
    }

    public boolean zentrale() {
        return art == Art.ZENTRALE;
    }

    /** Kopie mit eingeschraenktem Sanierungsrecht (Testansicht interner Benutzer). */
    Sicht mitSanierung(boolean erlaubt) {
        return new Sicht(art, organisationseinheit, vermittlerId, bezeichnung, vorschau, betraege, quoten,
                sanierung && erlaubt, detailLinks);
    }
}

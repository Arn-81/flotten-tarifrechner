package de.flotte.app.migration;

import java.nio.file.Path;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Einstellungen der Datenmigration aus den Access-Datenbanken (Variante C, siehe docs/migration.md).
 *
 * @param anbahnung        Access-Backend der Anbahnung (AnbahnungsDB…accdb), Pflicht
 * @param sanierung        Access-Backend BAP-Sanierung (…Database…accdb), Pflicht
 * @param excelOrdner      Ordner mit den Jahres-Excel „Gesamt*.xlsx“ der Anbahnung (optional, nur Archiv)
 * @param berichtOrdner    Ausgabeordner fuer den Abgleich-Bericht
 * @param modus            TEST, GENERALPROBE oder PRODUKTION (nur Kennzeichnung im Protokoll)
 * @param anonymisieren    Personendaten beim Lesen deterministisch ersetzen (Testkopie)
 * @param schluessel       geheimer Schluessel fuer die Anonymisierung (Umgebungsvariable FLOTTE_MIGRATION_SCHLUESSEL)
 * @param neuAufbauen      einen frueheren Lauf in derselben Datenbank zuerst vollstaendig entfernen
 * @param danachStarten    nach dem Lauf die Anwendung weiterlaufen lassen (Standard: beenden)
 * @param automatisch      Lauf beim Start ausfuehren (in Tests aus)
 */
@ConfigurationProperties(prefix = "flotte.migration")
public record MigrationEigenschaften(Path anbahnung, Path sanierung, Path excelOrdner, Path berichtOrdner, String modus,
                                     boolean anonymisieren, String schluessel, boolean neuAufbauen,
                                     boolean danachStarten, Boolean automatisch) {

    public MigrationEigenschaften {
        berichtOrdner = berichtOrdner == null ? Path.of("daten-migration", "berichte") : berichtOrdner;
        modus = modus == null || modus.isBlank() ? "TEST" : modus.trim().toUpperCase();
        automatisch = automatisch == null || automatisch;
    }
}

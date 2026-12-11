package de.flotte.tarif.kern.api;

import java.time.LocalDate;

/**
 * Eingaben des Blatts Gesamt-Flotte. Feldnamen, Zellen, Beschriftungen und Auswahlwerte stehen im
 * {@link FeldKatalog}. Prozentwerte als Dezimalbruch (5 % = 0.05). Werte mit {@code null} behalten die
 * Vorbelegung des Excel-Rechners.
 *
 * <p>Das Kennwortfeld (B22) des Originals gibt es hier nicht: Die erweiterten Funktionen werden ueber die
 * {@link Berechtigung} gesteuert.
 */
public record GesamtFlotte(
        // 1. Allgemeine Angaben
        String flottenname, String rahmenpolice, LocalDate angebotsdatum, String benutzerId, String flottengroesse,
        String branche, String brancheInfo, Double plz, String zahlungsart, String khDeckung,
        String gewinnbeteiligung, Double nachlass, Double zuschlag, Double agenturRabatt,
        Double honorarmaklerNachlass,
        // 2. Schadenvergangenheit
        Double dauerJahre, Double juengstesJahr, Double aufwandKH, Double aufwandKasko, Double aufwandGesamt,
        Double anzahlKH, Double anzahlKasko, Double anzahlGesamt, Double grossschadenAufwandKH,
        Double grossschadenAufwandKasko, Double grossschadenAnzahlKH, Double grossschadenAnzahlKasko,
        String bestandsstrukturKonstant, Double wachstumsrate, Double monateLuecke, Double durchschnittAnzahlFzg,
        String selbstbehalteKonstant, Double durchschnittSbKH, Double durchschnittSbKV, Double durchschnittSbKT,
        // 3. Darstellungen im Angebotsblatt
        String sbDarstellung, Double sbKH1, Double sbKH2, Double sbKombi1KV, Double sbKombi1KT, Double sbKombi2KV,
        Double sbKombi2KT, Double sbKombi3KV, Double sbKombi3KT, Double sbKombi4KV, Double sbKombi4KT,
        Double sbKT1, Double sbKT2, Double sbKT3,
        // 4. Daten der Agentur
        String agenturdatenEingeben, String agenturName, String agenturStrasse, String agenturOrt,
        String agenturTelefon, String agenturEmail,
        // 5. Angaben fuer die Angebotsdatenbank
        LocalDate versicherungsbeginn, String vorversicherer, String vermittlerNr, String vdRd,
        String maklerbetreuer, String servicebereich, String status, String bemerkungOeffentlich,
        String bemerkungIntern, String zustaendigUserId, String weiterleitungKU, LocalDate eingangsdatum,
        String sammelabrechnung) {
}

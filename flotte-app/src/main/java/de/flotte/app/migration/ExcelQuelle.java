package de.flotte.app.migration;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;

/**
 * Jahres-Excel der Anbahnung („Gesamt*.xlsx“, Blatt 1, Daten ab Zeile 16). Sie wurden 2026 bereits in Access
 * importiert und kommen deshalb nur ins Archiv (Variante C), nicht ein zweites Mal in die Anfragen. Inhaltsgleiche
 * Dateien (gleicher SHA-256) werden nur einmal gelesen.
 */
final class ExcelQuelle {

    /** Spaltennamen fuer das Archiv, Reihenfolge wie im Blatt (A bis W). */
    static final List<String> SPALTEN = List.of("Flottenname", "Branche", "BrancheInfo", "RahmenpolicenNr",
            "AnzahlFlottenrisiken", "Status", "NachlassProzent", "ZuschlagProzent", "ClosingNachlassProzent",
            "Angebotspreis", "VersBeginn", "Vorversicherung", "VermittlerName", "VermittlerNr", "RDVD",
            "Servicebereich", "DbvName", "DatumEingangOderAbgabe", "ErfasserName", "WeiterleitungAm", "BemerkungUW",
            "BemerkungSonstige", "Blatt");

    record Datei(Path pfad, String sha256, List<Map<String, Object>> zeilen) {
    }

    static List<Datei> lesen(Path ordner, Anonymisierer anonym) throws IOException {
        List<Datei> l = new ArrayList<>();
        if (ordner == null || !Files.isDirectory(ordner)) {
            return l;
        }
        Set<String> gesehen = new HashSet<>();
        List<Path> dateien;
        try (Stream<Path> s = Files.list(ordner)) {
            dateien = s.filter(p -> p.getFileName().toString().toLowerCase().startsWith("gesamt")
                    && p.getFileName().toString().toLowerCase().endsWith(".xlsx")).sorted().toList();
        }
        for (Path p : dateien) {
            String sha = AccessQuelle.sha256(p);
            if (!gesehen.add(sha)) {
                continue;   // z. B. „Gesamt_2023..xlsx“ = „Gesamt_2023.xlsx“
            }
            l.add(new Datei(p, sha, zeilen(p, anonym)));
        }
        return l;
    }

    private static List<Map<String, Object>> zeilen(Path p, Anonymisierer anonym) throws IOException {
        List<Map<String, Object>> l = new ArrayList<>();
        try (InputStream in = Files.newInputStream(p); Workbook wb = WorkbookFactory.create(in, null)) {
            Sheet s = wb.getSheetAt(0);
            for (int r = 15; r <= s.getLastRowNum(); r++) {
                org.apache.poi.ss.usermodel.Row row = s.getRow(r);
                if (row == null) {
                    continue;
                }
                Map<String, Object> m = new LinkedHashMap<>();
                boolean belegt = false;
                for (int c = 0; c < SPALTEN.size(); c++) {
                    Object v = wert(row.getCell(c));
                    if (c < 6 && v != null) {
                        belegt = true;
                    }
                    if (anonym != null) {
                        v = anonym.anwenden(SPALTEN.get(c), v);
                    }
                    m.put(SPALTEN.get(c), v);
                }
                if (belegt) {
                    m.put("Zeile", r + 1);
                    l.add(m);
                }
            }
        }
        return l;
    }

    private static Object wert(Cell c) {
        if (c == null) {
            return null;
        }
        CellType t = c.getCellType() == CellType.FORMULA ? c.getCachedFormulaResultType() : c.getCellType();
        return switch (t) {
            case STRING -> {
                String s = c.getStringCellValue();
                yield s == null || s.isBlank() ? null : s;
            }
            case NUMERIC -> {
                if (DateUtil.isCellDateFormatted(c)) {
                    LocalDateTime d = c.getLocalDateTimeCellValue();
                    yield d;
                }
                yield c.getNumericCellValue();
            }
            case BOOLEAN -> c.getBooleanCellValue();
            default -> null;
        };
    }
}

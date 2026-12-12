package de.flotte.app.reporting;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * Kleine Hilfe zum Schreiben der Excel-Berichte mit festen Formaten (Zahlenformate wie in modReporting: Datum
 * dd.mm.yyyy, Euro mit zwei Nachkommastellen, Prozent als Prozentzahl).
 */
final class Mappe implements AutoCloseable {

    /** Farben aus modAuswertung (Kopf blau, Baender hellblau) und modReporting (W&W-Violett, Flaechengrau). */
    static final byte[] BLAU = {68, 114, (byte) 196};
    static final byte[] HELLBLAU = {(byte) 217, (byte) 225, (byte) 242};
    static final byte[] VIOLETT = {122, 10, 110};
    static final byte[] GRAU = {(byte) 240, (byte) 240, (byte) 240};

    static final String EURO = "#,##0.00 \"€\";[Red]-#,##0.00 \"€\";-";
    static final String PROZENT = "0.0 \"%\"";
    static final String DATUM = "dd.mm.yyyy";
    static final String ZEIT = "dd.mm.yyyy hh:mm";

    final XSSFWorkbook wb = new XSSFWorkbook();
    private final Map<String, CellStyle> stile = new HashMap<>();

    /** Spalte einer Tabelle: Ueberschrift, Format (null, EURO, PROZENT, DATUM, ZEIT, "0") und Breite. */
    record Spalte(String titel, String format, int breite) {
        static Spalte text(String t, int b) { return new Spalte(t, null, b); }
        static Spalte euro(String t) { return new Spalte(t, EURO, 16); }
        static Spalte zahl(String t) { return new Spalte(t, "0", 11); }
        static Spalte prozent(String t) { return new Spalte(t, PROZENT, 12); }
        static Spalte datum(String t) { return new Spalte(t, DATUM, 13); }
    }

    CellStyle stil(String format, boolean fett, byte[] fuellung, boolean weiss, boolean rahmen, boolean kursiv,
                   short groesse) {
        String k = format + fett + (fuellung == null ? "" : fuellung[0] + "," + fuellung[1]) + weiss + rahmen + kursiv
                + groesse;
        return stile.computeIfAbsent(k, x -> {
            XSSFCellStyle s = wb.createCellStyle();
            if (format != null) {
                s.setDataFormat(wb.createDataFormat().getFormat(format));
            }
            XSSFFont f = wb.createFont();
            f.setFontName("Calibri");
            f.setBold(fett);
            f.setItalic(kursiv);
            if (groesse > 0) {
                f.setFontHeightInPoints(groesse);
            }
            if (weiss) {
                f.setColor(new XSSFColor(new byte[]{(byte) 255, (byte) 255, (byte) 255}));
            }
            s.setFont(f);
            if (fuellung != null) {
                s.setFillForegroundColor(new XSSFColor(fuellung));
                s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            }
            if (rahmen) {
                s.setBorderBottom(BorderStyle.THIN);
                s.setBorderTop(BorderStyle.THIN);
                s.setBorderLeft(BorderStyle.THIN);
                s.setBorderRight(BorderStyle.THIN);
            }
            s.setVerticalAlignment(VerticalAlignment.TOP);
            return s;
        });
    }

    static void wert(Cell c, Object v) {
        if (v == null) {
            c.setBlank();
        } else if (v instanceof BigDecimal b) {
            c.setCellValue(b.doubleValue());
        } else if (v instanceof Number n) {
            c.setCellValue(n.doubleValue());
        } else if (v instanceof LocalDateTime d) {
            c.setCellValue(d);
        } else if (v instanceof LocalDate d) {
            c.setCellValue(d);
        } else if (v instanceof Boolean b) {
            c.setCellValue(b ? "ja" : "nein");
        } else {
            c.setCellValue(v.toString());
        }
    }

    /**
     * Blatt mit Titelzeilen und einer Tabelle (Kopf in {@code kopffarbe}, Autofilter, fixierte Kopfzeile).
     *
     * @return das Blatt
     */
    Sheet tabelle(String name, String titel, List<String> unterzeilen, List<Spalte> spalten, List<List<Object>> zeilen,
                  byte[] kopffarbe) {
        Sheet sh = wb.createSheet(name);
        int r = 0;
        Row t = sh.createRow(r++);
        Cell tc = t.createCell(0);
        tc.setCellValue(titel);
        tc.setCellStyle(stil(null, true, null, false, false, false, (short) 13));
        for (String u : unterzeilen) {
            Cell c = sh.createRow(r++).createCell(0);
            c.setCellValue(u);
            c.setCellStyle(stil(null, false, null, false, false, true, (short) 0));
        }
        r++;
        int kopf = r;
        Row k = sh.createRow(r++);
        for (int i = 0; i < spalten.size(); i++) {
            Cell c = k.createCell(i);
            c.setCellValue(spalten.get(i).titel());
            CellStyle st = stil(null, true, kopffarbe, true, true, false, (short) 0);
            st.setWrapText(true);
            c.setCellStyle(st);
            sh.setColumnWidth(i, spalten.get(i).breite() * 256);
        }
        int n = 0;
        for (List<Object> z : zeilen) {
            Row row = sh.createRow(r++);
            byte[] band = n++ % 2 == 1 ? GRAU : null;
            for (int i = 0; i < spalten.size(); i++) {
                Cell c = row.createCell(i);
                wert(c, i < z.size() ? z.get(i) : null);
                c.setCellStyle(stil(spalten.get(i).format(), false, band, false, true, false, (short) 0));
            }
        }
        if (!spalten.isEmpty()) {
            sh.setAutoFilter(new CellRangeAddress(kopf, Math.max(kopf, r - 1), 0, spalten.size() - 1));
            sh.createFreezePane(0, kopf + 1);
        }
        return sh;
    }

    void zusammenfassen(Sheet sh, int zeile, int von, int bis) {
        if (bis > von) {
            sh.addMergedRegion(new CellRangeAddress(zeile, zeile, von, bis));
        }
    }


    byte[] bytes() {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void close() {
        try {
            wb.close();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}

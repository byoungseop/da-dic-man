package dadic.common.web;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;

import dadic.common.AppConfig;
import dadic.common.web.ExcelFormRules.Level;

public final class Xlsx {

    public record Table(String sheetName, List<String> headers, List<List<String>> rows) {
    }

    private static final MediaType TYPE =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyMMddHHmmss");

    private Xlsx() {
    }

    public static ResponseEntity<byte[]> download(Table table) {
        if (table.rows().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "조회 결과가 없어 다운로드할 수 없습니다.");
        }
        return attachment("DA-DIC-MAN-" + table.sheetName() + "-"
                + LocalDateTime.now(AppConfig.ZONE).format(STAMP) + ".xlsx", table, false);
    }

    /** 업로드 양식 모양에 검증결과 열을 붙인 오류 행 파일. 범례 시트를 함께 넣는다 */
    public static ResponseEntity<byte[]> errors(Table table) {
        if (table.rows().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "조회 결과가 없어 다운로드할 수 없습니다.");
        }
        return attachment("DA-DIC-MAN-" + table.sheetName() + "_ERROR_ROWS-"
                + LocalDateTime.now(AppConfig.ZONE).format(STAMP) + ".xlsx", table, true);
    }

    public static ResponseEntity<byte[]> form(Table table) {
        return attachment("DA-DIC-MAN-" + table.sheetName() + "_UPLOAD_FORM.xlsx", table, true);
    }

    private static ResponseEntity<byte[]> attachment(String fileName, Table table, boolean withLegend) {
        return ResponseEntity.ok()
                .contentType(TYPE)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(fileName).build().toString())
                .body(bytes(table, withLegend));
    }

    private static byte[] bytes(Table table, boolean withLegend) {
        // 100행만 메모리에 두고 나머지는 임시 파일에 쓴다
        try (SXSSFWorkbook book = new SXSSFWorkbook(100); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = book.createSheet(table.sheetName());
            CellStyle text = book.createCellStyle();
            text.setDataFormat(book.createDataFormat().getFormat("@"));
            Font bold = book.createFont();
            bold.setBold(true);
            Map<Level, CellStyle> heads = new EnumMap<>(Level.class);
            for (Level level : Level.values()) {
                heads.put(level, head(book, text, bold, level));
            }
            Row headRow = sheet.createRow(0);
            for (int column = 0; column < table.headers().size(); column++) {
                String header = table.headers().get(column);
                Cell cell = headRow.createCell(column);
                cell.setCellStyle(heads.get(ExcelFormRules.levelOf(table.sheetName(), header)));
                cell.setCellValue(header);
            }
            int index = 1;
            for (List<String> values : table.rows()) {
                write(sheet.createRow(index++), values, text);
            }
            for (int column = 0; column < table.headers().size(); column++) {
                sheet.setColumnWidth(column, 20 * 256);
                sheet.setDefaultColumnStyle(column, text);
            }
            sheet.createFreezePane(0, 1);
            sheet.setAutoFilter(new CellRangeAddress(0, index - 1, 0, table.headers().size() - 1));
            if (withLegend) {
                legend(book, table, heads, text);
            }
            book.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static CellStyle head(SXSSFWorkbook book, CellStyle text, Font bold, Level level) {
        CellStyle style = book.createCellStyle();
        style.cloneStyleFrom(text);
        style.setFont(bold);
        if (level.rgb != null) {
            ((XSSFCellStyle) style).setFillForegroundColor(new XSSFColor(HexFormat.of().parseHex(level.rgb), null));
            style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        }
        return style;
    }

    private static void legend(SXSSFWorkbook book, Table table, Map<Level, CellStyle> heads, CellStyle text) {
        Sheet sheet = book.createSheet("범례");
        Set<Level> used = EnumSet.noneOf(Level.class);
        for (String header : table.headers()) {
            used.add(ExcelFormRules.levelOf(table.sheetName(), header));
        }
        int index = 0;
        write(sheet.createRow(index++), List.of("색", "뜻"), heads.get(Level.NONE));
        for (Level level : Level.values()) {
            if (used.contains(level)) {
                Row row = sheet.createRow(index++);
                write(row, List.of(level.label, level.meaning), text);
                row.getCell(0).setCellStyle(heads.get(level));
            }
        }
        CellStyle wrapped = book.createCellStyle();
        wrapped.cloneStyleFrom(text);
        wrapped.setWrapText(true);
        wrapped.setVerticalAlignment(VerticalAlignment.TOP);
        CellStyle warning = book.createCellStyle();
        warning.cloneStyleFrom(wrapped);
        Font red = book.createFont();
        red.setBold(true);
        red.setColor(Font.COLOR_RED);
        warning.setFont(red);
        for (ExcelFormRules.Section section : ExcelFormRules.sections(table.sheetName())) {
            index++;
            write(sheet.createRow(index++), List.of(section.title(), ""), heads.get(Level.NONE));
            for (List<String> line : section.rows()) {
                boolean alert = line.get(1).startsWith("!");
                write(sheet.createRow(index++), alert ? List.of(line.get(0), line.get(1).substring(1)) : line,
                        alert ? warning : wrapped);
            }
        }
        sheet.setColumnWidth(0, 24 * 256);
        sheet.setColumnWidth(1, 100 * 256);
    }

    // 문자 셀로만 넣어 "="로 시작하는 값이 수식으로 실행되지 않게 한다
    private static void write(Row row, List<String> values, CellStyle style) {
        for (int column = 0; column < values.size(); column++) {
            Cell cell = row.createCell(column);
            cell.setCellStyle(style);
            String value = values.get(column);
            cell.setCellValue(value == null ? "" : value);
        }
    }
}

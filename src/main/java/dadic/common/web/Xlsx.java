package dadic.common.web;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import dadic.common.AppConfig;

public final class Xlsx {

    public record Table(String sheetName, List<String> headers, List<List<String>> rows) {
    }

    private static final MediaType TYPE =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyMMddHHmmss");

    private Xlsx() {
    }

    public static ResponseEntity<byte[]> download(Table table) {
        return attachment("DA-DIC-MAN-" + table.sheetName() + "-"
                + LocalDateTime.now(AppConfig.ZONE).format(STAMP) + ".xlsx", table);
    }

    public static ResponseEntity<byte[]> form(Table table) {
        return attachment("DA-DIC-MAN-" + table.sheetName() + ".xlsx", table);
    }

    private static ResponseEntity<byte[]> attachment(String fileName, Table table) {
        return ResponseEntity.ok()
                .contentType(TYPE)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(fileName).build().toString())
                .body(bytes(table));
    }

    private static byte[] bytes(Table table) {
        // 100행만 메모리에 두고 나머지는 임시 파일에 쓴다
        try (SXSSFWorkbook book = new SXSSFWorkbook(100); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = book.createSheet(table.sheetName());
            CellStyle text = book.createCellStyle();
            text.setDataFormat(book.createDataFormat().getFormat("@"));
            Font bold = book.createFont();
            bold.setBold(true);
            CellStyle head = book.createCellStyle();
            head.cloneStyleFrom(text);
            head.setFont(bold);
            write(sheet.createRow(0), table.headers(), head);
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
            book.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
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

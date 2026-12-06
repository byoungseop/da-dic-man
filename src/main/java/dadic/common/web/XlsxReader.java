package dadic.common.web;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

public final class XlsxReader {

    public record Line(int rowNo, Map<String, String> values, boolean formula) {
    }

    public record Content(List<String> headers, List<Line> lines, boolean tooMany) {
    }

    private XlsxReader() {
    }

    /** 첫 번째 시트의 1행을 제목으로, 그 아래를 데이터로 읽는다. 모든 열이 빈 행은 건너뛰고 maxLines를 넘으면 읽기를 멈춘다 */
    public static Content read(InputStream in, int maxLines) throws IOException {
        try (XSSFWorkbook book = new XSSFWorkbook(in)) {
            Sheet sheet = book.getSheetAt(0);
            DataFormatter formatter = new DataFormatter();
            Row head = sheet.getRow(0);
            List<String> headers = new ArrayList<>();
            if (head != null) {
                for (int column = 0; column < head.getLastCellNum(); column++) {
                    headers.add(text(formatter, head.getCell(column)));
                }
            }
            while (!headers.isEmpty() && headers.get(headers.size() - 1).isEmpty()) {
                headers.remove(headers.size() - 1);
            }
            List<Line> lines = new ArrayList<>();
            for (int index = 1; index <= sheet.getLastRowNum(); index++) {
                Row row = sheet.getRow(index);
                if (row == null) {
                    continue;
                }
                Map<String, String> values = new LinkedHashMap<>();
                boolean formula = false;
                boolean blank = true;
                for (int column = 0; column < headers.size(); column++) {
                    Cell cell = row.getCell(column);
                    String value = text(formatter, cell);
                    formula |= cell != null && cell.getCellType() == CellType.FORMULA;
                    blank &= value.isEmpty() && !formula;
                    values.putIfAbsent(headers.get(column), value);
                }
                if (blank) {
                    continue;
                }
                if (lines.size() >= maxLines) {
                    return new Content(headers, lines, true);
                }
                lines.add(new Line(index + 1, values, formula));
            }
            return new Content(headers, lines, false);
        }
    }

    private static String text(DataFormatter formatter, Cell cell) {
        if (cell == null || cell.getCellType() == CellType.FORMULA) {
            return "";
        }
        return formatter.formatCellValue(cell).strip();
    }
}

package dadic.schema.ddl;

import java.util.ArrayList;
import java.util.List;

import dadic.schema.row.ColumnDefRow;
import dadic.schema.row.TableRow;

public class PostgreSqlDialect extends DdlDialect {

    @Override
    protected String type(ColumnDefRow column) {
        String code = column.dataTypeCd == null ? "" : column.dataTypeCd;
        return switch (code) {
            case "NUMERIC" -> numeric(column.dataLenth, column.dataScale);
            case "CHAR", "VARCHAR" -> column.dataLenth == null ? code : code + "(" + column.dataLenth + ")";
            case "TIMESTAMP" -> "TIMESTAMP(6)";
            case "BLOB" -> "BYTEA";
            case "CLOB" -> "TEXT";
            default -> code;
        };
    }

    private static String numeric(Integer length, Integer scale) {
        if (length == null) {
            return "NUMERIC";
        }
        if (scale != null && scale > 0) {
            return "NUMERIC(" + length + "," + scale + ")";
        }
        if (length <= 4) {
            return "SMALLINT";
        }
        if (length <= 9) {
            return "INTEGER";
        }
        return length <= 18 ? "BIGINT" : "NUMERIC(" + length + ")";
    }

    @Override
    protected List<String> comments(TableRow table, List<ColumnDefRow> columns) {
        List<String> lines = new ArrayList<>();
        lines.add("COMMENT ON TABLE " + name(table.tblEngNm) + " IS " + text(table.tblNm, table.tblDefinCnts) + ";");
        for (ColumnDefRow column : columns) {
            lines.add("COMMENT ON COLUMN " + name(table.tblEngNm) + "." + name(column.columnEngNm) + " IS "
                    + text(column.columnNm, column.columnDesc) + ";");
        }
        return lines;
    }

    private static String text(String name, String description) {
        return literal(description == null || description.isBlank() ? name : name + " - " + description);
    }
}

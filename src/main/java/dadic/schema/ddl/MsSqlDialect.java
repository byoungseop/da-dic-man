package dadic.schema.ddl;

import java.util.ArrayList;
import java.util.List;

import dadic.schema.row.ColumnDefRow;
import dadic.schema.row.TableRow;

public class MsSqlDialect extends DdlDialect {

    private static final int NCHAR_MAX = 4000;

    @Override
    protected String type(ColumnDefRow column) {
        String code = column.dataTypeCd == null ? "" : column.dataTypeCd;
        return switch (code) {
            case "CHAR" -> characters("NCHAR", column.dataLenth);
            case "VARCHAR" -> characters("NVARCHAR", column.dataLenth);
            case "NUMERIC" -> numeric(column.dataLenth, column.dataScale, "INT", "DECIMAL");
            case "TEXT", "CLOB" -> "NVARCHAR(MAX)";
            case "TIMESTAMP" -> "DATETIME2(6)";
            case "BLOB" -> "VARBINARY(MAX)";
            case "BOOLEAN" -> "BIT";
            default -> code;
        };
    }

    private static String characters(String type, Integer length) {
        if (length == null) {
            return type;
        }
        return length > NCHAR_MAX ? "NVARCHAR(MAX)" : type + "(" + length + ")";
    }

    // 스키마를 붙이지 않고 만든 테이블은 기본 스키마 dbo에 있다고 본다
    @Override
    protected List<String> comments(TableRow table, List<ColumnDefRow> columns) {
        String target = "N'SCHEMA', N'dbo', N'TABLE', " + literal(table.tblEngNm);
        List<String> lines = new ArrayList<>();
        lines.add(property(description(table.tblNm, table.tblDefinCnts), target));
        for (ColumnDefRow column : columns) {
            lines.add(property(description(column.columnNm, column.columnDesc),
                    target + ", N'COLUMN', " + literal(column.columnEngNm)));
        }
        return lines;
    }

    private String property(String text, String target) {
        return "EXEC sp_addextendedproperty N'MS_Description', " + literal(text) + ", " + target + ";";
    }

    @Override
    protected String quoted(String name) {
        return "[" + name.replace("]", "]]") + "]";
    }

    // sqlcmd·SSMS는 문자열 안이라도 GO만 있는 줄에서 배치를 나눈다
    @Override
    protected String literal(String value) {
        return "N" + super.literal(oneLine(value));
    }
}

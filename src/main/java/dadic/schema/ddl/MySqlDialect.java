package dadic.schema.ddl;

import java.util.List;

import dadic.schema.row.ColumnDefRow;
import dadic.schema.row.TableRow;

/** MariaDB도 같은 문법을 쓴다 */
public class MySqlDialect extends DdlDialect {

    @Override
    protected String type(ColumnDefRow column) {
        String code = column.dataTypeCd == null ? "" : column.dataTypeCd;
        return switch (code) {
            case "NUMERIC" -> numeric(column.dataLenth, column.dataScale, "INT", "DECIMAL");
            case "CHAR", "VARCHAR" -> column.dataLenth == null ? code : code + "(" + column.dataLenth + ")";
            case "TEXT", "CLOB" -> "LONGTEXT";
            case "TIMESTAMP" -> "DATETIME(6)";
            case "BLOB" -> "LONGBLOB";
            case "BOOLEAN" -> "TINYINT(1)";
            default -> code;
        };
    }

    @Override
    protected String columnSuffix(ColumnDefRow column) {
        return " COMMENT " + literal(description(column.columnNm, column.columnDesc));
    }

    @Override
    protected String tableSuffix(TableRow table) {
        return " COMMENT=" + literal(description(table.tblNm, table.tblDefinCnts));
    }

    @Override
    protected List<String> comments(TableRow table, List<ColumnDefRow> columns) {
        return List.of();
    }

    // 역슬래시가 닫는 따옴표를 무력화하므로 기본값에는 허용하지 않는다
    @Override
    protected boolean allowedDefault(String value) {
        return super.allowedDefault(value) && !value.contains("\\");
    }

    @Override
    protected String quoted(String name) {
        return "`" + name.replace("`", "``") + "`";
    }

    @Override
    protected String literal(String value) {
        return super.literal(value.replace("\\", "\\\\"));
    }
}

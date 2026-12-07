package dadic.schema.ddl;

import dadic.schema.row.ColumnDefRow;

public class PostgreSqlDialect extends DdlDialect {

    @Override
    protected String type(ColumnDefRow column) {
        String code = column.dataTypeCd == null ? "" : column.dataTypeCd;
        return switch (code) {
            case "NUMERIC" -> numeric(column.dataLenth, column.dataScale, "INTEGER", "NUMERIC");
            case "CHAR", "VARCHAR" -> column.dataLenth == null ? code : code + "(" + column.dataLenth + ")";
            case "TIMESTAMP" -> "TIMESTAMP(6)";
            case "BLOB" -> "BYTEA";
            case "CLOB" -> "TEXT";
            default -> code;
        };
    }
}

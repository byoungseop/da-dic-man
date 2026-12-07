package dadic.schema.ddl;

import dadic.schema.row.ColumnDefRow;

public class OracleDialect extends DdlDialect {

    @Override
    protected String type(ColumnDefRow column) {
        String code = column.dataTypeCd == null ? "" : column.dataTypeCd;
        Integer length = column.dataLenth;
        return switch (code) {
            case "CHAR" -> length == null ? "CHAR" : "CHAR(" + length + " CHAR)";
            case "VARCHAR" -> length == null ? "VARCHAR2" : "VARCHAR2(" + length + " CHAR)";
            case "NUMERIC" -> number(length, column.dataScale);
            case "TEXT" -> "CLOB";
            case "TIME" -> "DATE";
            case "TIMESTAMP" -> "TIMESTAMP(6)";
            case "BOOLEAN" -> "CHAR(1)";
            default -> code;
        };
    }

    // Oracle의 SMALLINT·INTEGER는 NUMBER(38)의 별칭이라 자릿수 제한이 사라진다
    private static String number(Integer length, Integer scale) {
        if (length == null) {
            return "NUMBER";
        }
        return "NUMBER(" + length + (scale != null && scale > 0 ? "," + scale : "") + ")";
    }

    // SQL*Plus는 문자열 안의 빈 줄에서 문장을 끝내고 다음 줄을 명령으로 읽는다
    @Override
    protected String literal(String value) {
        return super.literal(oneLine(value));
    }

    @Override
    public String preamble(String body) {
        return body.contains("&") ? "SET DEFINE OFF\n" : "";
    }
}

package dadic.schema.ddl;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import dadic.schema.row.ColumnDefRow;
import dadic.schema.row.KeyColumnRow;
import dadic.schema.row.KeyRow;
import dadic.schema.row.TableRow;

public abstract class DdlDialect {

    private static final Pattern PLAIN_NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");
    // psql은 따옴표 밖의 역슬래시 명령을 실행하므로 숫자, 따옴표 문자열, 함수 이름 모양만 기본값으로 내보낸다
    private static final Pattern SAFE_DEFAULT = Pattern
            .compile("[+-]?\\d+(\\.\\d+)?|'([^'\\r\\n]|'')*+'|[A-Za-z_][A-Za-z0-9_]*(\\(\\d*\\))?");

    protected abstract String type(ColumnDefRow column);

    protected abstract List<String> comments(TableRow table, List<ColumnDefRow> columns);

    public String createTable(TableRow table, List<ColumnDefRow> columns) {
        List<String> lines = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        for (ColumnDefRow column : columns) {
            StringBuilder line = new StringBuilder("    ").append(name(column.columnEngNm)).append(' ')
                    .append(type(column));
            String value = column.baseValCnts == null ? "" : column.baseValCnts.strip();
            if (SAFE_DEFAULT.matcher(value).matches()) {
                line.append(" DEFAULT ").append(value);
            } else if (!value.isEmpty()) {
                skipped.add(comment("기본값 확인 필요 " + column.columnEngNm + ": " + value));
            }
            if ("Y".equals(column.nnYn) || "Y".equals(column.pkYn)) {
                line.append(" NOT NULL");
            }
            lines.add(line.toString());
        }
        List<String> keys = columns.stream().filter(column -> "Y".equals(column.pkYn))
                .map(column -> column.columnEngNm).toList();
        if (!keys.isEmpty()) {
            String base = table.tblEngNm.regionMatches(true, 0, "TB_", 0, 3) ? table.tblEngNm.substring(3)
                    : table.tblEngNm;
            lines.add("    CONSTRAINT " + name("PK_" + base) + " PRIMARY KEY (" + names(keys) + ")");
        }
        StringBuilder sql = new StringBuilder(comment(table.tblNm)).append('\n');
        skipped.forEach(line -> sql.append(line).append('\n'));
        sql.append("CREATE TABLE ").append(name(table.tblEngNm)).append(" (\n")
                .append(String.join(",\n", lines)).append("\n);\n");
        comments(table, columns).forEach(line -> sql.append(line).append('\n'));
        return sql.toString();
    }

    public String createIndex(String table, KeyRow index, List<KeyColumnRow> columns, Map<Long, String> columnNames) {
        String list = columns.stream()
                .map(column -> name(columnNames.get(column.columnNo))
                        + ("DESC".equals(column.sortDrctCd) ? " DESC" : ""))
                .collect(Collectors.joining(", "));
        String memo = index.optMemoCnts == null || index.optMemoCnts.isBlank() ? "" : comment(index.optMemoCnts) + "\n";
        return memo + "CREATE " + ("Y".equals(index.uniqYn) ? "UNIQUE " : "") + "INDEX " + name(index.keyEngNm)
                + " ON " + name(table) + " (" + list + ");\n";
    }

    public String addForeignKey(String table, KeyRow key, List<String> columns, String refTable,
            List<String> refColumns) {
        String rule = "CASCADE".equals(key.delRuleCd) ? " ON DELETE CASCADE"
                : "SET_NULL".equals(key.delRuleCd) ? " ON DELETE SET NULL" : "";
        return "ALTER TABLE " + name(table) + " ADD CONSTRAINT " + name(key.keyEngNm) + " FOREIGN KEY ("
                + names(columns) + ") REFERENCES " + name(refTable) + " (" + names(refColumns) + ")" + rule + ";\n";
    }

    /** 줄마다 주석 표시를 붙여 입력값이 주석 밖으로 나가지 못하게 한다 */
    public static String comment(String text) {
        return Objects.toString(text, "").lines().map(line -> "-- " + line).collect(Collectors.joining("\n"));
    }

    protected String name(String value) {
        String name = Objects.toString(value, "");
        return PLAIN_NAME.matcher(name).matches() ? name : "\"" + name.replace("\"", "\"\"") + "\"";
    }

    protected static String literal(String value) {
        return "'" + value.replace("'", "''") + "'";
    }

    private String names(List<String> values) {
        return values.stream().map(this::name).collect(Collectors.joining(", "));
    }
}

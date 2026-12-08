package dadic.schema.service;

import static dadic.dictionary.service.StandardRules.likeKey;
import static dadic.schema.service.SchemaRules.notFound;
import static dadic.schema.service.SchemaRules.privileged;
import static dadic.schema.service.SchemaRules.requireWriter;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import dadic.common.mapper.CodeMapper;
import dadic.common.security.Access;
import dadic.common.security.ViewContext;
import dadic.schema.ddl.DdlDialect;
import dadic.schema.ddl.MsSqlDialect;
import dadic.schema.ddl.MySqlDialect;
import dadic.schema.ddl.OracleDialect;
import dadic.schema.ddl.PostgreSqlDialect;
import dadic.schema.mapper.TableKeyMapper;
import dadic.schema.mapper.TableMapper;
import dadic.schema.row.ColumnDefRow;
import dadic.schema.row.KeyColumnRow;
import dadic.schema.row.KeyRow;
import dadic.schema.row.TableRow;
import dadic.user.mapper.CompanyMapper;
import dadic.user.mapper.SystemMapper;
import dadic.user.row.SystemRow;

@Service
public class DdlService {

    public record Condition(Long sysNo, String name, String status, boolean nonStandard) {
    }

    public record Parts(boolean tables, boolean indexes, boolean foreignKeys) {
    }

    public record Summary(String companyNm, String systemNm, String dbmsNm, boolean supported, int tableCount,
            int columnCount, int indexCount, int foreignKeyCount) {
    }

    public record DdlFile(String fileName, byte[] content, int count) {
    }

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final TableMapper tableMapper;
    private final TableKeyMapper keyMapper;
    private final SystemMapper systemMapper;
    private final CompanyMapper companyMapper;
    private final CodeMapper codeMapper;
    private final Clock clock;

    public DdlService(TableMapper tableMapper, TableKeyMapper keyMapper, SystemMapper systemMapper,
            CompanyMapper companyMapper, CodeMapper codeMapper, Clock clock) {
        this.tableMapper = tableMapper;
        this.keyMapper = keyMapper;
        this.systemMapper = systemMapper;
        this.companyMapper = companyMapper;
        this.codeMapper = codeMapper;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Summary summary(ViewContext context, String coId, Condition condition) {
        requireWriter(context, coId);
        Access.requireApprover(context);
        SystemRow system = system(coId, condition.sysNo());
        List<TableRow> tables = targets(context, coId, condition);
        int columns = 0;
        int indexes = 0;
        int foreignKeys = 0;
        for (TableRow table : tables) {
            columns += tableMapper.findColumns(table.tblNo).size();
            indexes += keyMapper.findIndexes(table.tblNo).size();
            foreignKeys += keyMapper.findForeignKeys(table.tblNo).size();
        }
        return new Summary(companyMapper.findById(coId).coNm, system.sysNm, dbmsName(system.dbmsCd),
                dialect(system.dbmsCd) != null, tables.size(), columns, indexes, foreignKeys);
    }

    @Transactional(readOnly = true)
    public DdlFile generate(ViewContext context, String coId, Condition condition, Parts parts) {
        requireWriter(context, coId);
        Access.requireApprover(context);
        if (!parts.tables() && !parts.indexes() && !parts.foreignKeys()) {
            throw badRequest("생성 대상을 하나 이상 선택하세요.");
        }
        SystemRow system = system(coId, condition.sysNo());
        DdlDialect dialect = dialect(system.dbmsCd);
        if (dialect == null) {
            throw badRequest(dbmsName(system.dbmsCd) + "의 DDL 생성은 아직 지원하지 않습니다.");
        }
        List<TableRow> tables = targets(context, coId, condition);
        List<String> tableSql = new ArrayList<>();
        List<String> indexSql = new ArrayList<>();
        List<String> keySql = new ArrayList<>();
        Map<Long, String> tableNames = new HashMap<>();
        Map<Long, Map<Long, String>> columnNames = new HashMap<>();
        int columnCount = 0;
        for (TableRow table : tables) {
            List<ColumnDefRow> columns = tableMapper.findColumns(table.tblNo);
            tableNames.put(table.tblNo, table.tblEngNm);
            columnNames.put(table.tblNo, names(columns));
            if (parts.tables()) {
                tableSql.add(dialect.createTable(table, columns));
                columnCount += columns.size();
            }
        }
        for (TableRow table : tables) {
            if (parts.indexes()) {
                Map<Long, List<KeyColumnRow>> columns = grouped(keyMapper.findIndexColumns(table.tblNo));
                for (KeyRow index : keyMapper.findIndexes(table.tblNo)) {
                    indexSql.add(dialect.createIndex(table.tblEngNm, index, columns.getOrDefault(index.keyNo, List.of()),
                            columnNames.get(table.tblNo)));
                }
            }
            if (parts.foreignKeys()) {
                Map<Long, List<KeyColumnRow>> columns = grouped(keyMapper.findForeignKeyColumns(table.tblNo));
                for (KeyRow key : keyMapper.findForeignKeys(table.tblNo)) {
                    if (!tableNames.containsKey(key.refTblNo)) {
                        tableNames.put(key.refTblNo, tableMapper.findTable(key.refTblNo).tblEngNm);
                        columnNames.put(key.refTblNo, names(tableMapper.findColumns(key.refTblNo)));
                    }
                    List<KeyColumnRow> pairs = columns.getOrDefault(key.keyNo, List.of());
                    keySql.add(dialect.addForeignKey(table.tblEngNm, key,
                            pairs.stream().map(pair -> columnNames.get(table.tblNo).get(pair.columnNo)).toList(),
                            tableNames.get(key.refTblNo),
                            pairs.stream().map(pair -> columnNames.get(key.refTblNo).get(pair.refColumnNo)).toList()));
                }
            }
        }
        int count = tableSql.size() + indexSql.size() + keySql.size();
        if (count == 0) {
            throw badRequest("생성할 대상이 없습니다.");
        }
        List<String> targets = new ArrayList<>();
        if (parts.tables()) {
            targets.add("테이블 " + tableSql.size() + "개(컬럼 " + columnCount + "개)");
        }
        if (parts.indexes()) {
            targets.add("인덱스 " + indexSql.size() + "개");
        }
        if (parts.foreignKeys()) {
            targets.add("FK " + keySql.size() + "개");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        StringBuilder sql = new StringBuilder(DdlDialect.comment("DA-DIC-MAN DDL / " + system.sysNm + " / "
                + dbmsName(system.dbmsCd) + " / " + now.format(MINUTE))).append('\n')
                .append(DdlDialect.comment("생성 대상: " + String.join(", ", targets))).append('\n');
        StringBuilder body = new StringBuilder();
        for (List<String> part : List.of(tableSql, indexSql, keySql)) {
            part.forEach(statement -> body.append('\n').append(statement));
        }
        sql.append(dialect.preamble(body.toString())).append(body);
        return new DdlFile("DA-DIC-MAN-DDL-" + now.format(STAMP) + ".sql",
                sql.toString().getBytes(StandardCharsets.UTF_8), count);
    }

    private List<TableRow> targets(ViewContext context, String coId, Condition condition) {
        String status = condition.status() == null || condition.status().isBlank() ? null : condition.status();
        return tableMapper.findDdlTables(coId, context.userNo, privileged(context, coId), condition.sysNo(),
                likeKey(condition.name()), status, condition.nonStandard());
    }

    private SystemRow system(String coId, Long sysNo) {
        return systemMapper.findByCompany(coId).stream().filter(row -> row.sysNo.equals(sysNo)).findFirst()
                .orElseThrow(() -> notFound("없는 대상 시스템입니다."));
    }

    private String dbmsName(String dbmsCd) {
        return codeMapper.findByGroup("DBMS_CD").stream().filter(code -> code.cdVal.equals(dbmsCd))
                .map(code -> code.cdNm).findFirst().orElse(dbmsCd);
    }

    private static DdlDialect dialect(String dbmsCd) {
        return switch (dbmsCd) {
            case "POSTGRESQL" -> new PostgreSqlDialect();
            case "ORACLE" -> new OracleDialect();
            case "MYSQL", "MARIADB" -> new MySqlDialect();
            case "MSSQL" -> new MsSqlDialect();
            default -> null;
        };
    }

    private static Map<Long, String> names(List<ColumnDefRow> columns) {
        return columns.stream().collect(Collectors.toMap(column -> column.columnNo, column -> column.columnEngNm));
    }

    private static Map<Long, List<KeyColumnRow>> grouped(List<KeyColumnRow> rows) {
        return rows.stream().collect(Collectors.groupingBy(row -> row.keyNo));
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}

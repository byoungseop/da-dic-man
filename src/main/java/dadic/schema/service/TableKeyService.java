package dadic.schema.service;

import static dadic.schema.service.SchemaRules.badRequest;
import static dadic.schema.service.SchemaRules.conflict;
import static dadic.schema.service.SchemaRules.notFound;
import static dadic.schema.service.SchemaRules.requireMember;
import static dadic.schema.service.SchemaRules.requireWriter;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dadic.common.NamePolicy;
import dadic.common.security.ViewContext;
import dadic.dictionary.row.StdDomainRow;
import dadic.schema.mapper.TableKeyMapper;
import dadic.schema.mapper.TableMapper;
import dadic.schema.row.ColumnDefRow;
import dadic.schema.row.KeyColumnRow;
import dadic.schema.row.KeyRow;
import dadic.schema.row.KeyUsageRow;
import dadic.schema.row.TableRow;
import dadic.user.mapper.SystemMapper;

/** 등록한 테이블의 인덱스와 외래키. 임시저장 없이 바로 저장한다 */
@Service
public class TableKeyService {

    public record ColumnOption(Long columnNo, String columnNm, String columnEngNm, String dataType, String pkYn,
            String nnYn) {
    }

    public record RefTable(Long tableNo, String tableNm, String tableEngNm) {
    }

    public record IndexColumn(Long columnNo, String sort) {
    }

    public record IndexForm(String name, String uniqueYn, String description, String memo, List<IndexColumn> columns) {
    }

    public record IndexView(Long keyNo, String name, String uniqueYn, String description, String memo,
            List<IndexColumn> columns) {
    }

    public record ForeignKeyColumn(Long columnNo, Long refColumnNo) {
    }

    public record ForeignKeyForm(String name, Long refTableNo, String deleteRule, String description,
            List<ForeignKeyColumn> columns) {
    }

    public record ForeignKeyView(Long keyNo, String name, Long refTableNo, String deleteRule, String description,
            List<ForeignKeyColumn> columns) {
    }

    public record KeyView(String tableNm, String tableEngNm, boolean editable, List<ColumnOption> columns,
            List<IndexView> indexes, List<ForeignKeyView> foreignKeys, List<RefTable> refTables) {
    }

    private static final String MISSING = "없는 테이블입니다.";
    private static final String EDITING = "수정 중인 테이블은 FK/인덱스를 관리할 수 없습니다. 등록한 뒤 작업하세요.";
    private static final String BROKEN = "컬럼 정보가 맞지 않습니다. 다시 열어 주세요.";
    private static final Set<String> DELETE_RULES = Set.of("NO_ACTION", "CASCADE", "SET_NULL");

    private final TableKeyMapper keyMapper;
    private final TableMapper tableMapper;
    private final SystemMapper systemMapper;
    private final Clock clock;

    public TableKeyService(TableKeyMapper keyMapper, TableMapper tableMapper, SystemMapper systemMapper, Clock clock) {
        this.keyMapper = keyMapper;
        this.tableMapper = tableMapper;
        this.systemMapper = systemMapper;
        this.clock = clock;
    }

    /** 인덱스·외래키가 쓰는 컬럼을 바꾸지 못하는 이유. 없으면 null */
    public static String blockReason(List<KeyUsageRow> usages, Long columnNo, String columnNm, boolean deleted,
            boolean typeChanged, boolean notNullAdded) {
        for (KeyUsageRow usage : usages) {
            if (!usage.columnNo.equals(columnNo)) {
                continue;
            }
            String where = "REF".equals(usage.kind) ? usage.tblEngNm + "의 " + usage.keyEngNm + "(참조)" : usage.keyEngNm;
            if (deleted) {
                return columnNm + " 컬럼은 " + where + "에서 사용 중이어서 삭제할 수 없습니다.";
            }
            if (typeChanged && !"INDEX".equals(usage.kind)) {
                return columnNm + " 컬럼은 " + where + "에서 사용 중이어서 타입·길이를 바꿀 수 없습니다.";
            }
            if (notNullAdded && "FK".equals(usage.kind) && "SET_NULL".equals(usage.delRuleCd)) {
                return columnNm + " 컬럼은 " + where + "의 삭제 규칙이 SET NULL이어서 NOT NULL로 바꿀 수 없습니다.";
            }
        }
        return null;
    }

    /** PK를 바꾸면 참조하던 외래키의 참조 대상이 없어지는지 본다. 문제가 없으면 null */
    public String primaryKeyReason(Long tblNo, Set<Long> before, Set<Long> after) {
        if (before.equals(after)) {
            return null;
        }
        Map<Long, Set<Long>> unique = uniqueIndexes(tblNo);
        return lostReference(tblNo, keySets(before, unique), keySets(after, unique));
    }

    private String lostReference(Long tblNo, List<Set<Long>> before, List<Set<Long>> after) {
        Map<String, Set<Long>> incoming = new LinkedHashMap<>();
        for (KeyUsageRow row : keyMapper.findIncomingColumns(tblNo)) {
            incoming.computeIfAbsent(row.tblEngNm + "의 " + row.keyEngNm, name -> new HashSet<>()).add(row.columnNo);
        }
        return incoming.entrySet().stream()
                .filter(entry -> before.contains(entry.getValue()) && !after.contains(entry.getValue()))
                .map(entry -> entry.getKey() + "에서 참조하는 PK·유일 인덱스가 없어지므로 바꿀 수 없습니다.")
                .findFirst().orElse(null);
    }

    private void requireKeysKept(Long tblNo, Map<Long, Set<Long>> after) {
        Set<Long> primary = primaryKey(tblNo);
        String reason = lostReference(tblNo, keySets(primary, uniqueIndexes(tblNo)), keySets(primary, after));
        if (reason != null) {
            throw conflict(reason);
        }
    }

    private Set<Long> primaryKey(Long tblNo) {
        return tableMapper.findColumns(tblNo).stream().filter(column -> "Y".equals(column.pkYn))
                .map(column -> column.columnNo).collect(Collectors.toSet());
    }

    private Map<Long, Set<Long>> uniqueIndexes(Long tblNo) {
        Set<Long> unique = keyMapper.findIndexes(tblNo).stream().filter(key -> "Y".equals(key.uniqYn))
                .map(key -> key.keyNo).collect(Collectors.toSet());
        return keyMapper.findIndexColumns(tblNo).stream().filter(row -> unique.contains(row.keyNo))
                .collect(Collectors.groupingBy(row -> row.keyNo,
                        Collectors.mapping(row -> row.columnNo, Collectors.toSet())));
    }

    private static List<Set<Long>> keySets(Set<Long> primary, Map<Long, Set<Long>> unique) {
        List<Set<Long>> sets = new ArrayList<>(unique.values());
        if (!primary.isEmpty()) {
            sets.add(primary);
        }
        return sets;
    }

    @Transactional(readOnly = true)
    public KeyView view(ViewContext context, String coId, Long tblNo) {
        requireMember(context, coId);
        TableRow table = registered(coId, tblNo);
        if (tableMapper.findTempByTable(tblNo) != null) {
            throw conflict(EDITING);
        }
        Map<Long, List<KeyColumnRow>> indexColumns = keyMapper.findIndexColumns(tblNo).stream()
                .collect(Collectors.groupingBy(row -> row.keyNo));
        Map<Long, List<KeyColumnRow>> foreignColumns = keyMapper.findForeignKeyColumns(tblNo).stream()
                .collect(Collectors.groupingBy(row -> row.keyNo));
        List<IndexView> indexes = keyMapper.findIndexes(tblNo).stream()
                .map(key -> new IndexView(key.keyNo, key.keyEngNm, key.uniqYn, key.keyDesc, key.optMemoCnts,
                        indexColumns.getOrDefault(key.keyNo, List.of()).stream()
                                .map(row -> new IndexColumn(row.columnNo, row.sortDrctCd)).toList()))
                .toList();
        List<ForeignKeyView> foreignKeys = keyMapper.findForeignKeys(tblNo).stream()
                .map(key -> new ForeignKeyView(key.keyNo, key.keyEngNm, key.refTblNo, key.delRuleCd,
                        key.keyDesc, foreignColumns.getOrDefault(key.keyNo, List.of()).stream()
                                .map(row -> new ForeignKeyColumn(row.columnNo, row.refColumnNo)).toList()))
                .toList();
        List<RefTable> refTables = keyMapper.findRefTables(table.sysNo).stream()
                .map(row -> new RefTable(row.tblNo, row.tblNm, row.tblEngNm)).toList();
        return new KeyView(table.tblNm, table.tblEngNm, coId.equals(context.workCoId), options(tblNo), indexes,
                foreignKeys, refTables);
    }

    @Transactional(readOnly = true)
    public List<ColumnOption> columns(ViewContext context, String coId, Long tblNo) {
        requireMember(context, coId);
        registered(coId, tblNo);
        Set<Long> keyed = keySets(primaryKey(tblNo), uniqueIndexes(tblNo)).stream().flatMap(Set::stream)
                .collect(Collectors.toSet());
        return options(tblNo).stream().filter(column -> keyed.contains(column.columnNo())).toList();
    }

    @Transactional
    public void saveIndex(ViewContext context, String coId, Long tblNo, Long idxNo, IndexForm form) {
        TableRow table = writable(context, coId, tblNo);
        if (idxNo != null) {
            requireOwned(keyMapper.findIndexes(tblNo), idxNo, "없는 인덱스입니다.");
        }
        KeyRow key = new KeyRow();
        key.keyNo = idxNo;
        key.tblNo = tblNo;
        key.keyEngNm = name(form.name(), "인덱스명");
        key.uniqYn = "Y".equals(form.uniqueYn()) ? "Y" : "N";
        key.keyDesc = optional(form.description(), "설명");
        key.optMemoCnts = optional(form.memo(), "옵션 메모");
        if (keyMapper.countIndexName(table.sysNo, key.keyEngNm, idxNo) > 0) {
            throw conflict("같은 대상 시스템에 이미 있는 인덱스명입니다.");
        }
        List<IndexColumn> columns = form.columns() == null ? List.of() : form.columns();
        if (columns.isEmpty()) {
            throw badRequest("컬럼을 하나 이상 선택하세요.");
        }
        Map<Long, ColumnDefRow> own = byNo(tblNo);
        Set<Long> seen = new HashSet<>();
        for (IndexColumn column : columns) {
            if (column == null || !own.containsKey(column.columnNo()) || !seen.add(column.columnNo())
                    || !("ASC".equals(column.sort()) || "DESC".equals(column.sort()))) {
                throw badRequest(BROKEN);
            }
        }
        // Oracle은 PK나 다른 인덱스와 컬럼·순서·정렬이 같은 인덱스를 만들지 못한다(ORA-01408)
        List<String> order = columns.stream().map(column -> column.columnNo() + " " + column.sort()).toList();
        if (order.equals(tableMapper.findColumns(tblNo).stream().filter(column -> "Y".equals(column.pkYn))
                .map(column -> column.columnNo + " ASC").toList())) {
            throw conflict("PK와 컬럼 구성이 같은 인덱스는 만들 수 없습니다.");
        }
        if (keyMapper.findIndexColumns(tblNo).stream().filter(row -> !row.keyNo.equals(idxNo))
                .collect(Collectors.groupingBy(row -> row.keyNo,
                        Collectors.mapping(row -> row.columnNo + " " + row.sortDrctCd, Collectors.toList())))
                .containsValue(order)) {
            throw conflict("컬럼 구성이 같은 인덱스가 이미 있습니다.");
        }
        if (idxNo != null) {
            Map<Long, Set<Long>> after = uniqueIndexes(tblNo);
            after.remove(idxNo);
            if ("Y".equals(key.uniqYn)) {
                after.put(idxNo, columns.stream().map(IndexColumn::columnNo).collect(Collectors.toSet()));
            }
            requireKeysKept(tblNo, after);
        }
        LocalDateTime now = LocalDateTime.now(clock);
        if (idxNo == null) {
            keyMapper.insertIndex(key, context.userNo, now);
        } else {
            keyMapper.updateIndex(key, context.userNo, now);
            keyMapper.deleteIndexColumns(idxNo);
        }
        int seqno = 0;
        for (IndexColumn column : columns) {
            KeyColumnRow row = new KeyColumnRow();
            row.keyNo = key.keyNo;
            row.columnNo = column.columnNo();
            row.sortDrctCd = column.sort();
            keyMapper.insertIndexColumn(row, ++seqno, context.userNo, now);
        }
    }

    @Transactional
    public void deleteIndex(ViewContext context, String coId, Long tblNo, Long idxNo) {
        writable(context, coId, tblNo);
        requireOwned(keyMapper.findIndexes(tblNo), idxNo, "없는 인덱스입니다.");
        Map<Long, Set<Long>> after = uniqueIndexes(tblNo);
        after.remove(idxNo);
        requireKeysKept(tblNo, after);
        keyMapper.deleteIndex(idxNo, context.userNo, LocalDateTime.now(clock));
    }

    @Transactional
    public void saveForeignKey(ViewContext context, String coId, Long tblNo, Long fkNo, ForeignKeyForm form) {
        TableRow table = writable(context, coId, tblNo);
        if (fkNo != null) {
            requireOwned(keyMapper.findForeignKeys(tblNo), fkNo, "없는 외래키입니다.");
        }
        KeyRow key = new KeyRow();
        key.keyNo = fkNo;
        key.tblNo = tblNo;
        key.keyEngNm = name(form.name(), "외래키명");
        key.delRuleCd = form.deleteRule();
        key.keyDesc = optional(form.description(), "설명");
        if (key.delRuleCd == null || !DELETE_RULES.contains(key.delRuleCd)) {
            throw badRequest("삭제 규칙을 다시 선택하세요.");
        }
        TableRow parent = form.refTableNo() == null ? null : tableMapper.findTable(form.refTableNo());
        if (parent == null || "Y".equals(parent.delYn) || !parent.sysNo.equals(table.sysNo)) {
            throw badRequest("참조 테이블을 선택하세요.");
        }
        key.refTblNo = parent.tblNo;
        if (keyMapper.countForeignKeyName(tblNo, key.keyEngNm, fkNo) > 0) {
            throw conflict("이 테이블에 이미 있는 외래키명입니다.");
        }
        List<ForeignKeyColumn> columns = form.columns() == null ? List.of() : form.columns();
        if (columns.isEmpty()) {
            throw badRequest("컬럼을 하나 이상 선택하세요.");
        }
        Map<Long, ColumnDefRow> own = byNo(tblNo);
        Map<Long, ColumnDefRow> referenced = byNo(parent.tblNo);
        Set<Long> seen = new HashSet<>();
        Set<Long> seenRef = new HashSet<>();
        for (ForeignKeyColumn column : columns) {
            ColumnDefRow child = column == null ? null : own.get(column.columnNo());
            if (child == null || !seen.add(child.columnNo)) {
                throw badRequest(BROKEN);
            }
            ColumnDefRow target = referenced.get(column.refColumnNo());
            if (target == null) {
                throw badRequest(child.columnNm + " 컬럼의 참조 컬럼을 선택하세요.");
            }
            if (parent.tblNo.equals(tblNo) && child.columnNo.equals(target.columnNo)) {
                throw badRequest(child.columnNm + " 컬럼은 자기 자신을 참조할 수 없습니다.");
            }
            if (!seenRef.add(target.columnNo)) {
                throw badRequest("같은 참조 컬럼을 두 번 선택했습니다: " + target.columnNm);
            }
            if (!Objects.equals(child.dataTypeCd, target.dataTypeCd) || !Objects.equals(child.dataLenth, target.dataLenth)
                    || !Objects.equals(child.dataScale, target.dataScale)) {
                throw badRequest(child.columnNm + " 컬럼과 참조 컬럼 " + target.columnNm + "의 타입·길이가 다릅니다.");
            }
            if ("SET_NULL".equals(key.delRuleCd) && "Y".equals(child.nnYn)) {
                throw badRequest(child.columnNm + " 컬럼은 NOT NULL이어서 SET NULL을 쓸 수 없습니다.");
            }
        }
        if (!keySets(primaryKey(parent.tblNo), uniqueIndexes(parent.tblNo)).contains(seenRef)) {
            throw badRequest("참조 컬럼은 참조 테이블의 PK 또는 유일 인덱스 하나의 컬럼과 정확히 같아야 합니다.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        if (fkNo == null) {
            keyMapper.insertForeignKey(key, context.userNo, now);
        } else {
            keyMapper.updateForeignKey(key, context.userNo, now);
            keyMapper.deleteForeignKeyColumns(fkNo);
        }
        int seqno = 0;
        for (ForeignKeyColumn column : columns) {
            KeyColumnRow row = new KeyColumnRow();
            row.keyNo = key.keyNo;
            row.columnNo = column.columnNo();
            row.refColumnNo = column.refColumnNo();
            keyMapper.insertForeignKeyColumn(row, ++seqno, context.userNo, now);
        }
    }

    @Transactional
    public void deleteForeignKey(ViewContext context, String coId, Long tblNo, Long fkNo) {
        writable(context, coId, tblNo);
        requireOwned(keyMapper.findForeignKeys(tblNo), fkNo, "없는 외래키입니다.");
        keyMapper.deleteForeignKey(fkNo, context.userNo, LocalDateTime.now(clock));
    }

    private TableRow registered(String coId, Long tblNo) {
        TableRow table = tableMapper.findTable(tblNo);
        if (table == null || !table.coId.equals(coId) || "Y".equals(table.delYn)) {
            throw notFound(MISSING);
        }
        return table;
    }

    // 테이블 저장과 같은 순서(대상 시스템, 테이블)로 잠근다
    private TableRow writable(ViewContext context, String coId, Long tblNo) {
        requireWriter(context, coId);
        TableRow table = registered(coId, tblNo);
        systemMapper.lockById(table.sysNo);
        if ("Y".equals(tableMapper.lockTable(tblNo).delYn)) {
            throw notFound(MISSING);
        }
        if (tableMapper.findTempByTable(tblNo) != null) {
            throw conflict(EDITING);
        }
        return table;
    }

    private List<ColumnOption> options(Long tblNo) {
        return tableMapper.findColumns(tblNo).stream()
                .map(row -> new ColumnOption(row.columnNo, row.columnNm, row.columnEngNm,
                        StdDomainRow.format(row.dataTypeNm, row.dataLenth, row.dataScale), row.pkYn, row.nnYn))
                .toList();
    }

    private Map<Long, ColumnDefRow> byNo(Long tblNo) {
        return tableMapper.findColumns(tblNo).stream()
                .collect(Collectors.toMap(row -> row.columnNo, Function.identity()));
    }

    private static void requireOwned(List<KeyRow> keys, Long keyNo, String message) {
        if (keys.stream().noneMatch(key -> key.keyNo.equals(keyNo))) {
            throw notFound(message);
        }
    }

    private static String name(String raw, String label) {
        String value = NamePolicy.normalize(raw);
        if (value.isEmpty() || value.length() > 128) {
            throw badRequest(label + "은 1자 이상 128자 이하로 입력하세요.");
        }
        return value;
    }

    private static String optional(String raw, String label) {
        String value = raw == null ? "" : raw.strip();
        if (value.length() > 4000) {
            throw badRequest(label + "은(는) 4000자 이하로 입력하세요.");
        }
        return value.isEmpty() ? null : value;
    }
}

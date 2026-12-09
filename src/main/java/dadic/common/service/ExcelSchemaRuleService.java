package dadic.common.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dadic.common.NamePolicy;
import dadic.common.mapper.CodeMapper;
import dadic.common.service.ExcelRuleService.Checked;
import dadic.common.service.ExcelRuleService.DataType;
import dadic.common.web.XlsxReader;
import dadic.dictionary.mapper.DomainMapper;
import dadic.dictionary.mapper.TermMapper;
import dadic.dictionary.row.StdDomainRow;
import dadic.dictionary.row.TermRow;
import dadic.dictionary.service.DomainService;
import dadic.schema.mapper.TableKeyMapper;
import dadic.schema.mapper.TableMapper;
import dadic.schema.row.ColumnDefRow;
import dadic.schema.row.KeyUsageRow;
import dadic.schema.row.TableRow;
import dadic.schema.service.TableKeyService;
import dadic.schema.service.TableService;
import dadic.schema.service.TableService.ColumnForm;
import dadic.schema.service.TableService.TableForm;

/** 테이블(SCHEMA) 업로드 규칙(docs/excelform-design/xls-검증-규칙.md 6절)을 점검한다. 저장은 하지 않는다 */
@Service
public class ExcelSchemaRuleService {

    private static final String WORK = "작업구분";
    private static final String WORK_NEW = "신규테이블";
    private static final String WORK_ADD = "컬럼추가";
    private static final String WORK_EDIT = "컬럼수정";

    static final String TABLE_ERROR = "같은 테이블의 다른 행 오류로 제외합니다.";

    private static final class Fail extends RuntimeException {
        Fail(String message) {
            super(message, null, false, false);
        }
    }

    private static final class Item {
        final XlsxReader.Line line;
        final String work;
        String table = "";
        String column = "";
        String status;
        String message = "";
        boolean hard;
        boolean soft;

        Item(XlsxReader.Line line) {
            this.line = line;
            this.work = line.values().get(WORK);
        }

        void fail(String text) {
            hard = true;
            status = ExcelRuleService.ERROR;
            message = text;
        }

        void skip(String text) {
            status = ExcelRuleService.SKIP;
            message = text;
        }

        boolean pending() {
            return status == null;
        }
    }

    private static final class Col {
        Long columnNo;
        String name;
        String eng;
        Long trmNo;
        Long domainNo;
        String type;
        Integer length;
        Integer scale;
        String pk;
        String nn;
        String base;
        String desc;

        Col copy() {
            Col col = new Col();
            col.columnNo = columnNo;
            col.name = name;
            col.eng = eng;
            col.trmNo = trmNo;
            col.domainNo = domainNo;
            col.type = type;
            col.length = length;
            col.scale = scale;
            col.pk = pk;
            col.nn = nn;
            col.base = base;
            col.desc = desc;
            return col;
        }

        boolean same(Col other) {
            return Objects.equals(eng, other.eng) && Objects.equals(trmNo, other.trmNo)
                    && Objects.equals(domainNo, other.domainNo) && Objects.equals(type, other.type)
                    && Objects.equals(length, other.length) && Objects.equals(scale, other.scale)
                    && Objects.equals(pk, other.pk) && Objects.equals(nn, other.nn) && Objects.equals(base, other.base)
                    && Objects.equals(desc, other.desc);
        }

        ColumnForm form() {
            return new ColumnForm(columnNo, null, name, eng, trmNo, domainNo, type, length, scale, pk, nn, base, desc,
                    "N");
        }
    }

    private final TableMapper tableMapper;
    private final TermMapper termMapper;
    private final DomainMapper domainMapper;
    private final CodeMapper codeMapper;
    private final TableKeyMapper keyMapper;
    private final TableKeyService keyService;

    public ExcelSchemaRuleService(TableMapper tableMapper, TermMapper termMapper, DomainMapper domainMapper,
            CodeMapper codeMapper, TableKeyMapper keyMapper, TableKeyService keyService) {
        this.keyService = keyService;
        this.keyMapper = keyMapper;
        this.tableMapper = tableMapper;
        this.termMapper = termMapper;
        this.domainMapper = domainMapper;
        this.codeMapper = codeMapper;
    }

    @Transactional(readOnly = true)
    public List<Checked<TableForm>> checkSchema(String coId, Long sysNo, boolean errorTempSave,
            List<XlsxReader.Line> lines) {
        Set<String> types = codeMapper.findByGroup("DATA_TYPE_CD").stream().map(code -> code.cdVal)
                .collect(Collectors.toSet());
        Map<String, TermRow> terms = new HashMap<>();
        Map<String, String> fileEngNames = new HashMap<>();
        List<Item> items = new ArrayList<>();
        Map<String, List<Item>> groups = new LinkedHashMap<>();
        for (XlsxReader.Line line : lines) {
            Item item = new Item(line);
            items.add(item);
            item.table = NamePolicy.normalize(line.values().get("테이블명"));
            item.column = NamePolicy.normalize(line.values().get("컬럼 논리명"));
            if (item.work.isEmpty()) {
                item.status = ExcelRuleService.NONE;
                item.message = "작업구분이 없어 처리하지 않습니다.";
            } else if (line.formula()) {
                item.fail("수식이 들어 있는 셀은 사용할 수 없습니다.");
            } else if (!WORK_NEW.equals(item.work) && !WORK_ADD.equals(item.work) && !WORK_EDIT.equals(item.work)) {
                item.fail("작업구분은 신규테이블, 컬럼추가, 컬럼수정 중 하나여야 합니다.");
            } else if (item.table.isEmpty()) {
                item.fail("테이블명은 필수입니다.");
            } else if (item.column.isEmpty()) {
                item.fail("컬럼 논리명은 필수입니다.");
            }
            if (!item.table.isEmpty() && !ExcelRuleService.NONE.equals(item.status)) {
                groups.computeIfAbsent(item.table, key -> new ArrayList<>()).add(item);
            }
        }
        Map<Item, TableForm> forms = new HashMap<>();
        for (Map.Entry<String, List<Item>> group : groups.entrySet()) {
            TableForm form = checkTable(coId, sysNo, errorTempSave, group.getKey(), group.getValue(), types, terms,
                    fileEngNames);
            if (form != null) {
                group.getValue().stream().filter(item -> ExcelRuleService.NEW.equals(item.status)
                        || ExcelRuleService.CHANGE.equals(item.status) || ExcelRuleService.TEMP.equals(item.status))
                        .findFirst().ifPresent(first -> forms.put(first, form));
            }
        }
        List<Checked<TableForm>> results = new ArrayList<>();
        for (Item item : items) {
            String name = item.table.isEmpty() ? item.column : item.table + (item.column.isEmpty() ? "" : " / " + item.column);
            results.add(new Checked<>(item.line.rowNo(), item.work, item.status, item.message, name,
                    new LinkedHashMap<>(item.line.values()), forms.get(item), null));
        }
        return results;
    }

    private TableForm checkTable(String coId, Long sysNo, boolean errorTempSave, String tableName, List<Item> all,
            Set<String> types, Map<String, TermRow> terms, Map<String, String> fileEngNames) {
        List<Item> rows = all.stream().filter(Item::pending).toList();
        if (rows.isEmpty()) {
            return null;
        }
        Item first = rows.get(0);
        boolean isNew = WORK_NEW.equals(first.work);
        for (Item row : rows) {
            if (WORK_NEW.equals(row.work) != isNew) {
                row.fail("신규테이블과 컬럼추가·컬럼수정은 한 테이블에 함께 쓸 수 없습니다.");
            }
        }
        if (tableName.length() > 100) {
            first.fail("테이블명은 100자 이하로 입력하세요.");
        }
        TableRow table = tableMapper.findByName(sysNo, tableName);
        String engName = null;
        String definition = null;
        List<Col> columns = new ArrayList<>();
        if (isNew) {
            if (table != null) {
                for (Item row : rows) {
                    if (row.pending()) {
                        row.skip("이미 있는 테이블입니다.");
                    }
                }
                return null;
            }
            engName = NamePolicy.normalize(first.line.values().get("영문 테이블명"));
            definition = first.line.values().get("테이블 정의");
            if (first.pending()) {
                try {
                    checkNewTable(sysNo, tableName, engName, definition, fileEngNames);
                } catch (Fail e) {
                    first.fail(e.getMessage());
                }
            }
        } else {
            if (table == null) {
                for (Item row : rows) {
                    if (row.pending()) {
                        row.fail("테이블이 없습니다. 먼저 신규테이블로 올리세요.");
                    }
                }
            } else {
                TableRow temp = tableMapper.findTempByTable(table.tblNo);
                if (temp != null) {
                    first.fail("임시저장(수정 중)인 테이블입니다. 작성자: " + temp.wrkUserNm);
                }
                for (ColumnDefRow row : tableMapper.findColumns(table.tblNo)) {
                    columns.add(registered(row));
                }
            }
        }
        List<Col> original = columns.stream().map(Col::copy).toList();
        List<KeyUsageRow> usages = isNew || table == null ? List.of() : keyMapper.findUsages(table.tblNo);
        for (Item row : rows) {
            if (!row.pending()) {
                continue;
            }
            try {
                applyRow(coId, row, isNew, columns, original, types, terms);
                checkKeys(row, columns, original, usages);
                if (!isNew && table != null) {
                    checkPrimaryKey(row, table.tblNo, columns, original);
                }
            } catch (Fail e) {
                row.fail(e.getMessage());
            }
        }
        return decide(sysNo, errorTempSave, all, table, tableName, engName, definition, columns);
    }

    private static void checkKeys(Item row, List<Col> columns, List<Col> original, List<KeyUsageRow> usages) {
        Col before = find(original, row.column);
        Col after = find(columns, row.column);
        if (before == null || after == null) {
            return;
        }
        boolean typeChanged = !Objects.equals(before.type, after.type) || !Objects.equals(before.length, after.length)
                || !Objects.equals(before.scale, after.scale);
        String reason = TableKeyService.blockReason(usages, before.columnNo, before.name, false, typeChanged,
                !"Y".equals(before.nn) && "Y".equals(after.nn));
        if (reason != null) {
            throw new Fail(reason);
        }
    }

    private void checkPrimaryKey(Item row, Long tblNo, List<Col> columns, List<Col> original) {
        Col before = find(original, row.column);
        Col after = find(columns, row.column);
        boolean wasPk = before != null && "Y".equals(before.pk);
        if (after == null || wasPk == "Y".equals(after.pk)) {
            return;
        }
        String reason = keyService.primaryKeyReason(tblNo, primaryKey(original), primaryKey(columns));
        if (reason != null) {
            throw new Fail(reason);
        }
    }

    private static Set<Long> primaryKey(List<Col> columns) {
        return IntStream.range(0, columns.size()).filter(i -> "Y".equals(columns.get(i).pk))
                .mapToObj(i -> columns.get(i).columnNo == null ? Long.valueOf(-i - 1) : columns.get(i).columnNo)
                .collect(Collectors.toSet());
    }

    private void checkNewTable(Long sysNo, String tableName, String engName, String definition,
            Map<String, String> fileEngNames) {
        if (engName.isEmpty()) {
            throw new Fail("영문 테이블명은 필수입니다.");
        }
        if (engName.length() > 128) {
            throw new Fail("영문 테이블명은 128자 이하로 입력하세요.");
        }
        if (definition.length() > 4000) {
            throw new Fail("테이블 정의는 4000자 이하로 입력하세요.");
        }
        if (tableMapper.countTableEngName(sysNo, engName, null) > 0) {
            throw new Fail("같은 대상 시스템에 이미 있는 영문 테이블명입니다.");
        }
        TableRow other = tableMapper.findTempConflict(sysNo, tableName, engName, null, null);
        if (other != null) {
            throw new Fail("임시저장 중인 " + (other.tblNm.equals(tableName) ? "테이블명" : "영문 테이블명") + "입니다. 작성자: "
                    + other.wrkUserNm);
        }
        String owner = fileEngNames.putIfAbsent(engName, tableName);
        if (owner != null && !owner.equals(tableName)) {
            throw new Fail("앞의 테이블 '" + owner + "'가 같은 영문 테이블명을 씁니다.");
        }
    }

    private void applyRow(String coId, Item row, boolean isNew, List<Col> columns, List<Col> original,
            Set<String> types, Map<String, TermRow> terms) {
        Map<String, String> values = row.line.values();
        Col same = find(columns, row.column);
        Col base = null;
        if (isNew) {
            if (same != null) {
                throw new Fail("앞 행에 같은 컬럼 논리명이 있습니다.");
            }
        } else if (WORK_ADD.equals(row.work)) {
            if (same != null) {
                row.skip("이미 있는 컬럼입니다.");
                return;
            }
        } else {
            if (same == null) {
                throw new Fail("수정할 컬럼이 없습니다.");
            }
            base = same.copy();
        }
        if (columns.size() + (base == null ? 1 : 0) > TableService.MAX_COLUMNS) {
            throw new Fail("컬럼수 제한 초과(1,000)");
        }
        if (row.column.length() > 100) {
            throw new Fail("컬럼 논리명은 100자 이하로 입력하세요.");
        }
        boolean create = base == null;
        Col col = create ? new Col() : same;
        col.name = row.column;
        TermRow term = null;
        if (create) {
            term = terms.computeIfAbsent(row.column, key -> {
                TermRow found = termMapper.findByName(coId, key);
                return found == null ? new TermRow() : found;
            });
            term = term.trmNo == null ? null : term;
            if (term != null && TermRow.STAT_UNUSABLE.equals(term.stdStatCd)) {
                row.soft = true;
                row.message = "사용 불가 용어입니다. 용어 상태를 확인하세요.";
                term = null;
            } else if (term != null) {
                col.trmNo = term.trmNo;
            }
        }
        String eng = NamePolicy.normalize(values.get("컬럼 물리명"));
        if (eng.length() > 128) {
            throw new Fail("컬럼 물리명은 128자 이하로 입력하세요.");
        }
        if (!eng.isEmpty()) {
            col.eng = eng;
        } else if (create) {
            col.eng = term == null ? null : term.trmEngNm;
            if (col.eng == null) {
                row.soft = true;
                row.message = row.message.isEmpty() ? "컬럼 물리명이 비어 있습니다." : row.message + " 컬럼 물리명이 비어 있습니다.";
            }
        }
        String domainName = NamePolicy.normalize(values.get("도메인"));
        if (!domainName.isEmpty()) {
            StdDomainRow domain = domainMapper.findByName(coId, domainName);
            if (domain == null || !"ACTIVE".equals(domain.stdStatCd)) {
                throw new Fail("없거나 폐기·승인 대기 중인 도메인입니다: " + domainName);
            }
            col.domainNo = domain.domainNo;
        } else if (create && term != null) {
            col.domainNo = term.domainNo;
        }
        String typeText = values.get("데이터타입");
        if (!typeText.isEmpty()) {
            DataType type;
            try {
                type = ExcelRuleService.parseDataType(typeText, types);
            } catch (IllegalArgumentException e) {
                throw new Fail(e.getMessage());
            }
            checkType(type);
            col.type = type.code();
            col.length = type.length();
            col.scale = type.scale();
        } else if (create && term != null) {
            col.type = term.dataTypeCd;
            col.length = term.domainLenth;
            col.scale = term.domainScale;
        }
        String pk = yesNo(values.get("PK"), "PK");
        String nn = yesNo(values.get("NN"), "NN");
        if (create) {
            col.pk = pk == null ? "N" : pk;
            col.nn = nn == null ? "N" : nn;
        } else {
            col.pk = pk == null ? col.pk : pk;
            col.nn = nn == null ? col.nn : nn;
        }
        if ("Y".equals(col.pk)) {
            col.nn = "Y";
        }
        String defaultValue = values.get("기본값");
        if (defaultValue.length() > 500) {
            throw new Fail("기본값은 500자 이하로 입력하세요.");
        }
        if (!defaultValue.isEmpty()) {
            col.base = "-".equals(defaultValue) ? null : defaultValue;
        }
        String desc = values.get("설명");
        if (desc.length() > 4000) {
            throw new Fail("설명은 4000자 이하로 입력하세요.");
        }
        if (!desc.isEmpty()) {
            col.desc = desc;
        }
        if (col.eng != null && columns.stream().anyMatch(other -> other != col && col.eng.equals(other.eng))) {
            throw new Fail("같은 테이블에 같은 컬럼 물리명이 있습니다: " + col.eng);
        }
        if (create) {
            columns.add(col);
            row.status = ExcelRuleService.NEW;
        } else {
            Col before = original.stream().filter(item -> item.name.equals(col.name)).findFirst().orElse(base);
            if (col.same(before)) {
                row.skip("바뀐 값이 없습니다.");
            } else {
                row.status = ExcelRuleService.CHANGE;
            }
        }
    }

    private static void checkType(DataType type) {
        if (type.length() != null) {
            if (!DomainService.LENGTH_TYPES.contains(type.code())) {
                throw new Fail("이 타입은 전체 자릿수를 받지 않습니다: " + type.code());
            }
            if (type.length() < 1 || type.length() > 99999) {
                throw new Fail("전체 자릿수는 1 이상 99999 이하로 입력하세요.");
            }
        }
        if (type.scale() != null) {
            if (!"NUMERIC".equals(type.code())) {
                throw new Fail("이 타입은 소수 자릿수를 받지 않습니다: " + type.code());
            }
            if (type.length() == null || type.scale() > type.length()) {
                throw new Fail("소수 자릿수는 0 이상, 전체 자릿수 이하로 입력하세요.");
            }
        }
    }

    private static String yesNo(String cell, String label) {
        if (cell.isEmpty()) {
            return null;
        }
        return switch (cell.toUpperCase(java.util.Locale.ROOT)) {
            case "Y", "TRUE", "1" -> "Y";
            case "N", "FALSE", "0" -> "N";
            default -> throw new Fail(label + "는 Y/N, true/false, 1/0 중 하나여야 합니다.");
        };
    }

    private static Col find(List<Col> columns, String name) {
        return columns.stream().filter(col -> col.name.equals(name)).findFirst().orElse(null);
    }

    private static Col registered(ColumnDefRow row) {
        Col col = new Col();
        col.columnNo = row.columnNo;
        col.name = row.columnNm;
        col.eng = row.columnEngNm;
        col.trmNo = row.trmNo;
        col.domainNo = row.domainNo;
        col.type = row.dataTypeCd;
        col.length = row.dataLenth;
        col.scale = row.dataScale;
        col.pk = row.pkYn;
        col.nn = row.nnYn;
        col.base = row.baseValCnts;
        col.desc = row.columnDesc;
        return col;
    }

    // 한 테이블에 오류가 있으면 테이블 전체를 오류로 본다. 임시저장할 수 있는 오류만 있으면 체크했을 때 임시저장한다
    private TableForm decide(Long sysNo, boolean errorTempSave, List<Item> all, TableRow table, String tableName,
            String engName, String definition, List<Col> columns) {
        boolean hard = all.stream().anyMatch(item -> item.hard);
        boolean soft = all.stream().anyMatch(item -> item.soft);
        if (hard || (soft && !errorTempSave)) {
            for (Item item : all) {
                if (item.pending() || ExcelRuleService.NEW.equals(item.status)
                        || ExcelRuleService.CHANGE.equals(item.status)) {
                    item.status = ExcelRuleService.ERROR;
                    item.message = item.message.isEmpty() ? TABLE_ERROR : item.message;
                }
            }
            return null;
        }
        boolean saves = all.stream().anyMatch(item -> ExcelRuleService.NEW.equals(item.status)
                || ExcelRuleService.CHANGE.equals(item.status));
        if (!saves) {
            return null;
        }
        if (soft) {
            for (Item item : all) {
                if (ExcelRuleService.NEW.equals(item.status) || ExcelRuleService.CHANGE.equals(item.status)) {
                    item.status = ExcelRuleService.TEMP;
                }
            }
        }
        List<ColumnForm> forms = columns.stream().map(Col::form).toList();
        if (table == null) {
            return new TableForm(null, sysNo, tableName, engName, definition.isEmpty() ? null : definition, null, null,
                    forms);
        }
        return new TableForm(table.tblNo, sysNo, table.tblNm, table.tblEngNm, table.tblDefinCnts, table.verNo, null,
                forms);
    }
}

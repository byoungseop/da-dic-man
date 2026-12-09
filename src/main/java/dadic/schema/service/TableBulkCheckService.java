package dadic.schema.service;

import static dadic.schema.service.SchemaRules.NO_TERM;
import static dadic.schema.service.SchemaRules.UNUSABLE_TERM;
import static dadic.schema.service.SchemaRules.badRequest;
import static dadic.schema.service.SchemaRules.requireWriter;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dadic.common.NamePolicy;
import dadic.common.security.Access;
import dadic.common.security.ViewContext;
import dadic.dictionary.mapper.TermMapper;
import dadic.dictionary.row.StdDomainRow;
import dadic.dictionary.row.TermRow;
import dadic.schema.mapper.TableMapper;
import dadic.schema.row.ColumnDefRow;
import dadic.schema.row.TableRow;
import dadic.user.mapper.SystemMapper;
import dadic.user.row.SystemRow;

/** 선택한 시스템의 등록 테이블 전체를 점검한다. 점검은 저장하지 않고, 적용은 용어 연결만 한다 */
@Service
public class TableBulkCheckService {

    public static final int MAX_ITEMS = 1000;
    private static final String MISMATCH = "표준 불일치";

    public record Item(Long tableNo, String tableNm, Long columnNo, String columnNm, String kind, String current,
            Long trmNo, String trmNm) {
    }

    public record Result(int tableCount, int editingCount, Map<String, Integer> counts, boolean truncated,
            List<Item> items) {
    }

    public record Link(Long tableNo, Long columnNo, Long trmNo) {
    }

    public record ApplyForm(Long sysNo, List<Link> links) {
    }

    public record Applied(int applied, int skipped) {
    }

    private final TableMapper tableMapper;
    private final SystemMapper systemMapper;
    private final TermMapper termMapper;
    private final Clock clock;

    public TableBulkCheckService(TableMapper tableMapper, SystemMapper systemMapper, TermMapper termMapper, Clock clock) {
        this.tableMapper = tableMapper;
        this.systemMapper = systemMapper;
        this.termMapper = termMapper;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Result check(ViewContext context, String coId, Long sysNo) {
        requireManager(context, coId);
        requireSystem(coId, systemMapper.findByCompany(coId).stream().filter(row -> row.sysNo.equals(sysNo)).findFirst().orElse(null));
        List<TableRow> tables = tableMapper.findSystemTables(sysNo);
        List<Item> items = new ArrayList<>();
        Map<String, Integer> counts = new LinkedHashMap<>();
        Map<String, TermRow> terms = new HashMap<>();
        int checked = 0;
        int editing = 0;
        for (TableRow table : tables) {
            if ("EDITING".equals(table.status)) {
                editing++;
                continue;
            }
            checked++;
            for (ColumnDefRow column : tableMapper.findColumns(table.tblNo)) {
                Item item = judge(coId, table, column, terms);
                if (item != null) {
                    counts.merge(item.kind(), 1, Integer::sum);
                    if (items.size() < MAX_ITEMS) {
                        items.add(item);
                    }
                }
            }
        }
        int total = counts.values().stream().mapToInt(Integer::intValue).sum();
        return new Result(checked, editing, counts, total > items.size(), items);
    }

    private Item judge(String coId, TableRow table, ColumnDefRow column, Map<String, TermRow> terms) {
        if (column.trmNo != null) {
            if (column.nstdCnts == null || column.nstdCnts.isBlank()) {
                return null;
            }
            TermRow linked = terms.computeIfAbsent("#" + column.trmNo, key -> termMapper.findById(column.trmNo));
            String issue = SchemaRules.nonStandard(linked, column.columnEngNm, column.domainNo, column.dataTypeCd,
                    column.dataLenth, column.dataScale);
            return issue == null ? null : item(table, column, MISMATCH, issue, linked);
        }
        String name = NamePolicy.normalize(column.columnNm);
        TermRow term = terms.computeIfAbsent(name, key -> {
            TermRow found = termMapper.findByName(coId, key);
            return found == null ? new TermRow() : found;
        });
        if (term.trmNo == null) {
            return item(table, column, NO_TERM, "용어 없음", null);
        }
        if (TermRow.STAT_UNUSABLE.equals(term.stdStatCd)) {
            return item(table, column, UNUSABLE_TERM, term.trmNm, null);
        }
        return item(table, column, NO_TERM, "용어 없음", term);
    }

    private static Item item(TableRow table, ColumnDefRow column, String kind, String current, TermRow term) {
        boolean linkable = column.trmNo == null && term != null;
        return new Item(table.tblNo, table.tblNm, column.columnNo, column.columnNm, kind, current,
                linkable ? term.trmNo : null, linkable ? term.trmNm : null);
    }

    @Transactional
    public Applied apply(ViewContext context, String coId, ApplyForm form) {
        requireManager(context, coId);
        if (form == null || form.links() == null || form.links().isEmpty() || form.links().size() > MAX_ITEMS) {
            throw badRequest("적용할 항목을 선택하세요.");
        }
        SystemRow system = systemMapper.lockById(form.sysNo());
        requireSystem(coId, system);
        LocalDateTime now = LocalDateTime.now(clock);
        Map<Long, List<Link>> byTable = form.links().stream().filter(link -> link.tableNo() != null)
                .collect(Collectors.groupingBy(Link::tableNo));
        int applied = 0;
        for (Long tblNo : byTable.keySet().stream().sorted(Comparator.naturalOrder()).toList()) {
            applied += applyTable(context, coId, system.sysNo, tblNo, byTable.get(tblNo), now);
        }
        return new Applied(applied, form.links().size() - applied);
    }

    private int applyTable(ViewContext context, String coId, Long sysNo, Long tblNo, List<Link> links,
            LocalDateTime now) {
        TableRow table = tableMapper.lockTable(tblNo);
        if (table == null || !sysNo.equals(table.sysNo) || "Y".equals(table.delYn)
                || tableMapper.findTempByTable(tblNo) != null) {
            return 0;
        }
        Map<Long, ColumnDefRow> columns = tableMapper.findColumns(tblNo).stream()
                .collect(Collectors.toMap(column -> column.columnNo, column -> column));
        int applied = 0;
        for (Link link : links) {
            ColumnDefRow column = link.columnNo() == null ? null : columns.get(link.columnNo());
            if (column == null || column.trmNo != null || link.trmNo() == null) {
                continue;
            }
            TermRow term = termMapper.lockShare(link.trmNo());
            if (term == null || !coId.equals(term.coId) || !TermRow.STAT_ACTIVE.equals(term.stdStatCd)
                    || !term.trmNm.equals(NamePolicy.normalize(column.columnNm))) {
                continue;
            }
            column.trmNo = term.trmNo;
            column.nstdCnts = SchemaRules.nonStandard(term, column.columnEngNm, column.domainNo, column.dataTypeCd,
                    column.dataLenth, column.dataScale);
            tableMapper.updateColumn(column, context.userNo, now);
            tableMapper.insertColumnLog(column.columnNo, "용어", null, context.userNo, now);
            applied++;
        }
        if (applied > 0) {
            tableMapper.updateTable(tblNo, table.tblDefinCnts, context.userNo, now);
        }
        return applied;
    }

    private static void requireManager(ViewContext context, String coId) {
        requireWriter(context, coId);
        Access.requireApprover(context);
    }

    private static void requireSystem(String coId, SystemRow system) {
        if (system == null || !system.coId.equals(coId)) {
            throw badRequest("대상 시스템을 선택하세요.");
        }
    }
}

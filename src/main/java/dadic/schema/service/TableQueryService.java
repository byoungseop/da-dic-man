package dadic.schema.service;

import static dadic.dictionary.service.StandardRules.likeKey;
import static dadic.dictionary.service.StandardRules.pageSize;
import static dadic.schema.service.SchemaRules.NO_TERM;
import static dadic.schema.service.SchemaRules.UNUSABLE_TERM;
import static dadic.schema.service.SchemaRules.notFound;
import static dadic.schema.service.SchemaRules.privileged;
import static dadic.schema.service.SchemaRules.requireMember;
import static dadic.schema.service.SchemaRules.requireWriter;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dadic.common.DatePolicy;
import dadic.common.NamePolicy;
import dadic.common.security.Access;
import dadic.common.security.ViewContext;
import dadic.common.web.Xlsx;
import dadic.dictionary.mapper.TermMapper;
import dadic.dictionary.row.StdDomainRow;
import dadic.dictionary.row.TermRow;
import dadic.schema.mapper.TableMapper;
import dadic.schema.row.ColumnDefRow;
import dadic.schema.row.TableRow;
import dadic.user.mapper.UserMapper;

@Service
public class TableQueryService {

    public record TableItem(Long tableNo, Long draftNo, String systemNm, String tableNm, String tableEngNm, String status,
            int columnCount, int nonStandardCount, String workerNm, String modifiedAt, int indexCount,
            int foreignKeyCount) {
    }

    public record EditingItem(Long tableNo, Long draftNo, String systemNm, String tableNm, String status, String workerNm,
            boolean mine, String savedAt) {
    }

    public record DraftItem(Long draftNo, Long tableNo, String systemNm, String tableNm, String workerNm, long elapsedDays) {
    }

    public record DraftPage(List<DraftItem> items, int total, int page, int size) {
    }

    public record WorkerOption(Long userNo, String userId, String userNm) {
    }

    public record DraftWorkers(Long currentNo, String currentNm, String currentId, List<WorkerOption> candidates) {
    }

    public record TablePage(List<TableItem> items, int total, int page, int size) {
    }

    public record ColumnView(Long columnNo, Long tempColumnNo, String columnNm, String columnEngNm, Long trmNo, Long domainNo,
            String domainNm, String dataType, String dataTypeCd, Integer length, Integer scale, String pkYn, String nnYn,
            String defaultValue, String description,
            String nonStandard, boolean standard, String deleteYn) {
    }

    public record TableView(Long tableNo, Long draftNo, Long sysNo, String systemNm, String tableNm, String tableEngNm,
            String definition, String status, Long version, String workerNm, boolean mine, boolean editable,
            boolean cancellable, String modifierNm, String modifiedAt, List<ColumnView> columns) {
    }

    public record HistoryItem(String target, String item, String before, String userNm, String changedAt) {
    }

    public record CheckColumn(Long columnNo, String columnNm, String columnEngNm, Long domainNo, String dataTypeCd,
            Integer length, Integer scale) {
    }

    public record CheckForm(List<CheckColumn> columns) {
    }

    public record CheckResult(Long trmNo, String engNm, Long domainNo, String domainNm, String dataType, String dataTypeCd,
            Integer length, Integer scale, boolean differs, String nonStandard) {
    }

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final String MISSING = "없는 테이블입니다.";

    private final TableMapper tableMapper;
    private final TermMapper termMapper;
    private final UserMapper userMapper;
    private final Clock clock;

    public TableQueryService(TableMapper tableMapper, TermMapper termMapper, UserMapper userMapper, Clock clock) {
        this.tableMapper = tableMapper;
        this.termMapper = termMapper;
        this.userMapper = userMapper;
        this.clock = clock;
    }

    /** 임시저장 관리 목록(SC-47). 경과일은 처음 임시저장한 날부터 센다 */
    @Transactional(readOnly = true)
    public DraftPage drafts(ViewContext context, String coId, String worker, boolean old, int page, int size) {
        requireManager(context, coId);
        LocalDate today = LocalDate.now(clock);
        LocalDateTime savedBefore = old ? today.minusDays(6).atStartOfDay() : null;
        String key = likeKey(worker);
        int pageSize = pageSize(size);
        int pageNo = Math.max(1, page);
        List<DraftItem> items = tableMapper
                .findDrafts(coId, key, savedBefore, pageSize, (long) (pageNo - 1) * pageSize)
                .stream()
                .map(row -> new DraftItem(row.tempTblNo, row.tblNo, row.sysNm, row.tblNm, row.wrkUserNm,
                        ChronoUnit.DAYS.between(row.regDttm.toLocalDate(), today)))
                .toList();
        return new DraftPage(items, tableMapper.countDrafts(coId, key, savedBefore), pageNo, pageSize);
    }

    @Transactional(readOnly = true)
    public DraftWorkers workerCandidates(ViewContext context, String coId, Long tempTblNo) {
        requireManager(context, coId);
        TableRow temp = tableMapper.findTemp(tempTblNo);
        if (temp == null || !temp.coId.equals(coId)) {
            throw notFound("없는 임시저장입니다.");
        }
        List<WorkerOption> candidates = tableMapper
                .findWorkerCandidates(coId, temp.wrkUserNo, DatePolicy.today(clock)).stream()
                .map(user -> new WorkerOption(user.userNo, user.userId, user.userNm))
                .toList();
        return new DraftWorkers(temp.wrkUserNo, temp.wrkUserNm, userMapper.findByNo(temp.wrkUserNo).userId, candidates);
    }

    private static void requireManager(ViewContext context, String coId) {
        requireWriter(context, coId);
        Access.requireApprover(context);
    }

    @Transactional(readOnly = true)
    public TablePage list(ViewContext context, String coId, Long sysNo, String name, String status, boolean nonStandard,
            int page, int size) {
        requireMember(context, coId);
        int pageSize = pageSize(size);
        int pageNo = Math.max(1, page);
        String key = likeKey(name);
        String statusKey = status == null || status.isBlank() ? null : status;
        boolean all = privileged(context, coId);
        List<TableItem> items = tableMapper
                .findList(coId, context.userNo, all, sysNo, key, statusKey, nonStandard, pageSize,
                        (long) (pageNo - 1) * pageSize)
                .stream()
                .map(row -> new TableItem(row.tblNo, row.tblNo == null ? row.tempTblNo : null, row.sysNm, row.tblNm,
                        row.tblEngNm, row.status, row.columnCount, row.nonStandardCount, row.wrkUserNm,
                        date(row.modDttm), row.indexCount, row.foreignKeyCount))
                .toList();
        int total = tableMapper.countList(coId, context.userNo, all, sysNo, key, statusKey, nonStandard);
        return new TablePage(items, total, pageNo, pageSize);
    }

    @Transactional(readOnly = true)
    public Xlsx.Table export(ViewContext context, String coId, Long sysNo, String name, String status,
            boolean nonStandard) {
        requireMember(context, coId);
        String statusKey = status == null || status.isBlank() ? null : status;
        List<List<String>> rows = tableMapper
                .findExport(coId, context.userNo, privileged(context, coId), sysNo, likeKey(name), statusKey,
                        nonStandard)
                .stream()
                .map(row -> Arrays.asList(row.sysNm, row.tblNm, row.tblEngNm, row.tblDefinCnts, row.columnNm,
                        row.columnEngNm, row.domainNm,
                        StdDomainRow.format(row.dataTypeCd, row.dataLenth, row.dataScale),
                        "Y".equals(row.pkYn) ? "Y" : "",
                        row.nnYn == null ? "" : "Y".equals(row.nnYn) ? "1" : "0",
                        row.baseValCnts, row.columnDesc))
                .toList();
        return new Xlsx.Table("SCHEMA", List.of("대상시스템명", "테이블명", "영문 테이블명", "테이블 정의", "컬럼 논리명",
                "컬럼 물리명", "도메인", "데이터타입", "PK", "NN", "기본값", "설명"), rows);
    }

    /** 포털의 변경 중 테이블 카드. USER는 본인 것만 본다 */
    @Transactional(readOnly = true)
    public List<EditingItem> editing(ViewContext context, String coId) {
        requireMember(context, coId);
        return tableMapper.findEditing(coId, context.userNo, privileged(context, coId), 5).stream()
                .map(row -> new EditingItem(row.tblNo, row.tempTblNo, row.sysNm, row.tblNm, row.status, row.wrkUserNm,
                        row.wrkUserNo.equals(context.userNo), date(row.modDttm)))
                .toList();
    }

    @Transactional(readOnly = true)
    public TableView detail(ViewContext context, String coId, Long tblNo) {
        requireMember(context, coId);
        TableRow table = registered(coId, tblNo);
        TableRow temp = tableMapper.findTempByTable(tblNo);
        boolean mine = temp != null && temp.wrkUserNo.equals(context.userNo);
        return view(context, coId, table, temp, mine);
    }

    // R-17: 임시저장 내용은 작업 사용자와 APPROVER 이상만 본다
    @Transactional(readOnly = true)
    public TableView draft(ViewContext context, String coId, Long tempTblNo) {
        requireMember(context, coId);
        TableRow temp = tableMapper.findTemp(tempTblNo);
        if (temp == null || !temp.coId.equals(coId)) {
            throw notFound("없는 임시저장입니다.");
        }
        if (!temp.wrkUserNo.equals(context.userNo) && !privileged(context, coId)) {
            throw Access.forbidden();
        }
        return view(context, coId, temp.tblNo == null ? null : registered(coId, temp.tblNo), temp, true);
    }

    @Transactional(readOnly = true)
    public List<HistoryItem> history(ViewContext context, String coId, Long tblNo) {
        requireMember(context, coId);
        registered(coId, tblNo);
        return tableMapper.findHistory(tblNo).stream()
                .map(row -> new HistoryItem(row.targetNm, row.chgItmNm, row.chgPreCnts, row.userNm,
                        row.chgDttm.format(MINUTE)))
                .toList();
    }

    /** 편집 화면의 표준 점검. 저장하지 않고 용어 값을 돌려준다 */
    @Transactional(readOnly = true)
    public List<CheckResult> check(ViewContext context, String coId, CheckForm form) {
        requireWriter(context, coId);
        if (form.columns() != null && form.columns().size() > TableService.MAX_COLUMNS) {
            throw SchemaRules.badRequest(SchemaRules.TOO_MANY_COLUMNS);
        }
        List<CheckResult> results = new ArrayList<>();
        for (CheckColumn column : form.columns() == null ? List.<CheckColumn>of() : form.columns()) {
            results.add(check(coId, column));
        }
        return results;
    }

    private CheckResult check(String coId, CheckColumn column) {
        String name = NamePolicy.normalize(column.columnNm());
        TermRow term = name.isEmpty() ? null : termMapper.findByName(coId, name);
        if (term == null) {
            return unmatched(NO_TERM);
        }
        if (TermRow.STAT_UNUSABLE.equals(term.stdStatCd) && !term.trmNo.equals(originalTerm(coId, column.columnNo()))) {
            return unmatched(NO_TERM + "," + UNUSABLE_TERM);
        }
        String eng = NamePolicy.normalize(column.columnEngNm());
        String type = NamePolicy.normalize(column.dataTypeCd());
        boolean differs = (!eng.isEmpty() && !eng.equals(term.trmEngNm))
                || (!type.isEmpty() && !SchemaRules.sameType(term, type, column.length(), column.scale()))
                || (column.domainNo() != null && !column.domainNo().equals(term.domainNo));
        String kept = SchemaRules.nonStandard(term, eng.isEmpty() ? term.trmEngNm : eng,
                column.domainNo() == null ? term.domainNo : column.domainNo(), type.isEmpty() ? term.dataTypeCd : type,
                type.isEmpty() ? term.domainLenth : column.length(), type.isEmpty() ? term.domainScale : column.scale());
        return new CheckResult(term.trmNo, term.trmEngNm, term.domainNo, term.domainNm, SchemaRules.format(term),
                term.dataTypeCd, term.domainLenth, term.domainScale, differs, kept);
    }

    private static CheckResult unmatched(String nonStandard) {
        return new CheckResult(null, null, null, null, null, null, null, null, false, nonStandard);
    }

    private Long originalTerm(String coId, Long columnNo) {
        return columnNo == null ? null : tableMapper.findColumnTerm(coId, columnNo);
    }

    private TableRow registered(String coId, Long tblNo) {
        TableRow table = tableMapper.findTable(tblNo);
        if (table == null || !table.coId.equals(coId) || "Y".equals(table.delYn)) {
            throw notFound(MISSING);
        }
        return table;
    }

    private TableView view(ViewContext context, String coId, TableRow table, TableRow temp, boolean showTemp) {
        TableRow shown = showTemp ? temp : table;
        List<ColumnDefRow> rows = showTemp ? tableMapper.findTempColumns(temp.tempTblNo)
                : tableMapper.findColumns(table.tblNo);
        boolean writable = coId.equals(context.workCoId);
        boolean mine = temp != null && temp.wrkUserNo.equals(context.userNo);
        boolean editable = writable && (temp == null || mine);
        boolean cancellable = temp != null && writable && (mine || privileged(context, coId));
        String status = table == null ? "NEW_DRAFT" : temp == null ? "REGISTERED" : "EDITING";
        List<ColumnView> columns = rows.stream()
                .map(row -> new ColumnView(row.columnNo, row.tempColumnNo, row.columnNm, row.columnEngNm, row.trmNo,
                        row.domainNo, row.domainNm, StdDomainRow.format(row.dataTypeNm, row.dataLenth, row.dataScale),
                        row.dataTypeCd, row.dataLenth, row.dataScale, row.pkYn, row.nnYn, row.baseValCnts, row.columnDesc,
                        row.nstdCnts, row.trmNo != null && row.nstdCnts == null, row.delYn))
                .toList();
        return new TableView(table == null ? null : table.tblNo, cancellable || (mine && showTemp) ? temp.tempTblNo : null,
                shown.sysNo, shown.sysNm, shown.tblNm, shown.tblEngNm, shown.tblDefinCnts, status,
                table == null ? null : table.verNo, temp == null ? null : temp.wrkUserNm, mine && showTemp, editable,
                cancellable, shown.modUserNm, date(shown.modDttm), columns);
    }

    private static String date(LocalDateTime value) {
        return value == null ? null : value.format(DATE);
    }
}

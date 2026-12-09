package dadic.schema.service;

import static dadic.schema.service.SchemaRules.NO_TERM;
import static dadic.schema.service.SchemaRules.UNUSABLE_TERM;
import static dadic.schema.service.SchemaRules.badRequest;
import static dadic.schema.service.SchemaRules.conflict;
import static dadic.schema.service.SchemaRules.notFound;
import static dadic.schema.service.SchemaRules.privileged;
import static dadic.schema.service.SchemaRules.requireWriter;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dadic.common.DatePolicy;
import dadic.common.NamePolicy;
import dadic.common.mapper.CodeMapper;
import dadic.common.security.Access;
import dadic.common.security.ViewContext;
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
import dadic.user.mapper.SystemMapper;
import dadic.user.row.SystemRow;

/** 테이블의 임시저장, 등록(병합), 삭제, 수정 취소(04-2 5~8절) */
@Service
public class TableService {

    public static final int MAX_COLUMNS = 1000;

    public record ColumnForm(Long columnNo, Long tempColumnNo, String columnNm, String columnEngNm, Long trmNo, Long domainNo,
            String dataTypeCd, Integer length, Integer scale, String pkYn, String nnYn, String defaultValue,
            String description, String deleteYn) {
    }

    public record TableForm(Long tableNo, Long sysNo, String tableNm, String tableEngNm, String definition, Long version,
            Long draftNo, List<ColumnForm> columns) {
    }

    public record Saved(Long tableNo, Long draftNo) {
    }

    private static final String MISSING = "없는 테이블입니다.";
    private static final String MISSING_DRAFT = "없는 임시저장입니다.";
    private static final String OUTDATED = "다른 사용자가 먼저 등록했습니다. 다시 열어 주세요.";
    private static final String CANCELLED = "수정이 취소되었습니다.";
    private static final String DUPLICATE = "같은 이름이 이미 있습니다. 다시 확인해 주세요.";
    private static final String BROKEN_COLUMN = "컬럼 정보가 맞지 않습니다. 다시 열어 주세요.";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final TableMapper tableMapper;
    private final SystemMapper systemMapper;
    private final TermMapper termMapper;
    private final DomainMapper domainMapper;
    private final CodeMapper codeMapper;
    private final TableKeyMapper keyMapper;
    private final TableKeyService keyService;
    private final Clock clock;

    public TableService(TableMapper tableMapper, SystemMapper systemMapper, TermMapper termMapper, DomainMapper domainMapper,
            CodeMapper codeMapper, TableKeyMapper keyMapper, TableKeyService keyService, Clock clock) {
        this.keyService = keyService;
        this.keyMapper = keyMapper;
        this.tableMapper = tableMapper;
        this.systemMapper = systemMapper;
        this.termMapper = termMapper;
        this.domainMapper = domainMapper;
        this.codeMapper = codeMapper;
        this.clock = clock;
    }

    @Transactional
    public Saved saveDraft(ViewContext context, String coId, TableForm form) {
        requireWriter(context, coId);
        TableRow temp = write(context, coId, form, LocalDateTime.now(clock));
        return new Saved(temp.tblNo, temp.tempTblNo);
    }

    // LR-12: 바로 등록도 임시 테이블을 만든 뒤 같은 병합을 거친다
    @Transactional
    public Saved register(ViewContext context, String coId, TableForm form) {
        requireWriter(context, coId);
        LocalDateTime now = LocalDateTime.now(clock);
        TableRow temp = write(context, coId, form, now);
        try {
            return new Saved(merge(context, temp, now), null);
        } catch (DuplicateKeyException e) {
            throw conflict(DUPLICATE);
        }
    }

    @Transactional
    public void delete(ViewContext context, String coId, Long tblNo, Long version) {
        requireWriter(context, coId);
        TableRow found = tableMapper.findTable(tblNo);
        if (found == null || !found.coId.equals(coId)) {
            throw notFound(MISSING);
        }
        lockSystem(coId, found.sysNo);
        TableRow table = tableMapper.lockTable(tblNo);
        if ("Y".equals(table.delYn) || !Objects.equals(table.verNo, version)) {
            throw conflict(OUTDATED);
        }
        List<KeyUsageRow> referrers = keyMapper.findReferrers(tblNo);
        if (!referrers.isEmpty()) {
            KeyUsageRow referrer = referrers.get(0);
            throw conflict(referrer.tblEngNm + "의 " + referrer.keyEngNm + "에서 참조 중이어서 삭제할 수 없습니다.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        TableRow temp = tableMapper.findTempByTable(tblNo);
        if (temp != null) {
            if (!temp.wrkUserNo.equals(context.userNo)) {
                throw conflict(temp.wrkUserNm + "님이 수정 중이어서 삭제할 수 없습니다.");
            }
            discard(context, temp, "TBL_DELETE", now);
        }
        tableMapper.deleteTable(tblNo, context.userNo, now);
        keyMapper.deleteTableIndexes(tblNo, context.userNo, now);
        keyMapper.deleteTableForeignKeys(tblNo, context.userNo, now);
        tableMapper.insertTableLog(tblNo, "삭제", null, context.userNo, now);
        tableMapper.closeTableAdvices(tblNo, context.userNo, now);
    }

    @Transactional
    public void cancelDraft(ViewContext context, String coId, Long tempTblNo) {
        requireWriter(context, coId);
        TableRow temp = lockDraft(coId, tempTblNo);
        if (!temp.wrkUserNo.equals(context.userNo) && !privileged(context, coId)) {
            throw Access.forbidden();
        }
        discard(context, temp, temp.tblNo == null ? "NEW_DELETE" : "EDIT_CANCEL", LocalDateTime.now(clock));
    }

    /** 작업 사용자 변경(R-T-18). 임시저장을 지울 때와 같은 순서로 잠근다 */
    @Transactional
    public void changeWorker(ViewContext context, String coId, Long tempTblNo, Long userNo, String reason) {
        requireWriter(context, coId);
        Access.requireApprover(context);
        String text = reason == null ? "" : reason.strip();
        if (userNo == null || text.isEmpty() || text.length() > 500) {
            throw badRequest("새 사용자와 변경 사유(500자 이하)를 입력하세요.");
        }
        TableRow temp = lockDraft(coId, tempTblNo);
        if (tableMapper.findWorkerCandidates(coId, temp.wrkUserNo, DatePolicy.today(clock)).stream()
                .noneMatch(user -> user.userNo.equals(userNo))) {
            throw conflict("선택할 수 없는 사용자입니다. 다시 열어 주세요.");
        }
        tableMapper.insertWorkerHist(temp, userNo, text, context.userNo, LocalDateTime.now(clock));
        tableMapper.updateWorker(tempTblNo, userNo);
    }

    private TableRow lockDraft(String coId, Long tempTblNo) {
        TableRow found = tableMapper.findTemp(tempTblNo);
        if (found == null || !found.coId.equals(coId)) {
            throw notFound(MISSING_DRAFT);
        }
        lockSystem(coId, found.sysNo);
        if (found.tblNo != null) {
            tableMapper.lockTable(found.tblNo);
        }
        TableRow temp = tableMapper.lockTemp(tempTblNo);
        if (temp == null) {
            throw notFound(MISSING_DRAFT);
        }
        return temp;
    }

    private void discard(ViewContext context, TableRow temp, String procSpCd, LocalDateTime now) {
        tableMapper.closeTempAdvices(temp.tempTblNo, context.userNo, now);
        tableMapper.insertProcHist(temp, procSpCd, context.userNo, now);
        tableMapper.deleteTempColumns(temp.tempTblNo);
        tableMapper.deleteTemp(temp.tempTblNo);
    }

    private void lockSystem(String coId, Long sysNo) {
        SystemRow system = sysNo == null ? null : systemMapper.lockById(sysNo);
        if (system == null || !system.coId.equals(coId)) {
            throw badRequest("대상 시스템을 선택하세요.");
        }
    }

    private TableRow write(ViewContext context, String coId, TableForm form, LocalDateTime now) {
        Long tblNo = form.tableNo();
        Long sysNo = form.sysNo();
        if (tblNo == null && form.draftNo() != null) {
            TableRow draft = tableMapper.findTemp(form.draftNo());
            if (draft == null || !draft.coId.equals(coId)) {
                throw conflict(CANCELLED);
            }
            tblNo = draft.tblNo;
        }
        if (tblNo != null) {
            TableRow found = tableMapper.findTable(tblNo);
            if (found == null || !found.coId.equals(coId)) {
                throw notFound(MISSING);
            }
            sysNo = found.sysNo;
        }
        lockSystem(coId, sysNo);
        TableRow table = null;
        TableRow previous = null;
        if (tblNo != null) {
            table = tableMapper.lockTable(tblNo);
            if ("Y".equals(table.delYn) || !Objects.equals(table.verNo, form.version())) {
                throw conflict(OUTDATED);
            }
            previous = tableMapper.findTempByTable(tblNo);
        }
        if (form.draftNo() != null) {
            previous = tableMapper.lockTemp(form.draftNo());
            if (previous == null || !previous.coId.equals(coId) || !Objects.equals(previous.tblNo, tblNo)) {
                throw conflict(CANCELLED);
            }
        }
        if (previous != null) {
            if (!previous.wrkUserNo.equals(context.userNo)) {
                throw conflict(previous.wrkUserNm + "님이 수정 중입니다.");
            }
            if (table != null && !Objects.equals(table.verNo, previous.orgVerNo)) {
                throw conflict(OUTDATED);
            }
        }

        TableRow temp = new TableRow();
        temp.tempTblNo = previous == null ? null : previous.tempTblNo;
        temp.sysNo = sysNo;
        temp.tblNo = tblNo;
        temp.orgVerNo = table == null ? null : table.verNo;
        temp.wrkUserNo = context.userNo;
        temp.tblDefinCnts = optional(form.definition(), 4000, "테이블 정의는 4000자 이하로 입력하세요.");
        if (table == null) {
            temp.tblNm = required(NamePolicy.normalize(form.tableNm()), 100, "테이블명은 1자 이상 100자 이하로 입력하세요.");
            temp.tblEngNm = required(NamePolicy.normalize(form.tableEngNm()), 128, "영문 테이블명은 1자 이상 128자 이하로 입력하세요.");
        } else {
            if (renamed(form.tableNm(), table.tblNm) || renamed(form.tableEngNm(), table.tblEngNm)) {
                throw badRequest("등록한 테이블의 이름은 바꿀 수 없습니다.");
            }
            temp.tblNm = table.tblNm;
            temp.tblEngNm = table.tblEngNm;
        }
        checkNames(temp);

        List<ColumnDefRow> registered = table == null ? List.of() : tableMapper.findColumns(tblNo);
        List<ColumnDefRow> saved = previous == null ? List.of() : tableMapper.findTempColumns(previous.tempTblNo);
        List<ColumnDefRow> columns = columns(coId, form, registered, saved);
        try {
            if (previous == null) {
                tableMapper.insertTemp(temp, context.userNo, now);
            } else {
                tableMapper.updateTemp(temp, context.userNo, now);
            }
            syncTempColumns(context, temp.tempTblNo, saved, columns, now);
        } catch (DuplicateKeyException e) {
            throw conflict(DUPLICATE);
        }
        return temp;
    }

    private static boolean renamed(String input, String registered) {
        return input != null && !NamePolicy.normalize(input).equals(NamePolicy.normalize(registered));
    }

    private void checkNames(TableRow temp) {
        if (tableMapper.countTableName(temp.sysNo, temp.tblNm, temp.tblNo) > 0) {
            throw conflict("이미 등록된 테이블명입니다.");
        }
        if (tableMapper.countTableEngName(temp.sysNo, temp.tblEngNm, temp.tblNo) > 0) {
            throw conflict("같은 대상 시스템에 이미 있는 영문 테이블명입니다.");
        }
        TableRow other = tableMapper.findTempConflict(temp.sysNo, temp.tblNm, temp.tblEngNm, temp.tempTblNo, temp.tblNo);
        if (other != null) {
            String what = other.tblNm.equals(temp.tblNm) ? "테이블명" : "영문 테이블명";
            throw conflict("임시저장 중인 " + what + "입니다. 작성자: " + other.wrkUserNm + ", 마지막 저장: "
                    + other.modDttm.format(DATE));
        }
    }

    private List<ColumnDefRow> columns(String coId, TableForm form, List<ColumnDefRow> registered, List<ColumnDefRow> saved) {
        Map<Long, ColumnDefRow> originals = new HashMap<>();
        registered.forEach(row -> originals.put(row.columnNo, row));
        Map<Long, ColumnDefRow> byTemp = new HashMap<>();
        Map<Long, ColumnDefRow> byOriginal = new HashMap<>();
        for (ColumnDefRow row : saved) {
            byTemp.put(row.tempColumnNo, row);
            if (row.columnNo != null) {
                byOriginal.put(row.columnNo, row);
            }
        }
        if (form.columns() != null && form.columns().stream()
                .filter(input -> !"Y".equals(input.deleteYn()) && !NamePolicy.normalize(input.columnNm()).isEmpty())
                .count() > MAX_COLUMNS) {
            throw badRequest(SchemaRules.TOO_MANY_COLUMNS);
        }
        List<ColumnDefRow> columns = new ArrayList<>();
        Set<Long> seenOriginal = new HashSet<>();
        Set<Long> seenTemp = new HashSet<>();
        for (ColumnForm input : form.columns() == null ? List.<ColumnForm>of() : form.columns()) {
            String name = NamePolicy.normalize(input.columnNm());
            boolean deleted = "Y".equals(input.deleteYn());
            if (name.isEmpty() && !deleted) {
                continue;
            }
            ColumnDefRow original = input.columnNo() == null ? null : originals.get(input.columnNo());
            if (input.columnNo() != null && (original == null || !seenOriginal.add(input.columnNo()))) {
                throw badRequest(BROKEN_COLUMN);
            }
            ColumnDefRow previous = input.tempColumnNo() != null ? byTemp.get(input.tempColumnNo())
                    : input.columnNo() != null ? byOriginal.get(input.columnNo()) : null;
            if (input.tempColumnNo() != null && (previous == null || !Objects.equals(previous.columnNo, input.columnNo()))) {
                throw badRequest(BROKEN_COLUMN);
            }
            if (previous != null && !seenTemp.add(previous.tempColumnNo)) {
                throw badRequest(BROKEN_COLUMN);
            }
            if (deleted && original == null) {
                continue;
            }
            ColumnDefRow column = deleted ? copy(original) : column(name, input);
            if (!deleted) {
                applyType(column, input);
            }
            column.columnNo = input.columnNo();
            column.tempColumnNo = previous == null ? null : previous.tempColumnNo;
            column.columnSeqno = columns.size() + 1;
            column.delYn = deleted ? "Y" : "N";
            columns.add(column);
        }
        if (seenOriginal.size() != originals.size()) {
            throw badRequest("등록된 컬럼이 빠졌습니다. 다시 열어 주세요.");
        }
        checkDuplicates(columns);
        judge(coId, columns, originals, byTemp);
        return columns;
    }

    private static ColumnDefRow column(String name, ColumnForm input) {
        ColumnDefRow column = new ColumnDefRow();
        column.columnNm = required(name, 100, "논리명은 100자 이하로 입력하세요.");
        column.columnEngNm = upper(input.columnEngNm(), 128, "영문명은 128자 이하로 입력하세요.");
        column.trmNo = input.trmNo();
        column.domainNo = input.domainNo();
        column.pkYn = "Y".equals(input.pkYn()) ? "Y" : "N";
        column.nnYn = "Y".equals(column.pkYn) || "Y".equals(input.nnYn()) ? "Y" : "N";
        column.baseValCnts = optional(input.defaultValue(), 500, "기본값은 500자 이하로 입력하세요.");
        column.columnDesc = optional(input.description(), 4000, "설명은 4000자 이하로 입력하세요.");
        return column;
    }

    private void applyType(ColumnDefRow column, ColumnForm input) {
        String type = upper(input.dataTypeCd(), 20, "타입을 다시 선택하세요.");
        Integer length = input.length();
        Integer scale = input.scale();
        if (type != null && codeMapper.countUsable("DATA_TYPE_CD", type) == 0) {
            throw badRequest(column.columnNm + " 컬럼의 타입을 다시 선택하세요.");
        }
        if (length != null) {
            if (type == null || !DomainService.LENGTH_TYPES.contains(type)) {
                throw badRequest(column.columnNm + " 컬럼의 타입은 전체 자릿수를 받지 않습니다.");
            }
            if (length < 1 || length > 99999) {
                throw badRequest(column.columnNm + " 컬럼의 전체 자릿수는 1 이상 99999 이하로 입력하세요.");
            }
        }
        if (scale != null) {
            if (!"NUMERIC".equals(type)) {
                throw badRequest(column.columnNm + " 컬럼의 타입은 소수 자릿수를 받지 않습니다.");
            }
            if (length == null || scale < 0 || scale > length) {
                throw badRequest(column.columnNm + " 컬럼의 소수 자릿수는 0 이상, 전체 이하로 입력하세요.");
            }
        }
        column.dataTypeCd = type;
        column.dataLenth = length;
        column.dataScale = scale;
    }

    private static ColumnDefRow copy(ColumnDefRow source) {
        ColumnDefRow column = new ColumnDefRow();
        column.columnNm = source.columnNm;
        column.columnEngNm = source.columnEngNm;
        column.dataTypeCd = source.dataTypeCd;
        column.dataTypeNm = source.dataTypeNm;
        column.dataLenth = source.dataLenth;
        column.dataScale = source.dataScale;
        column.trmNo = source.trmNo;
        column.domainNo = source.domainNo;
        column.pkYn = source.pkYn;
        column.nnYn = source.nnYn;
        column.baseValCnts = source.baseValCnts;
        column.columnDesc = source.columnDesc;
        column.nstdCnts = source.nstdCnts;
        return column;
    }

    private static void checkDuplicates(List<ColumnDefRow> columns) {
        Set<String> names = new HashSet<>();
        Set<String> engNames = new HashSet<>();
        for (ColumnDefRow column : columns) {
            if ("Y".equals(column.delYn)) {
                continue;
            }
            if (!names.add(column.columnNm)) {
                throw badRequest("컬럼의 논리명이 중복됩니다: " + column.columnNm);
            }
            if (column.columnEngNm != null && !engNames.add(NamePolicy.normalize(column.columnEngNm))) {
                throw badRequest("컬럼의 영문명이 중복됩니다: " + column.columnEngNm);
            }
        }
    }

    // 잠금 순서는 도메인, 용어 순이고 번호 오름차순이다(LR-02)
    private void judge(String coId, List<ColumnDefRow> columns, Map<Long, ColumnDefRow> originals,
            Map<Long, ColumnDefRow> saved) {
        Set<Long> domainNos = new TreeSet<>();
        Set<Long> termNos = new TreeSet<>();
        for (ColumnDefRow column : columns) {
            if ("N".equals(column.delYn) && column.domainNo != null) {
                domainNos.add(column.domainNo);
            }
            if ("N".equals(column.delYn) && column.trmNo != null) {
                termNos.add(column.trmNo);
            }
        }
        for (Long domainNo : domainNos) {
            StdDomainRow domain = domainMapper.lockShare(domainNo);
            if (domain == null || !domain.coId.equals(coId) || !"ACTIVE".equals(domain.stdStatCd)) {
                throw badRequest("없는 도메인입니다.");
            }
        }
        Map<Long, TermRow> terms = new HashMap<>();
        for (Long trmNo : termNos) {
            TermRow term = termMapper.lockShare(trmNo);
            if (term == null || !term.coId.equals(coId) || TermRow.STAT_DISCARDED.equals(term.stdStatCd)
                    || TermRow.STAT_WAIT.equals(term.stdStatCd)) {
                throw badRequest("없는 용어입니다. 표준 점검을 다시 해 주세요.");
            }
            terms.put(trmNo, term);
        }
        for (ColumnDefRow column : columns) {
            if ("Y".equals(column.delYn)) {
                continue;
            }
            ColumnDefRow original = column.columnNo == null ? null : originals.get(column.columnNo);
            if (column.trmNo == null) {
                boolean renamed = original == null || !original.columnNm.equals(column.columnNm);
                TermRow same = renamed ? termMapper.findByName(coId, column.columnNm) : null;
                column.nstdCnts = same != null && TermRow.STAT_UNUSABLE.equals(same.stdStatCd)
                        ? NO_TERM + "," + UNUSABLE_TERM : NO_TERM;
                continue;
            }
            TermRow term = terms.get(column.trmNo);
            ColumnDefRow before = column.tempColumnNo == null ? null : saved.get(column.tempColumnNo);
            boolean connected = (original != null && column.trmNo.equals(original.trmNo))
                    || (before != null && column.trmNo.equals(before.trmNo));
            if (!term.trmNm.equals(column.columnNm) || (TermRow.STAT_UNUSABLE.equals(term.stdStatCd) && !connected)) {
                throw badRequest(column.columnNm + " 컬럼의 용어가 맞지 않습니다. 표준 점검을 다시 해 주세요.");
            }
            column.nstdCnts = SchemaRules.nonStandard(term, column.columnEngNm, column.domainNo, column.dataTypeCd,
                    column.dataLenth, column.dataScale);
        }
    }

    private void syncTempColumns(ViewContext context, Long tempTblNo, List<ColumnDefRow> saved, List<ColumnDefRow> columns,
            LocalDateTime now) {
        Set<Long> kept = new HashSet<>();
        columns.forEach(column -> kept.add(column.tempColumnNo));
        for (ColumnDefRow row : saved) {
            if (!kept.contains(row.tempColumnNo)) {
                tableMapper.closeTempColumnAdvices(row.tempColumnNo, context.userNo, now);
                tableMapper.deleteTempColumn(row.tempColumnNo);
            }
        }
        tableMapper.parkTempColumns(tempTblNo);
        for (ColumnDefRow column : columns) {
            if (column.tempColumnNo != null) {
                tableMapper.updateTempColumn(column, context.userNo, now);
            }
        }
        for (ColumnDefRow column : columns) {
            if (column.tempColumnNo == null) {
                tableMapper.insertTempColumn(tempTblNo, column, context.userNo, now);
            }
        }
    }

    private Long merge(ViewContext context, TableRow temp, LocalDateTime now) {
        List<ColumnDefRow> columns = tableMapper.findTempColumns(temp.tempTblNo);
        Map<Long, ColumnDefRow> originals = new HashMap<>();
        if (temp.tblNo != null) {
            tableMapper.findColumns(temp.tblNo).forEach(row -> originals.put(row.columnNo, row));
        }
        checkRegistrable(columns, originals);
        Long tblNo = temp.tblNo;
        if (tblNo == null) {
            tableMapper.insertTable(temp, context.userNo, now);
            tblNo = temp.tblNo;
            for (ColumnDefRow column : columns) {
                tableMapper.insertColumn(tblNo, column, context.userNo, now);
                tableMapper.moveTempColumnAdvices(column.tempColumnNo, tblNo, column.columnNo);
            }
            tableMapper.fillProcHistTable(temp.tempTblNo, tblNo);
            tableMapper.fillWorkerHistTable(temp.tempTblNo, tblNo);
            tableMapper.moveTempAdvices(temp.tempTblNo, tblNo);
        } else {
            apply(context, temp, columns, originals, now);
        }
        tableMapper.deleteTempColumns(temp.tempTblNo);
        tableMapper.deleteTemp(temp.tempTblNo);
        return tblNo;
    }

    // LR-13의 병합 사전 검사
    private void checkRegistrable(List<ColumnDefRow> columns, Map<Long, ColumnDefRow> originals) {
        List<ColumnDefRow> alive = columns.stream().filter(column -> "N".equals(column.delYn)).toList();
        if (alive.isEmpty()) {
            throw badRequest("컬럼을 하나 이상 입력하세요.");
        }
        for (ColumnDefRow column : alive) {
            if (column.columnEngNm == null) {
                throw badRequest(column.columnNm + " 컬럼의 영문명을 입력하세요.");
            }
            ColumnDefRow original = column.columnNo == null ? null : originals.get(column.columnNo);
            boolean newLink = column.trmNo != null && (original == null || !column.trmNo.equals(original.trmNo));
            boolean unusable = newLink
                    ? TermRow.STAT_UNUSABLE.equals(termMapper.findById(column.trmNo).stdStatCd)
                    : column.nstdCnts != null && column.nstdCnts.contains(UNUSABLE_TERM);
            if (unusable) {
                throw badRequest(column.columnNm + " 용어가 사용 불가 상태여서 등록할 수 없습니다.");
            }
        }
    }

    private void apply(ViewContext context, TableRow temp, List<ColumnDefRow> columns, Map<Long, ColumnDefRow> originals,
            LocalDateTime now) {
        TableRow table = tableMapper.findTable(temp.tblNo);
        boolean definitionChanged = !Objects.equals(table.tblDefinCnts, temp.tblDefinCnts);
        List<ColumnDefRow> changed = columns.stream()
                .filter(column -> column.columnNo != null && "N".equals(column.delYn)
                        && !same(originals.get(column.columnNo), column))
                .toList();
        boolean addedOrDeleted = columns.stream().anyMatch(column -> column.columnNo == null || "Y".equals(column.delYn));
        // R-T-25: 바꾼 것이 없으면 임시저장만 정리한다
        if (!definitionChanged && !addedOrDeleted && changed.isEmpty()) {
            for (ColumnDefRow column : columns) {
                tableMapper.moveTempColumnAdvices(column.tempColumnNo, temp.tblNo, column.columnNo);
            }
            tableMapper.moveTempAdvices(temp.tempTblNo, temp.tblNo);
            return;
        }
        checkKeys(temp.tblNo, columns, originals);
        if (definitionChanged) {
            tableMapper.insertTableLog(temp.tblNo, "정의", table.tblDefinCnts, context.userNo, now);
        }
        for (ColumnDefRow column : columns) {
            if ("Y".equals(column.delYn)) {
                tableMapper.moveTempColumnAdvices(column.tempColumnNo, temp.tblNo, column.columnNo);
                tableMapper.deleteColumn(column.columnNo, context.userNo, now);
                tableMapper.insertColumnLog(column.columnNo, "삭제", null, context.userNo, now);
                tableMapper.closeColumnAdvices(column.columnNo, context.userNo, now);
            }
        }
        for (ColumnDefRow column : changed) {
            ColumnDefRow before = originals.get(column.columnNo);
            if (!before.columnNm.equals(column.columnNm) || !Objects.equals(before.columnEngNm, column.columnEngNm)) {
                tableMapper.parkColumn(column.columnNo);
            }
        }
        for (ColumnDefRow column : changed) {
            log(context, originals.get(column.columnNo), column, now);
            tableMapper.updateColumn(column, context.userNo, now);
        }
        for (ColumnDefRow column : columns) {
            if ("Y".equals(column.delYn)) {
                continue;
            }
            if (column.columnNo == null) {
                tableMapper.insertColumn(temp.tblNo, column, context.userNo, now);
                tableMapper.insertColumnLog(column.columnNo, "추가", null, context.userNo, now);
            }
            tableMapper.moveTempColumnAdvices(column.tempColumnNo, temp.tblNo, column.columnNo);
        }
        tableMapper.moveTempAdvices(temp.tempTblNo, temp.tblNo);
        tableMapper.updateTable(temp.tblNo, temp.tblDefinCnts, context.userNo, now);
    }

    private void checkKeys(Long tblNo, List<ColumnDefRow> columns, Map<Long, ColumnDefRow> originals) {
        List<KeyUsageRow> usages = keyMapper.findUsages(tblNo);
        for (ColumnDefRow column : columns) {
            ColumnDefRow before = column.columnNo == null ? null : originals.get(column.columnNo);
            if (before == null) {
                continue;
            }
            boolean typeChanged = !Objects.equals(before.dataTypeCd, column.dataTypeCd)
                    || !Objects.equals(before.dataLenth, column.dataLenth)
                    || !Objects.equals(before.dataScale, column.dataScale);
            String reason = TableKeyService.blockReason(usages, column.columnNo, before.columnNm,
                    "Y".equals(column.delYn), typeChanged, !"Y".equals(before.nnYn) && "Y".equals(column.nnYn));
            if (reason != null) {
                throw conflict(reason);
            }
        }
        Set<Long> before = originals.values().stream().filter(column -> "Y".equals(column.pkYn))
                .map(column -> column.columnNo).collect(Collectors.toSet());
        // 새 컬럼은 아직 번호가 없어 겹치지 않는 음수로 둔다
        Set<Long> after = columns.stream().filter(column -> "N".equals(column.delYn) && "Y".equals(column.pkYn))
                .map(column -> column.columnNo == null ? Long.valueOf(-column.columnSeqno) : column.columnNo)
                .collect(Collectors.toSet());
        String reason = keyService.primaryKeyReason(tblNo, before, after);
        if (reason != null) {
            throw conflict(reason);
        }
    }

    private static boolean same(ColumnDefRow before, ColumnDefRow after) {
        return Objects.equals(before.columnSeqno, after.columnSeqno) && before.columnNm.equals(after.columnNm)
                && Objects.equals(before.columnEngNm, after.columnEngNm) && Objects.equals(before.trmNo, after.trmNo)
                && Objects.equals(before.domainNo, after.domainNo)
                && Objects.equals(before.dataTypeCd, after.dataTypeCd) && Objects.equals(before.dataLenth, after.dataLenth)
                && Objects.equals(before.dataScale, after.dataScale) && Objects.equals(before.pkYn, after.pkYn)
                && Objects.equals(before.nnYn, after.nnYn) && Objects.equals(before.baseValCnts, after.baseValCnts)
                && Objects.equals(before.columnDesc, after.columnDesc) && Objects.equals(before.nstdCnts, after.nstdCnts);
    }

    private void log(ViewContext context, ColumnDefRow before, ColumnDefRow after, LocalDateTime now) {
        Long columnNo = before.columnNo;
        log(context, columnNo, "논리명", before.columnNm, after.columnNm, now);
        log(context, columnNo, "영문명", before.columnEngNm, after.columnEngNm, now);
        if (!Objects.equals(before.trmNo, after.trmNo)) {
            tableMapper.insertColumnLog(columnNo, "용어", before.trmNm, context.userNo, now);
        }
        if (!Objects.equals(before.domainNo, after.domainNo)) {
            tableMapper.insertColumnLog(columnNo, "도메인", before.domainNm, context.userNo, now);
        }
        log(context, columnNo, "타입", type(before), type(after), now);
        log(context, columnNo, "PK", before.pkYn, after.pkYn, now);
        log(context, columnNo, "NOT NULL", before.nnYn, after.nnYn, now);
        log(context, columnNo, "기본값", before.baseValCnts, after.baseValCnts, now);
        log(context, columnNo, "설명", before.columnDesc, after.columnDesc, now);
    }

    private static String type(ColumnDefRow column) {
        return StdDomainRow.format(column.dataTypeNm, column.dataLenth, column.dataScale);
    }

    private void log(ViewContext context, Long columnNo, String item, String before, String after, LocalDateTime now) {
        if (!Objects.equals(before, after)) {
            tableMapper.insertColumnLog(columnNo, item, before, context.userNo, now);
        }
    }

    private static String required(String value, int max, String message) {
        if (value.isEmpty() || value.length() > max) {
            throw badRequest(message);
        }
        return value;
    }

    private static String optional(String raw, int max, String message) {
        String value = raw == null ? "" : raw.strip();
        if (value.length() > max) {
            throw badRequest(message);
        }
        return value.isEmpty() ? null : value;
    }

    private static String upper(String raw, int max, String message) {
        String value = NamePolicy.normalize(raw);
        if (value.length() > max) {
            throw badRequest(message);
        }
        return value.isEmpty() ? null : value;
    }
}

package dadic.advice.service;

import static dadic.dictionary.service.StandardRules.likeKey;
import static dadic.dictionary.service.StandardRules.pageSize;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import dadic.advice.mapper.AdviceMapper;
import dadic.advice.row.AdviceCondition;
import dadic.advice.row.AdviceRow;
import dadic.advice.row.AdviceTargetRow;
import dadic.common.DatePolicy;
import dadic.common.security.Access;
import dadic.common.security.ViewContext;
import dadic.user.mapper.SystemMapper;

/** 권고의 조회, 작성, 처리(04-3 1~4절) */
@Service
public class AdviceService {

    public record AdviceItem(Long adviceNo, String coId, String coNm, String systemNm, Long tableNo, Long draftNo,
            String tableNm, String columnNm, String kind, String content, String status, String finishKind,
            String writerNm, String writtenAt, String processorNm, String processStartedAt, String finisherNm,
            String finishedAt) {
    }

    public record AdvicePage(List<AdviceItem> items, int total, int page, int size) {
    }

    /** 대상은 네 번호 중 하나만 받는다. 시스템·테이블·이름은 서버가 대상 행에서 채운다(RC-11~14) */
    public record AdviceForm(Long tableNo, Long columnNo, Long draftNo, Long draftColumnNo, String kind, String content) {
    }

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final Set<String> STATUSES = Set.of("UNCHECKED", "IN_PROGRESS", "DONE");
    private static final String MISSING = "없는 권고입니다.";
    private static final String MISSING_TARGET = "대상이 없습니다.";
    private static final int CARD_SIZE = 5;
    private static final int MAX_BATCH = 100;

    private final AdviceMapper adviceMapper;
    private final SystemMapper systemMapper;
    private final Clock clock;

    public AdviceService(AdviceMapper adviceMapper, SystemMapper systemMapper, Clock clock) {
        this.adviceMapper = adviceMapper;
        this.systemMapper = systemMapper;
        this.clock = clock;
    }

    /** 포털 카드: 유효한 소속의 모든 회사에서 완료하지 않은 권고 */
    @Transactional(readOnly = true)
    public AdvicePage card(ViewContext context) {
        AdviceCondition condition = condition(context, null);
        condition.openOnly = true;
        condition.limit = CARD_SIZE;
        return new AdvicePage(items(condition), adviceMapper.countList(condition), 1, CARD_SIZE);
    }

    /** coId가 없으면 유효한 소속의 모든 회사 */
    @Transactional(readOnly = true)
    public AdvicePage list(ViewContext context, String coId, Long tblNo, Long tempTblNo, String tableName, String status,
            int page, int size) {
        if (coId != null) {
            requireMember(context, coId);
        }
        AdviceCondition condition = condition(context, coId);
        condition.tblNo = tblNo;
        condition.tempTblNo = tempTblNo;
        condition.tableName = likeKey(tableName);
        condition.status = status == null || status.isBlank() ? null : status;
        if (condition.status != null && !STATUSES.contains(condition.status)) {
            throw badRequest("상태를 확인하세요.");
        }
        condition.limit = pageSize(size);
        int pageNo = Math.max(1, page);
        condition.offset = (long) (pageNo - 1) * condition.limit;
        return new AdvicePage(items(condition), adviceMapper.countList(condition), pageNo, condition.limit);
    }

    @Transactional(readOnly = true)
    public AdviceItem detail(ViewContext context, String coId, Long recmNo) {
        requireMember(context, coId);
        return found(context, coId, recmNo);
    }

    @Transactional
    public void create(ViewContext context, String coId, List<AdviceForm> forms) {
        requireWorkCompany(context, coId);
        Access.requireApprover(context);
        if (forms == null || forms.isEmpty() || forms.size() > MAX_BATCH || forms.stream().anyMatch(Objects::isNull)) {
            throw badRequest("권고는 한 번에 1건에서 " + MAX_BATCH + "건까지 저장합니다.");
        }
        // 테이블을 바꾸는 처리는 모두 대상 시스템 행을 먼저 잠그므로, 같은 잠금으로 작성 중 삭제를 막는다
        Set<Long> sysNos = new TreeSet<>();
        for (int i = 0; i < forms.size(); i++) {
            sysNos.add(target(coId, forms.get(i), i).sysNo);
        }
        for (Long sysNo : sysNos) {
            if (systemMapper.lockById(sysNo) == null) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, MISSING_TARGET);
            }
        }
        LocalDateTime now = LocalDateTime.now(clock);
        List<AdviceTargetRow> targets = new ArrayList<>();
        for (int i = 0; i < forms.size(); i++) {
            targets.add(target(coId, forms.get(i), i));
        }
        for (int i = 0; i < forms.size(); i++) {
            adviceMapper.insertAdvice(targets.get(i), forms.get(i).kind(), forms.get(i).content().strip(), context.userNo, now);
        }
    }

    @Transactional
    public void changeStatus(ViewContext context, String coId, Long recmNo, String status) {
        requireWorkCompany(context, coId);
        if (!"IN_PROGRESS".equals(status) && !"DONE".equals(status)) {
            throw badRequest("상태를 확인하세요.");
        }
        found(context, coId, recmNo);
        LocalDateTime now = LocalDateTime.now(clock);
        int changed = "DONE".equals(status) ? adviceMapper.finishAdvice(recmNo, context.userNo, now)
                : adviceMapper.startAdvice(recmNo, context.userNo, now);
        if (changed == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 처리되었습니다.");
        }
    }

    private AdviceItem found(ViewContext context, String coId, Long recmNo) {
        AdviceCondition condition = condition(context, coId);
        condition.recmNo = recmNo;
        condition.limit = 1;
        return items(condition).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, MISSING));
    }

    private AdviceTargetRow target(String coId, AdviceForm form, int index) {
        String prefix = (index + 1) + "번째 권고: ";
        long chosen = Stream.of(form.tableNo(), form.columnNo(), form.draftNo(), form.draftColumnNo())
                .filter(Objects::nonNull).count();
        if (chosen != 1) {
            throw badRequest(prefix + "대상을 하나만 선택하세요.");
        }
        boolean column = form.columnNo() != null || form.draftColumnNo() != null;
        if (!(column ? "COLUMN" : "TABLE").equals(form.kind())) {
            throw badRequest(prefix + "종류와 대상이 맞지 않습니다.");
        }
        String content = form.content() == null ? "" : form.content().strip();
        if (content.isEmpty() || content.length() > 4000) {
            throw badRequest(prefix + "내용은 1자 이상 4000자 이하로 입력하세요.");
        }
        AdviceTargetRow target;
        if (form.tableNo() != null) {
            target = adviceMapper.findTableTarget(form.tableNo());
        } else if (form.columnNo() != null) {
            target = adviceMapper.findColumnTarget(form.columnNo());
        } else if (form.draftNo() != null) {
            target = adviceMapper.findTempTarget(form.draftNo());
        } else {
            target = adviceMapper.findTempColumnTarget(form.draftColumnNo());
            // 수정본에 있어도 원본이 있는 컬럼은 등록 컬럼이 대상이다
            if (target != null && target.columnNo != null) {
                target = adviceMapper.findColumnTarget(target.columnNo);
            }
        }
        if (target == null || !target.coId.equals(coId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, prefix + MISSING_TARGET);
        }
        if ("Y".equals(target.delYn)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, prefix + MISSING_TARGET);
        }
        return target;
    }

    private AdviceCondition condition(ViewContext context, String coId) {
        AdviceCondition condition = new AdviceCondition();
        condition.userNo = context.userNo;
        condition.admin = Access.isAdmin(context);
        condition.today = DatePolicy.today(clock);
        condition.coId = coId;
        return condition;
    }

    private List<AdviceItem> items(AdviceCondition condition) {
        return adviceMapper.findList(condition).stream().map(AdviceService::item).toList();
    }

    private static AdviceItem item(AdviceRow row) {
        return new AdviceItem(row.recmNo, row.coId, row.coNm, row.sysNm, row.tblNo,
                row.tblNo == null ? row.tempTblNo : null, row.sbjTblNm, row.sbjColumnNm, row.recmKindCd, row.recmCnts,
                row.recmStatCd, row.finSpCd, row.wrtUserNm, row.wrtDttm.format(DATE), row.procUserNm,
                minute(row.procBeginDttm), row.finUserNm, minute(row.finDttm));
    }

    private static String minute(LocalDateTime value) {
        return value == null ? null : value.format(MINUTE);
    }

    private static void requireMember(ViewContext context, String coId) {
        if (context == null || context.companies.stream().noneMatch(c -> c.coId.equals(coId))) {
            throw Access.forbidden();
        }
    }

    // R-T-20: 작성과 처리는 작업 회사의 것만 받는다
    private static void requireWorkCompany(ViewContext context, String coId) {
        requireMember(context, coId);
        if (!coId.equals(context.workCoId)) {
            throw Access.forbidden();
        }
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}

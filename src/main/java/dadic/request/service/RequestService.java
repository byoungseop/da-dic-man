package dadic.request.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import dadic.common.DatePolicy;
import dadic.common.security.Access;
import dadic.common.security.ViewContext;
import dadic.request.mapper.RequestMapper;
import dadic.request.row.RequestQuery;
import dadic.request.row.RequestRow;
import dadic.request.service.StandardRequestService.Line;
import dadic.request.service.StandardRequestService.Resubmit;
import dadic.user.mapper.BelonMapper;
import dadic.user.mapper.UserMapper;
import dadic.user.row.BelonRow;
import dadic.user.row.UserRow;

/** 신청의 목록, 상세, 승인·반려, 취소(04-3 권고결재 5~7절) */
@Service
public class RequestService {

    public static final int PAGE_SIZE = 20;
    private static final List<Integer> PAGE_SIZES = List.of(5, 20, 50, 100, 200, 500);
    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final String STATUS_APPROVE = "APPROVED";
    private static final String STATUS_REJECT = "REJECTED";

    public record RequestView(Long rqtNo, String coId, String coNm, String kind, String status, String userId,
            String userNm, String requestedAt, String processorNm, String processedAt, String reason, String roleCd,
            String beginDt, String endDt, String giveRoleCd, String giveBeginDt, String giveEndDt, boolean canApprove,
            String targetNm, boolean bundle, String requestReason, boolean canCancel, List<Line> lines,
            Resubmit resubmit) {
    }

    public record Bulk(List<Long> rqtNos, String status, String reason) {
    }

    /** view는 mine 또는 approval. card는 포털 카드처럼 기간 조건 없이 대기를 먼저 보여 준다 */
    public record Search(String view, String coId, String basis, String from, String to, String status, String category,
            boolean card, int page, int size) {
    }

    public record Page(List<RequestView> items, int total, int page, int size) {
    }

    public record Decision(String status, String roleCd, String beginDt, String endDt, String reason) {
    }

    private final RequestMapper requestMapper;
    private final UserMapper userMapper;
    private final BelonMapper belonMapper;
    private final StandardRequestService standardService;
    private final Clock clock;

    public RequestService(RequestMapper requestMapper, UserMapper userMapper, BelonMapper belonMapper,
            StandardRequestService standardService, Clock clock) {
        this.standardService = standardService;
        this.requestMapper = requestMapper;
        this.userMapper = userMapper;
        this.belonMapper = belonMapper;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page list(ViewContext context, Search search) {
        RequestQuery query = new RequestQuery();
        query.mine = "mine".equals(search.view());
        if (!query.mine) {
            if (!"approval".equals(search.view())) {
                throw badRequest("지원하지 않는 보기입니다.");
            }
            Access.requireApprover(context);
            if (!Access.isAdmin(context) && blankToNull(search.coId()) != null && !search.coId().equals(context.workCoId)) {
                throw Access.forbidden();
            }
            query.coId = blankToNull(search.coId());
        }
        query.userNo = context.userNo;
        query.workCoId = context.workCoId;
        query.admin = Access.isAdmin(context);
        query.card = search.card();
        query.status = blankToNull(search.status());
        List<String> statuses = query.mine ? List.of("WAIT", "APPROVED", "REJECTED", "CANCELED")
                : List.of("WAIT", "APPROVED", "REJECTED");
        if (query.status != null && !statuses.contains(query.status)) {
            throw badRequest("상태가 올바르지 않습니다.");
        }
        query.category = blankToNull(search.category());
        if (query.category != null && !List.of("STANDARD", "USER").contains(query.category)) {
            throw badRequest("종류가 올바르지 않습니다.");
        }
        query.basis = "handled".equals(search.basis()) ? "handled" : "requested";
        if (query.card) {
            // 내 승인 카드는 대기 건만 보여 준다
            if (!query.mine) {
                query.status = RequestRow.STAT_WAIT;
            }
        } else {
            LocalDate today = LocalDate.now(clock);
            LocalDate from = parseDate(search.from(), today.minusDays(6));
            LocalDate to = parseDate(search.to(), today);
            if (from.isAfter(to)) {
                throw badRequest("조회 기간의 시작일이 종료일보다 늦습니다.");
            }
            query.from = from.atStartOfDay();
            query.to = to.plusDays(1).atStartOfDay();
        }
        int pageSize = PAGE_SIZES.contains(search.size()) ? search.size() : PAGE_SIZE;
        int pageNo = Math.max(search.page(), 1);
        query.limit = pageSize;
        query.offset = (long) (pageNo - 1) * pageSize;
        List<RequestView> items = requestMapper.search(query).stream()
                .map(row -> view(context, row))
                .toList();
        return new Page(items, requestMapper.count(query), pageNo, pageSize);
    }

    /** 신청자 본인이나 승인할 수 있는 사용자만 본다. 그 밖에는 없는 것으로 안내한다 */
    @Transactional(readOnly = true)
    public RequestView detail(ViewContext context, Long rqtNo) {
        RequestRow request = requestMapper.findDetail(rqtNo);
        if (request == null || !canSee(context, request)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "없는 신청입니다.");
        }
        boolean standard = !isBelonKind(request.rqtKindCd);
        boolean again = standard && RequestRow.STAT_REJECTED.equals(request.rqtStatCd)
                && context.userNo.equals(request.rqtUserNo) && request.coId.equals(context.workCoId);
        return view(context, request, standard ? standardService.lines(request) : null,
                again ? standardService.resubmit(request) : null);
    }

    /** 일괄 처리 대상을 신청일이 오래된 순으로. 건마다 별도 트랜잭션이어야 해서 반복은 호출한 쪽이 한다 */
    @Transactional(readOnly = true)
    public List<Long> bulkOrder(ViewContext context, Bulk bulk) {
        Access.requireApprover(context);
        if (bulk.rqtNos() == null || bulk.rqtNos().isEmpty() || bulk.rqtNos().size() > 500
                || bulk.rqtNos().stream().anyMatch(Objects::isNull)) {
            throw badRequest("처리할 신청을 500건까지 선택하세요.");
        }
        if (!STATUS_APPROVE.equals(bulk.status()) && !STATUS_REJECT.equals(bulk.status())) {
            throw badRequest("승인 또는 반려만 처리할 수 있습니다.");
        }
        if (STATUS_REJECT.equals(bulk.status())) {
            requireReason(bulk.reason());
        }
        return requestMapper.orderByRequested(bulk.rqtNos());
    }

    @Transactional
    public void decideStandard(ViewContext context, Long rqtNo, Decision decision) {
        RequestRow request = requestMapper.findDetail(rqtNo);
        if (request != null && isBelonKind(request.rqtKindCd)) {
            throw badRequest("표준 신청만 일괄 처리할 수 있습니다.");
        }
        decide(context, rqtNo, decision);
    }

    private boolean canSee(ViewContext context, RequestRow request) {
        if (context.userNo.equals(request.rqtUserNo)) {
            return true;
        }
        if (!isBelonKind(request.rqtKindCd)) {
            return Access.isApprover(context) && request.coId.equals(context.workCoId);
        }
        return Access.isAdmin(context) || (Access.canManage(context, request.coId) && "USER".equals(request.roleCd));
    }

    @Transactional
    public RequestView cancel(ViewContext context, Long rqtNo) {
        RequestRow request = requestMapper.lockDetail(rqtNo);
        if (request == null || !context.userNo.equals(request.rqtUserNo)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "없는 신청입니다.");
        }
        if (!RequestRow.STAT_WAIT.equals(request.rqtStatCd)) {
            throw conflict("이미 처리된 신청입니다. 목록을 다시 불러오세요.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        requestMapper.markProcessed(rqtNo, RequestRow.STAT_CANCELED, context.userNo, now, null);
        standardService.discardCreated(request, context.userNo, now);
        return view(context, requestMapper.findDetail(rqtNo));
    }

    @Transactional
    public RequestView decide(ViewContext context, Long rqtNo, Decision decision) {
        Access.requireApprover(context);
        RequestRow request = requestMapper.lockDetail(rqtNo);
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "없는 신청입니다.");
        }
        boolean standard = !isBelonKind(request.rqtKindCd);
        if (standard ? !canProcessStandard(context, request) : !canProcess(context, request)) {
            throw Access.forbidden();
        }
        if (!RequestRow.STAT_WAIT.equals(request.rqtStatCd)) {
            throw conflict("이미 처리된 신청입니다. 목록을 다시 불러오세요.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        if (STATUS_REJECT.equals(decision.status())) {
            reject(context, request, decision.reason(), now);
        } else if (STATUS_APPROVE.equals(decision.status())) {
            if (standard) {
                requestMapper.markProcessed(rqtNo, RequestRow.STAT_APPROVED, context.userNo, now, null);
                standardService.apply(context, request);
            } else {
                approve(context, request, decision, now);
            }
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "승인 또는 반려만 처리할 수 있습니다.");
        }
        return view(context, requestMapper.findDetail(rqtNo));
    }

    /** 표준 신청은 그 회사를 작업 회사로 둔 APPROVER 이상이 처리한다. APPROVER는 본인 신청을 처리하지 못한다 */
    private boolean canProcessStandard(ViewContext context, RequestRow request) {
        return Access.isApprover(context) && request.coId.equals(context.workCoId)
                && (Access.isAdmin(context) || !context.userNo.equals(request.rqtUserNo));
    }

    private void reject(ViewContext context, RequestRow request, String reason, LocalDateTime now) {
        String text = requireReason(reason);
        if (RequestRow.KIND_SIGNUP.equals(request.rqtKindCd) && request.rqtUserNo != null) {
            UserRow user = userMapper.lockByNo(request.rqtUserNo);
            if (user != null && UserRow.STAT_PENDING.equals(user.userStatCd)) {
                userMapper.reject(user.userNo, context.userNo, now);
            }
        }
        requestMapper.markProcessed(request.rqtNo, RequestRow.STAT_REJECTED, context.userNo, now, text);
        standardService.discardCreated(request, context.userNo, now);
    }

    private String requireReason(String reason) {
        String text = reason == null ? "" : reason.trim();
        if (text.isEmpty() || text.length() > 500) {
            throw badRequest("반려 사유를 500자 이내로 입력하세요.");
        }
        return text;
    }

    private void approve(ViewContext context, RequestRow request, Decision decision, LocalDateTime now) {
        if (request.rqtUserNo == null) {
            throw conflict("신청한 사용자가 없어 처리할 수 없습니다.");
        }
        UserRow user = userMapper.lockByNo(request.rqtUserNo);
        if (user == null) {
            throw conflict("신청한 사용자가 없어 처리할 수 없습니다.");
        }
        String today = DatePolicy.today(clock);
        String role;
        String begin;
        String end = DatePolicy.fromIso(decision.endDt());
        if (end == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "종료일을 입력하세요.");
        }
        if (end.compareTo(today) < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "종료일은 오늘 이후여야 합니다.");
        }

        if (RequestRow.KIND_EXTEND.equals(request.rqtKindCd)) {
            requireActive(user);
            BelonRow belon = request.belonNo == null ? null : belonMapper.lockById(request.belonNo);
            if (belon == null || !belon.userNo.equals(user.userNo) || "Y".equals(belon.relesYn)) {
                throw conflict("연결이 해제되어 기간을 연장할 수 없습니다.");
            }
            if (end.compareTo(belon.endDt) <= 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "종료일은 현재 종료일보다 뒤여야 합니다.");
            }
            role = belon.roleCd;
            begin = belon.beginDt;
            belonMapper.updateEnd(belon.belonNo, end, context.userNo, now);
            belonMapper.insertHist(belon.belonNo, request.rqtNo, now);
        } else {
            role = decision.roleCd();
            if (!"USER".equals(role) && !(Access.isAdmin(context) && "APPROVER".equals(role))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "부여할 롤을 선택하세요.");
            }
            begin = DatePolicy.fromIso(decision.beginDt());
            if (begin == null || begin.compareTo(end) > 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "시작일은 종료일보다 늦을 수 없습니다.");
            }
            if (RequestRow.KIND_SIGNUP.equals(request.rqtKindCd)) {
                if (!UserRow.STAT_PENDING.equals(user.userStatCd)) {
                    throw conflict("승인 대기 중인 계정이 아니라 처리할 수 없습니다.");
                }
                userMapper.activate(user.userNo, context.userNo, now);
            } else {
                requireActive(user);
                if (belonMapper.findUnreleased(user.userNo, request.coId) != null) {
                    throw conflict("이미 그 회사에 소속되어 있어 처리할 수 없습니다.");
                }
            }
            BelonRow belon = new BelonRow();
            belon.userNo = user.userNo;
            belon.coId = request.coId;
            belon.roleCd = role;
            belon.beginDt = begin;
            belon.endDt = end;
            try {
                belonMapper.insertBelon(belon, context.userNo, now);
            } catch (DuplicateKeyException e) {
                throw conflict("이미 그 회사에 소속되어 있어 처리할 수 없습니다.");
            }
            belonMapper.insertHist(belon.belonNo, request.rqtNo, now);
        }
        requestMapper.saveGrant(request.rqtNo, role, begin, end);
        requestMapper.markProcessed(request.rqtNo, RequestRow.STAT_APPROVED, context.userNo, now, null);
    }

    /** ADMIN은 모든 회사, APPROVER는 작업 회사의 USER 롤 신청만. APPROVER는 본인 신청을 처리하지 못한다(R-M-26, R-U-26) */
    boolean canProcess(ViewContext context, RequestRow request) {
        if (Access.isAdmin(context)) {
            return true;
        }
        return Access.canManage(context, request.coId) && "USER".equals(request.roleCd)
                && !context.userNo.equals(request.rqtUserNo);
    }

    private void requireActive(UserRow user) {
        if (!UserRow.STAT_ACTIVE.equals(user.userStatCd)) {
            throw conflict("사용 중인 계정이 아니라 처리할 수 없습니다.");
        }
    }

    private static boolean isBelonKind(String kind) {
        return RequestRow.KIND_SIGNUP.equals(kind) || RequestRow.KIND_CO_ADD.equals(kind)
                || RequestRow.KIND_EXTEND.equals(kind);
    }

    private RequestView view(ViewContext context, RequestRow row) {
        return view(context, row, null, null);
    }

    private RequestView view(ViewContext context, RequestRow row, List<Line> lines, Resubmit resubmit) {
        boolean waiting = RequestRow.STAT_WAIT.equals(row.rqtStatCd);
        boolean canApprove = waiting && (isBelonKind(row.rqtKindCd)
                ? Access.isApprover(context) && canProcess(context, row)
                : canProcessStandard(context, row));
        return new RequestView(row.rqtNo, row.coId, row.coNm, row.rqtKindCd, row.rqtStatCd, row.rqtUserId,
                row.rqtUserNm, row.rqtDttm.format(MINUTE), row.procUserNm,
                row.procDttm == null ? null : row.procDttm.format(MINUTE), row.rfsResnCnts, row.roleCd,
                iso(row.beginDt), iso(row.endDt), row.giveRoleCd, iso(row.giveBeginDt), iso(row.giveEndDt),
                canApprove, row.targetNm, row.bundle, row.rqtResnCnts, waiting && context.userNo.equals(row.rqtUserNo),
                lines, resubmit);
    }

    private static String iso(String ymd) {
        return ymd == null ? null : DatePolicy.toIso(ymd);
    }

    private static LocalDate parseDate(String value, LocalDate fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        String ymd = DatePolicy.fromIso(value);
        if (ymd == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "조회 기간 형식이 올바르지 않습니다.");
        }
        return LocalDate.parse(value.trim());
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}

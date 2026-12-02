package dadic.request;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import dadic.common.DatePolicy;
import dadic.common.security.Access;
import dadic.common.security.ViewContext;
import dadic.user.BelonMapper;
import dadic.user.BelonRow;
import dadic.user.UserMapper;
import dadic.user.UserRow;

/** 가입, 회사 추가, 기간 연장 신청의 목록과 승인·반려(04-3 권고결재 5, 6.2절) */
@Service
public class RequestService {

    public static final int PAGE_SIZE = 20;
    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final String STATUS_APPROVE = "APPROVED";
    private static final String STATUS_REJECT = "REJECTED";

    public record RequestView(Long rqtNo, String coId, String coNm, String kind, String status, String userId,
            String userNm, String requestedAt, String processorNm, String processedAt, String reason, String roleCd,
            String beginDt, String endDt, String giveRoleCd, String giveBeginDt, String giveEndDt, boolean canApprove) {
    }

    public record Page(List<RequestView> items, int total, int page, int size) {
    }

    public record Decision(String status, String roleCd, String beginDt, String endDt, String reason) {
    }

    private final RequestMapper requestMapper;
    private final UserMapper userMapper;
    private final BelonMapper belonMapper;
    private final Clock clock;

    public RequestService(RequestMapper requestMapper, UserMapper userMapper, BelonMapper belonMapper, Clock clock) {
        this.requestMapper = requestMapper;
        this.userMapper = userMapper;
        this.belonMapper = belonMapper;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page approvals(ViewContext context, String coId, String basis, String from, String to, String status,
            int page) {
        Access.requireApprover(context);
        boolean admin = Access.isAdmin(context);
        String scope = admin ? blankToNull(coId) : context.workCoId;
        if (!admin && coId != null && !coId.isBlank() && !coId.equals(context.workCoId)) {
            throw Access.forbidden();
        }
        String statusFilter = blankToNull(status);
        if (statusFilter != null && !List.of("WAIT", "APPROVED", "REJECTED").contains(statusFilter)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "상태가 올바르지 않습니다.");
        }
        String basisValue = "handled".equals(basis) ? "handled" : "requested";
        LocalDate today = LocalDate.now(clock);
        LocalDate fromDate = parseDate(from, today.minusDays(6));
        LocalDate toDate = parseDate(to, today);
        if (fromDate.isAfter(toDate)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "조회 기간의 시작일이 종료일보다 늦습니다.");
        }
        LocalDateTime fromAt = fromDate.atStartOfDay();
        LocalDateTime toAt = toDate.plusDays(1).atStartOfDay();
        int pageNo = Math.max(page, 1);
        boolean userRoleOnly = !admin;
        int total = requestMapper.count(scope, userRoleOnly, basisValue, fromAt, toAt, statusFilter);
        List<RequestView> items = new ArrayList<>();
        for (RequestRow row : requestMapper.search(scope, userRoleOnly, basisValue, fromAt, toAt, statusFilter,
                PAGE_SIZE, (pageNo - 1) * PAGE_SIZE)) {
            items.add(view(row, canProcess(context, row)));
        }
        return new Page(items, total, pageNo, PAGE_SIZE);
    }

    @Transactional
    public RequestView decide(ViewContext context, Long rqtNo, Decision decision) {
        Access.requireApprover(context);
        RequestRow request = requestMapper.lockDetail(rqtNo);
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "없는 신청입니다.");
        }
        if (!isBelonKind(request.rqtKindCd)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "이 화면에서 처리할 수 없는 신청입니다.");
        }
        if (!canProcess(context, request)) {
            throw Access.forbidden();
        }
        if (!RequestRow.STAT_WAIT.equals(request.rqtStatCd)) {
            throw conflict("이미 처리된 신청입니다. 목록을 다시 불러오세요.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        if (STATUS_REJECT.equals(decision.status())) {
            reject(context, request, decision.reason(), now);
        } else if (STATUS_APPROVE.equals(decision.status())) {
            approve(context, request, decision, now);
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "승인 또는 반려만 처리할 수 있습니다.");
        }
        return view(requestMapper.findDetail(rqtNo), false);
    }

    private void reject(ViewContext context, RequestRow request, String reason, LocalDateTime now) {
        String text = reason == null ? "" : reason.trim();
        if (text.isEmpty() || text.length() > 500) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "반려 사유를 500자 이내로 입력하세요.");
        }
        if (RequestRow.KIND_SIGNUP.equals(request.rqtKindCd) && request.rqtUserNo != null) {
            UserRow user = userMapper.lockByNo(request.rqtUserNo);
            if (user != null && UserRow.STAT_PENDING.equals(user.userStatCd)) {
                userMapper.reject(user.userNo, context.userNo, now);
            }
        }
        requestMapper.markProcessed(request.rqtNo, RequestRow.STAT_REJECTED, context.userNo, now, text);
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

    private RequestView view(RequestRow row, boolean canApprove) {
        return new RequestView(row.rqtNo, row.coId, row.coNm, row.rqtKindCd, row.rqtStatCd, row.rqtUserId,
                row.rqtUserNm, row.rqtDttm.format(MINUTE), row.procUserNm,
                row.procDttm == null ? null : row.procDttm.format(MINUTE), row.rfsResnCnts, row.roleCd,
                iso(row.beginDt), iso(row.endDt), row.giveRoleCd, iso(row.giveBeginDt), iso(row.giveEndDt),
                canApprove && RequestRow.STAT_WAIT.equals(row.rqtStatCd));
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

    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}

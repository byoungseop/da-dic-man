package dadic.dictionary.service;

import java.time.LocalDateTime;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import dadic.common.security.Access;
import dadic.common.security.ViewContext;
import dadic.request.row.RequestRow;

public final class StandardRules {

    static final String STALE = "다른 사용자가 먼저 수정했습니다. 다시 열어 주세요.";

    private static final Set<Integer> PAGE_SIZES = Set.of(20, 50, 100, 200, 500);

    private StandardRules() {
    }

    public static int pageSize(int size) {
        return PAGE_SIZES.contains(size) ? size : 20;
    }

    static void requireMember(ViewContext context, String coId) {
        if (context == null || context.companies.stream().noneMatch(c -> c.coId.equals(coId))) {
            throw Access.forbidden();
        }
    }

    // USER의 신청은 다음 단계에서 만들며, 그때까지 쓰기는 작업 회사의 APPROVER 이상만 받는다
    static void requireWriter(ViewContext context, String coId) {
        requireMember(context, coId);
        Access.requireApprover(context);
        if (!coId.equals(context.workCoId)) {
            throw Access.forbidden();
        }
    }

    static final String PENDING_CHANGE = "대기 중인 변경 신청이 있습니다. 처리된 뒤에 다시 시도하세요.";

    // 신청은 롤과 관계없이 작업 회사의 소속이 낸다
    static void requireRequester(ViewContext context, String coId) {
        requireMember(context, coId);
        if (!coId.equals(context.workCoId)) {
            throw Access.forbidden();
        }
    }

    static RequestRow requestHeader(ViewContext context, String coId, String kind, boolean change, String reason,
            LocalDateTime now) {
        RequestRow request = new RequestRow();
        request.coId = coId;
        request.rqtKindCd = kind;
        request.rqtSpCd = change ? RequestRow.SP_CHANGE : RequestRow.SP_REGISTER;
        request.rqtStatCd = RequestRow.STAT_WAIT;
        request.rqtUserNo = context.userNo;
        request.rqtUserId = context.userId;
        request.rqtUserNm = context.userName;
        request.rqtResnCnts = required(reason == null ? "" : reason.strip(), 500, "신청사유를 500자 이하로 입력하세요.");
        request.rqtDttm = now;
        return request;
    }

    public static String likeKey(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return raw.strip().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    static String required(String value, int max, String message) {
        if (value.isEmpty() || value.length() > max) {
            throw badRequest(message);
        }
        return value;
    }

    static String optional(String raw, int max, String message) {
        String value = raw == null ? "" : raw.strip();
        if (value.length() > max) {
            throw badRequest(message);
        }
        return value.isEmpty() ? null : value;
    }

    static String reason(String raw) {
        return required(raw == null ? "" : raw.strip(), 500, "사유는 1자 이상 500자 이하로 입력하세요.");
    }

    static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    static ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }
}

package dadic.common.security;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class Access {

    private Access() {
    }

    public static boolean isAdmin(ViewContext context) {
        return context != null && "ADMIN".equals(context.role);
    }

    public static boolean isApprover(ViewContext context) {
        return context != null && ("ADMIN".equals(context.role) || "APPROVER".equals(context.role));
    }

    /** ADMIN은 모든 회사, APPROVER는 작업 회사만 관리한다 */
    public static boolean canManage(ViewContext context, String coId) {
        if (isAdmin(context)) {
            return true;
        }
        return context != null && "APPROVER".equals(context.role) && coId != null && coId.equals(context.workCoId);
    }

    public static void requireAdmin(ViewContext context) {
        if (!isAdmin(context)) {
            throw forbidden();
        }
    }

    public static void requireApprover(ViewContext context) {
        if (!isApprover(context)) {
            throw forbidden();
        }
    }

    public static void requireManage(ViewContext context, String coId) {
        if (!canManage(context, coId)) {
            throw forbidden();
        }
    }

    public static ResponseStatusException forbidden() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "권한이 없습니다.");
    }
}

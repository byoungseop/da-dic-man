package dadic.schema.service;

import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import dadic.common.security.Access;
import dadic.common.security.ViewContext;
import dadic.dictionary.row.StdDomainRow;
import dadic.dictionary.row.TermRow;

final class SchemaRules {

    static final String NO_TERM = "용어문제";
    static final String UNUSABLE_TERM = "사용 불가 용어";
    static final String TOO_MANY_COLUMNS = "컬럼은 1,000개 이하여야 합니다.";

    private SchemaRules() {
    }

    static void requireMember(ViewContext context, String coId) {
        if (context == null || context.companies.stream().noneMatch(c -> c.coId.equals(coId))) {
            throw Access.forbidden();
        }
    }

    // 테이블은 승인 대상이 아니어서 USER도 직접 바꾼다. 다만 작업 회사의 것만 받는다
    static void requireWriter(ViewContext context, String coId) {
        requireMember(context, coId);
        if (!coId.equals(context.workCoId)) {
            throw Access.forbidden();
        }
    }

    static boolean privileged(ViewContext context, String coId) {
        return Access.isApprover(context) && coId.equals(context.workCoId);
    }

    static String format(TermRow term) {
        return StdDomainRow.format(term.dataTypeNm, term.domainLenth, term.domainScale);
    }

    static boolean sameType(TermRow term, String dataTypeCd, Integer length, Integer scale) {
        return Objects.equals(term.dataTypeCd, dataTypeCd) && Objects.equals(term.domainLenth, length)
                && Objects.equals(term.domainScale, scale);
    }

    // R-T-9: 비표준내용은 화면 값을 믿지 않고 서버가 만든다
    static String nonStandard(TermRow term, String engNm, Long domainNo, String dataTypeCd, Integer length,
            Integer scale) {
        StringBuilder issues = new StringBuilder();
        if (!term.trmEngNm.equals(engNm)) {
            issues.append("물리명문제");
        }
        if (!sameType(term, dataTypeCd, length, scale) || !term.domainNo.equals(domainNo)) {
            issues.append(issues.isEmpty() ? "" : ",").append("타입문제");
        }
        return issues.isEmpty() ? null : issues.toString();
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

package dadic.auth.controller;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import dadic.common.security.SessionKeys;
import dadic.common.security.ViewContext;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@ConditionalOnWebApplication
public class SessionController {

    public record CompanyRequest(String coId) {
    }

    /** 작업 회사 선택. 유효한 소속이 있는 회사만 받는다 */
    @PutMapping("/api/session/company")
    public ResponseEntity<Void> company(@RequestBody CompanyRequest body, HttpServletRequest request) {
        ViewContext context = (ViewContext) request.getAttribute(ViewContext.ATTR);
        if (context == null || body == null || body.coId() == null
                || context.companies.stream().noneMatch(c -> c.coId.equals(body.coId()))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        request.getSession().setAttribute(SessionKeys.WORK_CO, body.coId());
        return ResponseEntity.noContent().build();
    }

    /** 요청이 들어온 것만으로 세션 만료 시간이 연장된다(R-M-17) */
    @PostMapping("/api/session/extensions")
    public ResponseEntity<Void> extend() {
        return ResponseEntity.noContent().build();
    }
}

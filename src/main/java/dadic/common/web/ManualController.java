package dadic.common.web;

import java.util.Map;
import java.util.Set;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

import dadic.common.security.Access;
import dadic.common.security.ViewContext;
import jakarta.servlet.http.HttpServletRequest;

/** 화면별 설명서 PDF. 운영자용은 static에 두지 않고 롤을 확인해 내려준다 */
@Controller
public class ManualController {

    private static final Map<String, String> GROUPS = Map.ofEntries(
            Map.entry("portal", "main"),
            Map.entry("search", "main"),
            Map.entry("words", "dict"),
            Map.entry("domains", "dict"),
            Map.entry("terms", "dict"),
            Map.entry("code-values", "dict"),
            Map.entry("bis-terms", "dict"),
            Map.entry("tables", "table"),
            Map.entry("drafts", "table"),
            Map.entry("advices", "advice"),
            Map.entry("excel-errors", "advice"),
            Map.entry("my-requests", "approval"),
            Map.entry("approvals", "approval"),
            Map.entry("users", "system"),
            Map.entry("companies", "system"),
            Map.entry("profile", "myinfo"));

    private static final Set<String> OPERATOR_ONLY = Set.of("drafts", "approvals", "users", "companies");

    @GetMapping("/manuals/{menu}")
    public ResponseEntity<Resource> manual(@PathVariable("menu") String menu, HttpServletRequest request) {
        boolean operator = Access.isApprover(ViewContext.from(request));
        String group = GROUPS.get(menu);
        if (group == null || (!operator && OPERATOR_ONLY.contains(menu))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        String fileName = menu + "-" + (operator ? "operator" : "user") + ".pdf";
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + fileName + "\"")
                .body(new ClassPathResource("manuals/" + group + "/" + fileName));
    }
}

package dadic.portal;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.server.ResponseStatusException;

import dadic.common.security.ViewContext;
import jakarta.servlet.http.HttpServletRequest;

@Controller
@ConditionalOnWebApplication
public class PortalController {

    @GetMapping("/")
    public String root() {
        return "redirect:/portal";
    }

    /** 1단계에서는 본문 없이 틀만 둔다. 카드는 다음 단계에서 만든다 */
    @GetMapping("/portal")
    public String portal() {
        return "portal/portal";
    }

    @GetMapping("/profile")
    public String profile() {
        return "auth/profile";
    }

    /** 아직 만들지 않은 메뉴. 롤에 허용된 메뉴만 열린다(메뉴롤 확인) */
    @GetMapping({ "/search", "/words", "/domains", "/terms", "/tables", "/drafts", "/advices", "/my-requests",
            "/approvals", "/users", "/companies" })
    public String placeholder(HttpServletRequest request, Model model) {
        ViewContext context = (ViewContext) request.getAttribute(ViewContext.ATTR);
        String path = request.getRequestURI();
        if (context == null || !context.menuPaths.contains(path)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        model.addAttribute("pageTitle", context.menuName(path));
        return "common/placeholder";
    }
}

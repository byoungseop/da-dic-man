package dadic.request.controller;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

import dadic.common.security.Access;
import dadic.common.security.ViewContext;
import jakarta.servlet.http.HttpServletRequest;

@Controller
@ConditionalOnWebApplication
public class RequestPageController {

    @GetMapping("/my-requests")
    public String myRequests(HttpServletRequest request) {
        ViewContext context = ViewContext.from(request);
        if (context == null || !context.menuPaths.contains("/my-requests")) {
            throw Access.forbidden();
        }
        return "request/my-request";
    }

    @GetMapping("/approvals")
    public String approvals(HttpServletRequest request) {
        Access.requireApprover(ViewContext.from(request));
        return "request/approval";
    }
}

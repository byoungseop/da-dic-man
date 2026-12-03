package dadic.schema.controller;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

import dadic.common.security.Access;
import dadic.common.security.ViewContext;
import jakarta.servlet.http.HttpServletRequest;

@Controller
@ConditionalOnWebApplication
public class TablePageController {

    @GetMapping("/tables")
    public String page(HttpServletRequest request) {
        ViewContext context = ViewContext.from(request);
        if (context == null || !context.menuPaths.contains("/tables")) {
            throw Access.forbidden();
        }
        return "schema/table";
    }

    @GetMapping("/drafts")
    public String drafts(HttpServletRequest request) {
        Access.requireApprover(ViewContext.from(request));
        return "schema/draft";
    }
}

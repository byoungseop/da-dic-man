package dadic.dictionary.controller;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

import dadic.common.security.Access;
import dadic.common.security.ViewContext;
import jakarta.servlet.http.HttpServletRequest;

@Controller
@ConditionalOnWebApplication
public class CodeValuePageController {

    @GetMapping("/code-values")
    public String page(HttpServletRequest request) {
        ViewContext context = ViewContext.from(request);
        if (context == null || !context.menuPaths.contains("/code-values")) {
            throw Access.forbidden();
        }
        return "dictionary/code-value";
    }
}

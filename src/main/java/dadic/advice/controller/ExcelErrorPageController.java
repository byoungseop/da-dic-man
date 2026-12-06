package dadic.advice.controller;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

import dadic.common.security.Access;
import dadic.common.security.ViewContext;
import jakarta.servlet.http.HttpServletRequest;

@Controller
@ConditionalOnWebApplication
public class ExcelErrorPageController {

    @GetMapping("/excel-errors")
    public String page(HttpServletRequest request) {
        ViewContext context = ViewContext.from(request);
        if (context == null || !context.menuPaths.contains("/excel-errors")) {
            throw Access.forbidden();
        }
        return "advice/excel-error";
    }
}

package dadic.user.controller;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

import dadic.common.security.Access;
import dadic.common.security.ViewContext;
import jakarta.servlet.http.HttpServletRequest;

@Controller
@ConditionalOnWebApplication
public class CompanyPageController {

    @GetMapping("/companies")
    public String page(HttpServletRequest request) {
        Access.requireApprover(ViewContext.from(request));
        return "user/company";
    }
}

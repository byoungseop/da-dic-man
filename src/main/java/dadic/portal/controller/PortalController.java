package dadic.portal.controller;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@ConditionalOnWebApplication
public class PortalController {

    @GetMapping("/")
    public String root() {
        return "redirect:/portal";
    }

    @GetMapping("/portal")
    public String portal() {
        return "portal/portal";
    }
}

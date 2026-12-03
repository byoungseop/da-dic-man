package dadic.auth.controller;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@ConditionalOnWebApplication
public class SignupController {

    @GetMapping("/signup")
    public String page() {
        return "auth/signup";
    }
}

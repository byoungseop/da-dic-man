package dadic.auth.controller;

import java.util.List;
import java.util.Map;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import dadic.auth.service.SignupService;
import dadic.auth.service.SignupService.CompanyOption;
import dadic.auth.service.SignupService.SignupForm;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@ConditionalOnWebApplication
public class SignupApiController {

    private final SignupService signupService;

    public SignupApiController(SignupService signupService) {
        this.signupService = signupService;
    }

    @GetMapping("/api/signup/companies")
    public List<CompanyOption> companies() {
        return signupService.companies();
    }

    @PostMapping("/api/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> signup(@RequestBody SignupForm form, HttpServletRequest request) {
        signupService.signup(form, request.getSession(), request.getRemoteAddr());
        return Map.of("message", "가입을 요청했습니다. 승인되면 로그인할 수 있습니다.");
    }
}

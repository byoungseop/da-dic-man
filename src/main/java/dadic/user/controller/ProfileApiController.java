package dadic.user.controller;

import java.util.Map;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import dadic.common.security.SessionKeys;
import dadic.common.security.SingleLoginRegistry;
import dadic.common.security.ViewContext;
import dadic.user.service.ProfileService;
import dadic.user.service.ProfileService.CompanyRequestForm;
import dadic.user.service.ProfileService.ExtensionRequestForm;
import dadic.user.service.ProfileService.PasswordForm;
import dadic.user.service.ProfileService.PasswordResult;
import dadic.user.service.ProfileService.ProfileView;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

@RestController
@ConditionalOnWebApplication
public class ProfileApiController {

    private final ProfileService profileService;
    private final SingleLoginRegistry singleLogin;

    public ProfileApiController(ProfileService profileService, SingleLoginRegistry singleLogin) {
        this.profileService = profileService;
        this.singleLogin = singleLogin;
    }

    @GetMapping("/api/profile")
    public ProfileView profile(HttpServletRequest request) {
        return profileService.profile(ViewContext.from(request));
    }

    @PostMapping("/api/profile/company-requests")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> requestCompany(@RequestBody CompanyRequestForm form, HttpServletRequest request) {
        profileService.requestCompany(ViewContext.from(request), form);
        return Map.of("message", "회사 추가를 신청했습니다.");
    }

    @PostMapping("/api/profile/extension-requests")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> requestExtension(@RequestBody ExtensionRequestForm form, HttpServletRequest request) {
        profileService.requestExtension(ViewContext.from(request), form);
        return Map.of("message", "기간 연장을 신청했습니다.");
    }

    @PutMapping("/api/profile/password")
    public ResponseEntity<Map<String, String>> changePassword(@RequestBody PasswordForm form,
            HttpServletRequest request) {
        ViewContext context = ViewContext.from(request);
        PasswordResult result = profileService.changePassword(context, form);
        switch (result.outcome()) {
            case WRONG_CURRENT:
                return ResponseEntity.badRequest().body(Map.of("message", "현재 비밀번호가 올바르지 않습니다."));
            case LOCKED:
                request.getSession().invalidate();
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "비밀번호를 5회 틀려 계정이 잠겼습니다. 관리자에게 문의하세요."));
            default:
                request.changeSessionId();
                HttpSession fresh = request.getSession();
                singleLogin.register(context.userNo, fresh.getId());
                fresh.setAttribute(SessionKeys.PWD_FP, result.newHash());
                return ResponseEntity.ok(Map.of("message", "비밀번호를 변경했습니다."));
        }
    }
}

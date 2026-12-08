package dadic.auth.controller;

import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import dadic.auth.service.LoginResult;
import dadic.auth.service.LoginService;
import dadic.common.security.AppPrincipal;
import dadic.common.security.SessionKeys;
import dadic.common.security.SingleLoginRegistry;
import dadic.user.row.UserRow;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@Controller
@ConditionalOnWebApplication
public class LoginController {

    private final LoginService loginService;
    private final SecurityContextRepository securityContextRepository;
    private final SingleLoginRegistry singleLogin;
    private final CsrfTokenRepository csrfTokenRepository;

    public LoginController(LoginService loginService, SecurityContextRepository securityContextRepository,
            SingleLoginRegistry singleLogin, CsrfTokenRepository csrfTokenRepository) {
        this.loginService = loginService;
        this.securityContextRepository = securityContextRepository;
        this.singleLogin = singleLogin;
        this.csrfTokenRepository = csrfTokenRepository;
    }

    @GetMapping("/login")
    public String page(@RequestParam(required = false) String logout, @RequestParam(required = false) String expired,
            Model model) {
        Authentication current = SecurityContextHolder.getContext().getAuthentication();
        if (current != null && current.getPrincipal() instanceof AppPrincipal) {
            return "redirect:/portal";
        }
        if (logout != null) {
            model.addAttribute("message", "로그아웃되었습니다.");
        } else if (expired != null) {
            model.addAttribute("message", "로그인이 만료되었습니다. 다시 로그인하세요.");
        }
        return "auth/login";
    }

    @PostMapping("/login")
    public String login(@RequestParam(defaultValue = "") String userId, @RequestParam(defaultValue = "") String password,
            @RequestParam(defaultValue = "") String captcha, HttpServletRequest request, HttpServletResponse response,
            RedirectAttributes redirect) {
        HttpSession session = request.getSession();
        LoginResult result = loginService.attempt(userId, password, captcha, session, request.getRemoteAddr());
        if (!result.success()) {
            redirect.addFlashAttribute("message", result.message());
            String keep = userId.trim();
            if (!keep.isEmpty() && keep.length() <= 100) {
                redirect.addFlashAttribute("lastUserId", keep);
            }
            return "redirect:/login";
        }

        UserRow user = result.user();
        request.changeSessionId();
        HttpSession fresh = request.getSession();
        singleLogin.register(user.userNo, fresh.getId());
        fresh.setAttribute(SessionKeys.PWD_FP, user.passwdHashVal);

        AppPrincipal principal = new AppPrincipal(user.userNo, user.userId, user.userNm);
        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(principal, null,
                List.of(new SimpleGrantedAuthority("ROLE_USER")));
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
        new CsrfAuthenticationStrategy(csrfTokenRepository).onAuthentication(authentication, request, response);
        return "redirect:/portal";
    }
}

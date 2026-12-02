package dadic.common.security;

import java.io.IOException;

import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * 로그인한 요청마다 계정 상태, 세션 유효성, 소속을 확인한다.
 * 비밀번호 변경이 필요하거나 유효한 소속이 없으면 프로필 계열만 허용한다(02 공통 구조 3.2).
 */
public class AuthContextFilter extends OncePerRequestFilter {

    private final AuthContextService authContextService;
    private final AuthenticationEntryPoint entryPoint;

    public AuthContextFilter(AuthContextService authContextService, AuthenticationEntryPoint entryPoint) {
        this.authContextService = authContextService;
        this.entryPoint = entryPoint;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/css/") || path.startsWith("/js/") || path.startsWith("/img/")
                || path.equals("/login") || path.equals("/signup") || path.startsWith("/api/signup")
                || path.equals("/api/captcha") || path.equals("/error");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AppPrincipal principal)) {
            chain.doFilter(request, response);
            return;
        }
        HttpSession session = request.getSession(false);
        ViewContext context = session == null ? null
                : authContextService.resolve(principal, session, request.getRequestURI());
        if (context == null) {
            SecurityContextHolder.clearContext();
            if (session != null) {
                session.invalidate();
            }
            entryPoint.commence(request, response, new InsufficientAuthenticationException("세션이 유효하지 않습니다."));
            return;
        }
        request.setAttribute(ViewContext.ATTR, context);

        boolean restricted = context.passwordChangeNeeded || !context.hasValidBelonging();
        if (restricted && !isAllowedWhenRestricted(request.getRequestURI())) {
            if (request.getRequestURI().startsWith("/api/")) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
            } else {
                response.sendRedirect(request.getContextPath() + "/profile");
            }
            return;
        }
        chain.doFilter(request, response);
    }

    private boolean isAllowedWhenRestricted(String path) {
        return path.equals("/profile") || path.startsWith("/api/profile/") || path.startsWith("/api/session/")
                || path.equals("/logout");
    }
}

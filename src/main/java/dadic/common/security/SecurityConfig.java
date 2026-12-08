package dadic.common.security;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.DelegatingAuthenticationEntryPoint;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.security.web.util.matcher.RequestMatcher;

@Configuration
@EnableWebSecurity
@ConditionalOnWebApplication
public class SecurityConfig {

    /** 로그인은 LoginService가 처리한다. 기본 임시 계정(로그에 비밀번호를 찍는 것)이 만들어지지 않게 빈 구현을 둔다 */
    @Bean
    public UserDetailsService noBuiltInUsers() {
        return username -> {
            throw new UsernameNotFoundException("내장 계정은 쓰지 않습니다.");
        };
    }

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public CsrfTokenRepository csrfTokenRepository() {
        return new HttpSessionCsrfTokenRepository();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, SecurityContextRepository repository,
            AuthContextService authContextService, CsrfTokenRepository csrfTokenRepository) throws Exception {
        RequestMatcher api = request -> request.getRequestURI().startsWith("/api/");
        AuthenticationEntryPoint entryPoint = DelegatingAuthenticationEntryPoint.builder()
            .addEntryPointFor(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED), api)
            .defaultEntryPoint(new LoginUrlAuthenticationEntryPoint("/login"))
            .build();
        // 세션이 만료되면 CSRF 검사가 먼저 403을 내므로, 로그인한 사용자가 없는 API 요청은 401로 바꾼다
        AccessDeniedHandler forbidden = new AccessDeniedHandlerImpl();
        AccessDeniedHandler deniedHandler = (request, response, denied) -> {
            if (expired(request.getRequestURI(), denied)) {
                response.setStatus(HttpStatus.UNAUTHORIZED.value());
            } else {
                forbidden.handle(request, response, denied);
            }
        };

        http
            .securityContext(context -> context.securityContextRepository(repository))
            .csrf(csrf -> csrf.csrfTokenRepository(csrfTokenRepository))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/login", "/signup", "/api/signup", "/api/signup/companies", "/api/captcha", "/css/**", "/js/**", "/img/**", "/error").permitAll()
                .anyRequest().authenticated())
            .exceptionHandling(handling -> handling.authenticationEntryPoint(entryPoint)
                .accessDeniedHandler(deniedHandler))
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?logout")
                .invalidateHttpSession(true)
                .deleteCookies("JSESSIONID"))
            .headers(headers -> headers
                .contentSecurityPolicy(csp -> csp.policyDirectives(
                    "default-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; frame-ancestors 'none'")))
            .addFilterBefore(new AuthContextFilter(authContextService, entryPoint), AuthorizationFilter.class);
        return http.build();
    }

    private static boolean expired(String path, AccessDeniedException denied) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return denied instanceof CsrfException && authentication == null
                && path.startsWith("/api/") && !path.startsWith("/api/signup");
    }
}

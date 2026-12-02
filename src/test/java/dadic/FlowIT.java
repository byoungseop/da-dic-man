package dadic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import dadic.auth.CaptchaService;
import dadic.command.AdminCommandService;
import dadic.command.AdminCommandService.ApplyResult;
import dadic.command.AdminCommandService.Kind;
import dadic.user.BelonMapper;
import dadic.user.BelonRow;
import dadic.user.UserMapper;
import dadic.user.UserRow;

/**
 * 실제 DB로 로그인·세션·메뉴·ADMIN 명령 처리를 확인한다.
 * 데이터를 만들기 때문에 이름이 dadic_it인 일회용 DB에서만 실행한다.
 * 환경 변수: DADIC_IT_URL(예: jdbc:postgresql://127.0.0.1:55433/dadic_it), DADIC_IT_USER, DADIC_IT_PASSWORD
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "DADIC_IT_URL", matches = ".+/dadic_it")
class FlowIT {

    private static final String ADMIN_ID = "admin@company.com";
    private static final String USER_ID = "user@company.com";
    private static final String PASSWORD = "Passw0rd!x";

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        String url = System.getenv("DADIC_IT_URL");
        if (url != null && url.endsWith("/dadic_it")) {
            registry.add("spring.datasource.url", () -> url);
            registry.add("spring.datasource.username", () -> System.getenv().getOrDefault("DADIC_IT_USER", ""));
            registry.add("spring.datasource.password", () -> System.getenv().getOrDefault("DADIC_IT_PASSWORD", ""));
        }
    }

    @Autowired
    WebApplicationContext context;
    @Autowired
    AdminCommandService adminCommandService;
    @Autowired
    UserMapper userMapper;
    @Autowired
    BelonMapper belonMapper;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    PasswordEncoder encoder;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private MockHttpSession newSession() throws Exception {
        return (MockHttpSession) mvc.perform(get("/api/captcha")).andExpect(status().isOk()).andReturn().getRequest()
                .getSession();
    }

    private String issue(MockHttpSession session) throws Exception {
        mvc.perform(get("/api/captcha").session(session)).andExpect(status().isOk());
        return ((CaptchaService.State) session.getAttribute(CaptchaService.ATTR)).answer;
    }

    private MvcResult login(MockHttpSession session, String id, String password, String captcha) throws Exception {
        return mvc.perform(post("/login").with(csrf()).session(session).param("userId", id).param("password", password)
                .param("captcha", captcha)).andReturn();
    }

    private MockHttpSession loginAs(String id) throws Exception {
        MockHttpSession session = newSession();
        String answer = issue(session);
        MvcResult result = login(session, id, PASSWORD, answer);
        assertEquals("/portal", result.getResponse().getRedirectedUrl(), "login should succeed for " + id);
        return session;
    }

    private String body(MockHttpSession session, String path) throws Exception {
        return mvc.perform(get(path).session(session)).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString();
    }

    private int failCount(String id) {
        return jdbc.queryForObject("select login_fail_num from tb_us_user where lower(user_id) = ?", Integer.class, id);
    }

    @Test
    void wholeFlow() throws Exception {
        Assumptions.assumeTrue(adminCommandService.roleCount() == 3, "seed data is required");

        // 로그인하지 않은 요청은 로그인으로 보낸다
        MvcResult anonymous = mvc.perform(get("/portal")).andReturn();
        assertTrue(anonymous.getResponse().getRedirectedUrl().endsWith("/login"));
        mvc.perform(get("/api/session/company")).andExpect(status().isUnauthorized());
        mvc.perform(get("/login")).andExpect(status().isOk());

        // ADMIN 명령: 최초 생성은 한 번만
        assertEquals(Kind.CREATE, adminCommandService.judge(ADMIN_ID));
        assertEquals(ApplyResult.DONE, adminCommandService.apply(Kind.CREATE, ADMIN_ID, "관리자", PASSWORD));
        assertEquals(Kind.DENY_USABLE_ADMIN, adminCommandService.judge(ADMIN_ID));
        assertEquals(1, jdbc.queryForObject("select count(*) from tb_us_belon_chg_hist", Integer.class));

        // 일반 사용자와 그 소속(본사)
        UserRow user = new UserRow();
        user.userId = USER_ID;
        user.userNm = "일반사용자";
        user.passwdHashVal = encoder.encode(PASSWORD);
        user.userStatCd = UserRow.STAT_ACTIVE;
        user.passwdChgNeedYn = "N";
        user.regDttm = LocalDateTime.now();
        userMapper.insertUser(user);
        BelonRow belon = new BelonRow();
        belon.userNo = user.userNo;
        belon.coId = "ITM";
        belon.roleCd = "USER";
        belon.beginDt = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        belon.endDt = "99991231";
        belonMapper.insertBelon(belon, user.userNo, LocalDateTime.now());

        // 캡차가 틀리면 비밀번호를 확인하지 않고 실패 횟수도 늘리지 않는다
        MockHttpSession session = newSession();
        issue(session);
        MvcResult wrongCaptcha = login(session, ADMIN_ID, PASSWORD, "AAAAA");
        assertEquals("/login", wrongCaptcha.getResponse().getRedirectedUrl());
        assertEquals("자동 입력 방지 문자를 다시 확인하세요.", wrongCaptcha.getFlashMap().get("message"));
        assertEquals(0, failCount(ADMIN_ID));
        // 한 번 확인한 캡차는 다시 쓸 수 없다
        MvcResult reuse = login(session, ADMIN_ID, PASSWORD, "AAAAA");
        assertEquals("자동 입력 방지 문자를 다시 확인하세요.", reuse.getFlashMap().get("message"));

        // 비밀번호가 틀리면 실패 횟수가 늘고 안내는 일반 문구다
        MvcResult wrongPassword = login(session, ADMIN_ID, "wrong", issue(session));
        assertEquals("아이디 또는 비밀번호가 올바르지 않습니다.", wrongPassword.getFlashMap().get("message"));
        assertEquals(1, failCount(ADMIN_ID));
        MvcResult unknown = login(session, "nobody@company.com", PASSWORD, issue(session));
        assertEquals("아이디 또는 비밀번호가 올바르지 않습니다.", unknown.getFlashMap().get("message"));

        // 성공하면 실패 횟수가 0이 되고 포털로 간다
        String answer = issue(session);
        MvcResult success = login(session, "  ADMIN@Company.com ", PASSWORD, answer);
        assertEquals("/portal", success.getResponse().getRedirectedUrl());
        assertEquals(0, failCount(ADMIN_ID));
        assertNotNull(jdbc.queryForObject("select last_login_dttm from tb_us_user where user_id = ?",
                java.sql.Timestamp.class, ADMIN_ID));

        // ADMIN 화면: 틀, 회사 선택, 메뉴
        String portal = body(session, "/portal");
        assertTrue(portal.contains("메인 포털"));
        assertTrue(portal.contains("관리자 (ADMIN)"));
        assertTrue(portal.contains("본사"));
        assertTrue(portal.contains("사용자 관리"));
        assertTrue(portal.contains("회사 관리"));
        assertTrue(portal.contains("action=\"/logout\""));
        assertTrue(portal.contains("name=\"_csrf_header\""));
        assertTrue(body(session, "/users").contains("이 화면은 다음 단계에서 만듭니다."));
        mvc.perform(get("/profile").session(session)).andExpect(status().isOk());

        // 작업 회사 선택은 유효한 소속만 받는다
        mvc.perform(put("/api/session/company").with(csrf()).session(session).contentType("application/json")
                .content("{\"coId\":\"ITM\"}")).andExpect(status().isNoContent());
        mvc.perform(put("/api/session/company").with(csrf()).session(session).contentType("application/json")
                .content("{\"coId\":\"OTHER\"}")).andExpect(status().isForbidden());
        mvc.perform(put("/api/session/company").session(session).contentType("application/json")
                .content("{\"coId\":\"ITM\"}")).andExpect(status().isForbidden());

        // USER는 시스템 메뉴가 없고 주소로 직접 열어도 막힌다
        MockHttpSession userSession = loginAs(USER_ID);
        String userPortal = body(userSession, "/portal");
        assertTrue(userPortal.contains("통합검색"));
        assertFalse(userPortal.contains("사용자 관리"));
        assertFalse(userPortal.contains("임시저장 관리"));
        mvc.perform(get("/users").session(userSession)).andExpect(status().isForbidden());
        mvc.perform(get("/drafts").session(userSession)).andExpect(status().isForbidden());
        mvc.perform(get("/words").session(userSession)).andExpect(status().isOk());

        // 같은 계정은 나중 로그인만 유지한다
        MockHttpSession second = loginAs(ADMIN_ID);
        assertTrue(mvc.perform(get("/portal").session(session)).andReturn().getResponse().getRedirectedUrl()
                .endsWith("/login"));
        mvc.perform(get("/portal").session(second)).andExpect(status().isOk());

        // 비밀번호가 바뀌면 이미 로그인한 세션이 끊긴다
        jdbc.update("update tb_us_user set passwd_hash_val = ? where lower(user_id) = ?", encoder.encode("Other1!pw"), USER_ID);
        assertTrue(mvc.perform(get("/portal").session(userSession)).andReturn().getResponse().getRedirectedUrl()
                .endsWith("/login"));
        jdbc.update("update tb_us_user set passwd_hash_val = ? where lower(user_id) = ?", encoder.encode(PASSWORD), USER_ID);

        // 비밀번호 변경이 필요하면 프로필만 열린다
        MockHttpSession forced = loginAs(USER_ID);
        jdbc.update("update tb_us_user set passwd_chg_need_yn = 'Y' where lower(user_id) = ?", USER_ID);
        assertEquals("/profile", mvc.perform(get("/portal").session(forced)).andReturn().getResponse().getRedirectedUrl());
        mvc.perform(get("/profile").session(forced)).andExpect(status().isOk());
        mvc.perform(get("/api/anything").session(forced)).andExpect(status().isForbidden());
        jdbc.update("update tb_us_user set passwd_chg_need_yn = 'N' where lower(user_id) = ?", USER_ID);

        // 소속 기간이 끝나면 다음 요청부터 프로필만 열린다
        jdbc.update("update tb_us_belon set end_dt = '20200101' where user_no = ?", user.userNo);
        assertEquals("/profile", mvc.perform(get("/words").session(forced)).andReturn().getResponse().getRedirectedUrl());
        jdbc.update("update tb_us_belon set end_dt = '99991231' where user_no = ?", user.userNo);

        // 5회 틀리면 잠기고 이후에는 맞는 비밀번호도 거부한다
        MockHttpSession lockSession = newSession();
        for (int i = 1; i <= 4; i++) {
            MvcResult attempt = login(lockSession, USER_ID, "wrong", issue(lockSession));
            assertEquals("아이디 또는 비밀번호가 올바르지 않습니다.", attempt.getFlashMap().get("message"));
            assertEquals(i, failCount(USER_ID));
        }
        MvcResult fifth = login(lockSession, USER_ID, "wrong", issue(lockSession));
        assertEquals("로그인에 5회 실패하여 잠겼습니다. 관리자에게 문의하세요.", fifth.getFlashMap().get("message"));
        MvcResult afterLock = login(lockSession, USER_ID, PASSWORD, issue(lockSession));
        assertEquals("로그인에 5회 실패하여 잠겼습니다. 관리자에게 문의하세요.", afterLock.getFlashMap().get("message"));
        assertEquals("Y", jdbc.queryForObject("select lck_yn from tb_us_user where lower(user_id) = ?", String.class, USER_ID));

        // 잠겨도 이미 로그인한 세션은 유지한다(R-M-17)
        mvc.perform(get("/words").session(forced)).andExpect(status().isOk());

        // 로그아웃
        MvcResult logout = mvc.perform(post("/logout").with(csrf()).session(second)).andReturn();
        assertEquals("/login?logout", logout.getResponse().getRedirectedUrl());
    }

    @Test
    void captchaRefreshIsLimited() throws Exception {
        MockHttpSession session = newSession();
        int ok = 1;
        int limited = 0;
        for (int i = 0; i < 12; i++) {
            int code = mvc.perform(get("/api/captcha").session(session)).andReturn().getResponse().getStatus();
            if (code == 200) {
                ok++;
            } else if (code == 429) {
                limited++;
            }
        }
        assertEquals(10, ok);
        assertTrue(limited >= 1);
    }
}

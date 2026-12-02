package dadic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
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
@SpringBootTest(properties = "logging.file.name=build/logs/it.log")
@EnabledIfEnvironmentVariable(named = "DADIC_IT_URL", matches = ".+/dadic_it")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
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
    @Order(1)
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
        // 실패하면 아이디만 돌려주고 비밀번호는 돌려주지 않는다
        assertEquals(ADMIN_ID, wrongPassword.getFlashMap().get("lastUserId"));
        assertEquals(null, wrongPassword.getFlashMap().get("password"));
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

    private MvcResult sendJson(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder builder,
            MockHttpSession session, String json) throws Exception {
        return mvc.perform(builder.with(csrf()).session(session).contentType("application/json").content(json))
                .andReturn();
    }

    private MvcResult signup(String id, String coId, String role) throws Exception {
        MockHttpSession session = newSession();
        String answer = issue(session);
        String json = "{\"userId\":\"" + id + "\",\"userNm\":\"가입자\",\"password\":\"" + PASSWORD
                + "\",\"passwordConfirm\":\"" + PASSWORD + "\",\"coId\":\"" + coId + "\",\"roleCd\":\"" + role
                + "\",\"beginDt\":\"" + LocalDate.now() + "\",\"endDt\":\"2099-12-31\",\"captcha\":\"" + answer
                + "\"}";
        return sendJson(post("/api/signup"), session, json);
    }

    private long requestNo(String userId, String kind) {
        return jdbc.queryForObject("select max(rqt_no) from tb_rq_rqt where rqt_user_id = ? and rqt_kind_cd = ?",
                Long.class, userId, kind);
    }

    private MvcResult decide(MockHttpSession session, long rqtNo, String json) throws Exception {
        return sendJson(patch("/api/requests/" + rqtNo), session, json);
    }

    @Test
    @Order(2)
    void accountFlow() throws Exception {
        Assumptions.assumeTrue(adminCommandService.roleCount() == 3, "seed data is required");
        Assumptions.assumeTrue(
                jdbc.queryForObject("select count(*) from tb_us_user where lower(user_id) = ?", Integer.class, ADMIN_ID) == 1,
                "the admin account of wholeFlow is required");
        String today = LocalDate.now().toString();
        MockHttpSession admin = loginAs(ADMIN_ID);

        // 회사와 가입 허용 메일 도메인은 ADMIN만 만든다
        String company = "{\"coId\":\"ACME\",\"coNm\":\"에이시엠이\",\"mailDomains\":[\"acme.com\"]}";
        assertEquals(201, sendJson(post("/api/companies"), admin, company).getResponse().getStatus());
        assertEquals(409, sendJson(post("/api/companies"), admin, company).getResponse().getStatus());

        // 가입 화면은 로그인 없이 열리고 메일 도메인이 있는 회사만 보여 준다
        mvc.perform(get("/signup")).andExpect(status().isOk());
        String options = mvc.perform(get("/api/signup/companies")).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString();
        assertTrue(options.contains("ACME"));
        assertFalse(options.contains("\"ITM\""));

        // 다른 회사 도메인, 중복은 같은 문구로 거부한다
        MvcResult wrongDomain = signup("kim@other.com", "ACME", "USER");
        assertEquals(400, wrongDomain.getResponse().getStatus());
        assertTrue(wrongDomain.getResponse().getContentAsString().contains("가입이 불가합니다."));
        assertEquals(0, jdbc.queryForObject("select count(*) from tb_us_user where user_id = 'kim@other.com'", Integer.class));
        assertEquals(201, signup("kim@acme.com", "ACME", "USER").getResponse().getStatus());
        MvcResult duplicate = signup("KIM@acme.com", "ACME", "USER");
        assertEquals(400, duplicate.getResponse().getStatus());
        assertTrue(duplicate.getResponse().getContentAsString().contains("가입이 불가합니다."));
        assertEquals(201, signup("lee@acme.com", "ACME", "APPROVER").getResponse().getStatus());

        // 승인 대기 계정은 로그인할 수 없다
        MockHttpSession pending = newSession();
        MvcResult pendingLogin = login(pending, "kim@acme.com", PASSWORD, issue(pending));
        assertEquals("아이디 또는 비밀번호가 올바르지 않습니다.", pendingLogin.getFlashMap().get("message"));

        // 내 승인: ADMIN은 대기 신청을 본다
        String list = mvc.perform(get("/api/requests?view=approval").session(admin)).andExpect(status().isOk()).andReturn()
                .getResponse().getContentAsString();
        assertTrue(list.contains("kim@acme.com"));
        assertTrue(list.contains("lee@acme.com"));
        mvc.perform(get("/approvals").session(admin)).andExpect(status().isOk());

        // 승인: 계정이 사용으로 바뀌고 소속과 변경이력(신청번호 포함)이 남는다
        long kimRqt = requestNo("kim@acme.com", "SIGNUP");
        String approve = "{\"status\":\"APPROVED\",\"roleCd\":\"USER\",\"beginDt\":\"" + today
                + "\",\"endDt\":\"2030-12-31\"}";
        assertEquals(200, decide(admin, kimRqt, approve).getResponse().getStatus());
        assertEquals("ACTIVE", jdbc.queryForObject("select user_stat_cd from tb_us_user where user_id = 'kim@acme.com'", String.class));
        assertEquals(1, jdbc.queryForObject("select count(*) from tb_us_belon b join tb_us_user u on u.user_no = b.user_no"
                + " where u.user_id = 'kim@acme.com' and b.co_id = 'ACME' and b.role_cd = 'USER' and b.end_dt = '20301231'",
                Integer.class));
        assertEquals(1, jdbc.queryForObject("select count(*) from tb_us_belon_chg_hist where rqt_no = ?", Integer.class, kimRqt));
        assertEquals("APPROVED", jdbc.queryForObject("select rqt_stat_cd from tb_rq_rqt where rqt_no = ?", String.class, kimRqt));
        assertEquals(409, decide(admin, kimRqt, approve).getResponse().getStatus());

        // 반려: 사유가 필요하고 계정은 승인 거절이 되며, 같은 아이디로 다시 가입하면 이전 계정을 바꾼다
        long leeRqt = requestNo("lee@acme.com", "SIGNUP");
        assertEquals(400, decide(admin, leeRqt, "{\"status\":\"REJECTED\",\"reason\":\" \"}").getResponse().getStatus());
        assertEquals(200, decide(admin, leeRqt, "{\"status\":\"REJECTED\",\"reason\":\"회사 확인 불가\"}").getResponse().getStatus());
        assertEquals("REJECTED", jdbc.queryForObject("select user_stat_cd from tb_us_user where user_id = 'lee@acme.com'", String.class));
        MockHttpSession leeSession = newSession();
        MvcResult leeLogin = login(leeSession, "lee@acme.com", PASSWORD, issue(leeSession));
        assertTrue(String.valueOf(leeLogin.getFlashMap().get("message")).contains("회사 확인 불가"));
        assertEquals(201, signup("lee@acme.com", "ACME", "USER").getResponse().getStatus());
        assertEquals("PENDING", jdbc.queryForObject("select user_stat_cd from tb_us_user where user_id = 'lee@acme.com'", String.class));
        assertEquals(1, jdbc.queryForObject("select count(*) from tb_us_user where user_id = 'lee@acme.com'", Integer.class));
        assertEquals(1, jdbc.queryForObject("select count(*) from tb_rq_rqt where rqt_user_id = 'lee@acme.com' and rqt_user_no is null",
                Integer.class));

        // USER는 승인·회사 화면과 API를 열 수 없다
        MockHttpSession kim = loginAs("kim@acme.com");
        mvc.perform(get("/approvals").session(kim)).andExpect(status().isForbidden());
        mvc.perform(get("/companies").session(kim)).andExpect(status().isForbidden());
        mvc.perform(get("/api/requests?view=approval").session(kim)).andExpect(status().isForbidden());
        assertEquals(403, decide(kim, requestNo("lee@acme.com", "SIGNUP"), approve).getResponse().getStatus());
        assertEquals(403, sendJson(post("/api/companies"), kim, company).getResponse().getStatus());
        mvc.perform(get("/api/profile").session(kim)).andExpect(status().isOk());

        // 로그인하지 않으면 프로필 API와 승인 화면은 열리지 않는다
        mvc.perform(get("/api/profile")).andExpect(status().isUnauthorized());
        assertTrue(mvc.perform(get("/approvals")).andReturn().getResponse().getRedirectedUrl().endsWith("/login"));

        // 회사 추가 신청: 이미 소속이거나 같은 회사에 대기 신청이 있으면 막는다
        String addItm = "{\"coId\":\"ITM\",\"roleCd\":\"USER\",\"beginDt\":\"" + today + "\",\"endDt\":\"2099-12-31\"}";
        String addAcme = "{\"coId\":\"ACME\",\"roleCd\":\"USER\",\"beginDt\":\"" + today + "\",\"endDt\":\"2099-12-31\"}";
        assertEquals(409, sendJson(post("/api/profile/company-requests"), kim, addAcme).getResponse().getStatus());
        assertEquals(201, sendJson(post("/api/profile/company-requests"), kim, addItm).getResponse().getStatus());
        assertEquals(409, sendJson(post("/api/profile/company-requests"), kim, addItm).getResponse().getStatus());
        long addRqt = requestNo("kim@acme.com", "CO_ADD");
        assertEquals(200, decide(admin, addRqt, approve).getResponse().getStatus());
        assertEquals(1, jdbc.queryForObject("select count(*) from tb_us_belon b join tb_us_user u on u.user_no = b.user_no"
                + " where u.user_id = 'kim@acme.com' and b.co_id = 'ITM'", Integer.class));

        // 기간 연장 신청: 현재 종료일보다 뒤여야 하고 승인하면 종료일만 바뀐다
        long acmeBelon = jdbc.queryForObject("select b.belon_no from tb_us_belon b join tb_us_user u on u.user_no = b.user_no"
                + " where u.user_id = 'kim@acme.com' and b.co_id = 'ACME'", Long.class);
        assertEquals(400, sendJson(post("/api/profile/extension-requests"), kim,
                "{\"belonNo\":" + acmeBelon + ",\"endDt\":\"2030-12-31\"}").getResponse().getStatus());
        assertEquals(201, sendJson(post("/api/profile/extension-requests"), kim,
                "{\"belonNo\":" + acmeBelon + ",\"endDt\":\"2031-12-31\"}").getResponse().getStatus());
        assertEquals(409, sendJson(post("/api/profile/extension-requests"), kim,
                "{\"belonNo\":" + acmeBelon + ",\"endDt\":\"2032-12-31\"}").getResponse().getStatus());
        long extRqt = requestNo("kim@acme.com", "DUR_EXTEND");
        assertEquals(200, decide(admin, extRqt, "{\"status\":\"APPROVED\",\"endDt\":\"2031-12-31\"}").getResponse().getStatus());
        assertEquals("20311231", jdbc.queryForObject("select end_dt from tb_us_belon where belon_no = ?", String.class, acmeBelon));
        assertEquals(1, jdbc.queryForObject("select count(*) from tb_us_belon_chg_hist where rqt_no = ?", Integer.class, extRqt));

        // 비밀번호 변경: 현재 비밀번호가 틀리면 실패 횟수가 늘고, 성공하면 세션은 유지되며 이전 비밀번호는 쓸 수 없다
        String wrongCurrent = "{\"currentPassword\":\"nope\",\"newPassword\":\"Newpass1!x\",\"newPasswordConfirm\":\"Newpass1!x\"}";
        assertEquals(400, sendJson(put("/api/profile/password"), kim, wrongCurrent).getResponse().getStatus());
        assertEquals(1, failCount("kim@acme.com"));
        String change = "{\"currentPassword\":\"" + PASSWORD + "\",\"newPassword\":\"Newpass1!x\",\"newPasswordConfirm\":\"Newpass1!x\"}";
        assertEquals(200, sendJson(put("/api/profile/password"), kim, change).getResponse().getStatus());
        assertEquals(0, failCount("kim@acme.com"));
        mvc.perform(get("/portal").session(kim)).andExpect(status().isOk());
        MockHttpSession oldPassword = newSession();
        MvcResult oldLogin = login(oldPassword, "kim@acme.com", PASSWORD, issue(oldPassword));
        assertEquals("/login", oldLogin.getResponse().getRedirectedUrl());
        MockHttpSession newPassword = newSession();
        MvcResult newLogin = login(newPassword, "kim@acme.com", "Newpass1!x", issue(newPassword));
        assertEquals("/portal", newLogin.getResponse().getRedirectedUrl());
        // 새 로그인이 이전 세션을 끊는다
        assertTrue(mvc.perform(get("/portal").session(kim)).andReturn().getResponse().getRedirectedUrl().endsWith("/login"));

        // 현재 비밀번호를 5번 틀리면 계정이 잠기고 세션이 끝난다
        MockHttpSession locking = newSession();
        login(locking, "kim@acme.com", "Newpass1!x", issue(locking));
        int last = 0;
        for (int i = 0; i < 5; i++) {
            last = sendJson(put("/api/profile/password"), locking, wrongCurrent).getResponse().getStatus();
        }
        assertEquals(403, last);
        assertEquals("Y", jdbc.queryForObject("select lck_yn from tb_us_user where user_id = 'kim@acme.com'", String.class));
    }

    @Test
    @Order(3)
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

package dadic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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

import dadic.auth.service.CaptchaService;
import dadic.command.service.AdminCommandService;
import dadic.command.service.AdminCommandService.ApplyResult;
import dadic.command.service.AdminCommandService.Kind;
import dadic.user.mapper.BelonMapper;
import dadic.user.mapper.UserMapper;
import dadic.user.row.BelonRow;
import dadic.user.row.UserRow;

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

    // 서버가 지난 종료일을 거부하므로 실행하는 날을 기준으로 잡는다
    private static final LocalDate END_FIRST = LocalDate.now().plusYears(4);
    private static final LocalDate END_SECOND = LocalDate.now().plusYears(5);
    private static final LocalDate END_THIRD = LocalDate.now().plusYears(6);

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

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder xlsx(String path) {
        return path.startsWith("/api/forms/") ? get(path) : post(path).with(csrf()).param("purpose", "통합 테스트");
    }

    private String sheet(MockHttpSession session, String path) throws Exception {
        byte[] bytes = mvc.perform(xlsx(path).session(session)).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsByteArray();
        StringBuilder text = new StringBuilder();
        try (var book = new org.apache.poi.xssf.usermodel.XSSFWorkbook(new java.io.ByteArrayInputStream(bytes))) {
            for (var row : book.getSheetAt(0)) {
                for (var cell : row) {
                    text.append(cell.getStringCellValue()).append('|');
                }
                text.append('\n');
            }
        }
        return text.toString();
    }

    private String colors(MockHttpSession session, String path) throws Exception {
        byte[] bytes = mvc.perform(xlsx(path).session(session)).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsByteArray();
        StringBuilder text = new StringBuilder();
        try (var book = new org.apache.poi.xssf.usermodel.XSSFWorkbook(new java.io.ByteArrayInputStream(bytes))) {
            for (var cell : book.getSheetAt(0).getRow(0)) {
                var style = (org.apache.poi.xssf.usermodel.XSSFCellStyle) cell.getCellStyle();
                text.append(cell.getStringCellValue()).append(':')
                        .append(style.getFillPattern() == org.apache.poi.ss.usermodel.FillPatternType.NO_FILL ? "-"
                                : ((org.apache.poi.xssf.usermodel.XSSFColor) style.getFillForegroundColorColor())
                                        .getARGBHex().substring(2))
                        .append('|');
            }
            text.append(book.getNumberOfSheets()).append(book.getNumberOfSheets() > 1 ? book.getSheetName(1) : "");
        }
        return text.toString();
    }

    private String legendTitles(MockHttpSession session, String path) throws Exception {
        byte[] bytes = mvc.perform(xlsx(path).session(session)).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsByteArray();
        StringBuilder text = new StringBuilder();
        try (var book = new org.apache.poi.xssf.usermodel.XSSFWorkbook(new java.io.ByteArrayInputStream(bytes))) {
            for (var row : book.getSheet("범례")) {
                if (row.getCell(1).getStringCellValue().isEmpty()) {
                    text.append(row.getCell(0).getStringCellValue()).append('|');
                }
            }
        }
        return text.toString();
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
        mvc.perform(post("/api/session/extensions").header("X-CSRF-TOKEN", "stale")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/session/extensions")).andExpect(status().isUnauthorized());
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
        String beforeLogin = body(session, "/login").replaceAll("(?s).*name=\"_csrf\" value=\"([^\"]+)\".*", "$1");
        MvcResult success = login(session, "  ADMIN@Company.com ", PASSWORD, answer);
        assertEquals("/portal", success.getResponse().getRedirectedUrl());
        // 로그인 전에 받은 CSRF 토큰은 로그인 뒤에 통하지 않는다
        assertEquals(403, mvc.perform(post("/api/session/extensions").session(session).header("X-CSRF-TOKEN", beforeLogin))
                .andReturn().getResponse().getStatus());
        String afterLogin = body(session, "/portal").replaceAll("(?s).*name=\"_csrf\" content=\"([^\"]+)\".*", "$1");
        mvc.perform(post("/api/session/extensions").session(session).header("X-CSRF-TOKEN", afterLogin))
                .andExpect(status().is2xxSuccessful());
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
        assertTrue(body(session, "/users").contains("id=\"userPage\""));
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
                + "\",\"endDt\":\"" + END_FIRST + "\"}";
        assertEquals(200, decide(admin, kimRqt, approve).getResponse().getStatus());
        assertEquals("ACTIVE", jdbc.queryForObject("select user_stat_cd from tb_us_user where user_id = 'kim@acme.com'", String.class));
        assertEquals(1, jdbc.queryForObject("select count(*) from tb_us_belon b join tb_us_user u on u.user_no = b.user_no"
                + " where u.user_id = 'kim@acme.com' and b.co_id = 'ACME' and b.role_cd = 'USER' and b.end_dt = '" + END_FIRST.format(DateTimeFormatter.BASIC_ISO_DATE) + "'",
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
                "{\"belonNo\":" + acmeBelon + ",\"endDt\":\"" + END_FIRST + "\"}").getResponse().getStatus());
        assertEquals(201, sendJson(post("/api/profile/extension-requests"), kim,
                "{\"belonNo\":" + acmeBelon + ",\"endDt\":\"" + END_SECOND + "\"}").getResponse().getStatus());
        assertEquals(409, sendJson(post("/api/profile/extension-requests"), kim,
                "{\"belonNo\":" + acmeBelon + ",\"endDt\":\"" + END_THIRD + "\"}").getResponse().getStatus());
        long extRqt = requestNo("kim@acme.com", "DUR_EXTEND");
        assertEquals(200, decide(admin, extRqt, "{\"status\":\"APPROVED\",\"endDt\":\"" + END_SECOND + "\"}").getResponse().getStatus());
        assertEquals(END_SECOND.format(DateTimeFormatter.BASIC_ISO_DATE), jdbc.queryForObject("select end_dt from tb_us_belon where belon_no = ?", String.class, acmeBelon));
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

    private String word(String name, String abbr, String forbidden) {
        return "{\"wordNm\":\"" + name + "\",\"engAbbrNm\":\"" + abbr + "\",\"forbiddenWords\":\"" + forbidden + "\"}";
    }

    private long wordNo(String name) {
        return jdbc.queryForObject("select word_no from tb_st_word where word_kornm = ? and std_stat_cd = 'ACTIVE'",
                Long.class, name);
    }

    private int seqno(long wordNo) {
        return jdbc.queryForObject("select frst_seqno from tb_st_word where word_no = ?", Integer.class, wordNo);
    }

    private String wordVersion(MockHttpSession session, long wordNo) throws Exception {
        String json = body(session, "/api/companies/ITM/words/" + wordNo);
        return json.replaceAll(".*\"version\":\"([^\"]+)\".*", "$1");
    }

    @Test
    @Order(4)
    void wordFlow() throws Exception {
        Assumptions.assumeTrue(adminCommandService.roleCount() == 3, "seed data is required");
        MockHttpSession admin = loginAs(ADMIN_ID);
        String url = "/api/companies/ITM/words";

        assertEquals(201, sendJson(post(url), admin, word("고객", "cust", "손님")).getResponse().getStatus());
        long customer = wordNo("고객");
        assertEquals("CUST", jdbc.queryForObject("select eng_abbr_nm from tb_st_word where word_no = ?", String.class, customer));
        assertEquals(1, jdbc.queryForObject("select count(*) from tb_st_word where word_no = ? and mod_dttm = reg_dttm"
                + " and mod_user_no = reg_user_no", Integer.class, customer));

        assertEquals(409, sendJson(post(url), admin, word("고객", "X", "")).getResponse().getStatus());
        assertEquals(400, sendJson(post(url), admin, word("손님", "GUEST", "")).getResponse().getStatus());
        assertEquals(400, sendJson(post(url), admin, word("거래처", "VD", "고객")).getResponse().getStatus());
        assertEquals(400, sendJson(post(url), admin, word("거래처", "VD", "손님")).getResponse().getStatus());

        assertEquals(201, sendJson(post(url), admin, word("대금", "AMT", "")).getResponse().getStatus());
        assertEquals(201, sendJson(post(url), admin, word("금액", "AMT", "")).getResponse().getStatus());
        long price = wordNo("대금");
        long amount = wordNo("금액");
        assertEquals(2, seqno(amount));

        String reorder = "{\"engAbbrNm\":\"AMT\",\"priorityOrder\":[" + amount + "," + price + "],\"version\":\""
                + wordVersion(admin, amount) + "\"}";
        assertEquals(200, sendJson(put(url + "/" + amount), admin, reorder).getResponse().getStatus());
        assertEquals(1, seqno(amount));
        assertEquals(2, seqno(price));
        assertEquals(409, sendJson(put(url + "/" + amount), admin, reorder).getResponse().getStatus());

        String move = "{\"engAbbrNm\":\"CUST\",\"version\":\"" + wordVersion(admin, amount) + "\"}";
        assertEquals(200, sendJson(put(url + "/" + amount), admin, move).getResponse().getStatus());
        assertEquals(2, seqno(amount));
        assertEquals(1, seqno(price));

        assertTrue(has(body(admin, url + "?name=cu"), "\"total\":2"));
        assertTrue(has(body(admin, url + "?name=%25"), "\"total\":0"));
        assertTrue(body(admin, url + "/synonyms?abbr=cust").contains("고객"));
        assertEquals(201, sendJson(post(url), admin, word("내방객", "CUST", "")).getResponse().getStatus());
        assertTrue(body(admin, url + "?name=cu").contains("\"synonymNms\":\"고객,금액\""));
        assertTrue(body(admin, "/api/companies/ITM/search/words?keyword=cust")
                .contains("\"prioritySeq\":3,\"synonymNms\":\"고객,금액\""));
        mvc.perform(get("/words").session(admin)).andExpect(status().isOk());

        String discard = "{\"status\":\"DISCARDED\",\"reason\":\"중복\"}";
        assertEquals(204, sendJson(patch(url + "/" + customer), admin, discard).getResponse().getStatus());
        assertEquals(1, seqno(amount));
        mvc.perform(get(url + "/" + customer).session(admin)).andExpect(status().isNotFound());
        assertEquals(1, jdbc.queryForObject("select count(*) from tb_st_std_chg_hist where sbj_no = ? and chg_itm_nm = '상태'",
                Integer.class, customer));
        assertEquals(201, sendJson(post(url), admin, word("고객", "CUST", "손님")).getResponse().getStatus());

        UserRow reader = new UserRow();
        reader.userId = "reader@company.com";
        reader.userNm = "조회자";
        reader.passwdHashVal = encoder.encode(PASSWORD);
        reader.userStatCd = UserRow.STAT_ACTIVE;
        reader.passwdChgNeedYn = "N";
        reader.regDttm = LocalDateTime.now();
        userMapper.insertUser(reader);
        BelonRow belon = new BelonRow();
        belon.userNo = reader.userNo;
        belon.coId = "ITM";
        belon.roleCd = "USER";
        belon.beginDt = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        belon.endDt = "99991231";
        belonMapper.insertBelon(belon, reader.userNo, LocalDateTime.now());
        MockHttpSession user = loginAs("reader@company.com");
        mvc.perform(get(url).session(user)).andExpect(status().isOk());
        assertEquals(400, sendJson(post(url), user, word("수량", "QTY", "")).getResponse().getStatus());
        mvc.perform(get("/api/companies/ACME/words").session(user)).andExpect(status().isForbidden());

        String disposition = mvc.perform(xlsx(url + ".xlsx").session(user)).andReturn().getResponse()
                .getHeader("Content-Disposition");
        assertTrue(disposition.matches("attachment; filename=\"DA-DIC-MAN-WORDS-[0-9]{12}[.]xlsx\""), disposition);
        String file = sheet(user, url + ".xlsx");
        assertEquals("WORD|통합 테스트|true", jdbc.queryForObject("select trgt_sp_cd || '|' || prps_cnts || '|' || (tot_cnt > 0 and file_nm like 'DA-DIC-MAN-WORDS-%')::text from tb_ad_file_dnld order by dnld_no desc limit 1", String.class));
        int downloads = jdbc.queryForObject("select count(*) from tb_ad_file_dnld", Integer.class);
        mvc.perform(post(url + ".xlsx").with(csrf()).session(user)).andExpect(status().isBadRequest());
        mvc.perform(post(url + ".xlsx").with(csrf()).session(user).param("purpose", "  ")).andExpect(status().isBadRequest());
        mvc.perform(xlsx(url + ".xlsx?name=zzzzqq").session(user)).andExpect(status().isBadRequest());
        mvc.perform(get(url + ".xlsx").session(user)).andExpect(status().is4xxClientError());
        assertEquals(downloads, jdbc.queryForObject("select count(*) from tb_ad_file_dnld", Integer.class));
        mvc.perform(post(url + ".xlsx").with(csrf()).session(user).param("purpose", "가".repeat(501))).andExpect(status().isOk());
        assertEquals(1, count("tb_ad_file_dnld where trgt_sp_cd <> 'DDL' and prps_cnts = repeat('가', 490)"));
        assertTrue(file.startsWith("한글명|영문 약어|영문 정식명|정의|분류어 여부|도메인 분류|이음동의어|금칙어|\n"), file);
        assertTrue(file.contains("고객|CUST|") && file.contains("|손님|\n"), file);
        assertFalse(sheet(user, url + ".xlsx?name=cust").contains("대금|"));
        mvc.perform(xlsx("/api/companies/ACME/words.xlsx").session(user)).andExpect(status().isForbidden());
        mvc.perform(xlsx(url + ".xlsx")).andExpect(status().isUnauthorized());
        assertTrue(mvc.perform(xlsx(url + ".xlsx?name=zzzzqq").session(user)).andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString().contains("조회 결과가 없어 다운로드할 수 없습니다."));

        assertEquals("작업구분|한글명|영문 약어|영문 정식명|정의|분류어 여부|도메인 분류|금칙어|\n"
                + "신규|||||Y|DOMAIN_CLASF_CD|\",\" 로 구분|\n수정|||||N|||\n", sheet(user, "/api/forms/words.xlsx"));
        String domainForm = sheet(user, "/api/forms/domains.xlsx");
        assertTrue(domainForm.startsWith("작업구분|도메인명|그룹|분류|정의|데이터 타입|관리유형|"), domainForm);
        assertTrue(domainForm.contains("\n신규||번호|DOMAIN_CLASF_CD||CHAR(1)|공통|"), domainForm);
        assertTrue(domainForm.contains("\n수정||금액|||VARCHAR(50)|개별|"), domainForm);
        assertEquals("작업구분|용어 한글 단어 집합|정의|도메인|\n신규|단어 별 띄어쓰기 필수|||\n수정||||\n", sheet(user, "/api/forms/terms.xlsx"));
        String tableForm = sheet(user, "/api/forms/tables.xlsx");
        assertTrue(tableForm.startsWith("작업구분|테이블명|영문 테이블명|"), tableForm);
        assertTrue(tableForm.contains("\n신규테이블|||||||CHAR(1)|Y|Y|||\n"), tableForm);
        assertTrue(tableForm.contains("\n컬럼수정|||||||TEXT|true|true|||\n"), tableForm);
        assertEquals("attachment; filename=\"DA-DIC-MAN-SCHEMA_UPLOAD_FORM.xlsx\"",
                mvc.perform(get("/api/forms/tables.xlsx").session(user)).andReturn().getResponse()
                        .getHeader("Content-Disposition"));
        assertEquals("작업구분:FFCC80|한글명:FFCC80|영문 약어:C8E6C9|영문 정식명:-|정의:-|분류어 여부:-|도메인 분류:FFF59D|금칙어:-|2범례",
                colors(user, "/api/forms/words.xlsx"));
        assertEquals("작업구분:FFCC80|테이블명:FFCC80|영문 테이블명:C8E6C9|테이블 정의:-|컬럼 논리명:FFCC80|컬럼 물리명:A5D6A7|도메인:-"
                + "|데이터타입:-|PK:-|NN:-|기본값:-|설명:-|2범례", colors(user, "/api/forms/tables.xlsx"));
        assertEquals("한글명:FFCC80|영문 약어:C8E6C9|영문 정식명:-|정의:-|분류어 여부:-|도메인 분류:FFF59D|이음동의어:E0E0E0|금칙어:-|1",
                colors(user, url + ".xlsx"));
        String legend = legendTitles(user, "/api/forms/words.xlsx");
        assertTrue(legend.contains("공통 규칙: 작업구분|공통 규칙: 입력 형식|단어: 필드 규칙|단어: 일반 규칙|"), legend);
        assertTrue(legendTitles(user, "/api/forms/tables.xlsx").contains("|테이블: 필드 규칙|테이블: 일반 규칙|"));
        mvc.perform(get("/api/forms/unknown.xlsx").session(user)).andExpect(status().isNotFound());
        mvc.perform(get("/api/forms/words.xlsx")).andExpect(status().isUnauthorized());
    }

    @Test
    @Order(5)
    void domainAndTermFlow() throws Exception {
        Assumptions.assumeTrue(adminCommandService.roleCount() == 3, "seed data is required");
        MockHttpSession admin = loginAs(ADMIN_ID);
        MockHttpSession user = loginAs("reader@company.com");
        String domains = "/api/companies/ITM/domains";
        String terms = "/api/companies/ITM/terms";
        String words = "/api/companies/ITM/words";

        String number = "{\"domainNm\":\"번호_vc20\",\"groupCd\":\"NO\",\"classCd\":\"NO\",\"dataTypeCd\":\"VARCHAR\",\"length\":20}";
        assertEquals(201, sendJson(post(domains), admin, number).getResponse().getStatus());
        assertEquals(409, sendJson(post(domains), admin, number).getResponse().getStatus());
        assertEquals(400, sendJson(post(domains), admin, number.replace("\"groupCd\":\"NO\"", "\"groupCd\":\"CODE\"")).getResponse().getStatus());
        assertEquals(409, sendJson(post(domains), user, number).getResponse().getStatus());
        long numberNo = no("domain_no", "tb_st_domain", "domain_nm", "번호_VC20");
        assertEquals(400, sendJson(post(domains), admin, "{\"domainNm\":\"율\",\"groupCd\":\"NO\",\"classCd\":\"NO\","
                + "\"dataTypeCd\":\"NUMERIC\",\"length\":5,\"scale\":9}").getResponse().getStatus());

        String code = "{\"domainNm\":\"결재상태코드\",\"groupCd\":\"CODE\",\"classCd\":\"CODE\",\"dataTypeCd\":\"CHAR\",\"length\":1,"
                + "\"codeValues\":[{\"cdVal\":\"1\",\"cdNm\":\"대기\"}]}";
        assertEquals(201, sendJson(post(domains), admin, code).getResponse().getStatus());
        long codeNo = no("domain_no", "tb_st_domain", "domain_nm", "결재상태코드");
        String values = domains + "/" + codeNo + "/code-values";
        jdbc.update("insert into tb_us_belon (user_no, co_id, role_cd, begin_dt, end_dt, reles_yn, reg_dttm, reg_user_no, mod_dttm, mod_user_no)"
                + " select user_no, 'ACME', 'USER', '20260101', '99991231', 'N', now(), user_no, now(), user_no from tb_us_user"
                + " where user_id = 'reader@company.com'");
        assertEquals(204, sendJson(put("/api/session/company"), user, "{\"coId\":\"ACME\"}").getResponse().getStatus());
        assertEquals(403, sendJson(post(values), user, "{\"cdVal\":\"X\",\"cdNm\":\"차단\"}").getResponse().getStatus());
        assertEquals(403, sendJson(patch(values + "/1"), user, "{\"cdNm\":\"차단\",\"useYn\":\"Y\"}").getResponse().getStatus());
        jdbc.update("delete from tb_us_belon where co_id = 'ACME' and user_no = (select user_no from tb_us_user where user_id = 'reader@company.com')");
        assertEquals(204, sendJson(put("/api/session/company"), user, "{\"coId\":\"ITM\"}").getResponse().getStatus());
        assertEquals(201, sendJson(post(values), user, "{\"cdVal\":\"A.1\",\"cdNm\":\"승인\"}").getResponse().getStatus());
        assertEquals(409, sendJson(post(values), user, "{\"cdVal\":\"1\",\"cdNm\":\"중복\"}").getResponse().getStatus());
        assertEquals(200, sendJson(patch(values + "/A.1"), user, "{\"cdNm\":\"승인됨\",\"useYn\":\"N\"}").getResponse().getStatus());
        assertEquals(2, jdbc.queryForObject("select count(*) from tb_st_std_chg_hist where std_sbj_sp_cd = 'CODE_VALUE' and cd_val = 'A.1'",
                Integer.class));
        assertTrue(body(admin, domains + "?groupCd=CODE").contains("CHAR(1)"));
        assertTrue(body(admin, domains + "?usable=true").contains("VARCHAR(20)"));
        assertTrue(body(admin, "/api/codes/DOMAIN_CLASF_CD").contains("\"higherCdVal\":\"CODE\""));

        assertEquals(201, sendJson(post(words), admin, "{\"wordNm\":\"주문\",\"engAbbrNm\":\"ORD\"}").getResponse().getStatus());
        String classWord = "{\"wordNm\":\"번호\",\"engAbbrNm\":\"NO\",\"classWordYn\":\"Y\"";
        assertEquals(400, sendJson(post(words), admin, classWord + "}").getResponse().getStatus());
        assertEquals(400, sendJson(post(words), admin, classWord + ",\"domainClasfCd\":\"999\"}").getResponse().getStatus());
        assertEquals(201, sendJson(post(words), admin, classWord + ",\"domainClasfCd\":\"NO\"}").getResponse().getStatus());
        assertTrue(body(admin, words + "?name=NO").contains("\"domainClasfNm\":\"번호\""));
        long order = wordNo("주문");
        long seq = wordNo("번호");
        String composed = sendJson(post(terms + "/compositions"), admin, "{\"input\":\" 주문  번호 손님 \"}").getResponse()
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(composed.contains("ORD_NO_?"));
        assertTrue(composed.contains("\"representative\":\"고객\""));

        String term = "{\"wordNos\":[" + order + "," + seq + "],\"domainNo\":" + numberNo + "}";
        assertEquals(400, sendJson(post(terms), admin, term.replace(order + "," + seq, seq + "," + order)).getResponse().getStatus());
        assertEquals(201, sendJson(post(terms), admin, term).getResponse().getStatus());
        assertEquals(409, sendJson(post(terms), admin, term).getResponse().getStatus());
        long trm = no("trm_no", "tb_st_trm", "trm_nm", "주문번호");
        assertEquals(409, sendJson(patch(domains + "/" + numberNo), admin, "{\"status\":\"DISCARDED\",\"reason\":\"x\"}")
                .getResponse().getStatus());
        assertEquals(409, sendJson(patch(words + "/" + order), admin, "{\"status\":\"DISCARDED\",\"reason\":\"x\"}")
                .getResponse().getStatus());
        assertFalse(body(admin, terms + "/" + trm + "/validation").contains("false"));

        long customer = wordNo("고객");
        String together = "{\"wordNos\":[" + customer + "," + seq + "],\"newDomain\":{\"groupCd\":\"NO\",\"classCd\":\"NO\","
                + "\"dataTypeCd\":\"NUMERIC\",\"length\":10}}";
        assertEquals(201, sendJson(post(terms), admin, together).getResponse().getStatus());
        long second = no("trm_no", "tb_st_trm", "trm_nm", "고객번호");
        long together_domain = no("domain_no", "tb_st_domain", "domain_nm", "고객번호");

        jdbc.update("insert into tb_us_sbj_sys (sys_no, co_id, sys_nm, dbms_cd, reg_dttm, reg_user_no)"
                + " values (9001, 'ITM', '시험', 'POSTGRESQL', now(), 1)");
        jdbc.update("insert into tb_sc_tbl (tbl_no, sys_no, tbl_nm, tbl_eng_nm, del_yn, ver_no, reg_dttm, reg_user_no)"
                + " values (9001, 9001, '주문', 'ORD', 'N', 1, now(), 1)");
        jdbc.update("insert into tb_sc_column (column_no, tbl_no, column_seqno, column_nm, column_eng_nm, trm_no, domain_no,"
                + " pk_yn, nn_yn, del_yn, reg_dttm, reg_user_no, data_type_cd, data_lenth)"
                + " values (9001, 9001, 1, '주문번호', 'ORD_NO', ?, ?, 'Y', 'Y', 'N', now(), 1, 'VARCHAR', 20)",
                trm, numberNo);
        jdbc.update("insert into tb_sc_temp_tbl (temp_tbl_no, sys_no, tbl_no, org_ver_no, tbl_nm, tbl_eng_nm, wrk_user_no, reg_dttm,"
                + " reg_user_no, mod_dttm) values (9001, 9001, 9001, 1, '주문', 'ORD', 1, now(), 1, now())");
        jdbc.update("insert into tb_sc_temp_column (temp_column_no, temp_tbl_no, column_no, column_seqno, column_nm, trm_no, domain_no,"
                + " pk_yn, nn_yn, del_yn, reg_dttm, reg_user_no) values (9001, 9001, 9001, 1, '주문번호', ?, ?, 'Y', 'Y', 'N', now(), 1)",
                trm, numberNo);
        assertTrue(has(body(admin, terms + "?name=ord"), "\"usageCount\":1"));
        assertTrue(has(body(admin, domains + "?name=vc20"), "\"usageCount\":2"));
        assertUsageAndSearch(user, order, numberNo, trm);

        assertEquals(409, sendJson(patch(terms + "/" + trm), admin, "{\"status\":\"DISCARDED\",\"reason\":\"x\"}")
                .getResponse().getStatus());
        String definition = "{\"wordNos\":[" + order + "," + seq + "],\"domainNo\":" + numberNo + ",\"definition\":\"설명\",\"version\":\""
                + termVersion(admin, trm) + "\"}";
        assertEquals(200, sendJson(put(terms + "/" + trm), admin, definition).getResponse().getStatus());
        assertEquals(409, sendJson(put(terms + "/" + trm), admin, definition).getResponse().getStatus());
        assertTrue(has(sendJson(patch(terms + "/" + trm), admin, "{\"status\":\"UNUSABLE\",\"reason\":\"교체\"}").getResponse()
                .getContentAsString(), "\"adviceCount\":1"));
        assertEquals(1, jdbc.queryForObject("select count(*) from tb_ad_recm where column_no = 9001 and recm_stat_cd = 'UNCHECKED'",
                Integer.class));
        assertTrue(has(body(admin, terms + "?status=UNUSABLE"), "\"total\":1"));
        String domainFile = sheet(admin, domains + ".xlsx");
        assertTrue(domainFile.contains("번호_VC20|") && domainFile.contains("|VARCHAR(20)|"), domainFile);
        String termFile = sheet(admin, terms + ".xlsx?status=UNUSABLE");
        assertTrue(termFile.startsWith("용어 한글 단어 집합|용어명|영문명|정의|도메인|\n"), termFile);
        assertEquals(2, termFile.split("\n").length, termFile);
        assertTrue(termFile.split("\n")[1].split("[|]")[0].contains(" "), termFile);

        String change = "{\"wordNos\":[" + customer + "," + seq + "],\"domainNo\":" + numberNo + ",\"version\":\""
                + termVersion(admin, second) + "\"}";
        assertEquals(200, sendJson(put(terms + "/" + second), admin, change).getResponse().getStatus());
        assertEquals(204, sendJson(patch(domains + "/" + together_domain), admin, "{\"status\":\"DISCARDED\",\"reason\":\"x\"}")
                .getResponse().getStatus());
        assertEquals(200, sendJson(patch(terms + "/" + second), admin, "{\"status\":\"DISCARDED\",\"reason\":\"x\"}")
                .getResponse().getStatus());
        mvc.perform(get(terms + "/" + second).session(admin)).andExpect(status().isNotFound());

        mvc.perform(get("/domains").session(admin)).andExpect(status().isOk());
        mvc.perform(get("/terms").session(admin)).andExpect(status().isOk());
        MockHttpSession reader = loginAs("reader@company.com");
        mvc.perform(get("/terms").session(reader)).andExpect(status().isOk());
        assertEquals(409, sendJson(post(terms), reader, term).getResponse().getStatus());
    }

    @Test
    @Order(6)
    void targetSystemFlow() throws Exception {
        Assumptions.assumeTrue(adminCommandService.roleCount() == 3, "seed data is required");
        MockHttpSession admin = loginAs(ADMIN_ID);
        MockHttpSession reader = loginAs("reader@company.com");
        String systems = "/api/companies/ITM/systems";
        String portal = "{\"sysNm\":\"포털\",\"dbmsCd\":\"POSTGRESQL\"}";
        assertEquals(201, sendJson(post(systems), admin, portal).getResponse().getStatus());
        long sysNo = jdbc.queryForObject("select sys_no from tb_us_sbj_sys where sys_nm = '포털'", Long.class);

        String renamed = "{\"sysNm\":\"시험\",\"dbmsCd\":\"POSTGRESQL\",\"version\":\"" + systemVersion(admin, sysNo) + "\"}";
        assertEquals(409, sendJson(put(systems + "/" + sysNo), admin, renamed).getResponse().getStatus());
        assertEquals(200, sendJson(put(systems + "/" + sysNo), admin, renamed.replace("시험", "새 포털")).getResponse().getStatus());

        assertEquals(403, sendJson(delete(systems + "/" + sysNo), reader, "{}").getResponse().getStatus());
        assertEquals(409, sendJson(delete(systems + "/9001"), admin, "{}").getResponse().getStatus());
        assertEquals(204, sendJson(delete(systems + "/" + sysNo), admin, "{}").getResponse().getStatus());
        assertEquals(404, sendJson(delete(systems + "/" + sysNo), admin, "{}").getResponse().getStatus());
        assertFalse(body(admin, systems).contains("새 포털"));
        assertEquals(201, sendJson(post(systems), admin, portal.replace("포털", "새 포털")).getResponse().getStatus());
    }

    @Test
    @Order(7)
    void tableFlow() throws Exception {
        Assumptions.assumeTrue(adminCommandService.roleCount() == 3, "seed data is required");
        MockHttpSession admin = loginAs(ADMIN_ID);
        MockHttpSession reader = loginAs("reader@company.com");
        String company = "/api/companies/ITM";
        String tables = company + "/tables";
        String drafts = company + "/drafts";
        long domainNo = no("domain_no", "tb_st_domain", "domain_nm", "번호_VC20");
        String term = "{\"wordNos\":[" + wordNo("고객") + "," + wordNo("번호") + "],\"domainNo\":" + domainNo + "}";
        assertEquals(201, sendJson(post(company + "/terms"), admin, term).getResponse().getStatus());
        long trm = no("trm_no", "tb_st_trm", "trm_nm", "고객번호");

        String checked = sendJson(post(company + "/column-validations"), reader,
                "{\"columns\":[{\"columnNm\":\"고객번호\",\"columnEngNm\":\"x\"},{\"columnNm\":\"주문번호\"}]}")
                .getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(checked.contains("\"differs\":true"));
        assertTrue(checked.contains("용어문제,사용 불가 용어"));
        assertTrue(body(reader, company + "/terms?usable=true&keyword=고객").contains("VARCHAR(20)"));
        String[] many = java.util.stream.IntStream.rangeClosed(1, 1001)
                .mapToObj(i -> column(null, "컬럼" + i, "C" + i, null, null, "VARCHAR(20)", "N", "N")).toArray(String[]::new);
        assertEquals(400, sendJson(post(company + "/column-validations"), reader,
                "{\"columns\":[" + String.join(",", many) + "]}").getResponse().getStatus());
        assertEquals(200, sendJson(post(company + "/column-validations"), reader,
                "{\"columns\":[" + String.join(",", java.util.Arrays.copyOf(many, 1000)) + "]}").getResponse().getStatus());
        var tooMany = sendJson(post(tables), reader, table(null, "컬럼초과", "too_many", null, null, many)).getResponse();
        assertEquals(400, tooMany.getStatus());
        assertTrue(tooMany.getContentAsString(java.nio.charset.StandardCharsets.UTF_8).contains("1,000개 이하"));

        String key = column(null, "고객번호", "CUST_NO", trm, domainNo, "VARCHAR(20)", "Y", "N");
        String memo = column(null, "메모", "memo", null, null, "varchar(100)", "N", "N");
        String blocked = column(null, "주문번호", "ORD_NO", null, null, "VARCHAR(20)", "N", "N");
        assertEquals(400, sendJson(post(tables), reader, table(null, "배송", "dlv", null, null, key, blocked))
                .getResponse().getStatus());
        assertEquals(0, count("tb_sc_temp_tbl where tbl_nm = '배송'"));
        assertEquals(201, sendJson(post(tables), reader, table(null, " 배송 ", "dlv", null, null, key, memo))
                .getResponse().getStatus());
        long tblNo = jdbc.queryForObject("select tbl_no from tb_sc_tbl where tbl_nm = '배송'", Long.class);
        long keyNo = columnNo(tblNo, "고객번호");
        long memoNo = columnNo(tblNo, "메모");
        String url = tables + "/" + tblNo;
        String detail = body(reader, url);
        assertTrue(detail.contains("\"status\":\"REGISTERED\""));
        assertTrue(detail.contains("\"standard\":true"));
        assertTrue(detail.contains("\"dataType\":\"VARCHAR(100)\",\"dataTypeCd\":\"VARCHAR\",\"length\":100,\"scale\":null"));
        for (String wrong : new String[] { "TEXT(5)", "VARCHAR(5,2)", "NUMERIC(5,9)", "VARCHAR(0)", "VARCHAR2(5)" }) {
            String column = column(null, "오류", "WRONG", null, null, wrong, "N", "N");
            assertEquals(400, sendJson(post(tables), reader, table(null, "타입시험", "TYPE_TEST", null, null, column))
                    .getResponse().getStatus(), wrong);
        }
        assertTrue(detail.contains("용어문제"));
        assertTrue(has(body(reader, tables + "?name=dlv&nonStandard=true"), "\"nonStandardCount\":1"));
        assertEquals(409, sendJson(post(tables), admin, table(null, "배송", "OTHER", null, null, memo))
                .getResponse().getStatus());

        key = column(keyNo, "고객번호", "CUST_NO", trm, domainNo, "VARCHAR(20)", "Y", "N");
        memo = column(memoNo, "메모", "MEMO", null, null, "VARCHAR(100)", "N", "N");
        String note = column(null, "비고", "NOTE", null, null, "TEXT", "N", "N");
        assertEquals(400, sendJson(post(drafts), reader, table(tblNo, null, null, 1L, null, key))
                .getResponse().getStatus());
        assertEquals(201, sendJson(post(drafts), reader, table(tblNo, null, null, 1L, null, key, memo, note))
                .getResponse().getStatus());
        long draftNo = jdbc.queryForObject("select temp_tbl_no from tb_sc_temp_tbl where tbl_no = ?", Long.class, tblNo);
        assertTrue(body(reader, url).contains("비고"));
        assertFalse(body(admin, url).contains("비고"));
        assertTrue(body(admin, drafts + "/" + draftNo).contains("비고"));
        assertTrue(body(admin, drafts + "/" + draftNo).contains("\"dataType\":\"TEXT\""));
        assertEquals(409, sendJson(put(url), admin, table(tblNo, null, null, 1L, null, key, memo))
                .getResponse().getStatus());
        assertEquals(409, sendJson(delete(url + "?version=1"), admin, "{}").getResponse().getStatus());

        String swappedMemo = column(memoNo, "비고", "NOTE", null, null, "VARCHAR(100)", "N", "N");
        String swappedNote = column(null, "메모", "MEMO", null, null, "TEXT", "N", "N");
        assertEquals(200, sendJson(put(url), reader, table(tblNo, null, null, 1L, draftNo, key, swappedMemo, swappedNote))
                .getResponse().getStatus());
        assertEquals(0, count("tb_sc_temp_tbl where tbl_no = " + tblNo));
        assertEquals(2, version(tblNo));
        assertTrue(body(reader, url + "/history").contains("\"item\":\"논리명\""));
        long noteNo = columnNo(tblNo, "메모");

        String swappedNoteKept = column(noteNo, "메모", "MEMO", null, null, "TEXT", "N", "N");
        assertEquals(409, sendJson(put(url), reader, table(tblNo, null, null, 1L, null, key, swappedMemo, swappedNoteKept))
                .getResponse().getStatus());
        assertEquals(200, sendJson(put(url), reader, table(tblNo, null, null, 2L, null, key, swappedMemo, swappedNoteKept))
                .getResponse().getStatus());
        assertEquals(2, version(tblNo));
        String removed = swappedNoteKept.replace("\"deleteYn\":\"N\"", "\"deleteYn\":\"Y\"");
        assertEquals(200, sendJson(put(url), reader, table(tblNo, null, null, 2L, null, key, swappedMemo, removed))
                .getResponse().getStatus());
        assertEquals(3, version(tblNo));
        assertEquals(1, count("tb_sc_column where column_no = " + noteNo + " and del_yn = 'Y'"));

        assertEquals(201, sendJson(post(drafts), reader, table(tblNo, null, null, 3L, null, key, swappedMemo))
                .getResponse().getStatus());
        draftNo = jdbc.queryForObject("select temp_tbl_no from tb_sc_temp_tbl where tbl_no = ?", Long.class, tblNo);
        assertEquals(204, sendJson(delete(drafts + "/" + draftNo), admin, "{}").getResponse().getStatus());
        assertEquals(1, count("tb_sc_temp_tbl_proc_hist where proc_sp_cd = 'EDIT_CANCEL' and temp_tbl_no = " + draftNo));

        String fresh = column(null, "메모", "MEMO", null, null, null, "N", "N");
        assertEquals(201, sendJson(post(drafts), reader, table(null, "정산", "STL", null, null, fresh))
                .getResponse().getStatus());
        long newDraft = jdbc.queryForObject("select temp_tbl_no from tb_sc_temp_tbl where tbl_nm = '정산'", Long.class);
        String conflict = sendJson(post(drafts), admin, table(null, "정산", "STL2", null, null, fresh)).getResponse()
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(conflict.contains("작성자"));
        assertTrue(body(reader, tables + "?status=NEW_DRAFT").contains("정산"));
        String schema = sheet(reader, tables + ".xlsx");
        assertTrue(schema.contains("|배송|DLV|") && schema.contains("|정산|") && schema.contains("|VARCHAR(20)|Y|1|"), schema);
        assertFalse(sheet(admin, tables + ".xlsx").contains("|정산|"));
        assertEquals(400, sendJson(post(tables), reader, table(null, "정산", "STL", null, newDraft,
                column(null, "메모", "", null, null, null, "N", "N"))).getResponse().getStatus());
        assertEquals(200, sendJson(put(drafts + "/" + newDraft), reader, table(null, "정산", "STL", null, null, fresh))
                .getResponse().getStatus());
        assertEquals(201, sendJson(post(tables), reader, table(null, "정산", "STL", null, newDraft, fresh))
                .getResponse().getStatus());
        assertEquals(0, count("tb_sc_temp_tbl where temp_tbl_no = " + newDraft));

        assertEquals(201, sendJson(post(drafts), reader, table(null, "반품", "RTN", null, null, fresh))
                .getResponse().getStatus());
        newDraft = jdbc.queryForObject("select temp_tbl_no from tb_sc_temp_tbl where tbl_nm = '반품'", Long.class);
        assertEquals(204, sendJson(delete(drafts + "/" + newDraft), reader, "{}").getResponse().getStatus());
        assertEquals(1, count("tb_sc_temp_tbl_proc_hist where proc_sp_cd = 'NEW_DELETE' and temp_tbl_no = " + newDraft));

        assertEquals(201, sendJson(post(drafts), reader, table(tblNo, null, null, 3L, null, key, swappedMemo))
                .getResponse().getStatus());
        // 작업자는 임시저장 내용, 다른 사용자는 등록본을 받는다
        jdbc.update("update tb_sc_temp_column set column_desc = '임시설명' where column_nm = '비고' and temp_tbl_no"
                + " in (select temp_tbl_no from tb_sc_temp_tbl where tbl_no = ?)", tblNo);
        String mine = sheet(reader, tables + ".xlsx");
        String others = sheet(admin, tables + ".xlsx");
        assertTrue(mine.contains("|임시설명|"), mine);
        assertTrue(others.contains("|배송|DLV|") && !others.contains("|임시설명|"), others);
        assertEquals(409, sendJson(delete(url + "?version=2"), reader, "{}").getResponse().getStatus());
        assertEquals(204, sendJson(delete(url + "?version=3"), reader, "{}").getResponse().getStatus());
        assertEquals(1, count("tb_sc_temp_tbl_proc_hist where proc_sp_cd = 'TBL_DELETE' and tbl_no = " + tblNo));
        mvc.perform(get(url).session(reader)).andExpect(status().isNotFound());
        mvc.perform(get("/api/companies/NONE/tables").session(reader)).andExpect(status().isForbidden());
        mvc.perform(get("/tables").session(reader)).andExpect(status().isOk());
    }

    @Test
    @Order(16)
    void tableKeyFlow() throws Exception {
        Assumptions.assumeTrue(adminCommandService.roleCount() == 3, "seed data is required");
        MockHttpSession reader = loginAs("reader@company.com");
        String tables = "/api/companies/ITM/tables";
        String parentId = column(null, "부모번호", "PARENT_NO", null, null, "VARCHAR(20)", "Y", "N");
        String parentNm = column(null, "부모이름", "PARENT_NM", null, null, "VARCHAR(100)", "N", "N");
        String childId = column(null, "자식번호", "CHILD_NO", null, null, "VARCHAR(20)", "Y", "N");
        String childRef = column(null, "부모번호", "PARENT_NO", null, null, "VARCHAR(20)", "N", "N");
        String childMemo = column(null, "자식메모", "CHILD_MEMO", null, null, "VARCHAR(100)", "N", "N");
        assertEquals(201, sendJson(post(tables), reader, table(null, "키부모", "TB_KPARENT", null, null, parentId, parentNm))
                .getResponse().getStatus());
        assertEquals(201, sendJson(post(tables), reader,
                table(null, "키자식", "TB_KCHILD", null, null, childId, childRef, childMemo)).getResponse().getStatus());
        long parent = jdbc.queryForObject("select tbl_no from tb_sc_tbl where tbl_nm = '키부모'", Long.class);
        long child = jdbc.queryForObject("select tbl_no from tb_sc_tbl where tbl_nm = '키자식'", Long.class);
        long pNo = columnNo(parent, "부모번호");
        long pName = columnNo(parent, "부모이름");
        long cNo = columnNo(child, "자식번호");
        long cRef = columnNo(child, "부모번호");
        long cMemo = columnNo(child, "자식메모");
        String url = tables + "/" + child;

        String index = "{\"name\":\"ix_kchild_01\",\"uniqueYn\":\"N\",\"memo\":\"IDX_TS\",\"columns\":[{\"columnNo\":" + cMemo
                + ",\"sort\":\"DESC\"},{\"columnNo\":" + cRef + ",\"sort\":\"ASC\"}]}";
        assertEquals(201, sendJson(post(url + "/indexes"), reader, index).getResponse().getStatus());
        assertEquals(409, sendJson(post(url + "/indexes"), reader, index).getResponse().getStatus());
        assertEquals(400, sendJson(post(url + "/indexes"), reader, "{\"name\":\"IX_NONE\",\"columns\":[]}")
                .getResponse().getStatus());
        assertEquals(400, sendJson(post(url + "/indexes"), reader, "{\"name\":\"IX_OTHER\",\"columns\":[{\"columnNo\":"
                + pNo + ",\"sort\":\"ASC\"}]}").getResponse().getStatus());
        long idxNo = jdbc.queryForObject("select idx_no from tb_sc_idx where tbl_no = ?", Long.class, child);
        assertEquals(204, sendJson(put(url + "/indexes/" + idxNo), reader, index).getResponse().getStatus());
        assertEquals(2, count("tb_sc_idx_column where idx_no = " + idxNo));
        assertEquals(409, sendJson(post(url + "/indexes"), reader, index.replace("ix_kchild_01", "ix_kchild_02"))
                .getResponse().getStatus());
        assertEquals(409, sendJson(post(url + "/indexes"), reader, "{\"name\":\"IX_KCHILD_PK\",\"columns\":[{\"columnNo\":"
                + cNo + ",\"sort\":\"ASC\"}]}").getResponse().getStatus());

        String head = "{\"name\":\"FK_KCHILD_01\",\"refTableNo\":" + parent + ",\"deleteRule\":";
        String pair = ",\"columns\":[{\"columnNo\":" + cRef + ",\"refColumnNo\":";
        assertEquals(400, sendJson(post(url + "/foreign-keys"), reader, head + "\"NO_ACTION\"" + pair + pName + "}]}")
                .getResponse().getStatus());
        assertEquals(400, sendJson(post(url + "/foreign-keys"), reader, head + "\"SET_NULL\",\"columns\":[{\"columnNo\":"
                + cNo + ",\"refColumnNo\":" + pNo + "}]}").getResponse().getStatus());
        assertEquals(201, sendJson(post(url + "/foreign-keys"), reader, head + "\"SET_NULL\"" + pair + pNo + "}]}")
                .getResponse().getStatus());
        String parentUrl = tables + "/" + parent;
        assertEquals(400, sendJson(post(parentUrl + "/foreign-keys"), reader, head + "\"NO_ACTION\",\"columns\":[{\"columnNo\":"
                + pNo + ",\"refColumnNo\":" + pNo + "}]}").getResponse().getStatus());
        String keyColumns = body(reader, parentUrl + "/key-columns");
        assertTrue(keyColumns.contains("PARENT_NO") && !keyColumns.contains("PARENT_NM"), keyColumns);
        String second = "{\"name\":\"FK_KCHILD_02\",\"refTableNo\":" + parent + ",\"deleteRule\":\"NO_ACTION\",\"columns\":[{\"columnNo\":"
                + cMemo + ",\"refColumnNo\":" + pName + "}]}";
        String both = "{\"name\":\"UX_KPARENT_02\",\"uniqueYn\":\"Y\",\"columns\":[{\"columnNo\":" + pName
                + ",\"sort\":\"ASC\"},{\"columnNo\":" + pNo + ",\"sort\":\"ASC\"}]}";
        assertEquals(201, sendJson(post(parentUrl + "/indexes"), reader, both).getResponse().getStatus());
        assertEquals(400, sendJson(post(url + "/foreign-keys"), reader, second).getResponse().getStatus());
        String single = "{\"name\":\"UX_KPARENT_01\",\"uniqueYn\":\"Y\",\"columns\":[{\"columnNo\":" + pName
                + ",\"sort\":\"ASC\"}]}";
        assertEquals(201, sendJson(post(parentUrl + "/indexes"), reader, single).getResponse().getStatus());
        assertEquals(201, sendJson(post(url + "/foreign-keys"), reader, second).getResponse().getStatus());
        long uniqueNo = jdbc.queryForObject("select idx_no from tb_sc_idx where idx_eng_nm = 'UX_KPARENT_01'", Long.class);
        assertEquals(409, sendJson(delete(parentUrl + "/indexes/" + uniqueNo), reader, "{}").getResponse().getStatus());
        assertEquals(409, sendJson(put(parentUrl + "/indexes/" + uniqueNo), reader,
                single.replace("\"uniqueYn\":\"Y\"", "\"uniqueYn\":\"N\"")).getResponse().getStatus());
        String noPk = column(pNo, "부모번호", "PARENT_NO", null, null, "VARCHAR(20)", "N", "Y");
        String sameName = column(pName, "부모이름", "PARENT_NM", null, null, "VARCHAR(100)", "N", "N");
        assertEquals(409, sendJson(put(parentUrl), reader, table(parent, null, null, 1L, null, noPk, sameName))
                .getResponse().getStatus());
        String[] head2 = { "작업구분", "테이블명", "영문 테이블명", "테이블 정의", "컬럼 논리명", "컬럼 물리명", "도메인", "데이터타입", "PK", "NN",
                "기본값", "설명" };
        String blockedUpload = upload(reader, tables + "/upload/check?sysNo=9001", "schema.xlsx", xlsx(head2, new String[][] {
                { "컬럼수정", "키부모", "", "", "부모번호", "", "", "", "N", "", "", "" },
                { "컬럼수정", "키자식", "", "", "부모번호", "", "", "VARCHAR(30)", "", "", "", "" } }), null);
        assertTrue(has(blockedUpload, "\"errors\":2") && blockedUpload.contains("PK·유일 인덱스가 없어지므로")
                && blockedUpload.contains("타입·길이를 바꿀 수 없습니다"), blockedUpload);
        long bothNo = jdbc.queryForObject("select idx_no from tb_sc_idx where idx_eng_nm = 'UX_KPARENT_02'", Long.class);
        assertEquals(204, sendJson(delete(parentUrl + "/indexes/" + bothNo), reader, "{}").getResponse().getStatus());
        long secondNo = jdbc.queryForObject("select fk_no from tb_sc_fk where fk_eng_nm = 'FK_KCHILD_02'", Long.class);
        assertEquals(204, sendJson(delete(url + "/foreign-keys/" + secondNo), reader, "{}").getResponse().getStatus());
        assertEquals(204, sendJson(delete(parentUrl + "/indexes/" + uniqueNo), reader, "{}").getResponse().getStatus());

        String view = body(reader, url + "/keys");
        assertTrue(view.contains("IX_KCHILD_01") && view.contains("FK_KCHILD_01") && view.contains("\"sort\":\"DESC\""), view);
        assertTrue(has(body(reader, tables + "?name=TB_KCHILD"), "\"indexCount\":1,\"foreignKeyCount\":1"));

        String keptId = column(cNo, "자식번호", "CHILD_NO", null, null, "VARCHAR(20)", "Y", "N");
        String keptRef = column(cRef, "부모번호", "PARENT_NO", null, null, "VARCHAR(20)", "N", "N");
        String keptMemo = column(cMemo, "자식메모", "CHILD_MEMO", null, null, "VARCHAR(100)", "N", "N");
        String longRef = column(cRef, "부모번호", "PARENT_NO", null, null, "VARCHAR(30)", "N", "N");
        String requiredRef = column(cRef, "부모번호", "PARENT_NO", null, null, "VARCHAR(20)", "N", "Y");
        String droppedMemo = keptMemo.replace("\"deleteYn\":\"N\"", "\"deleteYn\":\"Y\"");
        for (String[] changed : new String[][] { { keptId, longRef, keptMemo }, { keptId, requiredRef, keptMemo },
                { keptId, keptRef, droppedMemo } }) {
            assertEquals(409, sendJson(put(url), reader, table(child, null, null, 1L, null, changed)).getResponse()
                    .getStatus());
        }
        String widerParent = column(pNo, "부모번호", "PARENT_NO", null, null, "VARCHAR(30)", "Y", "N");
        String keptName = column(pName, "부모이름", "PARENT_NM", null, null, "VARCHAR(100)", "N", "N");
        assertEquals(409, sendJson(put(tables + "/" + parent), reader,
                table(parent, null, null, 1L, null, widerParent, keptName)).getResponse().getStatus());
        assertEquals(409, sendJson(delete(tables + "/" + parent + "?version=1"), reader, "{}").getResponse().getStatus());
        String widerMemo = column(cMemo, "자식메모", "CHILD_MEMO", null, null, "VARCHAR(200)", "N", "N");
        assertEquals(200, sendJson(put(url), reader, table(child, null, null, 1L, null, keptId, keptRef, widerMemo))
                .getResponse().getStatus());

        assertEquals(201, sendJson(post("/api/companies/ITM/drafts"), reader,
                table(child, null, null, 2L, null, keptId, keptRef, widerMemo)).getResponse().getStatus());
        mvc.perform(get(url + "/keys").session(reader)).andExpect(status().isConflict());
        assertEquals(409, sendJson(delete(url + "/indexes/" + idxNo), reader, "{}").getResponse().getStatus());
        long draftNo = jdbc.queryForObject("select temp_tbl_no from tb_sc_temp_tbl where tbl_no = ?", Long.class, child);
        assertEquals(204, sendJson(delete("/api/companies/ITM/drafts/" + draftNo), reader, "{}").getResponse().getStatus());

        assertEquals(204, sendJson(delete(url + "/indexes/" + idxNo), reader, "{}").getResponse().getStatus());
        assertEquals(204, sendJson(delete(url + "?version=2"), reader, "{}").getResponse().getStatus());
        assertEquals(0, count("tb_sc_fk where tbl_no = " + child + " and del_yn = 'N'"));
        assertEquals(204, sendJson(delete(tables + "/" + parent + "?version=1"), reader, "{}").getResponse().getStatus());
        mvc.perform(get("/api/companies/NONE/tables/" + parent + "/keys").session(reader)).andExpect(status().isForbidden());
    }

    @Test
    void errorPages() throws Exception {
        for (String[] expected : new String[][] { { "403", "403" }, { "404", "404" }, { "405", "4xx" }, { "500", "5xx" } }) {
            String page = mvc.perform(get("/error").accept(org.springframework.http.MediaType.TEXT_HTML)
                    .requestAttr("jakarta.servlet.error.status_code", Integer.parseInt(expected[0])))
                    .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(page.contains("/img/error-" + expected[1] + ".svg"), page);
            mvc.perform(get("/img/error-" + expected[1] + ".svg")).andExpect(status().isOk());
        }
    }

    private static String text(MvcResult result) throws Exception {
        return result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
    }

    private long requested(MockHttpSession session, String url, String json) throws Exception {
        MvcResult result = sendJson(post(url), session, json);
        assertEquals(202, result.getResponse().getStatus(), text(result));
        return Long.parseLong(text(result).replaceAll("\\D", ""));
    }

    private int handle(MockHttpSession session, long rqtNo, String json) throws Exception {
        return sendJson(patch("/api/requests/" + rqtNo), session, json).getResponse().getStatus();
    }

    private String requestStatus(long rqtNo) {
        return jdbc.queryForObject("select rqt_stat_cd from tb_rq_rqt where rqt_no = ?", String.class, rqtNo);
    }

    private static String asked(String json) {
        return json.substring(0, json.length() - 1) + ",\"requestReason\":\"필요\"}";
    }

    @Test
    @Order(8)
    void standardRequestFlow() throws Exception {
        Assumptions.assumeTrue(adminCommandService.roleCount() == 3, "seed data is required");
        MockHttpSession admin = loginAs(ADMIN_ID);
        MockHttpSession reader = loginAs("reader@company.com");
        String company = "/api/companies/ITM";
        String words = company + "/words";
        String domains = company + "/domains";
        String terms = company + "/terms";
        String approve = "{\"status\":\"APPROVED\"}";
        String reject = "{\"status\":\"REJECTED\",\"reason\":\"다시\"}";

        String quantity = asked(word("수량", "QTY", "개수"));
        long wordRqt = requested(reader, words, quantity);
        assertEquals(409, sendJson(post(words), reader, quantity).getResponse().getStatus());
        assertEquals(409, sendJson(post(words), admin, word("수량", "QTY", "")).getResponse().getStatus());
        String waiting = body(reader, "/api/requests/" + wordRqt);
        assertTrue(waiting.contains("영문약어"));
        assertTrue(waiting.contains("\"canApprove\":false"));
        assertTrue(waiting.contains("\"canCancel\":true"));
        assertTrue(body(admin, "/api/requests/" + wordRqt).contains("\"canApprove\":true"));
        assertEquals(403, handle(reader, wordRqt, approve));
        assertEquals(200, handle(admin, wordRqt, approve));
        assertEquals(409, handle(admin, wordRqt, approve));
        long qty = wordNo("수량");
        assertEquals(1, count("tb_rq_word_rqt where rqt_no = " + wordRqt + " and word_no = " + qty));

        String change = "{\"engAbbrNm\":\"QTY\",\"engFullNm\":\"quantity\",\"forbiddenWords\":\"개수\",\"version\":\""
                + wordVersion(reader, qty) + "\",\"requestReason\":\"보완\"}";
        MvcResult changed = sendJson(put(words + "/" + qty), reader, change);
        assertEquals(202, changed.getResponse().getStatus(), text(changed));
        long changeRqt = Long.parseLong(text(changed).replaceAll("\\D", ""));
        assertEquals(409, sendJson(put(words + "/" + qty), reader, change).getResponse().getStatus());
        assertEquals(409, sendJson(put(words + "/" + qty), admin, change).getResponse().getStatus());
        assertEquals(409, sendJson(patch(words + "/" + qty), admin, "{\"status\":\"DISCARDED\",\"reason\":\"x\"}")
                .getResponse().getStatus());
        assertTrue(body(reader, words + "/" + qty).contains("\"pending\":true"));
        assertEquals(400, handle(admin, changeRqt, "{\"status\":\"REJECTED\"}"));
        assertEquals(200, handle(admin, changeRqt, reject));
        String rejected = body(reader, "/api/requests/" + changeRqt);
        assertTrue(rejected.contains("\"resubmit\":{\"targetNo\":" + qty));
        assertTrue(rejected.contains("quantity"));
        long again = Long.parseLong(text(sendJson(put(words + "/" + qty), reader, change)).replaceAll("\\D", ""));
        assertEquals(200, handle(admin, again, approve));
        String approved = body(admin, "/api/requests/" + again);
        assertTrue(approved.contains("\"item\":\"영문정식명\""));
        assertTrue(approved.contains("\"after\":\"quantity\""));

        String codes = asked("{\"domainNm\":\"처리상태코드\",\"groupCd\":\"CODE\",\"classCd\":\"CODE\",\"dataTypeCd\":\"CHAR\","
                + "\"length\":1,\"storeFormat\":\"9\",\"unit\":\"건\",\"codeValues\":[{\"cdVal\":\"1\",\"cdNm\":\"대기\"}]}");
        long domainRqt = requested(reader, domains, codes);
        assertTrue(body(reader, "/api/requests/" + domainRqt).contains("CHAR"));
        assertEquals(200, handle(admin, domainRqt, approve));
        long codeDomain = no("domain_no", "tb_st_domain", "domain_nm", "처리상태코드");
        assertEquals("9/건", jdbc.queryForObject(
                "select store_fmt_cnts || '/' || unit_nm from tb_st_domain where domain_no = " + codeDomain, String.class));
        assertTrue(body(admin, domains + "/" + codeDomain).contains("\"unit\":\"건\""));
        assertEquals(1, count("tb_st_cd_valid_val where domain_no = " + codeDomain));

        String together = asked("{\"wordNos\":[" + qty + "," + wordNo("번호") + "],\"newDomain\":{\"groupCd\":\"NO\","
                + "\"classCd\":\"NO\",\"dataTypeCd\":\"NUMERIC\",\"length\":5,\"unit\":\"개\"}}");
        long termRqt = requested(reader, terms, together);
        assertTrue(body(admin, "/api/requests/" + termRqt).contains("\"section\":\"도메인\""));
        assertEquals(200, handle(admin, termRqt, approve));
        long trm = no("trm_no", "tb_st_trm", "trm_nm", "수량번호");
        assertEquals("개", jdbc.queryForObject("select unit_nm from tb_st_domain where domain_nm = '수량번호'", String.class));
        assertEquals(1, count("tb_rq_trm_rqt where rqt_no = " + termRqt + " and trm_no = " + trm));

        String definition = "{\"wordNos\":[" + qty + "," + wordNo("번호") + "],\"domainNo\":"
                + no("domain_no", "tb_st_domain", "domain_nm", "수량번호") + ",\"definition\":\"새 설명\",\"version\":\""
                + termVersion(reader, trm) + "\",\"requestReason\":\"보완\"}";
        MvcResult termChange = sendJson(put(terms + "/" + trm), reader, definition);
        assertEquals(202, termChange.getResponse().getStatus(), text(termChange));
        long termChangeRqt = Long.parseLong(text(termChange).replaceAll("\\D", ""));
        assertTrue(body(reader, "/api/requests/" + termChangeRqt).contains("새 설명"));
        assertEquals(200, handle(admin, termChangeRqt, approve));
        assertTrue(body(admin, "/api/requests/" + termChangeRqt).contains("새 설명"));

        long classRqt = requested(reader, words,
                "{\"wordNm\":\"합계액\",\"engAbbrNm\":\"TOTAMT\",\"classWordYn\":\"Y\",\"domainClasfCd\":\"AMT\",\"requestReason\":\"r\"}");
        assertTrue(body(admin, "/api/requests/" + classRqt).contains("도메인분류"));
        assertEquals(200, sendJson(patch("/api/requests/" + classRqt), admin, "{\"status\":\"APPROVED\"}").getResponse().getStatus());
        assertEquals("AMT", jdbc.queryForObject("select domain_clasf_cd from tb_st_word where word_kornm = '합계액'", String.class));
        assertTrue(body(reader, company + "/search/words?keyword=TOTAMT").contains("\"domainClasfNm\":\"금액\""));
        long canceled = requested(reader, words, asked(word("취소", "CNCL", "")));
        assertEquals(200, handle(reader, canceled, "{\"status\":\"CANCELED\"}"));
        assertEquals("CANCELED", requestStatus(canceled));
        assertEquals("DISCARDED", jdbc.queryForObject("select std_stat_cd from tb_st_word where word_kornm = '취소'", String.class));

        long conflict = requested(reader, words, asked(word("충돌", "CLSH", "")));
        jdbc.update("update tb_st_word set std_stat_cd = 'DISCARDED' where word_kornm = '충돌' and std_stat_cd = 'WAIT'");
        assertEquals(409, handle(admin, conflict, approve));
        assertEquals("WAIT", requestStatus(conflict));

        long first = requested(reader, words, asked(word("일괄일", "BLK1", "")));
        long second = requested(reader, words, asked(word("일괄이", "BLK2", "")));
        String numbers = first + "," + conflict + "," + second;
        assertEquals(403, sendJson(patch("/api/requests"), reader, "{\"rqtNos\":[" + numbers + "],\"status\":\"APPROVED\"}")
                .getResponse().getStatus());
        assertEquals(400, sendJson(patch("/api/requests"), admin, "{\"rqtNos\":[" + numbers + "],\"status\":\"REJECTED\"}")
                .getResponse().getStatus());
        String bulk = text(sendJson(patch("/api/requests"), admin, "{\"rqtNos\":[" + numbers + "],\"status\":\"APPROVED\"}"));
        assertTrue(has(bulk, "\"success\":2"), bulk);
        assertTrue(bulk.contains("\"rqtNo\":" + conflict), bulk);
        assertEquals("APPROVED", requestStatus(first));
        assertEquals("APPROVED", requestStatus(second));
        assertEquals("WAIT", requestStatus(conflict));

        long waitingRqt = requested(reader, words,
                "{\"wordNm\":\"대기액\",\"engAbbrNm\":\"WAITAMT\",\"classWordYn\":\"Y\",\"domainClasfCd\":\"AMT\",\"requestReason\":\"r\"}");
        long waitingWord = jdbc.queryForObject(
                "select word_no from tb_st_word where word_kornm = '대기액' and std_stat_cd = 'WAIT'", Long.class);
        assertEquals(1, count("tb_rq_word_rqt where rqt_no = " + waitingRqt + " and word_no = " + waitingWord));
        assertTrue(!body(reader, words).contains("대기액"));
        assertEquals(409, sendJson(post(words), reader, asked(word("대기액", "WAITAMT", ""))).getResponse().getStatus());
        long waitingTerm = requested(reader, terms, asked("{\"wordNos\":[" + waitingWord + "],\"domainNo\":"
                + no("domain_no", "tb_st_domain", "domain_nm", "수량번호") + "}"));
        assertEquals("WAIT", jdbc.queryForObject("select std_stat_cd from tb_st_trm where trm_nm = '대기액'", String.class));
        assertTrue(!body(reader, terms).contains("대기액"));
        assertEquals(409, handle(admin, waitingTerm, approve));
        assertEquals(200, handle(admin, waitingRqt, reject));
        assertEquals("DISCARDED", jdbc.queryForObject("select std_stat_cd from tb_st_word where word_no = ?", String.class,
                waitingWord));
        assertTrue(body(admin, "/api/requests/" + waitingTerm).contains("승인 불가"));
        assertEquals(409, handle(admin, waitingTerm, approve));
        assertEquals("WAIT", requestStatus(waitingTerm));
        assertEquals(200, handle(admin, waitingTerm, reject));
        assertEquals("DISCARDED", jdbc.queryForObject("select std_stat_cd from tb_st_trm where trm_nm = '대기액'", String.class));

        String pendingDomain = asked("{\"domainNm\":\"대기도메인\",\"groupCd\":\"NO\",\"classCd\":\"NO\","
                + "\"dataTypeCd\":\"NUMERIC\",\"length\":5,\"unit\":\"개\"}");
        long waitingDomainRqt = requested(reader, domains, pendingDomain);
        long waitingDomain = jdbc.queryForObject(
                "select domain_no from tb_st_domain where domain_nm = '대기도메인' and std_stat_cd = 'WAIT'", Long.class);
        assertEquals(1, count("tb_rq_domain_rqt where rqt_no = " + waitingDomainRqt + " and domain_no = " + waitingDomain));
        assertTrue(!body(reader, domains).contains("대기도메인"));
        assertTrue(!body(reader, domains + "?usable=true").contains("대기도메인"));
        assertTrue(body(reader, domains + "?usable=true&waiting=true").contains("대기도메인"));
        assertEquals(409, sendJson(post(domains), admin, pendingDomain).getResponse().getStatus());
        long domainTerm = requested(reader, terms, asked("{\"wordNos\":[" + wordNo("합계액") + "],\"domainNo\":"
                + waitingDomain + "}"));
        assertEquals(409, handle(admin, domainTerm, approve));
        assertEquals(200, handle(admin, waitingDomainRqt, reject));
        assertEquals("DISCARDED", jdbc.queryForObject("select std_stat_cd from tb_st_domain where domain_no = ?",
                String.class, waitingDomain));
        assertTrue(body(admin, "/api/requests/" + domainTerm).contains("승인 불가"));
        assertEquals(409, handle(admin, domainTerm, approve));
        assertEquals(200, handle(admin, domainTerm, reject));

        String togetherDomain = "\"newDomain\":{\"groupCd\":\"NO\",\"classCd\":\"NO\",\"dataTypeCd\":\"NUMERIC\",\"length\":5,\"unit\":\"개\"}";
        long approvedWordRqt = requested(reader, words,
                "{\"wordNm\":\"승인액\",\"engAbbrNm\":\"APVAMT\",\"classWordYn\":\"Y\",\"domainClasfCd\":\"AMT\",\"requestReason\":\"r\"}");
        long approvedWord = jdbc.queryForObject(
                "select word_no from tb_st_word where word_kornm = '승인액' and std_stat_cd = 'WAIT'", Long.class);
        long approvedTermRqt = requested(reader, terms,
                asked("{\"wordNos\":[" + approvedWord + "]," + togetherDomain + "}"));
        assertEquals("WAIT", jdbc.queryForObject("select std_stat_cd from tb_st_domain where domain_nm = '승인액'", String.class));
        assertEquals(1, count("tb_rq_domain_rqt where rqt_no = " + approvedTermRqt + " and domain_no is not null"));
        assertEquals(409, handle(admin, approvedTermRqt, approve));
        assertEquals(200, handle(admin, approvedWordRqt, approve));
        assertEquals(200, handle(admin, approvedTermRqt, approve));
        assertEquals("ACTIVE", jdbc.queryForObject("select std_stat_cd from tb_st_trm where trm_nm = '승인액'", String.class));
        assertEquals("ACTIVE", jdbc.queryForObject("select std_stat_cd from tb_st_domain where domain_nm = '승인액'", String.class));
        long droppedTermRqt = requested(reader, terms,
                asked("{\"wordNos\":[" + wordNo("합계액") + "]," + togetherDomain + "}"));
        assertEquals("WAIT", jdbc.queryForObject("select std_stat_cd from tb_st_domain where domain_nm = '합계액'", String.class));
        assertEquals(200, handle(admin, droppedTermRqt, reject));
        assertEquals("DISCARDED", jdbc.queryForObject("select std_stat_cd from tb_st_domain where domain_nm = '합계액'", String.class));
        assertEquals("DISCARDED", jdbc.queryForObject("select t.std_stat_cd from tb_st_trm t"
                + " join tb_rq_trm_rqt r on r.trm_no = t.trm_no where r.rqt_no = ?", String.class, droppedTermRqt));
        long canceledDomain = requested(reader, domains, asked("{\"domainNm\":\"취소도메인\",\"groupCd\":\"NO\","
                + "\"classCd\":\"NO\",\"dataTypeCd\":\"NUMERIC\",\"length\":5}"));
        assertEquals(200, handle(reader, canceledDomain, "{\"status\":\"CANCELED\"}"));
        assertEquals("DISCARDED", jdbc.queryForObject("select std_stat_cd from tb_st_domain where domain_nm = '취소도메인'",
                String.class));

        assertTrue(body(reader, "/api/requests?view=mine&category=STANDARD").contains("일괄일"));
        assertTrue(body(admin, "/api/requests?view=approval&category=STANDARD&status=WAIT").contains("충돌"));
        for (String path : new String[] { "/my-requests", "/words", "/domains", "/terms", "/portal" }) {
            mvc.perform(get(path).session(reader)).andExpect(status().isOk());
        }
        mvc.perform(get("/approvals").session(admin)).andExpect(status().isOk());
    }

    @Test
    @Order(9)
    void userAndDraftManagementFlow() throws Exception {
        Assumptions.assumeTrue(adminCommandService.roleCount() == 3, "seed data is required");
        MockHttpSession admin = loginAs(ADMIN_ID);
        MockHttpSession reader = loginAs("reader@company.com");

        mvc.perform(get("/users").session(admin)).andExpect(status().isOk());
        mvc.perform(get("/users").session(reader)).andExpect(status().isForbidden());
        mvc.perform(get("/api/users").session(reader)).andExpect(status().isForbidden());

        String add = "{\"userNm\":\"추가\",\"userId\":\"added@company.com\",\"password\":\"" + PASSWORD
                + "\",\"passwordConfirm\":\"" + PASSWORD + "\",\"admin\":false,\"coId\":\"ITM\",\"roleCd\":\"USER\",\"beginDt\":\""
                + LocalDate.now() + "\",\"endDt\":\"" + END_FIRST + "\"}";
        MvcResult added = sendJson(post("/api/users"), admin, add);
        assertEquals(201, added.getResponse().getStatus(), text(added));
        long userNo = jdbc.queryForObject("select user_no from tb_us_user where user_id = 'added@company.com'", Long.class);
        long belonNo = jdbc.queryForObject("select belon_no from tb_us_belon where user_no = ?", Long.class, userNo);
        assertTrue(body(admin, "/api/users?coId=ITM&name=추가").contains("added@company.com"));
        assertTrue(body(admin, "/api/users/" + userNo).contains("\"canReset\":true"));
        assertEquals(204, sendJson(patch("/api/users/" + userNo + "/memberships/" + belonNo), admin,
                "{\"endDt\":\"" + END_SECOND + "\"}").getResponse().getStatus());
        assertEquals(201, sendJson(post("/api/users/" + userNo + "/password-resets"), admin, "{}").getResponse().getStatus());
        jdbc.update("update tb_us_user set lck_yn = 'Y' where user_no = ?", userNo);
        assertEquals(204, sendJson(patch("/api/users/" + userNo), admin, "{\"locked\":false}").getResponse().getStatus());

        String company = "/api/companies/ITM";
        String drafts = company + "/drafts";
        assertEquals(201, sendJson(post(drafts), reader, table(null, "작업자", "WRK", null, null,
                column(null, "메모", "MEMO", null, null, null, "N", "N"))).getResponse().getStatus());
        long draftNo = jdbc.queryForObject("select temp_tbl_no from tb_sc_temp_tbl where tbl_nm = '작업자'", Long.class);
        mvc.perform(get("/drafts").session(admin)).andExpect(status().isOk());
        mvc.perform(get("/drafts").session(reader)).andExpect(status().isForbidden());
        mvc.perform(get(drafts).session(reader)).andExpect(status().isForbidden());
        assertTrue(body(admin, drafts).contains("작업자"));
        assertTrue(body(admin, drafts + "/" + draftNo + "/worker-candidates").contains("added@company.com"));
        assertEquals(204, sendJson(put(drafts + "/" + draftNo + "/worker"), admin,
                "{\"userNo\":" + userNo + ",\"reason\":\"인계\"}").getResponse().getStatus());
        assertEquals(userNo, jdbc.queryForObject("select wrk_user_no from tb_sc_temp_tbl where temp_tbl_no = ?", Long.class,
                draftNo));
        assertEquals(204, sendJson(delete("/api/users/" + userNo + "/memberships/" + belonNo), admin, "{}")
                .getResponse().getStatus());
        assertEquals(204, sendJson(delete(drafts + "/" + draftNo), admin, "{}").getResponse().getStatus());
    }

    @Test
    @Order(10)
    void adviceFlow() throws Exception {
        Assumptions.assumeTrue(adminCommandService.roleCount() == 3, "seed data is required");
        MockHttpSession admin = loginAs(ADMIN_ID);
        MockHttpSession reader = loginAs("reader@company.com");
        String company = "/api/companies/ITM";
        String advices = company + "/advices";
        String tables = company + "/tables";
        String drafts = company + "/drafts";
        String memo = column(null, "메모", "MEMO", null, null, "VARCHAR(10)", "N", "N");
        assertEquals(201, sendJson(post(tables), reader, table(null, "권고대상", "ADV_T", null, null, memo))
                .getResponse().getStatus());
        long tblNo = jdbc.queryForObject("select tbl_no from tb_sc_tbl where tbl_nm = '권고대상'", Long.class);
        long memoNo = columnNo(tblNo, "메모");

        String two = advice("tableNo", tblNo, "TABLE", "테이블 정의 보완") + ","
                + advice("columnNo", memoNo, "COLUMN", "표준 용어 적용");
        assertEquals(403, sendJson(post(advices), reader, batch(two)).getResponse().getStatus());
        MvcResult mixed = sendJson(post(advices), admin, batch(two + "," + advice("tableNo", tblNo, "COLUMN", "x")));
        assertEquals(400, mixed.getResponse().getStatus());
        assertTrue(text(mixed).contains("3번째"));
        assertEquals(404, sendJson(post(advices), admin, batch(advice("tableNo", 999999L, "TABLE", "x")))
                .getResponse().getStatus());
        assertEquals(0, count("tb_ad_recm where tbl_no = " + tblNo));
        assertEquals(201, sendJson(post(advices), admin, batch(two)).getResponse().getStatus());
        assertTrue(has(body(reader, advices + "?tableNo=" + tblNo), "\"total\":2"));
        assertTrue(has(body(reader, advices + "?tableName=권고대&status=UNCHECKED"), "\"total\":2"));
        assertTrue(has(body(reader, "/api/advices?tableName=권고대상"), "\"total\":2"));
        assertTrue(body(reader, "/api/advices?card=true").contains("권고대상"));
        mvc.perform(get("/api/companies/NONE/advices").session(reader)).andExpect(status().isForbidden());
        mvc.perform(get("/advices").session(reader)).andExpect(status().isOk());

        long adviceNo = jdbc.queryForObject("select recm_no from tb_ad_recm where column_no = ?", Long.class, memoNo);
        String url = advices + "/" + adviceNo;
        assertEquals(204, sendJson(patch(url), reader, "{\"status\":\"IN_PROGRESS\"}").getResponse().getStatus());
        assertEquals(409, sendJson(patch(url), admin, "{\"status\":\"IN_PROGRESS\"}").getResponse().getStatus());
        assertEquals(204, sendJson(patch(url), admin, "{\"status\":\"DONE\"}").getResponse().getStatus());
        assertEquals(409, sendJson(patch(url), reader, "{\"status\":\"DONE\"}").getResponse().getStatus());
        String done = body(reader, url);
        assertTrue(done.contains("\"finishKind\":\"PROCESSED\""));
        assertFalse(done.contains("\"processorNm\":null"));
        assertFalse(done.contains("\"finisherNm\":null"));

        // 다른 사람의 신규 임시저장에 단 권고는 USER에게 보이지 않다가 등록하면 보인다(LR-34)
        assertEquals(201, sendJson(post(drafts), admin, table(null, "숨은대상", "HID_T", null, null, memo))
                .getResponse().getStatus());
        long draftNo = jdbc.queryForObject("select temp_tbl_no from tb_sc_temp_tbl where tbl_nm = '숨은대상'", Long.class);
        long tempColumnNo = jdbc.queryForObject("select temp_column_no from tb_sc_temp_column where temp_tbl_no = ?",
                Long.class, draftNo);
        assertEquals(201, sendJson(post(advices), admin, batch(advice("draftNo", draftNo, "TABLE", "숨은 테이블") + ","
                + advice("draftColumnNo", tempColumnNo, "COLUMN", "숨은 컬럼"))).getResponse().getStatus());
        long hidden = jdbc.queryForObject("select recm_no from tb_ad_recm where temp_column_no = ?", Long.class, tempColumnNo);
        assertTrue(has(body(admin, advices + "?draftNo=" + draftNo), "\"total\":2"));
        assertTrue(has(body(reader, advices + "?tableName=숨은대상"), "\"total\":0"));
        mvc.perform(get(advices + "/" + hidden).session(reader)).andExpect(status().isNotFound());
        assertEquals(404, sendJson(patch(advices + "/" + hidden), reader, "{\"status\":\"DONE\"}")
                .getResponse().getStatus());
        String kept = memo.replace("{\"columnNo\"", "{\"tempColumnNo\":" + tempColumnNo + ",\"columnNo\"");
        assertEquals(201, sendJson(post(tables), admin, table(null, "숨은대상", "HID_T", null, draftNo, kept))
                .getResponse().getStatus());
        long hiddenTbl = jdbc.queryForObject("select tbl_no from tb_sc_tbl where tbl_nm = '숨은대상'", Long.class);
        assertTrue(has(body(reader, advices + "?tableName=숨은대상&status=UNCHECKED"), "\"total\":2"));
        assertEquals(1, count("tb_ad_recm where tbl_no = " + hiddenTbl + " and column_no = " + columnNo(hiddenTbl, "메모")
                + " and temp_column_no is null and temp_tbl_no is null"));

        // 대상을 지우면 삭제한 사용자가 완료한 것으로 남는다
        assertEquals(204, sendJson(delete(tables + "/" + hiddenTbl + "?version=1"), reader, "{}").getResponse().getStatus());
        assertEquals(2, count("tb_ad_recm where tbl_no = " + hiddenTbl
                + " and fin_sp_cd = 'TARGET_DELETED' and fin_user_no is not null"));
        assertEquals(409, sendJson(post(advices), admin, batch(advice("tableNo", hiddenTbl, "TABLE", "x")))
                .getResponse().getStatus());

        assertEquals(201, sendJson(post(drafts), reader, table(null, "취소대상", "CNL_T", null, null, memo))
                .getResponse().getStatus());
        draftNo = jdbc.queryForObject("select temp_tbl_no from tb_sc_temp_tbl where tbl_nm = '취소대상'", Long.class);
        assertEquals(201, sendJson(post(advices), admin, batch(advice("draftNo", draftNo, "TABLE", "곧 사라짐")))
                .getResponse().getStatus());
        assertTrue(has(body(reader, advices + "?draftNo=" + draftNo), "\"total\":1"));
        assertEquals(204, sendJson(delete(drafts + "/" + draftNo), reader, "{}").getResponse().getStatus());
        assertEquals(1, count("tb_ad_recm where sbj_tbl_nm = '취소대상' and fin_sp_cd = 'TARGET_DELETED'"
                + " and temp_tbl_no is null and fin_user_no is not null"));
    }

    private static String advice(String key, long no, String kind, String content) {
        return "{\"" + key + "\":" + no + ",\"kind\":\"" + kind + "\",\"content\":\"" + content + "\"}";
    }

    private static String batch(String advices) {
        return "{\"advices\":[" + advices + "]}";
    }

    private static String quoted(String value) {
        return value == null ? "null" : "\"" + value + "\"";
    }

    private static String typeJson(String type) {
        if (type == null) {
            return "\"dataTypeCd\":null";
        }
        String[] parts = type.toUpperCase(java.util.Locale.ROOT).split("[(,)]");
        return "\"dataTypeCd\":\"" + parts[0] + "\",\"length\":" + (parts.length > 1 ? parts[1] : "null")
                + ",\"scale\":" + (parts.length > 2 ? parts[2] : "null");
    }

    @Test
    @Order(17)
    void ddlFlow() throws Exception {
        Assumptions.assumeTrue(adminCommandService.roleCount() == 3, "seed data is required");
        MockHttpSession reader = loginAs("reader@company.com");
        String tables = "/api/companies/ITM/tables";
        String[] types = { "NUMERIC(4)", "NUMERIC(9)", "NUMERIC(18)", "NUMERIC(20)", "NUMERIC(12,2)", "CHAR(1)", "TEXT",
                "DATE", "TIME", "TIMESTAMP", "BLOB", "CLOB", "BOOLEAN" };
        String[] parentColumns = new String[types.length + 1];
        parentColumns[0] = column(null, "생성번호", "GEN_NO", null, null, "VARCHAR(20)", "Y", "N");
        for (int index = 0; index < types.length; index++) {
            parentColumns[index + 1] = column(null, "생성값" + index, "VAL_" + index, null, null, types[index], "N", "N");
        }
        assertEquals(201, sendJson(post(tables), reader, table(null, "생성부모", "TB_GPARENT", null, null, parentColumns))
                .getResponse().getStatus());
        assertEquals(201, sendJson(post(tables), reader, table(null, "생성자식", "TB_GCHILD", null, null,
                column(null, "생성자식번호", "SUB_NO", null, null, "VARCHAR(20)", "Y", "N"),
                column(null, "생성번호", "GEN_NO", null, null, "VARCHAR(20)", "N", "N"))).getResponse().getStatus());
        long parent = jdbc.queryForObject("select tbl_no from tb_sc_tbl where tbl_nm = '생성부모'", Long.class);
        long child = jdbc.queryForObject("select tbl_no from tb_sc_tbl where tbl_nm = '생성자식'", Long.class);
        long parentKey = columnNo(parent, "생성번호");
        long childKey = columnNo(child, "생성번호");
        String[][] defaults = { { "생성값0", "0" }, { "생성값5", "'N'" }, { "생성값9", "now()" },
                { "생성값6", "x'); DROP TABLE tb_gparent; --" }, { "생성값7", "1 \\! echo" } };
        for (String[] value : defaults) {
            jdbc.update("update tb_sc_column set base_val_cnts = ?, column_desc = ? where tbl_no = ? and column_nm = ?",
                    value[1], "작은따옴표 ' 와 \\ 와\n두 번째 줄", parent, value[0]);
        }
        String url = tables + "/" + child;
        assertEquals(201, sendJson(post(url + "/indexes"), reader, "{\"name\":\"IX_GCHILD_01\",\"uniqueYn\":\"Y\",\"memo\":"
                + "\"TABLESPACE X\\nDROP TABLE tb_gchild;\",\"columns\":[{\"columnNo\":" + childKey + ",\"sort\":\"DESC\"}]}")
                .getResponse().getStatus());
        assertEquals(201, sendJson(post(url + "/foreign-keys"), reader, "{\"name\":\"FK_GCHILD_01\",\"refTableNo\":" + parent
                + ",\"deleteRule\":\"CASCADE\",\"columns\":[{\"columnNo\":" + childKey + ",\"refColumnNo\":" + parentKey
                + "}]}").getResponse().getStatus());

        MockHttpSession admin = loginAs(ADMIN_ID);
        String api = "/api/companies/ITM";
        String filter = "?sysNo=9001&name=TB_G&status=&nonStandard=false";
        String summary = body(admin, api + "/ddl-summary" + filter);
        assertTrue(has(summary, "\"tableCount\":2,\"columnCount\":16,\"indexCount\":1,\"foreignKeyCount\":1")
                && summary.contains("\"supported\":true"), summary);

        String all = api + "/ddl.sql" + filter + "&tables=true&indexes=true&foreignKeys=true";
        mvc.perform(get(api + "/ddl-summary" + filter).session(reader)).andExpect(status().isForbidden());
        mvc.perform(post(all).with(csrf()).session(reader).param("purpose", "통합 테스트")).andExpect(status().isForbidden());
        int before = count("tb_ad_file_dnld where trgt_sp_cd = 'DDL'");
        mvc.perform(post(all).with(csrf()).session(admin)).andExpect(status().isBadRequest());
        mvc.perform(post(api + "/ddl.sql" + filter).with(csrf()).session(admin).param("purpose", "통합 테스트"))
                .andExpect(status().isBadRequest());
        assertEquals(before, count("tb_ad_file_dnld where trgt_sp_cd = 'DDL'"));
        var response = mvc.perform(post(all).with(csrf()).session(admin).param("purpose", "통합 테스트"))
                .andExpect(status().isOk()).andReturn().getResponse();
        String sql = new String(response.getContentAsByteArray(), java.nio.charset.StandardCharsets.UTF_8);
        java.nio.file.Files.writeString(java.nio.file.Path.of("build", "ddl-it.sql"), sql);
        assertTrue(response.getHeader("Content-Disposition").contains(".sql"), response.getHeader("Content-Disposition"));
        assertTrue(sql.contains("CREATE TABLE TB_GPARENT") && sql.contains("CREATE UNIQUE INDEX IX_GCHILD_01")
                && sql.contains("(GEN_NO DESC)") && sql.contains("-- DROP TABLE tb_gchild;")
                && sql.contains("REFERENCES TB_GPARENT (GEN_NO) ON DELETE CASCADE")
                && sql.contains("-- 기본값 확인 필요 VAL_6") && !sql.contains("DEFAULT x") && !sql.contains("DEFAULT 1 "), sql);
        assertEquals(before + 1, count("tb_ad_file_dnld where trgt_sp_cd = 'DDL' and tot_cnt = 4"));

        assertTrue(sql.contains("-- 생성 대상: 테이블 2개(컬럼 16개), 인덱스 1개, FK 1개"), sql);
        mvc.perform(post(all).with(csrf()).session(admin).param("purpose", "가".repeat(501))).andExpect(status().isOk());
        assertEquals(1, count("tb_ad_file_dnld where trgt_sp_cd = 'DDL' and prps_cnts = repeat('가', 490)"));

        var onlyKeys = mvc.perform(post(api + "/ddl.sql" + filter + "&foreignKeys=true").with(csrf()).session(admin)
                .param("purpose", "통합 테스트")).andExpect(status().isOk()).andReturn().getResponse();
        String keys = new String(onlyKeys.getContentAsByteArray(), java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(keys.contains("ALTER TABLE TB_GCHILD") && !keys.contains("CREATE ")
                && keys.contains("-- 생성 대상: FK 1개\n"), keys);

        mvc.perform(get("/api/companies/ITM/ddl-summary?sysNo=999999&nonStandard=false").session(admin))
                .andExpect(status().isNotFound());
        jdbc.update("update tb_us_sbj_sys set dbms_cd = 'ORACLE' where sys_no = 9001");
        assertTrue(body(admin, api + "/ddl-summary" + filter).contains("\"supported\":true"));
        String oracle = ddl(admin, all);
        assertTrue(oracle.contains("GEN_NO VARCHAR2(20 CHAR) NOT NULL") && oracle.contains("VAL_0 NUMBER(4) DEFAULT 0")
                && oracle.contains("VAL_4 NUMBER(12,2)") && oracle.contains("VAL_6 CLOB") && oracle.contains("VAL_8 DATE")
                && oracle.contains("VAL_10 BLOB") && oracle.contains("VAL_12 CHAR(1)")
                && oracle.contains("COMMENT ON COLUMN TB_GPARENT.VAL_0 IS '생성값0 - 작은따옴표 '' 와 \\ 와 두 번째 줄';")
                && oracle.contains("REFERENCES TB_GPARENT (GEN_NO) ON DELETE CASCADE") && !oracle.contains("SET DEFINE"), oracle);
        jdbc.update("update tb_sc_column set column_desc = 'A&B' where tbl_no = ? and column_nm = '생성값1'", parent);
        assertTrue(ddl(admin, all).contains("\nSET DEFINE OFF\n"));
        jdbc.update("update tb_sc_column set base_val_cnts = '''a\\''' where tbl_no = ? and column_nm = '생성값1'", parent);
        for (String dbms : new String[] { "MYSQL", "MARIADB" }) {
            jdbc.update("update tb_us_sbj_sys set dbms_cd = ? where sys_no = 9001", dbms);
            String mysql = ddl(admin, all);
            assertTrue(mysql.contains("GEN_NO VARCHAR(20) NOT NULL COMMENT '생성번호'") && mysql.contains("VAL_0 SMALLINT DEFAULT 0")
                    && mysql.contains("VAL_1 INT COMMENT") && mysql.contains("-- 기본값 확인 필요 VAL_1: 'a\\'")
                    && mysql.contains("VAL_3 DECIMAL(20)") && mysql.contains("VAL_9 DATETIME(6) DEFAULT now()")
                    && mysql.contains("VAL_10 LONGBLOB") && mysql.contains("VAL_11 LONGTEXT") && mysql.contains("VAL_12 TINYINT(1)")
                    && mysql.contains("'생성값0 - 작은따옴표 '' 와 \\\\ 와\n두 번째 줄'") && mysql.contains("\n) COMMENT='생성부모';")
                    && !mysql.contains("COMMENT ON"), mysql);
        }
        jdbc.update("update tb_us_sbj_sys set dbms_cd = 'MSSQL' where sys_no = 9001");
        String mssql = ddl(admin, all);
        assertTrue(mssql.contains("GEN_NO NVARCHAR(20) NOT NULL") && mssql.contains("VAL_1 INT") && mssql.contains("VAL_5 NCHAR(1) DEFAULT 'N'")
                && mssql.contains("VAL_6 NVARCHAR(MAX)") && mssql.contains("VAL_9 DATETIME2(6)") && mssql.contains("VAL_10 VARBINARY(MAX)")
                && mssql.contains("VAL_12 BIT")
                && mssql.contains("EXEC sp_addextendedproperty N'MS_Description', N'생성값0 - 작은따옴표 '' 와 \\ 와 두 번째 줄', N'SCHEMA', N'dbo', N'TABLE', N'TB_GPARENT', N'COLUMN', N'VAL_0';")
                && mssql.contains("REFERENCES TB_GPARENT (GEN_NO) ON DELETE CASCADE") && !mssql.contains("COMMENT ON"), mssql);
        jdbc.update("update tb_us_sbj_sys set dbms_cd = 'UNKNOWN' where sys_no = 9001");
        assertTrue(body(admin, api + "/ddl-summary" + filter).contains("\"supported\":false"));
        mvc.perform(post(all).with(csrf()).session(admin).param("purpose", "통합 테스트")).andExpect(status().isBadRequest());
        jdbc.update("update tb_us_sbj_sys set dbms_cd = 'POSTGRESQL' where sys_no = 9001");
    }

    @Test
    @Order(18)
    void bisTermFlow() throws Exception {
        Assumptions.assumeTrue(adminCommandService.roleCount() == 3, "seed data is required");
        MockHttpSession reader = loginAs("reader@company.com");
        String api = "/api/companies/ITM";
        String url = api + "/bis-terms";
        String page = mvc.perform(get("/bis-terms").session(reader)).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString();
        assertTrue(page.contains("id=\"editPane\"") && page.indexOf(">통합검색<") < page.indexOf(">사전<")
                && page.indexOf(">사전<") < page.indexOf(">업무용어<"), page);
        mvc.perform(get("/search").session(reader)).andExpect(status().isOk());

        String form = "{\"name\":\"개구\",\"engName\":\"aperture\",\"alias\":\"\",\"useYn\":\"Y\",\"definition\":\"방사 통로\"}";
        assertEquals(201, sendJson(post(url), reader, form).getResponse().getStatus());
        assertEquals(409, sendJson(post(url), reader, form).getResponse().getStatus());
        assertEquals(400, sendJson(post(url), reader, "{\"name\":\" \"}").getResponse().getStatus());
        assertEquals(201, sendJson(post(url), reader, "{\"name\":\"응용 표준 프로파일\",\"alias\":\"ASP\"}").getResponse()
                .getStatus());
        long no = jdbc.queryForObject("select bis_trm_no from tb_st_bis_trm where bis_trm_nm = '개구'", Long.class);
        String opened = bisTermVersion(reader, url);
        assertEquals(409, sendJson(put(url + "/" + no), reader, "{\"name\":\"응용 표준 프로파일\"," + opened + "}")
                .getResponse().getStatus());
        String changed = form.replace("\"useYn\":\"Y\"", "\"useYn\":\"N\"").replace("}", "," + opened + "}");
        assertEquals(200, sendJson(put(url + "/" + no), reader, changed).getResponse().getStatus());
        assertEquals(409, sendJson(put(url + "/" + no), reader, changed.replace("방사 통로", "덮어쓰기")).getResponse().getStatus());
        assertEquals(409, sendJson(put(url + "/" + no), reader, form).getResponse().getStatus());
        assertEquals(0, count("tb_st_bis_trm where defin_cnts = '덮어쓰기'"));
        assertEquals(200, sendJson(put(url + "/" + no), reader,
                changed.replace(opened, bisTermVersion(reader, url))).getResponse().getStatus());
        assertEquals(404, sendJson(put(url + "/999999"), reader, form).getResponse().getStatus());
        assertTrue(has(body(reader, url + "?keyword=APER"), "\"total\":1"));
        assertTrue(body(reader, url + "?keyword=asp").contains("응용 표준 프로파일"));
        assertTrue(body(reader, api + "/search/bis-terms?keyword=개구").contains("\"useYn\":\"N\""));

        String[] head = { "작업구분", "용어명", "영문 정식명", "별칭", "사용여부", "정의" };
        byte[] file = xlsx(head, new String[][] {
                { "신규", "자산 유형", "asset type", "", "", "" },
                { "신규", "개구", "", "", "", "" },
                { "수정", "개구", "", "", "", "" },
                { "수정", "응용 표준 프로파일", "", "", "n", "" },
                { "수정", "없는 용어", "", "", "", "" },
                { "신규", "", "x", "", "", "" },
                { "신규", "영숫자", "", "", "X", "" } });
        String checked = upload(reader, url + "/upload/check", "bis.xlsx", file, null);
        assertTrue(has(checked, "\"registered\":1") && has(checked, "\"changed\":1") && has(checked, "\"skipped\":1")
                && has(checked, "\"errors\":4"), checked);
        String saved = upload(reader, url + "/upload", "bis.xlsx", file, null);
        assertTrue(has(saved, "\"registered\":1") && has(saved, "\"changed\":1"), saved);
        assertEquals("Y", jdbc.queryForObject("select use_yn from tb_st_bis_trm where bis_trm_nm = '자산 유형'", String.class));
        assertEquals("ASP|N", jdbc.queryForObject(
                "select alias_nm || '|' || use_yn from tb_st_bis_trm where bis_trm_nm = '응용 표준 프로파일'", String.class));
        String same = upload(reader, url + "/upload/check", "bis.xlsx",
                xlsx(head, new String[][] { { "수정", "자산 유형", "", "", "", "" } }), null);
        assertTrue(same.contains("바뀐 값이 없습니다"), same);

        String downloaded = sheet(reader, url + ".xlsx");
        assertTrue(downloaded.startsWith("용어명|영문 정식명|별칭|사용여부|정의|") && downloaded.contains("개구|aperture||N|"), downloaded);
        assertEquals(1, count("tb_ad_file_dnld where trgt_sp_cd = 'BIS_TERM'"));
        assertTrue(sheet(reader, "/api/forms/bis-terms.xlsx").startsWith("작업구분|용어명|영문 정식명|별칭|사용여부|정의|"));
        assertTrue(has(body(reader, api + "/excel-errors/bis-terms"), "\"total\":5"));
        String errorRows = sheet(reader, api + "/excel-errors/bis-terms.xlsx");
        assertTrue(errorRows.contains("없는 용어"), errorRows);

        assertEquals(201, sendJson(post(url), reader, "{\"name\":\"" + "가".repeat(100) + "\"}").getResponse().getStatus());
        assertEquals(400, sendJson(post(url), reader, "{\"name\":\"" + "나".repeat(101) + "\"}").getResponse().getStatus());
        assertEquals(400, sendJson(post(url), reader, "{\"name\":\"경계\",\"useYn\":\"X\"}").getResponse().getStatus());

        mvc.perform(get(url)).andExpect(status().isUnauthorized());
        mvc.perform(post(url).session(reader).contentType("application/json").content(form)).andExpect(status().isForbidden());

        String other = "/api/companies/ACME/bis-terms";
        mvc.perform(get(other).session(reader)).andExpect(status().isForbidden());
        mvc.perform(xlsx(other + ".xlsx").session(reader)).andExpect(status().isForbidden());
        assertEquals(403, sendJson(post(other), reader, form).getResponse().getStatus());
        // 소속이 있어도 작업 회사가 아니면 읽기만 된다
        jdbc.update("insert into tb_us_belon (user_no, co_id, role_cd, begin_dt, end_dt, reles_yn,"
                + " reg_dttm, reg_user_no, mod_dttm, mod_user_no)"
                + " select user_no, 'ACME', 'USER', '20260101', '99991231', 'N', now(), user_no, now(), user_no from tb_us_user"
                + " where user_id = 'reader@company.com'");
        try {
            mvc.perform(get(other).session(reader)).andExpect(status().isOk());
            assertEquals(403, sendJson(post(other), reader, form).getResponse().getStatus());
            mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart(other + "/upload/check")
                    .file(new org.springframework.mock.web.MockMultipartFile("file", "bis.xlsx", null, file))
                    .with(csrf()).session(reader)).andExpect(status().isForbidden());
        } finally {
            jdbc.update("delete from tb_us_belon where co_id = 'ACME' and user_no ="
                    + " (select user_no from tb_us_user where user_id = 'reader@company.com')");
        }
        assertEquals(0, count("tb_st_bis_trm where co_id = 'ACME'"));
    }

    private String bisTermVersion(MockHttpSession session, String url) throws Exception {
        var found = java.util.regex.Pattern.compile("\"version\":\"[^\"]+\"").matcher(body(session, url + "?keyword=APER"));
        assertTrue(found.find());
        return found.group();
    }

    private String ddl(MockHttpSession session, String path) throws Exception {
        byte[] bytes = mvc.perform(post(path).with(csrf()).session(session).param("purpose", "통합 테스트"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        return new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
    }

    @Test
    @Order(19)
    void bulkCheckFlow() throws Exception {
        Assumptions.assumeTrue(adminCommandService.roleCount() == 3, "seed data is required");
        MockHttpSession reader = loginAs("reader@company.com");
        MockHttpSession admin = loginAs(ADMIN_ID);
        String tables = "/api/companies/ITM/tables";
        String check = "/api/companies/ITM/table-bulk-check";
        long termNo = jdbc.queryForObject(
                "select trm_no from tb_st_trm where co_id = 'ITM' and std_stat_cd = 'ACTIVE' order by trm_no limit 1", Long.class);
        String termName = jdbc.queryForObject("select trm_nm from tb_st_trm where trm_no = ?", String.class, termNo);
        assertEquals(201, sendJson(post(tables), reader, table(null, "일괄점검A", "TB_BULK_A", null, null,
                column(null, "일괄번호", "BULK_NO", null, null, "VARCHAR(20)", "Y", "N"),
                column(null, termName, "TERM_COL", null, null, "VARCHAR(20)", "N", "N"),
                column(null, "일괄없음", "NO_TERM", null, null, "VARCHAR(20)", "N", "N"))).getResponse().getStatus());
        assertEquals(201, sendJson(post(tables), reader, table(null, "일괄점검B", "TB_BULK_B", null, null,
                column(null, "일괄번호", "BULK_NO", null, null, "VARCHAR(20)", "Y", "N"),
                column(null, termName, "TERM_COL", null, null, "VARCHAR(20)", "N", "N"))).getResponse().getStatus());
        long tableA = jdbc.queryForObject("select tbl_no from tb_sc_tbl where tbl_nm = '일괄점검A'", Long.class);
        long tableB = jdbc.queryForObject("select tbl_no from tb_sc_tbl where tbl_nm = '일괄점검B'", Long.class);
        long keyB = columnNo(tableB, "일괄번호");
        long termB = columnNo(tableB, termName);
        assertEquals(201, sendJson(post("/api/companies/ITM/drafts"), reader, table(tableB, null, null, 1L, null,
                column(keyB, "일괄번호", "BULK_NO", null, null, "VARCHAR(20)", "Y", "N"),
                column(termB, termName, "TERM_COL", null, null, "VARCHAR(20)", "N", "N"))).getResponse().getStatus());

        mvc.perform(get(check + "?sysNo=9001").session(reader)).andExpect(status().isForbidden());
        assertEquals(403, sendJson(post(check + "/links"), reader, "{\"sysNo\":9001,\"links\":[]}").getResponse().getStatus());
        mvc.perform(get("/api/companies/NONE/table-bulk-check?sysNo=9001").session(admin)).andExpect(status().isForbidden());
        mvc.perform(get(check + "?sysNo=999999").session(admin)).andExpect(status().isBadRequest());
        String result = body(admin, check + "?sysNo=9001");
        assertTrue(result.contains("\"tableNm\":\"일괄점검A\"") && !result.contains("\"tableNm\":\"일괄점검B\"")
                && result.contains("\"trmNm\":\"" + termName + "\"") && result.contains("\"editingCount\":" + count("tb_sc_temp_tbl where sys_no = 9001 and tbl_no is not null") + ","),
                result);

        long termA = columnNo(tableA, termName);
        long noneA = columnNo(tableA, "일괄없음");
        String links = "{\"sysNo\":9001,\"links\":[{\"tableNo\":" + tableA + ",\"columnNo\":" + noneA + ",\"trmNo\":" + termNo
                + "},{\"tableNo\":" + tableB + ",\"columnNo\":" + termB + ",\"trmNo\":" + termNo + "}]}";
        assertTrue(sendJson(post(check + "/links"), admin, links).getResponse().getContentAsString()
                .contains("\"applied\":0,\"skipped\":2"));
        assertEquals(1, version(tableA));

        links = "{\"sysNo\":9001,\"links\":[{\"tableNo\":" + tableA + ",\"columnNo\":" + termA + ",\"trmNo\":" + termNo + "}]}";
        assertTrue(sendJson(post(check + "/links"), admin, links).getResponse().getContentAsString()
                .contains("\"applied\":1,\"skipped\":0"));
        assertEquals(termNo, jdbc.queryForObject("select trm_no from tb_sc_column where column_no = ?", Long.class, termA));
        assertEquals(2, version(tableA));
        assertEquals(1, count("tb_sc_column_chg_log where column_no = " + termA + " and chg_itm_nm = '용어'"));
        assertTrue(sendJson(post(check + "/links"), admin, links).getResponse().getContentAsString()
                .contains("\"applied\":0,\"skipped\":1"));
        assertEquals(2, version(tableA));
        assertEquals(400, sendJson(post(check + "/links"), admin, "{\"sysNo\":9001,\"links\":[]}").getResponse().getStatus());
        String after = body(admin, check + "?sysNo=9001");
        int linked = after.indexOf("\"columnNo\":" + termA + ",");
        assertTrue(linked > 0 && after.substring(linked, after.indexOf('}', linked)).contains("표준 불일치")
                && after.substring(linked, after.indexOf('}', linked)).contains("\"trmNo\":null"), after);
    }

    private static String column(Long columnNo, String name, String eng, Long trmNo, Long domainNo, String type, String pk,
            String nn) {
        return "{\"columnNo\":" + columnNo + ",\"columnNm\":" + quoted(name) + ",\"columnEngNm\":" + quoted(eng)
                + ",\"trmNo\":" + trmNo + ",\"domainNo\":" + domainNo + "," + typeJson(type) + ",\"pkYn\":"
                + quoted(pk) + ",\"nnYn\":" + quoted(nn) + ",\"deleteYn\":\"N\"}";
    }

    private static String table(Long tableNo, String name, String eng, Long version, Long draftNo, String... columns) {
        return "{\"tableNo\":" + tableNo + ",\"sysNo\":9001,\"tableNm\":" + quoted(name) + ",\"tableEngNm\":" + quoted(eng)
                + ",\"version\":" + version + ",\"draftNo\":" + draftNo + ",\"columns\":[" + String.join(",", columns) + "]}";
    }

    // 기대한 숫자 뒤에 숫자가 이어지면(1과 10) 다른 값이다
    private static boolean has(String json, String field) {
        return java.util.regex.Pattern.compile(java.util.regex.Pattern.quote(field) + "(?![0-9])").matcher(json).find();
    }

    private int count(String from) {
        return jdbc.queryForObject("select count(*) from " + from, Integer.class);
    }

    private int version(long tblNo) {
        return jdbc.queryForObject("select ver_no from tb_sc_tbl where tbl_no = ?", Integer.class, tblNo);
    }

    private long columnNo(long tblNo, String name) {
        return jdbc.queryForObject("select column_no from tb_sc_column where tbl_no = ? and column_nm = ? and del_yn = 'N'",
                Long.class, tblNo, name);
    }

    private String systemVersion(MockHttpSession session, long sysNo) throws Exception {
        String json = body(session, "/api/companies/ITM/systems");
        int from = json.indexOf("\"version\":\"", json.indexOf("\"sysNo\":" + sysNo + ",")) + 11;
        return json.substring(from, json.indexOf('"', from));
    }

    private void assertUsageAndSearch(MockHttpSession reader, long wordNo, long domainNo, long trmNo) throws Exception {
        String company = "/api/companies/ITM";
        jdbc.update("insert into tb_sc_temp_tbl (temp_tbl_no, sys_no, tbl_nm, tbl_eng_nm, wrk_user_no, reg_dttm, reg_user_no, mod_dttm)"
                + " values (9002, 9001, '반품', 'RTN', 1, now(), 1, now())");
        jdbc.update("insert into tb_sc_temp_column (temp_column_no, temp_tbl_no, column_seqno, column_nm, trm_no, domain_no,"
                + " pk_yn, nn_yn, del_yn, reg_dttm, reg_user_no) values (9002, 9002, 1, '반품주문번호', ?, ?, 'N', 'N', 'N', now(), 1)",
                trmNo, domainNo);

        assertTrue(body(reader, company + "/words/" + wordNo + "/usages").contains("\"termNm\":\"주문번호\""));
        String domainUsages = body(reader, company + "/domains/" + domainNo + "/usages");
        assertEquals(3, domainUsages.split("\"kind\"", -1).length - 1);
        assertTrue(domainUsages.contains("반품주문번호"));
        String termUsages = body(reader, company + "/terms/" + trmNo + "/usages");
        assertEquals(2, termUsages.split("\"systemNm\"", -1).length - 1);
        assertTrue(termUsages.contains("반품(신규)"));
        assertTrue(termUsages.contains("\"tableNo\":null"));
        assertTrue(termUsages.matches("(?s).*\"tableNo\":\\d+.*"));
        assertFalse(termUsages.contains("(수정)"));

        assertTrue(has(body(reader, company + "/search/words?keyword=ord"), "\"total\":1"));
        assertTrue(body(reader, company + "/search/domains?keyword=vc20").contains("VARCHAR(20)"));
        assertTrue(body(reader, company + "/search/terms?keyword=ord_no").contains("\"termNm\":\"주문번호\""));
        String tables = body(reader, company + "/search/tables?keyword=ord");
        assertTrue(has(tables, "\"total\":1"));
        assertTrue(tables.contains("\"domainType\":\"VARCHAR(20)\""));
        assertTrue(tables.contains("\"dataType\":\"VARCHAR(20)\""));
        assertTrue(tables.matches("(?s).*\"tableNo\":\\d+.*"));
        assertFalse(tables.contains("반품"));
        assertTrue(has(body(reader, company + "/search/tables?keyword=%25"), "\"total\":0"));
        mvc.perform(get("/api/companies/NONE/search/words").session(reader)).andExpect(status().isForbidden());
        mvc.perform(get(company + "/words/999999/usages").session(reader)).andExpect(status().isNotFound());
        mvc.perform(get("/search").session(reader)).andExpect(status().isOk());

        jdbc.update("delete from tb_sc_temp_column where temp_column_no = 9002");
        jdbc.update("delete from tb_sc_temp_tbl where temp_tbl_no = 9002");
    }

    @Test
    @Order(11)
    void wordUploadFlow() throws Exception {
        Assumptions.assumeTrue(adminCommandService.roleCount() == 3, "seed data is required");
        MockHttpSession admin = loginAs(ADMIN_ID);
        MockHttpSession user = loginAs("reader@company.com");
        String url = "/api/companies/ITM/words/upload";
        String[] head = { "작업구분", "한글명", "영문 약어", "영문 정식명", "정의", "분류어 여부", "도메인 분류", "금칙어" };
        byte[] file = xlsx(head, new String[][] {
                { "신규", "업로드A", "UPA", "", "", "", "", "" },
                { "신규", "업로드B", "UPB", "", "", "", "", "업로드A" },
                { "신규", "고객", "CUST", "", "", "", "", "" },
                { "수정", "없는단어", "", "", "", "", "", "" },
                { "", "작업없음", "", "", "", "", "", "" },
                { "신규", "업로드A", "UPA", "", "", "", "", "" },
                { "수정", "금액", "", "", "새 정의", "", "", "" },
                { "수정", "대금", "ZZZ", "", "", "", "", "" },
                { "삭제", "삭제행", "", "", "", "", "", "" },
                { "신규", "업로드C", "UPC", "", "", "n", "", "" } });

        String preview = upload(admin, url + "/check", "words.xlsx", file, null);
        assertTrue(has(preview, "\"total\":10") && has(preview, "\"registered\":2") && has(preview, "\"changed\":1")
                && has(preview, "\"skipped\":1") && has(preview, "\"errors\":5") && has(preview, "\"noWork\":1"), preview);
        assertTrue(preview.contains("금칙어 '업로드A'은(는) 앞 행에서 등록하는 단어입니다."), preview);
        assertTrue(preview.contains("영문 약어는 업로드로 바꿀 수 없습니다."), preview);
        assertEquals(0, jdbc.queryForObject("select count(*) from tb_ad_xls_upld", Integer.class));
        assertEquals(0, jdbc.queryForObject("select count(*) from tb_st_word where word_kornm = '업로드A'", Integer.class));

        String saved = upload(admin, url, "words.xlsx", file, null);
        assertTrue(saved.contains("\"saved\":true") && has(saved, "\"registered\":2"), saved);
        assertEquals(2, jdbc.queryForObject("select count(*) from tb_st_word where word_kornm in ('업로드A','업로드C')", Integer.class));
        assertEquals("새 정의", jdbc.queryForObject("select defin_cnts from tb_st_word where word_kornm = '금액'", String.class));
        assertEquals("2,1,1,5", jdbc.queryForObject(
                "select reg_cnt || ',' || chg_cnt || ',' || skip_cnt || ',' || excl_cnt from tb_ad_xls_upld", String.class));
        assertEquals(6, jdbc.queryForObject("select count(*) from tb_ad_xls_err", Integer.class));
        assertEquals(5, jdbc.queryForObject("select count(*) from tb_ad_xls_err where rslt_cd = 'EXCLUDED'", Integer.class));
        assertEquals("업로드A", jdbc.queryForObject(
                "select row_json ->> '한글명' from tb_ad_xls_err where row_no = 7", String.class));
        String again = upload(admin, url, "words.xlsx", file, null);
        assertTrue(has(again, "\"registered\":0") && has(again, "\"skipped\":4"), again);

        assertTrue(upload(admin, url + "/check", "words.txt", file, null).contains("엑셀(.xlsx) 파일만"));
        byte[] noColumn = xlsx(new String[] { "작업구분", "한글명" }, new String[][] { { "신규", "x" } });
        assertTrue(upload(admin, url + "/check", "words.xlsx", noColumn, null).contains("필요한 열이 없습니다"));
        assertTrue(upload(admin, url + "/check", "words.xlsx", xlsx(head, new String[][] {}), null).contains("한 행도 없습니다"));
        assertEquals(5, jdbc.queryForObject("select count(*) from tb_ad_xls_upld", Integer.class));
        assertEquals(1, jdbc.queryForObject("select count(*) from tb_ad_xls_upld where file_rej_cnts like '%xlsx%'", Integer.class));

        byte[] requestFile = xlsx(head, new String[][] { { "신규", "업로드D", "UPD", "", "", "", "", "" } });
        int requests = jdbc.queryForObject("select count(*) from tb_rq_rqt", Integer.class);
        assertEquals(400, mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart(url)
                .file(new org.springframework.mock.web.MockMultipartFile("file", "words.xlsx", null, requestFile))
                .with(csrf()).session(user)).andReturn().getResponse().getStatus());
        assertTrue(has(upload(user, url, "words.xlsx", requestFile, "신규 업로드"), "\"registered\":1"));
        assertEquals(requests + 1, jdbc.queryForObject("select count(*) from tb_rq_rqt", Integer.class));
        assertEquals(0, jdbc.queryForObject("select count(*) from tb_st_word where word_kornm = '업로드D' and std_stat_cd = 'ACTIVE'",
                Integer.class));
        assertEquals(1, jdbc.queryForObject("select count(*) from tb_st_word where word_kornm = '업로드D' and std_stat_cd = 'WAIT'",
                Integer.class));
        String errors = "/api/companies/ITM/excel-errors";
        String adminErrors = body(admin, errors + "/words");
        assertTrue(has(adminErrors, "\"total\":15") && adminErrors.contains("업로드A") && adminErrors.contains("\"columns\":[\"한글명\""),
                adminErrors);
        assertTrue(has(body(admin, errors + "/words?result=SKIPPED"), "\"total\":5"));
        assertTrue(has(body(admin, errors + "/words?fileName=nomatch"), "\"total\":0"));
        assertTrue(has(body(admin, errors + "/words?from=2999-01-01"), "\"total\":0"));
        assertTrue(has(body(admin, errors + "/words?to=2999-01-01"), "\"total\":15"));
        assertTrue(has(body(admin, errors + "/domains"), "\"total\":0"));
        assertTrue(has(body(user, errors + "/words"), "\"total\":0"));
        assertEquals(400, mvc.perform(get(errors + "/words?result=X").session(admin)).andReturn().getResponse().getStatus());
        assertEquals(404, mvc.perform(get(errors + "/unknown").session(admin)).andReturn().getResponse().getStatus());
        assertEquals(403, mvc.perform(get("/api/companies/ACME/excel-errors/words").session(user)).andReturn().getResponse().getStatus());
        mvc.perform(get("/excel-errors").session(user)).andExpect(status().isOk());
        assertEquals(403, mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .multipart("/api/companies/ACME/words/upload/check")
                .file(new org.springframework.mock.web.MockMultipartFile("file", "words.xlsx", null, requestFile))
                .with(csrf()).session(user)).andReturn().getResponse().getStatus());
    }

    @Test
    @Order(12)
    void domainUploadFlow() throws Exception {
        Assumptions.assumeTrue(adminCommandService.roleCount() == 3, "seed data is required");
        MockHttpSession admin = loginAs(ADMIN_ID);
        MockHttpSession user = loginAs("reader@company.com");
        String url = "/api/companies/ITM/domains/upload";
        String[] head = { "작업구분", "도메인명", "그룹", "분류", "정의", "데이터 타입", "관리유형", "저장 형식", "표현 형식", "단위", "허용값" };
        byte[] file = xlsx(head, new String[][] {
                { "신규", "업로드번호_VC20", "번호", "번호", "", "VARCHAR(20)", "", "", "", "", "" },
                { "신규", "업로드금액_N9.2", "금액", "금액", "", "numeric (9, 2)", "", "", "", "", "" },
                { "신규", "업로드번호_VC20", "번호", "번호", "", "VARCHAR(20)", "", "", "", "", "" },
                { "신규", "업로드번호-VC20", "번호", "번호", "", "VARCHAR(20)", "", "", "", "", "" },
                { "신규", "업로드날짜", "없는그룹", "번호", "", "DATE", "", "", "", "", "" },
                { "신규", "업로드명", "명칭", "번호", "", "VARCHAR(10)", "", "", "", "", "" },
                { "신규", "업로드길이없음", "번호", "번호", "", "VARCHAR", "", "", "", "", "" },
                { "신규", "업로드타입오류", "번호", "번호", "", "VARCHAR2(10)", "", "", "", "", "" },
                { "", "작업없음", "", "", "", "", "", "", "", "", "" } });

        String preview = upload(admin, url + "/check", "domains.xlsx", file, null);
        assertTrue(has(preview, "\"total\":9") && has(preview, "\"registered\":2") && has(preview, "\"errors\":6")
                && has(preview, "\"noWork\":1"), preview);
        assertTrue(preview.contains("없는 그룹입니다") && preview.contains("그룹에 없는 분류입니다") && preview.contains("없는 데이터 타입입니다")
                && preview.contains(", . _ - 만 다른 이름입니다"), preview);
        assertEquals(0, jdbc.queryForObject("select count(*) from tb_st_domain where domain_nm like '업로드%'", Integer.class));

        String saved = upload(admin, url, "domains.xlsx", file, null);
        assertTrue(saved.contains("\"saved\":true") && has(saved, "\"registered\":2"), saved);
        assertEquals("9,2", jdbc.queryForObject("select domain_lenth || ',' || domain_scale from tb_st_domain"
                + " where domain_nm = '업로드금액_N9.2'", String.class));
        assertEquals(1, jdbc.queryForObject("select count(*) from tb_ad_xls_upld where trgt_sp_cd = 'DOMAIN'", Integer.class));

        byte[] second = xlsx(head, new String[][] {
                { "수정", "업로드번호_VC20", "", "", "새 정의", "", "", "", "", "", "" },
                { "신규", "업로드금액_N9.2", "금액", "금액", "", "NUMERIC(9,2)", "", "", "", "", "" },
                { "수정", "없는도메인", "", "", "", "", "", "", "", "", "" },
                { "신규", "업로드금액_N9,2", "금액", "금액", "", "NUMERIC(9,2)", "", "", "", "", "" } });
        String again = upload(admin, url, "domains.xlsx", second, null);
        assertTrue(has(again, "\"changed\":1") && has(again, "\"skipped\":1") && has(again, "\"errors\":2"), again);
        assertEquals("새 정의", jdbc.queryForObject("select defin_cnts from tb_st_domain where domain_nm = '업로드번호_VC20'",
                String.class));
        String unchanged = upload(admin, url, "domains.xlsx", xlsx(head, new String[][] {
                { "수정", "업로드번호_VC20", "", "", "새 정의", "varchar(20)", "", "", "", "", "" } }), null);
        assertTrue(has(unchanged, "\"skipped\":1") && unchanged.contains("바뀐 값이 없습니다."), unchanged);

        assertTrue(body(admin, "/api/companies/ITM/excel-errors/domains").contains("\"columns\":[\"도메인명\""));
        assertTrue(body(admin, "/api/companies/ITM/excel-errors/domains?result=SKIPPED").contains("이미 있는 도메인입니다."));

        byte[] requestFile = xlsx(head, new String[][] {
                { "신규", "업로드사용자", "번호", "번호", "", "VARCHAR(20)", "", "", "", "", "" } });
        int requests = jdbc.queryForObject("select count(*) from tb_rq_rqt", Integer.class);
        assertEquals(400, mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart(url)
                .file(new org.springframework.mock.web.MockMultipartFile("file", "domains.xlsx", null, requestFile))
                .with(csrf()).session(user)).andReturn().getResponse().getStatus());
        assertTrue(has(upload(user, url, "domains.xlsx", requestFile, "신규 업로드"), "\"registered\":1"));
        assertEquals(requests + 1, jdbc.queryForObject("select count(*) from tb_rq_rqt", Integer.class));
        assertEquals(0, jdbc.queryForObject("select count(*) from tb_st_domain where domain_nm = '업로드사용자' and std_stat_cd = 'ACTIVE'",
                Integer.class));
        assertEquals(1, jdbc.queryForObject("select count(*) from tb_st_domain where domain_nm = '업로드사용자' and std_stat_cd = 'WAIT'",
                Integer.class));
    }

    @Test
    @Order(13)
    void termUploadFlow() throws Exception {
        Assumptions.assumeTrue(adminCommandService.roleCount() == 3, "seed data is required");
        MockHttpSession admin = loginAs(ADMIN_ID);
        MockHttpSession user = loginAs("reader@company.com");
        String[] wordHead = { "작업구분", "한글명", "영문 약어", "영문 정식명", "정의", "분류어 여부", "도메인 분류", "금칙어" };
        upload(admin, "/api/companies/ITM/words/upload", "words.xlsx", xlsx(wordHead, new String[][] {
                { "신규", "업로드용어고객", "UTC", "", "", "N", "", "" },
                { "신규", "업로드용어번호", "UTN", "", "", "Y", "번호", "" } }), null);
        String[] domainHead = { "작업구분", "도메인명", "그룹", "분류", "정의", "데이터 타입", "관리유형", "저장 형식", "표현 형식", "단위", "허용값" };
        upload(admin, "/api/companies/ITM/domains/upload", "domains.xlsx", xlsx(domainHead, new String[][] {
                { "신규", "업로드용어도메인", "번호", "번호", "", "VARCHAR(20)", "", "", "", "", "" } }), null);

        String url = "/api/companies/ITM/terms/upload";
        String[] head = { "작업구분", "용어 한글 단어 집합", "도메인", "정의" };
        byte[] file = xlsx(head, new String[][] {
                { "신규", "업로드용어고객 업로드용어번호", "업로드용어도메인", "첫 정의" },
                { "신규", "업로드용어고객  업로드용어번호", "업로드용어도메인", "" },
                { "신규", "없는단어 업로드용어번호", "업로드용어도메인", "" },
                { "신규", "업로드용어번호", "", "" },
                { "신규", "업로드용어고객", "업로드용어도메인", "" },
                { "신규", "업로드용어번호 업로드용어번호", "없는도메인", "" },
                { "", "업로드용어번호", "", "" } });

        String preview = upload(admin, url + "/check", "terms.xlsx", file, null);
        assertTrue(has(preview, "\"total\":7") && has(preview, "\"registered\":1") && has(preview, "\"errors\":5")
                && has(preview, "\"noWork\":1"), preview);
        assertTrue(preview.contains("등록되지 않은 단어입니다") && preview.contains("마지막 단어는 분류어여야 합니다")
                && preview.contains("사용할 수 있는 도메인이 없습니다") && preview.contains("행에 같은 용어명이 있습니다"), preview);
        assertEquals(0, jdbc.queryForObject("select count(*) from tb_st_trm where trm_nm = '업로드용어고객업로드용어번호'", Integer.class));

        String saved = upload(admin, url, "terms.xlsx", file, null);
        assertTrue(saved.contains("\"saved\":true") && has(saved, "\"registered\":1"), saved);
        assertEquals("UTC_UTN", jdbc.queryForObject("select trm_eng_nm from tb_st_trm where trm_nm = '업로드용어고객업로드용어번호'",
                String.class));
        assertEquals(1, jdbc.queryForObject("select count(*) from tb_ad_xls_upld where trgt_sp_cd = 'TERM'", Integer.class));

        byte[] second = xlsx(head, new String[][] {
                { "신규", "업로드용어고객 업로드용어번호", "업로드용어도메인", "" },
                { "수정", "업로드용어번호", "", "" } });
        String again = upload(admin, url, "terms.xlsx", second, null);
        assertTrue(has(again, "\"skipped\":1") && has(again, "\"errors\":1"), again);
        String changed = upload(admin, url, "terms.xlsx", xlsx(head, new String[][] {
                { "수정", "업로드용어고객 업로드용어번호", "", "바뀐 정의" } }), null);
        assertTrue(has(changed, "\"changed\":1"), changed);
        assertEquals("바뀐 정의", jdbc.queryForObject("select defin_cnts from tb_st_trm where trm_nm = '업로드용어고객업로드용어번호'",
                String.class));
        String unchanged = upload(admin, url, "terms.xlsx", xlsx(head, new String[][] {
                { "수정", "업로드용어고객 업로드용어번호", "업로드용어도메인", "바뀐 정의" } }), null);
        assertTrue(unchanged.contains("바뀐 값이 없습니다."), unchanged);

        assertTrue(body(admin, "/api/companies/ITM/excel-errors/terms").contains("\"columns\":[\"용어 한글 단어 집합\""));

        byte[] requestFile = xlsx(head, new String[][] {
                { "신규", "업로드용어번호 업로드용어번호", "업로드용어도메인", "" } });
        int requests = jdbc.queryForObject("select count(*) from tb_rq_rqt", Integer.class);
        assertEquals(400, mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart(url)
                .file(new org.springframework.mock.web.MockMultipartFile("file", "terms.xlsx", null, requestFile))
                .with(csrf()).session(user)).andReturn().getResponse().getStatus());
        assertTrue(has(upload(user, url, "terms.xlsx", requestFile, "신규 업로드"), "\"registered\":1"));
        assertEquals(requests + 1, jdbc.queryForObject("select count(*) from tb_rq_rqt", Integer.class));
    }

    @Test
    @Order(14)
    void schemaUploadFlow() throws Exception {
        Assumptions.assumeTrue(adminCommandService.roleCount() == 3, "seed data is required");
        MockHttpSession admin = loginAs(ADMIN_ID);
        jdbc.update("insert into tb_us_sbj_sys (sys_no, co_id, sys_nm, dbms_cd, reg_dttm, reg_user_no)"
                + " values (9101, 'ITM', '업로드시스템', 'POSTGRESQL', now(), 1)");
        String url = "/api/companies/ITM/tables/upload";
        String[] head = { "작업구분", "테이블명", "영문 테이블명", "테이블 정의", "컬럼 논리명", "컬럼 물리명", "도메인", "데이터타입", "PK", "NN",
                "기본값", "설명" };
        byte[] file = xlsx(head, new String[][] {
                { "신규테이블", "업로드테이블A", "UPT_A", "첫 정의", "업로드용어고객업로드용어번호", "", "", "", "1", "", "", "" },
                { "신규테이블", "업로드테이블A", "UPT_A", "", "일반컬럼", "UPT_COL", "", "VARCHAR(10)", "", "", "", "" },
                { "신규테이블", "업로드테이블B", "UPT_B", "", "물리없음", "", "", "VARCHAR(10)", "", "", "", "" },
                { "신규테이블", "업로드테이블C", "UPT_C", "", "나쁜타입", "UPC_X", "", "VARCHAR2(10)", "", "", "", "" },
                { "신규테이블", "업로드테이블C", "UPT_C", "", "정상컬럼", "UPC_Y", "", "VARCHAR(5)", "", "", "", "" },
                { "", "업로드테이블D", "", "", "", "", "", "", "", "", "", "" } });

        String preview = upload(admin, url + "/check?sysNo=9101", "schema.xlsx", file, null);
        assertTrue(has(preview, "\"total\":6") && has(preview, "\"registered\":2") && has(preview, "\"errors\":3")
                && has(preview, "\"tempSaved\":0") && has(preview, "\"noWork\":1"), preview);
        assertTrue(preview.contains("컬럼 물리명이 비어 있습니다") && preview.contains("없는 데이터 타입입니다") && preview.contains("같은 테이블의 다른 행 오류로 제외합니다"),
                preview);
        assertEquals(0, jdbc.queryForObject("select count(*) from tb_sc_tbl where sys_no = 9101", Integer.class));

        String withTemp = upload(admin, url + "/check?sysNo=9101&errorTempSave=true", "schema.xlsx", file, null);
        assertTrue(has(withTemp, "\"tempSaved\":1") && has(withTemp, "\"errors\":2"), withTemp);

        String[][] wide = java.util.stream.IntStream.rangeClosed(1, 1001)
                .mapToObj(i -> new String[] { "신규테이블", "컬럼많은테이블", "UPT_WIDE", "", "넓은컬럼" + i, "W" + i, "", "VARCHAR(5)", "", "", "", "" })
                .toArray(String[][]::new);
        String tooWide = upload(admin, url + "/check?sysNo=9101&errorTempSave=true", "schema.xlsx", xlsx(head, wide), null);
        assertTrue(has(tooWide, "\"errors\":1001") && tooWide.contains("컬럼수 제한 초과(1,000)"), tooWide.substring(0, 300));

        String saved = upload(admin, url + "?sysNo=9101&errorTempSave=true", "schema.xlsx", file, null);
        assertTrue(saved.contains("\"saved\":true") && has(saved, "\"registered\":2") && has(saved, "\"tempSaved\":1"), saved);
        assertEquals(1, jdbc.queryForObject("select count(*) from tb_sc_tbl where sys_no = 9101 and tbl_nm = '업로드테이블A'", Integer.class));
        assertEquals("UTC_UTN", jdbc.queryForObject("select c.column_eng_nm from tb_sc_column c join tb_sc_tbl t on t.tbl_no = c.tbl_no"
                + " where t.sys_no = 9101 and c.column_nm = '업로드용어고객업로드용어번호'", String.class));
        assertEquals(1, jdbc.queryForObject("select count(*) from tb_sc_temp_tbl where sys_no = 9101 and tbl_nm = '업로드테이블B'", Integer.class));
        assertEquals(0, jdbc.queryForObject("select count(*) from tb_sc_tbl where tbl_nm in ('업로드테이블B', '업로드테이블C')", Integer.class));
        assertEquals(1, jdbc.queryForObject("select count(*) from tb_ad_xls_upld where trgt_sp_cd = 'TABLE' and err_tmpsv_yn = 'Y'", Integer.class));
        assertEquals(1, jdbc.queryForObject("select count(*) from tb_ad_xls_err where rslt_cd = 'EXCLUDED' and rsn_sp_cd = 'REFERENCE' and rvw_cnts like '%없는 데이터 타입입니다%' and row_json::text like '%나쁜타입%'", Integer.class));
        assertEquals(1, jdbc.queryForObject("select count(*) from tb_ad_xls_err where rslt_cd = 'EXCLUDED' and rsn_sp_cd = 'TABLE_OTHER' and rvw_cnts = '같은 테이블의 다른 행 오류로 제외합니다.' and row_json::text like '%정상컬럼%'", Integer.class));

        Long firstUpload = jdbc.queryForObject("select max(upld_no) from tb_ad_xls_upld where trgt_sp_cd = 'TABLE'", Long.class);
        String errorFile = sheet(admin, "/api/companies/ITM/excel-errors/tables.xlsx?uploadNo=" + firstUpload);
        assertTrue(errorFile.startsWith("작업구분|테이블명|영문 테이블명|"), errorFile);
        assertTrue(errorFile.contains("|검증결과|\n") && errorFile.contains("나쁜타입") && errorFile.contains("정상컬럼")
                && errorFile.contains("제외(다른 행 오류로 제외) - 같은 테이블의 다른 행 오류로 제외합니다.")
                && errorFile.contains("임시저장(") && errorFile.contains("제외(") && errorFile.contains("없는 데이터 타입입니다"), errorFile);
        assertTrue(sheet(admin, "/api/companies/ITM/excel-errors/tables.xlsx?uploadNo=" + firstUpload + "&reason=TABLE_OTHER")
                .contains("정상컬럼"));
        mvc.perform(xlsx("/api/companies/ITM/excel-errors/tables.xlsx?uploadNo=" + firstUpload + "&reason=NOPE").session(admin))
                .andExpect(status().isBadRequest());
        String[][] reasons = {{"작업구분은 신규 또는 수정이어야 합니다.", "WORK"}, {"한글명은 필수입니다.", "REQUIRED"},
                {"수식이 들어 있는 셀은 사용할 수 없습니다.", "REQUIRED"}, {"이미 있는 단어입니다.", "DUPLICATE"},
                {"3행에 같은 한글명이 있습니다.", "DUPLICATE"}, {"없는 도메인 분류입니다: A", "REFERENCE"},
                {"수정할 단어가 없습니다.", "REFERENCE"}, {"바뀐 값이 없습니다.", "NO_CHANGE"},
                {"영문 약어는 업로드로 바꿀 수 없습니다. 화면에서 변경하세요.", "STANDARD"},
                {"수정할 도메인이 없습니다. 비슷한 이름: 율_N5.2", "REFERENCE"},
                {"데이터 타입 형식이 올바르지 않습니다. 예: VARCHAR(50), NUMERIC(9,2)", "REQUIRED"},
                {"PK는 Y/N, true/false, 1/0 중 하나여야 합니다.", "REQUIRED"}, {"등록되지 않은 단어입니다: 손님", "REFERENCE"},
                {"컬럼수 제한 초과(1,000)", "REQUIRED"}};
        for (String[] pair : reasons) {
            assertEquals(pair[1], dadic.common.service.ExcelHistoryService.reasonOf(pair[0]), pair[0]);
        }
        byte[] errorBytes = mvc.perform(xlsx("/api/companies/ITM/excel-errors/tables.xlsx?uploadNo=" + firstUpload).session(admin))
                .andReturn().getResponse().getContentAsByteArray();
        String again = upload(admin, url + "/check?sysNo=9101", "errors.xlsx", errorBytes, null);
        assertTrue(has(again, "\"total\":3") && !again.contains("필요한 열이 없습니다"), again);
        mvc.perform(xlsx("/api/companies/ITM/excel-errors/tables.xlsx?uploadNo=" + firstUpload)).andExpect(status().isUnauthorized());
        mvc.perform(xlsx("/api/companies/ITM/excel-errors/unknown.xlsx").session(admin)).andExpect(status().isNotFound());

        byte[] second = xlsx(head, new String[][] {
                { "컬럼추가", "업로드테이블A", "", "", "추가컬럼", "UPT_ADD", "", "VARCHAR(3)", "", "", "", "" },
                { "컬럼추가", "업로드테이블A", "", "", "일반컬럼", "UPT_COL", "", "VARCHAR(10)", "", "", "", "" },
                { "컬럼수정", "업로드테이블A", "", "", "업로드용어고객업로드용어번호", "", "", "", "", "", "", "새 설명" } });
        String added = upload(admin, url + "?sysNo=9101", "schema.xlsx", second, null);
        assertTrue(has(added, "\"registered\":1") && has(added, "\"changed\":1") && has(added, "\"skipped\":1"), added);
        assertEquals(3, jdbc.queryForObject("select count(*) from tb_sc_column c join tb_sc_tbl t on t.tbl_no = c.tbl_no"
                + " where t.sys_no = 9101 and t.tbl_nm = '업로드테이블A' and c.del_yn = 'N'", Integer.class));
        Long secondUpload = jdbc.queryForObject("select max(upld_no) from tb_ad_xls_upld where trgt_sp_cd = 'TABLE'", Long.class);
        String skippedFile = sheet(admin, "/api/companies/ITM/excel-errors/tables.xlsx?uploadNo=" + secondUpload);
        assertTrue(skippedFile.contains("건너뜀(중복·이미 있음) - ") && skippedFile.contains("필요 없으면 이 행을 지우세요"), skippedFile);
        mvc.perform(xlsx("/api/companies/ITM/excel-errors/tables.xlsx?uploadNo=999999999").session(admin)).andExpect(status().isBadRequest());
        assertEquals("새 설명", jdbc.queryForObject("select column_desc from tb_sc_column where column_nm = '업로드용어고객업로드용어번호'"
                + " and tbl_no in (select tbl_no from tb_sc_tbl where sys_no = 9101)", String.class));

        String missing = upload(admin, url + "?sysNo=9101", "schema.xlsx", xlsx(head, new String[][] {
                { "컬럼수정", "업로드테이블A", "", "", "없는컬럼", "", "", "", "", "", "", "" },
                { "컬럼추가", "없는테이블", "", "", "컬럼", "ABC", "", "", "", "", "", "" } }), null);
        assertTrue(has(missing, "\"errors\":2") && missing.contains("수정할 컬럼이 없습니다") && missing.contains("테이블이 없습니다"), missing);
        String existing = upload(admin, url + "?sysNo=9101", "schema.xlsx", xlsx(head, new String[][] {
                { "신규테이블", "업로드테이블A", "UPT_A", "", "일반컬럼", "UPT_COL", "", "VARCHAR(10)", "", "", "", "" } }), null);
        assertTrue(has(existing, "\"skipped\":1") && existing.contains("이미 있는 테이블입니다"), existing);

        assertTrue(body(admin, "/api/companies/ITM/excel-errors/tables").contains("\"columns\":["));
        assertEquals(400, mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart(url + "?sysNo=1")
                .file(new org.springframework.mock.web.MockMultipartFile("file", "schema.xlsx", null, file))
                .with(csrf()).session(admin)).andReturn().getResponse().getStatus());
    }

    @Test
    @Order(15)
    void codeValueFlow() throws Exception {
        Assumptions.assumeTrue(adminCommandService.roleCount() == 3, "seed data is required");
        MockHttpSession admin = loginAs(ADMIN_ID);
        MockHttpSession user = loginAs("reader@company.com");
        String[] domainHead = { "작업구분", "도메인명", "그룹", "분류", "정의", "데이터 타입", "관리유형", "저장 형식", "표현 형식", "단위", "허용값" };
        String made = upload(admin, "/api/companies/ITM/domains/upload", "domains.xlsx", xlsx(domainHead, new String[][] {
                { "신규", "유효값시험코드", "코드", "코드", "", "VARCHAR(2)", "", "", "", "", "" },
                { "신규", "유효값상위코드", "코드", "코드", "", "VARCHAR(2)", "", "", "", "", "" } }), null);
        assertTrue(has(made, "\"registered\":2"), made);
        long a = no("domain_no", "tb_st_domain", "domain_nm", "유효값시험코드");
        long b = no("domain_no", "tb_st_domain", "domain_nm", "유효값상위코드");
        String api = "/api/companies/ITM/code-domains";

        String listed = body(admin, api + "?keyword=유효값시험");
        assertTrue(listed.contains("유효값시험코드") && listed.contains("\"registered\":false"), listed);

        assertEquals(201, sendJson(post(api + "/" + a + "/values"), admin,
                "{\"cdVal\":\"01\",\"cdNm\":\"하나\",\"useYn\":\"Y\",\"sortSeqno\":1}").getResponse().getStatus());
        assertEquals(201, sendJson(post(api + "/" + a + "/values"), admin,
                "{\"cdVal\":\"04\",\"cdNm\":\"넷\",\"abbrNm\":\"4\",\"useYn\":\"Y\"}").getResponse().getStatus());
        assertEquals(409, sendJson(post(api + "/" + a + "/values"), admin, "{\"cdVal\":\"01\",\"cdNm\":\"중복\"}")
                .getResponse().getStatus());
        assertEquals(400, sendJson(post(api + "/" + a + "/values"), admin,
                "{\"cdVal\":\"09\",\"cdNm\":\"자기상위\",\"higherDomainNo\":" + a + ",\"higherCdVal\":\"01\"}")
                .getResponse().getStatus());
        assertEquals(201, sendJson(post(api + "/" + b + "/values"), admin, "{\"cdVal\":\"x\",\"cdNm\":\"상위\"}")
                .getResponse().getStatus());

        assertEquals(200, sendJson(put(api + "/" + a + "/values/01"), admin,
                "{\"cdNm\":\"하나 변경\",\"useYn\":\"N\",\"sortSeqno\":1,\"higherDomainNo\":" + b + ",\"higherCdVal\":\"x\"}")
                .getResponse().getStatus());
        assertEquals(400, sendJson(put(api + "/" + a + "/values/01"), admin,
                "{\"cdNm\":\"하나 변경\",\"useYn\":\"N\",\"sortSeqno\":1,\"higherDomainNo\":" + b + ",\"higherCdVal\":\"x\"}")
                .getResponse().getStatus());
        assertEquals(400, sendJson(put(api + "/" + b + "/values/x"), admin,
                "{\"cdNm\":\"상위\",\"higherDomainNo\":" + a + ",\"higherCdVal\":\"01\"}").getResponse().getStatus());
        assertEquals(3, jdbc.queryForObject("select count(*) from tb_st_std_chg_hist where std_sbj_sp_cd = 'CODE_VALUE'"
                + " and sbj_no = ? and cd_val = '01'", Integer.class, a));
        String values = body(admin, api + "/" + a + "/values?keyword=하나");
        assertTrue(values.contains("하나 변경") && values.contains("유효값상위코드") && has(values, "\"total\":1"), values);

        String[] head = { "작업구분", "코드 도메인명", "코드값", "코드명", "약어 코드명", "영문 코드명", "정렬 순서", "사용여부", "정의", "상위 도메인명",
                "상위 코드값" };
        String url = "/api/companies/ITM/code-values/upload";
        byte[] file = xlsx(head, new String[][] {
                { "신규", "유효값시험코드", "02", "둘", "", "Two", "2", "", "", "", "" },
                { "신규", "유효값시험코드", "01", "하나", "", "", "", "", "", "", "" },
                { "수정", "유효값시험코드", "04", "넷 변경", "", "", "", "", "", "", "" },
                { "신규", "없는도메인", "05", "다섯", "", "", "", "", "", "", "" },
                { "신규", "유효값시험코드", "03", "셋", "", "", "", "", "", "유효값상위코드", "x" },
                { "신규", "유효값시험코드", "06", "여섯", "", "", "abc", "", "", "", "" },
                { "", "유효값시험코드", "07", "", "", "", "", "", "", "", "" } });
        String preview = upload(admin, url + "/check", "codes.xlsx", file, null);
        assertTrue(has(preview, "\"total\":7") && has(preview, "\"registered\":2") && has(preview, "\"changed\":1")
                && has(preview, "\"skipped\":1") && has(preview, "\"errors\":2") && has(preview, "\"noWork\":1"), preview);
        assertEquals(0, jdbc.queryForObject("select count(*) from tb_st_cd_valid_val where domain_no = ? and cd_val = '02'", Integer.class, a));
        String saved = upload(admin, url, "codes.xlsx", file, null);
        assertTrue(saved.contains("\"saved\":true") && has(saved, "\"registered\":2"), saved);
        assertEquals(b, jdbc.queryForObject("select higher_domain_no from tb_st_cd_valid_val where domain_no = ? and cd_val = '03'", Long.class, a));
        assertEquals("넷 변경", jdbc.queryForObject("select cd_nm from tb_st_cd_valid_val where domain_no = ? and cd_val = '04'", String.class, a));
        assertEquals(1, jdbc.queryForObject("select count(*) from tb_ad_xls_upld where trgt_sp_cd = 'CODE'", Integer.class));
        assertTrue(body(admin, "/api/companies/ITM/excel-errors/codes").contains("\"columns\":["));

        byte[] second = xlsx(head, new String[][] {
                { "신규", "유효값시험코드", "08", "여덟", "", "", "", "", "", "", "" } });
        assertTrue(has(upload(user, url, "codes.xlsx", second, null), "\"registered\":1"));
        assertEquals(200, mvc.perform(xlsx("/api/companies/ITM/code-values.xlsx")
                .session(admin)).andReturn().getResponse().getStatus());
        assertEquals(200, mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/forms/codes.xlsx")
                .session(admin)).andReturn().getResponse().getStatus());
    }

    private String upload(MockHttpSession session, String path, String name, byte[] content, String reason)
            throws Exception {
        var builder = org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart(path)
                .file(new org.springframework.mock.web.MockMultipartFile("file", name, null, content))
                .with(csrf()).session(session);
        if (reason != null) {
            builder.param("reason", reason);
        }
        return mvc.perform(builder).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private byte[] xlsx(String[] headers, String[][] rows) throws Exception {
        try (var book = new org.apache.poi.xssf.usermodel.XSSFWorkbook();
                var out = new java.io.ByteArrayOutputStream()) {
            var sheet = book.createSheet("WORDS");
            var head = sheet.createRow(0);
            for (int column = 0; column < headers.length; column++) {
                head.createCell(column).setCellValue(headers[column]);
            }
            for (int index = 0; index < rows.length; index++) {
                var row = sheet.createRow(index + 1);
                for (int column = 0; column < rows[index].length; column++) {
                    row.createCell(column).setCellValue(rows[index][column]);
                }
            }
            book.write(out);
            return out.toByteArray();
        }
    }

    private long no(String column, String table, String nameColumn, String name) {
        return jdbc.queryForObject("select " + column + " from " + table + " where " + nameColumn + " = ? and std_stat_cd <> 'DISCARDED'",
                Long.class, name);
    }

    private String termVersion(MockHttpSession session, long trmNo) throws Exception {
        String json = body(session, "/api/companies/ITM/terms/" + trmNo);
        int from = json.indexOf("\"version\":\"") + 11;
        return json.substring(from, json.indexOf('"', from));
    }
}

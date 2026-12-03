package dadic.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import dadic.auth.service.SignupService.SignupForm;
import dadic.request.mapper.RequestMapper;
import dadic.request.row.RequestRow;
import dadic.user.mapper.CompanyMapper;
import dadic.user.mapper.UserMapper;
import dadic.user.row.CompanyRow;
import dadic.user.row.UserRow;
import jakarta.servlet.http.HttpSession;

class SignupServiceTest {

    private UserMapper userMapper;
    private CompanyMapper companyMapper;
    private RequestMapper requestMapper;
    private CaptchaService captchaService;
    private HttpSession session;
    private SignupService service;

    @BeforeEach
    void setUp() {
        userMapper = mock(UserMapper.class);
        companyMapper = mock(CompanyMapper.class);
        requestMapper = mock(RequestMapper.class);
        captchaService = mock(CaptchaService.class);
        session = mock(HttpSession.class);
        Clock clock = Clock.fixed(Instant.parse("2026-12-02T00:00:00Z"), ZoneId.of("Asia/Seoul"));
        service = new SignupService(userMapper, companyMapper, requestMapper, captchaService,
                new BCryptPasswordEncoder(4), clock);
        when(captchaService.verify(any(), any())).thenReturn(true);
        when(companyMapper.findById("ACME")).thenReturn(new CompanyRow());
        when(companyMapper.findDomains("ACME")).thenReturn(List.of("acme.com"));
    }

    private SignupForm form(String userId) {
        return new SignupForm(userId, "홍길동", "Passw0rd!x", "Passw0rd!x", "ACME", "USER", "2026-12-02", "2026-12-31",
                "ABCDE");
    }

    private ResponseStatusException refused(SignupForm form) {
        return assertThrows(ResponseStatusException.class, () -> service.signup(form, session, "127.0.0.1"));
    }

    @Test
    void savesPendingUserRequestAndMembershipRequest() {
        Mockito.doAnswer(call -> {
            UserRow row = call.getArgument(0);
            row.userNo = 9L;
            return 1;
        }).when(userMapper).insertUser(any());
        Mockito.doAnswer(call -> {
            RequestRow row = call.getArgument(0);
            row.rqtNo = 77L;
            return 1;
        }).when(requestMapper).insertRequest(any());

        service.signup(form("  Kim@ACME.com "), session, "127.0.0.1");

        InOrder order = inOrder(userMapper, requestMapper);
        order.verify(userMapper).insertUser(Mockito.argThat(u -> "kim@acme.com".equals(u.userId)
                && UserRow.STAT_PENDING.equals(u.userStatCd) && !"Passw0rd!x".equals(u.passwdHashVal)));
        order.verify(requestMapper).insertRequest(Mockito.argThat(r -> "SIGNUP".equals(r.rqtKindCd)
                && "WAIT".equals(r.rqtStatCd) && "ACME".equals(r.coId) && r.rqtUserNo == 9L));
        order.verify(requestMapper).insertBelonRequest(77L, null, "USER", "20261202", "20261231");
    }

    @Test
    void mailDomainOfAnotherCompanyIsRefusedWithSingleMessage() {
        ResponseStatusException e = refused(form("kim@other.com"));

        assertEquals(HttpStatus.BAD_REQUEST.value(), e.getStatusCode().value());
        assertEquals(SignupService.MSG_REFUSED, e.getReason());
        verify(userMapper, never()).insertUser(any());
    }

    @Test
    void companyWithoutMailDomainRefusesEveryone() {
        when(companyMapper.findDomains("ACME")).thenReturn(List.of());

        assertEquals(SignupService.MSG_REFUSED, refused(form("kim@acme.com")).getReason());
    }

    @Test
    void existingAccountIsRefusedWithSameMessageAsDomainMismatch() {
        UserRow existing = new UserRow();
        existing.userNo = 3L;
        existing.userStatCd = UserRow.STAT_ACTIVE;
        when(userMapper.findById("kim@acme.com")).thenReturn(existing);

        assertEquals(SignupService.MSG_REFUSED, refused(form("kim@acme.com")).getReason());
        verify(userMapper, never()).deleteUser(anyLong());
    }

    @Test
    void pendingAccountIsRefusedToo() {
        UserRow existing = new UserRow();
        existing.userNo = 3L;
        existing.userStatCd = UserRow.STAT_PENDING;
        when(userMapper.findById("kim@acme.com")).thenReturn(existing);

        assertEquals(SignupService.MSG_REFUSED, refused(form("kim@acme.com")).getReason());
    }

    @Test
    void rejectedAccountIsReplacedAfterClearingItsRequests() {
        UserRow existing = new UserRow();
        existing.userNo = 3L;
        existing.userStatCd = UserRow.STAT_REJECTED;
        when(userMapper.findById("kim@acme.com")).thenReturn(existing);

        service.signup(form("kim@acme.com"), session, "127.0.0.1");

        InOrder order = inOrder(requestMapper, userMapper);
        order.verify(requestMapper).clearRequestUser(3L);
        order.verify(userMapper).deleteUser(3L);
        order.verify(userMapper).insertUser(any());
    }

    @Test
    void wrongCaptchaSavesNothing() {
        when(captchaService.verify(any(), any())).thenReturn(false);

        ResponseStatusException e = refused(form("kim@acme.com"));

        assertEquals("자동 입력 방지 문자를 다시 확인하세요.", e.getReason());
        verify(userMapper, never()).insertUser(any());
    }

    @Test
    void adminRoleCannotBeRequested() {
        SignupForm admin = new SignupForm("kim@acme.com", "홍길동", "Passw0rd!x", "Passw0rd!x", "ACME", "ADMIN", "2026-12-02",
                "2026-12-31", "ABCDE");

        assertEquals(HttpStatus.BAD_REQUEST.value(), refused(admin).getStatusCode().value());
        verify(userMapper, never()).insertUser(any());
    }

    @Test
    void passwordMismatchAndWeakPasswordAreRefused() {
        SignupForm mismatch = new SignupForm("kim@acme.com", "홍길동", "Passw0rd!x", "Passw0rd!y", "ACME", "USER",
                "2026-12-02", "2026-12-31", "ABCDE");
        SignupForm weak = new SignupForm("kim@acme.com", "홍길동", "password", "password", "ACME", "USER", "2026-12-02",
                "2026-12-31", "ABCDE");

        refused(mismatch);
        refused(weak);
        verify(userMapper, never()).insertUser(any());
    }

    @Test
    void endDateInThePastAndReversedPeriodAreRefused() {
        SignupForm past = new SignupForm("kim@acme.com", "홍길동", "Passw0rd!x", "Passw0rd!x", "ACME", "USER", "2026-11-01",
                "2026-12-01", "ABCDE");
        SignupForm reversed = new SignupForm("kim@acme.com", "홍길동", "Passw0rd!x", "Passw0rd!x", "ACME", "USER",
                "2026-12-31", "2026-12-10", "ABCDE");

        refused(past);
        refused(reversed);
        verify(userMapper, never()).insertUser(any());
    }

    @Test
    void notAnEmailIsRefusedBeforeAnyLookup() {
        refused(form("kim"));

        verify(userMapper, never()).findById(eq("kim"));
    }
}

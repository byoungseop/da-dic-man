package dadic.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import dadic.auth.service.LoginResult.Outcome;
import dadic.user.mapper.UserMapper;
import dadic.user.row.UserRow;

class LoginServiceTest {

    private static final String ID = "hong@company.com";
    private static final String PASSWORD = "Passw0rd!x";

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final MockHttpSession session = new MockHttpSession();
    private UserMapper userMapper;
    private CaptchaService captcha;
    private LoginService service;

    @BeforeEach
    void setUp() {
        userMapper = mock(UserMapper.class);
        captcha = mock(CaptchaService.class);
        Clock clock = Clock.fixed(Instant.parse("2026-12-02T00:00:00Z"), ZoneId.of("Asia/Seoul"));
        service = new LoginService(userMapper, captcha, encoder, clock);
        when(captcha.verify(any(), any())).thenReturn(true);
    }

    private UserRow user(String status, String locked) {
        UserRow row = new UserRow();
        row.userNo = 7L;
        row.userId = ID;
        row.userNm = "홍길동";
        row.passwdHashVal = encoder.encode(PASSWORD);
        row.userStatCd = status;
        row.loginFailNum = 0;
        row.lckYn = locked;
        row.passwdChgNeedYn = "N";
        return row;
    }

    private LoginResult attempt(String id, String password) {
        return service.attempt(id, password, "ABCDE", session, "10.0.0.1");
    }

    @Test
    void blankInputDoesNotTouchCaptchaOrDatabase() {
        assertEquals(Outcome.BLANK, attempt("", PASSWORD).outcome());
        assertEquals(Outcome.BLANK, attempt(ID, "").outcome());
        verifyNoInteractions(userMapper);
        verify(captcha, never()).verify(any(), any());
    }

    @Test
    void wrongCaptchaStopsBeforePasswordCheckAndDoesNotCountAsFailure() {
        when(captcha.verify(any(), any())).thenReturn(false);

        LoginResult result = attempt(ID, PASSWORD);

        assertEquals(Outcome.CAPTCHA, result.outcome());
        verifyNoInteractions(userMapper);
    }

    @Test
    void unknownAccountGetsGenericMessage() {
        when(userMapper.findById(ID)).thenReturn(null);

        LoginResult result = attempt(ID, PASSWORD);

        assertEquals(Outcome.INVALID, result.outcome());
        assertEquals("아이디 또는 비밀번호가 올바르지 않습니다.", result.message());
        verify(userMapper, never()).increaseFail(anyLong(), anyInt());
    }

    @Test
    void pendingAccountLooksLikeUnknownAccount() {
        when(userMapper.findById(ID)).thenReturn(user(UserRow.STAT_PENDING, "N"));

        LoginResult result = attempt(ID, PASSWORD);

        assertEquals(Outcome.INVALID, result.outcome());
        verify(userMapper, never()).increaseFail(anyLong(), anyInt());
    }

    @Test
    void lockedAccountIsRefusedWithoutCountingAgain() {
        when(userMapper.findById(ID)).thenReturn(user(UserRow.STAT_ACTIVE, "Y"));

        LoginResult result = attempt(ID, PASSWORD);

        assertEquals(Outcome.LOCKED, result.outcome());
        verify(userMapper, never()).increaseFail(anyLong(), anyInt());
    }

    @Test
    void wrongPasswordIncreasesFailureCount() {
        UserRow row = user(UserRow.STAT_ACTIVE, "N");
        when(userMapper.findById(ID)).thenReturn(row);
        when(userMapper.findByNo(7L)).thenReturn(row);

        LoginResult result = attempt(ID, "wrong");

        assertEquals(Outcome.INVALID, result.outcome());
        verify(userMapper).increaseFail(7L, 5);
    }

    @Test
    void fifthFailureReportsLocked() {
        UserRow row = user(UserRow.STAT_ACTIVE, "N");
        UserRow locked = user(UserRow.STAT_ACTIVE, "Y");
        when(userMapper.findById(ID)).thenReturn(row);
        when(userMapper.findByNo(7L)).thenReturn(locked);

        LoginResult result = attempt(ID, "wrong");

        assertEquals(Outcome.LOCKED, result.outcome());
    }

    @Test
    void rejectedAccountWithCorrectPasswordGetsReasonButNoLogin() {
        when(userMapper.findById(ID)).thenReturn(user(UserRow.STAT_REJECTED, "N"));
        when(userMapper.findRejectReason(7L)).thenReturn("소속 확인 불가");

        LoginResult result = attempt(ID, PASSWORD);

        assertEquals(Outcome.REJECTED, result.outcome());
        assertTrue(result.message().contains("소속 확인 불가"));
        verify(userMapper, never()).resetFailAndLogin(anyLong(), any());
    }

    @Test
    void rejectedAccountWithWrongPasswordGetsGenericMessage() {
        UserRow row = user(UserRow.STAT_REJECTED, "N");
        when(userMapper.findById(ID)).thenReturn(row);
        when(userMapper.findByNo(7L)).thenReturn(row);

        LoginResult result = attempt(ID, "wrong");

        assertEquals(Outcome.INVALID, result.outcome());
    }

    @Test
    void successResetsFailureCountAndRecordsLogin() {
        UserRow row = user(UserRow.STAT_ACTIVE, "N");
        when(userMapper.findById(ID)).thenReturn(row);

        LoginResult result = attempt("  Hong@Company.com ", PASSWORD);

        assertTrue(result.success());
        verify(userMapper).resetFailAndLogin(eq(7L), any());
    }
}

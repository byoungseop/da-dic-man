package dadic.auth.service;

import java.time.Clock;
import java.time.LocalDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dadic.auth.service.LoginResult.Outcome;
import dadic.common.IdPolicy;
import dadic.user.mapper.UserMapper;
import dadic.user.row.UserRow;
import jakarta.servlet.http.HttpSession;

/** 로그인 판정(02 공통 구조 3.1, 04-4 시스템 2절) */
@Service
public class LoginService {

    static final int FAIL_LIMIT = 5;
    static final String MSG_BLANK = "아이디와 비밀번호를 입력하세요.";
    static final String MSG_CAPTCHA = "자동 입력 방지 문자를 다시 확인하세요.";
    static final String MSG_INVALID = "아이디 또는 비밀번호가 올바르지 않습니다.";
    static final String MSG_LOCKED = "로그인에 5회 실패하여 잠겼습니다. 관리자에게 문의하세요.";

    private static final Logger AUDIT = LoggerFactory.getLogger("dadic.audit");

    private final UserMapper userMapper;
    private final CaptchaService captchaService;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    /** 없는 아이디도 해시 비교를 한 번 하게 해 응답 시간으로 계정 존재가 드러나지 않게 한다 */
    private final String dummyHash;

    public LoginService(UserMapper userMapper, CaptchaService captchaService, PasswordEncoder passwordEncoder,
            Clock clock) {
        this.userMapper = userMapper;
        this.captchaService = captchaService;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.dummyHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    @Transactional
    public LoginResult attempt(String rawId, String password, String captcha, HttpSession session, String ip) {
        String id = IdPolicy.normalize(rawId);
        if (id.isEmpty() || password == null || password.isEmpty()) {
            return LoginResult.fail(Outcome.BLANK, MSG_BLANK);
        }
        if (!captchaService.verify(session, captcha)) {
            audit("CAPTCHA", ip, id);
            return LoginResult.fail(Outcome.CAPTCHA, MSG_CAPTCHA);
        }

        UserRow user = IdPolicy.isValid(id) ? userMapper.findById(id) : null;
        if (user == null || UserRow.STAT_PENDING.equals(user.userStatCd)) {
            passwordEncoder.matches(password, dummyHash);
            audit(user == null ? "NO_ACCOUNT" : "PENDING", ip, id);
            return LoginResult.fail(Outcome.INVALID, MSG_INVALID);
        }
        if (user.isLocked()) {
            audit("LOCKED", ip, id);
            return LoginResult.fail(Outcome.LOCKED, MSG_LOCKED);
        }
        if (!passwordEncoder.matches(password, user.passwdHashVal)) {
            userMapper.increaseFail(user.userNo, FAIL_LIMIT);
            UserRow after = userMapper.findByNo(user.userNo);
            audit("BAD_PASSWORD", ip, id);
            if (after != null && after.isLocked()) {
                return LoginResult.fail(Outcome.LOCKED, MSG_LOCKED);
            }
            return LoginResult.fail(Outcome.INVALID, MSG_INVALID);
        }
        if (UserRow.STAT_REJECTED.equals(user.userStatCd)) {
            String reason = userMapper.findRejectReason(user.userNo);
            audit("REJECTED", ip, id);
            return LoginResult.fail(Outcome.REJECTED,
                    "가입 신청이 반려되었습니다." + (reason == null || reason.isBlank() ? "" : " 사유: " + reason));
        }

        userMapper.resetFailAndLogin(user.userNo, LocalDateTime.now(clock));
        AUDIT.info("kind=LOGIN result=SUCCESS ip={} id={}", cleanIp(ip), id);
        return new LoginResult(Outcome.SUCCESS, null, user);
    }

    /** R-M-38: 이메일 형식일 때만 아이디를 남기고, 그 밖에는 "형식 오류"만 남긴다 */
    private void audit(String reason, String ip, String normalizedId) {
        String shown = IdPolicy.isValid(normalizedId) ? normalizedId : "형식 오류";
        AUDIT.warn("kind=LOGIN result=FAIL reason={} ip={} id={}", reason, cleanIp(ip), shown);
    }

    private static String cleanIp(String ip) {
        if (ip == null) {
            return "-";
        }
        return ip.replaceAll("[^0-9a-fA-F.:]", "");
    }
}

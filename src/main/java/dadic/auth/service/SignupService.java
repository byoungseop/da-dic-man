package dadic.auth.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import dadic.common.DatePolicy;
import dadic.common.IdPolicy;
import dadic.common.PasswordPolicy;
import dadic.request.mapper.RequestMapper;
import dadic.request.row.RequestRow;
import dadic.user.mapper.CompanyMapper;
import dadic.user.mapper.UserMapper;
import dadic.user.row.CompanyRow;
import dadic.user.row.UserRow;
import jakarta.servlet.http.HttpSession;

/** 회원가입 요청(04-4 시스템 3절, R-M-32, R-M-35~38, R-U-28) */
@Service
public class SignupService {

    public record CompanyOption(String coId, String coNm) {
    }

    public record SignupForm(String userId, String userNm, String password, String passwordConfirm, String coId,
            String roleCd, String beginDt, String endDt, String captcha) {
    }

    static final String MSG_REFUSED = "가입이 불가합니다.";
    private static final String MSG_CAPTCHA = "자동 입력 방지 문자를 다시 확인하세요.";
    private static final Logger AUDIT = LoggerFactory.getLogger("dadic.audit");

    private final UserMapper userMapper;
    private final CompanyMapper companyMapper;
    private final RequestMapper requestMapper;
    private final CaptchaService captchaService;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public SignupService(UserMapper userMapper, CompanyMapper companyMapper, RequestMapper requestMapper,
            CaptchaService captchaService, PasswordEncoder passwordEncoder, Clock clock) {
        this.userMapper = userMapper;
        this.companyMapper = companyMapper;
        this.requestMapper = requestMapper;
        this.captchaService = captchaService;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<CompanyOption> companies() {
        List<CompanyOption> options = new ArrayList<>();
        for (CompanyRow row : companyMapper.findJoinable()) {
            options.add(new CompanyOption(row.coId, row.coNm));
        }
        return options;
    }

    @Transactional
    public void signup(SignupForm form, HttpSession session, String ip) {
        String id = IdPolicy.normalize(form.userId());
        String name = form.userNm() == null ? "" : form.userNm().trim();
        if (id.isEmpty() || name.isEmpty() || isBlank(form.password()) || isBlank(form.coId()) || isBlank(form.roleCd())) {
            throw badRequest("빈 칸을 모두 입력하세요.");
        }
        if (!captchaService.verify(session, form.captcha())) {
            audit("CAPTCHA", ip, id);
            throw badRequest(MSG_CAPTCHA);
        }
        if (!IdPolicy.isValid(id)) {
            throw badRequest("아이디는 회사 이메일 형식으로 100자 이하로 입력하세요.");
        }
        if (name.length() > 50) {
            throw badRequest("이름은 50자 이하로 입력하세요.");
        }
        String passwordMessage = PasswordPolicy.check(form.password());
        if (passwordMessage != null) {
            throw badRequest(passwordMessage);
        }
        if (!form.password().equals(form.passwordConfirm())) {
            throw badRequest("비밀번호와 확인 값이 다릅니다.");
        }
        if (!"USER".equals(form.roleCd()) && !"APPROVER".equals(form.roleCd())) {
            throw badRequest("요청 롤은 USER 또는 APPROVER만 선택할 수 있습니다.");
        }
        String begin = DatePolicy.fromIso(form.beginDt());
        String end = DatePolicy.fromIso(form.endDt());
        if (begin == null || end == null || begin.compareTo(end) > 0) {
            throw badRequest("시작일은 종료일보다 늦을 수 없습니다.");
        }
        if (end.compareTo(DatePolicy.today(clock)) < 0) {
            throw badRequest("종료일은 오늘 이후여야 합니다.");
        }

        String domain = id.substring(id.indexOf('@') + 1);
        if (companyMapper.findById(form.coId()) == null || !companyMapper.findDomains(form.coId()).contains(domain)) {
            throw refuse("DOMAIN", ip, id);
        }

        UserRow existing = userMapper.findById(id);
        if (existing != null) {
            if (!UserRow.STAT_REJECTED.equals(existing.userStatCd)) {
                throw refuse("ID_EXISTS", ip, id);
            }
            requestMapper.clearRequestUser(existing.userNo);
            userMapper.deleteUser(existing.userNo);
        }

        LocalDateTime now = LocalDateTime.now(clock);
        UserRow user = new UserRow();
        user.userId = id;
        user.userNm = name;
        user.passwdHashVal = passwordEncoder.encode(form.password());
        user.userStatCd = UserRow.STAT_PENDING;
        user.passwdChgNeedYn = "N";
        user.regDttm = now;
        try {
            userMapper.insertUser(user);
        } catch (DuplicateKeyException e) {
            throw refuse("ID_EXISTS", ip, id);
        }

        RequestRow request = new RequestRow();
        request.coId = form.coId();
        request.rqtKindCd = RequestRow.KIND_SIGNUP;
        request.rqtSpCd = RequestRow.SP_REGISTER;
        request.rqtStatCd = RequestRow.STAT_WAIT;
        request.rqtUserNo = user.userNo;
        request.rqtUserId = id;
        request.rqtUserNm = name;
        request.rqtDttm = now;
        requestMapper.insertRequest(request);
        requestMapper.insertBelonRequest(request.rqtNo, null, form.roleCd(), begin, end);
        AUDIT.info("kind=SIGNUP result=SUCCESS ip={} id={}", cleanIp(ip), id);
    }

    private ResponseStatusException refuse(String reason, String ip, String id) {
        audit(reason, ip, id);
        return badRequest(MSG_REFUSED);
    }

    /** R-M-38: 이메일 형식일 때만 아이디를 남기고, 그 밖에는 "형식 오류"만 남긴다 */
    private void audit(String reason, String ip, String normalizedId) {
        String shown = IdPolicy.isValid(normalizedId) ? normalizedId : "형식 오류";
        AUDIT.warn("kind=SIGNUP result=FAIL reason={} ip={} id={}", reason, cleanIp(ip), shown);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private static String cleanIp(String ip) {
        return ip == null ? "-" : ip.replaceAll("[^0-9a-fA-F.:]", "");
    }
}

package dadic.user.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import dadic.common.DatePolicy;
import dadic.common.PasswordPolicy;
import dadic.common.security.ViewContext;
import dadic.request.mapper.RequestMapper;
import dadic.request.row.RequestRow;
import dadic.user.mapper.BelonMapper;
import dadic.user.mapper.CompanyMapper;
import dadic.user.mapper.UserMapper;
import dadic.user.row.BelonRow;
import dadic.user.row.CompanyRow;
import dadic.user.row.UserRow;

/** 프로필, 회사 추가·기간 연장 신청, 비밀번호 변경(04-4 시스템 4, 5절) */
@Service
public class ProfileService {

    public record BelongingView(Long belonNo, String coId, String coNm, String roleCd, String beginDt, String endDt,
            String state, boolean canExtend) {
    }

    public record PendingView(Long rqtNo, String kind, String coId, String coNm, String roleCd, String beginDt,
            String endDt, String requestedAt) {
    }

    public record CompanyOption(String coId, String coNm) {
    }

    public record ProfileView(String userId, String userNm, List<BelongingView> belongings, List<PendingView> pending,
            List<CompanyOption> companies) {
    }

    public record CompanyRequestForm(String coId, String roleCd, String beginDt, String endDt) {
    }

    public record ExtensionRequestForm(Long belonNo, String endDt) {
    }

    public record PasswordForm(String currentPassword, String newPassword, String newPasswordConfirm) {
    }

    public enum Outcome {
        CHANGED, WRONG_CURRENT, LOCKED
    }

    public record PasswordResult(Outcome outcome, String newHash) {
    }

    public static final int FAIL_LIMIT = 5;
    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final UserMapper userMapper;
    private final BelonMapper belonMapper;
    private final CompanyMapper companyMapper;
    private final RequestMapper requestMapper;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public ProfileService(UserMapper userMapper, BelonMapper belonMapper, CompanyMapper companyMapper,
            RequestMapper requestMapper, PasswordEncoder passwordEncoder, Clock clock) {
        this.userMapper = userMapper;
        this.belonMapper = belonMapper;
        this.companyMapper = companyMapper;
        this.requestMapper = requestMapper;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ProfileView profile(ViewContext context) {
        String today = DatePolicy.today(clock);
        List<BelonRow> mine = belonMapper.findUnreleasedByUser(context.userNo);
        Set<String> joined = new HashSet<>();
        List<BelongingView> belongings = new ArrayList<>();
        for (BelonRow b : mine) {
            joined.add(b.coId);
            String state = b.endDt.compareTo(today) < 0 ? "기간 만료" : b.beginDt.compareTo(today) > 0 ? "시작 전" : "사용";
            belongings.add(new BelongingView(b.belonNo, b.coId, b.coNm, b.roleCd, DatePolicy.toIso(b.beginDt),
                    DatePolicy.toIso(b.endDt), state, !"ADMIN".equals(b.roleCd)));
        }
        List<PendingView> pending = new ArrayList<>();
        for (RequestRow r : requestMapper.findWaitingByUser(context.userNo)) {
            pending.add(new PendingView(r.rqtNo, r.rqtKindCd, r.coId, r.coNm, r.roleCd, DatePolicy.toIso(r.beginDt),
                    DatePolicy.toIso(r.endDt), r.rqtDttm.format(MINUTE)));
        }
        List<CompanyOption> companies = new ArrayList<>();
        for (CompanyRow c : companyMapper.findAll()) {
            if (!joined.contains(c.coId)) {
                companies.add(new CompanyOption(c.coId, c.coNm));
            }
        }
        return new ProfileView(context.userId, context.userName, belongings, pending, companies);
    }

    @Transactional
    public void requestCompany(ViewContext context, CompanyRequestForm form) {
        UserRow user = lockActiveUser(context);
        if (form.coId() == null || companyMapper.findById(form.coId()) == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "회사를 선택하세요.");
        }
        if (!"USER".equals(form.roleCd()) && !"APPROVER".equals(form.roleCd())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "요청 롤은 USER 또는 APPROVER만 선택할 수 있습니다.");
        }
        String begin = DatePolicy.fromIso(form.beginDt());
        String end = DatePolicy.fromIso(form.endDt());
        if (begin == null || end == null || begin.compareTo(end) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "시작일은 종료일보다 늦을 수 없습니다.");
        }
        if (end.compareTo(DatePolicy.today(clock)) < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "종료일은 오늘 이후여야 합니다.");
        }
        if (belonMapper.findUnreleased(user.userNo, form.coId()) != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 그 회사에 소속되어 있습니다.");
        }
        requireNoWaiting(user.userNo, form.coId());
        Long rqtNo = insertRequest(user, form.coId(), RequestRow.KIND_CO_ADD, RequestRow.SP_REGISTER);
        requestMapper.insertBelonRequest(rqtNo, null, form.roleCd(), begin, end);
    }

    @Transactional
    public void requestExtension(ViewContext context, ExtensionRequestForm form) {
        UserRow user = lockActiveUser(context);
        BelonRow belon = form.belonNo() == null ? null : belonMapper.lockById(form.belonNo());
        if (belon == null || !belon.userNo.equals(user.userNo) || "Y".equals(belon.relesYn)
                || "ADMIN".equals(belon.roleCd)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "기간을 연장할 수 없는 소속입니다.");
        }
        String end = DatePolicy.fromIso(form.endDt());
        if (end == null || end.compareTo(DatePolicy.today(clock)) < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "종료일은 오늘 이후여야 합니다.");
        }
        if (end.compareTo(belon.endDt) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "종료일은 현재 종료일보다 뒤여야 합니다.");
        }
        requireNoWaiting(user.userNo, belon.coId);
        Long rqtNo = insertRequest(user, belon.coId, RequestRow.KIND_EXTEND, RequestRow.SP_CHANGE);
        requestMapper.insertBelonRequest(rqtNo, belon.belonNo, belon.roleCd, belon.beginDt, end);
    }

    /** 틀린 현재 비밀번호는 로그인 실패와 같이 센다(R-M-34). 이 결과는 저장돼야 하므로 예외로 알리지 않는다 */
    @Transactional
    public PasswordResult changePassword(ViewContext context, PasswordForm form) {
        UserRow user = userMapper.lockByNo(context.userNo);
        if (user == null || !UserRow.STAT_ACTIVE.equals(user.userStatCd)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "권한이 없습니다.");
        }
        String current = form.currentPassword() == null ? "" : form.currentPassword();
        if (!passwordEncoder.matches(current, user.passwdHashVal)) {
            userMapper.increaseFail(user.userNo, FAIL_LIMIT);
            UserRow after = userMapper.findByNo(user.userNo);
            return new PasswordResult(after != null && after.isLocked() ? Outcome.LOCKED : Outcome.WRONG_CURRENT, null);
        }
        String message = PasswordPolicy.check(form.newPassword());
        if (message != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }
        if (!form.newPassword().equals(form.newPasswordConfirm())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "새 비밀번호와 확인 값이 다릅니다.");
        }
        if (passwordEncoder.matches(form.newPassword(), user.passwdHashVal)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "현재 비밀번호와 다른 비밀번호를 입력하세요.");
        }
        String hash = passwordEncoder.encode(form.newPassword());
        userMapper.changePassword(user.userNo, hash, LocalDateTime.now(clock));
        return new PasswordResult(Outcome.CHANGED, hash);
    }

    private UserRow lockActiveUser(ViewContext context) {
        UserRow user = userMapper.lockByNo(context.userNo);
        if (user == null || !UserRow.STAT_ACTIVE.equals(user.userStatCd)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "권한이 없습니다.");
        }
        return user;
    }

    private void requireNoWaiting(Long userNo, String coId) {
        if (requestMapper.countWaitingBelonRequests(userNo, coId) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "그 회사에 처리 대기 중인 신청이 있습니다.");
        }
    }

    private Long insertRequest(UserRow user, String coId, String kind, String sp) {
        RequestRow request = new RequestRow();
        request.coId = coId;
        request.rqtKindCd = kind;
        request.rqtSpCd = sp;
        request.rqtStatCd = RequestRow.STAT_WAIT;
        request.rqtUserNo = user.userNo;
        request.rqtUserId = user.userId;
        request.rqtUserNm = user.userNm;
        request.rqtDttm = LocalDateTime.now(clock);
        requestMapper.insertRequest(request);
        return request.rqtNo;
    }
}

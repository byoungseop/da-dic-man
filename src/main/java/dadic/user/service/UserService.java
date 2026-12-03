package dadic.user.service;

import static dadic.dictionary.service.StandardRules.likeKey;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import dadic.command.service.AdminCommandService;
import dadic.common.DatePolicy;
import dadic.common.IdPolicy;
import dadic.common.PasswordPolicy;
import dadic.common.security.Access;
import dadic.common.security.ViewContext;
import dadic.dictionary.service.StandardRules;
import dadic.request.mapper.RequestMapper;
import dadic.user.mapper.BelonMapper;
import dadic.user.mapper.CompanyMapper;
import dadic.user.mapper.RoleMapper;
import dadic.user.mapper.UserMapper;
import dadic.user.row.BelonRow;
import dadic.user.row.UserRow;

/** 사용자 관리(04-4 시스템 7~9절, SC-70·71·75) */
@Service
public class UserService {

    public record Search(String name, String coId, String roleCd, boolean idle, String since, int page, int size) {
    }

    public record Membership(Long belonNo, String coId, String coNm, String roleCd, String beginDt, String endDt,
            boolean canExtend, boolean canRelease) {
    }

    public record UserItem(Long userNo, String userId, String userNm, String lastLoginAt, boolean locked,
            List<Membership> memberships) {
    }

    public record UserPage(int total, int page, int size, List<UserItem> items) {
    }

    public record UserDetail(Long userNo, String userId, String userNm, boolean locked, boolean canReset,
            boolean canUnlock, List<Membership> memberships) {
    }

    public record AddForm(String userNm, String userId, String password, String passwordConfirm, boolean admin,
            String coId, String roleCd, String beginDt, String endDt) {
    }

    public record TemporaryPassword(String userId, String userNm, String password) {
    }

    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final String LETTERS = "abcdefghjkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String DIGITS = "23456789";
    private static final String SPECIALS = "!@#$%^&*";
    private static final int TEMPORARY_LENGTH = 12;

    private final UserMapper userMapper;
    private final BelonMapper belonMapper;
    private final CompanyMapper companyMapper;
    private final RoleMapper roleMapper;
    private final RequestMapper requestMapper;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public UserService(UserMapper userMapper, BelonMapper belonMapper, CompanyMapper companyMapper,
            RoleMapper roleMapper, RequestMapper requestMapper, PasswordEncoder passwordEncoder, Clock clock) {
        this.userMapper = userMapper;
        this.belonMapper = belonMapper;
        this.companyMapper = companyMapper;
        this.roleMapper = roleMapper;
        this.requestMapper = requestMapper;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public UserPage list(ViewContext context, Search search) {
        Access.requireApprover(context);
        String scope = scopeCoId(context, search.coId());
        LocalDateTime idleBefore = null;
        if (search.idle()) {
            String since = DatePolicy.fromIso(search.since());
            if (since == null) {
                throw badRequest("미접속 기준일을 입력하세요.");
            }
            idleBefore = LocalDate.parse(since, DateTimeFormatter.BASIC_ISO_DATE).atStartOfDay();
        }
        int size = StandardRules.pageSize(search.size());
        int page = Math.max(1, search.page());
        String name = likeKey(search.name());
        String coId = blankToNull(search.coId());
        String role = blankToNull(search.roleCd());
        int total = userMapper.count(context.userNo, scope, name, coId, role, idleBefore);
        List<UserRow> users = userMapper.search(context.userNo, scope, name, coId, role, idleBefore, size,
                (page - 1) * size);
        Map<Long, List<Membership>> memberships = new HashMap<>();
        if (!users.isEmpty()) {
            for (BelonRow row : belonMapper.findUnreleasedByUsers(users.stream().map(u -> u.userNo).toList(), scope)) {
                memberships.computeIfAbsent(row.userNo, no -> new ArrayList<>()).add(membership(context, row));
            }
        }
        List<UserItem> items = users.stream()
                .map(u -> new UserItem(u.userNo, u.userId, u.userNm,
                        u.lastLoginDttm == null ? null : u.lastLoginDttm.format(MINUTE), u.isLocked(),
                        memberships.getOrDefault(u.userNo, List.of())))
                .toList();
        return new UserPage(total, page, size, items);
    }

    @Transactional(readOnly = true)
    public UserDetail detail(ViewContext context, Long userNo) {
        Access.requireApprover(context);
        String scope = scopeCoId(context, null);
        UserRow user = userMapper.findByNo(userNo);
        if (user == null || !UserRow.STAT_ACTIVE.equals(user.userStatCd) || user.userNo.equals(context.userNo)) {
            throw notFound();
        }
        List<BelonRow> rows = belonMapper.findUnreleasedByUsers(List.of(userNo), scope);
        if (scope != null && rows.stream().noneMatch(row -> "USER".equals(row.roleCd))) {
            throw notFound();
        }
        boolean admin = Access.isAdmin(context);
        return new UserDetail(user.userNo, user.userId, user.userNm, user.isLocked(), admin, admin && user.isLocked(),
                rows.stream().map(row -> membership(context, row)).toList());
    }

    @Transactional
    public void add(ViewContext context, AddForm form) {
        Access.requireAdmin(context);
        String id = IdPolicy.normalize(form.userId());
        String name = form.userNm() == null ? "" : form.userNm().strip();
        if (name.isEmpty() || name.length() > 50) {
            throw badRequest("이름을 50자 이하로 입력하세요.");
        }
        if (!IdPolicy.isValid(id)) {
            throw badRequest("아이디는 회사 이메일 형식으로 100자 이하로 입력하세요.");
        }
        String passwordMessage = PasswordPolicy.check(form.password());
        if (passwordMessage != null) {
            throw badRequest(passwordMessage);
        }
        if (!form.password().equals(form.passwordConfirm())) {
            throw badRequest("비밀번호와 확인 값이 다릅니다.");
        }
        BelonRow belon = new BelonRow();
        String today = DatePolicy.today(clock);
        if (form.admin()) {
            belon.coId = AdminCommandService.HQ_CO_ID;
            belon.roleCd = "ADMIN";
            belon.beginDt = today;
            belon.endDt = "99991231";
        } else {
            if (form.coId() == null || companyMapper.findById(form.coId()) == null) {
                throw badRequest("회사를 선택하세요.");
            }
            if (!"USER".equals(form.roleCd()) && !"APPROVER".equals(form.roleCd())) {
                throw badRequest("롤은 USER 또는 APPROVER만 선택할 수 있습니다.");
            }
            belon.coId = form.coId();
            belon.roleCd = form.roleCd();
            belon.beginDt = DatePolicy.fromIso(form.beginDt());
            belon.endDt = DatePolicy.fromIso(form.endDt());
            if (belon.beginDt == null || belon.endDt == null || belon.beginDt.compareTo(belon.endDt) > 0) {
                throw badRequest("시작일은 종료일보다 늦을 수 없습니다.");
            }
            if (belon.endDt.compareTo(today) < 0) {
                throw badRequest("종료일은 오늘 이후여야 합니다.");
            }
        }
        UserRow existing = userMapper.findById(id);
        if (existing != null) {
            if (!UserRow.STAT_REJECTED.equals(existing.userStatCd)) {
                throw duplicatedId();
            }
            requestMapper.clearRequestUser(existing.userNo);
            userMapper.deleteUser(existing.userNo);
        }
        LocalDateTime now = LocalDateTime.now(clock);
        UserRow user = new UserRow();
        user.userId = id;
        user.userNm = name;
        user.passwdHashVal = passwordEncoder.encode(form.password());
        user.userStatCd = UserRow.STAT_ACTIVE;
        user.passwdChgNeedYn = "Y";
        user.regDttm = now;
        user.regUserNo = context.userNo;
        try {
            userMapper.insertUser(user);
        } catch (DuplicateKeyException e) {
            throw duplicatedId();
        }
        belon.userNo = user.userNo;
        belonMapper.insertBelon(belon, context.userNo, now);
        belonMapper.insertHist(belon.belonNo, null, now);
    }

    @Transactional
    public void extend(ViewContext context, Long userNo, Long belonNo, String endIso) {
        BelonRow belon = lockTarget(context, userNo, belonNo);
        if ("ADMIN".equals(belon.roleCd)) {
            throw badRequest("ADMIN 소속의 기간은 바꾸지 않습니다.");
        }
        String end = DatePolicy.fromIso(endIso);
        if (end == null || end.compareTo(belon.endDt) <= 0 || end.compareTo(DatePolicy.today(clock)) < 0) {
            throw badRequest("현재 종료일보다 뒤이고 오늘 이후인 날짜를 입력하세요.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        belonMapper.updateEnd(belonNo, end, context.userNo, now);
        belonMapper.insertHist(belonNo, null, now);
    }

    @Transactional
    public void release(ViewContext context, Long userNo, Long belonNo) {
        Access.requireApprover(context);
        if (userNo.equals(context.userNo)) {
            throw badRequest("본인의 소속은 해제할 수 없습니다.");
        }
        // ADMIN 해제가 겹쳐도 한 명은 남도록 롤 행을 먼저 잠근다(LR-04)
        roleMapper.lockAdminRole();
        BelonRow belon = lockTarget(context, userNo, belonNo);
        LocalDateTime now = LocalDateTime.now(clock);
        belonMapper.release(belonNo, context.userNo, now);
        if ("ADMIN".equals(belon.roleCd) && userMapper.countUsableAdmin() < 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ADMIN이 1명 이상 남아야 합니다.");
        }
        belonMapper.insertHist(belonNo, null, now);
    }

    @Transactional
    public void unlock(ViewContext context, Long userNo) {
        Access.requireAdmin(context);
        UserRow user = lockActive(userNo);
        if (!user.isLocked()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "잠긴 계정이 아닙니다.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        userMapper.unlock(userNo, context.userNo, now);
        userMapper.insertProcHist(userNo, "UNLOCK", context.userNo, now);
    }

    /** 임시 비밀번호는 응답에 한 번만 담고 해시만 저장한다(R-M-5) */
    @Transactional
    public TemporaryPassword resetPassword(ViewContext context, Long userNo) {
        Access.requireAdmin(context);
        if (userNo.equals(context.userNo)) {
            throw badRequest("본인의 비밀번호는 프로필에서 변경하세요.");
        }
        UserRow user = lockActive(userNo);
        String password = temporaryPassword();
        LocalDateTime now = LocalDateTime.now(clock);
        userMapper.issueTemporaryPassword(userNo, passwordEncoder.encode(password), context.userNo, now);
        userMapper.insertProcHist(userNo, "PWD_RESET", context.userNo, now);
        return new TemporaryPassword(user.userId, user.userNm, password);
    }

    private String temporaryPassword() {
        String all = LETTERS + DIGITS + SPECIALS;
        List<Character> rest = new ArrayList<>();
        rest.add(pick(DIGITS));
        rest.add(pick(SPECIALS));
        while (rest.size() < TEMPORARY_LENGTH - 1) {
            rest.add(pick(all));
        }
        StringBuilder password = new StringBuilder().append(pick(LETTERS));
        while (!rest.isEmpty()) {
            password.append(rest.remove(random.nextInt(rest.size())).charValue());
        }
        return password.toString();
    }

    private char pick(String chars) {
        return chars.charAt(random.nextInt(chars.length()));
    }

    private UserRow lockActive(Long userNo) {
        UserRow user = userMapper.lockByNo(userNo);
        if (user == null || !UserRow.STAT_ACTIVE.equals(user.userStatCd)) {
            throw notFound();
        }
        return user;
    }

    /** 처리할 회사는 요청 값이 아니라 소속 행에서 읽어 권한을 확인한다 */
    private BelonRow lockTarget(ViewContext context, Long userNo, Long belonNo) {
        Access.requireApprover(context);
        BelonRow belon = belonMapper.lockById(belonNo);
        if (belon == null || !belon.userNo.equals(userNo)) {
            throw notFound();
        }
        if (!manages(context, belon)) {
            throw Access.forbidden();
        }
        if ("Y".equals(belon.relesYn)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 해제된 소속입니다.");
        }
        return belon;
    }

    private static boolean manages(ViewContext context, BelonRow belon) {
        return Access.isAdmin(context) || (Access.canManage(context, belon.coId) && "USER".equals(belon.roleCd));
    }

    private static Membership membership(ViewContext context, BelonRow row) {
        boolean manages = manages(context, row);
        return new Membership(row.belonNo, row.coId, row.coNm, row.roleCd, DatePolicy.toIso(row.beginDt),
                DatePolicy.toIso(row.endDt), manages && !"ADMIN".equals(row.roleCd), manages);
    }

    private static String scopeCoId(ViewContext context, String requested) {
        if (Access.isAdmin(context)) {
            return null;
        }
        if (blankToNull(requested) != null) {
            Access.requireManage(context, requested);
        }
        return context.workCoId;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "사용자를 찾을 수 없습니다.");
    }

    private static ResponseStatusException duplicatedId() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "이미 사용 중이거나 승인 대기 중인 아이디입니다.");
    }
}

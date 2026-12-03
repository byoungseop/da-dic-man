package dadic.command.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dadic.user.mapper.BelonMapper;
import dadic.user.mapper.CompanyMapper;
import dadic.user.mapper.RoleMapper;
import dadic.user.mapper.UserMapper;
import dadic.user.row.BelonRow;
import dadic.user.row.UserRow;

/** 최초 ADMIN 생성과 비밀번호 초기화(R-M-16, LR-23, 05 ADMIN 명령 설계) */
@Service
public class AdminCommandService {

    public static final String HQ_CO_ID = "ITM";
    public static final String HQ_CO_NM = "본사";

    public enum Kind {
        CREATE, RESET, DENY_ID_EXISTS, DENY_USABLE_ADMIN, DENY_NOT_ADMIN
    }

    public enum ApplyResult {
        DONE, STATE_CHANGED
    }

    private final UserMapper userMapper;
    private final BelonMapper belonMapper;
    private final CompanyMapper companyMapper;
    private final RoleMapper roleMapper;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public AdminCommandService(UserMapper userMapper, BelonMapper belonMapper, CompanyMapper companyMapper,
            RoleMapper roleMapper, PasswordEncoder passwordEncoder, Clock clock) {
        this.userMapper = userMapper;
        this.belonMapper = belonMapper;
        this.companyMapper = companyMapper;
        this.roleMapper = roleMapper;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    public int roleCount() {
        return roleMapper.countRoles();
    }

    @Transactional(readOnly = true)
    public Kind judge(String userId) {
        if (userMapper.countAdminBelon() == 0) {
            return userMapper.findById(userId) != null ? Kind.DENY_ID_EXISTS : Kind.CREATE;
        }
        if (userMapper.countUsableAdmin() > 0) {
            return Kind.DENY_USABLE_ADMIN;
        }
        return userMapper.findAdminAccount(userId) == null ? Kind.DENY_NOT_ADMIN : Kind.RESET;
    }

    /** ADMIN 행을 잠근 뒤 처음부터 다시 판단하고, 입력 때와 같을 때만 저장한다 */
    @Transactional
    public ApplyResult apply(Kind expected, String userId, String userName, String password) {
        roleMapper.lockAdminRole();
        if (judge(userId) != expected) {
            return ApplyResult.STATE_CHANGED;
        }
        LocalDateTime now = LocalDateTime.now(clock);
        String hash = passwordEncoder.encode(password);
        if (expected == Kind.CREATE) {
            create(userId, userName, hash, now);
        } else {
            UserRow target = userMapper.findAdminAccount(userId);
            userMapper.resetPassword(target.userNo, hash, now);
            userMapper.insertProcHist(target.userNo, "ADMIN_RECOVERY", null, now);
        }
        return ApplyResult.DONE;
    }

    private void create(String userId, String userName, String hash, LocalDateTime now) {
        UserRow user = new UserRow();
        user.userId = userId;
        user.userNm = userName;
        user.passwdHashVal = hash;
        user.userStatCd = UserRow.STAT_ACTIVE;
        user.passwdChgNeedYn = "N";
        user.regDttm = now;
        userMapper.insertUser(user);

        if (companyMapper.findById(HQ_CO_ID) == null) {
            companyMapper.insertCompany(HQ_CO_ID, HQ_CO_NM, user.userNo, now);
        }
        BelonRow belon = new BelonRow();
        belon.userNo = user.userNo;
        belon.coId = HQ_CO_ID;
        belon.roleCd = "ADMIN";
        belon.beginDt = LocalDate.now(clock).format(DateTimeFormatter.BASIC_ISO_DATE);
        belon.endDt = "99991231";
        belonMapper.insertBelon(belon, user.userNo, now);
        belonMapper.insertHist(belon.belonNo, null, now);
    }
}

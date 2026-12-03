package dadic.common.security;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;

import dadic.common.security.ViewContext.CompanyItem;
import dadic.common.security.ViewContext.MenuItem;
import dadic.common.service.MenuService;
import dadic.user.mapper.BelonMapper;
import dadic.user.mapper.UserMapper;
import dadic.user.row.BelonRow;
import dadic.user.row.UserRow;
import jakarta.servlet.http.HttpSession;

/** 요청마다 계정 상태, 세션, 소속과 롤을 DB에서 다시 읽는다(02 공통 구조 3.3, 4절) */
@Service
public class AuthContextService {

    private static final DateTimeFormatter YMD = DateTimeFormatter.BASIC_ISO_DATE;

    private final UserMapper userMapper;
    private final BelonMapper belonMapper;
    private final MenuService menuService;
    private final SingleLoginRegistry singleLogin;
    private final Clock clock;

    public AuthContextService(UserMapper userMapper, BelonMapper belonMapper, MenuService menuService,
            SingleLoginRegistry singleLogin, Clock clock) {
        this.userMapper = userMapper;
        this.belonMapper = belonMapper;
        this.menuService = menuService;
        this.singleLogin = singleLogin;
        this.clock = clock;
    }

    /** 세션이 더 이상 유효하지 않으면 null */
    public ViewContext resolve(AppPrincipal principal, HttpSession session, String currentPath) {
        UserRow user = userMapper.findByNo(principal.userNo());
        if (user == null || !UserRow.STAT_ACTIVE.equals(user.userStatCd)) {
            return null;
        }
        if (!user.passwdHashVal.equals(session.getAttribute(SessionKeys.PWD_FP))) {
            return null;
        }
        if (!singleLogin.isCurrent(user.userNo, session.getId())) {
            return null;
        }

        String today = LocalDate.now(clock).format(YMD);
        List<BelonRow> belongings = belonMapper.findValid(user.userNo, today);

        Map<String, CompanyItem> companies = new LinkedHashMap<>();
        boolean admin = false;
        for (BelonRow b : belongings) {
            companies.putIfAbsent(b.coId, new CompanyItem(b.coId, b.coNm));
            if ("ADMIN".equals(b.roleCd)) {
                admin = true;
            }
        }
        List<CompanyItem> companyList = new ArrayList<>(companies.values());

        String workCoId = null;
        String workCoNm = null;
        if (!companyList.isEmpty()) {
            Object saved = session.getAttribute(SessionKeys.WORK_CO);
            CompanyItem chosen = companyList.get(0);
            for (CompanyItem c : companyList) {
                if (c.coId.equals(saved)) {
                    chosen = c;
                }
            }
            workCoId = chosen.coId;
            workCoNm = chosen.coNm;
            session.setAttribute(SessionKeys.WORK_CO, workCoId);
        }

        String role = null;
        if (admin) {
            role = "ADMIN";
        } else if (workCoId != null) {
            for (BelonRow b : belongings) {
                if (b.coId.equals(workCoId)) {
                    role = b.roleCd;
                }
            }
        }

        List<MenuItem> menus = role == null ? List.of() : menuService.tree(role);
        Set<String> menuPaths = new HashSet<>();
        for (MenuItem group : menus) {
            for (MenuItem item : group.children) {
                menuPaths.add(item.menuPath);
            }
        }

        return new ViewContext(user.userNo, user.userId, user.userNm, "Y".equals(user.passwdChgNeedYn), role, workCoId,
                workCoNm, companyList, menus, menuPaths, currentPath);
    }
}

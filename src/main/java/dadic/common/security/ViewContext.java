package dadic.common.security;

import java.util.List;
import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;

/** 요청 하나에서 화면 틀과 권한 확인에 쓰는 값 */
public class ViewContext {

    public static final String ATTR = "dadic.viewContext";

    public static class CompanyItem {
        public final String coId;
        public final String coNm;

        public CompanyItem(String coId, String coNm) {
            this.coId = coId;
            this.coNm = coNm;
        }
    }

    public static class MenuItem {
        public final String menuNm;
        public final String menuPath;
        public final List<MenuItem> children;

        public MenuItem(String menuNm, String menuPath, List<MenuItem> children) {
            this.menuNm = menuNm;
            this.menuPath = menuPath;
            this.children = children;
        }
    }

    public final Long userNo;
    public final String userId;
    public final String userName;
    public final boolean passwordChangeNeeded;
    /** 유효한 소속에서 정한 롤. 유효한 소속이 없으면 null */
    public final String role;
    public final String workCoId;
    public final String workCoNm;
    public final List<CompanyItem> companies;
    public final List<MenuItem> menus;
    public final Set<String> menuPaths;
    public final String currentPath;

    public ViewContext(Long userNo, String userId, String userName, boolean passwordChangeNeeded, String role,
            String workCoId, String workCoNm, List<CompanyItem> companies, List<MenuItem> menus, Set<String> menuPaths,
            String currentPath) {
        this.userNo = userNo;
        this.userId = userId;
        this.userName = userName;
        this.passwordChangeNeeded = passwordChangeNeeded;
        this.role = role;
        this.workCoId = workCoId;
        this.workCoNm = workCoNm;
        this.companies = companies;
        this.menus = menus;
        this.menuPaths = menuPaths;
        this.currentPath = currentPath;
    }

    public static ViewContext from(HttpServletRequest request) {
        return (ViewContext) request.getAttribute(ATTR);
    }

    public boolean hasValidBelonging() {
        return role != null;
    }

    public String menuName(String path) {
        for (MenuItem group : menus) {
            for (MenuItem item : group.children) {
                if (path.equals(item.menuPath)) {
                    return item.menuNm;
                }
            }
        }
        return path;
    }
}

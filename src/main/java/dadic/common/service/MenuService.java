package dadic.common.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import dadic.common.mapper.MenuMapper;
import dadic.common.row.MenuRow;
import dadic.common.security.ViewContext.MenuItem;

@Service
public class MenuService {

    private final MenuMapper menuMapper;

    public MenuService(MenuMapper menuMapper) {
        this.menuMapper = menuMapper;
    }

    /** 롤에 허용된 메뉴를 대메뉴(자식이 있는 것)와 소메뉴로 만든다 */
    public List<MenuItem> tree(String roleCd) {
        List<MenuRow> rows = menuMapper.findByRole(roleCd);
        List<MenuItem> groups = new ArrayList<>();
        for (MenuRow parent : rows) {
            if (parent.higherMenuNo != null) {
                continue;
            }
            List<MenuItem> children = new ArrayList<>();
            for (MenuRow child : rows) {
                if (parent.menuNo.equals(child.higherMenuNo) && child.menuPath != null) {
                    children.add(new MenuItem(child.menuNm, child.menuPath, List.of()));
                }
            }
            if (!children.isEmpty()) {
                groups.add(new MenuItem(parent.menuNm, null, children));
            }
        }
        return groups;
    }
}

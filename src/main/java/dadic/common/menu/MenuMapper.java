package dadic.common.menu;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface MenuMapper {

    List<MenuRow> findByRole(@Param("roleCd") String roleCd);
}

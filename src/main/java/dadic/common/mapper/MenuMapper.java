package dadic.common.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import dadic.common.row.MenuRow;

@Mapper
public interface MenuMapper {

    List<MenuRow> findByRole(@Param("roleCd") String roleCd);
}

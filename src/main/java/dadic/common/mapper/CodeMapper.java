package dadic.common.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import dadic.common.row.CodeRow;

@Mapper
public interface CodeMapper {

    List<CodeRow> findByGroup(@Param("grpId") String grpId);

    int countUsable(@Param("grpId") String grpId, @Param("cdVal") String cdVal);
}

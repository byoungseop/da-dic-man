package dadic.common.code;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CodeMapper {

    List<CodeRow> findByGroup(@Param("grpId") String grpId);

    int countUsable(@Param("grpId") String grpId, @Param("cdVal") String cdVal);
}

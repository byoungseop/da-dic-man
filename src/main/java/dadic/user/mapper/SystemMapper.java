package dadic.user.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import dadic.user.row.SystemRow;

@Mapper
public interface SystemMapper {

    List<SystemRow> findByCompany(@Param("coId") String coId);

    SystemRow lockById(@Param("sysNo") Long sysNo);

    int insertSystem(@Param("system") SystemRow system, @Param("regUserNo") Long regUserNo,
            @Param("now") LocalDateTime now);

    int updateSystem(@Param("sysNo") Long sysNo, @Param("sysNm") String sysNm, @Param("dbmsCd") String dbmsCd,
            @Param("modUserNo") Long modUserNo, @Param("now") LocalDateTime now);

    int countTables(@Param("sysNo") Long sysNo);

    int deleteSystem(@Param("sysNo") Long sysNo, @Param("modUserNo") Long modUserNo, @Param("now") LocalDateTime now);
}

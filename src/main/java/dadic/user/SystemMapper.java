package dadic.user;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SystemMapper {

    List<SystemRow> findByCompany(@Param("coId") String coId);

    SystemRow lockById(@Param("sysNo") Long sysNo);

    int insertSystem(@Param("system") SystemRow system, @Param("regUserNo") Long regUserNo,
            @Param("now") LocalDateTime now);

    int updateDbms(@Param("sysNo") Long sysNo, @Param("dbmsCd") String dbmsCd, @Param("modUserNo") Long modUserNo,
            @Param("now") LocalDateTime now);
}

package dadic.user;

import java.time.LocalDateTime;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CompanyMapper {

    CompanyRow findById(@Param("coId") String coId);

    int insertCompany(@Param("coId") String coId, @Param("coNm") String coNm, @Param("regUserNo") Long regUserNo,
            @Param("now") LocalDateTime now);
}

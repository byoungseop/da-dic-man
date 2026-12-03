package dadic.user.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import dadic.user.row.CompanyRow;
import dadic.user.row.DomainRow;

@Mapper
public interface CompanyMapper {

    CompanyRow findById(@Param("coId") String coId);

    List<CompanyRow> findAll();

    /** 메일 도메인이 하나 이상 있어 가입할 수 있는 회사 */
    List<CompanyRow> findJoinable();

    CompanyRow lockById(@Param("coId") String coId);

    int insertCompany(@Param("coId") String coId, @Param("coNm") String coNm, @Param("regUserNo") Long regUserNo,
            @Param("now") LocalDateTime now);

    int updateName(@Param("coId") String coId, @Param("coNm") String coNm, @Param("modUserNo") Long modUserNo,
            @Param("now") LocalDateTime now);

    List<DomainRow> findAllDomains();

    List<String> findDomains(@Param("coId") String coId);

    int insertDomain(@Param("coId") String coId, @Param("domain") String domain, @Param("regUserNo") Long regUserNo,
            @Param("now") LocalDateTime now);

    int deleteDomains(@Param("coId") String coId);
}

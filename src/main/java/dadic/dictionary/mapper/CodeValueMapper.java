package dadic.dictionary.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import dadic.dictionary.row.CodeValueRow;
import dadic.dictionary.row.StdDomainRow;

@Mapper
public interface CodeValueMapper {

    int countDomains(@Param("coId") String coId, @Param("key") String key);

    List<StdDomainRow> findDomains(@Param("coId") String coId, @Param("key") String key, @Param("limit") int limit,
            @Param("offset") long offset);

    List<StdDomainRow> findDomainOptions(@Param("coId") String coId);

    StdDomainRow findDomain(@Param("domainNo") Long domainNo);

    int countValues(@Param("domainNo") Long domainNo, @Param("key") String key);

    List<CodeValueRow> findValues(@Param("domainNo") Long domainNo, @Param("key") String key, @Param("limit") int limit,
            @Param("offset") long offset);

    List<CodeValueRow> findAllValues(@Param("domainNo") Long domainNo);

    List<CodeValueRow> findExport(@Param("coId") String coId, @Param("key") String key);

    CodeValueRow findValue(@Param("domainNo") Long domainNo, @Param("cdVal") String cdVal);

    int countHigher(@Param("domainNo") Long domainNo, @Param("cdVal") String cdVal);

    void insertValue(@Param("domainNo") Long domainNo, @Param("value") CodeValueRow value, @Param("userNo") Long userNo,
            @Param("now") LocalDateTime now);

    void updateValue(@Param("domainNo") Long domainNo, @Param("value") CodeValueRow value, @Param("userNo") Long userNo,
            @Param("now") LocalDateTime now);
}

package dadic.dictionary.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import dadic.dictionary.row.CodeValueRow;
import dadic.dictionary.row.StdDomainRow;

@Mapper
public interface DomainMapper {

    int countList(@Param("coId") String coId, @Param("name") String name, @Param("groupCd") String groupCd,
            @Param("classCd") String classCd);

    List<StdDomainRow> findList(@Param("coId") String coId, @Param("name") String name,
            @Param("groupCd") String groupCd, @Param("classCd") String classCd, @Param("limit") int limit,
            @Param("offset") long offset);

    List<StdDomainRow> findExport(@Param("coId") String coId, @Param("name") String name,
            @Param("groupCd") String groupCd, @Param("classCd") String classCd);

    List<StdDomainRow> findUsable(@Param("coId") String coId, @Param("name") String name,
            @Param("includeWaiting") boolean includeWaiting);

    StdDomainRow findById(@Param("domainNo") Long domainNo);

    StdDomainRow lockById(@Param("domainNo") Long domainNo);

    StdDomainRow lockShare(@Param("domainNo") Long domainNo);

    StdDomainRow findByName(@Param("coId") String coId, @Param("domainNm") String domainNm);

    int countClassification(@Param("groupCd") String groupCd, @Param("classCd") String classCd);

    int countReferences(@Param("domainNo") Long domainNo);

    void insertDomain(@Param("domain") StdDomainRow domain, @Param("userNo") Long userNo,
            @Param("now") LocalDateTime now);

    void updateDomain(@Param("domain") StdDomainRow domain, @Param("userNo") Long userNo,
            @Param("now") LocalDateTime now);

    void discard(@Param("domainNo") Long domainNo, @Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    int activate(@Param("domainNo") Long domainNo, @Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    int discardWaiting(@Param("domainNo") Long domainNo, @Param("userNo") Long userNo,
            @Param("now") LocalDateTime now);

    List<CodeValueRow> findCodeValues(@Param("domainNo") Long domainNo);

    void insertCodeValue(@Param("domainNo") Long domainNo, @Param("value") CodeValueRow value,
            @Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    void updateCodeValue(@Param("domainNo") Long domainNo, @Param("value") CodeValueRow value,
            @Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    void insertHist(@Param("coId") String coId, @Param("sbjSpCd") String sbjSpCd, @Param("domainNo") Long domainNo,
            @Param("cdVal") String cdVal, @Param("itemNm") String itemNm, @Param("before") String before,
            @Param("reason") String reason, @Param("userNo") Long userNo, @Param("now") LocalDateTime now);
}

package dadic.dictionary.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import dadic.dictionary.row.TermRow;
import dadic.dictionary.row.TermWordRow;
import dadic.dictionary.row.WordRow;

@Mapper
public interface TermMapper {

    int countList(@Param("coId") String coId, @Param("name") String name, @Param("domainName") String domainName,
            @Param("status") String status);

    List<TermRow> findList(@Param("coId") String coId, @Param("name") String name,
            @Param("domainName") String domainName, @Param("status") String status, @Param("limit") int limit,
            @Param("offset") long offset);

    List<TermRow> findExport(@Param("coId") String coId, @Param("name") String name,
            @Param("domainName") String domainName, @Param("status") String status);

    TermRow lockShare(@Param("trmNo") Long trmNo);

    List<TermRow> findUsable(@Param("coId") String coId, @Param("name") String name);

    TermRow findById(@Param("trmNo") Long trmNo);

    TermRow lockById(@Param("trmNo") Long trmNo);

    TermRow findByName(@Param("coId") String coId, @Param("trmNm") String trmNm);

    TermRow findByNameAny(@Param("coId") String coId, @Param("trmNm") String trmNm);

    int activate(@Param("trmNo") Long trmNo, @Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    int discardWaiting(@Param("trmNo") Long trmNo, @Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    List<WordRow> findWords(@Param("trmNo") Long trmNo);

    List<TermWordRow> findCompanyTermWords(@Param("coId") String coId);

    int countColumnReferences(@Param("trmNo") Long trmNo);

    void insertTerm(@Param("term") TermRow term, @Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    void updateTerm(@Param("term") TermRow term, @Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    void updateStatus(@Param("trmNo") Long trmNo, @Param("status") String status, @Param("userNo") Long userNo,
            @Param("now") LocalDateTime now);

    void insertCompoWord(@Param("trmNo") Long trmNo, @Param("seqno") int seqno, @Param("wordNo") Long wordNo);

    void deleteCompoWords(@Param("trmNo") Long trmNo);

    int insertColumnAdvices(@Param("trmNo") Long trmNo, @Param("content") String content,
            @Param("now") LocalDateTime now);

    void insertHist(@Param("coId") String coId, @Param("trmNo") Long trmNo, @Param("itemNm") String itemNm,
            @Param("before") String before, @Param("reason") String reason, @Param("userNo") Long userNo,
            @Param("now") LocalDateTime now);
}

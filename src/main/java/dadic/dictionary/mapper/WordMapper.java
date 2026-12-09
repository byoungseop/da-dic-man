package dadic.dictionary.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import dadic.dictionary.row.ForbiddenRow;
import dadic.dictionary.row.WordRow;

@Mapper
public interface WordMapper {

    int countList(@Param("coId") String coId, @Param("name") String name, @Param("fullName") String fullName);

    List<WordRow> findList(@Param("coId") String coId, @Param("name") String name, @Param("fullName") String fullName,
            @Param("limit") int limit, @Param("offset") long offset);

    List<WordRow> findExport(@Param("coId") String coId, @Param("name") String name, @Param("fullName") String fullName);

    WordRow findById(@Param("wordNo") Long wordNo);

    WordRow lockById(@Param("wordNo") Long wordNo);

    WordRow lockShare(@Param("wordNo") Long wordNo);

    List<WordRow> findByNames(@Param("coId") String coId, @Param("names") List<String> names);

    List<WordRow> findByAbbr(@Param("coId") String coId, @Param("engAbbrNm") String engAbbrNm);

    List<String> findForbidden(@Param("wordNo") Long wordNo);

    List<ForbiddenRow> findCompanyForbidden(@Param("coId") String coId);

    List<ForbiddenRow> findForbiddenOwners(@Param("coId") String coId, @Param("names") List<String> names);

    int countDomainClass(@Param("classCd") String classCd);

    int countUsage(@Param("wordNo") Long wordNo);

    void insertWord(@Param("word") WordRow word, @Param("regUserNo") Long regUserNo, @Param("now") LocalDateTime now);

    void updateWord(@Param("word") WordRow word, @Param("modUserNo") Long modUserNo, @Param("now") LocalDateTime now);

    void updateSeqno(@Param("wordNo") Long wordNo, @Param("frstSeqno") int frstSeqno,
            @Param("modUserNo") Long modUserNo, @Param("now") LocalDateTime now);

    void discard(@Param("wordNo") Long wordNo, @Param("modUserNo") Long modUserNo, @Param("now") LocalDateTime now);

    int activate(@Param("wordNo") Long wordNo, @Param("frstSeqno") int frstSeqno, @Param("modUserNo") Long modUserNo,
            @Param("now") LocalDateTime now);

    int discardWaiting(@Param("wordNo") Long wordNo, @Param("modUserNo") Long modUserNo,
            @Param("now") LocalDateTime now);

    void insertForbidden(@Param("wordNo") Long wordNo, @Param("fbwordNm") String fbwordNm);

    void deleteForbidden(@Param("wordNo") Long wordNo);

    void insertHist(@Param("coId") String coId, @Param("wordNo") Long wordNo, @Param("itemNm") String itemNm,
            @Param("before") String before, @Param("reason") String reason, @Param("userNo") Long userNo,
            @Param("now") LocalDateTime now);
}

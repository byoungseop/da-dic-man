package dadic.dictionary.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import dadic.dictionary.row.ColumnRow;
import dadic.dictionary.row.StdDomainRow;
import dadic.dictionary.row.TermRow;
import dadic.dictionary.row.WordRow;

@Mapper
public interface SearchMapper {

    int countWords(@Param("coId") String coId, @Param("keyword") String keyword);

    List<WordRow> findWords(@Param("coId") String coId, @Param("keyword") String keyword, @Param("limit") int limit,
            @Param("offset") long offset);

    int countDomains(@Param("coId") String coId, @Param("keyword") String keyword);

    List<StdDomainRow> findDomains(@Param("coId") String coId, @Param("keyword") String keyword, @Param("limit") int limit,
            @Param("offset") long offset);

    int countTerms(@Param("coId") String coId, @Param("keyword") String keyword);

    List<TermRow> findTerms(@Param("coId") String coId, @Param("keyword") String keyword, @Param("limit") int limit,
            @Param("offset") long offset);

    int countColumns(@Param("coId") String coId, @Param("keyword") String keyword);

    List<ColumnRow> findColumns(@Param("coId") String coId, @Param("keyword") String keyword, @Param("limit") int limit,
            @Param("offset") long offset);
}

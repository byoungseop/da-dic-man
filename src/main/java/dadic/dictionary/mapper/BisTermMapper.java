package dadic.dictionary.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import dadic.dictionary.row.BisTermRow;

@Mapper
public interface BisTermMapper {

    int count(@Param("coId") String coId, @Param("keyword") String keyword);

    List<BisTermRow> find(@Param("coId") String coId, @Param("keyword") String keyword, @Param("limit") int limit,
            @Param("offset") long offset);

    List<BisTermRow> findExport(@Param("coId") String coId, @Param("keyword") String keyword);

    BisTermRow lockByNo(@Param("coId") String coId, @Param("bisTrmNo") Long bisTrmNo);

    BisTermRow findByName(@Param("coId") String coId, @Param("name") String name);

    int insert(@Param("term") BisTermRow term, @Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    int update(@Param("term") BisTermRow term, @Param("userNo") Long userNo, @Param("now") LocalDateTime now);
}

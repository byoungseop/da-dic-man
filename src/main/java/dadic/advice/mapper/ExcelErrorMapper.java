package dadic.advice.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import dadic.advice.row.ExcelErrorSearchRow;

@Mapper
public interface ExcelErrorMapper {

    int countErrors(@Param("coId") String coId, @Param("target") String target, @Param("userNo") Long userNo,
            @Param("from") LocalDateTime from, @Param("to") LocalDateTime to, @Param("fileName") String fileName,
            @Param("result") String result, @Param("reason") String reason,
            @Param("uploadNo") Long uploadNo);

    List<ExcelErrorSearchRow> findErrors(@Param("coId") String coId, @Param("target") String target,
            @Param("userNo") Long userNo, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
            @Param("fileName") String fileName, @Param("result") String result, @Param("reason") String reason,
            @Param("uploadNo") Long uploadNo, @Param("limit") int limit,
            @Param("offset") long offset);
}

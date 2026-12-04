package dadic.advice.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import dadic.advice.row.AdviceCondition;
import dadic.advice.row.AdviceRow;
import dadic.advice.row.AdviceTargetRow;

@Mapper
public interface AdviceMapper {

    List<AdviceRow> findList(AdviceCondition condition);

    int countList(AdviceCondition condition);

    AdviceTargetRow findTableTarget(@Param("tblNo") Long tblNo);

    AdviceTargetRow findColumnTarget(@Param("columnNo") Long columnNo);

    AdviceTargetRow findTempTarget(@Param("tempTblNo") Long tempTblNo);

    AdviceTargetRow findTempColumnTarget(@Param("tempColumnNo") Long tempColumnNo);

    int insertAdvice(@Param("target") AdviceTargetRow target, @Param("kind") String kind, @Param("content") String content,
            @Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    int startAdvice(@Param("recmNo") Long recmNo, @Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    int finishAdvice(@Param("recmNo") Long recmNo, @Param("userNo") Long userNo, @Param("now") LocalDateTime now);
}

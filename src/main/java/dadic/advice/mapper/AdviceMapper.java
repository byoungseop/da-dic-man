package dadic.advice.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import dadic.advice.row.AdviceRow;

@Mapper
public interface AdviceMapper {

    List<AdviceRow> findOpen(@Param("userNo") Long userNo, @Param("admin") boolean admin, @Param("today") String today,
            @Param("limit") int limit);
}

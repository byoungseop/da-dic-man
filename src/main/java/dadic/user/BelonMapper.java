package dadic.user;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface BelonMapper {

    /** 해제되지 않았고 오늘이 시작일~종료일 안인 소속 */
    List<BelonRow> findValid(@Param("userNo") Long userNo, @Param("today") String today);

    int insertBelon(@Param("belon") BelonRow belon, @Param("regUserNo") Long regUserNo, @Param("now") LocalDateTime now);

    /** 변경 직후의 소속을 이력에 복사한다 */
    int insertHist(@Param("belonNo") Long belonNo, @Param("now") LocalDateTime now);
}

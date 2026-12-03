package dadic.user.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import dadic.user.row.BelonRow;

@Mapper
public interface BelonMapper {

    /** 해제되지 않았고 오늘이 시작일~종료일 안인 소속 */
    List<BelonRow> findValid(@Param("userNo") Long userNo, @Param("today") String today);

    int insertBelon(@Param("belon") BelonRow belon, @Param("regUserNo") Long regUserNo, @Param("now") LocalDateTime now);

    /** 변경 직후의 소속을 이력에 복사한다. 신청으로 바꾼 것이면 신청번호를 함께 남긴다 */
    int insertHist(@Param("belonNo") Long belonNo, @Param("rqtNo") Long rqtNo, @Param("now") LocalDateTime now);

    BelonRow findById(@Param("belonNo") Long belonNo);

    BelonRow lockById(@Param("belonNo") Long belonNo);

    BelonRow findUnreleased(@Param("userNo") Long userNo, @Param("coId") String coId);

    List<BelonRow> findUnreleasedByUser(@Param("userNo") Long userNo);

    /** 해제되지 않은 소속. coId가 있으면 그 회사 것만 */
    List<BelonRow> findUnreleasedByUsers(@Param("userNos") List<Long> userNos, @Param("coId") String coId);

    int release(@Param("belonNo") Long belonNo, @Param("modUserNo") Long modUserNo, @Param("now") LocalDateTime now);

    int updateEnd(@Param("belonNo") Long belonNo, @Param("endDt") String endDt, @Param("modUserNo") Long modUserNo,
            @Param("now") LocalDateTime now);
}

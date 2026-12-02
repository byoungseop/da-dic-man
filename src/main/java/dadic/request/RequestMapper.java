package dadic.request;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface RequestMapper {

    int insertRequest(RequestRow request);

    int insertBelonRequest(@Param("rqtNo") Long rqtNo, @Param("belonNo") Long belonNo, @Param("roleCd") String roleCd,
            @Param("beginDt") String beginDt, @Param("endDt") String endDt);

    RequestRow findDetail(@Param("rqtNo") Long rqtNo);

    RequestRow lockDetail(@Param("rqtNo") Long rqtNo);

    List<RequestRow> findWaitingByUser(@Param("userNo") Long userNo);

    List<RequestRow> search(@Param("coId") String coId, @Param("userRoleOnly") boolean userRoleOnly,
            @Param("basis") String basis, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
            @Param("status") String status, @Param("limit") int limit, @Param("offset") int offset);

    int count(@Param("coId") String coId, @Param("userRoleOnly") boolean userRoleOnly, @Param("basis") String basis,
            @Param("from") LocalDateTime from, @Param("to") LocalDateTime to, @Param("status") String status);

    int markProcessed(@Param("rqtNo") Long rqtNo, @Param("status") String status, @Param("procUserNo") Long procUserNo,
            @Param("now") LocalDateTime now, @Param("reason") String reason);

    int saveGrant(@Param("rqtNo") Long rqtNo, @Param("roleCd") String roleCd, @Param("beginDt") String beginDt,
            @Param("endDt") String endDt);

    int countWaitingBelonRequests(@Param("userNo") Long userNo, @Param("coId") String coId);

    int clearRequestUser(@Param("userNo") Long userNo);
}

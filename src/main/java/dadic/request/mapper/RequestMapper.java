package dadic.request.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import dadic.dictionary.row.CodeValueRow;
import dadic.dictionary.row.StdDomainRow;
import dadic.dictionary.row.TermRow;
import dadic.dictionary.row.WordRow;
import dadic.request.row.RequestQuery;
import dadic.request.row.RequestRow;
import dadic.schema.row.HistoryRow;

@Mapper
public interface RequestMapper {

    int insertRequest(RequestRow request);

    int insertBelonRequest(@Param("rqtNo") Long rqtNo, @Param("belonNo") Long belonNo, @Param("roleCd") String roleCd,
            @Param("beginDt") String beginDt, @Param("endDt") String endDt);

    RequestRow findDetail(@Param("rqtNo") Long rqtNo);

    RequestRow lockDetail(@Param("rqtNo") Long rqtNo);

    List<RequestRow> findWaitingByUser(@Param("userNo") Long userNo);

    List<RequestRow> search(@Param("q") RequestQuery query);

    int count(@Param("q") RequestQuery query);

    int markProcessed(@Param("rqtNo") Long rqtNo, @Param("status") String status, @Param("procUserNo") Long procUserNo,
            @Param("now") LocalDateTime now, @Param("reason") String reason);

    int saveGrant(@Param("rqtNo") Long rqtNo, @Param("roleCd") String roleCd, @Param("beginDt") String beginDt,
            @Param("endDt") String endDt);

    int countWaitingBelonRequests(@Param("userNo") Long userNo, @Param("coId") String coId);

    int clearRequestUser(@Param("userNo") Long userNo);

    int insertWordRqt(@Param("rqtNo") Long rqtNo, @Param("word") WordRow word);

    int insertWordRqtForbidden(@Param("rqtNo") Long rqtNo, @Param("fbwordNm") String fbwordNm);

    int insertDomainRqt(@Param("rqtNo") Long rqtNo, @Param("domain") StdDomainRow domain);

    int insertCodeValueRqt(@Param("rqtNo") Long rqtNo, @Param("value") CodeValueRow value);

    int insertTermRqt(@Param("rqtNo") Long rqtNo, @Param("term") TermRow term);

    int insertTermRqtWord(@Param("rqtNo") Long rqtNo, @Param("seq") int seq, @Param("wordNo") Long wordNo);

    /** 새로 만들려고 대기 중인 같은 이름. 도메인은 "도메인 함께" 용어 신청 안의 것도 센다(R-S-7) */
    int countWaitingName(@Param("kind") String kind, @Param("coId") String coId, @Param("name") String name);

    /** 그 표준에 대기 중인 변경 신청(LR-26) */
    int countWaitingChange(@Param("kind") String kind, @Param("targetNo") Long targetNo);

    WordRow findWordRqt(@Param("rqtNo") Long rqtNo);

    List<String> findWordRqtForbidden(@Param("rqtNo") Long rqtNo);

    StdDomainRow findDomainRqt(@Param("rqtNo") Long rqtNo);

    List<CodeValueRow> findCodeValueRqt(@Param("rqtNo") Long rqtNo);

    TermRow findTermRqt(@Param("rqtNo") Long rqtNo);

    List<WordRow> findTermRqtWords(@Param("rqtNo") Long rqtNo);

    int setWordRqtTarget(@Param("rqtNo") Long rqtNo, @Param("targetNo") Long targetNo);

    int setDomainRqtTarget(@Param("rqtNo") Long rqtNo, @Param("targetNo") Long targetNo);

    int setTermRqtTarget(@Param("rqtNo") Long rqtNo, @Param("targetNo") Long targetNo, @Param("domainNo") Long domainNo);

    long findLastHistNo();

    /** 승인으로 생긴 표준변경이력에 신청번호를 남긴다(LR-29). 회사 행을 잠근 상태에서만 쓴다 */
    int tagHist(@Param("rqtNo") Long rqtNo, @Param("kind") String kind, @Param("targetNo") Long targetNo,
            @Param("afterHistNo") long afterHistNo);

    List<HistoryRow> findHist(@Param("rqtNo") Long rqtNo, @Param("kind") String kind);

    List<Long> orderByRequested(@Param("rqtNos") List<Long> rqtNos);
}

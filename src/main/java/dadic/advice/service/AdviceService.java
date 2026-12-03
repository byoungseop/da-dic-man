package dadic.advice.service;

import java.time.Clock;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dadic.advice.mapper.AdviceMapper;
import dadic.common.DatePolicy;
import dadic.common.security.Access;
import dadic.common.security.ViewContext;

@Service
public class AdviceService {

    public record AdviceItem(Long adviceNo, String coId, String coNm, String systemNm, Long tableNo, Long draftNo,
            String tableNm, String columnNm, String kind, String content, String status, String writerNm,
            String writtenAt, String processorNm) {
    }

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final int CARD_SIZE = 5;

    private final AdviceMapper adviceMapper;
    private final Clock clock;

    public AdviceService(AdviceMapper adviceMapper, Clock clock) {
        this.adviceMapper = adviceMapper;
        this.clock = clock;
    }

    /** 포털 카드: 유효한 소속의 모든 회사에서 완료하지 않은 권고 */
    @Transactional(readOnly = true)
    public List<AdviceItem> open(ViewContext context) {
        return adviceMapper.findOpen(context.userNo, Access.isAdmin(context), DatePolicy.today(clock), CARD_SIZE).stream()
                .map(row -> new AdviceItem(row.recmNo, row.coId, row.coNm, row.sysNm, row.tblNo,
                        row.tblNo == null ? row.tempTblNo : null, row.sbjTblNm, row.sbjColumnNm, row.recmKindCd,
                        row.recmCnts, row.recmStatCd, row.wrtUserNm, row.wrtDttm.format(DATE), row.procUserNm))
                .toList();
    }
}

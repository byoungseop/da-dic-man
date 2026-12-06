package dadic.common.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dadic.common.mapper.ExcelHistoryMapper;
import dadic.common.row.ExcelErrorRow;
import dadic.common.row.ExcelUploadRow;
import tools.jackson.databind.json.JsonMapper;

/** 엑셀 업로드 이력과 오류 내역을 남긴다. 업로드 저장과 같은 트랜잭션에서 부른다 */
@Service
public class ExcelHistoryService {

    public static final String TARGET_WORD = "WORD";
    public static final String TARGET_DOMAIN = "DOMAIN";
    public static final String TARGET_TERM = "TERM";
    public static final String TARGET_TABLE = "TABLE";
    public static final String TARGET_CODE = "CODE";

    public record Counts(int total, int registered, int changed, int skipped, int tempSaved, int excluded) {
    }

    public record Entry(int rowNo, String work, String result, String message, Map<String, String> values) {
    }

    private final ExcelHistoryMapper mapper;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    public ExcelHistoryService(ExcelHistoryMapper mapper, JsonMapper jsonMapper, Clock clock) {
        this.mapper = mapper;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
    }

    @Transactional
    public Long record(String coId, String target, String fileName, boolean errorTempSave, Counts counts,
            String rejectReason, List<Entry> entries, Long userNo) {
        LocalDateTime now = LocalDateTime.now(clock);
        ExcelUploadRow upload = new ExcelUploadRow();
        upload.coId = coId;
        upload.trgtSpCd = target;
        upload.fileNm = limit(fileName, 255);
        upload.errTmpsvYn = errorTempSave ? "Y" : "N";
        upload.totCnt = counts.total();
        upload.regCnt = counts.registered();
        upload.chgCnt = counts.changed();
        upload.skipCnt = counts.skipped();
        upload.tmpsvCnt = counts.tempSaved();
        upload.exclCnt = counts.excluded();
        upload.fileRejCnts = rejectReason == null ? null : limit(rejectReason, 4000);
        upload.regDttm = now;
        upload.regUserNo = userNo;
        mapper.insertUpload(upload);
        for (Entry entry : entries) {
            ExcelErrorRow error = new ExcelErrorRow();
            error.upldNo = upload.upldNo;
            error.rowNo = entry.rowNo();
            error.workSpNm = entry.work() == null || entry.work().isEmpty() ? null : limit(entry.work(), 50);
            error.rsltCd = entry.result();
            error.rvwCnts = limit(entry.message(), 4000);
            error.rowJson = jsonMapper.writeValueAsString(entry.values());
            error.regDttm = now;
            error.regUserNo = userNo;
            mapper.insertError(error);
        }
        return upload.upldNo;
    }

    private static String limit(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }
}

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
    public static final String TARGET_DDL = "DDL";
    public static final String TARGET_BIS_TERM = "BIS_TERM";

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
            error.rsnSpCd = reasonOf(entry.message());
            error.rvwCnts = limit(entry.message(), 4000);
            error.rowJson = jsonMapper.writeValueAsString(entry.values());
            error.regDttm = now;
            error.regUserNo = userNo;
            mapper.insertError(error);
        }
        return upload.upldNo;
    }

    /** 검토 문구에서 사유구분을 정한다. 문구는 규칙 서비스와 표준 서비스가 만들며, 위에서부터 먼저 맞는 것을 쓴다 */
    public static String reasonOf(String message) {
        if (ExcelSchemaRuleService.TABLE_ERROR.equals(message)) {
            return ExcelErrorRow.REASON_TABLE_OTHER;
        }
        if (message.contains("바뀐 값이 없습니다")) {
            return ExcelErrorRow.REASON_NO_CHANGE;
        }
        if (message.contains("작업구분") || message.contains("함께 쓸 수 없습니다")) {
            return ExcelErrorRow.REASON_WORK;
        }
        // "수정할 …이 없습니다" 뒤에 붙는 "비슷한 이름" 안내가 중복으로 분류되지 않게 먼저 본다
        if (message.startsWith("수정할 ")) {
            return ExcelErrorRow.REASON_REFERENCE;
        }
        if (containsAny(message, "필수", "수식", "Y 또는 N", "입력하세요", "까지 입력", "정수여야", "형식이 올바르지 않", "중 하나여야", "제한 초과")) {
            return ExcelErrorRow.REASON_REQUIRED;
        }
        if (containsAny(message, "이미 있", "같은", "비슷한", "만 다른")) {
            return ExcelErrorRow.REASON_DUPLICATE;
        }
        if (containsAny(message, "없는 ", "없거나", "찾을 수 없", "이 없습니다", "가 없습니다", "이 아닙니다", "등록되지 않은")) {
            return ExcelErrorRow.REASON_REFERENCE;
        }
        return ExcelErrorRow.REASON_STANDARD;
    }

    private static boolean containsAny(String message, String... keys) {
        for (String key : keys) {
            if (message.contains(key)) {
                return true;
            }
        }
        return false;
    }

    private static String limit(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }
}

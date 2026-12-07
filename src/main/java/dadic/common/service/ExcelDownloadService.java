package dadic.common.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.function.Function;
import java.util.function.Supplier;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import dadic.common.mapper.ExcelHistoryMapper;
import dadic.common.row.ExcelDownloadRow;
import dadic.common.security.ViewContext;
import dadic.common.web.Xlsx;

@Service
public class ExcelDownloadService {

    private static final int PURPOSE_MAX = 500;
    private static final int PURPOSE_CUT = 490;

    private final ExcelHistoryMapper mapper;
    private final Clock clock;

    public ExcelDownloadService(ExcelHistoryMapper mapper, Clock clock) {
        this.mapper = mapper;
        this.clock = clock;
    }

    public record Built(ResponseEntity<byte[]> response, int count) {
    }

    public ResponseEntity<byte[]> download(ViewContext context, String coId, String target, String purpose,
            Supplier<Xlsx.Table> source, Function<Xlsx.Table, ResponseEntity<byte[]>> writer) {
        return record(context, coId, target, purpose, () -> {
            Xlsx.Table table = source.get();
            return new Built(writer.apply(table), table.rows().size());
        });
    }

    /** 파일을 만든 뒤 이력을 남기고 돌려준다. 이력을 남기지 못하면 파일도 내보내지 않는다 */
    public ResponseEntity<byte[]> record(ViewContext context, String coId, String target, String purpose,
            Supplier<Built> file) {
        String reason = purpose == null ? "" : purpose.strip();
        if (reason.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "다운로드 목적을 입력하세요.");
        }
        if (reason.length() > PURPOSE_MAX) {
            reason = reason.substring(0,
                    Character.isHighSurrogate(reason.charAt(PURPOSE_CUT - 1)) ? PURPOSE_CUT - 1 : PURPOSE_CUT);
        }
        Built built = file.get();
        ResponseEntity<byte[]> response = built.response();
        ExcelDownloadRow row = new ExcelDownloadRow();
        row.coId = coId;
        row.trgtSpCd = target;
        row.fileNm = response.getHeaders().getContentDisposition().getFilename();
        row.totCnt = built.count();
        row.prpsCnts = reason;
        row.regDttm = LocalDateTime.now(clock);
        row.regUserNo = context.userNo;
        mapper.insertDownload(row);
        return response;
    }
}

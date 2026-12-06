package dadic.advice.service;

import static dadic.dictionary.service.StandardRules.likeKey;
import static dadic.dictionary.service.StandardRules.pageSize;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import dadic.advice.mapper.ExcelErrorMapper;
import dadic.advice.row.ExcelErrorSearchRow;
import dadic.common.security.Access;
import dadic.common.security.ViewContext;
import dadic.common.service.ExcelHistoryService;
import dadic.common.web.ExcelFormRules;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Service
public class ExcelErrorService {

    public record ErrorItem(String uploadedAt, String fileName, int rowNo, String work, String result, String message,
            Map<String, String> values) {
    }

    public record ErrorPage(List<String> columns, List<ErrorItem> items, int total, int page, int size) {
    }

    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final Set<String> RESULTS = Set.of("TEMP_SAVED", "EXCLUDED", "SKIPPED");
    private static final TypeReference<Map<String, String>> VALUES = new TypeReference<>() {
    };

    private final ExcelErrorMapper mapper;
    private final JsonMapper jsonMapper;

    public ExcelErrorService(ExcelErrorMapper mapper, JsonMapper jsonMapper) {
        this.mapper = mapper;
        this.jsonMapper = jsonMapper;
    }

    /** 올린 본인의 오류만 보며, APPROVER 이상은 작업 회사의 전체를 본다 */
    @Transactional(readOnly = true)
    public ErrorPage search(ViewContext context, String coId, String target, LocalDate from, LocalDate to,
            String fileName, String result, int page, int size) {
        if (context == null || context.companies.stream().noneMatch(c -> c.coId.equals(coId))
                || !coId.equals(context.workCoId)) {
            throw Access.forbidden();
        }
        String targetCd;
        String sheet;
        switch (target) {
            case "words" -> {
                targetCd = ExcelHistoryService.TARGET_WORD;
                sheet = "WORDS";
            }
            case "domains" -> {
                targetCd = ExcelHistoryService.TARGET_DOMAIN;
                sheet = "DOMAINS";
            }
            case "terms" -> {
                targetCd = ExcelHistoryService.TARGET_TERM;
                sheet = "TERMS";
            }
            case "tables" -> {
                targetCd = ExcelHistoryService.TARGET_TABLE;
                sheet = "SCHEMA";
            }
            case "codes" -> {
                targetCd = ExcelHistoryService.TARGET_CODE;
                sheet = "CODES";
            }
            default -> throw new ResponseStatusException(HttpStatus.NOT_FOUND, "없는 대상입니다.");
        }
        String resultCd = result == null || result.isBlank() ? null : result;
        if (resultCd != null && !RESULTS.contains(resultCd)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "등록결과가 올바르지 않습니다.");
        }
        Long userNo = Access.isApprover(context) ? null : context.userNo;
        LocalDateTime fromAt = from == null ? null : from.atStartOfDay();
        LocalDateTime toAt = to == null ? null : to.plusDays(1).atStartOfDay();
        String nameKey = likeKey(fileName);
        int pageSize = pageSize(size);
        int pageNo = Math.max(1, page);
        List<ErrorItem> items = mapper.findErrors(coId, targetCd, userNo, fromAt, toAt, nameKey, resultCd, pageSize,
                (long) (pageNo - 1) * pageSize).stream().map(this::item).toList();
        return new ErrorPage(ExcelFormRules.columns(sheet), items,
                mapper.countErrors(coId, targetCd, userNo, fromAt, toAt, nameKey, resultCd), pageNo, pageSize);
    }

    private ErrorItem item(ExcelErrorSearchRow row) {
        return new ErrorItem(row.regDttm.format(MINUTE), row.fileNm, row.rowNo, row.workSpNm, row.rsltCd, row.rvwCnts,
                jsonMapper.readValue(row.rowJson, VALUES));
    }
}

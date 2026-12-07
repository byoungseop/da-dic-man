package dadic.advice.service;

import static dadic.dictionary.service.StandardRules.likeKey;
import static dadic.dictionary.service.StandardRules.pageSize;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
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
import dadic.common.web.Xlsx;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Service
public class ExcelErrorService {

    public record ErrorItem(String uploadedAt, String fileName, int rowNo, String work, String result, String reason,
            String message,
            Map<String, String> values) {
    }

    public record ErrorPage(List<String> columns, List<ErrorItem> items, int total, int page, int size) {
    }

    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final Set<String> RESULTS = Set.of("TEMP_SAVED", "EXCLUDED", "SKIPPED");
    private static final Map<String, String> RESULT_NAMES = Map.of("TEMP_SAVED", "임시저장", "EXCLUDED", "제외",
            "SKIPPED", "건너뜀");
    private static final Map<String, String> REASON_NAMES = Map.of("WORK", "작업구분 오류", "REQUIRED", "필수값·형식",
            "DUPLICATE", "중복·이미 있음", "REFERENCE", "참조 없음", "STANDARD", "표준 위반", "TABLE_OTHER",
            "다른 행 오류로 제외", "NO_CHANGE", "변경 없음");
    private static final int EXPORT_MAX = 10000;
    private static final String WORK_COLUMN = "작업구분";
    private static final TypeReference<Map<String, String>> VALUES = new TypeReference<>() {
    };

    private final ExcelErrorMapper mapper;
    private final JsonMapper jsonMapper;

    public ExcelErrorService(ExcelErrorMapper mapper, JsonMapper jsonMapper) {
        this.mapper = mapper;
        this.jsonMapper = jsonMapper;
    }

    private record Target(String code, String sheet) {
    }

    private Target target(String target) {
        return switch (target) {
            case "words" -> new Target(ExcelHistoryService.TARGET_WORD, "WORDS");
            case "domains" -> new Target(ExcelHistoryService.TARGET_DOMAIN, "DOMAINS");
            case "terms" -> new Target(ExcelHistoryService.TARGET_TERM, "TERMS");
            case "tables" -> new Target(ExcelHistoryService.TARGET_TABLE, "SCHEMA");
            case "codes" -> new Target(ExcelHistoryService.TARGET_CODE, "CODES");
            case "bis-terms" -> new Target(ExcelHistoryService.TARGET_BIS_TERM, "BIS-TERMS");
            default -> throw new ResponseStatusException(HttpStatus.NOT_FOUND, "없는 대상입니다.");
        };
    }

    public String targetCode(String target) {
        return target(target).code();
    }

    private static void requireCompany(ViewContext context, String coId) {
        if (context == null || context.companies.stream().noneMatch(c -> c.coId.equals(coId))
                || !coId.equals(context.workCoId)) {
            throw Access.forbidden();
        }
    }

    private static String resultCode(String result) {
        String resultCd = result == null || result.isBlank() ? null : result;
        if (resultCd != null && !RESULTS.contains(resultCd)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "등록결과가 올바르지 않습니다.");
        }
        return resultCd;
    }

    private static String reasonCode(String reason) {
        String reasonCd = reason == null || reason.isBlank() ? null : reason;
        if (reasonCd != null && !REASON_NAMES.containsKey(reasonCd)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "사유구분이 올바르지 않습니다.");
        }
        return reasonCd;
    }

    /** 올린 본인의 오류만 보며, APPROVER 이상은 작업 회사의 전체를 본다 */
    @Transactional(readOnly = true)
    public ErrorPage search(ViewContext context, String coId, String target, LocalDate from, LocalDate to,
            String fileName, String result, String reason, int page, int size) {
        requireCompany(context, coId);
        Target resolved = target(target);
        String resultCd = resultCode(result);
        String reasonCd = reasonCode(reason);
        Long userNo = Access.isApprover(context) ? null : context.userNo;
        LocalDateTime fromAt = from == null ? null : from.atStartOfDay();
        LocalDateTime toAt = to == null ? null : to.plusDays(1).atStartOfDay();
        String nameKey = likeKey(fileName);
        int pageSize = pageSize(size);
        int pageNo = Math.max(1, page);
        List<ErrorItem> items = mapper.findErrors(coId, resolved.code(), userNo, fromAt, toAt, nameKey, resultCd, reasonCd,
                null, pageSize, (long) (pageNo - 1) * pageSize).stream().map(this::item).toList();
        return new ErrorPage(ExcelFormRules.columns(resolved.sheet()), items,
                mapper.countErrors(coId, resolved.code(), userNo, fromAt, toAt, nameKey, resultCd, reasonCd, null), pageNo,
                pageSize);
    }

    /** 조회되는 모든 행(건너뜀 포함)을 업로드 양식 열에 검증결과 열을 붙여 돌려준다. 같은 조건과 권한으로 조회한다 */
    @Transactional(readOnly = true)
    public Xlsx.Table export(ViewContext context, String coId, String target, LocalDate from, LocalDate to,
            String fileName, String result, String reason, Long uploadNo) {
        requireCompany(context, coId);
        Target resolved = target(target);
        String resultCd = resultCode(result);
        String reasonCd = reasonCode(reason);
        Long userNo = Access.isApprover(context) ? null : context.userNo;
        LocalDateTime fromAt = from == null ? null : from.atStartOfDay();
        LocalDateTime toAt = to == null ? null : to.plusDays(1).atStartOfDay();
        List<ExcelErrorSearchRow> found = mapper.findErrors(coId, resolved.code(), userNo, fromAt, toAt,
                likeKey(fileName), resultCd, reasonCd, uploadNo, EXPORT_MAX + 1, 0);
        if (found.size() > EXPORT_MAX) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "건수가 " + EXPORT_MAX + "건을 넘습니다. 조회 조건을 좁혀 주세요.");
        }
        List<String> columns = ExcelFormRules.columns(resolved.sheet());
        List<String> headers = new ArrayList<>();
        headers.add(WORK_COLUMN);
        headers.addAll(columns);
        headers.add(ExcelFormRules.RESULT_COLUMN);
        List<List<String>> rows = new ArrayList<>();
        for (ExcelErrorSearchRow row : found) {
            Map<String, String> values = jsonMapper.readValue(row.rowJson, VALUES);
            List<String> line = new ArrayList<>();
            line.add(values.getOrDefault(WORK_COLUMN, row.workSpNm == null ? "" : row.workSpNm));
            for (String column : columns) {
                line.add(values.get(column));
            }
            line.add(RESULT_NAMES.getOrDefault(row.rsltCd, row.rsltCd)
                    + (row.rsnSpCd == null ? "" : "(" + REASON_NAMES.getOrDefault(row.rsnSpCd, row.rsnSpCd) + ")") + " - " + row.rvwCnts
                    + ("SKIPPED".equals(row.rsltCd) ? " (작업구분이 맞는지 확인하고 필요 없으면 이 행을 지우세요)" : ""));
            rows.add(line);
        }
        return new Xlsx.Table(resolved.sheet(), headers, rows);
    }

    private ErrorItem item(ExcelErrorSearchRow row) {
        return new ErrorItem(row.regDttm.format(MINUTE), row.fileNm, row.rowNo, row.workSpNm, row.rsltCd, row.rsnSpCd, row.rvwCnts,
                jsonMapper.readValue(row.rowJson, VALUES));
    }
}

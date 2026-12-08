package dadic.dictionary.service;

import static dadic.dictionary.service.StandardRules.requireRequester;

import java.io.InputStream;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dadic.common.security.ViewContext;
import dadic.common.service.ExcelHistoryService;
import dadic.common.service.ExcelHistoryService.Counts;
import dadic.common.service.ExcelRuleService;
import dadic.common.service.ExcelRuleService.Checked;
import dadic.common.service.ExcelRuleService.FileResult;
import dadic.common.service.ExcelUploadResult;
import dadic.common.service.ExcelUploadResult.Result;
import dadic.dictionary.service.CodeValueService.ValueForm;

/** 유효값은 신청·승인 없이 바로 저장한다(R-S-10). 작업 회사 소속이면 누구나 올릴 수 있다 */
@Service
public class CodeValueUploadService {

    private final ExcelRuleService ruleService;
    private final ExcelHistoryService historyService;
    private final CodeValueService codeValueService;

    public CodeValueUploadService(ExcelRuleService ruleService, ExcelHistoryService historyService,
            CodeValueService codeValueService) {
        this.ruleService = ruleService;
        this.historyService = historyService;
        this.codeValueService = codeValueService;
    }

    /** 파일을 점검해 행별 결과를 보여 준다. 저장하지 않는다(파일을 거부한 경우만 이력을 남긴다) */
    @Transactional
    public Result check(ViewContext context, String coId, String fileName, long size, InputStream in) {
        requireRequester(context, coId);
        FileResult file = ruleService.readFile("CODES", fileName, size, in);
        if (file.rejectReason() != null) {
            return rejected(context, coId, fileName, file.rejectReason());
        }
        return ExcelUploadResult.summarize(fileName, ruleService.checkCodes(coId, file.content().lines()), false);
    }

    /** 저장할 때 모든 행을 다시 점검하고, 정상 행만 한 트랜잭션으로 저장한다 */
    @Transactional
    public Result save(ViewContext context, String coId, String fileName, long size, InputStream in) {
        requireRequester(context, coId);
        FileResult file = ruleService.readFile("CODES", fileName, size, in);
        if (file.rejectReason() != null) {
            return rejected(context, coId, fileName, file.rejectReason());
        }
        List<Checked<ValueForm>> checked = ruleService.checkCodes(coId, file.content().lines());
        for (Checked<ValueForm> item : checked) {
            ExcelUploadResult.saveRow(item.rowNo(), () -> {
                if (ExcelRuleService.NEW.equals(item.status())) {
                    codeValueService.add(context, coId, item.targetNo(), item.form());
                } else if (ExcelRuleService.CHANGE.equals(item.status())) {
                    codeValueService.update(context, coId, item.targetNo(), item.form().cdVal(), item.form());
                }
            });
        }
        Result result = ExcelUploadResult.summarize(fileName, checked, true);
        Long uploadNo = historyService.record(coId, ExcelHistoryService.TARGET_CODE, fileName, false,
                new Counts(result.total(), result.registered(), result.changed(), result.skipped(), 0, result.errors()),
                null, ExcelUploadResult.entries(checked), context.userNo);
        return result.withUploadNo(uploadNo);
    }

    private Result rejected(ViewContext context, String coId, String fileName, String reason) {
        historyService.record(coId, ExcelHistoryService.TARGET_CODE, fileName, false, new Counts(0, 0, 0, 0, 0, 0),
                reason, List.of(), context.userNo);
        return ExcelUploadResult.rejected(fileName, reason);
    }
}

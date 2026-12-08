package dadic.dictionary.service;

import static dadic.dictionary.service.StandardRules.required;
import static dadic.dictionary.service.StandardRules.requireRequester;

import java.io.InputStream;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dadic.common.security.Access;
import dadic.common.security.ViewContext;
import dadic.common.service.ExcelHistoryService;
import dadic.common.service.ExcelHistoryService.Counts;
import dadic.common.service.ExcelRuleService;
import dadic.common.service.ExcelRuleService.FileResult;
import dadic.common.service.ExcelRuleService.Checked;
import dadic.common.service.ExcelUploadResult;
import dadic.common.service.ExcelUploadResult.Result;
import dadic.dictionary.mapper.WordMapper;
import dadic.dictionary.service.WordService.WordForm;
import dadic.user.mapper.CompanyMapper;

@Service
public class WordUploadService {

    private final ExcelRuleService ruleService;
    private final ExcelHistoryService historyService;
    private final WordService wordService;
    private final WordMapper wordMapper;
    private final CompanyMapper companyMapper;

    public WordUploadService(ExcelRuleService ruleService, ExcelHistoryService historyService,
            WordService wordService, WordMapper wordMapper, CompanyMapper companyMapper) {
        this.ruleService = ruleService;
        this.historyService = historyService;
        this.wordService = wordService;
        this.wordMapper = wordMapper;
        this.companyMapper = companyMapper;
    }

    /** 파일을 점검해 행별 결과를 보여 준다. 저장하지 않는다(파일을 거부한 경우만 이력을 남긴다) */
    @Transactional
    public Result check(ViewContext context, String coId, String fileName, long size, InputStream in) {
        requireRequester(context, coId);
        FileResult file = ruleService.readFile("WORDS", fileName, size, in);
        if (file.rejectReason() != null) {
            return rejected(context, coId, fileName, file.rejectReason());
        }
        return ExcelUploadResult.summarize(fileName, ruleService.checkWords(coId, file.content().lines()), false);
    }

    /** 저장할 때 모든 행을 다시 점검하고, 정상 행만 한 트랜잭션으로 저장한다 */
    @Transactional
    public Result save(ViewContext context, String coId, String fileName, long size, InputStream in, String reason) {
        requireRequester(context, coId);
        boolean approver = Access.isApprover(context);
        String requestReason = approver ? null
                : required(reason == null ? "" : reason.strip(), 500, "신청사유를 1자 이상 500자 이하로 입력하세요.");
        FileResult file = ruleService.readFile("WORDS", fileName, size, in);
        if (file.rejectReason() != null) {
            return rejected(context, coId, fileName, file.rejectReason());
        }
        companyMapper.lockById(coId);
        List<Checked<WordForm>> checked = ruleService.checkWords(coId, file.content().lines());
        for (Checked<WordForm> item : checked) {
            ExcelUploadResult.saveRow(item.rowNo(), () -> {
                if (ExcelRuleService.NEW.equals(item.status())) {
                    WordForm form = withReason(item.form(), null, requestReason);
                    if (approver) {
                        wordService.create(context, coId, form);
                    } else {
                        wordService.requestCreate(context, coId, form);
                    }
                } else if (ExcelRuleService.CHANGE.equals(item.status())) {
                    WordForm form = withReason(item.form(), wordMapper.findById(item.targetNo()).version(), requestReason);
                    if (approver) {
                        wordService.update(context, coId, item.targetNo(), form);
                    } else {
                        wordService.requestUpdate(context, coId, item.targetNo(), form);
                    }
                }
            });
        }
        Result result = ExcelUploadResult.summarize(fileName, checked, true);
        Long uploadNo = historyService.record(coId, ExcelHistoryService.TARGET_WORD, fileName, false,
                new Counts(result.total(), result.registered(), result.changed(), result.skipped(), 0, result.errors()),
                null, ExcelUploadResult.entries(checked), context.userNo);
        return result.withUploadNo(uploadNo);
    }

    private Result rejected(ViewContext context, String coId, String fileName, String reason) {
        historyService.record(coId, ExcelHistoryService.TARGET_WORD, fileName, false, new Counts(0, 0, 0, 0, 0, 0),
                reason, List.of(), context.userNo);
        return ExcelUploadResult.rejected(fileName, reason);
    }

    private static WordForm withReason(WordForm form, String version, String reason) {
        return new WordForm(form.wordNm(), form.engAbbrNm(), form.engFullNm(), form.classWordYn(),
                form.domainClasfCd(), form.definition(), form.forbiddenWords(), null, version, reason);
    }
}

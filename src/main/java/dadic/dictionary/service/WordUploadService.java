package dadic.dictionary.service;

import static dadic.dictionary.service.StandardRules.required;
import static dadic.dictionary.service.StandardRules.requireRequester;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dadic.common.row.ExcelErrorRow;
import dadic.common.security.Access;
import dadic.common.security.ViewContext;
import dadic.common.service.ExcelHistoryService;
import dadic.common.service.ExcelHistoryService.Counts;
import dadic.common.service.ExcelHistoryService.Entry;
import dadic.common.service.ExcelRuleService;
import dadic.common.service.ExcelRuleService.FileResult;
import dadic.common.service.ExcelRuleService.WordChecked;
import dadic.dictionary.mapper.WordMapper;
import dadic.dictionary.service.WordService.WordForm;
import dadic.user.mapper.CompanyMapper;

@Service
public class WordUploadService {

    public record Row(int rowNo, String work, String name, String status, String message) {
    }

    public record Result(String rejected, String fileName, int total, int registered, int changed, int skipped,
            int errors, int noWork, boolean saved, List<Row> rows) {
    }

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
        return summarize(fileName, ruleService.checkWords(coId, file.content().lines()), false);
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
        List<WordChecked> checked = ruleService.checkWords(coId, file.content().lines());
        for (WordChecked item : checked) {
            if (ExcelRuleService.NEW.equals(item.status())) {
                WordForm form = withReason(item.form(), null, requestReason);
                if (approver) {
                    wordService.create(context, coId, form);
                } else {
                    wordService.requestCreate(context, coId, form);
                }
            } else if (ExcelRuleService.CHANGE.equals(item.status())) {
                WordForm form = withReason(item.form(), wordMapper.findById(item.wordNo()).version(), requestReason);
                if (approver) {
                    wordService.update(context, coId, item.wordNo(), form);
                } else {
                    wordService.requestUpdate(context, coId, item.wordNo(), form);
                }
            }
        }
        Result result = summarize(fileName, checked, true);
        historyService.record(coId, ExcelHistoryService.TARGET_WORD, fileName, false,
                new Counts(result.total(), result.registered(), result.changed(), result.skipped(), 0, result.errors()),
                null, entries(checked), context.userNo);
        return result;
    }

    private Result rejected(ViewContext context, String coId, String fileName, String reason) {
        historyService.record(coId, ExcelHistoryService.TARGET_WORD, fileName, false, new Counts(0, 0, 0, 0, 0, 0),
                reason, List.of(), context.userNo);
        return new Result(reason, fileName, 0, 0, 0, 0, 0, 0, false, List.of());
    }

    private static WordForm withReason(WordForm form, String version, String reason) {
        return new WordForm(form.wordNm(), form.engAbbrNm(), form.engFullNm(), form.classWordYn(),
                form.domainClasfCd(), form.definition(), form.forbiddenWords(), null, version, reason);
    }

    private static List<Entry> entries(List<WordChecked> checked) {
        List<Entry> entries = new ArrayList<>();
        for (WordChecked item : checked) {
            if (ExcelRuleService.SKIP.equals(item.status())) {
                entries.add(new Entry(item.rowNo(), item.work(), ExcelErrorRow.RESULT_SKIPPED, item.message(),
                        item.values()));
            } else if (ExcelRuleService.ERROR.equals(item.status())) {
                entries.add(new Entry(item.rowNo(), item.work(), ExcelErrorRow.RESULT_EXCLUDED, item.message(),
                        item.values()));
            }
        }
        return entries;
    }

    private static Result summarize(String fileName, List<WordChecked> checked, boolean saved) {
        int registered = 0;
        int changed = 0;
        int skipped = 0;
        int errors = 0;
        int noWork = 0;
        List<Row> rows = new ArrayList<>();
        for (WordChecked item : checked) {
            switch (item.status()) {
                case ExcelRuleService.NEW -> registered++;
                case ExcelRuleService.CHANGE -> changed++;
                case ExcelRuleService.SKIP -> skipped++;
                case ExcelRuleService.ERROR -> errors++;
                default -> noWork++;
            }
            rows.add(new Row(item.rowNo(), item.work(), item.name(), item.status(), item.message()));
        }
        return new Result(null, fileName, checked.size(), registered, changed, skipped, errors, noWork, saved, rows);
    }
}

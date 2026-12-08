package dadic.schema.service;

import static dadic.schema.service.SchemaRules.badRequest;
import static dadic.schema.service.SchemaRules.requireWriter;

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
import dadic.common.service.ExcelSchemaRuleService;
import dadic.common.service.ExcelUploadResult;
import dadic.common.service.ExcelUploadResult.Result;
import dadic.schema.service.TableService.TableForm;
import dadic.user.mapper.SystemMapper;
import dadic.user.row.SystemRow;

@Service
public class TableUploadService {

    private final ExcelRuleService ruleService;
    private final ExcelSchemaRuleService schemaRuleService;
    private final ExcelHistoryService historyService;
    private final TableService tableService;
    private final SystemMapper systemMapper;

    public TableUploadService(ExcelRuleService ruleService, ExcelSchemaRuleService schemaRuleService,
            ExcelHistoryService historyService, TableService tableService, SystemMapper systemMapper) {
        this.ruleService = ruleService;
        this.schemaRuleService = schemaRuleService;
        this.historyService = historyService;
        this.tableService = tableService;
        this.systemMapper = systemMapper;
    }

    /** 파일을 점검해 행별 결과를 보여 준다. 저장하지 않는다(파일을 거부한 경우만 이력을 남긴다) */
    @Transactional
    public Result check(ViewContext context, String coId, Long sysNo, boolean errorTempSave, String fileName,
            long size, InputStream in) {
        requireWriter(context, coId);
        if (systemMapper.findByCompany(coId).stream().noneMatch(system -> system.sysNo.equals(sysNo))) {
            throw badRequest("대상 시스템을 선택하세요.");
        }
        FileResult file = ruleService.readFile("SCHEMA", fileName, size, in);
        if (file.rejectReason() != null) {
            return rejected(context, coId, errorTempSave, fileName, file.rejectReason());
        }
        return ExcelUploadResult.summarize(fileName,
                schemaRuleService.checkSchema(coId, sysNo, errorTempSave, file.content().lines()), false);
    }

    /** 저장할 때 모든 행을 다시 점검하고, 정상 테이블은 등록, 오류 테이블은 선택에 따라 임시저장한다 */
    @Transactional
    public Result save(ViewContext context, String coId, Long sysNo, boolean errorTempSave, String fileName, long size,
            InputStream in) {
        requireWriter(context, coId);
        lockSystem(coId, sysNo);
        FileResult file = ruleService.readFile("SCHEMA", fileName, size, in);
        if (file.rejectReason() != null) {
            return rejected(context, coId, errorTempSave, fileName, file.rejectReason());
        }
        List<Checked<TableForm>> checked = schemaRuleService.checkSchema(coId, sysNo, errorTempSave,
                file.content().lines());
        for (Checked<TableForm> item : checked) {
            if (item.form() == null) {
                continue;
            }
            ExcelUploadResult.saveRow(item.rowNo(), () -> {
                if (ExcelRuleService.TEMP.equals(item.status())) {
                    tableService.saveDraft(context, coId, item.form());
                } else {
                    tableService.register(context, coId, item.form());
                }
            });
        }
        Result result = ExcelUploadResult.summarize(fileName, checked, true);
        Long uploadNo = historyService.record(coId, ExcelHistoryService.TARGET_TABLE, fileName, errorTempSave,
                new Counts(result.total(), result.registered(), result.changed(), result.skipped(), result.tempSaved(),
                        result.errors()),
                null, ExcelUploadResult.entries(checked), context.userNo);
        return result.withUploadNo(uploadNo);
    }

    private void lockSystem(String coId, Long sysNo) {
        SystemRow system = sysNo == null ? null : systemMapper.lockById(sysNo);
        if (system == null || !system.coId.equals(coId)) {
            throw badRequest("대상 시스템을 선택하세요.");
        }
    }

    private Result rejected(ViewContext context, String coId, boolean errorTempSave, String fileName, String reason) {
        historyService.record(coId, ExcelHistoryService.TARGET_TABLE, fileName, errorTempSave,
                new Counts(0, 0, 0, 0, 0, 0), reason, List.of(), context.userNo);
        return ExcelUploadResult.rejected(fileName, reason);
    }
}

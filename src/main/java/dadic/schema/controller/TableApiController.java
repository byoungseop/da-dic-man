package dadic.schema.controller;

import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import dadic.common.security.ViewContext;
import dadic.common.service.ExcelDownloadService;
import dadic.common.service.ExcelHistoryService;
import dadic.common.web.Xlsx;
import dadic.schema.service.TableQueryService;
import dadic.schema.service.TableQueryService.CheckForm;
import dadic.schema.service.TableQueryService.CheckResult;
import dadic.schema.service.TableQueryService.DraftPage;
import dadic.schema.service.TableQueryService.DraftWorkers;
import dadic.schema.service.TableQueryService.EditingItem;
import dadic.schema.service.TableQueryService.HistoryItem;
import dadic.schema.service.TableQueryService.TablePage;
import dadic.schema.service.TableQueryService.TableView;
import dadic.schema.service.TableService;
import dadic.schema.service.TableService.Saved;
import dadic.schema.service.TableService.TableForm;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@ConditionalOnWebApplication
@RequestMapping("/api/companies/{coId}")
public class TableApiController {

    public record WorkerForm(Long userNo, String reason) {
    }

    private final TableService tableService;
    private final TableQueryService queryService;
    private final ExcelDownloadService downloadService;

    public TableApiController(TableService tableService, TableQueryService queryService,
            ExcelDownloadService downloadService) {
        this.downloadService = downloadService;
        this.tableService = tableService;
        this.queryService = queryService;
    }

    @GetMapping("/tables")
    public TablePage list(@PathVariable String coId, @RequestParam(required = false) Long sysNo,
            @RequestParam(required = false) String name, @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "false") boolean nonStandard, @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size, HttpServletRequest request) {
        return queryService.list(ViewContext.from(request), coId, sysNo, name, status, nonStandard, page, size);
    }

    @PostMapping("/tables.xlsx")
    public ResponseEntity<byte[]> download(@PathVariable String coId, @RequestParam(required = false) Long sysNo,
            @RequestParam(required = false) String name, @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "false") boolean nonStandard, @RequestParam(required = false) String purpose,
            HttpServletRequest request) {
        ViewContext context = ViewContext.from(request);
        return downloadService.download(context, coId, ExcelHistoryService.TARGET_TABLE, purpose,
                () -> queryService.export(context, coId, sysNo, name, status, nonStandard), Xlsx::download);
    }

    @GetMapping(path = "/tables", params = "editing=true")
    public List<EditingItem> editing(@PathVariable String coId, HttpServletRequest request) {
        return queryService.editing(ViewContext.from(request), coId);
    }

    @GetMapping("/tables/{tblNo}")
    public TableView detail(@PathVariable String coId, @PathVariable Long tblNo, HttpServletRequest request) {
        return queryService.detail(ViewContext.from(request), coId, tblNo);
    }

    @GetMapping("/tables/{tblNo}/history")
    public List<HistoryItem> history(@PathVariable String coId, @PathVariable Long tblNo, HttpServletRequest request) {
        return queryService.history(ViewContext.from(request), coId, tblNo);
    }

    @PostMapping("/column-validations")
    public List<CheckResult> check(@PathVariable String coId, @RequestBody CheckForm form, HttpServletRequest request) {
        return queryService.check(ViewContext.from(request), coId, form);
    }

    @PostMapping("/tables")
    @ResponseStatus(HttpStatus.CREATED)
    public Saved create(@PathVariable String coId, @RequestBody TableForm form, HttpServletRequest request) {
        if (form.tableNo() != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "요청 형식이 올바르지 않습니다.");
        }
        return tableService.register(ViewContext.from(request), coId, form);
    }

    @PutMapping("/tables/{tblNo}")
    public Saved update(@PathVariable String coId, @PathVariable Long tblNo, @RequestBody TableForm form,
            HttpServletRequest request) {
        return tableService.register(ViewContext.from(request), coId, new TableForm(tblNo, form.sysNo(), form.tableNm(),
                form.tableEngNm(), form.definition(), form.version(), form.draftNo(), form.columns()));
    }

    @DeleteMapping("/tables/{tblNo}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String coId, @PathVariable Long tblNo, @RequestParam Long version,
            HttpServletRequest request) {
        tableService.delete(ViewContext.from(request), coId, tblNo, version);
    }

    @GetMapping("/drafts")
    public DraftPage drafts(@PathVariable String coId, @RequestParam(required = false) String worker,
            @RequestParam(defaultValue = "false") boolean old, @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size, HttpServletRequest request) {
        return queryService.drafts(ViewContext.from(request), coId, worker, old, page, size);
    }

    @GetMapping("/drafts/{draftNo}/worker-candidates")
    public DraftWorkers workerCandidates(@PathVariable String coId, @PathVariable Long draftNo, HttpServletRequest request) {
        return queryService.workerCandidates(ViewContext.from(request), coId, draftNo);
    }

    @PutMapping("/drafts/{draftNo}/worker")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changeWorker(@PathVariable String coId, @PathVariable Long draftNo, @RequestBody WorkerForm form,
            HttpServletRequest request) {
        tableService.changeWorker(ViewContext.from(request), coId, draftNo, form.userNo(), form.reason());
    }

    @GetMapping("/drafts/{draftNo}")
    public TableView draft(@PathVariable String coId, @PathVariable Long draftNo, HttpServletRequest request) {
        return queryService.draft(ViewContext.from(request), coId, draftNo);
    }

    @PostMapping("/drafts")
    @ResponseStatus(HttpStatus.CREATED)
    public Saved createDraft(@PathVariable String coId, @RequestBody TableForm form, HttpServletRequest request) {
        return tableService.saveDraft(ViewContext.from(request), coId, new TableForm(form.tableNo(), form.sysNo(),
                form.tableNm(), form.tableEngNm(), form.definition(), form.version(), null, form.columns()));
    }

    @PutMapping("/drafts/{draftNo}")
    public Saved updateDraft(@PathVariable String coId, @PathVariable Long draftNo, @RequestBody TableForm form,
            HttpServletRequest request) {
        return tableService.saveDraft(ViewContext.from(request), coId, new TableForm(form.tableNo(), form.sysNo(),
                form.tableNm(), form.tableEngNm(), form.definition(), form.version(), draftNo, form.columns()));
    }

    @DeleteMapping("/drafts/{draftNo}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelDraft(@PathVariable String coId, @PathVariable Long draftNo, HttpServletRequest request) {
        tableService.cancelDraft(ViewContext.from(request), coId, draftNo);
    }
}

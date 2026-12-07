package dadic.schema.controller;

import java.nio.charset.StandardCharsets;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import dadic.common.security.ViewContext;
import dadic.common.service.ExcelDownloadService;
import dadic.common.service.ExcelHistoryService;
import dadic.schema.service.DdlService;
import dadic.schema.service.DdlService.Condition;
import dadic.schema.service.DdlService.DdlFile;
import dadic.schema.service.DdlService.Parts;
import dadic.schema.service.DdlService.Summary;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@ConditionalOnWebApplication
@RequestMapping("/api/companies/{coId}")
public class DdlApiController {

    private final DdlService ddlService;
    private final ExcelDownloadService downloadService;

    public DdlApiController(DdlService ddlService, ExcelDownloadService downloadService) {
        this.ddlService = ddlService;
        this.downloadService = downloadService;
    }

    @GetMapping("/ddl-summary")
    public Summary summary(@PathVariable String coId, Condition condition, HttpServletRequest request) {
        return ddlService.summary(ViewContext.from(request), coId, condition);
    }

    @PostMapping("/ddl.sql")
    public ResponseEntity<byte[]> download(@PathVariable String coId, Condition condition,
            @RequestParam(defaultValue = "false") boolean tables,
            @RequestParam(defaultValue = "false") boolean indexes,
            @RequestParam(defaultValue = "false") boolean foreignKeys,
            @RequestParam(required = false) String purpose, HttpServletRequest request) {
        ViewContext context = ViewContext.from(request);
        return downloadService.record(context, coId, ExcelHistoryService.TARGET_DDL, purpose, () -> {
            DdlFile file = ddlService.generate(context, coId, condition, new Parts(tables, indexes, foreignKeys));
            return new ExcelDownloadService.Built(ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            ContentDisposition.attachment().filename(file.fileName()).build().toString())
                    .header(HttpHeaders.CONTENT_TYPE, "application/sql;charset=" + StandardCharsets.UTF_8.name())
                    .body(file.content()), file.count());
        });
    }
}

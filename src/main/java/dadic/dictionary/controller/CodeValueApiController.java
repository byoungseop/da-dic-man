package dadic.dictionary.controller;

import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import dadic.common.security.ViewContext;
import dadic.common.service.ExcelDownloadService;
import dadic.common.service.ExcelHistoryService;
import dadic.common.web.Xlsx;
import dadic.dictionary.service.CodeValueService;
import dadic.dictionary.service.CodeValueService.DomainOption;
import dadic.dictionary.service.CodeValueService.DomainPage;
import dadic.dictionary.service.CodeValueService.ValueForm;
import dadic.dictionary.service.CodeValueService.ValueItem;
import dadic.dictionary.service.CodeValueService.ValuePage;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@ConditionalOnWebApplication
@RequestMapping("/api/companies/{coId}")
public class CodeValueApiController {

    private final CodeValueService service;
    private final ExcelDownloadService downloadService;

    public CodeValueApiController(CodeValueService service,
            ExcelDownloadService downloadService) {
        this.downloadService = downloadService;
        this.service = service;
    }

    @GetMapping("/code-domains")
    public DomainPage domains(@PathVariable String coId, @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size,
            HttpServletRequest request) {
        return service.domains(ViewContext.from(request), coId, keyword, page, size);
    }

    @GetMapping("/code-domains/options")
    public List<DomainOption> options(@PathVariable String coId, HttpServletRequest request) {
        return service.domainOptions(ViewContext.from(request), coId);
    }

    @GetMapping("/code-domains/{domainNo}/values")
    public ValuePage values(@PathVariable String coId, @PathVariable Long domainNo,
            @RequestParam(required = false) String keyword, @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size, HttpServletRequest request) {
        return service.values(ViewContext.from(request), coId, domainNo, keyword, page, size);
    }

    @GetMapping("/code-domains/{domainNo}/values/all")
    public List<ValueItem> allValues(@PathVariable String coId, @PathVariable Long domainNo,
            HttpServletRequest request) {
        return service.allValues(ViewContext.from(request), coId, domainNo);
    }

    @PostMapping("/code-domains/{domainNo}/values")
    @ResponseStatus(HttpStatus.CREATED)
    public ValueItem add(@PathVariable String coId, @PathVariable Long domainNo, @RequestBody ValueForm form,
            HttpServletRequest request) {
        return service.add(ViewContext.from(request), coId, domainNo, form);
    }

    @PutMapping("/code-domains/{domainNo}/values/{cdVal:.+}")
    public ValueItem update(@PathVariable String coId, @PathVariable Long domainNo, @PathVariable String cdVal,
            @RequestBody ValueForm form, HttpServletRequest request) {
        return service.update(ViewContext.from(request), coId, domainNo, cdVal, form);
    }

    @PostMapping("/code-values.xlsx")
    public ResponseEntity<byte[]> export(@PathVariable String coId, @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String purpose, HttpServletRequest request) {
        ViewContext context = ViewContext.from(request);
        return downloadService.download(context, coId, ExcelHistoryService.TARGET_CODE, purpose,
                () -> service.export(context, coId, keyword), Xlsx::download);
    }
}

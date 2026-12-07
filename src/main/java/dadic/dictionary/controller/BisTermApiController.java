package dadic.dictionary.controller;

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
import dadic.dictionary.service.BisTermService;
import dadic.dictionary.service.BisTermService.BisTerm;
import dadic.dictionary.service.BisTermService.BisTermForm;
import dadic.dictionary.service.BisTermService.BisTermPage;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@ConditionalOnWebApplication
@RequestMapping("/api/companies/{coId}")
public class BisTermApiController {

    private final BisTermService bisTermService;
    private final ExcelDownloadService downloadService;

    public BisTermApiController(BisTermService bisTermService, ExcelDownloadService downloadService) {
        this.bisTermService = bisTermService;
        this.downloadService = downloadService;
    }

    @GetMapping("/bis-terms")
    public BisTermPage list(@PathVariable String coId, @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size,
            HttpServletRequest request) {
        return bisTermService.list(ViewContext.from(request), coId, keyword, page, size);
    }

    @PostMapping("/bis-terms")
    @ResponseStatus(HttpStatus.CREATED)
    public BisTerm create(@PathVariable String coId, @RequestBody BisTermForm form, HttpServletRequest request) {
        return bisTermService.create(ViewContext.from(request), coId, form);
    }

    @PutMapping("/bis-terms/{bisTermNo}")
    public BisTerm update(@PathVariable String coId, @PathVariable Long bisTermNo, @RequestBody BisTermForm form,
            HttpServletRequest request) {
        return bisTermService.update(ViewContext.from(request), coId, bisTermNo, form);
    }

    @PostMapping("/bis-terms.xlsx")
    public ResponseEntity<byte[]> download(@PathVariable String coId, @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String purpose, HttpServletRequest request) {
        ViewContext context = ViewContext.from(request);
        return downloadService.download(context, coId, ExcelHistoryService.TARGET_BIS_TERM, purpose,
                () -> bisTermService.export(context, coId, keyword), Xlsx::download);
    }
}

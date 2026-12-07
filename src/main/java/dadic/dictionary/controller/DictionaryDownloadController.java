package dadic.dictionary.controller;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import dadic.common.security.ViewContext;
import dadic.common.service.ExcelDownloadService;
import dadic.common.service.ExcelHistoryService;
import dadic.common.web.Xlsx;
import dadic.dictionary.service.DomainService;
import dadic.dictionary.service.TermService;
import dadic.dictionary.service.WordService;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@ConditionalOnWebApplication
@RequestMapping("/api/companies/{coId}")
public class DictionaryDownloadController {

    private final WordService wordService;
    private final DomainService domainService;
    private final TermService termService;
    private final ExcelDownloadService downloadService;

    public DictionaryDownloadController(WordService wordService, DomainService domainService, TermService termService,
            ExcelDownloadService downloadService) {
        this.wordService = wordService;
        this.domainService = domainService;
        this.termService = termService;
        this.downloadService = downloadService;
    }

    @PostMapping("/words.xlsx")
    public ResponseEntity<byte[]> words(@PathVariable String coId, @RequestParam(required = false) String name,
            @RequestParam(required = false) String fullName, @RequestParam(required = false) String purpose,
            HttpServletRequest request) {
        ViewContext context = ViewContext.from(request);
        return downloadService.download(context, coId, ExcelHistoryService.TARGET_WORD, purpose,
                () -> wordService.export(context, coId, name, fullName), Xlsx::download);
    }

    @PostMapping("/domains.xlsx")
    public ResponseEntity<byte[]> domains(@PathVariable String coId, @RequestParam(required = false) String name,
            @RequestParam(required = false) String groupCd, @RequestParam(required = false) String classCd,
            @RequestParam(required = false) String purpose, HttpServletRequest request) {
        ViewContext context = ViewContext.from(request);
        return downloadService.download(context, coId, ExcelHistoryService.TARGET_DOMAIN, purpose,
                () -> domainService.export(context, coId, name, groupCd, classCd), Xlsx::download);
    }

    @PostMapping("/terms.xlsx")
    public ResponseEntity<byte[]> terms(@PathVariable String coId, @RequestParam(required = false) String name,
            @RequestParam(required = false) String domainName, @RequestParam(required = false) String status,
            @RequestParam(required = false) String purpose, HttpServletRequest request) {
        ViewContext context = ViewContext.from(request);
        return downloadService.download(context, coId, ExcelHistoryService.TARGET_TERM, purpose,
                () -> termService.export(context, coId, name, domainName, status), Xlsx::download);
    }
}

package dadic.dictionary.controller;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import dadic.common.security.ViewContext;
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

    public DictionaryDownloadController(WordService wordService, DomainService domainService, TermService termService) {
        this.wordService = wordService;
        this.domainService = domainService;
        this.termService = termService;
    }

    @GetMapping("/words.xlsx")
    public ResponseEntity<byte[]> words(@PathVariable String coId, @RequestParam(required = false) String name,
            @RequestParam(required = false) String fullName, HttpServletRequest request) {
        return Xlsx.download(wordService.export(ViewContext.from(request), coId, name, fullName));
    }

    @GetMapping("/domains.xlsx")
    public ResponseEntity<byte[]> domains(@PathVariable String coId, @RequestParam(required = false) String name,
            @RequestParam(required = false) String groupCd, @RequestParam(required = false) String classCd,
            HttpServletRequest request) {
        return Xlsx.download(domainService.export(ViewContext.from(request), coId, name, groupCd, classCd));
    }

    @GetMapping("/terms.xlsx")
    public ResponseEntity<byte[]> terms(@PathVariable String coId, @RequestParam(required = false) String name,
            @RequestParam(required = false) String domainName, @RequestParam(required = false) String status,
            HttpServletRequest request) {
        return Xlsx.download(termService.export(ViewContext.from(request), coId, name, domainName, status));
    }
}

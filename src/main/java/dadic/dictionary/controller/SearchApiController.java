package dadic.dictionary.controller;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import dadic.common.security.ViewContext;
import dadic.dictionary.service.BisTermService;
import dadic.dictionary.service.BisTermService.BisTermPage;
import dadic.dictionary.service.SearchService;
import dadic.dictionary.service.SearchService.ColumnHit;
import dadic.dictionary.service.SearchService.DomainHit;
import dadic.dictionary.service.SearchService.SearchPage;
import dadic.dictionary.service.SearchService.TermHit;
import dadic.dictionary.service.SearchService.WordHit;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@ConditionalOnWebApplication
@RequestMapping("/api/companies/{coId}/search")
public class SearchApiController {

    private final SearchService searchService;

    private final BisTermService bisTermService;

    public SearchApiController(SearchService searchService, BisTermService bisTermService) {
        this.bisTermService = bisTermService;
        this.searchService = searchService;
    }

    @GetMapping("/words")
    public SearchPage<WordHit> words(@PathVariable String coId, @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size,
            HttpServletRequest request) {
        return searchService.words(ViewContext.from(request), coId, keyword, page, size);
    }

    @GetMapping("/domains")
    public SearchPage<DomainHit> domains(@PathVariable String coId, @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size,
            HttpServletRequest request) {
        return searchService.domains(ViewContext.from(request), coId, keyword, page, size);
    }

    @GetMapping("/terms")
    public SearchPage<TermHit> terms(@PathVariable String coId, @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size,
            HttpServletRequest request) {
        return searchService.terms(ViewContext.from(request), coId, keyword, page, size);
    }

    @GetMapping("/bis-terms")
    public BisTermPage bisTerms(@PathVariable String coId, @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size,
            HttpServletRequest request) {
        return bisTermService.list(ViewContext.from(request), coId, keyword, page, size);
    }

    @GetMapping("/tables")
    public SearchPage<ColumnHit> tables(@PathVariable String coId, @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size,
            HttpServletRequest request) {
        return searchService.columns(ViewContext.from(request), coId, keyword, page, size);
    }
}

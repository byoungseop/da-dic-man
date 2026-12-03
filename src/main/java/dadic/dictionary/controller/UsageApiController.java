package dadic.dictionary.controller;

import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import dadic.common.security.ViewContext;
import dadic.dictionary.service.UsageService;
import dadic.dictionary.service.UsageService.ColumnUse;
import dadic.dictionary.service.UsageService.DomainUse;
import dadic.dictionary.service.UsageService.TermUse;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@ConditionalOnWebApplication
@RequestMapping("/api/companies/{coId}")
public class UsageApiController {

    private final UsageService usageService;

    public UsageApiController(UsageService usageService) {
        this.usageService = usageService;
    }

    @GetMapping("/words/{wordNo}/usages")
    public List<TermUse> word(@PathVariable String coId, @PathVariable Long wordNo, HttpServletRequest request) {
        return usageService.word(ViewContext.from(request), coId, wordNo);
    }

    @GetMapping("/domains/{domainNo}/usages")
    public List<DomainUse> domain(@PathVariable String coId, @PathVariable Long domainNo, HttpServletRequest request) {
        return usageService.domain(ViewContext.from(request), coId, domainNo);
    }

    @GetMapping("/terms/{trmNo}/usages")
    public List<ColumnUse> term(@PathVariable String coId, @PathVariable Long trmNo, HttpServletRequest request) {
        return usageService.term(ViewContext.from(request), coId, trmNo);
    }
}

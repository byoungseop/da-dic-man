package dadic.advice.controller;

import java.time.LocalDate;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import dadic.advice.service.ExcelErrorService;
import dadic.advice.service.ExcelErrorService.ErrorPage;
import dadic.common.security.ViewContext;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@ConditionalOnWebApplication
@RequestMapping("/api/companies/{coId}/excel-errors")
public class ExcelErrorApiController {

    private final ExcelErrorService errorService;

    public ExcelErrorApiController(ExcelErrorService errorService) {
        this.errorService = errorService;
    }

    @GetMapping("/{target}")
    public ErrorPage search(@PathVariable String coId, @PathVariable String target,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String fileName, @RequestParam(required = false) String result,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size,
            HttpServletRequest request) {
        return errorService.search(ViewContext.from(request), coId, target, from, to, fileName, result, page, size);
    }
}

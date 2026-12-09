package dadic.schema.controller;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import dadic.common.security.ViewContext;
import dadic.schema.service.TableBulkCheckService;
import dadic.schema.service.TableBulkCheckService.ApplyForm;
import dadic.schema.service.TableBulkCheckService.Applied;
import dadic.schema.service.TableBulkCheckService.Result;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@ConditionalOnWebApplication
@RequestMapping("/api/companies/{coId}/table-bulk-check")
public class TableBulkCheckApiController {

    private final TableBulkCheckService service;

    public TableBulkCheckApiController(TableBulkCheckService service) {
        this.service = service;
    }

    @GetMapping
    public Result check(@PathVariable String coId, @RequestParam Long sysNo, HttpServletRequest request) {
        return service.check(ViewContext.from(request), coId, sysNo);
    }

    @PostMapping("/links")
    public Applied apply(@PathVariable String coId, @RequestBody ApplyForm form, HttpServletRequest request) {
        return service.apply(ViewContext.from(request), coId, form);
    }
}

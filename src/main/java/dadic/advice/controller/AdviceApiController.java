package dadic.advice.controller;

import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import dadic.advice.service.AdviceService;
import dadic.advice.service.AdviceService.AdviceForm;
import dadic.advice.service.AdviceService.AdviceItem;
import dadic.advice.service.AdviceService.AdvicePage;
import dadic.common.security.ViewContext;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@ConditionalOnWebApplication
public class AdviceApiController {

    public record CreateForm(List<AdviceForm> advices) {
    }

    public record StatusForm(String status) {
    }

    private final AdviceService adviceService;

    public AdviceApiController(AdviceService adviceService) {
        this.adviceService = adviceService;
    }

    @GetMapping("/api/advices")
    public AdvicePage all(@RequestParam(defaultValue = "false") boolean card,
            @RequestParam(required = false) String tableName, @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size,
            HttpServletRequest request) {
        ViewContext context = ViewContext.from(request);
        return card ? adviceService.card(context)
                : adviceService.list(context, null, null, null, tableName, status, page, size);
    }

    @GetMapping("/api/companies/{coId}/advices")
    public AdvicePage list(@PathVariable String coId, @RequestParam(required = false) Long tableNo,
            @RequestParam(required = false) Long draftNo, @RequestParam(required = false) String tableName,
            @RequestParam(required = false) String status, @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size, HttpServletRequest request) {
        return adviceService.list(ViewContext.from(request), coId, tableNo, draftNo, tableName, status, page, size);
    }

    @GetMapping("/api/companies/{coId}/advices/{adviceNo}")
    public AdviceItem detail(@PathVariable String coId, @PathVariable Long adviceNo, HttpServletRequest request) {
        return adviceService.detail(ViewContext.from(request), coId, adviceNo);
    }

    @PostMapping("/api/companies/{coId}/advices")
    @ResponseStatus(HttpStatus.CREATED)
    public void create(@PathVariable String coId, @RequestBody CreateForm form, HttpServletRequest request) {
        adviceService.create(ViewContext.from(request), coId, form.advices());
    }

    @PatchMapping("/api/companies/{coId}/advices/{adviceNo}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changeStatus(@PathVariable String coId, @PathVariable Long adviceNo, @RequestBody StatusForm form,
            HttpServletRequest request) {
        adviceService.changeStatus(ViewContext.from(request), coId, adviceNo, form.status());
    }
}

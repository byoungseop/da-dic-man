package dadic.dictionary.controller;

import java.util.List;
import java.util.Map;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import dadic.common.security.Access;
import dadic.common.security.ViewContext;
import dadic.dictionary.controller.WordApiController.StatusForm;
import dadic.dictionary.service.TermService;
import dadic.dictionary.service.TermService.Check;
import dadic.dictionary.service.TermService.Composition;
import dadic.dictionary.service.TermService.StatusResult;
import dadic.dictionary.service.TermService.TermDetail;
import dadic.dictionary.service.TermService.TermForm;
import dadic.dictionary.service.TermService.TermOption;
import dadic.dictionary.service.TermService.TermPage;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@ConditionalOnWebApplication
@RequestMapping("/api/companies/{coId}/terms")
public class TermApiController {

    public record ComposeForm(String input) {
    }

    private final TermService termService;

    public TermApiController(TermService termService) {
        this.termService = termService;
    }

    @GetMapping
    public TermPage list(@PathVariable String coId, @RequestParam(required = false) String name,
            @RequestParam(required = false) String domainName, @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size,
            HttpServletRequest request) {
        return termService.list(ViewContext.from(request), coId, name, domainName, status, page, size);
    }

    @GetMapping(params = "usable=true")
    public List<TermOption> usable(@PathVariable String coId, @RequestParam(required = false) String keyword,
            HttpServletRequest request) {
        return termService.usable(ViewContext.from(request), coId, keyword);
    }

    @PostMapping("/compositions")
    public Composition compose(@PathVariable String coId, @RequestBody ComposeForm form, HttpServletRequest request) {
        return termService.compose(ViewContext.from(request), coId, form.input());
    }

    @GetMapping("/{trmNo}")
    public TermDetail detail(@PathVariable String coId, @PathVariable Long trmNo, HttpServletRequest request) {
        return termService.detail(ViewContext.from(request), coId, trmNo);
    }

    @GetMapping("/{trmNo}/validation")
    public List<Check> validation(@PathVariable String coId, @PathVariable Long trmNo, HttpServletRequest request) {
        return termService.validation(ViewContext.from(request), coId, trmNo);
    }

    // APPROVER 이상은 바로 저장하고, 그 밖에는 같은 주소로 신청을 접수한다
    @PostMapping
    public ResponseEntity<Object> create(@PathVariable String coId, @RequestBody TermForm form,
            HttpServletRequest request) {
        ViewContext context = ViewContext.from(request);
        if (Access.isApprover(context)) {
            return ResponseEntity.status(HttpStatus.CREATED).body(termService.create(context, coId, form));
        }
        return ResponseEntity.accepted().body(Map.of("rqtNo", termService.requestCreate(context, coId, form)));
    }

    @PutMapping("/{trmNo}")
    public ResponseEntity<Object> update(@PathVariable String coId, @PathVariable Long trmNo,
            @RequestBody TermForm form, HttpServletRequest request) {
        ViewContext context = ViewContext.from(request);
        if (Access.isApprover(context)) {
            return ResponseEntity.ok(termService.update(context, coId, trmNo, form));
        }
        return ResponseEntity.accepted().body(Map.of("rqtNo", termService.requestUpdate(context, coId, trmNo, form)));
    }

    @PatchMapping("/{trmNo}")
    public StatusResult changeStatus(@PathVariable String coId, @PathVariable Long trmNo, @RequestBody StatusForm form,
            HttpServletRequest request) {
        return termService.changeStatus(ViewContext.from(request), coId, trmNo, form.status(), form.reason());
    }
}

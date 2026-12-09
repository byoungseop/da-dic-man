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
import dadic.dictionary.service.DomainService;
import dadic.dictionary.service.DomainService.CodeValue;
import dadic.dictionary.service.DomainService.DomainDetail;
import dadic.dictionary.service.DomainService.DomainForm;
import dadic.dictionary.service.DomainService.DomainOption;
import dadic.dictionary.service.DomainService.DomainPage;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@ConditionalOnWebApplication
@RequestMapping("/api/companies/{coId}/domains")
public class DomainApiController {

    private final DomainService domainService;

    public DomainApiController(DomainService domainService) {
        this.domainService = domainService;
    }

    @GetMapping
    public DomainPage list(@PathVariable String coId, @RequestParam(required = false) String name,
            @RequestParam(required = false) String groupCd, @RequestParam(required = false) String classCd,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size,
            HttpServletRequest request) {
        return domainService.list(ViewContext.from(request), coId, name, groupCd, classCd, page, size);
    }

    @GetMapping(params = "usable=true")
    public List<DomainOption> usable(@PathVariable String coId, @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "false") boolean waiting, HttpServletRequest request) {
        return domainService.usable(ViewContext.from(request), coId, keyword, waiting);
    }

    @GetMapping("/{domainNo}")
    public DomainDetail detail(@PathVariable String coId, @PathVariable Long domainNo, HttpServletRequest request) {
        return domainService.detail(ViewContext.from(request), coId, domainNo);
    }

    // APPROVER 이상은 바로 저장하고, 그 밖에는 같은 주소로 신청을 접수한다
    @PostMapping
    public ResponseEntity<Object> create(@PathVariable String coId, @RequestBody DomainForm form,
            HttpServletRequest request) {
        ViewContext context = ViewContext.from(request);
        if (Access.isApprover(context)) {
            return ResponseEntity.status(HttpStatus.CREATED).body(domainService.create(context, coId, form));
        }
        return ResponseEntity.accepted().body(Map.of("rqtNo", domainService.requestCreate(context, coId, form)));
    }

    @PutMapping("/{domainNo}")
    public ResponseEntity<Object> update(@PathVariable String coId, @PathVariable Long domainNo,
            @RequestBody DomainForm form, HttpServletRequest request) {
        ViewContext context = ViewContext.from(request);
        if (Access.isApprover(context)) {
            return ResponseEntity.ok(domainService.update(context, coId, domainNo, form));
        }
        return ResponseEntity.accepted().body(Map.of("rqtNo", domainService.requestUpdate(context, coId, domainNo, form)));
    }

    @PatchMapping("/{domainNo}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void discard(@PathVariable String coId, @PathVariable Long domainNo, @RequestBody StatusForm form,
            HttpServletRequest request) {
        domainService.discard(ViewContext.from(request), coId, domainNo, form.status(), form.reason());
    }

    @PostMapping("/{domainNo}/code-values")
    @ResponseStatus(HttpStatus.CREATED)
    public DomainDetail addCodeValue(@PathVariable String coId, @PathVariable Long domainNo,
            @RequestBody CodeValue form, HttpServletRequest request) {
        return domainService.addCodeValue(ViewContext.from(request), coId, domainNo, form);
    }

    @PatchMapping("/{domainNo}/code-values/{cdVal:.+}")
    public DomainDetail changeCodeValue(@PathVariable String coId, @PathVariable Long domainNo,
            @PathVariable String cdVal, @RequestBody CodeValue form, HttpServletRequest request) {
        return domainService.changeCodeValue(ViewContext.from(request), coId, domainNo, cdVal, form);
    }
}

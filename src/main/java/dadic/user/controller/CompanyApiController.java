package dadic.user.controller;

import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import dadic.common.security.ViewContext;
import dadic.user.service.CompanyService;
import dadic.user.service.CompanyService.CompanyForm;
import dadic.user.service.CompanyService.CompanyView;
import dadic.user.service.CompanyService.SystemForm;
import dadic.user.service.CompanyService.SystemView;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@ConditionalOnWebApplication
public class CompanyApiController {

    private final CompanyService companyService;

    public CompanyApiController(CompanyService companyService) {
        this.companyService = companyService;
    }

    @GetMapping("/api/companies")
    public List<CompanyView> list(@RequestParam(required = false) String coId, HttpServletRequest request) {
        return companyService.list(ViewContext.from(request), coId);
    }

    @PostMapping("/api/companies")
    @ResponseStatus(HttpStatus.CREATED)
    public CompanyView create(@RequestBody CompanyForm form, HttpServletRequest request) {
        return companyService.create(ViewContext.from(request), form);
    }

    @PutMapping("/api/companies/{coId}")
    public CompanyView update(@PathVariable String coId, @RequestBody CompanyForm form, HttpServletRequest request) {
        return companyService.update(ViewContext.from(request), coId, form);
    }

    @GetMapping("/api/companies/{coId}/systems")
    public List<SystemView> systems(@PathVariable String coId, HttpServletRequest request) {
        return companyService.systems(ViewContext.from(request), coId);
    }

    @PostMapping("/api/companies/{coId}/systems")
    @ResponseStatus(HttpStatus.CREATED)
    public SystemView createSystem(@PathVariable String coId, @RequestBody SystemForm form, HttpServletRequest request) {
        return companyService.createSystem(ViewContext.from(request), coId, form);
    }

    @PutMapping("/api/companies/{coId}/systems/{sysNo}")
    public SystemView updateSystem(@PathVariable String coId, @PathVariable Long sysNo, @RequestBody SystemForm form,
            HttpServletRequest request) {
        return companyService.updateSystem(ViewContext.from(request), coId, sysNo, form);
    }

    @DeleteMapping("/api/companies/{coId}/systems/{sysNo}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSystem(@PathVariable String coId, @PathVariable Long sysNo, HttpServletRequest request) {
        companyService.deleteSystem(ViewContext.from(request), coId, sysNo);
    }
}

package dadic.advice.controller;

import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import dadic.advice.service.AdviceService;
import dadic.advice.service.AdviceService.AdviceItem;
import dadic.common.security.ViewContext;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@ConditionalOnWebApplication
public class AdviceApiController {

    private final AdviceService adviceService;

    public AdviceApiController(AdviceService adviceService) {
        this.adviceService = adviceService;
    }

    @GetMapping("/api/advices")
    public List<AdviceItem> open(HttpServletRequest request) {
        return adviceService.open(ViewContext.from(request));
    }
}

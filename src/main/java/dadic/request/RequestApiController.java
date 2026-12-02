package dadic.request;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import dadic.common.security.ViewContext;
import dadic.request.RequestService.Decision;
import dadic.request.RequestService.Page;
import dadic.request.RequestService.RequestView;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@ConditionalOnWebApplication
public class RequestApiController {

    private final RequestService requestService;

    public RequestApiController(RequestService requestService) {
        this.requestService = requestService;
    }

    @GetMapping("/api/requests")
    public Page list(@RequestParam String view, @RequestParam(required = false) String coId,
            @RequestParam(required = false) String basis, @RequestParam(required = false) String from,
            @RequestParam(required = false) String to, @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page, HttpServletRequest request) {
        if (!"approval".equals(view)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "지원하지 않는 보기입니다.");
        }
        return requestService.approvals(ViewContext.from(request), coId, basis, from, to, status, page);
    }

    @PatchMapping("/api/requests/{rqtNo}")
    public RequestView decide(@PathVariable Long rqtNo, @RequestBody Decision decision, HttpServletRequest request) {
        return requestService.decide(ViewContext.from(request), rqtNo, decision);
    }
}

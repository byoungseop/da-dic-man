package dadic.request.controller;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.dao.DataAccessException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import dadic.common.security.ViewContext;
import dadic.request.service.RequestService;
import dadic.request.service.RequestService.Bulk;
import dadic.request.service.RequestService.Decision;
import dadic.request.service.RequestService.Page;
import dadic.request.service.RequestService.RequestView;
import dadic.request.service.RequestService.Search;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@ConditionalOnWebApplication
public class RequestApiController {

    public record Failure(Long rqtNo, String message) {
    }

    public record BulkResult(int success, List<Failure> failures) {
    }

    private static final Logger LOG = LoggerFactory.getLogger(RequestApiController.class);

    private final RequestService requestService;

    public RequestApiController(RequestService requestService) {
        this.requestService = requestService;
    }

    @GetMapping("/api/requests")
    public Page list(@RequestParam String view, @RequestParam(required = false) String coId,
            @RequestParam(required = false) String basis, @RequestParam(required = false) String from,
            @RequestParam(required = false) String to, @RequestParam(required = false) String status,
            @RequestParam(required = false) String category, @RequestParam(defaultValue = "false") boolean card,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size,
            HttpServletRequest request) {
        return requestService.list(ViewContext.from(request),
                new Search(view, coId, basis, from, to, status, category, card, page, size));
    }

    // 한 건의 실패가 다른 건을 되돌리지 않게 건마다 서비스를 따로 부른다(04-3 6.3)
    @PatchMapping("/api/requests")
    public BulkResult decideAll(@RequestBody Bulk bulk, HttpServletRequest request) {
        ViewContext context = ViewContext.from(request);
        Decision decision = new Decision(bulk.status(), null, null, null, bulk.reason());
        List<Failure> failures = new ArrayList<>();
        int success = 0;
        for (Long rqtNo : requestService.bulkOrder(context, bulk)) {
            try {
                requestService.decideStandard(context, rqtNo, decision);
                success++;
            } catch (ResponseStatusException e) {
                failures.add(new Failure(rqtNo, e.getReason()));
            } catch (DataAccessException e) {
                LOG.warn("bulk decision failed rqtNo={}", rqtNo, e);
                failures.add(new Failure(rqtNo, "처리하지 못했습니다. 다시 시도하세요."));
            }
        }
        return new BulkResult(success, failures);
    }

    @GetMapping("/api/requests/{rqtNo}")
    public RequestView detail(@PathVariable Long rqtNo, HttpServletRequest request) {
        return requestService.detail(ViewContext.from(request), rqtNo);
    }

    // 상태 값에 따라 확인하는 권한이 다르다. 취소는 신청자, 승인·반려는 승인자다
    @PatchMapping("/api/requests/{rqtNo}")
    public RequestView decide(@PathVariable Long rqtNo, @RequestBody Decision decision, HttpServletRequest request) {
        if ("CANCELED".equals(decision.status())) {
            return requestService.cancel(ViewContext.from(request), rqtNo);
        }
        return requestService.decide(ViewContext.from(request), rqtNo, decision);
    }
}

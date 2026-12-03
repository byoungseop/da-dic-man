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
import dadic.dictionary.service.WordService;
import dadic.dictionary.service.WordService.Synonym;
import dadic.dictionary.service.WordService.WordDetail;
import dadic.dictionary.service.WordService.WordForm;
import dadic.dictionary.service.WordService.WordPage;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@ConditionalOnWebApplication
@RequestMapping("/api/companies/{coId}/words")
public class WordApiController {

    public record StatusForm(String status, String reason) {
    }

    private final WordService wordService;

    public WordApiController(WordService wordService) {
        this.wordService = wordService;
    }

    @GetMapping
    public WordPage list(@PathVariable String coId, @RequestParam(required = false) String name,
            @RequestParam(required = false) String fullName, @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size, HttpServletRequest request) {
        return wordService.list(ViewContext.from(request), coId, name, fullName, page, size);
    }

    @GetMapping("/synonyms")
    public List<Synonym> synonyms(@PathVariable String coId, @RequestParam String abbr, HttpServletRequest request) {
        return wordService.synonyms(ViewContext.from(request), coId, abbr);
    }

    @GetMapping("/{wordNo}")
    public WordDetail detail(@PathVariable String coId, @PathVariable Long wordNo, HttpServletRequest request) {
        return wordService.detail(ViewContext.from(request), coId, wordNo);
    }

    // APPROVER 이상은 바로 저장하고, 그 밖에는 같은 주소로 신청을 접수한다
    @PostMapping
    public ResponseEntity<Object> create(@PathVariable String coId, @RequestBody WordForm form,
            HttpServletRequest request) {
        ViewContext context = ViewContext.from(request);
        if (Access.isApprover(context)) {
            return ResponseEntity.status(HttpStatus.CREATED).body(wordService.create(context, coId, form));
        }
        return ResponseEntity.accepted().body(Map.of("rqtNo", wordService.requestCreate(context, coId, form)));
    }

    @PutMapping("/{wordNo}")
    public ResponseEntity<Object> update(@PathVariable String coId, @PathVariable Long wordNo,
            @RequestBody WordForm form, HttpServletRequest request) {
        ViewContext context = ViewContext.from(request);
        if (Access.isApprover(context)) {
            return ResponseEntity.ok(wordService.update(context, coId, wordNo, form));
        }
        return ResponseEntity.accepted().body(Map.of("rqtNo", wordService.requestUpdate(context, coId, wordNo, form)));
    }

    @PatchMapping("/{wordNo}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void discard(@PathVariable String coId, @PathVariable Long wordNo, @RequestBody StatusForm form,
            HttpServletRequest request) {
        wordService.discard(ViewContext.from(request), coId, wordNo, form.status(), form.reason());
    }
}

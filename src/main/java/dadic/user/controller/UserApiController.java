package dadic.user.controller;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import dadic.common.security.ViewContext;
import dadic.user.service.UserService;
import dadic.user.service.UserService.AddForm;
import dadic.user.service.UserService.Search;
import dadic.user.service.UserService.TemporaryPassword;
import dadic.user.service.UserService.UserDetail;
import dadic.user.service.UserService.UserPage;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@ConditionalOnWebApplication
@RequestMapping("/api/users")
public class UserApiController {

    public record ExtendForm(String endDt) {
    }

    public record LockForm(Boolean locked) {
    }

    private final UserService userService;

    public UserApiController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public UserPage list(@RequestParam(required = false) String name, @RequestParam(required = false) String coId,
            @RequestParam(required = false) String role, @RequestParam(defaultValue = "false") boolean idle,
            @RequestParam(required = false) String since, @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size, HttpServletRequest request) {
        return userService.list(ViewContext.from(request), new Search(name, coId, role, idle, since, page, size));
    }

    @GetMapping("/{userNo}")
    public UserDetail detail(@PathVariable Long userNo, HttpServletRequest request) {
        return userService.detail(ViewContext.from(request), userNo);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public void add(@RequestBody AddForm form, HttpServletRequest request) {
        userService.add(ViewContext.from(request), form);
    }

    @PatchMapping("/{userNo}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlock(@PathVariable Long userNo, @RequestBody LockForm form, HttpServletRequest request) {
        if (!Boolean.FALSE.equals(form.locked())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "요청 형식이 올바르지 않습니다.");
        }
        userService.unlock(ViewContext.from(request), userNo);
    }

    @PatchMapping("/{userNo}/memberships/{belonNo}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void extend(@PathVariable Long userNo, @PathVariable Long belonNo, @RequestBody ExtendForm form,
            HttpServletRequest request) {
        userService.extend(ViewContext.from(request), userNo, belonNo, form.endDt());
    }

    @DeleteMapping("/{userNo}/memberships/{belonNo}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void release(@PathVariable Long userNo, @PathVariable Long belonNo, HttpServletRequest request) {
        userService.release(ViewContext.from(request), userNo, belonNo);
    }

    @PostMapping("/{userNo}/password-resets")
    @ResponseStatus(HttpStatus.CREATED)
    public TemporaryPassword resetPassword(@PathVariable Long userNo, HttpServletRequest request) {
        return userService.resetPassword(ViewContext.from(request), userNo);
    }
}

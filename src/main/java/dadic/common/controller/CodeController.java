package dadic.common.controller;

import java.util.List;
import java.util.regex.Pattern;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import dadic.common.mapper.CodeMapper;
import dadic.common.row.CodeRow;

@RestController
@ConditionalOnWebApplication
public class CodeController {

    private static final Pattern GROUP_ID = Pattern.compile("^[A-Z0-9_]{1,50}$");

    private final CodeMapper codeMapper;

    public CodeController(CodeMapper codeMapper) {
        this.codeMapper = codeMapper;
    }

    @GetMapping("/api/codes/{grpId}")
    public List<CodeRow> codes(@PathVariable String grpId) {
        if (!GROUP_ID.matcher(grpId).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "코드 그룹이 올바르지 않습니다.");
        }
        return codeMapper.findByGroup(grpId);
    }
}

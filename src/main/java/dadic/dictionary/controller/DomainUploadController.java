package dadic.dictionary.controller;

import java.io.IOException;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import dadic.common.security.ViewContext;
import dadic.dictionary.service.DomainUploadService;
import dadic.common.service.ExcelUploadResult.Result;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@ConditionalOnWebApplication
@RequestMapping("/api/companies/{coId}/domains/upload")
public class DomainUploadController {

    private final DomainUploadService uploadService;

    public DomainUploadController(DomainUploadService uploadService) {
        this.uploadService = uploadService;
    }

    @PostMapping("/check")
    public Result check(@PathVariable String coId, @RequestParam("file") MultipartFile file,
            HttpServletRequest request) throws IOException {
        return uploadService.check(ViewContext.from(request), coId, file.getOriginalFilename(), file.getSize(),
                file.getInputStream());
    }

    @PostMapping
    public Result save(@PathVariable String coId, @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) String reason, HttpServletRequest request) throws IOException {
        return uploadService.save(ViewContext.from(request), coId, file.getOriginalFilename(), file.getSize(),
                file.getInputStream(), reason);
    }
}

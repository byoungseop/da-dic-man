package dadic.schema.controller;

import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import dadic.common.security.ViewContext;
import dadic.schema.service.TableKeyService;
import dadic.schema.service.TableKeyService.ColumnOption;
import dadic.schema.service.TableKeyService.ForeignKeyForm;
import dadic.schema.service.TableKeyService.IndexForm;
import dadic.schema.service.TableKeyService.KeyView;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@ConditionalOnWebApplication
@RequestMapping("/api/companies/{coId}/tables/{tblNo}")
public class TableKeyApiController {

    private final TableKeyService keyService;

    public TableKeyApiController(TableKeyService keyService) {
        this.keyService = keyService;
    }

    @GetMapping("/keys")
    public KeyView view(@PathVariable String coId, @PathVariable Long tblNo, HttpServletRequest request) {
        return keyService.view(ViewContext.from(request), coId, tblNo);
    }

    @GetMapping("/key-columns")
    public List<ColumnOption> columns(@PathVariable String coId, @PathVariable Long tblNo, HttpServletRequest request) {
        return keyService.columns(ViewContext.from(request), coId, tblNo);
    }

    @PostMapping("/indexes")
    @ResponseStatus(HttpStatus.CREATED)
    public void createIndex(@PathVariable String coId, @PathVariable Long tblNo, @RequestBody IndexForm form,
            HttpServletRequest request) {
        keyService.saveIndex(ViewContext.from(request), coId, tblNo, null, form);
    }

    @PutMapping("/indexes/{idxNo}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateIndex(@PathVariable String coId, @PathVariable Long tblNo, @PathVariable Long idxNo,
            @RequestBody IndexForm form, HttpServletRequest request) {
        keyService.saveIndex(ViewContext.from(request), coId, tblNo, idxNo, form);
    }

    @DeleteMapping("/indexes/{idxNo}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteIndex(@PathVariable String coId, @PathVariable Long tblNo, @PathVariable Long idxNo,
            HttpServletRequest request) {
        keyService.deleteIndex(ViewContext.from(request), coId, tblNo, idxNo);
    }

    @PostMapping("/foreign-keys")
    @ResponseStatus(HttpStatus.CREATED)
    public void createForeignKey(@PathVariable String coId, @PathVariable Long tblNo, @RequestBody ForeignKeyForm form,
            HttpServletRequest request) {
        keyService.saveForeignKey(ViewContext.from(request), coId, tblNo, null, form);
    }

    @PutMapping("/foreign-keys/{fkNo}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateForeignKey(@PathVariable String coId, @PathVariable Long tblNo, @PathVariable Long fkNo,
            @RequestBody ForeignKeyForm form, HttpServletRequest request) {
        keyService.saveForeignKey(ViewContext.from(request), coId, tblNo, fkNo, form);
    }

    @DeleteMapping("/foreign-keys/{fkNo}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteForeignKey(@PathVariable String coId, @PathVariable Long tblNo, @PathVariable Long fkNo,
            HttpServletRequest request) {
        keyService.deleteForeignKey(ViewContext.from(request), coId, tblNo, fkNo);
    }
}

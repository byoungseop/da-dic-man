package dadic.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import dadic.common.service.ExcelUploadResult;

class ExcelUploadResultTest {

    @Test
    void saveFailureCarriesRowNumberAndStatus() {
        ResponseStatusException thrown = assertThrows(ResponseStatusException.class,
                () -> ExcelUploadResult.saveRow(37, () -> {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 있는 용어명입니다.");
                }));
        assertEquals(HttpStatus.CONFLICT, thrown.getStatusCode());
        assertEquals("37행: 이미 있는 용어명입니다.", thrown.getReason());
    }
}

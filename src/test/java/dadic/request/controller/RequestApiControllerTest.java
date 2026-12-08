package dadic.request.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import dadic.request.service.RequestService;
import dadic.request.service.RequestService.Bulk;
import jakarta.servlet.http.HttpServletRequest;

class RequestApiControllerTest {

    @Test
    void unexpectedErrorInOneRequestDoesNotStopTheRest() {
        RequestService service = mock(RequestService.class);
        Bulk bulk = new Bulk(List.of(1L, 2L, 3L), "APPROVED", null);
        when(service.bulkOrder(any(), eq(bulk))).thenReturn(bulk.rqtNos());
        doThrow(new IllegalStateException()).when(service).decideStandard(any(), eq(2L), any());

        var result = new RequestApiController(service).decideAll(bulk, mock(HttpServletRequest.class));

        assertEquals(2, result.success());
        assertEquals(List.of(new RequestApiController.Failure(2L, "처리하지 못했습니다. 다시 시도하세요.")),
                result.failures());
        verify(service).decideStandard(any(), eq(3L), any());
    }
}

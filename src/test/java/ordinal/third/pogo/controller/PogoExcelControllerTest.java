package ordinal.third.pogo.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.util.Map;
import ordinal.third.pogo.excel.service.Pogo5pcExcelService;
import ordinal.third.pogo.excel.service.Pogo5yExcelService;
import ordinal.third.pogo.vo.Pogo5yCellUpdate;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletResponse;

class PogoExcelControllerTest {

    @Test
    void invalidCellUpdateReturnsBadRequestWithTheValidationMessage() {
        Pogo5pcExcelService service5pc = mock(Pogo5pcExcelService.class);
        Pogo5yExcelService service5y = mock(Pogo5yExcelService.class);
        Pogo5yCellUpdate update = new Pogo5yCellUpdate();
        doThrow(new IllegalArgumentException("invalid field"))
            .when(service5y).saveCell(update);

        ResponseEntity<Map<String, Object>> response =
            new PogoExcelController(service5pc, service5y).save5yCell(update);

        assertEquals(400, response.getStatusCode().value());
        assertFalse((Boolean) response.getBody().get("ok"));
        assertEquals("invalid field", response.getBody().get("message"));
    }

    @Test
    void downloadUsesXlsxHeadersAndDelegatesWorkbookWriting() throws Exception {
        Pogo5pcExcelService service5pc = mock(Pogo5pcExcelService.class);
        Pogo5yExcelService service5y = mock(Pogo5yExcelService.class);
        MockHttpServletResponse response = new MockHttpServletResponse();

        new PogoExcelController(service5pc, service5y).download5pc(response);

        assertEquals(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            response.getContentType());
        assertTrue(response.getHeader("Content-Disposition").contains("5pc.xlsx"));
        verify(service5pc).write(response.getOutputStream());
    }
}

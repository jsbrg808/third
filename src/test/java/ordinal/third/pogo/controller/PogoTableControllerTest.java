package ordinal.third.pogo.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import ordinal.third.pogo.table.service.PogoService;
import ordinal.third.pogo.vo.Pogo5TableVO;
import org.junit.jupiter.api.Test;
import org.springframework.ui.ConcurrentModel;
import org.springframework.web.bind.support.SimpleSessionStatus;

class PogoTableControllerTest {

    @Test
    void listKeepsTheOriginalSearchTermInTheModel() {
        PogoService service = mock(PogoService.class);
        Pogo5TableVO condition = new Pogo5TableVO();
        condition.setSrchNm("검색어");
        when(service.selectPogo5TableList("5f", condition)).thenReturn(List.of());
        ConcurrentModel model = new ConcurrentModel();

        String view = new PogoTableController(service).list("5f", condition, model);

        assertEquals("pogo/pogo5TableList", view);
        assertEquals("5f", model.getAttribute("tbl"));
        assertEquals("검색어", model.getAttribute("srchNm"));
    }

    @Test
    void insertCompletesTheSessionAndRedirectsToTheAffectedRow() {
        PogoService service = mock(PogoService.class);
        Pogo5TableVO value = new Pogo5TableVO();
        value.setSrlNo(17);
        SimpleSessionStatus status = new SimpleSessionStatus();

        String view = new PogoTableController(service).insert("5s", value, status);

        verify(service).insertPogo5Table("5s", value);
        assertTrue(status.isComplete());
        assertEquals("redirect:/pogo/5s#srlNo17", view);
    }
}

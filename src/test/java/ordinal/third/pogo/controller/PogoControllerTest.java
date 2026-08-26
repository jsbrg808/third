package ordinal.third.pogo.controller;

import ordinal.third.pogo.service.Pogo5pcExcelService;
import ordinal.third.pogo.service.Pogo5yExcelService;
import ordinal.third.pogo.service.PogoService;
import ordinal.third.pogo.service.PokedexService;
import ordinal.third.pogo.service.PokedexUpdateException;
import ordinal.third.pogo.vo.PokedexUpdateRequest;
import ordinal.third.pogo.vo.PokedexUpdateResponse;
import ordinal.third.pogo.vo.PokedexUpdateStep;
import ordinal.third.pogo.vo.PokedexStepResult;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import org.mockito.InOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PogoControllerTest {

    @Test
    void preservesStepFailureResponseAfterTransactionRollback() throws Exception {
        PokedexService pokedexService = mock(PokedexService.class);
        PogoController controller = new PogoController(
                mock(PogoService.class),
                mock(Pogo5pcExcelService.class),
                mock(Pogo5yExcelService.class),
                pokedexService);
        List<String> details = List.of("DB 업데이트 시작", "예외 발생: DB batch failed");
        when(pokedexService.processPokedexStep2_5()).thenThrow(
                new PokedexUpdateException(
                        PokedexUpdateStep.STEP2_5,
                        details,
                        new IllegalStateException("DB batch failed")));
        PokedexUpdateRequest request = new PokedexUpdateRequest();
        request.setStep2_5(true);

        ResponseEntity<PokedexUpdateResponse> response = controller.updatePokedex(request);

        assertEquals(500, response.getStatusCode().value());
        assertEquals(false, response.getBody().isOk());
        assertEquals("오류 발생: DB batch failed", response.getBody().getMessage());
        assertEquals(false, response.getBody().getStep2_5().isOk());
        assertEquals(details, response.getBody().getStep2_5().getDetails());
    }

    @Test
    void bindsExistingQueryParameterNamesToTypedRequest() throws Exception {
        PokedexService pokedexService = mock(PokedexService.class);
        PogoController controller = new PogoController(
                mock(PogoService.class),
                mock(Pogo5pcExcelService.class),
                mock(Pogo5yExcelService.class),
                pokedexService);
        when(pokedexService.processPokedexStep2_5()).thenReturn(
                PokedexStepResult.success(
                        "SUCCESS", List.of("완료"), "updatedCount", 3));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).build();

        mockMvc.perform(post("/pogo/dex/update").param("step2_5", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true))
                .andExpect(jsonPath("$.step2_5.updatedCount").value(3))
                .andExpect(jsonPath("$.step1").doesNotExist());

        verify(pokedexService).processPokedexStep2_5();
        verifyNoMoreInteractions(pokedexService);
    }

    @Test
    void unspecifiedRequestRunsDefaultStepsInOrderAndSkipsMoveSets() throws Exception {
        PokedexService pokedexService = mock(PokedexService.class);
        PogoController controller = controller(pokedexService);
        PokedexStepResult latest = PokedexStepResult.success("LATEST", List.of());
        PokedexStepResult success = PokedexStepResult.success("SUCCESS", List.of());
        when(pokedexService.downloadPokedexJson()).thenReturn(latest);
        when(pokedexService.processPokedexStep1_5()).thenReturn(success);
        when(pokedexService.processPokedexStep1_6()).thenReturn(success);
        when(pokedexService.processPokedexStep2()).thenReturn(success);
        when(pokedexService.processPokedexStep2_5()).thenReturn(success);
        when(pokedexService.importPokedexStep3()).thenReturn(success);
        when(pokedexService.processPokedexStep3_1()).thenReturn(success);

        ResponseEntity<PokedexUpdateResponse> response = controller.updatePokedex(
                new PokedexUpdateRequest());

        assertEquals(200, response.getStatusCode().value());
        assertEquals("LATEST", response.getBody().getStatus());
        InOrder order = inOrder(pokedexService);
        order.verify(pokedexService).downloadPokedexJson();
        order.verify(pokedexService).processPokedexStep1_5();
        order.verify(pokedexService).processPokedexStep1_6();
        order.verify(pokedexService).processPokedexStep2();
        order.verify(pokedexService).processPokedexStep2_5();
        order.verify(pokedexService).importPokedexStep3();
        order.verify(pokedexService).processPokedexStep3_1();
        verifyNoMoreInteractions(pokedexService);
    }

    @Test
    void stopsBeforeLaterStepWhenEarlierStepReturnsFailure() throws Exception {
        PokedexService pokedexService = mock(PokedexService.class);
        PogoController controller = controller(pokedexService);
        when(pokedexService.downloadPokedexJson()).thenReturn(
                PokedexStepResult.success("LATEST", List.of()));
        when(pokedexService.processPokedexStep1_5()).thenReturn(
                PokedexStepResult.failure("step failed", List.of("실패")));
        PokedexUpdateRequest request = new PokedexUpdateRequest();
        request.setStep1(true);
        request.setStep1_5(true);
        request.setStep2(true);

        ResponseEntity<PokedexUpdateResponse> response = controller.updatePokedex(request);

        assertEquals(500, response.getStatusCode().value());
        assertEquals("step failed", response.getBody().getMessage());
        verify(pokedexService).downloadPokedexJson();
        verify(pokedexService).processPokedexStep1_5();
        verifyNoMoreInteractions(pokedexService);
    }

    private PogoController controller(PokedexService pokedexService) {
        return new PogoController(
                mock(PogoService.class),
                mock(Pogo5pcExcelService.class),
                mock(Pogo5yExcelService.class),
                pokedexService);
    }
}

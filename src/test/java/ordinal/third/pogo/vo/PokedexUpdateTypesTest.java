package ordinal.third.pogo.vo;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PokedexUpdateTypesTest {

    @Test
    void unspecifiedRequestSelectsDefaultStepsExceptMoveSets() {
        PokedexUpdateRequest request = new PokedexUpdateRequest();

        for (PokedexUpdateStep step : PokedexUpdateStep.values()) {
            assertEquals(step != PokedexUpdateStep.MOVE_SETS, request.selects(step));
        }
    }

    @Test
    void explicitRequestSelectsOnlyTrueFields() {
        PokedexUpdateRequest request = new PokedexUpdateRequest();
        request.setStep2_5(true);
        request.setStep1(false);

        assertTrue(request.selects(PokedexUpdateStep.STEP2_5));
        assertFalse(request.selects(PokedexUpdateStep.STEP1));
        assertFalse(request.selects(PokedexUpdateStep.STEP2));
    }

    @Test
    void responseKeepsExistingJsonFieldShape() throws Exception {
        PokedexUpdateResponse response = new PokedexUpdateResponse();
        response.put(
                PokedexUpdateStep.STEP2_5,
                PokedexStepResult.success(
                        "SUCCESS", List.of("완료"), "updatedCount", 3));
        response.succeed();

        JsonNode json = new ObjectMapper().readTree(
                new ObjectMapper().writeValueAsString(response));

        assertTrue(json.path("ok").asBoolean());
        assertTrue(json.has("step2_5"));
        assertEquals(3, json.path("step2_5").path("updatedCount").asInt());
        assertFalse(json.path("step2_5").has("counts"));
        assertFalse(json.has("step1"));
    }
}

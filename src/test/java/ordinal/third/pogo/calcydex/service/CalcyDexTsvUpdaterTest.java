package ordinal.third.pogo.calcydex.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import ordinal.third.pogo.data.PogoDataFileStore;
import ordinal.third.pogo.data.PogoDataProperties;
import ordinal.third.pogo.vo.CalcyDexMoveSetVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.DefaultResourceLoader;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CalcyDexTsvUpdaterTest {

    @TempDir
    Path tempDir;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final CalcyDexMoveSetCalculator calculator = new CalcyDexMoveSetCalculator();
    private CalcyDexPokemonClient client;
    private CalcyDexTsvUpdater updater;

    @BeforeEach
    void setUp() {
        PogoDataProperties properties = new PogoDataProperties();
        properties.setDirectory(tempDir);
        PogoDataFileStore dataFileStore = new PogoDataFileStore(
                properties, new DefaultResourceLoader());
        client = new CalcyDexPokemonClient(objectMapper, dataFileStore);
        updater = new CalcyDexTsvUpdater(client, dataFileStore);
    }

    @Test
    void 같은원본을병합하면모든계산가능포켓몬의결과가같다() throws Exception {
        Map<Integer, JsonNode> original = client.fetchAllNormalForms();
        Map<Integer, List<CalcyDexMoveSetVO>> before = calculatedRows(original);
        ArrayNode source = objectMapper.createArrayNode();
        original.values().forEach(source::add);

        updater.update(source, "same-source");
        client.refresh();

        Map<Integer, List<CalcyDexMoveSetVO>> after =
                calculatedRows(client.fetchAllNormalForms());
        assertTrue(before.size() > 900);
        assertEquals(before, after);
    }

    @Test
    void 원본에서기술분류가달라져도기존레거시구분을유지한다() throws Exception {
        Map<Integer, JsonNode> original = client.fetchAllNormalForms();
        JsonNode deoxys = original.get(386).deepCopy();
        JsonNode zapCannon = deoxys.path("legacyCinematicMoves").path("CALCY_MOVE_147");
        ((com.fasterxml.jackson.databind.node.ObjectNode) deoxys.path("cinematicMoves"))
                .set("ZAP_CANNON", zapCannon.deepCopy());
        ArrayNode source = objectMapper.createArrayNode().add(deoxys);

        updater.update(source, "changed-source");
        client.refresh();
        JsonNode updated = client.fetchNormalForm(386);

        assertTrue(updated.path("legacyCinematicMoves").has("CALCY_MOVE_147"));
        assertEquals("전자포", updated.path("legacyCinematicMoves")
                .path("CALCY_MOVE_147").path("names").path("Korean").asText());
    }

    private Map<Integer, List<CalcyDexMoveSetVO>> calculatedRows(
            Map<Integer, JsonNode> pokemon) {
        Map<Integer, List<CalcyDexMoveSetVO>> rows = new LinkedHashMap<>();
        pokemon.forEach((no, node) -> {
            try {
                rows.put(no, calculator.calculate(no, node).selectedMoveSets());
            } catch (IllegalStateException ignored) {
                // 아직 PvE 기술 풀이 없는 포켓몬은 실제 적재 대상에서도 계산할 수 없다.
            }
        });
        return rows;
    }
}

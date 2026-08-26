package ordinal.third.pogo.calcydex.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ordinal.third.pogo.data.PogoDataFileStore;
import ordinal.third.pogo.data.PogoDataProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.DefaultResourceLoader;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CalcyDexSnapshotTest {

    @TempDir
    Path tempDir;

    private CalcyDexPokemonClient client;
    private final CalcyDexMoveSetCalculator calculator = new CalcyDexMoveSetCalculator();

    @BeforeEach
    void setUp() {
        PogoDataProperties properties = new PogoDataProperties();
        properties.setDirectory(tempDir);
        client = new CalcyDexPokemonClient(
                new ObjectMapper(),
                new PogoDataFileStore(properties, new DefaultResourceLoader()));
    }

    @Test
    void loadsDeoxysNormalFormFromCalcyData() throws Exception {
        JsonNode deoxys = client.fetchNormalForm(386);

        assertEquals(345, deoxys.path("stats").path("attack").asInt());
        assertEquals("사념의박치기", moveName(deoxys, "quickMoves", "CALCY_MOVE_129"));
        assertEquals("10만볼트", moveName(deoxys, "cinematicMoves", "CALCY_MOVE_48"));
        assertEquals("전자포", moveName(deoxys, "legacyCinematicMoves", "CALCY_MOVE_147"));
    }

    @Test
    void loadsMeloettaAriaAsTheNormalForm() throws Exception {
        JsonNode meloetta = client.fetchNormalForm(648);

        assertEquals("염동력", moveName(meloetta, "quickMoves", "CALCY_MOVE_130"));
        assertEquals("파괴광선", moveName(meloetta, "cinematicMoves", "CALCY_MOVE_1"));
        assertFalse(meloetta.path("quickMoves").has("CALCY_MOVE_102"));
    }

    @Test
    void loadsHeroFormsWithoutCrownedLegacyMoves() throws Exception {
        JsonNode zacian = client.fetchNormalForm(888);
        JsonNode zamazenta = client.fetchNormalForm(889);

        assertEquals("바크아웃", moveName(zacian, "quickMoves", "CALCY_MOVE_173"));
        assertEquals("치근거리기", moveName(zacian, "cinematicMoves", "CALCY_MOVE_56"));
        assertTrue(zacian.path("legacyCinematicMoves").isEmpty());

        assertEquals("바크아웃", moveName(zamazenta, "quickMoves", "CALCY_MOVE_173"));
        assertEquals("인파이트", moveName(zamazenta, "cinematicMoves", "CALCY_MOVE_140"));
        assertTrue(zamazenta.path("legacyCinematicMoves").isEmpty());
    }

    @Test
    void includesTheFullCalcyNormalFormRange() throws Exception {
        assertEquals(1, client.fetchNormalForm(1).path("dexNr").asInt());
        assertEquals(1025, client.fetchNormalForm(1025).path("dexNr").asInt());
    }

    @Test
    void 외부파일변경후갱신하면새데이터를읽는다() throws Exception {
        Path dataFile = tempDir.resolve("calcydex/normal-forms-00.tsv");
        int originalAttack = client.fetchNormalForm(1).path("stats").path("attack").asInt();
        String original = Files.readString(dataFile);
        String updated = original.replace(
                "P\t1\t" + originalAttack + "\t",
                "P\t1\t999\t");

        try {
            Files.writeString(dataFile, updated);
            assertEquals(originalAttack,
                    client.fetchNormalForm(1).path("stats").path("attack").asInt());

            client.refresh();

            assertEquals(999,
                    client.fetchNormalForm(1).path("stats").path("attack").asInt());
        } finally {
            Files.writeString(dataFile, original);
            client.refresh();
        }
    }

    @Test
    void calculatesAllReportedMoveSetsFromTheSameCalcyData() throws Exception {
        assertMoveSet(386, "사념의박치기", null, "10만볼트", null, "100.0");
        assertMoveSet(648, "염동력", null, "파괴광선", null, "100.0");
        assertMoveSet(888, "바크아웃", null, "치근거리기", null, "100.0");
        assertMoveSet(889, "바크아웃", null, "인파이트", null, "100.0");
        assertMoveSet(468, "잠재파워", "L", "파동탄", "L", "104.6");
        assertNoMoveSet(474, "잠재파워", "트라이어택");
        assertMoveSet(486, "잠재파워", "L", "묵사발", "L", "125.0");
        assertMoveSet(643, "불꽃엄니", null, "오버히트", null, "100.0");
        assertMoveSet(652, "잎날가르기", "L", "하드플랜트", "L", "108.1");
    }

    private void assertMoveSet(
            int no,
            String fastMove,
            String fastLegacy,
            String chargedMove,
            String chargedLegacy,
            String percent) throws Exception {
        var result = calculator.calculate(no, client.fetchNormalForm(no));
        assertTrue(result.selectedMoveSets().stream().anyMatch(moveSet ->
                        fastMove.equals(moveSet.getNrmlMove())
                                && Objects.equals(fastLegacy, moveSet.getNrmlDv())
                                && chargedMove.equals(moveSet.getSpclMove())
                                && Objects.equals(chargedLegacy, moveSet.getSpclDv())
                                && new BigDecimal(percent).equals(moveSet.getPercent())),
                result.selectedMoveSets().toString());
    }

    private void assertNoMoveSet(int no, String fastMove, String chargedMove) throws Exception {
        var result = calculator.calculate(no, client.fetchNormalForm(no));
        assertFalse(result.selectedMoveSets().stream().anyMatch(moveSet ->
                fastMove.equals(moveSet.getNrmlMove())
                        && chargedMove.equals(moveSet.getSpclMove())));
    }

    private String moveName(JsonNode pokemon, String field, String moveId) {
        return pokemon.path(field).path(moveId).path("names").path("Korean").asText();
    }
}

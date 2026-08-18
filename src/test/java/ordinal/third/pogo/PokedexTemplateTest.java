package ordinal.third.pogo;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PokedexTemplateTest {

    @Test
    void renamedStepsUseTheExpectedNamesAndExecutionOrder() throws IOException {
        String template = readClasspathResource("templates/pogo/pokedex.html");
        String script = readClasspathResource("sql/스텝1.6.sql");

        assertTrue(template.contains("id=\"chkStep1_6\""));
        assertTrue(template.contains("key:      'step1_6'"));
        assertTrue(template.contains("id=\"chkStep3_1\""));
        assertTrue(template.contains("key:      'step3_1'"));
        assertFalse(template.contains("chkStep4"));
        assertFalse(template.contains("key:      'step4'"));
        assertFalse(template.contains("chkStep3_5"));
        assertFalse(template.contains("key:      'step3_5'"));
        assertTrue(template.indexOf("key:      'step1_5'") < template.indexOf("key:      'step1_6'"));
        assertTrue(template.indexOf("key:      'step1_6'") < template.indexOf("key:      'step2'"));
        assertTrue(template.indexOf("key:      'step3'") < template.indexOf("key:      'step3_1'"));
        assertTrue(script.contains("update pokedex_json set dex_form_nr"));
    }

    @Test
    void moveSetsButtonBelongsOnlyToThePogo1yPreview() throws IOException {
        String pokedex = readClasspathResource("templates/pogo/pokedex.html");
        String preview = readClasspathResource("templates/pogo/pogoExcelPreview.html");

        assertFalse(pokedex.contains("chkMoveSets"));
        assertFalse(pokedex.contains("key:      'moveSets'"));
        assertTrue(preview.contains("id=\"btnMoveSets\""));
        assertTrue(preview.contains("moveSetsEnabled == true"));
        assertTrue(preview.contains("/pokedex/update?moveSets=true"));
    }

    @Test
    void pogo1yUsesTheCalcydexTable() throws IOException {
        String mapper = readClasspathResource("mapper/pogo/Pogo1y.xml");

        assertTrue(mapper.contains("LEFT JOIN calcydex m1"));
        assertFalse(mapper.contains("calcydex_move_sets"));
    }

    @Test
    void moveSetNamesAreLimitedToFiveCharactersWhenInserted() throws IOException {
        String mapper = readClasspathResource("mapper/pogo/CalcyDexMoveSet.xml");

        assertTrue(mapper.contains("LEFT(#{item.nrmlMove}, 5)"));
        assertTrue(mapper.contains("LEFT(#{item.spclMove}, 5)"));
    }

    private String readClasspathResource(String path) throws IOException {
        try (var input = getClass().getClassLoader().getResourceAsStream(path)) {
            assertNotNull(input, path + " 리소스가 존재해야 합니다.");
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}

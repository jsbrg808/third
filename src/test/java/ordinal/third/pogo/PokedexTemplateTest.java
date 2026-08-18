package ordinal.third.pogo;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PokedexTemplateTest {

    @Test
    void step4CheckboxRunsScript4() throws IOException {
        String template = readClasspathResource("templates/pogo/pokedex.html");
        String script = readClasspathResource("sql/Script-4.sql");

        assertTrue(template.contains("id=\"chkStep4\""));
        assertTrue(template.contains("key:      'step4'"));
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
    void pogo1yUsesThePluralMoveSetsTable() throws IOException {
        String mapper = readClasspathResource("mapper/pogo/Pogo1y.xml");

        assertTrue(mapper.contains("LEFT JOIN calcydex_move_sets m1"));
        assertFalse(mapper.matches("(?s).*\\bcalcydex_move_set\\b.*"));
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

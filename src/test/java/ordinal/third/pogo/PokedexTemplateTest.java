package ordinal.third.pogo;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;

class PokedexTemplateTest {

    @Test
    void pageContainsEveryWorkflowControlInExecutionOrder() throws IOException {
        String template = readClasspathResource("templates/pogo/pokedex.html");
        var document = Jsoup.parse(template);

        for (String id : new String[]{
            "chkStep1", "chkStep1_5", "chkStep1_6", "chkStep2",
            "chkStep2_5", "chkStep3", "chkStep3_1", "chkStep4"}) {
            assertNotNull(document.getElementById(id), id);
        }

        assertInOrder(template,
            "key:      'step1'",
            "key:      'step1_5'",
            "key:      'step1_6'",
            "key:      'step2'",
            "key:      'step2_5'",
            "key:      'step3'",
            "key:      'step3_1'",
            "key:      'moveSets'");
    }

    @Test
    void runtimeFormNumberScriptIsPackaged() throws IOException {
        String script = readClasspathResource(
            "sql/runtime/pokedex_form_number_update.sql");

        assertTrue(script.contains("update pokedex_json set dex_form_nr"));
    }

    @Test
    void moveSetNamesAreLimitedToFiveCharactersWhenInserted() throws IOException {
        String mapper = readClasspathResource(
            "mapper/pogo/calcydex/CalcyDexMoveSet.xml");

        assertTrue(mapper.contains("LEFT(#{item.nrmlMove}, 5)"));
        assertTrue(mapper.contains("LEFT(#{item.spclMove}, 5)"));
    }

    private void assertInOrder(String source, String... values) {
        int previous = -1;
        for (String value : values) {
            int current = source.indexOf(value);
            assertTrue(current > previous, value);
            previous = current;
        }
    }

    private String readClasspathResource(String path) throws IOException {
        try (var input = getClass().getClassLoader().getResourceAsStream(path)) {
            assertNotNull(input, path + " 리소스가 존재해야 합니다.");
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}

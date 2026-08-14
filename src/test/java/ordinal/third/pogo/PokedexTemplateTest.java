package ordinal.third.pogo;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertNotNull;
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

    private String readClasspathResource(String path) throws IOException {
        try (var input = getClass().getClassLoader().getResourceAsStream(path)) {
            assertNotNull(input, path + " 리소스가 존재해야 합니다.");
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}

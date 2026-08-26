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
        assertTrue(template.contains("id=\"chkStep4\" checked"));
        assertFalse(template.contains("key:      'step4'"));
        assertFalse(template.contains("chkStep3_5"));
        assertFalse(template.contains("key:      'step3_5'"));
        assertTrue(template.indexOf("key:      'step1_5'") < template.indexOf("key:      'step1_6'"));
        assertTrue(template.indexOf("key:      'step1_6'") < template.indexOf("key:      'step2'"));
        assertTrue(template.indexOf("key:      'step3'") < template.indexOf("key:      'step3_1'"));
        assertTrue(template.indexOf("key:      'step3_1'") < template.indexOf("key:      'moveSets'"));
        assertTrue(script.contains("update pokedex_json set dex_form_nr"));
    }

    @Test
    void moveSetsBelongsToPokedexAsStep4() throws IOException {
        String pokedex = readClasspathResource("templates/pogo/pokedex.html");
        String preview = readClasspathResource("templates/pogo/pogoExcelPreview.html");

        assertTrue(pokedex.contains("id=\"chkStep4\" checked"));
        assertTrue(pokedex.contains("key:      'moveSets'"));
        assertFalse(preview.contains("id=\"btnMoveSets\""));
        assertFalse(preview.contains("moveSetsEnabled == true"));
        assertFalse(preview.contains("/pogo/dex/update?moveSets=true"));
    }

    @Test
    void pokedexLogsUseConsistentProcessingDatabaseAndEndMessages() throws IOException {
        String template = readClasspathResource("templates/pogo/pokedex.html");

        assertFalse(template.contains("stepData.details.forEach"));
        assertTrue(template.contains("appendLog(`${step.label} 시작`, 'info')"));
        assertTrue(template.contains("step.logMessages(stepData).forEach(message => appendLog(message, 'info'))"));
        assertTrue(template.contains("appendLog(`${step.label} 정상 종료`, 'success')"));
        assertTrue(template.contains("appendLog(`${step.label} 실패 종료`, 'error')"));
        assertTrue(template.contains("원본 처리: pokedex.json"));
        assertTrue(template.contains("원본 처리: pokemon_species.csv"));
        assertTrue(template.contains("DB 반영: pokedex_json 테이블"));
        assertTrue(template.contains("DB 반영: pokemon_species_csv 테이블"));
        assertTrue(template.contains("pokedex 테이블 기본 정보 및 rank_"));
        assertTrue(template.contains("pokedex 테이블 base_no·evl·gndr_rt"));
    }

    @Test
    void pogo5yUsesTheRenamedTableAndCalcydex() throws IOException {
        String mapper = readClasspathResource("mapper/pogo/Pogo5y.xml");

        assertTrue(mapper.contains("LEFT JOIN calcydex m1"));
        assertFalse(mapper.contains("calcydex_move_sets"));
        assertTrue(mapper.contains("LEFT JOIN pogo_5y fm"));
        assertTrue(mapper.contains("INSERT INTO pogo_5y"));
        assertFalse(mapper.contains("pogo_1y"));
    }

    @Test
    void pogo5yMenuFollowsPogo5de() throws IOException {
        String layout = readClasspathResource("templates/layout.html");

        int pogo5de = layout.indexOf("href=\"/pogo/5de\"");
        int pogo5y = layout.indexOf("href=\"/pogo/5y\"");
        int pokedex = layout.indexOf("href=\"/pogo/dex\"");
        assertTrue(pogo5de >= 0);
        assertTrue(pogo5de < pogo5y);
        assertTrue(pogo5y < pokedex);
        assertTrue(layout.contains(">포고 도감</a>"));
        assertTrue(layout.contains(">포고 5y</a>"));
        assertFalse(layout.contains("/pogo/1y"));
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

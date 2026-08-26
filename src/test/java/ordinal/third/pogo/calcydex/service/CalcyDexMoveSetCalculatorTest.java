package ordinal.third.pogo.calcydex.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ordinal.third.pogo.vo.CalcyDexMoveSetVO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CalcyDexMoveSetCalculatorTest {

    private static JsonNode pokedex;
    private final CalcyDexMoveSetCalculator calculator = new CalcyDexMoveSetCalculator();

    @BeforeAll
    static void loadPokedex() throws Exception {
        try (InputStream input = CalcyDexMoveSetCalculatorTest.class.getClassLoader()
                .getResourceAsStream("data/pokedex/pokedex.json")) {
            assertNotNull(input);
            pokedex = new ObjectMapper().readTree(input);
        }
    }

    @Test
    void bulbasaurKeepsOnlyTheRegularOneHundredPercentMoveSet() {
        CalcyDexMoveSetCalculator.CalculationResult result =
                calculator.calculate(1, pokemon(1));

        assertEquals(6, result.totalCombinationCount());
        assertEquals(1, result.selectedMoveSets().size());

        CalcyDexMoveSetVO moveSet = result.selectedMoveSets().getFirst();
        assertEquals(1, moveSet.getMoveSetNo());
        assertEquals("덩굴채찍", moveSet.getNrmlMove());
        assertNull(moveSet.getNrmlDv());
        assertEquals("파워휩", moveSet.getSpclMove());
        assertNull(moveSet.getSpclDv());
        assertEquals(new BigDecimal("18.0"), moveSet.getDps());
        assertEquals(new BigDecimal("100.0"), moveSet.getPercent());
    }

    @Test
    void mewtwoIncludesEliteMoveSetsThatBeatTheBestRegularMoveSet() {
        CalcyDexMoveSetCalculator.CalculationResult result =
                calculator.calculate(150, pokemon(150));

        assertEquals(24, result.totalCombinationCount());
        List<CalcyDexMoveSetVO> moveSets = result.selectedMoveSets();
        assertEquals(4, moveSets.size());
        assertEquals(List.of(1, 2, 3, 4),
                moveSets.stream().map(CalcyDexMoveSetVO::getMoveSetNo).toList());

        assertEquals("염동력", moveSets.get(0).getNrmlMove());
        assertNull(moveSets.get(0).getNrmlDv());
        assertEquals("사이코브레이크", moveSets.get(0).getSpclMove());
        assertEquals("L", moveSets.get(0).getSpclDv());
        assertEquals(new BigDecimal("44.1"), moveSets.get(0).getDps());
        assertEquals(new BigDecimal("107.3"), moveSets.get(0).getPercent());

        assertEquals(new BigDecimal("43.6"), moveSets.get(1).getDps());
        assertEquals(new BigDecimal("106.3"), moveSets.get(1).getPercent());

        assertEquals("카운터", moveSets.get(2).getNrmlMove());
        assertEquals("L", moveSets.get(2).getNrmlDv());
        assertEquals("L", moveSets.get(2).getSpclDv());
        assertEquals(new BigDecimal("41.6"), moveSets.get(2).getDps());
        assertEquals(new BigDecimal("101.3"), moveSets.get(2).getPercent());

        assertEquals("염동력", moveSets.get(3).getNrmlMove());
        assertEquals("사이코키네시스", moveSets.get(3).getSpclMove());
        assertEquals(new BigDecimal("41.1"), moveSets.get(3).getDps());
        assertEquals(new BigDecimal("100.0"), moveSets.get(3).getPercent());
    }

    @Test
    void currentDatabaseTopTenNormalFormsCanAllBeCalculated() {
        List<Integer> currentTopTen = List.of(289, 890, 486, 1005, 150, 383, 382, 992, 792, 791);

        for (Integer no : currentTopTen) {
            CalcyDexMoveSetCalculator.CalculationResult result =
                    calculator.calculate(no, pokemon(no));
            assertFalse(result.selectedMoveSets().isEmpty(), "도감 번호 " + no);
        }
    }

    @Test
    void matchesCalcyLegacyResultsForReportedPokemon() throws Exception {
        var togekiss = calculator.calculate(468, new ObjectMapper().readTree("""
                {
                  "stats":{"attack":225,"defense":217,"stamina":198},
                  "primaryType":{"type":"POKEMON_TYPE_FAIRY"},
                  "secondaryType":{"type":"POKEMON_TYPE_FLYING"},
                  "quickMoves":{"CHARM_FAST":{"id":"CHARM_FAST","power":20,"energy":11,"durationMs":1500,"type":{"type":"POKEMON_TYPE_FAIRY"},"names":{"Korean":"Charm"}}},
                  "legacyQuickMoves":{"HIDDEN_POWER_FLYING_FAST":{"id":"HIDDEN_POWER_FLYING_FAST","power":15,"energy":15,"durationMs":1500,"type":{"type":"POKEMON_TYPE_FLYING"},"names":{"Korean":"Hidden Power"}}},
                  "cinematicMoves":{"DAZZLING_GLEAM":{"id":"DAZZLING_GLEAM","power":100,"energy":-50,"durationMs":3500,"type":{"type":"POKEMON_TYPE_FAIRY"},"names":{"Korean":"Dazzling Gleam"}}},
                  "eliteCinematicMoves":{"AURA_SPHERE":{"id":"AURA_SPHERE","power":100,"energy":-50,"durationMs":2000,"type":{"type":"POKEMON_TYPE_FIGHTING"},"names":{"Korean":"Aura Sphere"}}}
                }
                """));
        assertMoveSet(togekiss, "Hidden Power", "L", "Aura Sphere", "L", "104.6");

        var porygonZ = calculator.calculate(474, new ObjectMapper().readTree("""
                {
                  "stats":{"attack":264,"defense":150,"stamina":198},
                  "primaryType":{"type":"POKEMON_TYPE_NORMAL"},
                  "quickMoves":{
                    "LOCK_ON_FAST":{"id":"LOCK_ON_FAST","power":2,"energy":10,"durationMs":500,"type":{"type":"POKEMON_TYPE_NORMAL"},"names":{"Korean":"Lock-On"}},
                    "HIDDEN_POWER_FAST":{"id":"HIDDEN_POWER_FAST","power":15,"energy":15,"durationMs":1500,"type":{"type":"POKEMON_TYPE_UNKNOWN"},"names":{"Korean":"Hidden Power"}}
                  },
                  "cinematicMoves":{"HYPER_BEAM":{"id":"HYPER_BEAM","power":150,"energy":-100,"durationMs":4000,"damageWindowStartMs":3500,"type":{"type":"POKEMON_TYPE_NORMAL"},"names":{"Korean":"Hyper Beam"}}},
                  "eliteCinematicMoves":{"TRI_ATTACK":{"id":"TRI_ATTACK","power":75,"energy":-50,"durationMs":2500,"type":{"type":"POKEMON_TYPE_NORMAL"},"names":{"Korean":"Tri Attack"}}}
                }
                """));
        assertFalse(porygonZ.selectedMoveSets().stream().anyMatch(moveSet ->
                "Hidden Power".equals(moveSet.getNrmlMove())
                        && "Tri Attack".equals(moveSet.getSpclMove())));

        var regigigas = calculator.calculate(486, new ObjectMapper().readTree("""
                {
                  "stats":{"attack":287,"defense":210,"stamina":221},
                  "primaryType":{"type":"POKEMON_TYPE_NORMAL"},
                  "quickMoves":{
                    "ZEN_HEADBUTT_FAST":{"id":"ZEN_HEADBUTT_FAST","power":11,"energy":9,"durationMs":1000,"type":{"type":"POKEMON_TYPE_PSYCHIC"},"names":{"Korean":"Zen Headbutt"}},
                    "HIDDEN_POWER_FAST":{"id":"HIDDEN_POWER_FAST","power":15,"energy":15,"durationMs":1500,"type":{"type":"POKEMON_TYPE_UNKNOWN"},"names":{"Korean":"Hidden Power"}}
                  },
                  "legacyQuickMoves":{"HIDDEN_POWER_FIGHTING_FAST":{"id":"HIDDEN_POWER_FIGHTING_FAST","power":15,"energy":15,"durationMs":1500,"type":{"type":"POKEMON_TYPE_FIGHTING"},"names":{"Korean":"Hidden Power"}}},
                  "cinematicMoves":{"GIGA_IMPACT":{"id":"GIGA_IMPACT","power":200,"energy":-100,"durationMs":4500,"damageWindowStartMs":800,"type":{"type":"POKEMON_TYPE_NORMAL"},"names":{"Korean":"Giga Impact"}}},
                  "eliteCinematicMoves":{"CRUSH_GRIP":{"id":"CRUSH_GRIP","power":210,"energy":-100,"durationMs":2000,"damageWindowStartMs":700,"type":{"type":"POKEMON_TYPE_NORMAL"},"names":{"Korean":"Crush Grip"}}}
                }
                """));
        assertMoveSet(regigigas, "Hidden Power", "L", "Crush Grip", "L", "125.0");

        var reshiram = calculator.calculate(643, new ObjectMapper().readTree("""
                {
                  "stats":{"attack":275,"defense":211,"stamina":205},
                  "primaryType":{"type":"POKEMON_TYPE_DRAGON"},
                  "secondaryType":{"type":"POKEMON_TYPE_FIRE"},
                  "quickMoves":{"FIRE_FANG_FAST":{"id":"FIRE_FANG_FAST","power":13,"energy":9,"durationMs":1000,"type":{"type":"POKEMON_TYPE_FIRE"},"names":{"Korean":"Fire Fang"}}},
                  "cinematicMoves":{
                    "DRACO_METEOR":{"id":"DRACO_METEOR","power":150,"energy":-100,"durationMs":3500,"damageWindowStartMs":2900,"type":{"type":"POKEMON_TYPE_DRAGON"},"names":{"Korean":"Draco Meteor"}},
                    "OVERHEAT":{"id":"OVERHEAT","power":160,"energy":-100,"durationMs":4000,"damageWindowStartMs":2600,"type":{"type":"POKEMON_TYPE_FIRE"},"names":{"Korean":"Overheat"}}
                  }
                }
                """));
        assertMoveSet(reshiram, "Fire Fang", null, "Overheat", null, "100.0");

        var chesnaught = calculator.calculate(652, new ObjectMapper().readTree("""
                {
                  "stats":{"attack":201,"defense":204,"stamina":204},
                  "primaryType":{"type":"POKEMON_TYPE_GRASS"},
                  "secondaryType":{"type":"POKEMON_TYPE_FIGHTING"},
                  "quickMoves":{"VINE_WHIP_FAST":{"id":"VINE_WHIP_FAST","power":6,"energy":5,"durationMs":500,"type":{"type":"POKEMON_TYPE_GRASS"},"names":{"Korean":"Vine Whip"}}},
                  "legacyQuickMoves":{"RAZOR_LEAF_FAST":{"id":"RAZOR_LEAF_FAST","power":13,"energy":7,"durationMs":1000,"type":{"type":"POKEMON_TYPE_GRASS"},"names":{"Korean":"Razor Leaf"}}},
                  "cinematicMoves":{"SOLAR_BEAM":{"id":"SOLAR_BEAM","power":180,"energy":-100,"durationMs":5000,"damageWindowStartMs":2800,"type":{"type":"POKEMON_TYPE_GRASS"},"names":{"Korean":"Solar Beam"}}},
                  "eliteCinematicMoves":{"FRENZY_PLANT":{"id":"FRENZY_PLANT","power":100,"energy":-50,"durationMs":2500,"type":{"type":"POKEMON_TYPE_GRASS"},"names":{"Korean":"Frenzy Plant"}}}
                }
                """));
        assertMoveSet(chesnaught, "Razor Leaf", "L", "Frenzy Plant", "L", "108.1");
    }

    private void assertMoveSet(
            CalcyDexMoveSetCalculator.CalculationResult result,
            String fastMove,
            String fastLegacy,
            String chargedMove,
            String chargedLegacy,
            String percent) {
        assertTrue(result.selectedMoveSets().stream().anyMatch(moveSet ->
                fastMove.equals(moveSet.getNrmlMove())
                        && java.util.Objects.equals(fastLegacy, moveSet.getNrmlDv())
                        && chargedMove.equals(moveSet.getSpclMove())
                        && java.util.Objects.equals(chargedLegacy, moveSet.getSpclDv())
                        && new BigDecimal(percent).equals(moveSet.getPercent())),
                result.selectedMoveSets().toString());
    }

    private static JsonNode pokemon(int dexNr) {
        for (JsonNode node : pokedex) {
            if (node.path("dexNr").asInt() == dexNr) {
                return node;
            }
        }
        throw new IllegalArgumentException("도감 번호를 찾지 못했습니다: " + dexNr);
    }
}

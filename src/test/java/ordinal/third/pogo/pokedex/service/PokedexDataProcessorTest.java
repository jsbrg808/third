package ordinal.third.pogo.pokedex.service;

import ordinal.third.pogo.vo.PokedexJsonVO;
import ordinal.third.pogo.vo.PokemonSpeciesCsvVO;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PokedexDataProcessorTest {

    private final PokedexDataProcessor processor = new PokedexDataProcessor();

    @Test
    void correctsZygardeStatsAndCalculatesMaxCp() {
        PokedexJsonVO tenPercent = pokemon("ZYGARDE_TEN_PERCENT", 10, 20, 30);
        PokedexJsonVO zygarde = pokemon("ZYGARDE", 100, 200, 300);

        processor.calculateMaxCp(List.of(tenPercent, zygarde));

        assertEquals(10, zygarde.getAttack());
        assertEquals(20, zygarde.getDefense());
        assertEquals(30, zygarde.getStamina());
        assertNotNull(tenPercent.getMaxCp());
        assertEquals(tenPercent.getMaxCp(), zygarde.getMaxCp());
    }

    @Test
    void filtersBaseFormsAndRanksByCpThenDexNumber() {
        PokedexJsonVO lowerDex = rankedPokemon(1, 100, 10);
        PokedexJsonVO higherDex = rankedPokemon(1, 100, 20);
        PokedexJsonVO higherCp = rankedPokemon(1, 200, 5);
        PokedexJsonVO regionForm = rankedPokemon(0, 300, 30);

        List<PokedexJsonVO> ranked = processor.rankableBasePokemon(
                List.of(lowerDex, regionForm, higherDex, higherCp));

        assertEquals(List.of(higherCp, higherDex, lowerDex), ranked);
    }

    @Test
    void calculatesBaseNumberAndEvolutionLevelForEachChain() {
        PokemonSpeciesCsvVO base = species(10, null, 7);
        PokemonSpeciesCsvVO middle = species(11, 10, 7);
        PokemonSpeciesCsvVO finalForm = species(12, 11, 7);
        PokemonSpeciesCsvVO withoutChain = species(20, null, null);

        processor.calculateEvolutionInfo(List.of(finalForm, withoutChain, middle, base));

        assertEquals(10, base.getBaseNo());
        assertEquals(10, middle.getBaseNo());
        assertEquals(10, finalForm.getBaseNo());
        assertEquals(0, base.getEvl());
        assertEquals(1, middle.getEvl());
        assertEquals(2, finalForm.getEvl());
        assertNull(withoutChain.getBaseNo());
        assertEquals(0, withoutChain.getEvl());
    }

    @Test
    void rejectsMissingParentSpecies() {
        PokemonSpeciesCsvVO orphan = species(11, 999, 7);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> processor.calculateEvolutionInfo(List.of(orphan)));

        assertTrue(exception.getMessage().contains("부모 ID 999"));
    }

    @Test
    void rejectsCyclicEvolutionRelationship() {
        PokemonSpeciesCsvVO first = species(10, 11, 7);
        PokemonSpeciesCsvVO second = species(11, 10, 7);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> processor.calculateEvolutionInfo(List.of(first, second)));

        assertTrue(exception.getMessage().contains("진화 관계에 순환"));
    }

    private PokedexJsonVO pokemon(String formId, int attack, int defense, int stamina) {
        PokedexJsonVO pokemon = new PokedexJsonVO();
        pokemon.setId(formId);
        pokemon.setKorean(formId);
        pokemon.setFormId(formId);
        pokemon.setAttack(attack);
        pokemon.setDefense(defense);
        pokemon.setStamina(stamina);
        return pokemon;
    }

    private PokedexJsonVO rankedPokemon(int dexFormNr, int maxCp, int dexNr) {
        PokedexJsonVO pokemon = new PokedexJsonVO();
        pokemon.setDexFormNr(dexFormNr);
        pokemon.setMaxCp(maxCp);
        pokemon.setDexNr(dexNr);
        return pokemon;
    }

    private PokemonSpeciesCsvVO species(int id, Integer parentId, Integer chainId) {
        PokemonSpeciesCsvVO species = new PokemonSpeciesCsvVO();
        species.setId(id);
        species.setEvolvesFromSpeciesId(parentId);
        species.setEvolutionChainId(chainId);
        return species;
    }
}

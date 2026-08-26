package ordinal.third.pogo.pokedex.service;

import ordinal.third.pogo.vo.PokemonSpeciesCsvVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PokemonSpeciesCsvParserTest {

    private final PokemonSpeciesCsvParser parser = new PokemonSpeciesCsvParser();

    @TempDir
    Path tempDir;

    @Test
    void parsesRequiredColumnsAndNullableParent() throws Exception {
        Path csv = tempDir.resolve("pokemon_species.csv");
        Files.writeString(csv, """
                id,identifier,generation_id,evolves_from_species_id,evolution_chain_id,color_id,shape_id,habitat_id,gender_rate
                1,bulbasaur,1,,1,5,8,3,1
                2,ivysaur,1,1,1,5,8,3,1
                """);

        List<PokemonSpeciesCsvVO> result = parser.parse(csv);

        assertEquals(2, result.size());
        assertNull(result.getFirst().getEvolvesFromSpeciesId());
        assertEquals(1, result.getFirst().getEvolutionChainId());
        assertEquals(1, result.getFirst().getGenderRate());
        assertEquals(1, result.get(1).getEvolvesFromSpeciesId());
    }

    @Test
    void reportsMalformedLineNumber() throws Exception {
        Path csv = tempDir.resolve("invalid.csv");
        Files.writeString(csv, """
                id,identifier,generation_id,evolves_from_species_id,evolution_chain_id,color_id,shape_id,habitat_id,gender_rate
                invalid,bulbasaur,1,,1,5,8,3,1
                """);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class, () -> parser.parse(csv));

        assertEquals(true, exception.getMessage().startsWith("CSV 데이터 형식 오류 (라인 2):"));
    }
}

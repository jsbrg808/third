package ordinal.third.pogo.pokedex.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import ordinal.third.pogo.vo.PokedexJsonVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PokedexJsonParserTest {

    private final PokedexJsonParser parser = new PokedexJsonParser(new ObjectMapper());

    @TempDir
    Path tempDir;

    @Test
    void parsesBaseAndRegionFormsAndMapsFemaleImage() throws Exception {
        Path json = tempDir.resolve("pokedex.json");
        Files.writeString(json, """
                [
                  {
                    "id": "PIKACHU",
                    "formId": "PIKACHU_NORMAL",
                    "dexNr": 25,
                    "names": {"Korean": "피카츄"},
                    "stats": {"attack": 112, "defense": 96, "stamina": 111},
                    "assets": {"image": "pokemon/25.png"},
                    "pokemonClass": null,
                    "regionForms": {
                      "ALOLA": {
                        "id": "RAICHU",
                        "formId": "RAICHU_ALOLA",
                        "dexNr": 26,
                        "names": {"Korean": "라이츄"},
                        "stats": {"attack": 201, "defense": 154, "stamina": 155},
                        "assets": {"image": "pokemon/26.png"}
                      }
                    },
                    "assetForms": [
                      {"isFemale": true, "image": "pokemon/25.png.g2"}
                    ]
                  }
                ]
                """);

        PokedexJsonParser.ParseResult result = parser.parse(json);

        assertEquals(1, result.baseCount());
        assertEquals(1, result.formCount());
        assertEquals(1, result.femaleImageCount());
        assertEquals(2, result.pokemon().size());
        PokedexJsonVO base = result.pokemon().getFirst();
        assertEquals(1, base.getDexFormNr());
        assertEquals("pokemon/25.png.g2", base.getImageG2());
        assertEquals(0, result.pokemon().get(1).getDexFormNr());
    }

    @Test
    void rejectsPokemonWithoutKoreanName() throws Exception {
        Path json = tempDir.resolve("invalid.json");
        Files.writeString(json, """
                [{
                  "id": "PIKACHU",
                  "formId": "PIKACHU_NORMAL",
                  "dexNr": 25,
                  "names": {},
                  "stats": {"attack": 112, "defense": 96, "stamina": 111}
                }]
                """);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class, () -> parser.parse(json));

        assertEquals(
                "포켓몬 노드(ID: PIKACHU)에 한국어 이름(names.Korean)이 누락되었습니다.",
                exception.getMessage());
    }
}

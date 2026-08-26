package ordinal.third;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;

class MapperResourceContractTest {

    @Test
    void everyMapperResourcePointsToAnExistingInterface() throws Exception {
        Map<String, String> resources = Map.ofEntries(
            Map.entry("mapper/coin/Code.xml", "ordinal.third.coin.mapper.CodeMapper"),
            Map.entry("mapper/coin/Coin.xml", "ordinal.third.coin.mapper.CoinMapper"),
            Map.entry("mapper/pogo/table/Pogo5Table.xml",
                "ordinal.third.pogo.table.mapper.Pogo5TableMapper"),
            Map.entry("mapper/pogo/table/Pogo5de.xml",
                "ordinal.third.pogo.table.mapper.Pogo5deMapper"),
            Map.entry("mapper/pogo/excel/Pogo5pc.xml",
                "ordinal.third.pogo.excel.mapper.Pogo5pcMapper"),
            Map.entry("mapper/pogo/excel/Pogo5y.xml",
                "ordinal.third.pogo.excel.mapper.Pogo5yMapper"),
            Map.entry("mapper/pogo/calcydex/CalcyDexMoveSet.xml",
                "ordinal.third.pogo.calcydex.mapper.CalcyDexMoveSetMapper"),
            Map.entry("mapper/pogo/pokedex/PokedexJson.xml",
                "ordinal.third.pogo.pokedex.mapper.PokedexJsonMapper"),
            Map.entry("mapper/pogo/pokedex/PokemonSpeciesCsv.xml",
                "ordinal.third.pogo.pokedex.mapper.PokemonSpeciesCsvMapper")
        );
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature(
            "http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);

        for (Map.Entry<String, String> entry : resources.entrySet()) {
            try (var input = getClass().getClassLoader().getResourceAsStream(entry.getKey())) {
                assertNotNull(input, entry.getKey());
                var document = factory.newDocumentBuilder().parse(input);
                assertEquals(entry.getValue(),
                    document.getDocumentElement().getAttribute("namespace"));
                assertTrue(Class.forName(entry.getValue()).isInterface(), entry.getValue());
            }
        }
    }
}

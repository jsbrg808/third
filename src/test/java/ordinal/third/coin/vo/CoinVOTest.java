package ordinal.third.coin.vo;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class CoinVOTest {

    @Test
    void pairsYearsAndSplitsThemIntoRowsOfFour() {
        CoinVO coin = new CoinVO();
        coin.setCoinYears("2000|2001|2002|2003|2004");
        coin.setCoinYear2s("A|B");

        List<String[]> pairs = coin.getCoinYearPairs();

        assertEquals(5, pairs.size());
        assertEquals("A", pairs.get(0)[1]);
        assertEquals("", pairs.get(2)[1]);
        assertEquals(2, coin.getYearRowCount());
        assertEquals(List.of(4, 1), coin.getCoinYearRows().stream().map(List::size).toList());
    }

    @Test
    void emptyYearsStillOccupyOneDisplayRow() {
        CoinVO coin = new CoinVO();

        assertEquals(1, coin.getYearRowCount());
        assertEquals(1, coin.getCoinYearRows().size());
        assertEquals(0, coin.getCoinYearRows().get(0).size());
    }
}

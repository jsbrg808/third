package ordinal.third.coin.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import ordinal.third.coin.service.CoinService;
import ordinal.third.coin.vo.CoinContVO;
import ordinal.third.coin.vo.CoinCtryVO;
import ordinal.third.coin.vo.CoinVO;
import org.junit.jupiter.api.Test;
import org.springframework.ui.ConcurrentModel;

class CoinControllerTest {

    @Test
    void listAddsCountryCoinAndYearTotalsToTheModel() {
        CoinService service = mock(CoinService.class);
        CoinVO condition = new CoinVO();
        CoinVO coin = new CoinVO();
        coin.setCoinNo("1");
        coin.setCoinYears("2000|2001");
        CoinCtryVO country = new CoinCtryVO();
        country.setCoins(List.of(coin));
        CoinContVO continent = new CoinContVO();
        continent.setCtrys(List.of(country));
        when(service.selectCoinList(condition)).thenReturn(List.of(continent));
        ConcurrentModel model = new ConcurrentModel();

        String view = new CoinController(service).coinList(condition, model);

        assertEquals("coin/coinList", view);
        assertEquals(1, model.getAttribute("totalCtrys"));
        assertEquals(1, model.getAttribute("totalCoins"));
        assertEquals(2, model.getAttribute("totalYears"));
    }
}

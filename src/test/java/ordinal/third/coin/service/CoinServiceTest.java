package ordinal.third.coin.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import ordinal.third.coin.mapper.CodeMapper;
import ordinal.third.coin.vo.CodeVO;
import ordinal.third.coin.mapper.CoinMapper;
import ordinal.third.coin.vo.CoinContVO;
import ordinal.third.coin.vo.CoinVO;
import org.junit.jupiter.api.Test;

class CoinServiceTest {

    @Test
    void groupsCoinsInContinentCodeAndFirstCountryOccurrenceOrder() {
        CoinMapper coinMapper = mock(CoinMapper.class);
        CodeMapper codeMapper = mock(CodeMapper.class);
        when(codeMapper.list()).thenReturn(List.of(code("EU", "유럽"), code("AS", "아시아")));
        CoinVO condition = new CoinVO();
        when(coinMapper.list(condition)).thenReturn(List.of(
            coin("AS", "KR", "대한민국", "1"),
            coin("EU", "FR", "프랑스", "2"),
            coin("EU", "DE", "독일", "3"),
            coin("EU", "FR", "프랑스", "4"),
            coin("XX", "ZZ", "미분류", "5")
        ));

        List<CoinContVO> result = new CoinService(coinMapper, codeMapper).selectCoinList(condition);

        assertEquals(List.of("EU", "AS"), result.stream().map(CoinContVO::getContNo).toList());
        assertEquals(List.of("FR", "DE"),
            result.get(0).getCtrys().stream().map(ctry -> ctry.getCtryNo()).toList());
        assertEquals(List.of("2", "4"),
            result.get(0).getCtrys().get(0).getCoins().stream().map(CoinVO::getCoinNo).toList());
        assertEquals(1, result.get(1).getCoinCount());
    }

    private CodeVO code(String no, String name) {
        CodeVO code = new CodeVO();
        code.setCodeNo(no);
        code.setCodeName(name);
        return code;
    }

    private CoinVO coin(String continent, String country, String countryName, String coinNo) {
        CoinVO coin = new CoinVO();
        coin.setContNo(continent);
        coin.setCtryNo(country);
        coin.setCtryName(countryName);
        coin.setCoinNo(coinNo);
        return coin;
    }
}

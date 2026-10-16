package ordinal.third.coin.service;

import ordinal.third.coin.mapper.CodeMapper;
import ordinal.third.coin.mapper.CoinMapper;
import ordinal.third.coin.vo.CodeVO;
import ordinal.third.coin.vo.CoinContVO;
import ordinal.third.coin.vo.CoinVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@DisplayName("CoinService 대륙→국가→동전 그룹핑")
@ExtendWith(MockitoExtension.class)
class CoinServiceTest {

    @Mock
    private CoinMapper coinMapper;

    @Mock
    private CodeMapper codeMapper;

    @InjectMocks
    private CoinService coinService;

    private CoinVO coin(String contNo, String ctryNo, String ctryName, String coinNo) {
        CoinVO vo = new CoinVO();
        vo.setContNo(contNo);
        vo.setCtryNo(ctryNo);
        vo.setCtryName(ctryName);
        vo.setCoinNo(coinNo);
        return vo;
    }

    @Test
    @DisplayName("대륙 코드에 해당하는 동전만 국가별로 그룹핑한다")
    void selectCoinList_groupsCoinsByContinentAndCountry() {
        CodeVO asia = new CodeVO();
        asia.setCodeNo("01");
        asia.setCodeName("아시아");
        CodeVO europe = new CodeVO();
        europe.setCodeNo("02");
        europe.setCodeName("유럽");
        when(codeMapper.list()).thenReturn(List.of(asia, europe));
        when(coinMapper.list(any())).thenReturn(List.of(
                coin("01", "KR", "한국", "A1"),
                coin("01", "KR", "한국", "A2"),
                coin("01", "JP", "일본", "B1"),
                coin("02", "DE", "독일", "C1"),
                coin("99", "XX", "미등록대륙국가", "D1") // 등록되지 않은 대륙 → 제외
        ));

        List<CoinContVO> result = coinService.selectCoinList(new CoinVO());

        assertThat(result).hasSize(2);

        CoinContVO asiaCont = result.get(0);
        assertThat(asiaCont.getContNo()).isEqualTo("01");
        assertThat(asiaCont.getContName()).isEqualTo("아시아");
        // 국가는 등장 순서를 유지한다 (LinkedHashMap)
        assertThat(asiaCont.getCtrys()).extracting(c -> c.getCtryNo())
                .containsExactly("KR", "JP");
        assertThat(asiaCont.getCtrys().get(0).getCoins())
                .extracting(CoinVO::getCoinNo)
                .containsExactly("A1", "A2");

        CoinContVO europeCont = result.get(1);
        assertThat(europeCont.getCtrys()).hasSize(1);
        assertThat(europeCont.getCtrys().get(0).getCtryName()).isEqualTo("독일");
    }

    @Test
    @DisplayName("대륙 코드는 있지만 해당 동전이 없으면 빈 국가 목록을 반환한다")
    void selectCoinList_returnsEmptyCountryListWhenNoCoins() {
        CodeVO cont = new CodeVO();
        cont.setCodeNo("01");
        cont.setCodeName("아시아");
        when(codeMapper.list()).thenReturn(List.of(cont));
        when(coinMapper.list(any())).thenReturn(List.of());

        List<CoinContVO> result = coinService.selectCoinList(new CoinVO());

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getCtrys()).isEmpty();
        assertThat(result.get(0).getCoinCount()).isZero();
    }
}

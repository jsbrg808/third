package ordinal.third.coin.vo;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CoinVO 연도 문자열 파싱/행 분할 로직")
class CoinVOTest {

    @Test
    @DisplayName("coinYears/coinYear2s를 '|'로 분리해 순서쌍을 만든다")
    void getCoinYearPairs_splitsPipeDelimitedValues() {
        CoinVO vo = new CoinVO();
        vo.setCoinYears("1980|1985|1990");
        vo.setCoinYear2s("1981|1986");

        List<String[]> pairs = vo.getCoinYearPairs();

        assertThat(pairs).hasSize(3);
        assertThat(pairs.get(0)).containsExactly("1980", "1981");
        assertThat(pairs.get(1)).containsExactly("1985", "1986");
        assertThat(pairs.get(2)).containsExactly("1990", ""); // year2s가 없으면 빈 문자열
    }

    @Test
    @DisplayName("coinYears가 null이면 빈 순서쌍 목록을 반환한다")
    void getCoinYearPairs_returnsEmptyWhenNull() {
        CoinVO vo = new CoinVO();

        assertThat(vo.getCoinYearPairs()).isEmpty();
    }

    @Test
    @DisplayName("getYearRowCount는 4개 단위 행 수를 반환하며 최소 1이다")
    void getYearRowCount_chunksPairsByFour() {
        CoinVO none = new CoinVO();
        assertThat(none.getYearRowCount()).isEqualTo(1); // 빈 목록도 최소 1

        CoinVO four = new CoinVO();
        four.setCoinYears("a|b|c|d");
        assertThat(four.getYearRowCount()).isEqualTo(1);

        CoinVO five = new CoinVO();
        five.setCoinYears("a|b|c|d|e");
        assertThat(five.getYearRowCount()).isEqualTo(2);
    }

    @Test
    @DisplayName("getCoinYearRows는 4개씩 잘라 행 목록을 만든다")
    void getCoinYearRows_chunksIntoGroupsOfFour() {
        CoinVO vo = new CoinVO();
        vo.setCoinYears("1|2|3|4|5|6");

        List<List<String[]>> rows = vo.getCoinYearRows();

        assertThat(rows).hasSize(2);
        assertThat(rows.get(0)).hasSize(4);
        assertThat(rows.get(1)).hasSize(2);
    }

    @Test
    @DisplayName("getCoinYearRows는 값이 없어도 빈 행 하나를 반환한다")
    void getCoinYearRows_returnsEmptyRowWhenNoYears() {
        CoinVO vo = new CoinVO();

        List<List<String[]>> rows = vo.getCoinYearRows();

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0)).isEmpty();
    }
}

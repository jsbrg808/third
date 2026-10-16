package ordinal.third.pogo.table.service;

import ordinal.third.pogo.table.mapper.Pogo5TableMapper;
import ordinal.third.pogo.table.mapper.Pogo5deMapper;
import ordinal.third.pogo.vo.Pogo5TableVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("PogoService 테이블 매핑/als 파싱/검색 라우팅/일련번호 갱신 순서")
@ExtendWith(MockitoExtension.class)
class PogoServiceTest {

    @Mock
    private Pogo5TableMapper pogo5TableMapper;

    @Mock
    private Pogo5deMapper pogo5deMapper;

    @InjectMocks
    private PogoService pogoService;

    @ParameterizedTest(name = "[{index}] {0} → {1}")
    @DisplayName("경로 세그먼트(5f/5s/5t)가 실제 테이블명으로 변환되어 매퍼에 전달된다")
    @CsvSource({
            "5f, POGO_5F",
            "5s, POGO_5S",
            "5t, POGO_5T"
    })
    void selectList_mapsPathSegmentToTableName(String tbl, String expectedTableName) {
        when(pogo5TableMapper.list(expectedTableName)).thenReturn(List.of());

        pogoService.selectPogo5TableList(tbl, new Pogo5TableVO());

        verify(pogo5TableMapper).list(expectedTableName);
    }

    @ParameterizedTest
    @ValueSource(strings = {"5a", "5x", "6", ""})
    @DisplayName("알 수 없는 테이블 세그먼트는 IllegalArgumentException 이 발생한다")
    void selectList_rejectsUnknownTableSegment(String tbl) {
        assertThatThrownBy(() -> pogoService.selectPogo5TableList(tbl, new Pogo5TableVO()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(tbl);
    }

    @Test
    @DisplayName("als 포맷 파싱: 이름과 IV가 모두 있는 경우")
    void appendPogo5Table_parsesAlsWithNameAndIv() {
        Pogo5TableVO vo = new Pogo5TableVO();
        vo.setAls("Xm15Rattata 90");

        pogoService.appendPogo5Table("5f", vo);

        ArgumentCaptor<Pogo5TableVO> captor = ArgumentCaptor.forClass(Pogo5TableVO.class);
        verify(pogo5TableMapper).append(eq("POGO_5F"), captor.capture());
        Pogo5TableVO parsed = captor.getValue();
        assertThat(parsed.getGender()).isEqualTo("m");
        assertThat(parsed.getLvl()).isEqualTo("15");
        assertThat(parsed.getName()).isEqualTo("Rattata");
        assertThat(parsed.getIv()).isEqualTo("90");
    }

    @Test
    @DisplayName("als 포맷 파싱: IV가 없으면 100으로 기본값을 설정한다")
    void appendPogo5Table_parsesAlsWithoutIv() {
        Pogo5TableVO vo = new Pogo5TableVO();
        vo.setAls("Xf30Raichu");

        pogoService.appendPogo5Table("5s", vo);

        assertThat(vo.getGender()).isEqualTo("f");
        assertThat(vo.getLvl()).isEqualTo("30");
        assertThat(vo.getName()).isEqualTo("Raichu");
        assertThat(vo.getIv()).isEqualTo("100");
    }

    @Test
    @DisplayName("als가 너무 짧으면 파싱하지 않고 그대로 전달한다")
    void appendPogo5Table_skipsTooShortAls() {
        Pogo5TableVO vo = new Pogo5TableVO();
        vo.setAls("ab");

        pogoService.appendPogo5Table("5t", vo);

        assertThat(vo.getGender()).isNull();
        assertThat(vo.getLvl()).isNull();
        assertThat(vo.getName()).isNull();
        assertThat(vo.getIv()).isNull();
        verify(pogo5TableMapper).append("POGO_5T", vo);
    }

    @Test
    @DisplayName("수정 시에도 als 파싱이 적용된다")
    void updatePogo5Table_parsesAls() {
        Pogo5TableVO vo = new Pogo5TableVO();
        vo.setAls("Xg12Snorlax 82");

        pogoService.updatePogo5Table("5f", vo);

        assertThat(vo.getGender()).isEqualTo("g");
        assertThat(vo.getLvl()).isEqualTo("12");
        assertThat(vo.getName()).isEqualTo("Snorlax");
        assertThat(vo.getIv()).isEqualTo("82");
        verify(pogo5TableMapper).update("POGO_5F", vo);
    }

    @Test
    @DisplayName("삭제 시 일련번호 감소(updateDec)가 삭제(delete) 이후에 같은 트랜잭션 안에서 호출된다")
    void deletePogo5Table_renumbersSequenceAfterDelete() {
        Pogo5TableVO vo = new Pogo5TableVO();

        pogoService.deletePogo5Table("5f", vo);

        InOrder inOrder = inOrder(pogo5TableMapper);
        inOrder.verify(pogo5TableMapper).delete("POGO_5F", vo);
        inOrder.verify(pogo5TableMapper).updateDec("POGO_5F", vo);
    }

    @Test
    @DisplayName("추가 시 일련번호 증가(updateInc)가 insert 이전에 호출된다")
    void insertPogo5Table_renumbersSequenceBeforeInsert() {
        Pogo5TableVO vo = new Pogo5TableVO();
        vo.setAls("Xm10Pikachu");

        pogoService.insertPogo5Table("5t", vo);

        InOrder inOrder = inOrder(pogo5TableMapper);
        inOrder.verify(pogo5TableMapper).updateInc("POGO_5T", vo);
        inOrder.verify(pogo5TableMapper).insert("POGO_5T", vo);
    }

    @Test
    @DisplayName("검색어 y/n은 als 첫 글자 검색으로 라우팅된다")
    void selectList_routesAlsCharSearch() {
        when(pogo5TableMapper.listByAlsChar("POGO_5F", 1, "y")).thenReturn(List.of());

        pogoService.selectPogo5TableList("5f", pogo5TableVO("y"));

        verify(pogo5TableMapper).listByAlsChar("POGO_5F", 1, "y");
        verify(pogo5TableMapper, never()).list(anyString());
    }

    @Test
    @DisplayName("검색어 수컷/암컷/성별불명은 als 두 번째 글자 성별 검색으로 라우팅된다")
    void selectList_routesGenderSearch() {
        when(pogo5TableMapper.listByAlsChar(anyString(), anyInt(), anyString())).thenReturn(List.of());

        pogoService.selectPogo5TableList("5f", pogo5TableVO("수컷"));
        verify(pogo5TableMapper).listByAlsChar("POGO_5F", 2, "m");

        pogoService.selectPogo5TableList("5f", pogo5TableVO("암컷"));
        verify(pogo5TableMapper).listByAlsChar("POGO_5F", 2, "f");

        pogoService.selectPogo5TableList("5f", pogo5TableVO("성별불명"));
        verify(pogo5TableMapper).listByAlsChar("POGO_5F", 2, "g");
    }

    @Test
    @DisplayName("'+' 접두어 검색은 기본 이름(listByBasNm) 검색으로 라우팅되며 접두어를 제거한다")
    void selectList_routesBasNmSearchAndStripsPrefix() {
        Pogo5TableVO vo = pogo5TableVO("+Pikachu");

        pogoService.selectPogo5TableList("5s", vo);

        ArgumentCaptor<Pogo5TableVO> captor = ArgumentCaptor.forClass(Pogo5TableVO.class);
        verify(pogo5TableMapper).listByBasNm(eq("POGO_5S"), captor.capture());
        assertThat(captor.getValue().getSrchNm()).isEqualTo("Pikachu");
    }

    @Test
    @DisplayName("일반 검색어는 이름 검색(listByNm)으로 라우팅된다")
    void selectList_routesNmSearch() {
        Pogo5TableVO vo = pogo5TableVO("Pikachu");

        pogoService.selectPogo5TableList("5t", vo);

        verify(pogo5TableMapper).listByNm("POGO_5T", vo);
    }

    @Test
    @DisplayName("검색어가 공백이면 전체 목록 조회로 라우팅된다")
    void selectList_routesFullListWhenSearchBlank() {
        when(pogo5TableMapper.list("POGO_5F")).thenReturn(List.of());

        pogoService.selectPogo5TableList("5f", pogo5TableVO("   "));

        verify(pogo5TableMapper).list("POGO_5F");
    }

    private Pogo5TableVO pogo5TableVO(String srchNm) {
        Pogo5TableVO vo = new Pogo5TableVO();
        vo.setSrchNm(srchNm);
        return vo;
    }
}

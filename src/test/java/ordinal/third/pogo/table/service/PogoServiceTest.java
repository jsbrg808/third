package ordinal.third.pogo.table.service;

import ordinal.third.pogo.table.mapper.Pogo5TableMapper;
import ordinal.third.pogo.table.mapper.Pogo5deMapper;
import ordinal.third.pogo.vo.Pogo5TableVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.when;
import org.mockito.InOrder;

class PogoServiceTest {

    private Pogo5TableMapper pogo5TableMapper;
    private PogoService pogoService;

    @BeforeEach
    void setUp() {
        pogo5TableMapper = mock(Pogo5TableMapper.class);
        pogoService = new PogoService(pogo5TableMapper, mock(Pogo5deMapper.class));
    }

    static Stream<Arguments> specialSearches() {
        return Stream.of(
                Arguments.of("y", 1, "y"),
                Arguments.of("n", 1, "n"),
                Arguments.of("수컷", 2, "m"),
                Arguments.of("암컷", 2, "f"),
                Arguments.of("성별불명", 2, "g")
        );
    }

    @ParameterizedTest
    @MethodSource("specialSearches")
    void exactSpecialKeywordSearchesTheExpectedAlsCharacter(
            String keyword, int position, String value) {
        Pogo5TableVO vo = searchVo(keyword);
        List<Pogo5TableVO> expected = List.of(new Pogo5TableVO());
        when(pogo5TableMapper.listByAlsChar("POGO_5F", position, value))
                .thenReturn(expected);

        List<Pogo5TableVO> actual = pogoService.selectPogo5TableList("5f", vo);

        assertSame(expected, actual);
        assertEquals(keyword, vo.getSrchNm());
    }

    static Stream<String> nonExactSpecialSearches() {
        return Stream.of("Y", "yabc", "수컷abc", " y", "y ");
    }

    @ParameterizedTest
    @MethodSource("nonExactSpecialSearches")
    void nonExactSpecialKeywordUsesTheExistingNameSearch(String search) {
        Pogo5TableVO vo = searchVo(search);
        List<Pogo5TableVO> expected = List.of(new Pogo5TableVO());
        when(pogo5TableMapper.listByNm("POGO_5F", vo)).thenReturn(expected);

        List<Pogo5TableVO> actual = pogoService.selectPogo5TableList("5f", vo);

        assertSame(expected, actual);
    }

    @Test
    void plusPrefixUsesTheExistingEvolutionFamilySearch() {
        Pogo5TableVO vo = searchVo("+피카");
        List<Pogo5TableVO> expected = List.of(new Pogo5TableVO());
        when(pogo5TableMapper.listByBasNm("POGO_5F", vo)).thenReturn(expected);

        List<Pogo5TableVO> actual = pogoService.selectPogo5TableList("5f", vo);

        assertSame(expected, actual);
        assertEquals("피카", vo.getSrchNm());
    }

    static Stream<String> blankSearches() {
        return Stream.of("", "   ");
    }

    @ParameterizedTest
    @MethodSource("blankSearches")
    void blankSearchUsesTheExistingFullList(String search) {
        Pogo5TableVO vo = searchVo(search);
        List<Pogo5TableVO> expected = List.of(new Pogo5TableVO());
        when(pogo5TableMapper.list("POGO_5F")).thenReturn(expected);

        List<Pogo5TableVO> actual = pogoService.selectPogo5TableList("5f", vo);

        assertSame(expected, actual);
    }

    @Test
    void nullSearchUsesTheExistingFullList() {
        Pogo5TableVO vo = searchVo(null);
        List<Pogo5TableVO> expected = List.of(new Pogo5TableVO());
        when(pogo5TableMapper.list("POGO_5F")).thenReturn(expected);

        List<Pogo5TableVO> actual = pogoService.selectPogo5TableList("5f", vo);

        assertSame(expected, actual);
    }

    @Test
    void deleteCompactsFollowingRowsInOrder() {
        Pogo5TableVO vo = new Pogo5TableVO();
        vo.setSrlNo(3);

        pogoService.deletePogo5Table("5f", vo);

        InOrder inOrder = inOrder(pogo5TableMapper);
        inOrder.verify(pogo5TableMapper).delete("POGO_5F", vo);
        inOrder.verify(pogo5TableMapper).updateDec("POGO_5F", vo);
    }

    @Test
    void insertShiftsFollowingRowsBeforeWritingNewRow() {
        Pogo5TableVO vo = new Pogo5TableVO();
        vo.setSrlNo(3);
        vo.setAls("Xm40피카츄 98");

        pogoService.insertPogo5Table("5s", vo);

        InOrder inOrder = inOrder(pogo5TableMapper);
        inOrder.verify(pogo5TableMapper).updateInc("POGO_5S", vo);
        inOrder.verify(pogo5TableMapper).insert("POGO_5S", vo);
        assertEquals("m", vo.getGender());
        assertEquals("40", vo.getLvl());
        assertEquals("피카츄", vo.getName());
        assertEquals("98", vo.getIv());
    }

    static Stream<Arguments> tableNames() {
        return Stream.of(
                Arguments.of("5f", "POGO_5F"),
                Arguments.of("5s", "POGO_5S"),
                Arguments.of("5t", "POGO_5T")
        );
    }

    @ParameterizedTest
    @MethodSource("tableNames")
    void eachScreenUsesItsWhitelistedTableName(String table, String tableName) {
        Pogo5TableVO vo = searchVo("y");
        List<Pogo5TableVO> expected = List.of(new Pogo5TableVO());
        when(pogo5TableMapper.listByAlsChar(tableName, 1, "y")).thenReturn(expected);

        List<Pogo5TableVO> actual = pogoService.selectPogo5TableList(table, vo);

        assertSame(expected, actual);
    }

    private Pogo5TableVO searchVo(String search) {
        Pogo5TableVO vo = new Pogo5TableVO();
        vo.setSrchNm(search);
        return vo;
    }
}

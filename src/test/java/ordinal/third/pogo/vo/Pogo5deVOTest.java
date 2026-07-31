package ordinal.third.pogo.vo;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class Pogo5deVOTest {

    @Test
    void splitsEachEvoValueIntoMaleFemaleAndGenderlessValues() {
        Pogo5deVO vo = new Pogo5deVO();
        vo.setPogo5fEvo(",1");
        vo.setPogo5sEvo("1");
        vo.setPogo5tEvo("1,,2");

        assertThat(vo.getPogo5fEvoByGender()).containsExactly("", "1", "");
        assertThat(vo.getPogo5sEvoByGender()).containsExactly("1", "", "");
        assertThat(vo.getPogo5tEvoByGender()).containsExactly("1", "", "2");
    }

    @Test
    void returnsThreeEmptyValuesWhenEvoIsNull() {
        Pogo5deVO vo = new Pogo5deVO();

        assertThat(vo.getPogo5fEvoByGender()).containsExactly("", "", "");
    }
}

package ordinal.third.pogo.vo;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class Pogo5yRowTest {

    @Test
    void convertsFlatMapperDtoIntoOrderedMoveSetsAndOwnedSlots() {
        Pogo5yVO source = new Pogo5yVO();
        source.setRankNo(1);
        source.setNo("25");
        source.setDv("L");
        source.setName("피카츄");
        source.setNrmlMove1("전기쇼크");
        source.setNrmlDv1("L");
        source.setSpclMove1("와일드볼트");
        source.setNrmlMove6("볼트체인지");
        source.setSpclMove6("번개");
        source.setFmIv("100");
        source.setFmGndrLvl("m40");
        source.setFmNrmlMove("전기쇼크");
        source.setFmSpclMove("와일드볼트");
        source.setTsIv("98");
        source.setTsGndrLvl("f35");

        Pogo5yRow row = Pogo5yRow.from(source);

        assertEquals(6, row.moveSets().size());
        assertEquals("전기쇼크", row.moveSets().getFirst().normalMove());
        assertEquals("L", row.moveSets().getFirst().normalDivision());
        assertEquals("번개", row.moveSets().getLast().specialMove());
        assertEquals(6, row.ownedSlots().size());
        assertEquals(Pogo5yRow.Slot.FM, row.ownedSlots().getFirst().slot());
        assertEquals("100", row.ownedSlots().getFirst().iv());
        assertEquals(Pogo5yRow.Slot.TS, row.ownedSlots().getLast().slot());
        assertEquals(19, row.ownedSlots().getLast().slot().startColumn());
    }

    @Test
    void matchesOwnedMovesAgainstAnyRecommendedMoveSet() {
        Pogo5yVO source = new Pogo5yVO();
        source.setNrmlMove3("전기쇼크");
        source.setSpclMove3("와일드볼트");
        Pogo5yRow row = Pogo5yRow.from(source);

        assertTrue(row.matchesMoveSet("전기쇼크", "와일드볼트"));
        assertTrue(row.matchesMoveSet(null, null));
        assertFalse(row.matchesMoveSet("전기쇼크", "번개"));
    }
}

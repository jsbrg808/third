package ordinal.third.pogo.excel.service;

import ordinal.third.pogo.excel.mapper.Pogo5yMapper;
import ordinal.third.pogo.vo.Pogo5yCellUpdate;
import ordinal.third.pogo.vo.Pogo5yVO;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class Pogo5yExcelServiceTest {

    @Test
    void trimsAndSavesAnEditableIvCell() {
        Pogo5yMapper mapper = mock(Pogo5yMapper.class);
        Pogo5yCellUpdate update = update(25, " FM ", " iv ", " 98 ");

        new Pogo5yExcelService(mapper).saveCell(update);

        verify(mapper).upsertPokedex4Cell(25, "FM", "iv", "98", 98);
    }

    @Test
    void rejectsUnsupportedSlotsFieldsAndInvalidValues() {
        Pogo5yMapper mapper = mock(Pogo5yMapper.class);
        Pogo5yExcelService service = new Pogo5yExcelService(mapper);

        assertThrows(IllegalArgumentException.class,
            () -> service.saveCell(update(25, "XX", "iv", "98")));
        assertThrows(IllegalArgumentException.class,
            () -> service.saveCell(update(25, "FM", "unknown", "98")));
        assertThrows(IllegalArgumentException.class,
            () -> service.saveCell(update(25, "FM", "iv", "not-a-number")));
        assertThrows(IllegalArgumentException.class,
            () -> service.saveCell(update(25, "FM", "gndr_lvl", "m100")));
    }

    @Test
    void writesMappedMoveSetsAndOwnedSlotsToTheirExistingColumns() throws Exception {
        Pogo5yMapper mapper = mock(Pogo5yMapper.class);
        when(mapper.list()).thenReturn(List.of(sourceRow()));
        Pogo5yExcelService service = new Pogo5yExcelService(mapper);
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        service.write(output);

        try (XSSFWorkbook workbook = new XSSFWorkbook(
                new ByteArrayInputStream(output.toByteArray()))) {
            var sheet = workbook.getSheetAt(0);
            var top = sheet.getRow(0);
            var bottom = sheet.getRow(1);
            assertEquals(1, (int) top.getCell(0).getNumericCellValue());
            assertEquals("25", top.getCell(1).getStringCellValue());
            assertEquals("L", bottom.getCell(1).getStringCellValue());
            assertEquals("피카츄", top.getCell(2).getStringCellValue());
            assertEquals("전기쇼크", top.getCell(3).getStringCellValue());
            assertEquals("와일드볼트", bottom.getCell(3).getStringCellValue());
            assertEquals("볼트체인지", top.getCell(8).getStringCellValue());
            assertEquals("번개", bottom.getCell(8).getStringCellValue());
            assertEquals("100", top.getCell(9).getStringCellValue());
            assertEquals("m40", bottom.getCell(9).getStringCellValue());
            assertEquals("전기쇼크", top.getCell(10).getStringCellValue());
            assertEquals("98", top.getCell(19).getStringCellValue());
            assertEquals("번개", bottom.getCell(20).getStringCellValue());
            assertTrue(workbook.getFontAt(top.getCell(3).getCellStyle().getFontIndex())
                    .getStrikeout());
        }
    }

    private Pogo5yVO sourceRow() {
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
        source.setTsNrmlMove("볼트체인지");
        source.setTsSpclMove("번개");
        return source;
    }

    private Pogo5yCellUpdate update(Integer no, String dv, String field, String value) {
        Pogo5yCellUpdate update = new Pogo5yCellUpdate();
        update.setNo(no);
        update.setDv(dv);
        update.setField(field);
        update.setValue(value);
        return update;
    }
}

package ordinal.third.pogo.excel.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;
import ordinal.third.pogo.excel.mapper.Pogo5pcMapper;
import ordinal.third.pogo.vo.Pogo5pcVO;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

class Pogo5pcExcelServiceTest {

    @Test
    void writesAnEmptyWorkbookWithoutSummaryLevelRows() throws Exception {
        Pogo5pcMapper mapper = mock(Pogo5pcMapper.class);
        when(mapper.list()).thenReturn(List.of());
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        new Pogo5pcExcelService(mapper).write(output);

        try (XSSFWorkbook workbook = new XSSFWorkbook(
            new ByteArrayInputStream(output.toByteArray()))) {
            Sheet sheet = workbook.getSheetAt(0);
            assertEquals(3, sheet.getLastRowNum());
            assertEquals(0, (int) sheet.getRow(1).getCell(4).getNumericCellValue());
            assertEquals(true, sheet.isColumnHidden(4));
            assertEquals(true, sheet.isColumnHidden(17));
            assertEquals(true, sheet.isColumnHidden(30));
        }
    }

    @Test
    void continuesLevelCountsInTheNextSummaryRowPairWhenColumnsAreFull() throws Exception {
        Pogo5pcMapper mapper = mock(Pogo5pcMapper.class);
        when(mapper.list()).thenReturn(List.of(
            pokemon("special-40", "M", "m40"),
            pokemon("normal-40", "", "m40"),
            pokemon("special-30", "M", "m30"),
            pokemon("normal-30", "", "m30"),
            pokemon("special-20", "M", "m20")
        ));
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        new Pogo5pcExcelService(mapper).write(output);

        try (XSSFWorkbook workbook = new XSSFWorkbook(
            new ByteArrayInputStream(output.toByteArray()))) {
            Sheet sheet = workbook.getSheetAt(0);
            assertEquals("?40", sheet.getRow(7).getCell(4).getStringCellValue());
            assertEquals("?30", sheet.getRow(7).getCell(14).getStringCellValue());
            assertEquals("?20", sheet.getRow(7).getCell(15).getStringCellValue());
            assertEquals("40", sheet.getRow(7).getCell(16).getStringCellValue());
            assertEquals("30", sheet.getRow(9).getCell(4).getStringCellValue());
            assertEquals(1, (int) sheet.getRow(10).getCell(4).getNumericCellValue());
        }
    }

    @Test
    void summaryLevelCountsAreSortedByTypeThenLevel() throws Exception {
        Pogo5pcMapper mapper = mock(Pogo5pcMapper.class);
        when(mapper.list()).thenReturn(List.of(
            pokemon("special-30", "M", "m30"),
            pokemon("normal-40", "", "m40"),
            pokemon("special-40", "L", "m40"),
            pokemon("normal-30", "", "m30")
        ));

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        new Pogo5pcExcelService(mapper).write(output);

        try (XSSFWorkbook workbook = new XSSFWorkbook(
            new ByteArrayInputStream(output.toByteArray()))) {
            Sheet sheet = workbook.getSheetAt(0);
            Row labelRow = sheet.getRow(6);
            Row countRow = sheet.getRow(7);

            assertEquals("?40", labelRow.getCell(4).getStringCellValue());
            assertEquals("?30", labelRow.getCell(14).getStringCellValue());
            assertEquals("40", labelRow.getCell(15).getStringCellValue());
            assertEquals("30", labelRow.getCell(16).getStringCellValue());
            assertEquals(1, (int) countRow.getCell(4).getNumericCellValue());
            assertEquals(1, (int) countRow.getCell(14).getNumericCellValue());
            assertEquals(1, (int) countRow.getCell(15).getNumericCellValue());
            assertEquals(1, (int) countRow.getCell(16).getNumericCellValue());
        }
    }

    @Test
    void levelsBelowTenAreDisplayedWithLeadingZero() throws Exception {
        Pogo5pcMapper mapper = mock(Pogo5pcMapper.class);
        when(mapper.list()).thenReturn(List.of(
            pokemon("special-9", "M", "g9"),
            pokemon("normal-9", "", "g9")
        ));

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        new Pogo5pcExcelService(mapper).write(output);

        try (XSSFWorkbook workbook = new XSSFWorkbook(
            new ByteArrayInputStream(output.toByteArray()))) {
            Sheet sheet = workbook.getSheetAt(0);

            assertEquals("g09", sheet.getRow(0).getCell(4).getStringCellValue());
            assertEquals("g09", sheet.getRow(1).getCell(4).getStringCellValue());
            assertEquals("?09", sheet.getRow(4).getCell(4).getStringCellValue());
            assertEquals("09", sheet.getRow(4).getCell(14).getStringCellValue());
        }
    }

    private Pogo5pcVO pokemon(String name, String type, String level) {
        Pogo5pcVO pokemon = new Pogo5pcVO();
        pokemon.setName(name);
        pokemon.setDv(type);
        pokemon.setPogo5fPow(level);
        pokemon.setPogo5fCat("\t\t");
        pokemon.setPogo5sPow("");
        pokemon.setPogo5sCat("\t\t");
        pokemon.setPogo5tPow("");
        pokemon.setPogo5tCat("\t\t");
        return pokemon;
    }
}

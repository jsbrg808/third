package ordinal.third.pogo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import ordinal.third.pogo.vo.PogoExcelPreview;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

class PogoExcelPreviewBuilderTest {

    @Test
    void keepsExactVisibleExcelColumnWidthsAndTheirTotal() throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            var sheet = workbook.createSheet("Sheet1");
            sheet.createRow(0).createCell(2).setCellValue("value");
            sheet.setColumnWidth(0, 20 * 32);
            sheet.setColumnWidth(1, 36 * 32);
            sheet.setColumnWidth(2, 111 * 32);
            sheet.setColumnHidden(1, true);

            int firstWidth = Math.round(sheet.getColumnWidthInPixels(0));
            int thirdWidth = Math.round(sheet.getColumnWidthInPixels(2));

            PogoExcelPreview preview = PogoExcelPreviewBuilder.build(
                "preview", "/download", workbook);

            assertEquals(List.of(firstWidth, thirdWidth), preview.getColumnWidths());
            assertEquals(firstWidth + thirdWidth, preview.getTableWidth());
        }
    }
}

package ordinal.third.pogo.excel.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import ordinal.third.pogo.vo.PogoExcelPreview;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.junit.jupiter.api.Test;

class PogoExcelPreviewBuilderTest {

    @Test
    void preservesMergedCellsAndEditorMetadataAcrossVisibleColumns() throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            var sheet = workbook.createSheet("Sheet1");
            sheet.createRow(0).createCell(0).setCellValue("merged");
            sheet.getRow(0).createCell(1);
            sheet.createRow(1).createCell(0).setCellValue("editable");
            sheet.getRow(1).createCell(1);
            sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, 1));

            PogoExcelPreview preview = PogoExcelPreviewBuilder.build(
                "preview", "/download", workbook,
                (unused, row, col) -> row == 1 && col == 0
                    ? new PogoExcelPreviewBuilder.CellEditor(
                        true, "/save", "25", "FM", "iv")
                    : PogoExcelPreviewBuilder.CellEditorResolver.NONE);

            var merged = preview.getRows().get(0).getCells().get(0);
            assertEquals(2, merged.getColSpan());
            assertEquals("merged", merged.getValue());
            var editable = preview.getRows().get(1).getCells().get(0);
            assertTrue(editable.isEditable());
            assertEquals("/save", editable.getSavePath());
            assertEquals("25", editable.getNo());
            assertFalse(preview.getRows().get(1).getCells().get(1).isEditable());
        }
    }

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

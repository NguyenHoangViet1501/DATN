package com.leadsgen.accounting.salereport.parse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.multipart.MultipartFile;

@ExtendWith(MockitoExtension.class)
class PackageIdExtractorTest {

  @Mock private MultipartFile file;

  @Test
  void extract_readsPackageIdsFromAllSheets() throws IOException {
    byte[] xlsx;
    try (Workbook wb = new XSSFWorkbook();
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      Sheet invSheet = wb.createSheet("Invoice");
      Row h1 = invSheet.createRow(0);
      h1.createCell(0).setCellValue("PackageID");
      Row d1 = invSheet.createRow(1);
      d1.createCell(0).setCellValue("PKG_INV_1");

      Sheet refSheet = wb.createSheet("Refund");
      Row h2 = refSheet.createRow(0);
      h2.createCell(0).setCellValue("PackageID");
      Row d2 = refSheet.createRow(1);
      d2.createCell(0).setCellValue("PKG_REF_1");

      wb.write(out);
      xlsx = out.toByteArray();
    }

    when(file.isEmpty()).thenReturn(false);
    when(file.getOriginalFilename()).thenReturn("TSC w29-26.xlsx");
    when(file.getBytes()).thenReturn(xlsx);

    List<String> packageIds = PackageIdExtractor.extract(file);

    assertThat(packageIds).containsExactly("PKG_INV_1", "PKG_REF_1");
  }
}

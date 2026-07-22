package com.leadsgen.accounting.salereport;

import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;

/** Ghi {@link SaleReportRawData} ra CSV UTF-8 có BOM (Excel tiếng Việt), record separator CRLF. */
public final class SaleReportCsvWriter {

  private SaleReportCsvWriter() {}

  public static byte[] write(SaleReportRawData data) {
    StringWriter sw = new StringWriter();
    sw.write('﻿'); // BOM UTF-8
    CSVFormat fmt = CSVFormat.DEFAULT.builder().setRecordSeparator("\r\n").build();
    try (CSVPrinter csv = new CSVPrinter(sw, fmt)) {
      csv.printRecord(data.headers());
      for (String[] row : data.rows()) {
        csv.printRecord((Object[]) row);
      }
    } catch (IOException e) {
      throw new UncheckedIOException("Không tạo được CSV Sale report.", e);
    }
    return sw.toString().getBytes(StandardCharsets.UTF_8);
  }
}

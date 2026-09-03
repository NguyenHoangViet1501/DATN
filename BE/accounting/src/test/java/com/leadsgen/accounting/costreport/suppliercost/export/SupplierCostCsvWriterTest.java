package com.leadsgen.accounting.costreport.suppliercost.export;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostRecord;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierReconStatus;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.junit.jupiter.api.Test;

/**
 * CSV xuất ra phải KHỚP bảng trên FE: 1 dòng/line-item, cùng thứ tự cột, cột theo package chỉ ghi ở
 * dòng ĐẦU của package.
 */
class SupplierCostCsvWriterTest {

  @Test
  void write_repeatsLineColumns_butPackageColumnsOnlyOnFirstRow() {
    List<CSVRecord> rows =
        parse(
            SupplierCostCsvWriter.write(
                List.of(
                    record("ORD-1", "PKG-1", "SKU-A", new BigDecimal("1.50")),
                    record("ORD-1", "PKG-1", "SKU-B", new BigDecimal("2.50")))));

    assertThat(rows).hasSize(2);
    // Cột theo DÒNG (SUP_COST) ghi ở cả 2 dòng...
    assertThat(rows.get(0).get("SUP_COST")).isEqualTo("1.50");
    assertThat(rows.get(1).get("SUP_COST")).isEqualTo("2.50");
    // ...còn cột theo PACKAGE chỉ ghi ở dòng đầu (dòng sau để trống như FE gộp ô).
    assertThat(rows.get(0).get("Tổng package")).isEqualTo("9.00");
    assertThat(rows.get(1).get("Tổng package")).isEmpty();
    assertThat(rows.get(0).get("Trạng thái")).isEqualTo("Lệch");
    assertThat(rows.get(1).get("Trạng thái")).isEmpty();
  }

  @Test
  void write_startsPackageColumnsAgainOnNewPackage() {
    List<CSVRecord> rows =
        parse(
            SupplierCostCsvWriter.write(
                List.of(
                    record("ORD-1", "PKG-1", "SKU-A", new BigDecimal("1.50")),
                    record("ORD-1", "PKG-2", "SKU-A", new BigDecimal("1.50")))));

    assertThat(rows.get(1).get("PACKAGE_ID")).isEqualTo("PKG-2");
    assertThat(rows.get(1).get("Tổng package")).isEqualTo("9.00");
  }

  @Test
  void write_leavesNullMoneyEmpty_soExcelStillSeesNumberColumns() {
    SupplierCostRecord noWorkshopNumbers =
        base("ORD-1", "PKG-1", "SKU-A").selfBase(null).totalAmount(null).build();

    List<CSVRecord> rows = parse(SupplierCostCsvWriter.write(List.of(noWorkshopNumbers)));

    assertThat(rows.get(0).get("SUP_COST")).isEmpty();
    assertThat(rows.get(0).get("Tổng theo xưởng")).isEmpty();
  }

  @Test
  void write_sumsSideColumns_likeTheTable() {
    List<CSVRecord> rows =
        parse(
            SupplierCostCsvWriter.write(
                List.of(
                    base("ORD-1", "PKG-1", "SKU-A")
                        .sideFront(2)
                        .sideBack(1)
                        .sideOther(3)
                        .build())));

    assertThat(rows.get(0).get("Side")).isEqualTo("6");
    assertThat(rows.get(0).get("Front")).isEqualTo("2");
  }

  @Test
  void contentDisposition_namesFileByFilterAndReconName() {
    assertThat(
            SupplierCostCsvWriter.contentDisposition(SupplierReconStatus.MISMATCH, "TSC w32.csv"))
        .contains("filename=\"doi-soat-gia-von-tu-tinh-lech-TSC w32.csv\"");
    assertThat(SupplierCostCsvWriter.contentDisposition(null, "TSC w32.csv"))
        .contains("filename=\"doi-soat-gia-von-tu-tinh-tat-ca-TSC w32.csv\"");
    assertThat(
            SupplierCostCsvWriter.contentDisposition(
                SupplierReconStatus.MISSING_PRICE, "TSC w32.csv"))
        .contains("filename=\"doi-soat-gia-von-tu-tinh-thieu-gia-TSC w32.csv\"");
  }

  private static SupplierCostRecord record(
      String orderId, String packageId, String sku, BigDecimal selfBase) {
    return base(orderId, packageId, sku).selfBase(selfBase).build();
  }

  /** Dòng mẫu đủ các cột hay dùng trong assert; test nào cần thì override tiếp. */
  private static SupplierCostRecord.SupplierCostRecordBuilder base(
      String orderId, String packageId, String sku) {
    return SupplierCostRecord.builder()
        .orderId(orderId)
        .packageId(packageId)
        .sku(sku)
        .ffSku("FF-" + sku)
        .state("processed")
        .qty(1)
        .paymentDate(LocalDateTime.of(2026, 8, 1, 10, 0))
        .selfBase(new BigDecimal("1.50"))
        .pkgSelfTotal(new BigDecimal("9.00"))
        .totalAmount(new BigDecimal("10.00"))
        .totalDiff(new BigDecimal("-1.00"))
        .invoiceNo("INV-1")
        .reconStatus(SupplierReconStatus.MISMATCH);
  }

  private static List<CSVRecord> parse(byte[] csv) {
    // Bỏ BOM trước khi parse, không thì header đầu tiên dính ký tự BOM.
    String text = new String(csv, StandardCharsets.UTF_8).replace("﻿", "");
    try (CSVParser parser =
        CSVParser.parse(new StringReader(text), CSVFormat.DEFAULT.builder().setHeader().build())) {
      return parser.getRecords();
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }
}

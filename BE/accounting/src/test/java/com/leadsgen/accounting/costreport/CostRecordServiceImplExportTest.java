package com.leadsgen.accounting.costreport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.costreport.domain.CostRecord;
import com.leadsgen.accounting.costreport.domain.ReconStatus;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;

/**
 * File CSV xuất ra phải KHỚP bảng trên FE: 1 dòng/line-item, cùng thứ tự cột, cột theo package chỉ
 * ghi ở dòng đầu.
 */
@ExtendWith(MockitoExtension.class)
class CostRecordServiceImplExportTest {

  @Mock private CostRecordRepository recordRepository;
  @Mock private CostRecordNoteRepository noteRepository;

  @InjectMocks private CostRecordServiceImpl service;

  private final UUID jobId = UUID.randomUUID();

  /** 1 package (PKG1) gồm 2 line-item + 1 package khác (PKG2) 1 line-item. */
  private static List<CostRecord> twoItemPackageAndOne() {
    CostRecord a = lineItem("O1", "PKG1", "BG-A", "SUP-A", 2, 3);
    a.setPaymentDate(LocalDateTime.of(2026, 7, 4, 9, 30));
    // Số THEO PACKAGE — recomputePackages gán y nhau lên mọi dòng của package.
    a.setPkgBaseCms(new BigDecimal("20.00"));
    a.setBaseCost(new BigDecimal("19.00"));
    a.setBaseDiff(new BigDecimal("1.00"));
    a.setTotalCms(new BigDecimal("20.00"));
    a.setTotalAmount(new BigDecimal("19.00"));
    a.setTotalDiff(new BigDecimal("1.00"));
    a.setCountry("United States");
    a.setPartner("TSC");
    a.setInvoiceNo("INV-1");
    a.setReconStatus(ReconStatus.MISMATCH);

    CostRecord b = lineItem("O1", "PKG1", "BG-B", "SUP-B", 1, 1);
    b.setPaymentDate(LocalDateTime.of(2026, 7, 4, 9, 30));
    b.setPkgBaseCms(a.getPkgBaseCms());
    b.setBaseCost(a.getBaseCost());
    b.setBaseDiff(a.getBaseDiff());
    b.setTotalCms(a.getTotalCms());
    b.setTotalAmount(a.getTotalAmount());
    b.setTotalDiff(a.getTotalDiff());
    b.setCountry(a.getCountry());
    b.setPartner(a.getPartner());
    b.setInvoiceNo(a.getInvoiceNo());
    b.setReconStatus(a.getReconStatus());

    CostRecord c = lineItem("O2", "PKG2", "BG-C", "SUP-C", 5, 2);
    c.setReconStatus(ReconStatus.NO_INFO);
    return List.of(a, b, c);
  }

  private static CostRecord lineItem(
      String orderId, String pkg, String bgSku, String supSku, int quantity, int side) {
    CostRecord r = new CostRecord();
    r.setOrderId(orderId);
    r.setPackageId(pkg);
    r.setBurgerSku(bgSku);
    r.setSupSku(supSku);
    r.setState("shipped");
    r.setQuantity(quantity);
    r.setSide(side);
    r.setFront(1);
    r.setBack(0);
    r.setSupCost(new BigDecimal("10.00"));
    return r;
  }

  private List<CSVRecord> exportRows() throws Exception {
    Page<CostRecord> page = new PageImpl<>(twoItemPackageAndOne());
    when(recordRepository.findByImportJobId(
            any(), any(), any(), any(), any(), any(), any(), any(), anyInt(), any()))
        .thenReturn(page);
    when(noteRepository.findByJobId(jobId)).thenReturn(List.of());

    byte[] csv = service.exportCsv(jobId, null, null, null, null, null, null, null);
    String text = new String(csv, StandardCharsets.UTF_8).replace("﻿", "");
    try (CSVParser parser =
        CSVParser.parse(new StringReader(text), CSVFormat.DEFAULT.builder().build())) {
      return parser.getRecords();
    }
  }

  @Test
  void exportCsv_hasOneRowPerLineItemWithFeColumnOrder() throws Exception {
    List<CSVRecord> rows = exportRows();

    // 1 header + 3 line-item (KHÔNG gộp về 1 dòng/package như trước).
    assertThat(rows).hasSize(4);
    assertThat(rows.get(0).size()).isEqualTo(38);
    assertThat(rows.get(0).get(0)).isEqualTo("Payment date");
    // Accepted date (ngày duyệt đơn) nằm NGAY SAU Payment date, khớp thứ tự cột trên FE.
    assertThat(rows.get(0).get(1)).isEqualTo("Accepted date");
    // Status (trạng thái đơn của report) nằm NGAY TRƯỚC Quantity, khớp thứ tự cột trên FE.
    assertThat(rows.get(0).get(6)).isEqualTo("Status");
    assertThat(rows.get(0).get(7)).isEqualTo("Quantity");
    assertThat(rows.get(0).get(11)).isEqualTo("Other sides");
    assertThat(rows.get(0).get(37)).isEqualTo("Ghi chú");
  }

  @Test
  void exportCsv_writesLineLevelColumnsOnEveryRow() throws Exception {
    List<CSVRecord> rows = exportRows();

    // Dòng 2 của PKG1: khóa + Status + 5 số đếm + SUP_COST vẫn ghi đủ (giống FE).
    CSVRecord second = rows.get(2);
    assertThat(second.get(0)).isEqualTo("04/07/2026");
    assertThat(second.get(4)).isEqualTo("BG-B");
    assertThat(second.get(6)).isEqualTo("shipped"); // Status: theo dòng, KHÔNG chỉ dòng đầu package
    assertThat(second.get(7)).isEqualTo("1"); // Quantity
    assertThat(second.get(8)).isEqualTo("1"); // Side
    assertThat(second.get(11)).isEmpty(); // Other sides để trống → ô rỗng
    assertThat(second.get(16)).isEqualTo("10.00"); // SUP_COST (CMS)
  }

  @Test
  void exportCsv_writesPackageColumnsOnlyOnFirstRowOfPackage() throws Exception {
    List<CSVRecord> rows = exportRows();

    CSVRecord first = rows.get(1);
    CSVRecord second = rows.get(2);
    // Dòng ĐẦU của package: có số theo package.
    assertThat(first.get(12)).isEqualTo("United States"); // Country
    assertThat(first.get(15)).isEqualTo("TSC"); // Partner
    assertThat(first.get(17)).isEqualTo("20.00"); // Tổng base/pkg
    assertThat(first.get(34)).isEqualTo("1.00"); // Chênh lệch tổng
    assertThat(first.get(35)).isEqualTo("INV-1");
    assertThat(first.get(36)).isEqualTo("Lệch");
    // Dòng SAU của cùng package: các cột theo package để TRỐNG (FE cũng để trống).
    assertThat(second.get(12)).isEmpty();
    assertThat(second.get(15)).isEmpty();
    assertThat(second.get(17)).isEmpty();
    assertThat(second.get(34)).isEmpty();
    assertThat(second.get(35)).isEmpty();
    assertThat(second.get(36)).isEmpty();
    // Package KHÁC → lại là dòng đầu nên ghi đủ.
    assertThat(rows.get(3).get(36)).isEqualTo("Không có thông tin");
  }
}

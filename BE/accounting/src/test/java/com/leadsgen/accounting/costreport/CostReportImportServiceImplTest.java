package com.leadsgen.accounting.costreport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.costreport.domain.CostRecord;
import com.leadsgen.accounting.costreport.domain.CostRecordNote;
import com.leadsgen.accounting.costreport.domain.ReconStatus;
import com.leadsgen.accounting.costreport.dto.CostImportSummary;
import com.leadsgen.accounting.costreport.exception.CostReportImportException;
import com.leadsgen.accounting.costreport.parse.CostReportParser;
import com.leadsgen.accounting.costreport.parse.WorkshopCostParser;
import jakarta.persistence.EntityManager;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

/**
 * Đối soát phí ship theo bên trả ship: bên CMS chỉ lấy khi paid-by rỗng/PARTNER, còn bên XƯỞNG thì
 * LUÔN lấy — cột paid-by do hệ thống mình fill nên fill sai phải lộ ra ở chênh lệch.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CostReportImportServiceImplTest {

  @Mock private CostRecordRepository recordRepository;
  @Mock private CostRecordNoteRepository noteRepository;
  @Mock private CostSupplementRecorder supplementRecorder;
  @Mock private EntityManager entityManager;
  @Mock private PlatformTransactionManager transactionManager;

  private static final UUID JOB_ID = UUID.randomUUID();

  private final UUID jobId = JOB_ID;

  private CostReportImportServiceImpl service() {
    return new CostReportImportServiceImpl(
        new CostReportParser(),
        new WorkshopCostParser(),
        recordRepository,
        noteRepository,
        supplementRecorder,
        entityManager,
        transactionManager);
  }

  /** 1 dòng CMS của 1 package: base 10, ship 2 — {@code countShip} = có tính ship bên CMS. */
  private static CostRecord cmsRecord(String packageId, boolean countShip) {
    CostRecord r = new CostRecord();
    r.setOrderId("O1");
    r.setPackageId(packageId);
    r.setBurgerSku("BSKU1");
    r.setSupSku("SSKU1");
    r.setShippingSeq("");
    r.setSupCost(new BigDecimal("10.00"));
    r.setSupShippingFee(new BigDecimal("2.00"));
    r.setCountShippingFee(countShip);
    return r;
  }

  private static byte[] workshopCsv(String shippingFee, String totalAmount) {
    String csv =
        "PackageID,Base cost,Shipping fee,Total amount,Partner,Invoice no.\n"
            + "PKG1,10.00,%s,%s,TSC,INV-1\n".formatted(shippingFee, totalAmount);
    return csv.getBytes(StandardCharsets.UTF_8);
  }

  /** File xưởng CHỈ ghi tổng: 4 cột base/ship/label/tax để trống. */
  private static byte[] workshopTotalOnlyCsv(String totalAmount) {
    String csv =
        "PackageID,Base cost,Shipping fee,Label fee,Tax,Total amount,Partner,Invoice no.\n"
            + "PKG1,,,,,%s,TSC,INV-1\n".formatted(totalAmount);
    return csv.getBytes(StandardCharsets.UTF_8);
  }

  @Test
  void applyWorkshopCosts_nonPartnerButInvoiceHasShip_countsWorkshopShipIntoDiff() {
    List<CostRecord> records = List.of(cmsRecord("PKG1", false));
    when(recordRepository.findByImportJobId(jobId)).thenReturn(records);

    service().applyWorkshopCosts(jobId, workshopCsv("3.00", "13.00"), "xuong.csv");

    CostRecord r = records.get(0);
    // Ship bên CMS KHÔNG lấy (paid-by không phải PARTNER) → cột CMS trống.
    assertThat(r.getPkgShipCms()).isNull();
    // Nhưng xưởng vẫn báo ship 3.00 → chênh lệch ship = 0 − 3.00, KHÔNG được bỏ qua.
    assertThat(r.getShipDiff()).isEqualByComparingTo("-3.00");
    // Tổng CMS = base 10 (không ship); tổng xưởng = 13.00 nguyên vẹn → chênh lệch tổng = −3.00,
    // đúng bằng phần ship của xưởng.
    assertThat(r.getTotalCms()).isEqualByComparingTo("10.00");
    assertThat(r.getTotalDiff()).isEqualByComparingTo("-3.00");
    assertThat(r.getBaseDiff()).isEqualByComparingTo("0.00");
    assertThat(r.getReconStatus()).isEqualTo(ReconStatus.MISMATCH);
  }

  /**
   * File xưởng 2 sheet: Invoice có PKG1 (10.00) và Refund cũng có PKG1 (5.00) — đã trả rồi hoàn.
   */
  private static byte[] workshopPaidAndRefundedXlsx() throws IOException {
    try (Workbook wb = new XSSFWorkbook();
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      writeWorkshopSheet(wb.createSheet("Invoice"), "10.00", "INV-1");
      writeWorkshopSheet(wb.createSheet("Refund"), "5.00", null);
      wb.write(out);
      return out.toByteArray();
    }
  }

  private static void writeWorkshopSheet(Sheet sheet, String amount, String invoiceNo) {
    Row header = sheet.createRow(0);
    header.createCell(0).setCellValue("PackageID");
    header.createCell(1).setCellValue("Base cost");
    header.createCell(2).setCellValue("Total amount");
    header.createCell(3).setCellValue("Invoice no.");
    Row data = sheet.createRow(1);
    data.createCell(0).setCellValue("PKG1");
    data.createCell(1).setCellValue(Double.parseDouble(amount));
    data.createCell(2).setCellValue(Double.parseDouble(amount));
    if (invoiceNo != null) {
      data.createCell(3).setCellValue(invoiceNo);
    }
  }

  @Test
  void applyWorkshopCosts_packageInInvoiceAndRefundSheets_skipsReconAndNotes() throws IOException {
    // CMS 12.00 vs số xưởng bên Invoice 10.00 → bình thường là LỆCH. Nhưng package đã trả rồi được
    // hoàn nên không cần soi nữa: 5 chênh lệch = 0, trạng thái KHỚP, ghi chú "đã trả và refund".
    CostRecord record = cmsRecord("PKG1", true);
    List<CostRecord> records = List.of(record);
    when(recordRepository.findByImportJobId(jobId)).thenReturn(records);
    when(noteRepository.findByJobIdAndOrderIdAndPackageId(jobId, "O1", "PKG1"))
        .thenReturn(Optional.empty());

    service().applyWorkshopCosts(jobId, workshopPaidAndRefundedXlsx(), "xuong.xlsx");

    assertThat(record.isPaidAndRefunded()).isTrue();
    // Số xưởng CHỈ lấy bên Invoice (không thành 15.00) để kế toán còn đối chiếu số đã trả.
    assertThat(record.getTotalAmount()).isEqualByComparingTo("10.00");
    // Nhưng tiền hoàn bên sheet Refund vẫn phải được LƯU, không thì tab "Tổng hợp invoice" mất số
    // để
    // trừ ra khỏi amount due.
    assertThat(record.getRefundTotalAmount()).isEqualByComparingTo("5.00");
    assertThat(record.getBaseDiff()).isEqualByComparingTo("0");
    assertThat(record.getShipDiff()).isEqualByComparingTo("0");
    assertThat(record.getLabelDiff()).isEqualByComparingTo("0");
    assertThat(record.getTaxDiff()).isEqualByComparingTo("0");
    assertThat(record.getTotalDiff()).isEqualByComparingTo("0");
    assertThat(record.getReconStatus()).isEqualTo(ReconStatus.MATCHED);
    ArgumentCaptor<CostRecordNote> note = ArgumentCaptor.forClass(CostRecordNote.class);
    verify(noteRepository).save(note.capture());
    assertThat(note.getValue().getNote()).isEqualTo("đã trả và refund");
  }

  @Test
  void applyWorkshopCosts_nonPartnerAndInvoiceHasNoShip_leavesShipDiffEmpty() {
    List<CostRecord> records = List.of(cmsRecord("PKG1", false));
    when(recordRepository.findByImportJobId(jobId)).thenReturn(records);

    service().applyWorkshopCosts(jobId, workshopCsv("", "10.00"), "xuong.csv");

    CostRecord r = records.get(0);
    // Cả hai phía đều không có ship → không có gì để đối soát, để trống (FE hiện "—").
    assertThat(r.getPkgShipCms()).isNull();
    assertThat(r.getShipDiff()).isNull();
    assertThat(r.getTotalDiff()).isEqualByComparingTo("0.00");
    assertThat(r.getReconStatus()).isEqualTo(ReconStatus.MATCHED);
  }

  @Test
  void applyWorkshopCosts_packageOnlyInWorkshopFile_isStillShownWithEmptyCmsSide() {
    // File xưởng thừa PKG9 (report không có). Trước đây bị bỏ qua hoàn toàn → kế toán không thấy.
    List<CostRecord> records = new ArrayList<>(List.of(cmsRecord("PKG1", true)));
    when(recordRepository.findByImportJobId(jobId)).thenReturn(records);
    String csv =
        "PackageID,Base cost,Shipping fee,Total amount,Partner,Invoice no.\n"
            + "PKG1,10.00,2.00,12.00,TSC,INV-1\n"
            + "PKG9,7.50,0.50,8.00,GM,INV-9\n";

    service().applyWorkshopCosts(jobId, csv.getBytes(StandardCharsets.UTF_8), "xuong.csv");

    ArgumentCaptor<List<CostRecord>> saved = ArgumentCaptor.forClass(List.class);
    verify(recordRepository).saveAll(saved.capture());
    CostRecord orphan =
        saved.getValue().stream()
            .filter(r -> "PKG9".equals(r.getPackageId()))
            .findFirst()
            .orElseThrow();
    // Số XƯỞNG giữ nguyên như lúc import.
    assertThat(orphan.getBaseCost()).isEqualByComparingTo("7.50");
    assertThat(orphan.getShippingFee()).isEqualByComparingTo("0.50");
    assertThat(orphan.getTotalAmount()).isEqualByComparingTo("8.00");
    assertThat(orphan.getPartner()).isEqualTo("GM");
    assertThat(orphan.getInvoiceNo()).isEqualTo("INV-9");
    // Phần CMS + chênh lệch để TRỐNG, trạng thái "chưa có thông tin".
    assertThat(orphan.getPkgBaseCms()).isNull();
    assertThat(orphan.getTotalCms()).isNull();
    assertThat(orphan.getBaseDiff()).isNull();
    assertThat(orphan.getShipDiff()).isNull();
    assertThat(orphan.getTotalDiff()).isNull();
    assertThat(orphan.getReconStatus()).isEqualTo(ReconStatus.NO_INFO);
    // Không đụng vào package khớp bình thường.
    assertThat(records.get(0).getReconStatus()).isEqualTo(ReconStatus.MATCHED);
  }

  @Test
  void applyWorkshopCosts_reapplyingSameFile_doesNotDuplicateWorkshopOnlyRow() {
    // Dòng chỉ-có-ở-xưởng của lần áp trước (đã lưu, có id) phải được CẬP NHẬT, không tạo thêm.
    CostRecord existingOrphan = new CostRecord();
    existingOrphan.setOrderId("");
    existingOrphan.setPackageId("PKG9");
    existingOrphan.setBurgerSku("");
    existingOrphan.setSupSku("");
    existingOrphan.setShippingSeq("");
    existingOrphan.setBaseCost(new BigDecimal("1.00"));
    List<CostRecord> records = new ArrayList<>(List.of(existingOrphan));
    when(recordRepository.findByImportJobId(jobId)).thenReturn(records);
    String csv =
        "PackageID,Base cost,Total amount,Partner,Invoice no.\n" + "PKG9,7.50,7.50,GM,INV-9\n";

    service().applyWorkshopCosts(jobId, csv.getBytes(StandardCharsets.UTF_8), "xuong.csv");

    ArgumentCaptor<List<CostRecord>> saved = ArgumentCaptor.forClass(List.class);
    verify(recordRepository).saveAll(saved.capture());
    assertThat(saved.getValue()).hasSize(1);
    assertThat(saved.getValue().get(0).getBaseCost()).isEqualByComparingTo("7.50");
    assertThat(saved.getValue().get(0).getReconStatus()).isEqualTo(ReconStatus.NO_INFO);
  }

  @Test
  void applyWorkshopCosts_reportAddedLater_removesWorkshopOnlyRow() {
    // Bổ sung file report sau khi đã áp xưởng: package giờ CÓ dòng thật → xoá dòng chỉ-có-ở-xưởng
    // để bảng không hiện package 2 lần.
    CostRecord staleOrphan = new CostRecord();
    staleOrphan.setId(99L);
    staleOrphan.setOrderId("");
    staleOrphan.setPackageId("PKG1");
    staleOrphan.setBurgerSku("");
    staleOrphan.setSupSku("");
    staleOrphan.setShippingSeq("");
    List<CostRecord> records = new ArrayList<>(List.of(staleOrphan, cmsRecord("PKG1", true)));
    when(recordRepository.findByImportJobId(jobId)).thenReturn(records);

    service().applyWorkshopCosts(jobId, workshopCsv("2.00", "12.00"), "xuong.csv");

    ArgumentCaptor<List<CostRecord>> deleted = ArgumentCaptor.forClass(List.class);
    verify(recordRepository).deleteAll(deleted.capture());
    assertThat(deleted.getValue()).containsExactly(staleOrphan);
    ArgumentCaptor<List<CostRecord>> saved = ArgumentCaptor.forClass(List.class);
    verify(recordRepository).saveAll(saved.capture());
    assertThat(saved.getValue()).doesNotContain(staleOrphan);
    assertThat(saved.getValue()).hasSize(1);
  }

  @Test
  void applyWorkshopCosts_workshopHasOnlyTotal_reconcilesTotalOnly() {
    // CMS: base 10 + ship 2 = 12 (paid-by PARTNER nên lấy ship). Xưởng chỉ ghi tổng 12.00.
    List<CostRecord> records = List.of(cmsRecord("PKG1", true));
    when(recordRepository.findByImportJobId(jobId)).thenReturn(records);

    service().applyWorkshopCosts(jobId, workshopTotalOnlyCsv("12.00"), "xuong.csv");

    CostRecord r = records.get(0);
    // Số CMS từng cột VẪN hiển thị.
    assertThat(r.getPkgBaseCms()).isEqualByComparingTo("10.00");
    assertThat(r.getPkgShipCms()).isEqualByComparingTo("2.00");
    // Nhưng KHÔNG tính chênh lệch từng cột — nếu tính sẽ ra "CMS − 0" và báo lệch giả.
    assertThat(r.getBaseDiff()).isNull();
    assertThat(r.getShipDiff()).isNull();
    assertThat(r.getLabelDiff()).isNull();
    assertThat(r.getTaxDiff()).isNull();
    // Chỉ đối soát ở cột tổng.
    assertThat(r.getTotalCms()).isEqualByComparingTo("12.00");
    assertThat(r.getTotalDiff()).isEqualByComparingTo("0.00");
    assertThat(r.getReconStatus()).isEqualTo(ReconStatus.MATCHED);
  }

  @Test
  void applyWorkshopCosts_workshopHasOnlyTotal_stillDropsCmsShipForNonPartner() {
    // Luật Shipping Paid By vẫn áp dụng cho tổng CMS: không phải PARTNER → bỏ ship 2.00 bên CMS,
    // nên tổng CMS = 10.00 và khớp với tổng xưởng 10.00.
    List<CostRecord> records = List.of(cmsRecord("PKG1", false));
    when(recordRepository.findByImportJobId(jobId)).thenReturn(records);

    service().applyWorkshopCosts(jobId, workshopTotalOnlyCsv("10.00"), "xuong.csv");

    CostRecord r = records.get(0);
    assertThat(r.getPkgShipCms()).isNull();
    assertThat(r.getTotalCms()).isEqualByComparingTo("10.00");
    assertThat(r.getTotalDiff()).isEqualByComparingTo("0.00");
    assertThat(r.getShipDiff()).isNull();
    assertThat(r.getReconStatus()).isEqualTo(ReconStatus.MATCHED);
  }

  @Test
  void applyWorkshopCosts_workshopHasOnlyTotal_flagsMismatchOnTotal() {
    List<CostRecord> records = List.of(cmsRecord("PKG1", true));
    when(recordRepository.findByImportJobId(jobId)).thenReturn(records);

    service().applyWorkshopCosts(jobId, workshopTotalOnlyCsv("11.50"), "xuong.csv");

    CostRecord r = records.get(0);
    // Tổng CMS 12.00 vs tổng xưởng 11.50 → lệch 0.50, trạng thái suy từ MỘT cột tổng.
    assertThat(r.getTotalDiff()).isEqualByComparingTo("0.50");
    assertThat(r.getBaseDiff()).isNull();
    assertThat(r.getReconStatus()).isEqualTo(ReconStatus.MISMATCH);
  }

  @Test
  void applyWorkshopCosts_partnerPaysShip_comparesBothSides() {
    List<CostRecord> records = List.of(cmsRecord("PKG1", true));
    when(recordRepository.findByImportJobId(jobId)).thenReturn(records);

    service().applyWorkshopCosts(jobId, workshopCsv("2.00", "12.00"), "xuong.csv");

    CostRecord r = records.get(0);
    assertThat(r.getPkgShipCms()).isEqualByComparingTo("2.00");
    assertThat(r.getShipDiff()).isEqualByComparingTo("0.00");
    assertThat(r.getTotalCms()).isEqualByComparingTo("12.00");
    assertThat(r.getTotalDiff()).isEqualByComparingTo("0.00");
    assertThat(r.getReconStatus()).isEqualTo(ReconStatus.MATCHED);
  }

  @Test
  void changed_ignoresPrecisionBeyondWhatTheColumnStores() {
    // File report có thể xuất số lẻ quá 4 chữ số; DB DECIMAL(18,4) làm tròn khi ghi. Import LẠI
    // đúng file cũ thì DB (đã tròn) vs file (nguyên bản) phải coi là KHÔNG đổi — nếu không, lịch sử
    // đầy dòng "đổi giá" mà giá cũ hiện y hệt giá mới (cả hai cùng bị làm tròn lúc lưu).
    assertThat(CostSupplementRecorder.changed(new BigDecimal("5.9880"), new BigDecimal("5.98795")))
        .isFalse();
    assertThat(CostSupplementRecorder.changed(new BigDecimal("8.2200"), new BigDecimal("8.22")))
        .isFalse();
    // Khác từ chữ số thập phân thứ 4 → vẫn là đổi giá thật.
    assertThat(CostSupplementRecorder.changed(new BigDecimal("5.9880"), new BigDecimal("5.9881")))
        .isTrue();
    // Làm tròn HALF_UP giống DB: 5.98795 → 5.9880 (khớp), 5.98785 → 5.9879 (khác).
    assertThat(CostSupplementRecorder.changed(new BigDecimal("5.9880"), new BigDecimal("5.98785")))
        .isTrue();
    assertThat(CostSupplementRecorder.changed(null, new BigDecimal("1.00"))).isTrue();
    assertThat(CostSupplementRecorder.changed((BigDecimal) null, null)).isFalse();
  }

  @Test
  void applyWorkshopCosts_fromRefundSheet_savesRefundNote() throws IOException {
    List<CostRecord> records = List.of(cmsRecord("PKG_RF1", true));
    when(recordRepository.findByImportJobId(jobId)).thenReturn(records);
    when(noteRepository.findByJobIdAndOrderIdAndPackageId(jobId, "O1", "PKG_RF1"))
        .thenReturn(Optional.empty());

    byte[] xlsx;
    try (Workbook wb = new XSSFWorkbook();
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      Sheet sheet = wb.createSheet("Refund");
      Row h = sheet.createRow(0);
      h.createCell(0).setCellValue("PackageID");
      h.createCell(1).setCellValue("Base cost");
      h.createCell(2).setCellValue("Total amount");
      Row r = sheet.createRow(1);
      r.createCell(0).setCellValue("PKG_RF1");
      r.createCell(1).setCellValue(10.00);
      r.createCell(2).setCellValue(10.00);
      wb.write(out);
      xlsx = out.toByteArray();
    }

    service().applyWorkshopCosts(jobId, xlsx, "refund.xlsx");

    ArgumentCaptor<CostRecordNote> noteCaptor = ArgumentCaptor.forClass(CostRecordNote.class);
    verify(noteRepository).save(noteCaptor.capture());
    assertThat(noteCaptor.getValue().getNote()).isEqualTo("refund");
    assertThat(noteCaptor.getValue().getPackageId()).isEqualTo("PKG_RF1");
  }

  @Test
  void recomputeJob_reportAddedAfterWorkshop_keepsWorkshopNumbersOnReportRow() {
    // Thứ tự: áp file xưởng TRƯỚC (tạo dòng chỉ-có-ở-xưởng), report bổ sung SAU mang dòng thật.
    // Dọn placeholder mà không chuyển số xưởng sang thì package mất sạch số xưởng → NO_INFO, dù
    // đã áp file xưởng rồi (đúng lỗi gặp ở job import thật).
    CostRecord placeholder = workshopOnlyRow("PKG1");
    CostRecord reportRow = reportRow("PKG1", "A45474-CT-5695421");
    when(recordRepository.findByImportJobId(jobId))
        .thenReturn(new ArrayList<>(List.of(placeholder, reportRow)));

    service().recomputeJob(jobId);

    // Số xưởng chuyển sang dòng report...
    assertThat(reportRow.getBaseCost()).isEqualByComparingTo("5.75");
    assertThat(reportRow.getTotalAmount()).isEqualByComparingTo("5.75");
    assertThat(reportRow.getPartner()).isEqualTo("TSC");
    assertThat(reportRow.getInvoiceNo()).isEqualTo("INV-1");
    // ...nên đối soát ra kết quả thật, KHÔNG còn "chưa có thông tin".
    assertThat(reportRow.getTotalCms()).isEqualByComparingTo("5.75");
    assertThat(reportRow.getTotalDiff()).isEqualByComparingTo("0.00");
    assertThat(reportRow.getReconStatus()).isEqualTo(ReconStatus.MATCHED);
    // Placeholder bị dọn để package không hiện 2 lần.
    ArgumentCaptor<List<CostRecord>> deleted = ArgumentCaptor.forClass(List.class);
    verify(recordRepository).deleteAll(deleted.capture());
    assertThat(deleted.getValue()).containsExactly(placeholder);
  }

  @Test
  void recomputeJob_reportAddedAfterWorkshop_movesRefundNoteToRealOrderId() {
    // Note "refund" ghi lúc áp file xưởng gắn với order RỖNG (placeholder). Report mang order thật
    // nên khoá (order, package) không khớp nữa → note biến mất khỏi bảng nếu không đổi khoá.
    CostRecord placeholder = workshopOnlyRow("PKG1");
    CostRecord reportRow = reportRow("PKG1", "A45474-CT-5695421");
    when(recordRepository.findByImportJobId(jobId))
        .thenReturn(new ArrayList<>(List.of(placeholder, reportRow)));
    CostRecordNote oldNote =
        CostRecordNote.builder().jobId(jobId).orderId("").packageId("PKG1").note("refund").build();
    when(noteRepository.findByJobIdAndOrderIdAndPackageId(jobId, "", "PKG1"))
        .thenReturn(Optional.of(oldNote));
    when(noteRepository.findByJobIdAndOrderIdAndPackageId(jobId, "A45474-CT-5695421", "PKG1"))
        .thenReturn(Optional.empty());

    service().recomputeJob(jobId);

    ArgumentCaptor<CostRecordNote> saved = ArgumentCaptor.forClass(CostRecordNote.class);
    verify(noteRepository).save(saved.capture());
    assertThat(saved.getValue().getOrderId()).isEqualTo("A45474-CT-5695421");
    assertThat(saved.getValue().getNote()).isEqualTo("refund");
    // Note cũ (khoá order rỗng) không còn dòng nào dùng → xoá đi cho khỏi rác.
    verify(noteRepository).delete(oldNote);
  }

  /** Dòng chỉ-có-ở-file-xưởng: order/SKU rỗng, mang số xưởng của package. */
  private static CostRecord workshopOnlyRow(String packageId) {
    CostRecord r = new CostRecord();
    r.setId(1L);
    r.setImportJobId(JOB_ID);
    r.setOrderId("");
    r.setPackageId(packageId);
    r.setBurgerSku("");
    r.setSupSku("");
    r.setShippingSeq("");
    r.setBaseCost(new BigDecimal("5.75"));
    r.setTotalAmount(new BigDecimal("5.75"));
    r.setPartner("TSC");
    r.setInvoiceNo("INV-1");
    return r;
  }

  /** Dòng thật từ report: có khoá order + SKU, chưa có số xưởng. */
  private static CostRecord reportRow(String packageId, String orderId) {
    CostRecord r = new CostRecord();
    r.setId(2L);
    r.setImportJobId(JOB_ID);
    r.setOrderId(orderId);
    r.setPackageId(packageId);
    r.setBurgerSku("USTG5000-White-S");
    r.setSupSku("SUP1");
    r.setShippingSeq("");
    r.setSupCost(new BigDecimal("5.75"));
    r.setCountShippingFee(true);
    return r;
  }

  @Test
  void appendCostReport_shippingSeqChanged_updatesExistingRowInsteadOfDuplicating() {
    // shipping_seq do ROW_NUMBER() sinh ra: nhiều dòng cùng phí ship thì thứ hạng có thể đổi giữa
    // 2 lần export. Khớp cứng theo seq thì cùng 1 line-item bị coi là dòng mới → NHÂN ĐÔI dữ liệu,
    // tổng package sai (đúng lỗi gặp ở đơn A28416-CT-5802072).
    CostRecord existing = new CostRecord();
    existing.setId(42L);
    existing.setImportJobId(JOB_ID);
    existing.setOrderId("O1");
    existing.setPackageId("PKG1");
    existing.setBurgerSku("BG1");
    existing.setSupSku("SUP1");
    existing.setShippingSeq("2");
    existing.setSupCost(new BigDecimal("8.50"));
    when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    // File mới xếp line-item này thành seq 3 → khớp cứng theo seq KHÔNG ra kết quả...
    when(recordRepository
            .findByImportJobIdAndOrderIdAndPackageIdAndBurgerSkuAndSupSkuAndShippingSeq(
                JOB_ID, "O1", "PKG1", "BG1", "SUP1", "3"))
        .thenReturn(Optional.empty());
    // ...nhưng còn ĐÚNG 1 dòng cùng (order, package, burger, sup) → phải nhận là chính nó.
    when(recordRepository.findByImportJobIdAndOrderIdAndPackageIdAndBurgerSkuAndSupSku(
            JOB_ID, "O1", "PKG1", "BG1", "SUP1"))
        .thenReturn(List.of(existing));
    when(recordRepository.findByImportJobId(JOB_ID)).thenReturn(new ArrayList<>(List.of(existing)));
    String csv =
        "S_ORDER_ID,PACKAGE_ID,BURGER_SKU,SUP_SKU,SHIPPING_SEQ,SUP_COST\n"
            + "O1,PKG1,BG1,SUP1,3,8.50\n";

    service().appendCostReport(csv.getBytes(StandardCharsets.UTF_8), "report.csv", JOB_ID);

    ArgumentCaptor<CostRecord> saved = ArgumentCaptor.forClass(CostRecord.class);
    verify(recordRepository).save(saved.capture());
    // Cập nhật ĐÚNG dòng cũ (giữ id) — không sinh dòng thứ hai.
    assertThat(saved.getValue().getId()).isEqualTo(42L);
    // shipping_seq GIỮ NGUYÊN số cũ: nó nằm trong UNIQUE KEY, ghi đè bằng số của file sẽ đụng khoá
    // với dòng anh em cùng nhóm đang giữ số đó. Cột này chỉ để hiển thị, không dùng đối soát.
    assertThat(saved.getValue().getShippingSeq()).isEqualTo("2");
  }

  /**
   * File report 4 dòng, lọc theo NGÀY DUYỆT (D_ACCEPTED): 2 đơn duyệt trong tháng 7 (cả 2 biên ngày
   * 01 và ngày cuối tháng), 1 đơn duyệt tháng 8, 1 đơn KHÔNG có ngày duyệt.
   *
   * <p>D_ORDER cố tình để LỆCH tháng so với D_ACCEPTED (O1 tạo tháng 6, O3 tạo tháng 7) để test bắt
   * được nếu ai đó lọc lại theo ngày tạo đơn.
   */
  private static byte[] monthlyReportCsv() {
    String csv =
        "S_ORDER_ID,PACKAGE_ID,BURGER_SKU,SUP_SKU,D_ORDER,D_ACCEPTED,SUP_COST\n"
            + "O1,PKG1,BG1,SUP1,28/06/2026,01/07/2026,10.00\n"
            + "O2,PKG2,BG1,SUP1,30/07/2026,31/07/2026 23:59,20.00\n"
            + "O3,PKG3,BG1,SUP1,29/07/2026,01/08/2026,30.00\n"
            + "O4,PKG4,BG1,SUP1,15/07/2026,,40.00\n";
    return csv.getBytes(StandardCharsets.UTF_8);
  }

  @Test
  void importCostReport_withMonth_keepsOnlyOrdersAcceptedInThatMonth() {
    when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    when(recordRepository.findByImportJobId(JOB_ID)).thenReturn(new ArrayList<>());

    CostImportSummary summary =
        service().importCostReport(monthlyReportCsv(), "report.csv", JOB_ID, YearMonth.of(2026, 7));

    // Giữ 2 dòng DUYỆT trong tháng 7 (kể cả ngày 01 và ngày cuối tháng); loại dòng duyệt tháng 8
    // (dù tạo đơn trong tháng 7) và dòng KHÔNG có ngày duyệt.
    assertThat(summary.rowsImported()).isEqualTo(2);
    assertThat(summary.rowsOutOfMonth()).isEqualTo(2);
    ArgumentCaptor<CostRecord> saved = ArgumentCaptor.forClass(CostRecord.class);
    verify(recordRepository, times(2)).save(saved.capture());
    assertThat(saved.getAllValues())
        .extracting(CostRecord::getOrderId)
        .containsExactlyInAnyOrder("O1", "O2");
    // Cả 2 ngày đều được lưu để còn đối chiếu / hiển thị trên bảng.
    assertThat(saved.getAllValues())
        .allSatisfy(
            r -> {
              assertThat(r.getAcceptedDate()).isNotNull();
              assertThat(r.getOrderDate()).isNotNull();
            });
  }

  @Test
  void importCostReport_twoShipmentsWithBiggerRowFirst_keepsBothRows() {
    // Ca thật của đơn A7444-CT-5800330 / VID2729019: nhóm (order, package, BG SKU, Sup SKU) có 2
    // kiện chỉ khác nhau chút phí ship, và FILE để dòng phí CAO lên trước. Xử lý theo thứ tự file
    // thì dòng số-thứ-tự-1 sẽ lấy đúng dòng vừa tạo của số-thứ-tự-2 và GHI ĐÈ → mất 1 dòng.
    when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    when(recordRepository.findByImportJobId(JOB_ID)).thenReturn(new ArrayList<>());
    List<CostRecord> inDb = new ArrayList<>();
    when(recordRepository.findByImportJobIdAndOrderIdAndPackageIdAndBurgerSkuAndSupSku(
            JOB_ID, "O1", "PKG1", "BG1", "SUP1"))
        .thenReturn(inDb);
    // save() trả về chính entity và "lưu" lại để lần upsert sau nhìn thấy như trong DB thật.
    when(recordRepository.save(any()))
        .thenAnswer(
            inv -> {
              CostRecord r = inv.getArgument(0);
              if (r.getId() == null) {
                r.setId((long) (inDb.size() + 1));
                inDb.add(r);
              }
              return r;
            });
    String csv =
        "S_ORDER_ID,PACKAGE_ID,BURGER_SKU,SUP_SKU,SHIPPING_SEQ,SUP_COST,SUP_SHIPPING_FEE\n"
            + "O1,PKG1,BG1,SUP1,1,10.85,1.02\n"
            + "O1,PKG1,BG1,SUP1,2,10.85,1.01\n";

    service().importCostReport(csv.getBytes(StandardCharsets.UTF_8), "report.csv", JOB_ID);

    // Phải còn ĐỦ 2 dòng, mỗi dòng giữ đúng phí ship của nó và shipping_seq khác nhau.
    assertThat(inDb).hasSize(2);
    assertThat(inDb)
        .extracting(CostRecord::getSupShippingFee)
        .usingElementComparator(java.math.BigDecimal::compareTo)
        .containsExactlyInAnyOrder(new BigDecimal("1.02"), new BigDecimal("1.01"));
    assertThat(inDb).extracting(CostRecord::getShippingSeq).doesNotHaveDuplicates();
  }

  @Test
  void importCostReport_withMonth_handlesMonthsOfDifferentLengths() {
    // Lọc so (năm, tháng) chứ KHÔNG dựng khoảng ngày cứng, nên tháng 30 ngày / 31 ngày / tháng 2
    // nhuận đều đúng: ngày cuối tháng luôn được giữ, ngày 01 tháng sau luôn bị loại.
    when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    when(recordRepository.findByImportJobId(JOB_ID)).thenReturn(new ArrayList<>());
    String csv =
        "S_ORDER_ID,PACKAGE_ID,BURGER_SKU,SUP_SKU,D_ACCEPTED,SUP_COST\n"
            + "O30,PKG30,BG1,SUP1,30/06/2026 23:59,10.00\n"
            + "O31,PKG31,BG1,SUP1,01/07/2026 00:00,20.00\n";
    byte[] content = csv.getBytes(StandardCharsets.UTF_8);

    // Tháng 6 có 30 ngày → giữ dòng 30/06, loại dòng 01/07.
    CostImportSummary june =
        service().importCostReport(content, "report.csv", JOB_ID, YearMonth.of(2026, 6));
    assertThat(june.rowsImported()).isEqualTo(1);
    assertThat(june.rowsOutOfMonth()).isEqualTo(1);

    // Tháng 2 nhuận: 29/02 vẫn thuộc tháng 2, 01/03 thì không.
    String feb =
        "S_ORDER_ID,PACKAGE_ID,BURGER_SKU,SUP_SKU,D_ACCEPTED,SUP_COST\n"
            + "O29,PKG29,BG1,SUP1,29/02/2028 12:00,10.00\n"
            + "O01,PKG01,BG1,SUP1,01/03/2028 00:00,20.00\n";
    CostImportSummary leap =
        service()
            .importCostReport(
                feb.getBytes(StandardCharsets.UTF_8), "report.csv", JOB_ID, YearMonth.of(2028, 2));
    assertThat(leap.rowsImported()).isEqualTo(1);
    assertThat(leap.rowsOutOfMonth()).isEqualTo(1);
  }

  @Test
  void importCostReport_withoutMonth_keepsEveryRow() {
    // Đối soát giá vốn thường: không lọc gì, kể cả dòng thiếu D_ACCEPTED → hành vi cũ không đổi.
    when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    when(recordRepository.findByImportJobId(JOB_ID)).thenReturn(new ArrayList<>());

    CostImportSummary summary =
        service().importCostReport(monthlyReportCsv(), "report.csv", JOB_ID);

    assertThat(summary.rowsImported()).isEqualTo(4);
    assertThat(summary.rowsOutOfMonth()).isZero();
  }

  @Test
  void importCostReport_withMonth_noOrderInMonth_failsWithFriendlyMessage() {
    // Chọn sai tháng / sai file → phải báo rõ thay vì tạo ra một kỳ rỗng.
    when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());

    assertThatThrownBy(
            () ->
                service()
                    .importCostReport(
                        monthlyReportCsv(), "report.csv", JOB_ID, YearMonth.of(2026, 9)))
        .isInstanceOf(CostReportImportException.class)
        .hasMessageContaining("2026-09");
  }

  @Test
  void appendCostReport_twoRealShipmentsSameSku_pairsBothWithoutDuplicating() {
    // Package có 2 KIỆN thật cùng SKU, chỉ khác giá. shipping_seq trong file đã bị xáo (5 và 4),
    // nhưng ghép theo SỐ THỨ TỰ XUẤT HIỆN (xếp theo giá) nên vẫn trúng đúng 2 dòng cũ — không đẻ
    // thêm dòng nào. Đây đúng ca của package VID2731949 trên dữ liệu thật.
    CostRecord re = new CostRecord();
    re.setId(1L);
    re.setShippingSeq("2");
    re.setSupCost(new BigDecimal("8.68"));
    CostRecord dat = new CostRecord();
    dat.setId(2L);
    dat.setShippingSeq("5");
    dat.setSupCost(new BigDecimal("12.18"));
    when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    when(recordRepository.findByImportJobIdAndOrderIdAndPackageIdAndBurgerSkuAndSupSku(
            JOB_ID, "O1", "PKG1", "BG1", "SUP1"))
        .thenReturn(List.of(re, dat));
    when(recordRepository.findByImportJobId(JOB_ID)).thenReturn(new ArrayList<>());
    String csv =
        "S_ORDER_ID,PACKAGE_ID,BURGER_SKU,SUP_SKU,SHIPPING_SEQ,SUP_COST\n"
            + "O1,PKG1,BG1,SUP1,5,12.18\n"
            + "O1,PKG1,BG1,SUP1,4,8.68\n";

    service().appendCostReport(csv.getBytes(StandardCharsets.UTF_8), "report.csv", JOB_ID);

    ArgumentCaptor<CostRecord> saved = ArgumentCaptor.forClass(CostRecord.class);
    verify(recordRepository, times(2)).save(saved.capture());
    // Cả 2 lần lưu đều trúng dòng CŨ (có id) — không dòng nào là dòng mới.
    assertThat(saved.getAllValues())
        .extracting(CostRecord::getId)
        .containsExactlyInAnyOrder(1L, 2L);
  }
}

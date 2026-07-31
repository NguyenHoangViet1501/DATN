package com.leadsgen.accounting.costreport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.costreport.domain.CostRecord;
import com.leadsgen.accounting.costreport.domain.ReconStatus;
import com.leadsgen.accounting.costreport.parse.CostReportParser;
import com.leadsgen.accounting.costreport.parse.WorkshopCostParser;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Đối soát phí ship theo bên trả ship: bên CMS chỉ lấy khi paid-by rỗng/PARTNER, còn bên XƯỞNG thì
 * LUÔN lấy — cột paid-by do hệ thống mình fill nên fill sai phải lộ ra ở chênh lệch.
 */
@ExtendWith(MockitoExtension.class)
class CostReportImportServiceImplTest {

  @Mock private CostRecordRepository recordRepository;
  @Mock private CostSupplementRecorder supplementRecorder;
  @Mock private EntityManager entityManager;
  @Mock private PlatformTransactionManager transactionManager;

  private final UUID jobId = UUID.randomUUID();

  private CostReportImportServiceImpl service() {
    return new CostReportImportServiceImpl(
        new CostReportParser(),
        new WorkshopCostParser(),
        recordRepository,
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
}

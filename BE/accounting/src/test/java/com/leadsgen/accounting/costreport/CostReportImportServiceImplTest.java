package com.leadsgen.accounting.costreport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.costreport.domain.CostRecord;
import com.leadsgen.accounting.costreport.domain.ReconStatus;
import com.leadsgen.accounting.costreport.parse.CostReportParser;
import com.leadsgen.accounting.costreport.parse.WorkshopCostParser;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
  @Mock private EntityManager entityManager;
  @Mock private PlatformTransactionManager transactionManager;

  private final UUID jobId = UUID.randomUUID();

  private CostReportImportServiceImpl service() {
    return new CostReportImportServiceImpl(
        new CostReportParser(),
        new WorkshopCostParser(),
        recordRepository,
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

    service().applyWorkshopCosts(jobId, workshopCsv("3.00", "13.00"));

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

    service().applyWorkshopCosts(jobId, workshopCsv("", "10.00"));

    CostRecord r = records.get(0);
    // Cả hai phía đều không có ship → không có gì để đối soát, để trống (FE hiện "—").
    assertThat(r.getPkgShipCms()).isNull();
    assertThat(r.getShipDiff()).isNull();
    assertThat(r.getTotalDiff()).isEqualByComparingTo("0.00");
    assertThat(r.getReconStatus()).isEqualTo(ReconStatus.MATCHED);
  }

  @Test
  void applyWorkshopCosts_workshopHasOnlyTotal_reconcilesTotalOnly() {
    // CMS: base 10 + ship 2 = 12 (paid-by PARTNER nên lấy ship). Xưởng chỉ ghi tổng 12.00.
    List<CostRecord> records = List.of(cmsRecord("PKG1", true));
    when(recordRepository.findByImportJobId(jobId)).thenReturn(records);

    service().applyWorkshopCosts(jobId, workshopTotalOnlyCsv("12.00"));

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

    service().applyWorkshopCosts(jobId, workshopTotalOnlyCsv("10.00"));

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

    service().applyWorkshopCosts(jobId, workshopTotalOnlyCsv("11.50"));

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

    service().applyWorkshopCosts(jobId, workshopCsv("2.00", "12.00"));

    CostRecord r = records.get(0);
    assertThat(r.getPkgShipCms()).isEqualByComparingTo("2.00");
    assertThat(r.getShipDiff()).isEqualByComparingTo("0.00");
    assertThat(r.getTotalCms()).isEqualByComparingTo("12.00");
    assertThat(r.getTotalDiff()).isEqualByComparingTo("0.00");
    assertThat(r.getReconStatus()).isEqualTo(ReconStatus.MATCHED);
  }
}

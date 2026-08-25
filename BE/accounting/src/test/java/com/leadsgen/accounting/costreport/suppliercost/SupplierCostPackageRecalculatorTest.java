package com.leadsgen.accounting.costreport.suppliercost;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostRecord;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierReconStatus;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Số xưởng lặp trên mọi dòng của package, nên dòng thêm SAU khi đã áp file xưởng (import bổ sung
 * Sale report) phải được chép lại số đó — không thì cột Invoice no. trống và package tụt về
 * NO_INFO.
 */
class SupplierCostPackageRecalculatorTest {

  @Test
  void dòngThêmSau_đượcChépInvoiceVàSốXưởngTừDòngCũCùngPackage() {
    SupplierCostRecord existing = withWorkshop("PKG1", "2.00");
    SupplierCostRecord appended = reportOnly("PKG1", "3.00"); // import bổ sung → chưa có số xưởng

    SupplierCostPackageRecalculator.recompute(List.of(existing, appended));

    assertThat(appended.getInvoiceNo()).isEqualTo("TSC w32-26");
    assertThat(appended.getTotalAmount()).isEqualByComparingTo("5.00");
    assertThat(appended.getBaseCost()).isEqualByComparingTo("5.00");
  }

  @Test
  void partnerLấpTừDòngKhácCùngPackage_khiDòngKhôngResolveĐượcSku() {
    // Partner suy từ SKU (variant → location → gom nhóm) nên dòng không tra được variant sẽ trống;
    // cùng package = cùng xưởng giao nên lấp từ dòng đã có để cột Partner không rỗng.
    SupplierCostRecord unresolved = reportOnly("PKG1", "3.00"); // dòng đầu nhóm, chưa có partner
    SupplierCostRecord resolved = reportOnly("PKG1", "2.00");
    resolved.setPartner("Swift POD");

    SupplierCostPackageRecalculator.recompute(List.of(unresolved, resolved));

    assertThat(unresolved.getPartner()).isEqualTo("Swift POD");
  }

  @Test
  void packageKhôngDòngNàoCóPartner_giữTrốngChứKhôngBịa() {
    SupplierCostRecord a = reportOnly("PKG1", "3.00");
    SupplierCostRecord b = reportOnly("PKG1", "2.00");

    SupplierCostPackageRecalculator.recompute(List.of(a, b));

    assertThat(a.getPartner()).isNull();
    assertThat(b.getPartner()).isNull();
  }

  @Test
  void dòngThêmSauNằmĐầuNhóm_packageVẫnĐốiSoátChứKhôngTụtVềNoInfo() {
    // Dòng MỚI đứng trước dòng cũ: trước khi sửa, hasWorkshop đọc trúng dòng rỗng → NO_INFO.
    SupplierCostRecord appended = reportOnly("PKG1", "3.00");
    SupplierCostRecord existing = withWorkshop("PKG1", "2.00");

    SupplierCostPackageRecalculator.recompute(List.of(appended, existing));

    // Tự tính 3.00 + 2.00 = 5.00, xưởng báo 5.00 → khớp.
    assertThat(appended.getReconStatus()).isEqualTo(SupplierReconStatus.MATCHED);
    assertThat(appended.getTotalDiff()).isEqualByComparingTo("0.00");
    assertThat(appended.getInvoiceNo()).isEqualTo("TSC w32-26");
  }

  @Test
  void giữNhãnRefundChoDòngThêmSau_đểChipRFKhôngBiếnMất() {
    SupplierCostRecord existing = withWorkshop("PKG1", "2.00");
    existing.setPaidAndRefunded(true);
    existing.setRefundTotalAmount(new BigDecimal("5.00"));
    SupplierCostRecord appended = reportOnly("PKG1", "3.00");

    SupplierCostPackageRecalculator.recompute(List.of(appended, existing));

    assertThat(appended.isPaidAndRefunded()).isTrue();
    assertThat(appended.getRefundTotalAmount()).isEqualByComparingTo("5.00");
  }

  @Test
  void packageChưaÁpFileXưởng_khôngBịaSốVẫnLàNoInfo() {
    SupplierCostRecord a = reportOnly("PKG1", "3.00");
    SupplierCostRecord b = reportOnly("PKG1", "2.00");

    SupplierCostPackageRecalculator.recompute(List.of(a, b));

    assertThat(a.getInvoiceNo()).isNull();
    assertThat(a.getTotalAmount()).isNull();
    assertThat(a.getTotalDiff()).isNull();
    assertThat(a.getReconStatus()).isEqualTo(SupplierReconStatus.NO_INFO);
  }

  @Test
  void khôngChépLẫnGiữaCácPackageKhácNhau() {
    SupplierCostRecord pkg1 = withWorkshop("PKG1", "2.00");
    SupplierCostRecord pkg2 = reportOnly("PKG2", "4.00");

    SupplierCostPackageRecalculator.recompute(List.of(pkg1, pkg2));

    assertThat(pkg2.getInvoiceNo()).isNull();
    assertThat(pkg2.getReconStatus()).isEqualTo(SupplierReconStatus.NO_INFO);
  }

  @Test
  void cộtXưởngKhôngKhai_giữNullChứKhôngChépThànhSốKhác() {
    // Xưởng chỉ ghi Total amount → 4 cột chi tiết phải giữ null ở cả dòng mới.
    SupplierCostRecord existing = reportOnly("PKG1", "2.00");
    existing.setInvoiceNo("TSC w32-26");
    existing.setTotalAmount(new BigDecimal("5.00"));
    SupplierCostRecord appended = reportOnly("PKG1", "3.00");

    SupplierCostPackageRecalculator.recompute(List.of(existing, appended));

    assertThat(appended.getInvoiceNo()).isEqualTo("TSC w32-26");
    assertThat(appended.getBaseCost()).isNull();
    assertThat(appended.getShippingFee()).isNull();
    // File xưởng chỉ có TỔNG → chỉ đối soát cột tổng, chênh lệch từng cột để trống.
    assertThat(appended.getBaseDiff()).isNull();
    assertThat(appended.getTotalDiff()).isEqualByComparingTo("0.00");
  }

  @Test
  void xưởngTáchCộtNhưngBỏTrốngTax_vẫnRaChênhLệchTaxChứKhôngPhảiNull() {
    // File xưởng khai base nhưng để trống ô tax, trong khi hệ thống tự tính có tax → phải lệch.
    SupplierCostRecord r = reportOnly("PKG1", "5.00");
    r.setSelfTax(new BigDecimal("3.74"));
    r.setBaseCost(new BigDecimal("5.00"));
    r.setTotalAmount(new BigDecimal("5.00"));

    SupplierCostPackageRecalculator.recompute(List.of(r));

    assertThat(r.getTaxDiff()).isEqualByComparingTo("3.74");
    assertThat(r.getTotalDiff()).isEqualByComparingTo("3.74");
    assertThat(r.getReconStatus()).isEqualTo(SupplierReconStatus.MISMATCH);
  }

  @Test
  void xưởngBỏTrốngCộtMàHệThốngCũngKhôngTính_chênhLệchBằng0ChứKhôngLàmPackageLệch() {
    SupplierCostRecord r = withWorkshop("PKG1", "5.00");

    SupplierCostPackageRecalculator.recompute(List.of(r));

    assertThat(r.getShipDiff()).isEqualByComparingTo("0.00");
    assertThat(r.getTaxDiff()).isEqualByComparingTo("0.00");
    assertThat(r.getReconStatus()).isEqualTo(SupplierReconStatus.MATCHED);
  }

  /** Dòng đã áp file xưởng: có invoice + 5 cột tiền (partner KHÔNG đến từ file xưởng). */
  private static SupplierCostRecord withWorkshop(String packageId, String selfBase) {
    SupplierCostRecord r = reportOnly(packageId, selfBase);
    r.setPartner("Swift POD");
    r.setInvoiceNo("TSC w32-26");
    r.setBaseCost(new BigDecimal("5.00"));
    r.setTotalAmount(new BigDecimal("5.00"));
    return r;
  }

  /** Dòng chỉ có số TỰ TÍNH (mới thêm từ Sale report, chưa có số xưởng). */
  private static SupplierCostRecord reportOnly(String packageId, String selfBase) {
    SupplierCostRecord r = new SupplierCostRecord();
    r.setOrderId("OD1");
    r.setPackageId(packageId);
    r.setSku("SKU-" + selfBase);
    r.setPriced(true);
    r.setSelfBase(new BigDecimal(selfBase));
    return r;
  }
}

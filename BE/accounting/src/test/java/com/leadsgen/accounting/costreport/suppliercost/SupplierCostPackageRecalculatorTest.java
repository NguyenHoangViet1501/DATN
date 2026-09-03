package com.leadsgen.accounting.costreport.suppliercost;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostRecord;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierReconStatus;
import java.math.BigDecimal;
import java.util.ArrayList;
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

  /**
   * Ca Snapfox: invoice xưởng CHỈ có {@code Total amount}. Số tự tính từng cột vẫn ghi đủ (FE hiển
   * thị base/ship/label chứ không ẩn), chỉ có việc ĐỐI SOÁT là gói về một cột tổng.
   */
  @Test
  void invoiceChỉCóTổng_soTổngVớiTổng_vẫnGiữĐủSốTựTínhTừngCột() {
    SupplierCostRecord r = reportOnly("PKG1", "8.40");
    r.setSelfShip(new BigDecimal("47.75"));
    r.setSelfLabel(new BigDecimal("0.30"));
    r.setInvoiceNo("SNAPFOX w35-26");
    r.setTotalAmount(new BigDecimal("56.45")); // đúng bằng 8.40 + 47.75 + 0.30

    SupplierCostPackageRecalculator.recompute(List.of(r));

    // Số tự tính từng cột: còn nguyên.
    assertThat(r.getPkgSelfBase()).isEqualByComparingTo("8.40");
    assertThat(r.getPkgSelfShip()).isEqualByComparingTo("47.75");
    assertThat(r.getPkgSelfLabel()).isEqualByComparingTo("0.30");
    assertThat(r.getPkgSelfTax()).isEqualByComparingTo("0.00");
    assertThat(r.getPkgSelfTotal()).isEqualByComparingTo("56.45");
    // Đối soát: chỉ ở cột tổng — 4 chênh lệch cột để TRỐNG, không phải 0 (0 nghĩa là đã so và
    // khớp).
    assertThat(r.getBaseDiff()).isNull();
    assertThat(r.getShipDiff()).isNull();
    assertThat(r.getLabelDiff()).isNull();
    assertThat(r.getTaxDiff()).isNull();
    assertThat(r.getTotalDiff()).isEqualByComparingTo("0.00");
    assertThat(r.getReconStatus()).isEqualTo(SupplierReconStatus.MATCHED);
  }

  @Test
  void invoiceChỉCóTổng_lệchTổng_thìPackageLệch() {
    SupplierCostRecord r = reportOnly("PKG1", "8.40");
    r.setSelfShip(new BigDecimal("47.75"));
    r.setTotalAmount(new BigDecimal("50.00"));

    SupplierCostPackageRecalculator.recompute(List.of(r));

    assertThat(r.getTotalDiff()).isEqualByComparingTo("6.15");
    assertThat(r.getBaseDiff()).isNull();
    assertThat(r.getReconStatus()).isEqualTo(SupplierReconStatus.MISMATCH);
  }

  /**
   * Package CHỈ có ở file xưởng (report không có đơn này): phần tự tính + 5 chênh lệch để TRỐNG,
   * trạng thái NO_INFO, số xưởng giữ nguyên. KHÔNG được thành MISMATCH (chưa có gì để so) và cũng
   * KHÔNG được thành MISSING_PRICE (dòng giữ chỗ có {@code priced = false}).
   */
  @Test
  void packageChỉCóỞFileXưởng_giữSốXưởngVàĐểTrốngPhầnTựTính() {
    SupplierCostRecord placeholder = workshopOnly("PKG-LẠ");

    SupplierCostPackageRecalculator.Summary summary =
        SupplierCostPackageRecalculator.recompute(List.of(placeholder));

    assertThat(placeholder.getTotalAmount()).isEqualByComparingTo("12.00");
    assertThat(placeholder.getInvoiceNo()).isEqualTo("TSC w35-26");
    assertThat(placeholder.getPkgSelfTotal()).isNull();
    assertThat(placeholder.getTotalDiff()).isNull();
    assertThat(placeholder.getBaseDiff()).isNull();
    assertThat(placeholder.getReconStatus()).isEqualTo(SupplierReconStatus.NO_INFO);
    assertThat(summary.packagesMismatch()).isZero();
    assertThat(summary.packagesMissingPrice()).isZero();
    assertThat(summary.linesMissingPrice()).isZero();
  }

  /**
   * Report được bổ sung SAU khi áp file xưởng và mang về đúng package đó → gỡ dòng giữ chỗ, nhưng
   * phải CHUYỂN số xưởng sang dòng report trước, không thì package mất sạch số xưởng.
   */
  @Test
  void reportBổSungMangVềPackageĐó_gỡDòngGiữChỗVàChuyểnSốXưởngSangDòngReport() {
    SupplierCostRecord placeholder = workshopOnly("PKG1");
    SupplierCostRecord report = reportOnly("PKG1", "10.00");
    List<SupplierCostRecord> records = new ArrayList<>(List.of(placeholder, report));

    List<SupplierCostRecord> obsolete = SupplierCostPackageRecalculator.pruneWorkshopOnly(records);

    assertThat(obsolete).containsExactly(placeholder);
    assertThat(records).containsExactly(report);
    assertThat(report.getTotalAmount()).isEqualByComparingTo("12.00");
    assertThat(report.getInvoiceNo()).isEqualTo("TSC w35-26");

    SupplierCostPackageRecalculator.recompute(records);

    assertThat(report.getReconStatus()).isEqualTo(SupplierReconStatus.MISMATCH);
    assertThat(report.getTotalDiff()).isEqualByComparingTo("-2.00"); // 10.00 − 12.00
  }

  @Test
  void packageVẫnChỉCóỞFileXưởng_khôngGỡDòngGiữChỗ() {
    SupplierCostRecord placeholder = workshopOnly("PKG-LẠ");
    List<SupplierCostRecord> records = new ArrayList<>(List.of(placeholder));

    assertThat(SupplierCostPackageRecalculator.pruneWorkshopOnly(records)).isEmpty();
    assertThat(records).containsExactly(placeholder);
  }

  @Test
  void nhậnDạngDòngReport_theoOrderIdHoặcSku() {
    assertThat(SupplierCostPackageRecalculator.isReportLine(reportOnly("PKG1", "1.00"))).isTrue();
    assertThat(SupplierCostPackageRecalculator.isReportLine(workshopOnly("PKG1"))).isFalse();
  }

  /** Dòng GIỮ CHỖ do file xưởng sinh ra: order id + SKU rỗng, chỉ có số xưởng. */
  private static SupplierCostRecord workshopOnly(String packageId) {
    SupplierCostRecord r = new SupplierCostRecord();
    r.setOrderId("");
    r.setPackageId(packageId);
    r.setShippingSeq("");
    r.setSku("");
    r.setQty(0);
    r.setInvoiceNo("TSC w35-26");
    r.setTotalAmount(new BigDecimal("12.00"));
    return r;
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

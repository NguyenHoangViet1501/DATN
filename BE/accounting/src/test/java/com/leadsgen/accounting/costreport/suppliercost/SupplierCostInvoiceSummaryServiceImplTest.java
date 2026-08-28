package com.leadsgen.accounting.costreport.suppliercost;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.costreport.dto.CostInvoiceSummaryResponse;
import com.leadsgen.accounting.costreport.suppliercost.SupplierCostRecordRepository.InvoicePackageProjection;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/**
 * Tab "Tổng hợp invoice" của giá vốn TỰ TÍNH — số hiển thị là SỐ XƯỞNG, cách tính phải ra y hệt tab
 * cùng tên của Import report: order charges = 4 dòng phí, amount due = order charges − tiền hoàn.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SupplierCostInvoiceSummaryServiceImplTest {

  private static final UUID JOB_ID = UUID.randomUUID();

  @Mock private SupplierCostRecordRepository recordRepository;

  private SupplierCostInvoiceSummaryServiceImpl service() {
    return new SupplierCostInvoiceSummaryServiceImpl(recordRepository);
  }

  @Test
  void mỗiHoáĐơnMộtThẻ_cộngDồnPackageCủaHoáĐơnĐó() {
    stub(
        charge("INV-1", 2L, "10.00", "5.00", "1.00", "0.50"),
        charge("INV-1", 3L, "20.00", "6.00", "0.00", "1.50"),
        charge("INV-2", 1L, "7.00", "2.00", "0.00", "0.00"));

    List<CostInvoiceSummaryResponse> out = service().invoiceSummaries(JOB_ID);

    assertThat(out).hasSize(2);
    CostInvoiceSummaryResponse inv1 = out.get(0);
    assertThat(inv1.invoiceNo()).isEqualTo("INV-1");
    assertThat(inv1.packageCount()).isEqualTo(2);
    assertThat(inv1.itemCount()).isEqualTo(5L);
    assertThat(inv1.itemCharges()).isEqualByComparingTo("30.00");
    assertThat(inv1.shippingFee()).isEqualByComparingTo("11.00");
    assertThat(inv1.labelFee()).isEqualByComparingTo("1.00");
    assertThat(inv1.taxFee()).isEqualByComparingTo("2.00");
    assertThat(inv1.orderCharges()).isEqualByComparingTo("44.00");
    assertThat(inv1.amountDue()).isEqualByComparingTo("44.00");
  }

  @Test
  void packageChỉCóỞSheetRefund_khôngTínhPhíChỉTrừTiềnHoàn() {
    stub(charge("INV-1", 1L, "10.00", "5.00", "0.00", "0.00"), refundOnly("INV-1", "3.00"));

    CostInvoiceSummaryResponse inv = service().invoiceSummaries(JOB_ID).get(0);

    assertThat(inv.packageCount()).isEqualTo(1);
    assertThat(inv.refundPackageCount()).isEqualTo(1);
    assertThat(inv.itemCharges()).isEqualByComparingTo("10.00");
    assertThat(inv.refunds()).isEqualByComparingTo("-3.00");
    assertThat(inv.amountDue()).isEqualByComparingTo("12.00");
  }

  @Test
  void packageĐãTrảVàRefund_vẫnTínhPhíNhưngTrừThêmTiềnHoàn() {
    stub(paidAndRefunded("INV-1", 1L, "10.00", "5.00", "4.00"));

    CostInvoiceSummaryResponse inv = service().invoiceSummaries(JOB_ID).get(0);

    assertThat(inv.packageCount()).isEqualTo(1);
    assertThat(inv.refundPackageCount()).isEqualTo(1);
    assertThat(inv.orderCharges()).isEqualByComparingTo("15.00");
    assertThat(inv.refunds()).isEqualByComparingTo("-4.00");
    assertThat(inv.amountDue()).isEqualByComparingTo("11.00");
  }

  @Test
  void tiềnHoànGhiDươngHayÂm_đềuChuẩnHoáVềÂmTừngKhoản() {
    // File xưởng ghi dấu không nhất quán; chuẩn hoá ở TỔNG thì 2 khoản trái dấu triệt tiêu nhau.
    stub(refundOnly("INV-1", "3.00"), refundOnly("INV-1", "-2.00"));

    CostInvoiceSummaryResponse inv = service().invoiceSummaries(JOB_ID).get(0);

    assertThat(inv.refunds()).isEqualByComparingTo("-5.00");
    assertThat(inv.amountDue()).isEqualByComparingTo("-5.00");
  }

  @Test
  void nhómChưaCóSốHoáĐơnXếpCuối_khôngLàmThấtThoátTiền() {
    stub(
        charge(null, 1L, "9.00", "0.00", "0.00", "0.00"),
        charge("INV-2", 1L, "1.00", "0.00", "0.00", "0.00"),
        charge("INV-1", 1L, "2.00", "0.00", "0.00", "0.00"));

    List<CostInvoiceSummaryResponse> out = service().invoiceSummaries(JOB_ID);

    assertThat(out)
        .extracting(CostInvoiceSummaryResponse::invoiceNo)
        .containsExactly("INV-1", "INV-2", "");
    assertThat(out.get(2).itemCharges()).isEqualByComparingTo("9.00");
  }

  @Test
  void chưaÁpFileXưởng_cộtTiềnNullVềThành0ChứKhôngNổ() {
    stub(charge("", 1L, null, null, null, null));

    CostInvoiceSummaryResponse inv = service().invoiceSummaries(JOB_ID).get(0);

    assertThat(inv.invoiceNo()).isEmpty();
    assertThat(inv.orderCharges()).isEqualByComparingTo("0.00");
    assertThat(inv.amountDue()).isEqualByComparingTo("0.00");
  }

  @Test
  void lầnĐốiSoátChưaCóDòngNào_trảDanhSáchRỗng() {
    when(recordRepository.findInvoicePackages(JOB_ID)).thenReturn(List.of());

    assertThat(service().invoiceSummaries(JOB_ID)).isEmpty();
  }

  // ----- Helpers -----

  /** Dựng XONG projection rồi mới stub repository — stub lồng nhau làm Mockito báo lỗi. */
  /**
   * File invoice của xưởng CHỈ có cột Total amount (Snapfox, Champy…): 4 cột chi tiết trống nên 4
   * dòng phí của thẻ ra 0, nhưng Order charges / Total amount phải là số xưởng THẬT — bỏ qua thì cả
   * thẻ hoá đơn hiện 0 đô trong khi xưởng đang đòi tiền.
   */
  @Test
  void invoiceChỉGhiTổng_vẫnVàoOrderChargesChứKhôngRaKhông() {
    stub(totalOnly("INV-1", 2L, "56.45"), totalOnly("INV-1", 1L, "12.00"));

    CostInvoiceSummaryResponse inv1 = service().invoiceSummaries(JOB_ID).get(0);

    assertThat(inv1.packageCount()).isEqualTo(2);
    assertThat(inv1.itemCount()).isEqualTo(3L);
    // Không nhồi vào "Item charges": mình không biết khoản đó là phí gì.
    assertThat(inv1.itemCharges()).isEqualByComparingTo("0.00");
    assertThat(inv1.shippingFee()).isEqualByComparingTo("0.00");
    assertThat(inv1.orderCharges()).isEqualByComparingTo("68.45");
    assertThat(inv1.amountDue()).isEqualByComparingTo("68.45");
  }

  /** Xưởng tách cột thì KHÔNG cộng thêm total (tránh tính hai lần). */
  @Test
  void xưởngTáchCột_khôngCộngThêmTotalAmount() {
    InvoicePackageProjection split = charge("INV-1", 1L, "10.00", "5.00", "1.00", "0.50");
    when(split.getTotalAmount()).thenReturn(new BigDecimal("16.50"));
    stub(split);

    CostInvoiceSummaryResponse inv1 = service().invoiceSummaries(JOB_ID).get(0);

    assertThat(inv1.orderCharges()).isEqualByComparingTo("16.50");
    assertThat(inv1.amountDue()).isEqualByComparingTo("16.50");
  }

  /** Package chỉ có ở file xưởng: 4 cột trống, chỉ có Total amount. */
  private static InvoicePackageProjection totalOnly(String invoiceNo, Long qty, String total) {
    InvoicePackageProjection p = pkg(invoiceNo, qty, null, null, null, null, null, 0);
    when(p.getTotalAmount()).thenReturn(new BigDecimal(total));
    return p;
  }

  private void stub(InvoicePackageProjection... packages) {
    when(recordRepository.findInvoicePackages(JOB_ID)).thenReturn(List.of(packages));
  }

  /** Package phải trả bình thường: không có dòng nào ở sheet refund. */
  private static InvoicePackageProjection charge(
      String invoiceNo, Long qty, String base, String ship, String label, String tax) {
    return pkg(invoiceNo, qty, base, ship, label, tax, null, 0);
  }

  /** Package CHỈ có ở sheet refund: 4 cột tiền là số bên sheet refund nên không tính phí. */
  private static InvoicePackageProjection refundOnly(String invoiceNo, String refundTotal) {
    return pkg(invoiceNo, 1L, "0.00", "0.00", "0.00", "0.00", refundTotal, 0);
  }

  /** Package có ở CẢ hai sheet: giữ phí bên invoice, đồng thời trừ tiền hoàn. */
  private static InvoicePackageProjection paidAndRefunded(
      String invoiceNo, Long qty, String base, String ship, String refundTotal) {
    return pkg(invoiceNo, qty, base, ship, "0.00", "0.00", refundTotal, 1);
  }

  private static InvoicePackageProjection pkg(
      String invoiceNo,
      Long quantity,
      String base,
      String ship,
      String label,
      String tax,
      String refundTotal,
      int paidAndRefunded) {
    InvoicePackageProjection p = mock(InvoicePackageProjection.class);
    when(p.getInvoiceNo()).thenReturn(invoiceNo);
    when(p.getQuantity()).thenReturn(quantity);
    when(p.getBaseCost()).thenReturn(base == null ? null : new BigDecimal(base));
    when(p.getShippingFee()).thenReturn(ship == null ? null : new BigDecimal(ship));
    when(p.getLabelFee()).thenReturn(label == null ? null : new BigDecimal(label));
    when(p.getTaxCost()).thenReturn(tax == null ? null : new BigDecimal(tax));
    when(p.getRefundTotalAmount())
        .thenReturn(refundTotal == null ? null : new BigDecimal(refundTotal));
    when(p.getPaidAndRefunded()).thenReturn(paidAndRefunded);
    return p;
  }
}

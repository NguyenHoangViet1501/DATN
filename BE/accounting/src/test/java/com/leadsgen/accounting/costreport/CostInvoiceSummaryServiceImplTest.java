package com.leadsgen.accounting.costreport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.costreport.CostRecordRepository.InvoicePackageProjection;
import com.leadsgen.accounting.costreport.dto.CostInvoiceSummaryResponse;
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
 * Tab "Tổng hợp invoice": mỗi số hoá đơn 1 thẻ, order charges = 4 dòng phí theo xưởng, amount due =
 * order charges − tiền hoàn.
 *
 * <p>Loại đơn suy từ hai cột {@code refund_total_amount} + {@code paid_and_refunded}, KHÔNG từ ghi
 * chú — projection còn không có ghi chú để đọc.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CostInvoiceSummaryServiceImplTest {

  private static final UUID JOB_ID = UUID.randomUUID();

  @Mock private CostRecordRepository recordRepository;

  private CostInvoiceSummaryServiceImpl service() {
    return new CostInvoiceSummaryServiceImpl(recordRepository);
  }

  /**
   * 1 package đã gom sẵn ở repository. {@code refundTotal} null = không có dòng nào ở sheet refund;
   * {@code paidAndRefunded} = 1 khi package có ở CẢ hai sheet.
   *
   * <p>Phải dựng XONG các projection rồi mới {@code when(findInvoicePackages(...))}: stub lồng
   * trong đối số của một stub khác làm Mockito báo UnfinishedStubbing.
   */
  private static InvoicePackageProjection pkg(
      String invoiceNo,
      Long quantity,
      String base,
      String ship,
      String label,
      String tax,
      String total,
      String refundTotal,
      int paidAndRefunded) {
    InvoicePackageProjection p = mock(InvoicePackageProjection.class);
    when(p.getInvoiceNo()).thenReturn(invoiceNo);
    when(p.getQuantity()).thenReturn(quantity);
    when(p.getBaseCost()).thenReturn(base == null ? null : new BigDecimal(base));
    when(p.getShippingFee()).thenReturn(ship == null ? null : new BigDecimal(ship));
    when(p.getLabelFee()).thenReturn(label == null ? null : new BigDecimal(label));
    when(p.getTaxCost()).thenReturn(tax == null ? null : new BigDecimal(tax));
    when(p.getTotalAmount()).thenReturn(total == null ? null : new BigDecimal(total));
    when(p.getRefundTotalAmount())
        .thenReturn(refundTotal == null ? null : new BigDecimal(refundTotal));
    when(p.getPaidAndRefunded()).thenReturn(paidAndRefunded);
    return p;
  }

  /** Package phải trả bình thường: không có dòng nào ở sheet refund. */
  private static InvoicePackageProjection charge(
      String invoiceNo, Long quantity, String base, String ship, String total) {
    return pkg(invoiceNo, quantity, base, ship, "0.00", "0.00", total, null, 0);
  }

  /** Dựng sẵn danh sách package rồi mới stub repository (xem {@link #pkg}). */
  private void givenPackages(InvoicePackageProjection... packages) {
    when(recordRepository.findInvoicePackages(JOB_ID)).thenReturn(List.of(packages));
  }

  @Test
  void congDonTheoHoaDon_orderChargesLaTongBonDongPhi() {
    givenPackages(
        pkg("INV-1", 3L, "10.00", "5.00", "1.50", "0.50", "17.00", null, 0),
        pkg("INV-1", 2L, "20.00", "6.00", "0.00", "1.00", "27.00", null, 0));

    List<CostInvoiceSummaryResponse> cards = service().invoiceSummaries(JOB_ID);

    assertThat(cards).hasSize(1);
    CostInvoiceSummaryResponse card = cards.get(0);
    assertThat(card.invoiceNo()).isEqualTo("INV-1");
    assertThat(card.packageCount()).isEqualTo(2);
    assertThat(card.itemCount()).isEqualTo(5L);
    assertThat(card.itemCharges()).isEqualByComparingTo("30.00");
    assertThat(card.shippingFee()).isEqualByComparingTo("11.00");
    assertThat(card.labelFee()).isEqualByComparingTo("1.50");
    assertThat(card.taxFee()).isEqualByComparingTo("1.50");
    assertThat(card.orderCharges()).isEqualByComparingTo("44.00");
    assertThat(card.refunds()).isEqualByComparingTo("0.00");
    assertThat(card.amountDue()).isEqualByComparingTo("44.00");
  }

  /**
   * Đơn CHỈ có ở sheet refund: 4 cột tiền của nó là số bên refund nên KHÔNG vào dòng phí (tránh trừ
   * đôi), chỉ vào dòng tiền hoàn.
   */
  @Test
  void donRefund_chiTinhTongTienHoan_khongVaoBonDongPhi() {
    givenPackages(
        charge("INV-1", 4L, "100.00", "10.00", "110.00"),
        pkg("INV-1", 1L, "-8.00", "-2.00", "0.00", "0.00", "-10.00", "-10.00", 0));

    CostInvoiceSummaryResponse card = service().invoiceSummaries(JOB_ID).get(0);

    assertThat(card.packageCount()).isEqualTo(1);
    assertThat(card.refundPackageCount()).isEqualTo(1);
    assertThat(card.itemCount()).isEqualTo(4L);
    assertThat(card.itemCharges()).isEqualByComparingTo("100.00");
    assertThat(card.orderCharges()).isEqualByComparingTo("110.00");
    assertThat(card.refunds()).isEqualByComparingTo("-10.00");
    assertThat(card.amountDue()).isEqualByComparingTo("100.00");
  }

  /** Tiền hoàn ghi DƯƠNG ở file xưởng vẫn phải trừ ra, không được cộng thêm vào amount due. */
  @Test
  void tienHoanGhiDuong_vanBiTruKhoiAmountDue() {
    givenPackages(
        charge("INV-1", 1L, "50.00", "0.00", "50.00"),
        pkg("INV-1", 1L, "5.00", "0.00", "0.00", "0.00", "5.00", "5.00", 0));

    CostInvoiceSummaryResponse card = service().invoiceSummaries(JOB_ID).get(0);

    assertThat(card.refunds()).isEqualByComparingTo("-5.00");
    assertThat(card.amountDue()).isEqualByComparingTo("45.00");
  }

  /**
   * Đơn "đã trả và refund" (có ở CẢ hai sheet): 4 dòng phí giữ số PHẢI TRẢ bên sheet invoice, ĐỒNG
   * THỜI tiền hoàn bên sheet refund phải được trừ ra ở dòng Refunds.
   */
  @Test
  void daTraVaRefund_vuaTinhPhiVuaTruTienHoan() {
    givenPackages(pkg("INV-1", 2L, "30.00", "0.00", "0.00", "0.00", "30.00", "12.00", 1));

    CostInvoiceSummaryResponse card = service().invoiceSummaries(JOB_ID).get(0);

    assertThat(card.packageCount()).isEqualTo(1);
    assertThat(card.refundPackageCount()).isEqualTo(1);
    assertThat(card.itemCharges()).isEqualByComparingTo("30.00");
    assertThat(card.orderCharges()).isEqualByComparingTo("30.00");
    assertThat(card.refunds()).isEqualByComparingTo("-12.00");
    assertThat(card.amountDue()).isEqualByComparingTo("18.00");
  }

  /**
   * Kỳ import TRƯỚC khi có cột {@code refund_total_amount}: đơn "đã trả và refund" còn cờ nên vẫn
   * tính phí đúng, chỉ chưa có số hoàn để trừ (phải áp lại file xưởng) — không được trừ bừa.
   */
  @Test
  void daTraVaRefund_chuaCoSoHoan_chiTinhPhi() {
    givenPackages(pkg("INV-1", 2L, "30.00", "0.00", "0.00", "0.00", "30.00", null, 1));

    CostInvoiceSummaryResponse card = service().invoiceSummaries(JOB_ID).get(0);

    assertThat(card.refundPackageCount()).isZero();
    assertThat(card.refunds()).isEqualByComparingTo("0.00");
    assertThat(card.amountDue()).isEqualByComparingTo("30.00");
  }

  /**
   * Kỳ CŨ (chưa áp lại file xưởng): đơn chỉ-có-ở-sheet-refund không còn dấu hiệu nào trong dữ liệu
   * nên bị tính như khoản phải trả. Hệ quả đã được chấp nhận — kỳ cũ muốn đúng thì nhập lại file
   * xưởng; đổi lại, sửa ghi chú không bao giờ làm đổi tiền.
   */
  @Test
  void kyCuChuaCoCotSoHoan_donRefundTinhNhuKhoanPhaiTra() {
    givenPackages(charge("INV-1", 1L, "0.00", "18.24", "18.24"));

    CostInvoiceSummaryResponse card = service().invoiceSummaries(JOB_ID).get(0);

    assertThat(card.refundPackageCount()).isZero();
    assertThat(card.shippingFee()).isEqualByComparingTo("18.24");
    assertThat(card.amountDue()).isEqualByComparingTo("18.24");
  }

  /**
   * Hai khoản hoàn TRÁI DẤU không được triệt tiêu nhau — chuẩn hoá từng khoản về âm rồi mới cộng.
   */
  @Test
  void haiKhoanHoanTraiDau_congDonTheoGiaTriTuyetDoi() {
    givenPackages(
        pkg("INV-1", 1L, "100.00", "0.00", "0.00", "0.00", "100.00", "-10.00", 1),
        pkg("INV-1", 1L, "4.00", "0.00", "0.00", "0.00", "4.00", "4.00", 0));

    CostInvoiceSummaryResponse card = service().invoiceSummaries(JOB_ID).get(0);

    assertThat(card.refundPackageCount()).isEqualTo(2);
    assertThat(card.refunds()).isEqualByComparingTo("-14.00");
    assertThat(card.amountDue()).isEqualByComparingTo("86.00");
  }

  /** Nhiều hoá đơn: sắp tăng dần, nhóm chưa có số hoá đơn (khoá rỗng) xếp CUỐI. */
  @Test
  void nhomChuaCoHoaDon_xepCuoiDanhSach() {
    givenPackages(
        charge(null, 1L, "1.00", null, "1.00"),
        charge("INV-2", 1L, "2.00", null, "2.00"),
        charge("  ", 1L, "3.00", null, "3.00"),
        charge("INV-1", 1L, "4.00", null, "4.00"));

    List<CostInvoiceSummaryResponse> cards = service().invoiceSummaries(JOB_ID);

    assertThat(cards)
        .extracting(CostInvoiceSummaryResponse::invoiceNo)
        .containsExactly("INV-1", "INV-2", "");
    // Hai package không có số hoá đơn (null và toàn khoảng trắng) gộp vào cùng một thẻ: 1.00 +
    // 3.00.
    assertThat(cards.get(2).itemCharges()).isEqualByComparingTo("4.00");
  }

  @Test
  void kyChuaCoDong_traVeDanhSachRong() {
    when(recordRepository.findInvoicePackages(JOB_ID)).thenReturn(List.of());

    assertThat(service().invoiceSummaries(JOB_ID)).isEmpty();
  }
}

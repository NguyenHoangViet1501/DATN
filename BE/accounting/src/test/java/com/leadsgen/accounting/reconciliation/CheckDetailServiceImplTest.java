package com.leadsgen.accounting.reconciliation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.location.LocationRepository;
import com.leadsgen.accounting.reconciliation.domain.OrderReconciliationResult;
import com.leadsgen.accounting.reconciliation.dto.CheckDetailRow;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Cột "Buyer Paid CMS" của báo cáo Check detail: khi nào cộng phí ProActive vào SELLER_PAID. */
@ExtendWith(MockitoExtension.class)
class CheckDetailServiceImplTest {

  private static final UUID JOB = UUID.randomUUID();

  @Mock private OrderReconciliationResultRepository resultRepository;
  @Mock private LocationRepository locationRepository;
  @Mock private CheckDetailNoteRepository noteRepository;
  private CheckDetailServiceImpl service;

  @BeforeEach
  void setUp() {
    // Dùng FactorySupResolver THẬT (không mock module mình viết) — chỉ mock repository.
    service =
        new CheckDetailServiceImpl(
            resultRepository, new FactorySupResolver(locationRepository), noteRepository);
  }

  @Test
  void cmsCongProActive_khiReportSellerPaidChuaGom() {
    // report 9.00 = base 7.00 + ship 2.00 (chưa gồm scan) → CMS = 9.00 + 0.50 = 9.50.
    stub(order("O1", "9.00", "7.00", "2.00", "0.00", "0.50"));

    CheckDetailRow row = firstRow();

    assertThat(row.buyerPaidCms()).isEqualByComparingTo("9.50");
    assertThat(row.diffSelfCms()).isEqualByComparingTo("0.00");
  }

  @Test
  void cmsKhongCongProActive_khiReportSellerPaidDaGom() {
    // A23195-CT-5833296: report 9.50 = base 7.00 + ship 2.00 + scan 0.50 (đã gồm) → CMS = 9.50,
    // KHÔNG độn lên 10.00 và không sinh chênh lệch ảo -0.50.
    stub(order("O1", "9.50", "7.00", "2.00", "0.00", "0.50"));

    CheckDetailRow row = firstRow();

    assertThat(row.buyerPaidCms()).isEqualByComparingTo("9.50");
    assertThat(row.diffSelfCms()).isEqualByComparingTo("0.00");
  }

  @Test
  void cmsGiuHanhViCu_khiDonLechKhongKetLuanDuoc() {
    // report 12.00 không khớp self (9.00) lẫn self+scan (9.50) → không kết luận được → giữ cộng scan.
    stub(order("O1", "12.00", "7.00", "2.00", "0.00", "0.50"));

    assertThat(firstRow().buyerPaidCms()).isEqualByComparingTo("12.50");
  }

  @Test
  void cmsGiuNguyen_khiDonKhongCoProActive() {
    stub(order("O1", "9.00", "7.00", "2.00", "0.00", "0.00"));

    assertThat(firstRow().buyerPaidCms()).isEqualByComparingTo("9.00");
  }

  private CheckDetailRow firstRow() {
    return service.getCheckDetail(JOB, null, null).get(0);
  }

  private void stub(OrderReconciliationResult r) {
    when(locationRepository.findByTagIsNotNullOrderByTagAscNameAsc()).thenReturn(List.of());
    when(noteRepository.findByJobId(JOB)).thenReturn(List.of());
    when(resultRepository.findByJobId(JOB)).thenReturn(List.of(r));
  }

  private static OrderReconciliationResult order(
      String orderId,
      String sellerPaidSystem,
      String baseSelf,
      String shipSelf,
      String taxSelf,
      String scanSelf) {
    BigDecimal base = new BigDecimal(baseSelf);
    BigDecimal ship = new BigDecimal(shipSelf);
    BigDecimal tax = new BigDecimal(taxSelf);
    BigDecimal scan = new BigDecimal(scanSelf);
    return OrderReconciliationResult.builder()
        .orderId(orderId)
        .sellerId("A1")
        .sellerTier(2)
        .partnerName("Swift POD TTS")
        .paymentDate(LocalDateTime.of(2026, 8, 9, 23, 19))
        .sellerPaidSystem(new BigDecimal(sellerPaidSystem))
        .selfTotal(base.add(ship).add(tax))
        .baseSelf(base)
        .shipSelf(ship)
        .taxSelf(tax)
        .scanSelf(scan)
        // buyer paid tự tính = base + ship + tax + scan (discount = 0)
        .buyerPaidSelf(base.add(ship).add(tax).add(scan))
        .discount(BigDecimal.ZERO)
        .status("MATCHED")
        .build();
  }
}

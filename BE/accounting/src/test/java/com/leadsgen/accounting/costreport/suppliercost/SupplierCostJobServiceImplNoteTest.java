package com.leadsgen.accounting.costreport.suppliercost;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.costreport.suppliercost.SupplierCostRecordRepository.RefundFlags;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Nhãn hệ thống ("refund" / "đã trả và refund") KHÔNG xoá được — giống đối soát giá vốn cũ: kế toán
 * gõ thêm thì nhãn đứng trước, xoá trắng thì nhãn quay lại. Nhãn suy từ DỮ LIỆU, không từ chữ trong
 * ghi chú cũ.
 */
@ExtendWith(MockitoExtension.class)
class SupplierCostJobServiceImplNoteTest {

  private static final String ORDER = "OD1";
  private static final String PKG = "PKG1";

  @Mock private SupplierCostImportJobRepository jobRepository;
  @Mock private SupplierCostRecordRepository recordRepository;
  @Mock private SupplierCostReconService reconService;
  @Mock private org.springframework.context.ApplicationEventPublisher eventPublisher;

  @InjectMocks private SupplierCostJobServiceImpl service;

  private final UUID jobId = UUID.randomUUID();

  @Test
  void gõGhiChúVàoĐơnRefund_nhãnĐứngTrước() {
    flags(null, 5.00);

    service.saveNote(jobId, ORDER, PKG, "đã đối chiếu với xưởng");

    verifyNote("refund đã đối chiếu với xưởng");
  }

  @Test
  void xoáTrắngGhiChúĐơnRefund_nhãnQuayLại() {
    flags(null, 5.00);

    service.saveNote(jobId, ORDER, PKG, "   ");

    verifyNote("refund");
  }

  @Test
  void đơnĐãTrảVàRefund_dùngNhãnRiêng() {
    flags(1, 5.00);

    service.saveNote(jobId, ORDER, PKG, "check lại");

    verifyNote("đã trả và refund check lại");
  }

  @Test
  void kếToánGõLạiNhãn_khôngNhânĐôi() {
    flags(null, 5.00);

    service.saveNote(jobId, ORDER, PKG, "Refund rồi nhé");

    verifyNote("Refund rồi nhé");
  }

  @Test
  void đơnPhảiTrảBìnhThường_khôngGắnNhãn_xoáLàSạch() {
    flags(null, null);

    service.saveNote(jobId, ORDER, PKG, "ghi chú tay");
    verifyNote("ghi chú tay");

    service.saveNote(jobId, ORDER, PKG, "");
    verify(recordRepository).updateNote(eq(jobId), eq(ORDER), eq(PKG), eq(null));
  }

  @Test
  void đơnThườngGõNhầmChữRefund_xoáĐượcVìNhãnSuyTừDữLiệu() {
    flags(null, null);

    service.saveNote(jobId, ORDER, PKG, "");

    verify(recordRepository).updateNote(eq(jobId), eq(ORDER), eq(PKG), eq(null));
  }

  /**
   * @param paidAndRefunded 1 = có ở cả 2 sheet; refundTotal null = không có dòng ở sheet refund
   */
  private void flags(Integer paidAndRefunded, Double refundTotal) {
    RefundFlags f =
        new RefundFlags() {
          @Override
          public BigDecimal getRefundTotalAmount() {
            return refundTotal == null ? null : BigDecimal.valueOf(refundTotal);
          }

          @Override
          public Integer getPaidAndRefunded() {
            return paidAndRefunded;
          }
        };
    when(recordRepository.findRefundFlags(jobId, ORDER, PKG)).thenReturn(f);
  }

  private void verifyNote(String expected) {
    verify(recordRepository).updateNote(eq(jobId), eq(ORDER), eq(PKG), eq(expected));
  }
}

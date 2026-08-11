package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.CostRecordRepository.InvoicePackageProjection;
import com.leadsgen.accounting.costreport.dto.CostInvoiceSummaryResponse;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dựng các thẻ "Invoice summary": gom số tiền THEO XƯỞNG của kỳ theo từng {@code invoice_no}.
 *
 * <p>Repository đã gom sẵn theo PACKAGE (số xưởng lặp trên mọi dòng của package nên phải {@code
 * max} trước, xem {@link CostRecordRepository#findInvoicePackages}), ở đây chỉ cộng dồn package lại
 * nên không lo nhân trùng theo số line-item.
 *
 * <p>Loại đơn suy từ HAI CỘT, không đọc ghi chú: {@code refund_total_amount} (có dòng ở sheet
 * refund hay không) và {@code paid_and_refunded} (có ở cả hai sheet hay không). Ghi chú là ô kế
 * toán sửa được nên không dùng làm nguồn sự thật cho tiền.
 */
@Service
@RequiredArgsConstructor
public class CostInvoiceSummaryServiceImpl implements CostInvoiceSummaryService {

  private final CostRecordRepository recordRepository;

  @Override
  @Transactional(readOnly = true)
  public List<CostInvoiceSummaryResponse> invoiceSummaries(UUID jobId) {
    Map<String, InvoiceAccumulator> byInvoice = new HashMap<>();
    for (InvoicePackageProjection pkg : recordRepository.findInvoicePackages(jobId)) {
      byInvoice
          .computeIfAbsent(invoiceKey(pkg.getInvoiceNo()), key -> new InvoiceAccumulator())
          .add(pkg);
    }
    return byInvoice.entrySet().stream()
        // Nhóm chưa có số hoá đơn (khoá rỗng) xếp CUỐI, còn lại theo số hoá đơn tăng dần.
        .sorted(
            Comparator.<Map.Entry<String, InvoiceAccumulator>, Boolean>comparing(
                    entry -> entry.getKey().isEmpty())
                .thenComparing(Map.Entry::getKey))
        .map(entry -> entry.getValue().toResponse(entry.getKey()))
        .toList();
  }

  /** null/rỗng → chuỗi rỗng = nhóm "chưa có hoá đơn"; còn lại bỏ khoảng trắng hai đầu. */
  private static String invoiceKey(String invoiceNo) {
    return invoiceNo == null ? "" : invoiceNo.trim();
  }

  private static BigDecimal nullToZero(BigDecimal value) {
    return value == null ? BigDecimal.ZERO : value;
  }

  /** Bộ cộng dồn của MỘT hoá đơn — tách đơn tính phí và đơn refund thành hai nhóm. */
  private static final class InvoiceAccumulator {

    private int packageCount;
    private int refundPackageCount;
    private long itemCount;
    private BigDecimal itemCharges = BigDecimal.ZERO;
    private BigDecimal shippingFee = BigDecimal.ZERO;
    private BigDecimal labelFee = BigDecimal.ZERO;
    private BigDecimal taxFee = BigDecimal.ZERO;
    private BigDecimal refunds = BigDecimal.ZERO;

    void add(InvoicePackageProjection pkg) {
      BigDecimal refund = pkg.getRefundTotalAmount();
      boolean paidAndRefunded = pkg.getPaidAndRefunded() != null && pkg.getPaidAndRefunded() != 0;
      if (refund != null && !paidAndRefunded) {
        // Đơn CHỈ có ở sheet refund: KHÔNG tính phí (4 cột tiền của nó vốn là số bên sheet refund),
        // chỉ cộng TỔNG tiền hoàn — không tách base/ship/label/tax (yêu cầu kế toán).
        refundPackageCount++;
        addRefund(refund);
        return;
      }
      packageCount++;
      itemCount += pkg.getQuantity() == null ? 0L : pkg.getQuantity();
      itemCharges = itemCharges.add(nullToZero(pkg.getBaseCost()));
      shippingFee = shippingFee.add(nullToZero(pkg.getShippingFee()));
      labelFee = labelFee.add(nullToZero(pkg.getLabelFee()));
      taxFee = taxFee.add(nullToZero(pkg.getTaxCost()));
      // Đơn "đã trả và refund" (có ở CẢ hai sheet): 4 dòng phí giữ số PHẢI TRẢ bên sheet invoice
      // như
      // trên, nhưng tiền đã được hoàn lại nên vẫn phải trừ ra ở dòng Refunds. Kỳ import trước khi
      // có
      // cột refund_total_amount thì chưa có số hoàn (áp lại file xưởng mới có) → chỉ tính phí.
      if (refund != null && refund.signum() != 0) {
        refundPackageCount++;
        addRefund(refund);
      }
    }

    /**
     * Cộng thêm một khoản hoàn. Dấu ở file xưởng không nhất quán (có kỳ ghi âm, có kỳ ghi dương)
     * nên chuẩn hoá TỪNG khoản về ÂM — nếu chỉ chuẩn hoá ở tổng thì hai khoản trái dấu triệt tiêu
     * nhau.
     */
    private void addRefund(BigDecimal amount) {
      if (amount == null) {
        return;
      }
      refunds = refunds.add(amount.abs().negate());
    }

    CostInvoiceSummaryResponse toResponse(String invoiceNo) {
      BigDecimal orderCharges = itemCharges.add(shippingFee).add(labelFee).add(taxFee);
      // refunds đã là số ÂM (chuẩn hoá ở addRefund) nên CỘNG chính là trừ ra khỏi amount due.
      return new CostInvoiceSummaryResponse(
          invoiceNo,
          packageCount,
          refundPackageCount,
          itemCount,
          itemCharges,
          shippingFee,
          labelFee,
          taxFee,
          orderCharges,
          refunds,
          orderCharges.add(refunds));
    }
  }
}

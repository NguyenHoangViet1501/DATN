package com.leadsgen.accounting.costreport.suppliercost;

import com.leadsgen.accounting.costreport.dto.CostInvoiceSummaryResponse;
import com.leadsgen.accounting.costreport.suppliercost.SupplierCostRecordRepository.InvoicePackageProjection;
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
 * Dựng các thẻ "Invoice summary" cho lần đối soát giá vốn TỰ TÍNH: gom số tiền THEO XƯỞNG (file
 * invoice xưởng) của lần đó theo từng {@code invoice_no}.
 *
 * <p>Số hiển thị là SỐ XƯỞNG chứ không phải số tự tính — thẻ này trả lời "hoá đơn này xưởng đòi bao
 * nhiêu", giống hệt tab cùng tên của luồng Import report. Phần so số tự tính vẫn nằm ở bảng chi
 * tiết.
 *
 * <p>Cách tính soi gương {@code CostInvoiceSummaryServiceImpl} (Import report) để hai tab ra cùng
 * một con số cho cùng một hoá đơn. Cố ý VIẾT RIÊNG chứ không dùng chung: hai luồng đọc hai bảng
 * record khác nhau, và §1.5.2 chấp nhận bản sao thứ 2 — gom chung chỉ khi có luồng thứ 3.
 *
 * <p>Repository đã gom sẵn theo PACKAGE (số xưởng lặp trên mọi dòng của package nên phải {@code
 * max} trước, xem {@link SupplierCostRecordRepository#findInvoicePackages}), ở đây chỉ cộng dồn
 * package lại nên không lo nhân trùng theo số line-item.
 */
@Service
@RequiredArgsConstructor
public class SupplierCostInvoiceSummaryServiceImpl implements SupplierCostInvoiceSummaryService {

  private final SupplierCostRecordRepository recordRepository;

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

  /** Package mà file xưởng chỉ khai Total amount, 4 cột chi tiết đều trống. */
  private static boolean unsplit(InvoicePackageProjection pkg) {
    return pkg.getTotalAmount() != null
        && pkg.getBaseCost() == null
        && pkg.getShippingFee() == null
        && pkg.getLabelFee() == null
        && pkg.getTaxCost() == null;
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

    /** Tiền của package mà xưởng CHỈ ghi Total amount (không tách 4 cột) — xem {@link #add}. */
    private BigDecimal unsplitCharges = BigDecimal.ZERO;

    void add(InvoicePackageProjection pkg) {
      BigDecimal refund = pkg.getRefundTotalAmount();
      boolean paidAndRefunded = pkg.getPaidAndRefunded() != null && pkg.getPaidAndRefunded() != 0;
      if (refund != null && !paidAndRefunded) {
        // Package CHỈ có ở sheet refund: KHÔNG tính phí (4 cột tiền của nó vốn là số bên sheet
        // refund), chỉ cộng TỔNG tiền hoàn — không tách base/ship/label/tax (yêu cầu kế toán).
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
      // Xét theo DỮ LIỆU của chính package này, không theo tên xưởng: file nào khai đủ 4 cột thì 4
      // dòng trên đã cộng đúng và nhánh này không chạy. Chỉ package mà file BỎ TRỐNG cả 4 cột (chỉ
      // có Total amount) mới vào đây — bỏ qua thì thẻ hoá đơn ra 0 dù xưởng đang đòi tiền thật.
      if (unsplit(pkg)) {
        unsplitCharges = unsplitCharges.add(nullToZero(pkg.getTotalAmount()));
      }
      // Package "đã trả và refund" (có ở CẢ hai sheet): 4 dòng phí giữ số PHẢI TRẢ bên sheet
      // invoice như trên, nhưng tiền đã được hoàn lại nên vẫn phải trừ ra ở dòng Refunds.
      if (refund != null && refund.signum() != 0) {
        refundPackageCount++;
        addRefund(refund);
      }
    }

    /**
     * Cộng thêm một khoản hoàn. Dấu ở file xưởng không nhất quán (có kỳ ghi âm, có kỳ ghi dương)
     * nên chuẩn hoá TỪNG khoản về ÂM — chỉ chuẩn hoá ở tổng thì hai khoản trái dấu triệt tiêu nhau.
     */
    private void addRefund(BigDecimal amount) {
      if (amount == null) {
        return;
      }
      refunds = refunds.add(amount.abs().negate());
    }

    CostInvoiceSummaryResponse toResponse(String invoiceNo) {
      BigDecimal orderCharges =
          itemCharges.add(shippingFee).add(labelFee).add(taxFee).add(unsplitCharges);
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

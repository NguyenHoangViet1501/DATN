package com.leadsgen.accounting.costreport.suppliercost;

import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostRecord;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierReconStatus;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Tính lại phần THEO PACKAGE cho mọi dòng của 1 lần đối soát: tổng số TỰ TÍNH, chênh lệch với số
 * xưởng và trạng thái. Giá trị package lặp trên mọi dòng của package (FE hiển thị 1 lần ở dòng đầu)
 * — giữ đúng cách của luồng giá vốn cũ.
 *
 * <p>Ba luật:
 *
 * <ul>
 *   <li>Package có BẤT KỲ dòng nào không tra được giá → {@link SupplierReconStatus#MISSING_PRICE},
 *       KHÔNG đối soát (chênh lệch để trống) — số đã tính được vẫn hiển thị để dò.
 *   <li>Chưa áp file xưởng → chênh lệch null, trạng thái {@link SupplierReconStatus#NO_INFO}.
 *   <li>Đã có số xưởng → chênh lệch = tổng tự tính − số xưởng, trạng thái suy từ 5 chênh lệch.
 *   <li>File xưởng CHỈ ghi Total amount (không tách base/ship/label/tax) → chỉ đối soát cột TỔNG, 4
 *       chênh lệch cột để trống (số tự tính từng cột vẫn hiển thị).
 *   <li>Package có ở CẢ sheet invoice VÀ sheet refund → đã trả rồi được hoàn: 5 chênh lệch = 0 và
 *       trạng thái MATCHED (không phải null — null nghĩa là "chưa có thông tin").
 * </ul>
 */
public final class SupplierCostPackageRecalculator {

  private SupplierCostPackageRecalculator() {}

  /** Thống kê 1 lần chạy: số package theo trạng thái + số dòng thiếu giá. */
  public record Summary(
      int packagesTotal,
      int packagesMatched,
      int packagesMismatch,
      int packagesMissingPrice,
      int linesMissingPrice) {}

  public static Summary recompute(List<SupplierCostRecord> records) {
    Map<String, List<SupplierCostRecord>> byPackage =
        records.stream()
            .collect(
                Collectors.groupingBy(
                    SupplierCostRecord::getPackageId, LinkedHashMap::new, Collectors.toList()));
    int matched = 0;
    int mismatch = 0;
    int missingPrice = 0;
    int linesMissingPrice = 0;
    for (List<SupplierCostRecord> group : byPackage.values()) {
      long unpriced = group.stream().filter(r -> !r.isPriced()).count();
      linesMissingPrice += (int) unpriced;
      SupplierReconStatus status = recomputeGroup(group, unpriced > 0);
      switch (status) {
        case MATCHED -> matched++;
        case MISMATCH -> mismatch++;
        case MISSING_PRICE -> missingPrice++;
        default -> {
          /* NO_INFO: chưa áp file xưởng */
        }
      }
    }
    return new Summary(byPackage.size(), matched, mismatch, missingPrice, linesMissingPrice);
  }

  private static SupplierReconStatus recomputeGroup(
      List<SupplierCostRecord> group, boolean hasMissingPrice) {
    BigDecimal pkgBase = sum(group, SupplierCostRecord::getSelfBase);
    BigDecimal pkgShip = sum(group, SupplierCostRecord::getSelfShip);
    BigDecimal pkgLabel = sum(group, SupplierCostRecord::getSelfLabel);
    BigDecimal pkgTax = sum(group, SupplierCostRecord::getSelfTax);
    BigDecimal pkgTotal = pkgBase.add(pkgShip).add(pkgLabel).add(pkgTax);

    SupplierCostRecord head = group.get(0);
    boolean hasWorkshop =
        head.getBaseCost() != null
            || head.getShippingFee() != null
            || head.getLabelFee() != null
            || head.getTaxCost() != null
            || head.getTotalAmount() != null;
    boolean recon = hasWorkshop && !hasMissingPrice;
    // File xưởng chỉ ghi TỔNG → không có gì để so từng cột, chỉ đối soát ở cột tổng.
    boolean columnRecon = recon && !workshopTotalOnly(head);

    BigDecimal baseDiff = columnRecon ? diff(pkgBase, head.getBaseCost()) : null;
    BigDecimal shipDiff = columnRecon ? diff(pkgShip, head.getShippingFee()) : null;
    BigDecimal labelDiff = columnRecon ? diff(pkgLabel, head.getLabelFee()) : null;
    BigDecimal taxDiff = columnRecon ? diff(pkgTax, head.getTaxCost()) : null;
    BigDecimal totalDiff = recon ? diff(pkgTotal, head.getTotalAmount()) : null;
    SupplierReconStatus status =
        hasMissingPrice
            ? SupplierReconStatus.MISSING_PRICE
            : SupplierReconStatus.of(baseDiff, shipDiff, labelDiff, taxDiff, totalDiff);

    // Đã trả rồi được hoàn → tiền đã về, không còn gì để soi: chênh lệch 0 và KHỚP.
    if (head.isPaidAndRefunded()) {
      baseDiff = BigDecimal.ZERO;
      shipDiff = BigDecimal.ZERO;
      labelDiff = BigDecimal.ZERO;
      taxDiff = BigDecimal.ZERO;
      totalDiff = BigDecimal.ZERO;
      status = SupplierReconStatus.MATCHED;
    }

    for (SupplierCostRecord record : group) {
      record.setPkgSelfBase(pkgBase);
      record.setPkgSelfShip(pkgShip);
      record.setPkgSelfLabel(pkgLabel);
      record.setPkgSelfTax(pkgTax);
      record.setPkgSelfTotal(pkgTotal);
      record.setBaseDiff(baseDiff);
      record.setShipDiff(shipDiff);
      record.setLabelDiff(labelDiff);
      record.setTaxDiff(taxDiff);
      record.setTotalDiff(totalDiff);
      record.setReconStatus(status);
    }
    return status;
  }

  /** File xưởng chỉ ghi Total amount cho package này (4 cột chi tiết đều trống)? */
  private static boolean workshopTotalOnly(SupplierCostRecord head) {
    return head.getTotalAmount() != null
        && head.getBaseCost() == null
        && head.getShippingFee() == null
        && head.getLabelFee() == null
        && head.getTaxCost() == null;
  }

  private static BigDecimal sum(
      List<SupplierCostRecord> group,
      java.util.function.Function<SupplierCostRecord, BigDecimal> field) {
    BigDecimal total = BigDecimal.ZERO;
    for (SupplierCostRecord record : group) {
      BigDecimal value = field.apply(record);
      if (value != null) {
        total = total.add(value);
      }
    }
    return total;
  }

  /** Chênh lệch = tự tính − xưởng; xưởng chưa báo cột đó → null (FE hiện "—"). */
  private static BigDecimal diff(BigDecimal self, BigDecimal workshop) {
    return workshop == null ? null : self.subtract(workshop);
  }
}

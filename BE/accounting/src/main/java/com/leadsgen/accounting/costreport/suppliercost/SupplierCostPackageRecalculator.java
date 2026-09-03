package com.leadsgen.accounting.costreport.suppliercost;

import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostRecord;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierReconStatus;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
 *   <li>File xưởng có tách cột nhưng bỏ TRỐNG một cột (vd không khai tax) → cột đó hiểu là xưởng
 *       không tính phí, tức 0, nên vẫn ra chênh lệch. Xem {@link #columnDiff}.
 *   <li>Package có ở CẢ sheet invoice VÀ sheet refund → đã trả rồi được hoàn: 5 chênh lệch = 0 và
 *       trạng thái MATCHED (không phải null — null nghĩa là "chưa có thông tin").
 *   <li>Dòng thêm sau khi đã áp file xưởng (import bổ sung report) được chép số xưởng — kể cả
 *       Invoice no. — từ dòng cũ của cùng package. Xem {@link #carryWorkshopValues}.
 *   <li>Package CHỈ có ở file xưởng (report không có đơn này) → phần tự tính và cả 5 chênh lệch để
 *       TRỐNG, trạng thái {@link SupplierReconStatus#NO_INFO}; số xưởng giữ nguyên để kế toán còn
 *       thấy mình đang bị đòi tiền cho package nào. Xem {@link #clearSelfSide}. Report bổ sung SAU
 *       mang đơn đó về thì dòng giữ chỗ bị gỡ — xem {@link #pruneWorkshopOnly}.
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
      // Package CHỈ có ở file xưởng (report không có đơn này) → không có số tự tính nào để so.
      if (group.stream().noneMatch(SupplierCostPackageRecalculator::isReportLine)) {
        clearSelfSide(group);
        continue;
      }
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

  /**
   * Dòng đến từ SALE REPORT (có order id hoặc SKU). Ngược lại là dòng "chỉ có ở file xưởng" — bản
   * ghi giữ chỗ do {@code SupplierCostReconServiceImpl#applyWorkshopFile} tạo cho package mà xưởng
   * xuất hoá đơn nhưng report không có, để kế toán còn thấy số xưởng thay vì mất hẳn.
   */
  public static boolean isReportLine(SupplierCostRecord record) {
    return isFilled(record.getOrderId()) || isFilled(record.getSku());
  }

  private static boolean isFilled(String value) {
    return value != null && !value.isBlank();
  }

  /**
   * Gỡ dòng giữ chỗ đã THỪA: package trước đó chỉ có ở file xưởng, sau đó report được bổ sung nên
   * đã có dòng thật. Chuyển số xưởng sang dòng report TRƯỚC khi gỡ (không thì package mất sạch số
   * xưởng và tụt về {@code NO_INFO} dù đã áp file), rồi xoá dòng giữ chỗ khỏi {@code records}.
   *
   * <p>Trả về danh sách dòng cần XOÁ khỏi DB — tầng service tự gọi repository, class này thuần tính
   * toán (§1.5.1). Gọi trước {@link #recompute} và gọi lại nhiều lần không đổi kết quả.
   */
  public static List<SupplierCostRecord> pruneWorkshopOnly(List<SupplierCostRecord> records) {
    Map<String, List<SupplierCostRecord>> byPackage =
        records.stream()
            .collect(
                Collectors.groupingBy(
                    SupplierCostRecord::getPackageId, LinkedHashMap::new, Collectors.toList()));
    List<SupplierCostRecord> obsolete = new ArrayList<>();
    for (List<SupplierCostRecord> group : byPackage.values()) {
      if (group.stream().noneMatch(SupplierCostPackageRecalculator::isReportLine)) {
        continue; // package vẫn CHỈ có ở file xưởng → giữ dòng giữ chỗ để còn hiển thị
      }
      List<SupplierCostRecord> placeholders = group.stream().filter(r -> !isReportLine(r)).toList();
      if (placeholders.isEmpty()) {
        continue;
      }
      carryWorkshopValues(group);
      obsolete.addAll(placeholders);
    }
    // Xoá theo IDENTITY, không theo equals: SupplierCostRecord so bằng id, mà dòng chưa lưu đều có
    // id null nên removeAll(...) sẽ gỡ luôn cả dòng report của package.
    Set<SupplierCostRecord> drop = Collections.newSetFromMap(new IdentityHashMap<>());
    drop.addAll(obsolete);
    records.removeIf(drop::contains);
    return obsolete;
  }

  /** Package chỉ có ở file xưởng: phần tự tính + 5 chênh lệch để TRỐNG, số xưởng giữ nguyên. */
  private static void clearSelfSide(List<SupplierCostRecord> group) {
    for (SupplierCostRecord record : group) {
      record.setPkgSelfBase(null);
      record.setPkgSelfShip(null);
      record.setPkgSelfLabel(null);
      record.setPkgSelfTax(null);
      record.setPkgSelfTotal(null);
      record.setBaseDiff(null);
      record.setShipDiff(null);
      record.setLabelDiff(null);
      record.setTaxDiff(null);
      record.setTotalDiff(null);
      record.setReconStatus(SupplierReconStatus.NO_INFO);
    }
  }

  private static SupplierReconStatus recomputeGroup(
      List<SupplierCostRecord> group, boolean hasMissingPrice) {
    carryWorkshopValues(group);
    fillPartner(group);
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

    BigDecimal baseDiff = columnRecon ? columnDiff(pkgBase, head.getBaseCost()) : null;
    BigDecimal shipDiff = columnRecon ? columnDiff(pkgShip, head.getShippingFee()) : null;
    BigDecimal labelDiff = columnRecon ? columnDiff(pkgLabel, head.getLabelFee()) : null;
    BigDecimal taxDiff = columnRecon ? columnDiff(pkgTax, head.getTaxCost()) : null;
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

  /**
   * Số xưởng LẶP trên mọi dòng của package (xem javadoc {@link SupplierCostRecord}). Dòng thêm SAU
   * khi đã áp file xưởng — import bổ sung Sale report — chưa có các cột này, nên phải chép từ dòng
   * đã có trong cùng package.
   *
   * <p>Không chép thì: cột Invoice no. / tiền xưởng của dòng mới trống, và nếu dòng mới lọt lên đầu
   * nhóm thì {@code hasWorkshop} bên dưới đọc trúng dòng rỗng → cả package tụt về {@link
   * SupplierReconStatus#NO_INFO} dù file xưởng đã áp. Đối soát giá vốn cũ xử lý ca này bằng {@code
   * CostReportImportServiceImpl#carryWorkshopValues}; đây là bản cho luồng tự tính.
   *
   * <p>Chép theo TỪNG TRƯỜNG (chỉ khi đích đang null) nên gọi lại nhiều lần không đổi kết quả, và
   * cột xưởng không khai (vd shipping fee) vẫn giữ null đúng như file.
   */
  private static void carryWorkshopValues(List<SupplierCostRecord> group) {
    SupplierCostRecord source =
        group.stream()
            .filter(SupplierCostPackageRecalculator::hasWorkshopValue)
            .findFirst()
            .orElse(null);
    if (source == null) {
      return; // Package chưa có số xưởng → không có gì để chép.
    }
    for (SupplierCostRecord record : group) {
      if (record == source) {
        continue;
      }
      if (record.getBaseCost() == null) {
        record.setBaseCost(source.getBaseCost());
      }
      if (record.getShippingFee() == null) {
        record.setShippingFee(source.getShippingFee());
      }
      if (record.getLabelFee() == null) {
        record.setLabelFee(source.getLabelFee());
      }
      if (record.getTaxCost() == null) {
        record.setTaxCost(source.getTaxCost());
      }
      if (record.getTotalAmount() == null) {
        record.setTotalAmount(source.getTotalAmount());
      }
      if (record.getInvoiceNo() == null) {
        record.setInvoiceNo(source.getInvoiceNo());
      }
      if (record.getRefundTotalAmount() == null) {
        record.setRefundTotalAmount(source.getRefundTotalAmount());
      }
      if (!record.isPaidAndRefunded()) {
        record.setPaidAndRefunded(source.isPaidAndRefunded());
      }
    }
  }

  /**
   * Partner của dòng suy từ SKU nên dòng KHÔNG resolve được variant sẽ trống. Lấp bằng partner của
   * dòng khác trong CÙNG package (cùng package = cùng xưởng giao) để cột Partner không rỗng chỉ vì
   * dòng đầu nhóm là dòng thiếu giá. Chỉ ghi vào ô đang null nên gọi lại nhiều lần không đổi kết
   * quả.
   */
  private static void fillPartner(List<SupplierCostRecord> group) {
    String partner =
        group.stream()
            .map(SupplierCostRecord::getPartner)
            .filter(p -> p != null && !p.isBlank())
            .findFirst()
            .orElse(null);
    if (partner == null) {
      return;
    }
    for (SupplierCostRecord record : group) {
      if (record.getPartner() == null || record.getPartner().isBlank()) {
        record.setPartner(partner);
      }
    }
  }

  /** Dòng đã mang số của file xưởng (bất kỳ cột nào xưởng ghi ra)? */
  private static boolean hasWorkshopValue(SupplierCostRecord r) {
    return r.getBaseCost() != null
        || r.getShippingFee() != null
        || r.getLabelFee() != null
        || r.getTaxCost() != null
        || r.getTotalAmount() != null
        || r.getInvoiceNo() != null
        || r.getRefundTotalAmount() != null;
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

  /**
   * Chênh lệch của 1 CỘT CHI TIẾT (base/ship/label/tax) — chỉ gọi khi file xưởng đã khai ít nhất
   * một cột chi tiết cho package này.
   *
   * <p>Ô TRỐNG ở đây nghĩa là xưởng KHÔNG tính phí đó, tức bằng 0 — không phải "chưa có thông tin".
   * Trả null như trước thì phần lệch biến mất khỏi cột (và khỏi hàng TỔNG, vì hàm cộng bỏ qua
   * null): job có tax tự tính 53.57 mà xưởng bỏ trống cột tax thì cột "Chênh lệch tax" hiện "—" và
   * tổng ra 0.00, chỉ còn soi gián tiếp được ở cột "Chênh lệch tổng".
   */
  private static BigDecimal columnDiff(BigDecimal self, BigDecimal workshop) {
    return self.subtract(workshop == null ? BigDecimal.ZERO : workshop);
  }

  /** Chênh lệch = tự tính − xưởng; xưởng chưa báo cột đó → null (FE hiện "—"). */
  private static BigDecimal diff(BigDecimal self, BigDecimal workshop) {
    return workshop == null ? null : self.subtract(workshop);
  }
}

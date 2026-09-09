package com.leadsgen.accounting.costreport.suppliercost;

import com.leadsgen.accounting.costreport.calc.SupplierCostLine;
import com.leadsgen.accounting.costreport.calc.SupplierCostLineResult;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostRecord;
import com.leadsgen.accounting.salereport.parse.ParsedSaleRow;
import java.util.UUID;

/**
 * Dựng 1 dòng {@link SupplierCostRecord} = dữ kiện đơn (Sale report) + số TỰ TÍNH. Dòng chưa tính
 * được giá vẫn LƯU (kèm {@code missing_reason}) để kế toán thấy package hụt vì SKU nào.
 */
final class SupplierCostRecordFactory {

  private SupplierCostRecordFactory() {}

  static SupplierCostRecord of(
      ParsedSaleRow row,
      SupplierCostLine line,
      SupplierCostLineResult result,
      SupplierCostContext ctx,
      UUID jobId,
      String sourceFile) {
    // Lấy variant/xưởng/mặt in/dịch vụ TỪ DÒNG ĐÃ TÍNH, không resolve lại — số lưu phải khớp đúng
    // dữ kiện mà công thức đã dùng.
    String locationId = line == null ? null : line.locationId();
    SupplierCostRecord record =
        SupplierCostRecord.builder()
            .importJobId(jobId)
            .orderId(nz(row.orderId()))
            .packageId(nz(row.packageId()))
            .shippingSeq(nz(row.shippingSeq()))
            .sku(nz(row.sku()))
            .ffSku(row.ffSku())
            .state(row.status())
            .locationId(locationId)
            .workshopTag(ctx.workshopTagOf(locationId))
            // Partner suy từ SKU (variant → location → gom nhóm), KHÔNG lấy cột Partner file xưởng.
            .partner(ctx.partnerOf(locationId))
            .qty(line == null ? (row.qty() == null ? 1 : row.qty()) : line.qty())
            .variantId(line == null ? null : line.variantId())
            .sideFront(line == null ? 0 : line.sides().front())
            .sideBack(line == null ? 0 : line.sides().back())
            .sideOther(line == null ? 0 : line.sides().other())
            .svcPriority(line != null && line.services().priority())
            .svcLabel(line != null && line.services().orderWithLabel())
            .svcProactive(line != null && line.services().proactiveTracking())
            .country(row.country())
            .addState(row.addState())
            .shippingMethod(row.shippingMethod())
            .shippingGroup(row.shippingGroup())
            .paymentDate(row.paymentDate())
            .acceptedDate(row.acceptedDate())
            // Hai cờ thuế: lưu để tính lại theo đợt giá khác vẫn ra đúng thuế như lần đầu.
            .sellerId(row.sellerId())
            .iossExempt(line == null ? null : line.tax().iossExempt())
            .reportHasTax(line == null ? null : line.tax().reportHasTax())
            .sourceFile(sourceFile)
            .build();
    applyResult(record, result);
    return record;
  }

  /**
   * Kết quả tính (đã gồm số mặt in / cờ dịch vụ mà công thức dùng) — số mặt in và cờ dịch vụ lưu
   * lại để đối chiếu khi số lệch, chứ đối soát chỉ dùng các cột tiền.
   */
  static void applyResult(SupplierCostRecord record, SupplierCostLineResult result) {
    if (result == null) {
      record.setPriced(false);
      record.setMissingReason("không tính được (thiếu dữ liệu dòng)");
      return;
    }
    record.setPriced(result.priced());
    record.setMissingReason(result.missingReason());
    record.setSelfBase(result.baseCost());
    record.setSelfPrint(result.printFee());
    record.setSelfPriority(result.priorityFee());
    record.setSelfShip(result.shippingFee());
    record.setSelfLabel(result.labelFee());
    record.setSelfProactive(result.proactiveFee());
    record.setSelfTax(result.taxCost());
    record.setSelfTotal(result.total());
  }

  private static String nz(String s) {
    return s == null ? "" : s;
  }
}

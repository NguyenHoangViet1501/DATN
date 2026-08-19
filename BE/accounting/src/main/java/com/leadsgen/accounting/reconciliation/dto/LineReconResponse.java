package com.leadsgen.accounting.reconciliation.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Chi tiết đối soát 1 line-item (giá tự tính từ data, per-line). JSON key → snake_case. */
public record LineReconResponse(
    String orderId,
    String packageId,
    String shippingSeq,
    String sku,
    String ffSku,
    Integer qty,
    BigDecimal tierPrice,
    BigDecimal printFee,
    BigDecimal priorityFee,
    BigDecimal scanFee,
    BigDecimal shipSelf,
    BigDecimal baseLine,
    /** Phần phí in (FRONT_BACK + SLEEVE) của dòng; {@code baseLine} đã GỒM phần này. */
    BigDecimal printSelf,
    BigDecimal taxSelf,
    BigDecimal lineTotal,
    boolean priced,
    String note,
    /** batch_id giá xưởng đã dùng khi tính dòng (truy ngược phiên bản giá). */
    UUID factoryBatchId,
    /** batch_id giá KM đã dùng khi tính dòng (NULL nếu không có KM). */
    UUID promotionBatchId,
    /**
     * Tên file import của batch giá xưởng (resolve từ price_import_jobs) — hiện "phiên bản giá đã
     * dùng".
     */
    String factoryBatchFile,
    /** Thời điểm import của batch giá xưởng. */
    Instant factoryBatchAt,
    /** Tên file import của batch KM (NULL nếu không có KM). */
    String promotionBatchFile,
    /** Thời điểm import của batch KM. */
    Instant promotionBatchAt,
    /** Dòng đã được kế toán sửa tay (import file sửa đối soát). */
    boolean manuallyEdited,
    BigDecimal tierDiffT6T0,
    /** Từng field đã sửa tay — để FE hiện icon ✎ đúng cột. */
    boolean baseEdited,
    boolean shipEdited,
    boolean taxEdited,
    boolean scanEdited,
    /** Phụ phí tax cố định (Spire/Helia) trong {@code taxSelf}; VAT tính = taxSelf − phụ phí này. */
    BigDecimal taxSurchargeSelf,
    /**
     * Discount ĐANG ÁP cho dòng: số kế toán đã sửa nếu có, chưa sửa thì số gốc của report. FE hiện
     * cột Discount theo ô này, KHÔNG đọc thẳng bản ghi report (đọc report thì số vừa sửa không hiện).
     */
    BigDecimal discountSelf,
    /** Ô discount đã sửa tay — để FE hiện icon ✎ như base/ship/tax/scan. */
    boolean discountEdited) {

  /** Bản sao gắn discount đang áp — tránh nhồi thêm tham số vào {@code LineCalc.toResponse}. */
  public LineReconResponse withDiscount(BigDecimal discount) {
    return new LineReconResponse(
        orderId,
        packageId,
        shippingSeq,
        sku,
        ffSku,
        qty,
        tierPrice,
        printFee,
        priorityFee,
        scanFee,
        shipSelf,
        baseLine,
        printSelf,
        taxSelf,
        lineTotal,
        priced,
        note,
        factoryBatchId,
        promotionBatchId,
        factoryBatchFile,
        factoryBatchAt,
        promotionBatchFile,
        promotionBatchAt,
        manuallyEdited,
        tierDiffT6T0,
        baseEdited,
        shipEdited,
        taxEdited,
        scanEdited,
        taxSurchargeSelf,
        discount,
        discountEdited);
  }

  /**
   * Bản sao XÓA chênh T6-T0 — dùng khi đơn tier 6 khớp bằng giá tier 0 (không thực dùng tier 6) nên
   * không được tính/hiện chênh Lệch T6-T0.
   */
  public LineReconResponse withoutTierDiffT6T0() {
    return new LineReconResponse(
        orderId,
        packageId,
        shippingSeq,
        sku,
        ffSku,
        qty,
        tierPrice,
        printFee,
        priorityFee,
        scanFee,
        shipSelf,
        baseLine,
        printSelf,
        taxSelf,
        lineTotal,
        priced,
        note,
        factoryBatchId,
        promotionBatchId,
        factoryBatchFile,
        factoryBatchAt,
        promotionBatchFile,
        promotionBatchAt,
        manuallyEdited,
        null,
        baseEdited,
        shipEdited,
        taxEdited,
        scanEdited,
        taxSurchargeSelf,
        discountSelf,
        discountEdited);
  }
}

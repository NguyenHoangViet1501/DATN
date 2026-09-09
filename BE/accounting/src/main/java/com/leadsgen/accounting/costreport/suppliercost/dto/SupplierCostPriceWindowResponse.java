package com.leadsgen.accounting.costreport.suppliercost.dto;

import java.time.LocalDateTime;

/**
 * Một ĐỢT bảng giá trả sup của xưởng, để kế toán chọn khi "đối soát lại theo bảng giá ngày …".
 *
 * @param applyFrom mốc hiệu lực — cũng là KHOÁ để chọn đợt khi gọi tính lại
 * @param applyTo hết hiệu lực (null = còn hiệu lực)
 * @param sourceFile file import ra đợt giá này (giúp nhận ra "bảng 18.7" là file nào)
 * @param rowCount số dòng giá của đợt
 */
public record SupplierCostPriceWindowResponse(
    LocalDateTime applyFrom, LocalDateTime applyTo, String sourceFile, long rowCount) {}

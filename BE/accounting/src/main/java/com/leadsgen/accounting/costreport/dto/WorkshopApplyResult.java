package com.leadsgen.accounting.costreport.dto;

import java.util.List;

/**
 * Kết quả áp file xưởng vào snapshot giá vốn: tổng dòng của job, số dòng KHỚP PackageID (được cập
 * nhật giá xưởng), số dòng KHÔNG khớp (giữ nguyên), và {@code conflicts} = danh sách (đã định dạng)
 * các dòng có PackageID đã đối soát với 1 invoice KHÁC. JSON key → snake_case.
 */
public record WorkshopApplyResult(
    int total, int matched, int unmatched, List<String> conflicts) {}

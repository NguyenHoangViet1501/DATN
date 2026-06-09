package com.leadsgen.accounting.salereport.parse;

import java.util.List;

/**
 * Kết quả parse file Sale report: {@code rows} = dòng hợp lệ; {@code skipped} = số dòng bỏ qua (thiếu
 * khóa); {@code skipReasons} = vài lý do đầu (cắt bớt) để hiển thị trong job.
 */
public record ParsedSaleSheet(List<ParsedSaleRow> rows, int skipped, List<String> skipReasons) {}

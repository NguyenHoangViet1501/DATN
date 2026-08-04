package com.leadsgen.accounting.salereport;

import java.util.List;

/**
 * Kết quả thô query Sale report từ Oracle: {@code headers} = tên cột (theo thứ tự SELECT, trùng tên
 * cột file report hay import), {@code rows} = từng dòng đã format string sẵn (ngày dd-MM-yyyy
 * HH:mm:ss, số dạng plain). Giữ dạng generic để khớp 100% file report mà không cần DTO ~64 cột.
 */
public record SaleReportRawData(List<String> headers, List<String[]> rows) {}

package com.leadsgen.accounting.costreport.parse;

import java.util.List;
import java.util.Map;

/**
 * Kết quả parse file xưởng: {@code byPackage} = dòng theo PackageID (giữ dòng ĐẦU khi trùng, để áp
 * giá). {@code conflictInvoices} = các PackageID xuất hiện với ≥2 Invoice no. KHÁC nhau trong file →
 * cùng 1 package bị đối soát với nhiều invoice (cảnh báo); map tới danh sách invoice phân biệt (theo
 * thứ tự xuất hiện, phần tử đầu là invoice đã áp).
 */
public record ParsedWorkshopSheet(
    Map<String, ParsedWorkshopRow> byPackage, Map<String, List<String>> conflictInvoices) {}

package com.leadsgen.accounting.pricing.parse;

import java.util.List;

/**
 * Kết quả parse 1 file giá: các dòng giá + định nghĩa zone (file-level, lấy từ header). Zone defs
 * dùng để seed {@code shipping_zone_members} theo từng location của file lúc import.
 */
public record ParsedPriceSheet(List<ParsedPriceRow> rows, List<ZoneDef> zones) {}

package com.leadsgen.accounting.pricing.supplier.parse;

import com.leadsgen.accounting.pricing.parse.ZoneDef;
import java.util.List;

/**
 * Kết quả parse 1 file bảng giá trả sup: các dòng giá + định nghĩa zone (file-level, lấy từ
 * header). Zone defs dùng để seed {@code shipping_zone_members} theo tag của file lúc import.
 */
public record ParsedSupplierSheet(List<ParsedSupplierRow> rows, List<ZoneDef> zones) {}

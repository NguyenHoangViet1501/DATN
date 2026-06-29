package com.leadsgen.accounting.costreport.parse;

import java.util.List;

/** Kết quả parse file giá vốn: dòng hợp lệ + số/lý do dòng bỏ qua (thiếu khóa). */
public record ParsedCostSheet(List<ParsedCostRow> rows, int skipped, List<String> skipReasons) {}

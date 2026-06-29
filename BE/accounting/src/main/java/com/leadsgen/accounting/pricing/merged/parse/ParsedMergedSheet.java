package com.leadsgen.accounting.pricing.merged.parse;

import com.leadsgen.accounting.pricing.parse.ZoneDef;
import java.util.List;

/** Kết quả parse file "giá đầy đủ": các dòng giá + định nghĩa zone (per-country) lấy từ header. */
public record ParsedMergedSheet(List<ParsedMergedRow> rows, List<ZoneDef> zones) {}

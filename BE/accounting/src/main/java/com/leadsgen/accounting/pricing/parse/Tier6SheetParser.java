package com.leadsgen.accounting.pricing.parse;

import com.leadsgen.accounting.pricing.dto.Tier6Row;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

/**
 * Parse file giá tier 6 (format sạch, header 1 dòng, đọc theo TÊN cột nên không phụ thuộc thứ tự).
 * Chỉ lấy {@code S_SKU} + {@code TIER_6_PRICE} (phạm vi import: chỉ nạp giá tier 6, các tier khác lấy
 * từ file giá xưởng). Dòng thiếu SKU hoặc giá không hợp lệ → bỏ qua (đếm vào skip).
 */
@Component
public class Tier6SheetParser {

  private static final String COL_SKU = "S_SKU";
  private static final String COL_PRICE = "TIER_6_PRICE";

  /** Kết quả parse: các dòng hợp lệ + số dòng bỏ qua (thiếu sku/giá). */
  public record ParsedTier6Sheet(List<Tier6Row> rows, int skipped) {}

  public ParsedTier6Sheet parse(byte[] content) {
    // Decode tolerant: byte hỏng → U+FFFD (không ném) để không fail cả file.
    String text = new String(content, StandardCharsets.UTF_8).replace("﻿", "");
    List<Tier6Row> rows = new ArrayList<>();
    int skipped = 0;
    CSVFormat fmt =
        CSVFormat.DEFAULT
            .builder()
            .setHeader()
            .setSkipHeaderRecord(true)
            .setIgnoreSurroundingSpaces(true)
            .setIgnoreHeaderCase(true)
            .setTrim(true)
            .build();
    try (Reader reader = new StringReader(text);
        CSVParser parser = CSVParser.parse(reader, fmt)) {
      for (CSVRecord rec : parser) {
        String sku = g(rec, COL_SKU);
        BigDecimal price = parseDecimal(g(rec, COL_PRICE));
        if (sku.isEmpty() || price == null) {
          skipped++;
          continue;
        }
        rows.add(new Tier6Row(sku, price));
      }
    } catch (IOException e) {
      throw new IllegalStateException("Không đọc được file giá tier 6.", e);
    }
    return new ParsedTier6Sheet(rows, skipped);
  }

  private static String g(CSVRecord rec, String name) {
    if (!rec.isMapped(name)) {
      return "";
    }
    String v = rec.get(name);
    return v == null ? "" : v.trim();
  }

  private static BigDecimal parseDecimal(String raw) {
    String t = raw == null ? "" : raw.replace("$", "").replace(",", "").trim();
    if (t.isEmpty()) {
      return null;
    }
    try {
      BigDecimal v = new BigDecimal(t);
      return v.signum() < 0 ? null : v; // giá âm coi như không hợp lệ
    } catch (NumberFormatException e) {
      return null;
    }
  }
}

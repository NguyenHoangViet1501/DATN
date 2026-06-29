package com.leadsgen.accounting.seller.parse;

import com.leadsgen.accounting.seller.dto.SellerTierRow;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Parse file CSV user_tier.csv (S_ID, S_NAME, S_EMAIL, N_TIER, D_CREATE, D_UPDATE). Dòng thiếu S_ID
 * hoặc N_TIER không hợp lệ -> bỏ qua (skipped).
 */
@Component
public class SellerTierParser {

  private static final Logger log = LoggerFactory.getLogger(SellerTierParser.class);

  private static final String[] COL_ID_CANDIDATES = {"S_USER_ID", "S_ID"};
  private static final String COL_NAME = "S_NAME";
  private static final String COL_EMAIL = "S_EMAIL";
  private static final String COL_TIER = "N_TIER";
  private static final String COL_CREATE = "D_CREATE";
  private static final String[] COL_EXPIRE_CANDIDATES = {"D_EXPIRE", "D_UPDATE"};

  /** Kết quả parse gồm danh sách dòng hợp lệ và số dòng bị bỏ qua. */
  public record ParsedSellerSheet(List<SellerTierRow> rows, int skipped) {}

  private static DateTimeFormatter fmt(String pattern) {
    return new DateTimeFormatterBuilder()
        .parseCaseInsensitive()
        .appendPattern(pattern)
        .toFormatter(Locale.ENGLISH);
  }

  private static final List<DateTimeFormatter> DATE_TIME_FORMATS =
      List.of(
          fmt("yyyy-MM-dd HH:mm:ss"),
          fmt("d/M/yyyy H:mm:ss"),
          fmt("d/M/yyyy H:mm"),
          fmt("dd-MM-yyyy HH:mm:ss"),
          fmt("d-M-yyyy H:mm:ss"),
          fmt("d-M-yyyy H:mm"));

  private static final List<DateTimeFormatter> DATE_ONLY_FORMATS =
      List.of(
          fmt("d-MMM-yyyy"),
          fmt("d-MMM-yy"),
          fmt("yyyy-MM-dd"),
          fmt("d/M/yyyy"),
          fmt("d-M-yyyy"),
          fmt("dd-MM-yyyy"));

  public ParsedSellerSheet parse(byte[] content) {
    // String(byte[], charset) tự động thay thế byte hỏng bằng U+FFFD (không ném Exception)
    String text = new String(content, StandardCharsets.UTF_8).replace("﻿", "");
    List<SellerTierRow> rows = new ArrayList<>();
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
        String id = gAny(rec, COL_ID_CANDIDATES);
        String name = g(rec, COL_NAME);
        String email = g(rec, COL_EMAIL);
        Integer tier = parseInt(g(rec, COL_TIER));
        LocalDateTime createDate = parseDateTime(g(rec, COL_CREATE));
        LocalDateTime expireDate = parseDateTime(gAny(rec, COL_EXPIRE_CANDIDATES));

        if (id.isEmpty() || tier == null) {
          skipped++;
          continue;
        }

        rows.add(new SellerTierRow(id, name, email, tier, createDate, expireDate));
      }
    } catch (IOException e) {
      throw new IllegalStateException("Không đọc được file CSV user_tier.", e);
    }

    return new ParsedSellerSheet(rows, skipped);
  }

  private static String g(CSVRecord rec, String name) {
    if (!rec.isMapped(name)) {
      return "";
    }
    String v = rec.get(name);
    return v == null ? "" : v.trim();
  }

  private static String gAny(CSVRecord rec, String[] names) {
    for (String name : names) {
      if (rec.isMapped(name)) {
        String v = rec.get(name);
        if (v != null) {
          return v.trim();
        }
      }
    }
    return "";
  }

  private static Integer parseInt(String raw) {
    if (raw == null || raw.isEmpty()) {
      return null;
    }
    try {
      return Integer.valueOf(raw);
    } catch (NumberFormatException e) {
      return null;
    }
  }

  private static LocalDateTime parseDateTime(String raw) {
    String t = raw == null ? "" : raw.trim();
    if (t.isEmpty()) {
      return null;
    }
    for (DateTimeFormatter f : DATE_TIME_FORMATS) {
      try {
        return LocalDateTime.parse(t, f);
      } catch (DateTimeParseException ignored) {
        // thử format kế tiếp
      }
    }
    for (DateTimeFormatter f : DATE_ONLY_FORMATS) {
      try {
        return LocalDate.parse(t, f).atStartOfDay();
      } catch (DateTimeParseException ignored) {
        // thử format kế tiếp
      }
    }
    log.warn("Ngày không parse được, bỏ qua: '{}'", raw);
    return null;
  }
}

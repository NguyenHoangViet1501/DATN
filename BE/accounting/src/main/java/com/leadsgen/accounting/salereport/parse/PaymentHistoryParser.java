package com.leadsgen.accounting.salereport.parse;

import com.leadsgen.accounting.salereport.exception.SaleReportImportException;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Parse payment_history.csv theo Order ID + Amount, chi nhan State=Success. */
@Component
public class PaymentHistoryParser {

  private static final Logger log = LoggerFactory.getLogger(PaymentHistoryParser.class);

  public Map<String, BigDecimal> parse(byte[] content) {
    String text = new String(content, StandardCharsets.UTF_8).replace("﻿", "");
    Map<String, BigDecimal> out = new LinkedHashMap<>();
    CSVFormat fmt =
        CSVFormat.DEFAULT
            .builder()
            .setHeader()
            .setSkipHeaderRecord(true)
            .setAllowMissingColumnNames(true)
            .setIgnoreSurroundingSpaces(true)
            .setIgnoreHeaderCase(true)
            .setTrim(true)
            .build();
    try (Reader reader = new StringReader(text);
        CSVParser parser = CSVParser.parse(reader, fmt)) {
      validateHeaders(parser);
      for (CSVRecord rec : parser) {
        if (!"success".equalsIgnoreCase(g(rec, "State"))) {
          continue;
        }
        String orderId = g(rec, "Order ID");
        BigDecimal amount = parseAmount(g(rec, "Amount"));
        if (!orderId.isEmpty() && amount != null) {
          out.put(orderId, amount);
        }
      }
    } catch (IOException e) {
      throw new SaleReportImportException("Khong doc duoc file payment_history.", e);
    }
    return out;
  }

  private static void validateHeaders(CSVParser parser) {
    Map<String, Integer> headers = parser.getHeaderMap();
    if (!hasHeader(headers, "Order ID")
        || !hasHeader(headers, "Amount")
        || !hasHeader(headers, "State")) {
      throw new SaleReportImportException(
          "File payment_history phai co cac cot bat buoc: Order ID, Amount, State.");
    }
  }

  private static boolean hasHeader(Map<String, Integer> headers, String expected) {
    String normalized = expected.toLowerCase(Locale.ROOT);
    return headers.keySet().stream()
        .anyMatch(h -> h != null && h.trim().toLowerCase(Locale.ROOT).equals(normalized));
  }

  private static String g(CSVRecord rec, String name) {
    if (!rec.isMapped(name)) {
      return "";
    }
    String v = rec.get(name);
    return v == null ? "" : v.trim();
  }

  private static BigDecimal parseAmount(String raw) {
    String t = raw == null ? "" : raw.trim().replace("$", "").replace(",", "");
    if (t.isEmpty()) {
      return null;
    }
    try {
      return new BigDecimal(t);
    } catch (NumberFormatException e) {
      log.warn("Gia tri Amount payment_history khong hop le, bo qua: '{}'", raw);
      return null;
    }
  }
}

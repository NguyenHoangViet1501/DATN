package com.leadsgen.accounting.pricing.supplier.ship.parse;

import com.leadsgen.accounting.pricing.exception.PriceImportException;
import java.io.IOException;
import java.io.Reader;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Đọc file giá ship trả sup dạng "ma trận bậc cân" (file Rocky): mỗi dòng là một nước × một nhóm
 * sản phẩm, mỗi cột sau cột Product là một BẬC CÂN.
 *
 * <pre>
 * (bỏ)     Standard shipping fee (USD)   ← hàng 1 chỉ là tên khối, KHÔNG đọc
 * header   Country | Code/Weight (gr) | Product | 249 | 499 | 749 | ...
 * data     Germany | DE               | All     | $4.92 | $4.92 | ...
 * </pre>
 *
 * <p>Quy ước đọc:
 *
 * <ul>
 *   <li><b>Hàng 1 bỏ hẳn</b> — nó là tên khối giá ("Standard shipping fee Update (USD)"), không
 *       phải header cột. Đợt giá lấy từ form import chứ không suy từ nhãn này.
 *   <li>Tên cột bậc phải là SỐ = trần cân theo gram ({@code 249} = kiện ≤ 249g); cột không phải số
 *       (Note…) bị bỏ.
 *   <li><b>Ô trống = xưởng không nhận cân đó</b> → không sinh bậc, KHÔNG quy về 0.
 *   <li>Nhận nước bằng cột <b>Code</b> (ISO2), không bằng tên — cùng một nước file ghi hai tên khác
 *       nhau ("United Kingdom" / "Great Britain"). Dòng không có mã ISO2 hợp lệ bị bỏ: đuôi file có
 *       mấy dòng nhãn khổ poster ("18x12" | "Poster - Landscape 3:2 (EU)").
 * </ul>
 */
@Component
public class SupplierShipWeightParser {

  private static final Logger log = LoggerFactory.getLogger(SupplierShipWeightParser.class);

  /** Hàng 1 = tên khối giá (bỏ), hàng 2 = header cột, dữ liệu từ hàng 3. */
  private static final int HEADER_ROWS = 2;

  private static final Pattern ISO2 = Pattern.compile("[A-Z]{2}");
  private static final Pattern WEIGHT_CAP = Pattern.compile("\\d{1,7}");
  private static final int COL_COUNTRY = 0;
  private static final int COL_CODE = 1;
  private static final int COL_PRODUCT = 2;
  private static final int FIRST_TIER_COL = 3;

  /** Nhóm mặc định khi cột Product để trống hoặc ghi "All". */
  private static final String GROUP_ALL = "ALL";

  public List<ParsedShipWeightRow> parse(Reader reader) {
    List<String[]> rows = readAll(reader);
    if (rows.size() <= HEADER_ROWS) {
      throw new PriceImportException("File giá ship trả sup thiếu dữ liệu (cần > 2 dòng header).");
    }
    Map<Integer, Integer> tierByCol = tierColumns(rows.get(1));
    if (tierByCol.isEmpty()) {
      throw new PriceImportException(
          "Không đọc được bậc cân nào ở hàng 2 — tên cột bậc phải là số gram (249, 499...).");
    }
    List<ParsedShipWeightRow> out = new ArrayList<>();
    for (int i = HEADER_ROWS; i < rows.size(); i++) {
      ParsedShipWeightRow row = parseRow(rows.get(i), tierByCol, i + 1);
      if (row != null) {
        out.add(row);
      }
    }
    if (out.isEmpty()) {
      throw new PriceImportException("File giá ship trả sup không có dòng nước nào hợp lệ.");
    }
    return out;
  }

  /**
   * Cột bậc: index cột → trần cân (gram). Cột Note / cột trống bị bỏ.
   *
   * <p>Trần cân LẶP LẠI ở hai cột (file Textildruck có hai cột "1,000": cột cuối của khối bước 100g
   * và cột đầu của khối bước 1kg, giá khác nhau) → giữ cột ĐẦU TIÊN và cảnh báo. Giữ cột đầu là để
   * khớp bảng đang chạy trên hệ thống nguồn: ở đó mỗi trần cân chỉ có một giá, và giá đó đúng bằng
   * cột đầu (vd BE 1.000g = 9.59 của cột đầu, không phải 8.46 của cột sau). Lấy cột sau thì mọi kiện
   * quanh 1kg bị tính sai mà không ai thấy.
   */
  private Map<Integer, Integer> tierColumns(String[] header) {
    Map<Integer, Integer> tiers = new LinkedHashMap<>();
    Map<Integer, Integer> firstColOfCap = new LinkedHashMap<>();
    for (int i = FIRST_TIER_COL; i < header.length; i++) {
      String raw = clean(header[i]).replace(",", "");
      if (!WEIGHT_CAP.matcher(raw).matches()) {
        continue;
      }
      Integer cap = Integer.valueOf(raw);
      Integer seenAt = firstColOfCap.get(cap);
      if (seenAt != null) {
        log.warn(
            "Bậc cân {}g khai ở hai cột ({} và {}) — giữ cột đầu, bỏ cột sau.", cap, seenAt, i);
        continue;
      }
      firstColOfCap.put(cap, i);
      tiers.put(i, cap);
    }
    return tiers;
  }

  private ParsedShipWeightRow parseRow(
      String[] row, Map<Integer, Integer> tierByCol, int rowNumber) {
    String code = clean(at(row, COL_CODE)).toUpperCase(Locale.ROOT);
    if (!ISO2.matcher(code).matches()) {
      return null; // dòng rác ở đuôi file (nhãn khổ poster) hoặc dòng thiếu mã nước
    }
    Map<Integer, BigDecimal> prices = new LinkedHashMap<>();
    tierByCol.forEach(
        (col, cap) -> {
          BigDecimal price = parseMoney(at(row, col), rowNumber);
          if (price != null) {
            prices.put(cap, price);
          }
        });
    if (prices.isEmpty()) {
      return null; // nước có tên nhưng chưa khai bậc nào
    }
    String productLabel = clean(at(row, COL_PRODUCT));
    return new ParsedShipWeightRow(
        rowNumber,
        clean(at(row, COL_COUNTRY)),
        code,
        productLabel,
        productGroupOf(productLabel),
        prices);
  }

  /** "Other Products" → {@code OTHER_PRODUCTS}; rỗng hoặc "All" → {@code ALL}. */
  private static String productGroupOf(String label) {
    String s = clean(label).toUpperCase(Locale.ROOT);
    if (s.isEmpty() || "ALL".equals(s)) {
      return GROUP_ALL;
    }
    return s.replaceAll("[^A-Z0-9]+", "_").replaceAll("^_+|_+$", "");
  }

  /** "$4.92 " → 4.92; rỗng/"Na" → null; giá trị lạ → WARN + null (không chặn cả file). */
  private BigDecimal parseMoney(String raw, int rowNumber) {
    String t = clean(raw);
    if (t.isEmpty() || t.equalsIgnoreCase("na")) {
      return null;
    }
    try {
      return new BigDecimal(t.replace("$", "").replace(",", "").trim());
    } catch (NumberFormatException e) {
      log.warn("Giá ship theo cân không đọc được ở dòng {}: '{}'", rowNumber, t);
      return null;
    }
  }

  private static String at(String[] row, int i) {
    return i < row.length ? row[i] : "";
  }

  private static String clean(String s) {
    return s == null ? "" : s.replace("﻿", "").trim();
  }

  private List<String[]> readAll(Reader reader) {
    List<String[]> rows = new ArrayList<>();
    CSVFormat fmt = CSVFormat.DEFAULT.builder().setIgnoreSurroundingSpaces(true).build();
    try (CSVParser parser = CSVParser.parse(reader, fmt)) {
      for (CSVRecord rec : parser) {
        rows.add(rec.values());
      }
    } catch (IOException e) {
      throw new PriceImportException("Không đọc được file giá ship trả sup.", e);
    }
    return rows;
  }
}

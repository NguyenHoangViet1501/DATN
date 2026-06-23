package com.leadsgen.accounting.pricing.parse;

import com.leadsgen.accounting.pricing.exception.PriceImportException;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.util.Locale;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Định tuyến file giá bán theo TAG (cột Location) tới parser phù hợp. Mặc định {@link
 * PriceSheetParser} (chuẩn 6 xưởng + CTKM); một số xưởng có format phức tạp dùng parser RIÊNG để
 * sửa file này không ảnh hưởng file kia: Snowdon (£→$, design fee). Rocky (ship theo ngày) thêm
 * sau.
 *
 * <p>Đọc nội dung 1 lần vào bộ đệm, dò tag rồi tạo {@link StringReader} mới cho parser đã chọn —
 * mỗi parser vẫn tự đọc độc lập (không phụ thuộc lẫn nhau).
 */
@Component
public class PriceSheetParserRouter {

  private static final Logger log = LoggerFactory.getLogger(PriceSheetParserRouter.class);

  private final PriceSheetParser standardParser;
  private final SnowdonPriceParser snowdonParser;
  private final RockyPriceParser rockyParser;
  private final PuraPriceParser puraParser;
  private final NevisPriceParser nevisParser;
  private final HattaPriceParser hattaParser;
  private final EmoryPriceParser emoryParser;
  private final MoraineSubDimensionPriceParser moraineParser;

  public PriceSheetParserRouter(
      PriceSheetParser standardParser,
      SnowdonPriceParser snowdonParser,
      RockyPriceParser rockyParser,
      PuraPriceParser puraParser,
      NevisPriceParser nevisParser,
      HattaPriceParser hattaParser,
      EmoryPriceParser emoryParser,
      MoraineSubDimensionPriceParser moraineParser) {
    this.standardParser = standardParser;
    this.snowdonParser = snowdonParser;
    this.rockyParser = rockyParser;
    this.puraParser = puraParser;
    this.nevisParser = nevisParser;
    this.hattaParser = hattaParser;
    this.emoryParser = emoryParser;
    this.moraineParser = moraineParser;
  }

  /** Đọc file, chọn parser theo tag, trả {@link ParsedPriceSheet} chuẩn (downstream không đổi). */
  public ParsedPriceSheet parseSheet(Reader reader) {
    String content = readFully(reader);
    String tag = sniffLocationTag(content);
    String t = tag == null ? "" : tag.trim().toLowerCase(Locale.ROOT);
    return switch (t) {
      case "snowdon" -> {
        log.info("Import: tag '{}' → SnowdonPriceParser", tag);
        yield snowdonParser.parseSheet(new StringReader(content));
      }
        // File Rocky chứa cả 2 tag "Rocky" và "Rocky UK" (2 location) → cùng 1 parser.
      case "rocky", "rocky uk" -> {
        log.info("Import: tag '{}' → RockyPriceParser", tag);
        yield rockyParser.parseSheet(new StringReader(content));
      }
      case "pura" -> {
        log.info("Import: tag '{}' → PuraPriceParser", tag);
        yield puraParser.parseSheet(new StringReader(content));
      }
      case "nevis" -> {
        log.info("Import: tag '{}' → NevisPriceParser", tag);
        yield nevisParser.parseSheet(new StringReader(content));
      }
      case "hatta" -> {
        log.info("Import: tag '{}' → HattaPriceParser", tag);
        yield hattaParser.parseSheet(new StringReader(content));
      }
      case "emory" -> {
        log.info("Import: tag '{}' → EmoryPriceParser", tag);
        yield emoryParser.parseSheet(new StringReader(content));
      }
        // File 2 khối tiền tệ GBP + USD → parser riêng, CHỈ lấy khối USD (giống Snowdon).
      case "moraine" -> {
        log.info("Import: tag '{}' → MoraineSubDimensionPriceParser", tag);
        yield moraineParser.parseSheet(new StringReader(content));
      }
      default -> standardParser.parseSheet(new StringReader(content));
    };
  }

  private static String readFully(Reader reader) {
    StringBuilder sb = new StringBuilder();
    char[] buf = new char[8192];
    int n;
    try {
      while ((n = reader.read(buf)) != -1) {
        sb.append(buf, 0, n);
      }
    } catch (IOException e) {
      throw new PriceImportException("Không đọc được file giá bán.", e);
    }
    return sb.toString();
  }

  /**
   * Dò tag = giá trị cột "Location" của dòng data đầu tiên. Header 4 tầng: dòng index 2 = tên cột.
   * Trả null nếu không tìm được (→ dùng parser chuẩn).
   */
  private static String sniffLocationTag(String content) {
    CSVFormat fmt = CSVFormat.DEFAULT.builder().setIgnoreSurroundingSpaces(true).build();
    try (CSVParser parser = CSVParser.parse(new StringReader(content), fmt)) {
      int locationCol = -1;
      int rowIdx = 0;
      for (CSVRecord rec : parser) {
        if (rowIdx == 2) { // dòng tên cột
          for (int i = 0; i < rec.size(); i++) {
            if ("location".equalsIgnoreCase(clean(rec.get(i)))) {
              locationCol = i;
              break;
            }
          }
          if (locationCol < 0) {
            return null;
          }
        } else if (rowIdx >= 4 && locationCol >= 0) { // dòng data đầu
          if (locationCol < rec.size()) {
            String v = clean(rec.get(locationCol));
            if (!v.isEmpty()) {
              return v;
            }
          }
        }
        rowIdx++;
      }
    } catch (IOException e) {
      return null; // dò lỗi → fallback parser chuẩn
    }
    return null;
  }

  private static String clean(String s) {
    return s == null ? "" : s.replace("﻿", "").trim();
  }
}

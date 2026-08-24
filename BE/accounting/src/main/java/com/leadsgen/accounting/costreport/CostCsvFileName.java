package com.leadsgen.accounting.costreport;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;

/**
 * Tên file CSV xuất ra của đối soát giá vốn: {@code doi-soat-gia-von-<lọc>-<tên kỳ>.csv}. Kèm tên
 * KỲ ĐỐI SOÁT ở cuối để tải nhiều kỳ về cùng thư mục vẫn biết file nào của kỳ nào.
 *
 * <p>Trả nguyên tên kỳ (kể cả tiếng Việt) qua {@code filename*=UTF-8''} theo RFC 5987, kèm bản
 * ASCII bỏ dấu ở {@code filename="..."} cho trình duyệt cũ — FE đã ưu tiên đọc {@code filename*}.
 */
public final class CostCsvFileName {

  private static final String PREFIX = "doi-soat-gia-von";

  /** Cắt tên kỳ cho khỏi vượt giới hạn độ dài tên file của hệ điều hành. */
  private static final int MAX_PERIOD = 80;

  private CostCsvFileName() {}

  /** Giá trị header {@code Content-Disposition} hoàn chỉnh. */
  static String contentDisposition(String status, String periodName) {
    return contentDispositionOf(PREFIX, statusSuffix(status), periodName);
  }

  /**
   * Bản dùng chung cho báo cáo CSV khác: caller tự quyết {@code prefix} và hậu tố lọc (vd {@code
   * "-lech"}, chuỗi rỗng = không lọc) vì mỗi loại đối soát có bộ trạng thái riêng.
   */
  public static String contentDispositionOf(String prefix, String statusSuffix, String periodName) {
    String name = nameOf(prefix, statusSuffix, periodName);
    return "attachment; filename=\""
        + ascii(name)
        + "\"; filename*=UTF-8''"
        + URLEncoder.encode(name, StandardCharsets.UTF_8).replace("+", "%20");
  }

  /** vd status = MISMATCH, kỳ "OP T6.csv" → {@code doi-soat-gia-von-lech-OP T6.csv}. */
  static String of(String status, String periodName) {
    return nameOf(PREFIX, statusSuffix(status), periodName);
  }

  /** Ghép {@code <prefix><hậu tố lọc>-<tên kỳ>.csv}; tên kỳ rỗng thì bỏ luôn phần đó. */
  public static String nameOf(String prefix, String statusSuffix, String periodName) {
    String period = periodLabel(periodName);
    return prefix + statusSuffix + (period.isEmpty() ? "" : "-" + period) + ".csv";
  }

  private static String statusSuffix(String status) {
    if ("MISMATCH".equalsIgnoreCase(status)) {
      return "-lech";
    }
    return "MATCHED".equalsIgnoreCase(status) ? "-khop" : "-tat-ca";
  }

  /**
   * Tên kỳ đưa được vào tên file: bỏ đuôi .csv/.xlsx sẵn có (không thì thành "…OP T6.csv.csv"), bỏ
   * ký tự hệ điều hành cấm, gộp khoảng trắng, cắt ngắn. Kỳ chưa đặt tên → chuỗi rỗng.
   */
  private static String periodLabel(String periodName) {
    if (periodName == null || periodName.isBlank()) {
      return "";
    }
    String name = periodName.trim().replaceAll("(?i)\\.(csv|xlsx|xls)$", "");
    // \ / : * ? " < > | bị cấm trong tên file Windows; ký tự điều khiển cũng bỏ luôn.
    name = name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", " ").replaceAll("\\s+", " ").trim();
    return name.length() <= MAX_PERIOD ? name : name.substring(0, MAX_PERIOD).trim();
  }

  /**
   * Bản ASCII (bỏ dấu tiếng Việt) cho {@code filename="..."} — header HTTP không mang non-ASCII.
   */
  private static String ascii(String name) {
    String noMarks =
        Normalizer.normalize(name, Normalizer.Form.NFD).replaceAll("\\p{M}", "").replace("đ", "d");
    String cleaned = noMarks.replace("Đ", "D").replaceAll("[^A-Za-z0-9._ -]", "-");
    return cleaned.isBlank() ? PREFIX + ".csv" : cleaned;
  }
}

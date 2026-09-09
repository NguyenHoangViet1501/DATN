package com.leadsgen.accounting.costreport.suppliercost;

import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierReconStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Bộ lọc bảng chi tiết đối soát giá vốn tự tính (gom thành object để không vượt ngưỡng tham số
 * §1.9). Chuỗi rỗng coi như KHÔNG lọc.
 *
 * @param from lọc theo payment_date từ ngày (bao gồm)
 * @param to lọc theo payment_date đến ngày (bao gồm cả ngày đó — quy về &lt; ngày kế)
 * @param totalDiffs các giá trị "Chênh lệch tổng" ĐƯỢC CHỌN ở dropdown lọc của cột (đã làm tròn 2
 *     chữ số như bảng hiển thị); null/rỗng = không lọc cột này
 * @param notes các giá trị "Ghi chú" ĐƯỢC CHỌN ở dropdown lọc của cột — đúng các giá trị BE trả
 *     trong {@code all_notes}, trong đó dòng chưa có ghi chú mang nhãn "Chưa có ghi chú". null/rỗng
 *     = không lọc cột này
 * @param paymentDates các NGÀY thanh toán ĐƯỢC CHỌN ở dropdown lọc của cột (mức ngày, bỏ giờ);
 *     null/rỗng = không lọc cột này. Khác {@code from}/{@code to} (khoảng ngày) — cái này là tick
 *     từng ngày rời rạc
 * @param partners các XƯỞNG (cột Partner) ĐƯỢC CHỌN ở dropdown lọc của cột — đúng các giá trị BE
 *     trả trong {@code all_partners}, trong đó dòng chưa xác định được xưởng mang nhãn "Chưa rõ
 *     xưởng". null/rỗng = không lọc cột này
 */
public record SupplierCostRecordQuery(
    UUID jobId,
    int page,
    int size,
    String orderId,
    String packageId,
    SupplierReconStatus status,
    String invoiceNo,
    LocalDate from,
    LocalDate to,
    List<BigDecimal> totalDiffs,
    List<String> notes,
    List<LocalDate> paymentDates,
    List<String> partners) {

  /** Giá trị dùng làm chỗ giữ chỗ cho danh sách IN khi KHÔNG lọc (query bỏ qua nhờ cờ off). */
  private static final List<BigDecimal> NO_DIFF = List.of(BigDecimal.ZERO);

  private static final List<String> NO_NOTE = List.of("");

  private static final List<LocalDate> NO_DATE = List.of(LocalDate.of(1970, 1, 1));

  private static final List<String> NO_PARTNER = List.of("");

  /** Không lọc theo cột "Chênh lệch tổng" → query dùng cờ này để bỏ qua mệnh đề IN. */
  public boolean totalDiffFilterOff() {
    return totalDiffs == null || totalDiffs.isEmpty();
  }

  /**
   * Danh sách cho mệnh đề {@code in} — khi không lọc thì trả list 1 phần tử giữ chỗ, vì {@code in
   * ()} rỗng không phải SQL hợp lệ.
   */
  public List<BigDecimal> totalDiffsForIn() {
    return totalDiffFilterOff() ? NO_DIFF : totalDiffs;
  }

  /** Không lọc theo cột "Ghi chú" → query dùng cờ này để bỏ qua mệnh đề IN. */
  public boolean noteFilterOff() {
    return notes == null || notes.isEmpty();
  }

  /** Danh sách cho mệnh đề {@code in} — không lọc thì trả list 1 phần tử giữ chỗ. */
  public List<String> notesForIn() {
    return noteFilterOff() ? NO_NOTE : notes;
  }

  /** Không lọc theo cột "Payment date" → query dùng cờ này để bỏ qua mệnh đề IN. */
  public boolean paymentDateFilterOff() {
    return paymentDates == null || paymentDates.isEmpty();
  }

  /** Danh sách cho mệnh đề {@code in} — không lọc thì trả list 1 phần tử giữ chỗ. */
  public List<LocalDate> paymentDatesForIn() {
    return paymentDateFilterOff() ? NO_DATE : paymentDates;
  }

  /** Không lọc theo cột "Partner" → query dùng cờ này để bỏ qua mệnh đề IN. */
  public boolean partnerFilterOff() {
    return partners == null || partners.isEmpty();
  }

  public List<String> partnersForIn() {
    return partnerFilterOff() ? NO_PARTNER : partners;
  }

  public String orderIdOrNull() {
    return blankToNull(orderId);
  }

  public String packageIdOrNull() {
    return blankToNull(packageId);
  }

  public String invoiceNoOrNull() {
    return blankToNull(invoiceNo);
  }

  public LocalDateTime fromAt() {
    return from == null ? null : from.atStartOfDay();
  }

  /** Đến ngày = hết ngày đó → so sánh với ĐẦU ngày kế tiếp (query dùng dấu &lt;). */
  public LocalDateTime toExclusive() {
    return to == null ? null : to.plusDays(1).atStartOfDay();
  }

  private static String blankToNull(String s) {
    return s == null || s.isBlank() ? null : s.trim();
  }
}

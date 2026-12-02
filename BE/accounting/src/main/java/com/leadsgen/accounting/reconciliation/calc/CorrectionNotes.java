package com.leadsgen.accounting.reconciliation.calc;

/**
 * Quy tắc cột "Ghi chú" khi nhập lại file sửa đối soát doanh thu (file xuất từ "Xuất đơn chưa khớp"
 * / "Xuất toàn bộ đối soát").
 *
 * <p>File xuất đã điền sẵn ghi chú đang lưu vào cột này (ghi chú của dòng, dòng không có thì lấy
 * ghi chú của đơn). Vì vậy ô ghi chú trong file là TOÀN BỘ nội dung kế toán muốn giữ: chỉ coi là
 * sửa khi nội dung KHÁC bản đã xuất, và khi sửa thì THAY bằng nội dung mới chứ không nối thêm —
 * nối thêm sẽ lặp lại chính ghi chú cũ đã có sẵn trong ô.
 */
public final class CorrectionNotes {

  /** Nhãn tự gắn cho dòng sửa số mà kế toán không tự ghi chú gì. */
  public static final String MANUAL_EDIT_NOTE = "đã sửa tay";

  /** Độ dài tối đa cột ghi chú trong DB. */
  private static final int MAX_LENGTH = 255;

  private static final String SEPARATOR = " | ";

  private CorrectionNotes() {}

  /** Ghi chú mà file xuất hiển thị cho 1 dòng: ghi chú của dòng, không có thì ghi chú của đơn. */
  public static String exported(String lineNote, String orderNote) {
    return lineNote != null ? lineNote : orderNote;
  }

  /**
   * True nếu ô ghi chú trong file khác bản đã xuất. Ô trống = không sửa (giống các ô số), nên file
   * không dùng để xoá ghi chú.
   */
  public static boolean changed(String fileNote, String exportedNote) {
    if (fileNote == null || fileNote.isBlank()) {
      return false;
    }
    return exportedNote == null || !fileNote.strip().equals(exportedNote.strip());
  }

  /** Nội dung ghi chú mới của dòng: đúng nội dung trong file, cắt theo độ dài cột. */
  public static String forLine(String fileNote) {
    return cap(fileNote.strip());
  }

  /**
   * Gộp ghi chú mới của 1 dòng vào ghi chú của đơn mà không lặp lại phần đã có.
   *
   * <ul>
   *   <li>Đơn chưa có ghi chú → dùng ghi chú mới.
   *   <li>Ghi chú mới đã chứa ghi chú cũ (kế toán sửa tiếp từ nội dung đã xuất) → thay bằng mới.
   *   <li>Ghi chú cũ đã chứa ghi chú mới → giữ nguyên.
   *   <li>Còn lại → nối thêm.
   * </ul>
   */
  public static String mergeIntoOrder(String orderNote, String lineNote) {
    String add = lineNote.strip();
    if (orderNote == null || orderNote.isBlank() || add.contains(orderNote.strip())) {
      return cap(add);
    }
    if (orderNote.contains(add)) {
      return orderNote;
    }
    return cap(orderNote + SEPARATOR + add);
  }

  /**
   * Gắn nhãn "đã sửa tay" cho dòng vừa sửa số nếu chưa có (sửa nhiều lần không lặp nhãn).
   */
  public static String withManualEditMark(String lineNote) {
    if (lineNote == null || lineNote.isBlank()) {
      return MANUAL_EDIT_NOTE;
    }
    if (lineNote.contains(MANUAL_EDIT_NOTE)) {
      return lineNote;
    }
    return cap(lineNote + SEPARATOR + MANUAL_EDIT_NOTE);
  }

  private static String cap(String text) {
    return text.length() <= MAX_LENGTH ? text : text.substring(0, MAX_LENGTH);
  }
}

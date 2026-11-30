/**
 * Tải file CSV mẫu (sinh ngay trong trình duyệt, không gọi API). Thêm BOM để Excel mở đúng UTF-8;
 * các parser CSV phía BE đều tự bỏ BOM. Xuống dòng CRLF cho Excel trên Windows.
 */
export function downloadCsvTemplate(
  fileName: string,
  header: readonly string[],
  rows: readonly string[],
): void {
  const csv = "﻿" + [header.join(","), ...rows].join("\r\n") + "\r\n";
  const blob = new Blob([csv], { type: "text/csv;charset=utf-8" });
  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.download = fileName;
  link.click();
  URL.revokeObjectURL(url);
}

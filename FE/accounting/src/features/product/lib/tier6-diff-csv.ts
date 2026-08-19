import type { Tier6DiffRow } from "../schemas/tier6-oracle-schema";

const HEADERS = [
  "Nhóm",
  "SKU",
  "Shortcode",
  "Sản phẩm",
  "Size",
  "Màu",
  "Xưởng",
  "Giá cũ",
  "Giá mới",
  "Chênh lệch",
] as const;

const ACTION_LABELS: Record<Tier6DiffRow["action"], string> = {
  CHANGED: "Đổi giá",
  ADDED: "Thêm mới",
  SKU_NOT_FOUND: "SKU không khớp",
};

/** Bọc 1 ô CSV: nhân đôi dấu nháy kép rồi quote — an toàn với dấu phẩy và xuống dòng. */
function cell(value: string | number | null): string {
  if (value === null) {
    return '""';
  }
  return `"${String(value).replace(/"/g, '""')}"`;
}

function toLine(row: Tier6DiffRow): string {
  const delta = row.oldPrice === null ? null : (row.newPrice - row.oldPrice).toFixed(2);
  return [
    cell(ACTION_LABELS[row.action]),
    cell(row.sku),
    cell(row.shortcode),
    cell(row.productName),
    cell(row.sizeName),
    cell(row.colorName),
    cell(row.locationTag),
    cell(row.oldPrice === null ? null : row.oldPrice.toFixed(2)),
    cell(row.newPrice.toFixed(2)),
    cell(delta),
  ].join(",");
}

/**
 * Xuất toàn bộ dòng chênh lệch ra CSV để soi bằng Excel — cách xem hết dữ liệu hợp lý hơn cuộn vài
 * nghìn dòng trong dialog. Có BOM UTF-8 để Excel không vỡ tiếng Việt.
 */
export function downloadTier6DiffCsv(rows: readonly Tier6DiffRow[], fileName: string): void {
  const content = [HEADERS.map(cell).join(","), ...rows.map(toLine)].join("\r\n");
  const blob = new Blob([`﻿${content}`], { type: "text/csv;charset=utf-8;" });
  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.download = fileName;
  link.click();
  URL.revokeObjectURL(url);
}

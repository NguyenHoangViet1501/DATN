/** Định dạng số dùng chung cho tab Giá vốn. */

const USD = new Intl.NumberFormat("en-US", {
  style: "currency",
  currency: "USD",
  maximumFractionDigits: 0,
});

const USD_CENTS = new Intl.NumberFormat("en-US", {
  style: "currency",
  currency: "USD",
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

const NUMBER = new Intl.NumberFormat("vi-VN");

export function formatUsd(value: number): string {
  return USD.format(value);
}

/** Số tiền nhỏ (chênh lệch vài đô) cần thấy phần cent. */
export function formatUsdCents(value: number): string {
  return USD_CENTS.format(value);
}

export function formatCount(value: number): string {
  return NUMBER.format(value);
}

export function formatPct(value: number): string {
  return `${value.toFixed(1)}%`;
}

/** Trục Y gọn: $1.2M / $45k / $300. */
export function formatAxisUsd(value: number): string {
  const abs = Math.abs(value);
  if (abs >= 1_000_000) {
    return `$${(value / 1_000_000).toFixed(1)}M`;
  }
  if (abs >= 1_000) {
    return `$${(value / 1_000).toFixed(0)}k`;
  }
  return `$${value}`;
}

export function tooltipUsd(value: unknown): string {
  return typeof value === "number" ? USD_CENTS.format(value) : String(value ?? "");
}

/** Ngưỡng % thay đổi còn đáng đọc — kỳ trước gần 0 cho ra số vô nghĩa kiểu +91307%. */
const MAX_CHANGE_PCT = 999;

/** Nhãn thay đổi so với kỳ trước; null = không so được. */
export function formatChange(value: number | null, unit: "%" | " điểm" = "%"): string | null {
  if (value === null) {
    return null;
  }
  if (unit === "%" && Math.abs(value) > MAX_CHANGE_PCT) {
    return `${value > 0 ? "+" : "-"}>${MAX_CHANGE_PCT}%`;
  }
  return `${value > 0 ? "+" : ""}${value.toFixed(1)}${unit}`;
}

/**
 * Các mốc rỗng ở CUỐI biểu đồ (tuần / tháng chưa tới) chỉ giữ nhãn, bỏ số: đường dừng ở mốc có số
 * cuối cùng thay vì lao dốc về 0 như thể số liệu sụt mạnh.
 */
export function trimTrailingEmpty<T extends { label: string }>(
  data: T[],
  isEmpty: (point: T) => boolean,
): Array<T | { label: string }> {
  let last = -1;
  data.forEach((point, i) => {
    if (!isEmpty(point)) {
      last = i;
    }
  });
  if (last < 0) {
    // Cả kỳ không có số: giữ nguyên các mốc 0 để biểu đồ vẫn có trục và đường 0 như tab Doanh thu.
    return data;
  }
  return data.map((point, i) => (i <= last ? point : { label: point.label }));
}

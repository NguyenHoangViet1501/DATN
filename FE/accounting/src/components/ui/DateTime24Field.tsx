"use client";

const HOURS = Array.from({ length: 24 }, (_, i) => String(i).padStart(2, "0")); // 00..23
const MINUTES = Array.from({ length: 60 }, (_, i) => String(i).padStart(2, "0")); // 00..59

const TIME_INPUT_CLASS =
  "rounded-md border border-zinc-300 px-2 py-2 focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand";

/**
 * Ô nhập ngày-giờ ÉP định dạng 24h (không phụ thuộc locale, không AM/PM): lịch (`type=date`) +
 * select Giờ 00–23 + select Phút 00–59. value = ISO `YYYY-MM-DDTHH:mm` ("" nếu chưa chọn ngày). Khi
 * chọn ngày mà chưa đụng giờ → mặc định 00:00.
 *
 * <p>Dùng chung cho các form có cửa sổ hiệu lực theo mốc thời gian (import bảng giá, import thuế
 * nhập khẩu) để 2 nơi nhập giống hệt nhau.
 */
export function DateTime24Field({
  label,
  required = false,
  value,
  onChange,
}: {
  label: string;
  required?: boolean;
  value: string;
  onChange: (v: string) => void;
}) {
  const [datePart = "", timePart = ""] = value ? value.split("T") : [];
  const hh = timePart.slice(0, 2) || "00";
  const mm = timePart.slice(3, 5) || "00";
  const emit = (date: string, hour: string, minute: string) =>
    onChange(date ? `${date}T${hour}:${minute}` : "");

  return (
    <div className="flex flex-col gap-1 text-sm">
      <span className="font-medium text-zinc-700">
        {label}
        {required ? <span className="text-red-600"> *</span> : null}
      </span>
      <div className="flex items-center gap-2">
        <input
          type="date"
          aria-label={`${label} - ngày`}
          value={datePart}
          onChange={(e) => emit(e.target.value, hh, mm)}
          className={`${TIME_INPUT_CLASS} flex-1`}
        />
        <select
          aria-label={`${label} - giờ`}
          value={hh}
          onChange={(e) => emit(datePart, e.target.value, mm)}
          className={TIME_INPUT_CLASS}
        >
          {HOURS.map((h) => (
            <option key={h} value={h}>
              {h}
            </option>
          ))}
        </select>
        <span className="text-zinc-500">:</span>
        <select
          aria-label={`${label} - phút`}
          value={mm}
          onChange={(e) => emit(datePart, hh, e.target.value)}
          className={TIME_INPUT_CLASS}
        >
          {MINUTES.map((m) => (
            <option key={m} value={m}>
              {m}
            </option>
          ))}
        </select>
        <span className="text-xs text-zinc-400">24h</span>
      </div>
    </div>
  );
}

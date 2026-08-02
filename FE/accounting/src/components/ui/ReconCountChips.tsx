/** Định nghĩa 1 chip đếm: khoá trạng thái đối soát ở BE + nhãn hiển thị + màu nền. */
export interface ReconCountMeta {
  key: string;
  label: string;
  cls: string;
}

/**
 * Chip thống kê số đơn/package theo trạng thái đối soát (nền màu như badge). Chỉ hiện loại có count >
 * 0, theo đúng thứ tự {@code meta}; rỗng hết → không render gì.
 */
export function ReconCountChips({
  counts,
  meta,
}: {
  counts: Record<string, number>;
  meta: readonly ReconCountMeta[];
}) {
  const shown = meta.filter((m) => (counts[m.key] ?? 0) > 0);
  if (shown.length === 0) {
    return null;
  }
  return (
    <div className="mt-1.5 flex flex-wrap gap-1.5">
      {shown.map((m) => (
        <span
          key={m.key}
          className={"inline-flex items-center rounded-md px-2 py-0.5 text-xs font-medium " + m.cls}
        >
          {counts[m.key]} {m.label}
        </span>
      ))}
    </div>
  );
}

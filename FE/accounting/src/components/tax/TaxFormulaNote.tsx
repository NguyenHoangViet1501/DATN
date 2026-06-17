import { type ReactNode } from "react";

/**
 * Box ghi chú công thức tính thuế (khớp các ô vàng trong bảng tham chiếu gốc). Chỉ hiển thị tham
 * khảo — phần tính thuế thực tế làm ở bước đối soát sau.
 */
export function TaxFormulaNote({ title, children }: { title: string; children: ReactNode }) {
  return (
    <div className="rounded-md border border-amber-200 bg-amber-50 p-4 text-sm text-amber-900">
      <h2 className="mb-2 font-semibold">{title}</h2>
      <ul className="flex flex-col gap-1">{children}</ul>
    </div>
  );
}

/** 1 dòng công thức: nhãn + biểu thức (mono). */
export function FormulaItem({ label, expr }: { label: string; expr: string }) {
  return (
    <li className="flex flex-col gap-0.5 sm:flex-row sm:items-baseline sm:gap-2">
      <span className="font-medium">{label}</span>
      <code className="rounded bg-white/70 px-1.5 py-0.5 font-mono text-[13px] text-amber-950">
        {expr}
      </code>
    </li>
  );
}

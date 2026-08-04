import type { ReactNode } from "react";
import { Calculator } from "lucide-react";

interface TaxFormulaNoteProps {
  title: string;
  children: ReactNode;
}

/**
 * Box ghi chú công thức tính thuế nâng cấp dạng Formula Accent Card với icon Calculator và code badges.
 */
export function TaxFormulaNote({ title, children }: TaxFormulaNoteProps) {
  return (
    <div className="rounded-xl border border-amber-200/80 bg-amber-50/60 p-4 text-sm text-amber-950 shadow-2xs">
      <div className="flex items-center gap-2 border-b border-amber-200/60 pb-2.5 mb-3">
        <Calculator className="h-4 w-4 text-amber-700 shrink-0" />
        <h2 className="font-bold text-amber-900">{title}</h2>
      </div>
      <ul className="flex flex-col gap-2">{children}</ul>
    </div>
  );
}

/** 1 dòng công thức: nhãn + biểu thức (mono). */
export function FormulaItem({ label, expr }: { label: string; expr: string }) {
  return (
    <li className="flex flex-col gap-1 sm:flex-row sm:items-baseline sm:gap-2 text-xs sm:text-sm">
      <span className="font-medium text-amber-900 shrink-0">{label}:</span>
      <code className="inline-block rounded-md border border-amber-200/80 bg-white/90 px-2 py-0.5 font-mono text-xs font-semibold text-amber-950 shadow-2xs">
        {expr}
      </code>
    </li>
  );
}

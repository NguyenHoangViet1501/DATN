import type { ReactNode } from "react";

export type BadgeVariant =
  | "starter"
  | "bronze"
  | "silver"
  | "gold"
  | "platinum"
  | "diamond"
  | "tier6"
  | "success"
  | "info"
  | "warning"
  | "neutral";

interface BadgeProps {
  variant?: BadgeVariant;
  children: ReactNode;
  icon?: ReactNode;
  className?: string;
}

const VARIANT_STYLES: Record<BadgeVariant, string> = {
  starter: "bg-slate-100 text-slate-700 border-slate-300",
  bronze: "bg-amber-100/80 text-amber-800 border-amber-300",
  silver: "bg-slate-200 text-slate-800 border-slate-300",
  gold: "bg-yellow-100 text-yellow-800 border-yellow-400 font-semibold shadow-xs",
  platinum: "bg-cyan-100 text-cyan-800 border-cyan-300 font-semibold",
  diamond: "bg-indigo-100 text-indigo-800 border-indigo-300 font-semibold shadow-xs",
  tier6: "bg-emerald-100 text-emerald-800 border-emerald-300 font-semibold",
  success: "bg-emerald-50 text-emerald-700 border-emerald-200",
  info: "bg-sky-50 text-sky-700 border-sky-200",
  warning: "bg-amber-50 text-amber-700 border-amber-200",
  neutral: "bg-zinc-100 text-zinc-600 border-zinc-200",
};

/** Component hiển thị Badge nhãn pill bo tròn mượt mà kèm hiệu ứng viền & icon. */
export function Badge({ variant = "neutral", children, icon, className = "" }: BadgeProps) {
  const style = VARIANT_STYLES[variant];
  return (
    <span
      className={`inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-xs font-medium transition-colors ${style} ${className}`}
    >
      {icon ? <span className="shrink-0">{icon}</span> : null}
      <span>{children}</span>
    </span>
  );
}

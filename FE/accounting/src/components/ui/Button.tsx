import { Loader2 } from "lucide-react";
import type { ButtonHTMLAttributes, ReactNode } from "react";

export type ButtonVariant = "primary" | "secondary" | "outline" | "ghost" | "danger";
export type ButtonSize = "sm" | "md" | "lg";

type ButtonProps = ButtonHTMLAttributes<HTMLButtonElement> & {
  variant?: ButtonVariant;
  size?: ButtonSize;
  loading?: boolean;
  leftIcon?: ReactNode;
  rightIcon?: ReactNode;
  children: ReactNode;
};

/** Class nền chung của mọi nút (DropdownButton dùng lại để trông y hệt Button). */
export const BUTTON_BASE_STYLES =
  "inline-flex items-center justify-center font-medium transition-all " +
  "focus:outline-none focus-visible:ring-2 focus-visible:ring-offset-2 " +
  "disabled:cursor-not-allowed disabled:opacity-60 ";

export const BUTTON_VARIANT_STYLES: Record<ButtonVariant, string> = {
  primary: "bg-brand text-white shadow-xs hover:bg-brand-dark focus-visible:ring-brand",
  secondary:
    "bg-brand-navy text-white shadow-xs hover:bg-brand-navy/90 focus-visible:ring-brand-navy",
  outline:
    "border border-zinc-300 bg-white text-zinc-700 shadow-xs hover:bg-zinc-50 hover:text-zinc-900 focus-visible:ring-brand",
  ghost:
    "bg-transparent text-zinc-600 hover:bg-zinc-100 hover:text-zinc-900 focus-visible:ring-zinc-400",
  danger: "bg-red-600 text-white shadow-xs hover:bg-red-700 focus-visible:ring-red-500",
};

export const BUTTON_SIZE_STYLES: Record<ButtonSize, string> = {
  sm: "px-2.5 py-1.5 text-xs gap-1.5 rounded-md",
  md: "px-3.5 py-2 text-sm gap-2 rounded-lg",
  lg: "px-4 py-2.5 text-base gap-2.5 rounded-lg",
};

/** Nút chuẩn đa dạng kiểu dáng (Primary, Secondary, Outline, Ghost, Danger) + hỗ trợ Icon. */
export function Button({
  variant = "primary",
  size = "md",
  loading = false,
  leftIcon,
  rightIcon,
  disabled,
  children,
  className = "",
  type = "button",
  ...rest
}: ButtonProps) {
  const isDisabled = disabled === true || loading;

  return (
    <button
      type={type}
      disabled={isDisabled}
      className={
        BUTTON_BASE_STYLES +
        BUTTON_VARIANT_STYLES[variant] +
        " " +
        BUTTON_SIZE_STYLES[size] +
        " " +
        className
      }
      {...rest}
    >
      {loading ? (
        <Loader2 className="h-4 w-4 animate-spin shrink-0" />
      ) : leftIcon ? (
        <span className="shrink-0">{leftIcon}</span>
      ) : null}
      <span>{children}</span>
      {!loading && rightIcon ? <span className="shrink-0">{rightIcon}</span> : null}
    </button>
  );
}

import type { ButtonHTMLAttributes, ReactNode } from "react";

type ButtonProps = ButtonHTMLAttributes<HTMLButtonElement> & {
  loading?: boolean;
  children: ReactNode;
};

/** Nút brand (cam). Tự disable khi loading. */
export function Button({ loading = false, disabled, children, className = "", ...rest }: ButtonProps) {
  return (
    <button
      disabled={disabled === true || loading}
      className={
        "inline-flex w-full items-center justify-center rounded-md bg-brand px-4 py-2.5 " +
        "font-medium text-white transition-colors hover:bg-brand-dark " +
        "focus:outline-none focus-visible:ring-2 focus-visible:ring-brand focus-visible:ring-offset-2 " +
        "disabled:cursor-not-allowed disabled:opacity-60 " +
        className
      }
      {...rest}
    >
      {loading ? "Đang xử lý..." : children}
    </button>
  );
}

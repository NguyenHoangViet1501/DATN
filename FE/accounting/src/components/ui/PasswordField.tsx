"use client";

import {
  forwardRef,
  useState,
  type ChangeEvent,
  type InputHTMLAttributes,
  type SyntheticEvent,
} from "react";

type PasswordFieldProps = Omit<InputHTMLAttributes<HTMLInputElement>, "type"> & {
  label: string;
  error?: string | undefined;
};

/**
 * Ô mật khẩu có nút xem/ẩn (tự kiểm soát, không phụ thuộc nút mặc định trình duyệt — đã ẩn ::-ms-reveal).
 * Nút chỉ hiện khi ô có dữ liệu. Cũng chốt value ở compositionEnd/onBlur cho an toàn với IME.
 */
export const PasswordField = forwardRef<HTMLInputElement, PasswordFieldProps>(function PasswordField(
  { label, error, id, className = "", onChange, onBlur, onCompositionEnd, ...rest },
  ref,
) {
  const [visible, setVisible] = useState(false);
  const [hasValue, setHasValue] = useState(false);

  function commit(e: SyntheticEvent<HTMLInputElement>) {
    setHasValue(e.currentTarget.value.length > 0);
    onChange?.(e as unknown as ChangeEvent<HTMLInputElement>);
  }

  return (
    <div className="flex flex-col gap-1.5">
      <label htmlFor={id} className="text-sm font-medium text-brand-navy">
        {label}
      </label>
      <div className="relative">
        <input
          id={id}
          ref={ref}
          type={visible ? "text" : "password"}
          aria-invalid={error ? true : undefined}
          autoCapitalize="none"
          autoCorrect="off"
          lang="en"
          spellCheck={false}
          onChange={commit}
          onCompositionEnd={(e) => {
            commit(e);
            onCompositionEnd?.(e);
          }}
          onBlur={(e) => {
            commit(e);
            onBlur?.(e);
          }}
          className={
            "w-full rounded-md border border-zinc-300 px-3 py-2.5 pr-10 text-zinc-900 outline-none " +
            "focus:border-brand focus:ring-2 focus:ring-brand/30 " +
            "aria-[invalid=true]:border-red-500 " +
            className
          }
          {...rest}
        />
        {hasValue ? (
          <button
            type="button"
            tabIndex={-1}
            aria-label={visible ? "Ẩn mật khẩu" : "Hiện mật khẩu"}
            aria-pressed={visible}
            onClick={() => setVisible((v) => !v)}
            className="absolute inset-y-0 right-0 flex items-center px-3 text-zinc-500 hover:text-zinc-700"
          >
            {visible ? <EyeOffIcon /> : <EyeIcon />}
          </button>
        ) : null}
      </div>
      {error ? <p className="text-sm text-red-600">{error}</p> : null}
    </div>
  );
});

function EyeIcon() {
  return (
    <svg aria-hidden width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
      <path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7-10-7-10-7Z" strokeLinecap="round" strokeLinejoin="round" />
      <circle cx="12" cy="12" r="3" />
    </svg>
  );
}

function EyeOffIcon() {
  return (
    <svg aria-hidden width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
      <path
        d="M3 3l18 18M10.6 5.1A10.9 10.9 0 0 1 12 5c6.5 0 10 7 10 7a17.6 17.6 0 0 1-3.3 4.1M6.6 6.6A17.6 17.6 0 0 0 2 12s3.5 7 10 7a10.9 10.9 0 0 0 4.4-.9M9.9 9.9a3 3 0 0 0 4.2 4.2"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  );
}

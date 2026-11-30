"use client";

import {
  forwardRef,
  useRef,
  useState,
  type ChangeEvent,
  type InputHTMLAttributes,
  type SyntheticEvent,
} from "react";
import { Eye, EyeOff, LockKeyhole } from "lucide-react";
import {
  FIELD_INPUT_CLASS,
  FIELD_LABEL_CLASS,
  FieldError,
  FieldIcon,
} from "@/components/ui/field-styles";

type PasswordFieldProps = Omit<InputHTMLAttributes<HTMLInputElement>, "type"> & {
  label: string;
  error?: string | undefined;
};

/**
 * Ô mật khẩu có icon khoá + nút xem/ẩn (tự kiểm soát, không phụ thuộc nút mặc định trình duyệt — đã
 * ẩn ::-ms-reveal). Nút chỉ hiện khi ô có dữ liệu. Cũng chốt value ở compositionEnd/onBlur cho an
 * toàn với IME.
 */
export const PasswordField = forwardRef<HTMLInputElement, PasswordFieldProps>(
  function PasswordField(
    { label, error, id, className = "", onChange, onBlur, onCompositionEnd, ...rest },
    ref,
  ) {
    const [visible, setVisible] = useState(false);
    const [hasValue, setHasValue] = useState(false);

    // Giá trị đã báo lên gần nhất: blur/compositionEnd chỉ chốt lại khi giá trị THỰC SỰ khác (để IME
    // an toàn) — tránh bắn onChange thừa khi rời ô trống, làm form báo lỗi "chưa nhập" quá sớm.
    const lastValue = useRef<string | null>(null);
    function emit(e: SyntheticEvent<HTMLInputElement>) {
      lastValue.current = e.currentTarget.value;
      setHasValue(e.currentTarget.value.length > 0);
      onChange?.(e as unknown as ChangeEvent<HTMLInputElement>);
    }
    function commit(e: SyntheticEvent<HTMLInputElement>) {
      // Ô có điều khiển (react-hook-form truyền value) → so với value hiện tại; không thì so với lần
      // báo gần nhất.
      const known = rest.value !== undefined ? String(rest.value) : (lastValue.current ?? "");
      if (e.currentTarget.value !== known) {
        emit(e);
      }
    }

    return (
      <div className="flex flex-col gap-1.5">
        <label htmlFor={id} className={FIELD_LABEL_CLASS}>
          {label}
        </label>
        <div className="relative">
          <FieldIcon>
            <LockKeyhole />
          </FieldIcon>
          <input
            id={id}
            ref={ref}
            type={visible ? "text" : "password"}
            aria-invalid={error ? true : undefined}
            autoCapitalize="none"
            autoCorrect="off"
            lang="en"
            spellCheck={false}
            onChange={emit}
            onCompositionEnd={(e) => {
              commit(e);
              onCompositionEnd?.(e);
            }}
            onBlur={(e) => {
              commit(e);
              onBlur?.(e);
            }}
            className={`${FIELD_INPUT_CLASS} pl-9 pr-10 ${className}`}
            {...rest}
          />
          {(rest.value !== undefined ? String(rest.value).length > 0 : hasValue) ? (
            <button
              type="button"
              tabIndex={-1}
              aria-label={visible ? "Ẩn mật khẩu" : "Hiện mật khẩu"}
              aria-pressed={visible}
              onClick={() => setVisible((v) => !v)}
              className="absolute inset-y-0 right-0 flex items-center px-3 text-zinc-400 hover:text-zinc-700"
            >
              {visible ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
            </button>
          ) : null}
        </div>
        <FieldError message={error} />
      </div>
    );
  },
);

import {
  forwardRef,
  useRef,
  type ChangeEvent,
  type InputHTMLAttributes,
  type ReactNode,
  type SyntheticEvent,
} from "react";
import {
  FIELD_INPUT_CLASS,
  FIELD_LABEL_CLASS,
  FieldError,
  FieldIcon,
} from "@/components/ui/field-styles";

type TextFieldProps = InputHTMLAttributes<HTMLInputElement> & {
  label: string;
  error?: string | undefined;
  /** Icon nhỏ đầu ô (vd <Mail />). */
  icon?: ReactNode;
};

/**
 * Input + label + lỗi. Accessible (label htmlFor + aria-invalid).
 */
export const TextField = forwardRef<HTMLInputElement, TextFieldProps>(function TextField(
  { label, error, icon, id, className = "", onChange, onBlur, onCompositionEnd, ...rest },
  ref,
) {
  // Giá trị đã báo lên gần nhất: blur/compositionEnd chỉ chốt lại khi giá trị THỰC SỰ khác (để IME
  // an toàn) — tránh bắn onChange thừa khi rời ô trống, làm form báo lỗi "chưa nhập" quá sớm.
  const lastValue = useRef<string | null>(null);
  function emit(e: SyntheticEvent<HTMLInputElement>) {
    lastValue.current = e.currentTarget.value;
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
        {icon ? <FieldIcon>{icon}</FieldIcon> : null}
        <input
          id={id}
          ref={ref}
          aria-invalid={error ? true : undefined}
          autoCapitalize="none"
          autoCorrect="off"
          inputMode={rest.type === "email" ? "email" : rest.inputMode}
          lang={rest.type === "email" ? "en" : rest.lang}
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
          className={`${FIELD_INPUT_CLASS} ${icon ? "pl-9" : ""} ${className}`}
          {...rest}
        />
      </div>
      <FieldError message={error} />
    </div>
  );
});

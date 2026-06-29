import { forwardRef, type ChangeEvent, type InputHTMLAttributes, type SyntheticEvent } from "react";

type TextFieldProps = InputHTMLAttributes<HTMLInputElement> & {
  label: string;
  error?: string | undefined;
};

/**
 * Input + label + lỗi. Accessible (label htmlFor + aria-invalid).
 */
export const TextField = forwardRef<HTMLInputElement, TextFieldProps>(function TextField(
  { label, error, id, className = "", onChange, onBlur, onCompositionEnd, ...rest },
  ref,
) {
  function commit(e: SyntheticEvent<HTMLInputElement>) {
    onChange?.(e as unknown as ChangeEvent<HTMLInputElement>);
  }

  return (
    <div className="flex flex-col gap-1.5">
      <label htmlFor={id} className="text-sm font-medium text-brand-navy">
        {label}
      </label>
      <input
        id={id}
        ref={ref}
        aria-invalid={error ? true : undefined}
        autoCapitalize="none"
        autoCorrect="off"
        inputMode={rest.type === "email" ? "email" : rest.inputMode}
        lang={rest.type === "email" ? "en" : rest.lang}
        spellCheck={false}
        onChange={onChange}
        onCompositionEnd={(e) => {
          commit(e);
          onCompositionEnd?.(e);
        }}
        onBlur={(e) => {
          commit(e);
          onBlur?.(e);
        }}
        className={
          "rounded-md border border-zinc-300 px-3 py-2.5 text-zinc-900 outline-none " +
          "focus:border-brand focus:ring-2 focus:ring-brand/30 " +
          "aria-[invalid=true]:border-red-500 " +
          className
        }
        {...rest}
      />
      {error ? <p className="text-sm text-red-600">{error}</p> : null}
    </div>
  );
});

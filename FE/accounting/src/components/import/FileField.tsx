"use client";

import { FileDropzone } from "@/components/import/FileDropzone";

interface Props {
  label: string;
  file: File | null;
  onChange: (file: File | null) => void;
  required?: boolean;
  /** Ghi chú nhỏ cạnh nhãn, vd "Tùy chọn". */
  hint?: string;
  accept?: string;
  disabled?: boolean;
}

/** Nhãn (bắt buộc / tuỳ chọn) + ô kéo-thả file — cho form có nhiều file. */
export function FileField({ label, file, onChange, required, hint, accept, disabled }: Props) {
  return (
    <div className="flex flex-col gap-1.5">
      <span className="text-sm font-medium text-zinc-700">
        {label}
        {required ? <span className="text-red-600"> *</span> : null}
        {hint ? <span className="ml-1.5 text-xs font-normal text-zinc-400">{hint}</span> : null}
      </span>
      <FileDropzone
        file={file}
        onChange={onChange}
        {...(accept ? { accept } : {})}
        {...(disabled ? { disabled } : {})}
      />
    </div>
  );
}

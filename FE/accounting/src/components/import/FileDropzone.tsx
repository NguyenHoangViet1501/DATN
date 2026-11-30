"use client";

import { type ChangeEvent, type DragEvent, useId, useState } from "react";
import { CloudUpload, FileSpreadsheet, X } from "lucide-react";

interface Props {
  file: File | null;
  onChange: (file: File | null) => void;
  /** Đuôi file chấp nhận, vd ".csv" hoặc ".csv,.xlsx". Áp cho cả chọn file lẫn kéo-thả. */
  accept?: string;
  disabled?: boolean;
}

function formatSize(bytes: number): string {
  if (bytes < 1024) {
    return `${bytes} B`;
  }
  if (bytes < 1024 * 1024) {
    return `${(bytes / 1024).toFixed(1)} KB`;
  }
  return `${(bytes / 1024 / 1024).toFixed(1)} MB`;
}

/** Ô chọn file: bấm để chọn hoặc kéo-thả; đã chọn thì hiện thẻ tên + dung lượng + nút bỏ chọn. */
export function FileDropzone({ file, onChange, accept = ".csv", disabled = false }: Props) {
  const inputId = useId();
  const [isDragging, setIsDragging] = useState(false);

  const extensions = accept
    .split(",")
    .map((ext) => ext.trim().toLowerCase())
    .filter((ext) => ext !== "");
  // ".csv,.xlsx" → "CSV / XLSX" cho dòng hướng dẫn.
  const formatLabel = extensions.map((ext) => ext.replace(".", "").toUpperCase()).join(" / ");
  const isAccepted = (f: File) => extensions.some((ext) => f.name.toLowerCase().endsWith(ext));

  const handleInput = (e: ChangeEvent<HTMLInputElement>) => {
    const picked = e.target.files?.[0] ?? null;
    onChange(picked);
    // Xoá value để chọn lại đúng file đó vẫn bắn onChange.
    e.target.value = "";
  };
  const handleDrop = (e: DragEvent<HTMLLabelElement>) => {
    e.preventDefault();
    setIsDragging(false);
    const dropped = e.dataTransfer.files[0];
    if (!disabled && dropped && isAccepted(dropped)) {
      onChange(dropped);
    }
  };
  const handleDragOver = (e: DragEvent<HTMLLabelElement>) => {
    e.preventDefault();
    if (!disabled) {
      setIsDragging(true);
    }
  };

  if (file) {
    return (
      <div className="flex items-center gap-2.5 rounded-md border border-emerald-200 bg-emerald-50/50 px-3 py-2">
        <FileSpreadsheet className="h-5 w-5 shrink-0 text-emerald-600" />
        <div className="min-w-0 flex-1">
          <p className="truncate text-sm font-medium text-zinc-800">{file.name}</p>
          <p className="text-xs text-zinc-500">{formatSize(file.size)}</p>
        </div>
        <button
          type="button"
          aria-label="Bỏ chọn file"
          onClick={() => onChange(null)}
          disabled={disabled}
          className="rounded p-1 text-zinc-400 hover:bg-white hover:text-zinc-700 disabled:opacity-40"
        >
          <X className="h-4 w-4" />
        </button>
      </div>
    );
  }

  return (
    <label
      htmlFor={inputId}
      onDrop={handleDrop}
      onDragOver={handleDragOver}
      onDragLeave={() => setIsDragging(false)}
      className={
        "flex cursor-pointer items-center justify-center gap-2 rounded-md border border-dashed px-4 py-4 text-center transition " +
        (isDragging
          ? "border-brand bg-orange-50/60"
          : "border-zinc-300 bg-zinc-50/50 hover:border-brand/50 hover:bg-orange-50/30")
      }
    >
      <CloudUpload className="h-4 w-4 shrink-0 text-brand" />
      <p className="text-sm text-zinc-600">
        <span className="font-medium text-brand">Chọn file {formatLabel}</span> hoặc kéo thả vào đây
      </p>
      <input
        id={inputId}
        type="file"
        accept={accept}
        disabled={disabled}
        onChange={handleInput}
        className="sr-only"
      />
    </label>
  );
}

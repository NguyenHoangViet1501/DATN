"use client";

import { useEffect, useMemo, useRef, useState } from "react";

/**
 * Một lựa chọn khi nhãn hiển thị KHÁC giá trị gửi đi (vd chọn seller: gửi lên mã, hiển thị "mã
 * (email)"). Danh sách chỉ toàn chuỗi thì truyền thẳng `string[]` như cũ.
 */
export interface SearchableSelectOption {
  value: string;
  label: string;
  /** Chuỗi phụ để khớp khi gõ tìm (vd email) — cộng thêm vào phạm vi tìm ngoài `label`. */
  keywords?: string;
}

interface NormalizedOption {
  value: string;
  label: string;
  haystack: string;
}

/**
 * Số mục render tối đa mỗi lần. Danh sách dài (vài trăm seller) mà đổ hết ra DOM sẽ khựng lúc mở
 * panel, trong khi người dùng chỉ nhìn được ~8 dòng. Phần dư ẩn đi và nhắc gõ tìm.
 */
const MAX_RENDERED = 100;

/**
 * Dropdown chọn 1 giá trị có Ô TÌM KIẾM (combobox): bấm mở panel → gõ để lọc → chọn. Đóng khi bấm ra
 * ngoài hoặc bấm Escape. Nếu truyền {@code allLabel} sẽ có 1 mục "tất cả" ứng với value rỗng. Dùng
 * cho các bộ lọc có danh sách dài (invoice no., seller, xưởng...).
 */
export function SearchableSelect({
  value,
  onChange,
  options,
  allLabel,
  placeholder = "— Chọn —",
  searchPlaceholder = "Tìm...",
  ariaLabel,
  loading = false,
  disabled = false,
  widthClass = "w-56",
}: {
  value: string;
  onChange: (v: string) => void;
  /** Chuỗi (nhãn = giá trị) hoặc object khi nhãn khác giá trị. */
  options: readonly (string | SearchableSelectOption)[];
  /** Có truyền → thêm mục "tất cả" (value ""). */
  allLabel?: string;
  placeholder?: string;
  searchPlaceholder?: string;
  /** Nhãn cho screen reader (§2.12) — mô tả bộ lọc, vd "Lọc theo Seller". */
  ariaLabel?: string;
  loading?: boolean;
  disabled?: boolean;
  widthClass?: string;
}) {
  const [open, setOpen] = useState(false);
  const [search, setSearch] = useState("");
  const ref = useRef<HTMLDivElement>(null);
  const triggerRef = useRef<HTMLButtonElement>(null);

  useEffect(() => {
    if (!open) {
      return;
    }
    const onDoc = (e: MouseEvent) => {
      if (ref.current && !ref.current.contains(e.target as Node)) {
        setOpen(false);
      }
    };
    document.addEventListener("mousedown", onDoc);
    return () => document.removeEventListener("mousedown", onDoc);
  }, [open]);

  const normalized = useMemo<NormalizedOption[]>(
    () =>
      options.map((o) =>
        typeof o === "string"
          ? { value: o, label: o, haystack: o.toLowerCase() }
          : {
              value: o.value,
              label: o.label,
              haystack: (o.label + " " + (o.keywords ?? "")).toLowerCase(),
            },
      ),
    [options],
  );

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return q === "" ? normalized : normalized.filter((o) => o.haystack.includes(q));
  }, [normalized, search]);

  const visible = filtered.slice(0, MAX_RENDERED);
  const hiddenCount = filtered.length - visible.length;
  const selectedLabel = normalized.find((o) => o.value === value)?.label;

  const select = (v: string) => {
    onChange(v);
    setOpen(false);
    setSearch("");
  };

  /** Escape đóng panel và trả focus về nút mở (§2.12 keyboard navigation). */
  const handleEscape = (e: React.KeyboardEvent) => {
    if (e.key === "Escape") {
      e.stopPropagation();
      setOpen(false);
      setSearch("");
      triggerRef.current?.focus();
    }
  };

  return (
    <div ref={ref} className={"relative " + widthClass} onKeyDown={handleEscape}>
      <button
        ref={triggerRef}
        type="button"
        disabled={disabled}
        onClick={() => setOpen((o) => !o)}
        aria-haspopup="listbox"
        aria-expanded={open}
        {...(ariaLabel ? { "aria-label": ariaLabel } : {})}
        className="flex w-full items-center justify-between rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-xs text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none disabled:opacity-50"
      >
        <span className={"truncate " + (value ? "text-zinc-800" : "text-zinc-400")}>
          {selectedLabel ?? (value || allLabel || placeholder)}
        </span>
        <span aria-hidden="true" className="ml-2 shrink-0 text-zinc-400">
          ▾
        </span>
      </button>
      {open ? (
        <div className="absolute z-50 mt-1 w-full rounded-lg border border-zinc-200 bg-white shadow-lg">
          <div className="p-1.5">
            <input
              type="text"
              autoFocus
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder={searchPlaceholder}
              aria-label={searchPlaceholder}
              className="w-full rounded border border-zinc-300 px-2 py-1 text-xs focus:border-brand focus:outline-none"
            />
          </div>
          <div role="listbox" className="max-h-56 overflow-auto pb-1">
            {allLabel !== undefined ? (
              <button
                type="button"
                role="option"
                aria-selected={value === ""}
                onClick={() => select("")}
                className={
                  "block w-full px-3 py-1.5 text-left text-xs hover:bg-brand/10 " +
                  (value === "" ? "bg-brand/5 font-medium text-brand" : "text-zinc-600")
                }
              >
                {allLabel}
              </button>
            ) : null}
            {loading ? (
              <p className="px-3 py-2 text-xs text-zinc-500">Đang tải...</p>
            ) : filtered.length === 0 ? (
              <p className="px-3 py-2 text-xs text-zinc-500">Không có kết quả.</p>
            ) : (
              <>
                {visible.map((o) => (
                  <button
                    key={o.value}
                    type="button"
                    role="option"
                    aria-selected={o.value === value}
                    onClick={() => select(o.value)}
                    className={
                      "block w-full truncate px-3 py-1.5 text-left text-xs hover:bg-brand/10 " +
                      (o.value === value ? "bg-brand/5 font-medium text-brand" : "text-zinc-700")
                    }
                  >
                    {o.label}
                  </button>
                ))}
                {hiddenCount > 0 ? (
                  <p className="px-3 py-2 text-xs text-zinc-500">
                    …còn {hiddenCount} mục — gõ để tìm.
                  </p>
                ) : null}
              </>
            )}
          </div>
        </div>
      ) : null}
    </div>
  );
}

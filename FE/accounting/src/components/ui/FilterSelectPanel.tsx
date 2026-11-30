"use client";

import { Check, Search, X } from "lucide-react";
import { useEffect, useRef, type ReactNode } from "react";
import { createPortal } from "react-dom";

export interface FilterSelectItem {
  value: string;
  label: string;
  colorDot?: string | undefined;
  badge?: ReactNode | undefined;
}

/** Toạ độ panel (đã tính sẵn lúc mở) — panel dựng bằng position: fixed nên không dính overflow. */
export interface FilterSelectCoords {
  top: number;
  left?: number | undefined;
  right?: number | undefined;
  width?: number | undefined;
}

/** Bề rộng ước lượng của panel (min-w-[13rem] + padding) — chỉ dùng để quyết định canh trái/phải. */
const PANEL_WIDTH_ESTIMATE = 230;

/** Khoảng hở giữa nút và panel — khớp mt-1.5 của bản dựng bằng absolute trước đây. */
const PANEL_GAP = 6;

/** Lề tối thiểu với mép màn hình trước khi lật panel sang canh phải. */
const VIEWPORT_MARGIN = 16;

/**
 * Toạ độ panel theo vị trí nút, tính MỘT LẦN lúc mở.
 *
 * <p>{@code fullWidth} thì panel rộng đúng bằng nút (thay cho w-full của bản absolute). Còn lại
 * canh trái, trừ khi bị ép canh phải hoặc canh trái sẽ tràn mép phải màn hình.
 */
export function panelCoordsFor(
  rect: DOMRect,
  options: { align: "left" | "right"; fullWidth: boolean },
): FilterSelectCoords {
  const top = rect.bottom + PANEL_GAP;
  if (options.fullWidth) {
    return { top, left: rect.left, width: rect.width };
  }
  const overflowsRight = rect.left + PANEL_WIDTH_ESTIMATE > window.innerWidth - VIEWPORT_MARGIN;
  if (options.align === "right" || overflowsRight) {
    // Canh mép phải panel theo mép phải nút, NHƯNG không để nó thò ra mép trái màn hình: nút hẹp
    // (chip lọc) trên khổ điện thoại thì panel rộng hơn nút, canh phải xong là lòi sang trái.
    const alignedRight = Math.max(VIEWPORT_MARGIN, window.innerWidth - rect.right);
    const maxRight = Math.max(
      VIEWPORT_MARGIN,
      window.innerWidth - PANEL_WIDTH_ESTIMATE - VIEWPORT_MARGIN,
    );
    return { top, right: Math.min(alignedRight, maxRight) };
  }
  return { top, left: rect.left };
}

interface FilterSelectPanelProps {
  coords: FilterSelectCoords;
  value: string;
  items: readonly FilterSelectItem[];
  allLabel?: string | undefined;
  searchable: boolean;
  searchPlaceholder: string;
  search: string;
  onSearchChange: (value: string) => void;
  onSelect: (value: string) => void;
  onDismiss: () => void;
  panelClassName: string;
  panelRef: React.RefObject<HTMLDivElement | null>;
}

/**
 * Panel danh sách của {@link FilterSelect}, render qua portal ra thẳng {@code document.body}.
 *
 * <p>Portal là BẮT BUỘC chứ không phải cho đẹp: panel hay được mở từ trong dialog hoặc thanh lọc
 * đặt trong khối {@code overflow-y-auto / overflow-hidden} (vd hộp Import bảng giá) — dựng bằng
 * {@code absolute} thì bị chính khối đó xén mất. Ra ngoài body rồi thì chỉ còn phụ thuộc toạ độ
 * tính lúc mở, nên {@link FilterSelect} đóng panel khi trang cuộn/đổi kích thước.
 */
export function FilterSelectPanel({
  coords,
  value,
  items,
  allLabel,
  searchable,
  searchPlaceholder,
  search,
  onSearchChange,
  onSelect,
  onDismiss,
  panelClassName,
  panelRef,
}: FilterSelectPanelProps) {
  const searchInputRef = useRef<HTMLInputElement>(null);

  // Đưa con trỏ vào ô tìm kiếm ngay khi panel mở. Dùng effect + ref thay cho autoFocus để tránh
  // trình duyệt cuộn trang tới panel (panel là position: fixed, cuộn là panel trôi khỏi nút).
  useEffect(() => {
    if (searchable) {
      searchInputRef.current?.focus({ preventScroll: true });
    }
  }, [searchable]);

  if (typeof document === "undefined") {
    return null;
  }

  const optionClass = (selected: boolean): string =>
    "flex w-full items-center justify-between rounded-lg px-2.5 py-1.5 text-left text-xs font-medium transition-colors " +
    (selected
      ? "bg-brand/10 text-brand font-semibold"
      : "text-zinc-700 hover:bg-zinc-100 hover:text-zinc-900");

  return createPortal(
    <div
      ref={panelRef}
      role="listbox"
      onKeyDown={(e) => {
        if (e.key === "Escape") {
          e.stopPropagation();
          onDismiss();
        }
      }}
      style={{
        position: "fixed",
        top: coords.top,
        ...(coords.left === undefined ? {} : { left: coords.left }),
        ...(coords.right === undefined ? {} : { right: coords.right }),
        // Bề rộng khoá cứng theo pixel của nút khi fullWidth. KHÔNG dùng class min-w-full/max-w-none:
        // panel là position: fixed nên "100%" quy về VIEWPORT chứ không phải nút → panel phình rộng
        // bằng cả màn hình, tràn khỏi hộp thoại. Tính bằng px thì không còn phụ thuộc khối cha.
        ...(coords.width === undefined
          ? {}
          : { width: coords.width, minWidth: coords.width, maxWidth: coords.width }),
      }}
      className={
        "z-[70] overflow-hidden rounded-xl border border-zinc-200/90 bg-white p-1.5 shadow-xl ring-1 ring-black/5 focus:outline-none " +
        (coords.width === undefined ? "min-w-[13rem] max-w-xs " : "") +
        panelClassName
      }
    >
      {searchable && (
        <div className="relative mb-1 p-1">
          <Search className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 h-3.5 w-3.5 text-zinc-400" />
          <input
            ref={searchInputRef}
            type="text"
            value={search}
            onChange={(e) => onSearchChange(e.target.value)}
            placeholder={searchPlaceholder}
            className="w-full rounded-lg border border-zinc-200 bg-zinc-50/70 py-1.5 pl-8 pr-7 text-xs text-zinc-800 focus:border-brand focus:bg-white focus:outline-none"
          />
          {search ? (
            <button
              type="button"
              onClick={() => onSearchChange("")}
              className="absolute right-3 top-1/2 -translate-y-1/2 text-zinc-400 hover:text-zinc-600"
            >
              <X className="h-3.5 w-3.5" />
            </button>
          ) : null}
        </div>
      )}

      <div className="max-h-56 overflow-y-auto space-y-0.5">
        {allLabel !== undefined && (
          <button
            type="button"
            role="option"
            aria-selected={value === ""}
            onClick={() => onSelect("")}
            className={optionClass(value === "")}
          >
            <span>{allLabel}</span>
            {value === "" ? <Check className="h-3.5 w-3.5 text-brand shrink-0" /> : null}
          </button>
        )}

        {items.length === 0 ? (
          <p className="px-3 py-3 text-center text-xs text-zinc-400">Không tìm thấy kết quả</p>
        ) : (
          items.map((opt) => {
            const isSelected = opt.value === value;
            return (
              <button
                key={opt.value}
                type="button"
                role="option"
                aria-selected={isSelected}
                onClick={() => onSelect(opt.value)}
                className={optionClass(isSelected)}
              >
                <div className="flex items-center gap-2 truncate">
                  {opt.colorDot ? (
                    <span className={"h-2 w-2 rounded-full shrink-0 " + opt.colorDot} />
                  ) : null}
                  <span className="truncate">{opt.label}</span>
                  {opt.badge ?? null}
                </div>
                {isSelected ? <Check className="h-3.5 w-3.5 text-brand shrink-0" /> : null}
              </button>
            );
          })
        )}
      </div>
    </div>,
    document.body,
  );
}

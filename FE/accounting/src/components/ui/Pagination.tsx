"use client";

import { useMemo } from "react";
import { ChevronLeft, ChevronRight } from "lucide-react";

export interface PaginationProps {
  /** 0-indexed current page number */
  page: number;
  /** Total number of pages */
  totalPages: number;
  /** Callback when page is changed */
  onPageChange: (newPage: number) => void;
  /** Total number of items/elements across all pages (optional) */
  totalElements?: number | undefined;
  /** Label for items (e.g. "sản phẩm", "lần import", "bản ghi") */
  itemLabel?: string | undefined;
  /** Whether to show summary text on the left side */
  showSummary?: boolean | undefined;
  /** Additional CSS class names */
  className?: string | undefined;
  /** Disabled state for all buttons */
  disabled?: boolean | undefined;
}

export function Pagination({
  page,
  totalPages,
  onPageChange,
  totalElements,
  itemLabel = "bản ghi",
  showSummary = true,
  className = "",
  disabled = false,
}: PaginationProps) {
  const safeTotalPages = Math.max(totalPages, 1);
  const currentPage = Math.min(Math.max(0, page), safeTotalPages - 1);

  // Generate pagination items array (e.g. [0, 1, 2, '...', 9])
  const paginationRange = useMemo(() => {
    if (safeTotalPages <= 7) {
      return Array.from({ length: safeTotalPages }, (_, i) => i);
    }

    const items: (number | "ellipsis-start" | "ellipsis-end")[] = [];
    const showLeftEllipsis = currentPage > 3;
    const showRightEllipsis = currentPage < safeTotalPages - 4;

    if (!showLeftEllipsis && showRightEllipsis) {
      // Near start: 0, 1, 2, 3, 4, '...', totalPages - 1
      for (let i = 0; i <= 4; i++) {
        items.push(i);
      }
      items.push("ellipsis-end");
      items.push(safeTotalPages - 1);
    } else if (showLeftEllipsis && !showRightEllipsis) {
      // Near end: 0, '...', totalPages - 5, totalPages - 4, totalPages - 3, totalPages - 2, totalPages - 1
      items.push(0);
      items.push("ellipsis-start");
      for (let i = safeTotalPages - 5; i < safeTotalPages; i++) {
        items.push(i);
      }
    } else {
      // Middle: 0, '...', page - 1, page, page + 1, '...', totalPages - 1
      items.push(0);
      items.push("ellipsis-start");
      items.push(currentPage - 1);
      items.push(currentPage);
      items.push(currentPage + 1);
      items.push("ellipsis-end");
      items.push(safeTotalPages - 1);
    }

    return items;
  }, [currentPage, safeTotalPages]);

  const hasSummary = showSummary && totalElements !== undefined;

  return (
    <div
      className={`flex flex-col gap-3 sm:flex-row sm:items-center ${
        hasSummary ? "sm:justify-between" : "sm:justify-end"
      } ${className}`}
    >
      {hasSummary && (
        <span className="text-xs text-zinc-500">
          Hiển thị trang <strong className="font-semibold text-zinc-800">{currentPage + 1}</strong> /{" "}
          <strong className="font-semibold text-zinc-800">{safeTotalPages}</strong> · Tổng số{" "}
          <strong className="font-semibold text-zinc-800">{totalElements}</strong> {itemLabel}
        </span>
      )}

      <div className="flex items-center gap-1.5">
        {/* Previous page button */}
        <button
          type="button"
          onClick={() => onPageChange(currentPage - 1)}
          disabled={disabled || currentPage <= 0}
          title="Trang trước"
          aria-label="Trang trước"
          className="flex h-9 w-9 items-center justify-center rounded-xl border border-zinc-200/80 bg-white text-zinc-500 transition-colors hover:bg-zinc-100 hover:text-zinc-800 disabled:cursor-not-allowed disabled:opacity-40 disabled:hover:bg-white disabled:hover:text-zinc-500"
        >
          <ChevronLeft className="h-4 w-4" />
        </button>

        {/* Number buttons */}
        {paginationRange.map((item, idx) => {
          if (item === "ellipsis-start" || item === "ellipsis-end") {
            return (
              <span
                key={`${item}-${idx}`}
                className="flex h-9 w-7 items-center justify-center text-xs font-medium text-zinc-400 select-none"
              >
                ...
              </span>
            );
          }

          const isCurrent = item === currentPage;
          return (
            <button
              key={item}
              type="button"
              onClick={() => onPageChange(item)}
              disabled={disabled || isCurrent}
              className={`flex h-9 w-9 items-center justify-center rounded-xl text-xs font-medium transition-all ${
                isCurrent
                  ? "bg-blue-600 text-white font-semibold shadow-xs border border-blue-600"
                  : "border border-zinc-200/80 bg-white text-zinc-700 hover:bg-zinc-100 hover:text-zinc-900"
              }`}
            >
              {item + 1}
            </button>
          );
        })}

        {/* Next page button */}
        <button
          type="button"
          onClick={() => onPageChange(currentPage + 1)}
          disabled={disabled || currentPage + 1 >= safeTotalPages}
          title="Trang sau"
          aria-label="Trang sau"
          className="flex h-9 w-9 items-center justify-center rounded-xl border border-zinc-200/80 bg-white text-zinc-500 transition-colors hover:bg-zinc-100 hover:text-zinc-800 disabled:cursor-not-allowed disabled:opacity-40 disabled:hover:bg-white disabled:hover:text-zinc-500"
        >
          <ChevronRight className="h-4 w-4" />
        </button>
      </div>
    </div>
  );
}

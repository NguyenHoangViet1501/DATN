"use client";

import { type CSSProperties, type RefObject, useLayoutEffect, useState } from "react";

/** Chiều cao tối đa của danh sách (khớp max-h-64 = 256px) — dùng để quyết định lật lên trên. */
const MAX_LIST_HEIGHT = 256;
const GAP = 4;
/** Danh sách hẹp nhất (px) — nút nhỏ (vd chọn giờ "00") vẫn có danh sách dễ bấm. */
const MIN_WIDTH = 72;

/**
 * Toạ độ `position: fixed` cho danh sách xổ xuống neo theo nút mở. Thiếu chỗ phía dưới mà phía trên
 * rộng hơn → lật lên. Tính lại khi cuộn (mọi container, capture) hoặc đổi kích thước cửa sổ.
 */
export function usePopoverPosition(
  anchorRef: RefObject<HTMLElement | null>,
  open: boolean,
): CSSProperties | null {
  const [style, setStyle] = useState<CSSProperties | null>(null);

  useLayoutEffect(() => {
    if (!open) {
      return;
    }
    const update = () => {
      const anchor = anchorRef.current;
      if (!anchor) {
        return;
      }
      const rect = anchor.getBoundingClientRect();
      const spaceBelow = window.innerHeight - rect.bottom;
      const placeAbove = spaceBelow < MAX_LIST_HEIGHT + GAP && rect.top > spaceBelow;
      setStyle({
        left: rect.left,
        minWidth: Math.max(rect.width, MIN_WIDTH),
        ...(placeAbove
          ? { bottom: window.innerHeight - rect.top + GAP }
          : { top: rect.bottom + GAP }),
      });
    };
    update();
    window.addEventListener("scroll", update, true);
    window.addEventListener("resize", update);
    return () => {
      window.removeEventListener("scroll", update, true);
      window.removeEventListener("resize", update);
    };
  }, [anchorRef, open]);

  // Đóng thì không trả toạ độ cũ; mở lại → layout effect tính lại trước khi vẽ.
  return open ? style : null;
}

"use client";

import { useEffect, type RefObject } from "react";

interface PopoverDismissOptions {
  open: boolean;
  /** Vùng chứa nút bấm mở (click bên trong thì không đóng). */
  anchorRef: RefObject<HTMLElement | null>;
  /** Panel nổi — có thể nằm ngoài cây DOM của anchor khi render bằng portal. */
  panelRef: RefObject<HTMLElement | null>;
  /** Đóng lại; {@code returnFocus} = true khi người dùng chủ động huỷ bằng Escape. */
  onDismiss: (returnFocus: boolean) => void;
}

/**
 * Gắn các cách ĐÓNG một panel nổi: bấm ra ngoài, nhấn Escape, và trang cuộn / đổi kích thước.
 *
 * <p>Panel dựng bằng portal nên nằm ngoài cây DOM của nút — sự kiện trong panel KHÔNG bubble về
 * nút được, vì vậy phải nghe ở {@code document} và loại trừ theo cả hai ref.
 *
 * <p>Đóng khi cuộn là cố ý: toạ độ panel tính một lần lúc mở (position: fixed), trang cuộn tiếp thì
 * panel sẽ trôi khỏi nút. Riêng cuộn BÊN TRONG panel (danh sách dài) thì bỏ qua.
 */
export function usePopoverDismiss({
  open,
  anchorRef,
  panelRef,
  onDismiss,
}: PopoverDismissOptions): void {
  useEffect(() => {
    if (!open) {
      return;
    }
    const isInside = (target: EventTarget | null): boolean =>
      target instanceof Node &&
      ((anchorRef.current?.contains(target) ?? false) ||
        (panelRef.current?.contains(target) ?? false));

    const handleDocumentClick = (e: MouseEvent) => {
      if (!isInside(e.target)) {
        onDismiss(false);
      }
    };
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") {
        onDismiss(true);
      }
    };
    const handleScrollOrResize = (e: Event) => {
      if (e.type === "scroll" && panelRef.current?.contains(e.target as Node) === true) {
        return;
      }
      onDismiss(false);
    };

    document.addEventListener("mousedown", handleDocumentClick);
    document.addEventListener("keydown", handleKeyDown);
    window.addEventListener("scroll", handleScrollOrResize, true);
    window.addEventListener("resize", handleScrollOrResize);
    return () => {
      document.removeEventListener("mousedown", handleDocumentClick);
      document.removeEventListener("keydown", handleKeyDown);
      window.removeEventListener("scroll", handleScrollOrResize, true);
      window.removeEventListener("resize", handleScrollOrResize);
    };
  }, [open, anchorRef, panelRef, onDismiss]);
}

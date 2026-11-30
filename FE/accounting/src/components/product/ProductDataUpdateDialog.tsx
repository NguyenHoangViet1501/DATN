"use client";

import { useCallback, useState } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { Layers, PackageCheck, RefreshCw, Tags } from "lucide-react";
import { PriceSheetImportPanel } from "@/components/product/PriceSheetImportPanel";
import { ProductUpdateImportPanel } from "@/components/product/ProductUpdateImportPanel";
import { Tier6FileImportPanel } from "@/components/product/Tier6FileImportPanel";
import { Modal } from "@/components/ui/Modal";

interface Props {
  open: boolean;
  onClose: () => void;
}

type UpdateTab = "PRICE_SHEET" | "PRODUCT" | "TIER6";

const TABS: ReadonlyArray<{ id: UpdateTab; label: string; icon: typeof Tags }> = [
  { id: "PRICE_SHEET", label: "Bảng giá", icon: Tags },
  { id: "PRODUCT", label: "Thông tin sản phẩm", icon: PackageCheck },
  { id: "TIER6", label: "Giá Tier 6", icon: Layers },
];

/**
 * Dialog "Cập nhật sản phẩm & giá" gộp 3 luồng import: bảng giá, file master sản phẩm, giá Tier 6.
 * Mỗi tab là 1 panel TỰ GIỮ STATE và tab không active thì không render (§2.7). Đang chạy → khoá
 * đổi tab + nút đóng.
 */
export function ProductDataUpdateDialog({ open, onClose }: Props) {
  const [tab, setTab] = useState<UpdateTab>("PRICE_SHEET");
  const [running, setRunning] = useState(false);
  const queryClient = useQueryClient();

  // useCallback: panel gọi trong useEffect nên hàm phải ổn định, tránh vòng lặp render (§2.7).
  const handleRunningChange = useCallback((next: boolean) => setRunning(next), []);
  const close = useCallback(() => {
    if (running) {
      return;
    }
    // Sản phẩm / giá có thể vừa đổi → làm mới catalog + chi tiết SKU.
    void queryClient.invalidateQueries({ queryKey: ["product-catalog"] });
    void queryClient.invalidateQueries({ queryKey: ["product-variants"] });
    setTab("PRICE_SHEET");
    onClose();
  }, [running, queryClient, onClose]);

  return (
    <Modal
      open={open}
      onClose={close}
      closeDisabled={running}
      title="Cập nhật sản phẩm & giá"
      description="Nhập file CSV để cập nhật bảng giá, thông tin sản phẩm hoặc giá Tier 6."
      icon={<RefreshCw className="h-4 w-4" />}
      widthClassName="max-w-xl"
    >
      <div
        role="tablist"
        aria-label="Loại cập nhật"
        className="mb-4 grid grid-cols-3 gap-1 rounded-lg bg-zinc-100 p-1"
      >
        {TABS.map((t) => {
          const active = t.id === tab;
          const Icon = t.icon;
          return (
            <button
              key={t.id}
              type="button"
              role="tab"
              aria-selected={active}
              disabled={running && !active}
              onClick={() => setTab(t.id)}
              className={
                "flex items-center justify-center gap-1.5 rounded-md px-2 py-1.5 text-xs font-semibold transition " +
                "disabled:cursor-not-allowed disabled:opacity-50 " +
                (active ? "bg-white text-brand shadow-xs" : "text-zinc-600 hover:text-zinc-900")
              }
            >
              <Icon
                className={"h-3.5 w-3.5 shrink-0 " + (active ? "text-brand" : "text-zinc-400")}
              />
              <span className="truncate">{t.label}</span>
            </button>
          );
        })}
      </div>

      <div role="tabpanel">
        {tab === "PRICE_SHEET" ? (
          <PriceSheetImportPanel onClose={close} onRunningChange={handleRunningChange} />
        ) : tab === "PRODUCT" ? (
          <ProductUpdateImportPanel onClose={close} onRunningChange={handleRunningChange} />
        ) : (
          <Tier6FileImportPanel onClose={close} onRunningChange={handleRunningChange} />
        )}
      </div>
    </Modal>
  );
}

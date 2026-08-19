"use client";

import { useCallback, useState } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { Tier6FileImportPanel } from "@/components/product/Tier6FileImportPanel";
import { Tier6OraclePanel } from "@/components/product/Tier6OraclePanel";

interface Props {
  open: boolean;
  onClose: () => void;
}

type Tier6Source = "ORACLE" | "FILE";

const TABS: ReadonlyArray<{ source: Tier6Source; label: string }> = [
  { source: "ORACLE", label: "Từ Oracle" },
  { source: "FILE", label: "Từ file CSV" },
];

/**
 * Dialog "Cập nhật giá Tier 6" gộp cả 2 nguồn: query thẳng Oracle (mặc định) hoặc nạp file CSV thủ
 * công. Mỗi tab là 1 component TỰ GIỮ STATE của mình và tab không active thì không render (§2.7) →
 * chuyển tab không kéo theo state chéo, và panel Oracle không phải giữ file đang chọn của panel kia.
 */
export function AutoTier6UpdateDialog({ open, onClose }: Props) {
  const [source, setSource] = useState<Tier6Source>("ORACLE");
  const [running, setRunning] = useState(false);
  const queryClient = useQueryClient();

  // useCallback: panel gọi trong useEffect nên hàm phải ổn định, tránh vòng lặp render (§2.7).
  const handleRunningChange = useCallback((next: boolean) => setRunning(next), []);

  if (!open) {
    return null;
  }

  const close = () => {
    if (running) {
      return;
    }
    // Giá vừa đổi → làm mới catalog/variant để bảng sản phẩm hiện giá mới.
    void queryClient.invalidateQueries({ queryKey: ["product-catalog"] });
    void queryClient.invalidateQueries({ queryKey: ["product-variants"] });
    setSource("ORACLE");
    onClose();
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
      <div
        role="dialog"
        aria-modal="true"
        aria-label="Cập nhật giá Tier 6"
        className="flex max-h-[90vh] w-full max-w-5xl flex-col rounded-lg bg-white p-6 shadow-xl"
      >
        <div className="mb-4 flex items-center justify-between">
          <h2 className="text-lg font-bold text-brand-navy">Cập nhật giá Tier 6</h2>
          <button
            type="button"
            aria-label="Đóng"
            onClick={close}
            disabled={running}
            className="rounded p-1 text-zinc-500 hover:bg-zinc-100 disabled:opacity-40"
          >
            ✕
          </button>
        </div>

        <div className="mb-4 flex gap-1" role="tablist" aria-label="Nguồn giá Tier 6">
          {TABS.map((tab) => (
            <button
              key={tab.source}
              type="button"
              role="tab"
              aria-selected={source === tab.source}
              onClick={() => setSource(tab.source)}
              disabled={running}
              className={`rounded-md px-3 py-1.5 text-sm font-medium disabled:cursor-not-allowed disabled:opacity-50 ${
                source === tab.source ? "bg-brand/10 text-brand" : "text-zinc-600 hover:bg-zinc-100"
              }`}
            >
              {tab.label}
            </button>
          ))}
        </div>

        {source === "ORACLE" ? (
          <Tier6OraclePanel onClose={close} onRunningChange={handleRunningChange} />
        ) : (
          <Tier6FileImportPanel onClose={close} onRunningChange={handleRunningChange} />
        )}
      </div>
    </div>
  );
}

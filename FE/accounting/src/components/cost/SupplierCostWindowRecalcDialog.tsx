"use client";

import { useState } from "react";
import { Button } from "@/components/ui/Button";
import { authErrorMessage } from "@/features/auth/api/auth-api";
import {
  useRecalcSupplierCostWindow,
  useSupplierCostPriceWindows,
} from "@/features/supplier-cost/hooks/use-supplier-cost";

/** ISO date/datetime → "dd/MM/yyyy"; thiếu → "—". */
function fmtDate(s: string | null): string {
  if (s == null || s === "") {
    return "—";
  }
  const datePart = s.split("T")[0] ?? s;
  const [y, m, d] = datePart.split("-");
  return y && m && d ? `${d}/${m}/${y}` : datePart;
}

/**
 * Chọn ĐỢT bảng giá trả sup rồi đối soát lại các package đã tích — dùng khi xưởng chốt là lô hàng
 * đó ăn bảng giá khác với bảng mà ngày thanh toán trỏ tới.
 *
 * <p>Chỉ trong phạm vi MỘT xưởng (BE chặn nếu tích lẫn xưởng), và chỉ đổi bảng GIÁ TRẢ SUP: bậc
 * cân ship / thuế nhập khẩu vẫn theo ngày thanh toán của đơn.
 */
export function SupplierCostWindowRecalcDialog({
  open,
  jobId,
  packageIds,
  onClose,
  onDone,
}: {
  open: boolean;
  jobId: string;
  /** PACKAGE_ID đang tích ở bảng. */
  packageIds: string[];
  onClose: () => void;
  /** Gọi sau khi tính lại xong (để trang xoá lựa chọn và hiện thông báo). */
  onDone: (message: string) => void;
}) {
  const [applyFrom, setApplyFrom] = useState<string | null>(null);
  const windowsQuery = useSupplierCostPriceWindows(jobId, packageIds, open);
  const recalc = useRecalcSupplierCostWindow(jobId);

  if (!open) {
    return null;
  }

  const windows = windowsQuery.data ?? [];

  const close = () => {
    if (recalc.isPending) {
      return;
    }
    setApplyFrom(null);
    recalc.reset();
    onClose();
  };

  const run = () => {
    if (applyFrom == null) {
      return;
    }
    recalc.mutate(
      { packageIds, applyFrom },
      {
        onSuccess: (r) => {
          setApplyFrom(null);
          recalc.reset();
          const parts = [
            `Đã đối soát lại ${r.packages} package (${r.lines} dòng) theo bảng giá ${fmtDate(applyFrom)}`,
            `${r.matchedPackages} package khớp`,
          ];
          if (r.stillMissingPrice > 0) {
            parts.push(`${r.stillMissingPrice} dòng bảng giá này không có giá`);
          }
          if (r.guessedTaxFlagLines > 0) {
            parts.push(`${r.guessedTaxFlagLines} dòng phải suy lại cờ thuế (import từ trước)`);
          }
          onDone(`${parts.join(" · ")}.`);
        },
      },
    );
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
      <div className="w-full max-w-lg rounded-lg bg-white p-6 shadow-xl">
        <div className="mb-4 flex items-center justify-between">
          <h2 className="text-lg font-bold text-brand-navy">Đối soát lại theo bảng giá</h2>
          <button
            type="button"
            aria-label="Đóng"
            onClick={close}
            disabled={recalc.isPending}
            className="rounded p-1 text-zinc-500 hover:bg-zinc-100 disabled:opacity-40"
          >
            ✕
          </button>
        </div>

        <p className="mb-3 text-sm text-zinc-500">
          Tính lại {packageIds.length} package đã chọn bằng đúng bảng giá được chỉ định, thay vì
          bảng giá hiệu lực ở payment date của đơn. Giá ship theo cân và thuế nhập khẩu vẫn theo
          payment date.
        </p>

        {windowsQuery.isLoading ? (
          <p className="text-sm text-zinc-600">Đang tải danh sách bảng giá…</p>
        ) : windowsQuery.isError ? (
          <p className="text-sm text-red-600">{authErrorMessage(windowsQuery.error)}</p>
        ) : windows.length === 0 ? (
          <p className="text-sm text-amber-700">
            Xưởng này chưa có bảng giá trả sup nào đang hiệu lực.
          </p>
        ) : (
          <div className="flex max-h-64 flex-col gap-1.5 overflow-y-auto rounded-lg border border-zinc-200 bg-zinc-50 p-2">
            {windows.map((w) => (
              <label
                key={w.applyFrom}
                className="flex cursor-pointer items-start gap-2 rounded-md px-2 py-1.5 text-xs hover:bg-white"
              >
                <input
                  type="radio"
                  name="supplier-cost-price-window"
                  checked={applyFrom === w.applyFrom}
                  onChange={() => setApplyFrom(w.applyFrom)}
                  className="mt-0.5 h-3.5 w-3.5 cursor-pointer accent-brand-navy"
                />
                <span className="min-w-0">
                  <span className="font-semibold text-zinc-800">
                    Từ {fmtDate(w.applyFrom)}
                    {w.applyTo ? ` đến ${fmtDate(w.applyTo)}` : ""}
                  </span>
                  <span className="block text-zinc-500 [overflow-wrap:anywhere]">
                    {w.rowCount.toLocaleString("en-US")} dòng giá
                    {w.sourceFile ? ` · ${w.sourceFile}` : ""}
                  </span>
                </span>
              </label>
            ))}
          </div>
        )}

        {recalc.isError ? (
          <p className="mt-3 text-sm text-red-600">{authErrorMessage(recalc.error)}</p>
        ) : null}

        <div className="mt-4 flex justify-end gap-2">
          <Button variant="outline" onClick={close} disabled={recalc.isPending}>
            Huỷ
          </Button>
          <Button onClick={run} loading={recalc.isPending} disabled={applyFrom == null}>
            Đối soát lại
          </Button>
        </div>
      </div>
    </div>
  );
}

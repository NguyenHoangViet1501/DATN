"use client";

import { useState } from "react";
import { Button } from "@/components/ui/Button";
import { DateTime24Field } from "@/components/ui/DateTime24Field";
import { authErrorMessage } from "@/features/auth/api/auth-api";
import { useLocations } from "@/features/location/hooks/use-locations";
import { useSubmitShipWeightImport } from "@/features/supplier-ship/hooks/use-supplier-ship";

interface Props {
  onClose: () => void;
}

/**
 * Import bảng giá SHIP TRẢ SUP theo bậc cân (file dạng ma trận: dòng = nước, cột = trần cân).
 *
 * <p>Phải CHỌN XƯỞNG ở đây vì file giá ship không có cột Location như file giá trả sup. Import
 * chạy đồng bộ nên xong là có kết quả ngay, không cần poll job.
 *
 * <p>Chỉ được render KHI ĐANG MỞ (xem {@code SupplierShipImportButton}) nên state form tự sạch mỗi
 * lần mở — không cần effect reset.
 */
export function ImportSupplierShipDialog({ onClose }: Props) {
  const locations = useLocations();
  const submit = useSubmitShipWeightImport();
  const [file, setFile] = useState<File | null>(null);
  const [workshopKey, setWorkshopKey] = useState("");
  const [applyFrom, setApplyFrom] = useState("");
  const [applyTo, setApplyTo] = useState("");

  const tags = [...new Set((locations.data ?? []).map((l) => l.tag))].filter(Boolean).sort();
  const invalidRange = applyFrom !== "" && applyTo !== "" && applyTo < applyFrom;
  const result = submit.data;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
      <div className="w-full max-w-lg rounded-lg bg-white p-6 shadow-xl">
        <div className="mb-4 flex items-center justify-between">
          <h2 className="text-lg font-bold text-brand-navy">Import giá ship trả sup</h2>
          <button
            type="button"
            aria-label="Đóng"
            onClick={onClose}
            disabled={submit.isPending}
            className="rounded p-1 text-zinc-500 hover:bg-zinc-100 disabled:opacity-40"
          >
            ✕
          </button>
        </div>

        {result ? (
          <div className="flex flex-col gap-3">
            <div className="rounded-md bg-emerald-50 p-3 text-sm text-emerald-800">
              Đã lưu <b>{result.prices}</b> bậc giá từ <b>{result.rows}</b> dòng nước cho xưởng{" "}
              <b>{result.workshopKey}</b>
              {result.deactivated > 0 ? (
                <> (thay {result.deactivated} bản cũ của cùng đợt).</>
              ) : (
                <>.</>
              )}
            </div>
            <div className="flex justify-end">
              <Button onClick={onClose}>Đóng</Button>
            </div>
          </div>
        ) : (
          <div className="flex flex-col gap-4">
            <p className="text-sm text-zinc-500">
              File dạng ma trận bậc cân: hàng 1 là tên khối giá (bỏ qua), hàng 2 là header
              <span className="font-mono"> Country · Code · Product · 249 · 499 …</span>. Ô để trống
              nghĩa là xưởng không nhận cân đó.
            </p>

            <label className="flex flex-col gap-1 text-sm">
              <span className="font-medium text-zinc-700">
                Xưởng <span className="text-red-500">*</span>
              </span>
              <select
                value={workshopKey}
                onChange={(e) => setWorkshopKey(e.target.value)}
                className="rounded-md border border-zinc-300 px-3 py-2 focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand"
              >
                <option value="">— Chọn xưởng —</option>
                {tags.map((tag) => (
                  <option key={tag} value={tag}>
                    {tag}
                  </option>
                ))}
              </select>
            </label>

            <div className="flex flex-col gap-3 rounded-md border border-zinc-200 bg-zinc-50/60 p-3">
              <DateTime24Field
                label="Ngày bắt đầu áp dụng"
                required
                value={applyFrom}
                onChange={setApplyFrom}
              />
              <DateTime24Field
                label="Ngày kết thúc (tùy chọn)"
                value={applyTo}
                onChange={setApplyTo}
              />
              <p className="text-xs text-zinc-500">
                Mỗi lần import là một ĐỢT giá. Import lại cùng ngày bắt đầu sẽ thay dữ liệu đúng đợt
                đó, các đợt khác giữ nguyên.
              </p>
              {invalidRange ? (
                <p className="text-xs text-red-600">Ngày kết thúc phải sau ngày bắt đầu.</p>
              ) : null}
            </div>

            <input
              type="file"
              accept=".csv,text/csv"
              onChange={(e) => setFile(e.target.files?.[0] ?? null)}
              className="block w-full text-sm file:mr-3 file:rounded-md file:border-0 file:bg-brand/10 file:px-3 file:py-2 file:text-brand"
            />

            {submit.isError ? (
              <p className="text-sm text-red-600">{authErrorMessage(submit.error)}</p>
            ) : null}

            <div className="flex justify-end gap-2">
              <Button variant="outline" onClick={onClose}>
                Huỷ
              </Button>
              <Button
                loading={submit.isPending}
                disabled={!file || workshopKey === "" || applyFrom === "" || invalidRange}
                onClick={() => {
                  if (!file) {
                    return;
                  }
                  submit.mutate({
                    file,
                    workshopKey,
                    applyFrom,
                    ...(applyTo ? { applyTo } : {}),
                  });
                }}
              >
                Tải lên &amp; lưu
              </Button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}

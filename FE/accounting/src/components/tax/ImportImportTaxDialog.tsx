"use client";

import { type ReactNode, useState } from "react";
import { Button } from "@/components/ui/Button";
import { DateTime24Field } from "@/components/ui/DateTime24Field";
import { Select, type SelectOption } from "@/components/ui/Select";
import { authErrorMessage } from "@/features/auth/api/auth-api";
import { useImportImportTaxCsv } from "@/features/tax/hooks/use-tax-rates";

type CalcType = "quantity" | "package";

const CALC_TYPE_OPTIONS: readonly SelectOption<CalcType>[] = [
  { value: "quantity", label: "Tính theo Quantity (US, WW)" },
  { value: "package", label: "Tính theo Package (EU, WW)" },
];

interface Props {
  open: boolean;
  onClose: () => void;
}

export function ImportImportTaxDialog({ open, onClose }: Props) {
  const [file, setFile] = useState<File | null>(null);
  const [calcType, setCalcType] = useState<CalcType>("quantity");
  // Cửa sổ hiệu lực thuế (ISO yyyy-MM-ddTHH:mm, giờ 24h) — nhập giống hệt import bảng giá xưởng:
  // chọn ngày mà không đụng giờ = 00:00 ngày đó.
  const [applyFrom, setApplyFrom] = useState("");
  const [applyTo, setApplyTo] = useState("");
  const importMutation = useImportImportTaxCsv();
  const result = importMutation.data;

  if (!open) {
    return null;
  }

  // END để 00:00 = BE coi như cuối ngày → so sánh hợp lệ cũng phải dùng cuối ngày, tránh báo lỗi oan.
  const endForCompare = applyTo.endsWith("T00:00") ? `${applyTo.slice(0, 10)}T23:59` : applyTo;
  const invalidRange = applyFrom !== "" && applyTo !== "" && endForCompare < applyFrom;

  const reset = () => {
    setFile(null);
    importMutation.reset();
  };

  const close = () => {
    if (importMutation.isPending) {
      return;
    }
    reset();
    onClose();
  };

  const start = () => {
    if (file && applyFrom !== "" && !invalidRange) {
      // exactOptionalPropertyTypes: bỏ hẳn key khi không chọn ngày kết thúc, không gán undefined.
      importMutation.mutate({
        file,
        calcType,
        applyFrom,
        ...(applyTo === "" ? {} : { applyTo }),
      });
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
      <div className="w-full max-w-lg rounded-lg bg-white p-6 shadow-xl max-h-[90vh] flex flex-col">
        <div className="mb-4 flex items-center justify-between shrink-0">
          <h2 className="text-lg font-bold text-brand-navy">Nhập file thuế nhập khẩu</h2>
          <button
            id="btn-close-import-tax-dialog"
            type="button"
            aria-label="Đóng"
            onClick={close}
            disabled={importMutation.isPending}
            className="rounded p-1 text-zinc-500 hover:bg-zinc-100 disabled:opacity-40"
          >
            ✕
          </button>
        </div>

        {result ? (
          <div className="flex flex-col gap-3 overflow-hidden flex-1">
            <div className="rounded-md bg-green-50 p-3 text-sm text-green-700 shrink-0">
              Đã nạp thuế nhập khẩu xong.
            </div>
            <dl className="grid grid-cols-2 gap-x-4 gap-y-1 text-sm shrink-0">
              <Stat label="Dòng đọc được" value={result.totalRows} />
              <Stat label="Variant cập nhật" value={result.pricedRows} />
              <Stat label="Variant tạo mới thuế" value={result.createdRows} />
              <Stat label="Dòng bị bỏ qua" value={result.skippedRows} />
            </dl>

            {result.details.length > 0 ? (
              <div className="flex-1 overflow-auto border border-zinc-200 rounded-md p-2 bg-zinc-50 text-xs text-zinc-600 flex flex-col gap-1 max-h-[30vh]">
                <div className="font-semibold text-zinc-700 mb-1">Chi tiết cảnh báo:</div>
                {result.details.map((d, i) => (
                  <div key={i} className="font-mono">
                    {d}
                  </div>
                ))}
              </div>
            ) : null}

            <div className="flex justify-end gap-2 shrink-0 pt-2 border-t border-zinc-100">
              <SecondaryButton id="btn-reset-import-tax" onClick={reset}>
                Nhập file khác
              </SecondaryButton>
              <Button id="btn-finish-import-tax" onClick={close}>
                Xong
              </Button>
            </div>
          </div>
        ) : (
          <div className="flex flex-col gap-4">
            <p className="text-sm text-zinc-500">
              Chọn file CSV cấu hình thuế nhập khẩu (ví dụ <b>Tax nhập khẩu Giá bán Fansipan.csv</b>
              ). Hệ thống sẽ dựa vào Shortcode, Location tag, Size, Color để tìm Variant tương ứng
              và gán thuế.
            </p>

            <div className="flex flex-col gap-1">
              <label
                htmlFor="select-import-tax-type"
                className="text-sm font-semibold text-zinc-700"
              >
                Loại tính thuế khi nhập:
              </label>
              <Select
                id="select-import-tax-type"
                value={calcType}
                onChange={setCalcType}
                options={CALC_TYPE_OPTIONS}
              />
            </div>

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
                Giờ nhập theo định dạng 24h (00–23); chọn ngày mà không đụng giờ = 00:00 ngày đó. Để
                trống ngày kết thúc = áp dụng vô thời hạn. Ngày kết thúc để giờ 00:00 = hết hiệu lực
                cuối ngày đó. Đối soát lấy mức thuế theo payment date của đơn.
              </p>
              {invalidRange ? (
                <p className="text-xs text-red-600">Ngày kết thúc phải sau ngày bắt đầu.</p>
              ) : null}
            </div>

            <input
              id="input-file-import-tax"
              type="file"
              accept=".csv,text/csv"
              onChange={(e) => setFile(e.target.files?.[0] ?? null)}
              className="block w-full text-sm file:mr-3 file:rounded-md file:border-0 file:bg-brand/10 file:px-3 file:py-2 file:text-brand"
            />
            {importMutation.isError ? (
              <p className="text-sm text-red-600">{authErrorMessage(importMutation.error)}</p>
            ) : null}
            <div className="flex justify-end gap-2 pt-2">
              <SecondaryButton id="btn-cancel-import-tax" onClick={close}>
                Huỷ
              </SecondaryButton>
              <Button
                id="btn-submit-import-tax"
                onClick={start}
                loading={importMutation.isPending}
                disabled={!file || applyFrom === "" || invalidRange}
              >
                Tải lên &amp; nạp thuế
              </Button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}

function Stat({ label, value }: { label: string; value: number }) {
  return (
    <>
      <dt className="text-zinc-500">{label}</dt>
      <dd className="text-right font-medium text-brand-navy">{value}</dd>
    </>
  );
}

function SecondaryButton({
  id,
  children,
  onClick,
}: {
  id?: string;
  children: ReactNode;
  onClick: () => void;
}) {
  return (
    <button
      id={id}
      type="button"
      onClick={onClick}
      className="rounded-md border border-zinc-300 px-3 py-1.5 text-sm font-medium text-zinc-700 hover:bg-zinc-100"
    >
      {children}
    </button>
  );
}

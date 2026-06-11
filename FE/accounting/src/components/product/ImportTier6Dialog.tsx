"use client";

import { type ReactNode, useState } from "react";
import { Button } from "@/components/ui/Button";
import { authErrorMessage } from "@/features/auth/api/auth-api";
import { useSubmitTier6Import } from "@/features/product/hooks/use-price-import";

interface Props {
  open: boolean;
  onClose: () => void;
}

/**
 * Dialog nạp giá Tier 6 (file cột S_SKU + TIER_6_PRICE). Đồng bộ: upload → BE upsert bậc TIER_6 theo
 * SKU → trả thống kê ngay (không poll như import bảng giá).
 */
export function ImportTier6Dialog({ open, onClose }: Props) {
  const [file, setFile] = useState<File | null>(null);
  const submit = useSubmitTier6Import();
  const result = submit.data;

  if (!open) {
    return null;
  }

  const reset = () => {
    setFile(null);
    submit.reset();
  };
  const close = () => {
    if (submit.isPending) {
      return;
    }
    reset();
    onClose();
  };
  const start = () => {
    if (file) {
      submit.mutate(file);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
      <div className="w-full max-w-lg rounded-lg bg-white p-6 shadow-xl">
        <div className="mb-4 flex items-center justify-between">
          <h2 className="text-lg font-bold text-brand-navy">Import giá Tier 6</h2>
          <button
            type="button"
            aria-label="Đóng"
            onClick={close}
            disabled={submit.isPending}
            className="rounded p-1 text-zinc-500 hover:bg-zinc-100 disabled:opacity-40"
          >
            ✕
          </button>
        </div>

        {result ? (
          <div className="flex flex-col gap-3">
            <div className="rounded-md bg-green-50 p-3 text-sm text-green-700">
              Đã nạp giá Tier 6 xong.
            </div>
            <dl className="grid grid-cols-2 gap-x-4 gap-y-1 text-sm">
              <Stat label="Dòng đọc được" value={result.rowsTotal} />
              <Stat label="Variant gán giá" value={result.variantsPriced} />
              <Stat label="Dòng bỏ qua (thiếu SKU/giá)" value={result.rowsSkipped} />
              <Stat label="SKU không khớp variant" value={result.skuNotFound} />
            </dl>
            <div className="flex justify-end gap-2">
              <SecondaryButton onClick={reset}>Import file khác</SecondaryButton>
              <Button onClick={close}>Xong</Button>
            </div>
          </div>
        ) : (
          <div className="flex flex-col gap-4">
            <p className="text-sm text-zinc-500">
              Chọn file CSV có cột <b>S_SKU</b> và <b>TIER_6_PRICE</b>. Chỉ nạp bậc Tier 6 (nguồn giá
              xưởng), không đụng các tier khác.
            </p>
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
              <SecondaryButton onClick={close}>Huỷ</SecondaryButton>
              <Button onClick={start} loading={submit.isPending} disabled={!file}>
                Tải lên &amp; nạp giá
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

function SecondaryButton({ children, onClick }: { children: ReactNode; onClick: () => void }) {
  return (
    <button
      type="button"
      onClick={onClick}
      className="rounded-md border border-zinc-300 px-3 py-1.5 text-sm font-medium text-zinc-700 hover:bg-zinc-100"
    >
      {children}
    </button>
  );
}

"use client";

import { useEffect, useState } from "react";
import { SecondaryButton } from "@/components/product/Tier6UpdateJobResult";
import { Button } from "@/components/ui/Button";
import { authErrorMessage } from "@/features/auth/api/auth-api";
import { useSubmitTier6Import } from "@/features/product/hooks/use-price-import";

interface Props {
  onClose: () => void;
  /** Báo lên dialog cha khi đang nạp → cha khoá nút đóng và không cho đổi tab. */
  onRunningChange: (running: boolean) => void;
}

/**
 * Nạp giá Tier 6 từ file CSV (cột S_SKU + TIER_6_PRICE) — cách thủ công, giữ lại cho trường hợp
 * bảng giá đến từ file chứ không phải Oracle. ĐỒNG BỘ: trả thống kê ngay, không tạo job nền.
 */
export function Tier6FileImportPanel({ onClose, onRunningChange }: Props) {
  const [file, setFile] = useState<File | null>(null);
  const submit = useSubmitTier6Import();
  const result = submit.data;

  useEffect(() => {
    onRunningChange(submit.isPending);
  }, [submit.isPending, onRunningChange]);

  const reset = () => {
    setFile(null);
    submit.reset();
  };
  const start = () => {
    if (file) {
      submit.mutate(file);
    }
  };

  if (result) {
    return (
      <div className="flex flex-col gap-3">
        <div className="rounded-md bg-green-50 p-3 text-sm text-green-700">
          Đã nạp giá Tier 6 từ file xong.
        </div>
        <dl className="grid grid-cols-2 gap-x-4 gap-y-1 text-sm">
          <Stat label="Dòng đọc được" value={result.rowsTotal} />
          <Stat label="Variant gán giá" value={result.variantsPriced} />
          <Stat label="Dòng bỏ qua (thiếu SKU/giá)" value={result.rowsSkipped} />
          <Stat label="SKU không khớp variant" value={result.skuNotFound} />
        </dl>
        <div className="flex justify-end gap-2">
          <SecondaryButton onClick={reset}>Import file khác</SecondaryButton>
          <Button onClick={onClose}>Xong</Button>
        </div>
      </div>
    );
  }

  return (
    <div className="flex flex-col gap-4">
      <p className="text-sm text-zinc-500">
        Chọn file CSV có cột <b>S_SKU</b> và <b>TIER_6_PRICE</b>. Chỉ nạp bậc Tier 6 (nguồn giá
        xưởng), không đụng các tier khác.
      </p>
      <input
        type="file"
        accept=".csv,text/csv"
        aria-label="File CSV giá Tier 6"
        onChange={(e) => setFile(e.target.files?.[0] ?? null)}
        className="block w-full text-sm file:mr-3 file:rounded-md file:border-0 file:bg-brand/10 file:px-3 file:py-2 file:text-brand"
      />
      {submit.isError ? (
        <p className="text-sm text-red-600">{authErrorMessage(submit.error)}</p>
      ) : null}
      <div className="flex justify-end gap-2">
        <SecondaryButton onClick={onClose}>Huỷ</SecondaryButton>
        <Button onClick={start} loading={submit.isPending} disabled={!file}>
          Tải lên &amp; nạp giá
        </Button>
      </div>
    </div>
  );
}

function Stat({ label, value }: { label: string; value: number }) {
  return (
    <>
      <dt className="text-zinc-500">{label}</dt>
      <dd className="text-right font-medium text-brand-navy">{value.toLocaleString("vi-VN")}</dd>
    </>
  );
}

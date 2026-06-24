"use client";

import { type ReactNode, useState } from "react";
import { Button } from "@/components/ui/Button";
import { authErrorMessage } from "@/features/auth/api/auth-api";
import { useSubmitSellerTierImport } from "@/features/seller/hooks/use-sellers";

interface Props {
  open: boolean;
  onClose: () => void;
}

/**
 * Dialog nạp file CSV tier seller (user_tier.csv).
 * Đồng bộ: upload → BE cập nhật/thêm mới → trả thống kê ngay.
 */
export function ImportSellerTierDialog({ open, onClose }: Props) {
  const [file, setFile] = useState<File | null>(null);
  const submit = useSubmitSellerTierImport();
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
          <h2 className="text-lg font-bold text-brand-navy">Import tier seller</h2>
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
              Đã nạp file tier seller xong.
            </div>
            <dl className="grid grid-cols-2 gap-x-4 gap-y-1 text-sm">
              <Stat label="Tổng số dòng đọc được" value={result.rowsTotal} />
              <Stat label="Số dòng thêm mới" value={result.rowsInserted} />
              <Stat label="Số dòng cập nhật" value={result.rowsUpdated} />
              <Stat label="Số dòng bỏ qua (thiếu ID/Tier/Lỗi)" value={result.rowsSkipped} />
            </dl>
            <div className="flex justify-end gap-2">
              <SecondaryButton onClick={reset}>Import file khác</SecondaryButton>
              <Button onClick={close}>Xong</Button>
            </div>
          </div>
        ) : (
          <div className="flex flex-col gap-4">
            <p className="text-sm text-zinc-500">
              Chọn file CSV tier seller (hỗ trợ các cột <b>S_USER_ID / S_ID</b>, <b>S_NAME</b>, <b>S_EMAIL</b>, <b>N_TIER</b>, <b>D_CREATE</b>, <b>D_EXPIRE / D_UPDATE</b>) để cập nhật hoặc thêm mới tier cho seller.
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
                Tải lên &amp; cập nhật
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

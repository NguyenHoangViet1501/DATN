"use client";

import { type ReactNode, useState } from "react";
import { Button } from "@/components/ui/Button";
import { authErrorMessage } from "@/features/auth/api/auth-api";
import {
  usePreviewVatExemptOracle,
  useSyncVatExemptSellersFromOracle,
} from "@/features/tax/hooks/use-tax-rates";
import type {
  VatExemptPreview,
  VatExemptSyncResult,
} from "@/features/tax/schemas/tax-schema";

interface Props {
  open: boolean;
  onClose: () => void;
}

/**
 * Dialog "Tự động cập nhật (Oracle)": bấm Xem trước → BE query Oracle read-only, đối chiếu với DB và
 * hiện số sẽ thêm/cập nhật/xoá + danh sách dòng → Xác nhận thì đồng bộ thật (seller cũ không còn
 * trong Oracle chuyển 'deleted'). Giống luồng tự động cập nhật tier / sản phẩm.
 */
export function VatExemptOracleSyncDialog({ open, onClose }: Props) {
  const [preview, setPreview] = useState<VatExemptPreview | null>(null);
  const [result, setResult] = useState<VatExemptSyncResult | null>(null);
  const previewMutation = usePreviewVatExemptOracle();
  const syncMutation = useSyncVatExemptSellersFromOracle();

  const running = previewMutation.isPending || syncMutation.isPending;

  if (!open) {
    return null;
  }

  const reset = () => {
    setPreview(null);
    setResult(null);
    previewMutation.reset();
    syncMutation.reset();
  };
  const close = () => {
    if (running) {
      return;
    }
    reset();
    onClose();
  };
  const runPreview = () => previewMutation.mutate(undefined, { onSuccess: setPreview });
  const confirm = () => syncMutation.mutate(undefined, { onSuccess: setResult });

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
      <div className="flex max-h-[90vh] w-full max-w-3xl flex-col rounded-lg bg-white p-6 shadow-xl">
        <div className="mb-4 flex items-center justify-between">
          <h2 className="text-lg font-bold text-brand-navy">Tự động cập nhật từ Oracle</h2>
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

        {result ? (
          <div className="flex flex-col gap-3">
            <div className="rounded-md bg-emerald-50 p-3 text-sm text-emerald-700">
              Đồng bộ xong: {result.total} dòng Oracle · {result.inserted} thêm mới ·{" "}
              {result.updated} cập nhật · {result.deleted} chuyển sang deleted.
            </div>
            <div className="flex justify-end">
              <Button className="w-auto" onClick={close}>
                Xong
              </Button>
            </div>
          </div>
        ) : (
          <div className="flex min-h-0 flex-col gap-4">
            <p className="text-sm text-zinc-600">
              Query danh sách VAT approved từ Oracle rồi đối chiếu với dữ liệu hiện tại. Bấm{" "}
              <b>Xem trước</b> để kiểm tra trước khi cập nhật.
            </p>

            <div>
              <button
                type="button"
                onClick={runPreview}
                disabled={running}
                className="rounded-md border border-brand px-3 py-2 text-sm font-medium text-brand hover:bg-brand/10 disabled:cursor-not-allowed disabled:opacity-50"
              >
                {previewMutation.isPending ? "Đang query Oracle..." : "Xem trước"}
              </button>
            </div>

            {previewMutation.isError ? (
              <p className="rounded-md bg-red-50 p-3 text-sm text-red-700">
                {authErrorMessage(previewMutation.error)}
              </p>
            ) : null}
            {syncMutation.isError ? (
              <p className="rounded-md bg-red-50 p-3 text-sm text-red-700">
                {authErrorMessage(syncMutation.error)}
              </p>
            ) : null}

            {preview ? <PreviewBlock preview={preview} /> : null}

            {preview ? (
              <div className="flex justify-end gap-2">
                <SecondaryButton onClick={close}>Huỷ</SecondaryButton>
                <Button className="w-auto" onClick={confirm} loading={syncMutation.isPending}>
                  Xác nhận cập nhật
                </Button>
              </div>
            ) : null}
          </div>
        )}
      </div>
    </div>
  );
}

/** Tóm tắt số sẽ thêm/cập nhật/xoá + bảng dòng Oracle (cuộn dọc nếu nhiều). */
function PreviewBlock({ preview }: { preview: VatExemptPreview }) {
  return (
    <div className="flex min-h-0 flex-col gap-2">
      <p className="text-sm text-zinc-600">
        Oracle trả <b>{preview.total}</b> dòng approved · sẽ thêm{" "}
        <b className="text-emerald-700">{preview.willInsert}</b> · cập nhật{" "}
        <b className="text-brand-navy">{preview.willUpdate}</b> · chuyển deleted{" "}
        <b className="text-red-600">{preview.willDelete}</b>.
        {preview.truncated ? ` Chỉ hiển thị ${preview.rows.length} dòng đầu.` : ""}
      </p>
      {preview.total === 0 ? (
        <p className="rounded-md bg-amber-50 p-3 text-sm text-amber-700">
          Oracle không trả dòng approved nào.
        </p>
      ) : (
        <div className="max-h-64 overflow-auto rounded-md border border-zinc-200">
          <table className="w-full text-left text-xs">
            <thead className="sticky top-0 bg-zinc-50 text-zinc-500">
              <tr className="whitespace-nowrap">
                <th className="px-2 py-1.5">Công ty</th>
                <th className="px-2 py-1.5">User ID</th>
                <th className="px-2 py-1.5">Mã số VAT</th>
                <th className="px-2 py-1.5">Quốc gia</th>
              </tr>
            </thead>
            <tbody>
              {preview.rows.map((r) => (
                <tr key={r.id} className="border-t border-zinc-100">
                  <td className="px-2 py-1.5 font-medium text-brand-navy">{r.company ?? "—"}</td>
                  <td className="px-2 py-1.5 font-mono">{r.userId}</td>
                  <td className="px-2 py-1.5 font-mono">{r.vatNumber ?? "—"}</td>
                  <td className="px-2 py-1.5">{r.countryCode ?? "—"}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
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

"use client";

import { type ReactNode, useState } from "react";
import { Button } from "@/components/ui/Button";
import { authErrorMessage } from "@/features/auth/api/auth-api";
import {
  useImportOracleSellerTiers,
  usePreviewOracleSellerTiers,
} from "@/features/seller/hooks/use-sellers";
import type { OracleSellerTierPreview } from "@/features/seller/schemas/seller-schema";

interface Props {
  open: boolean;
  onClose: () => void;
}

/**
 * Dialog "Tự động cập nhật tier": BE query thẳng Oracle (read-only) hiện kết quả xem trước → bấm xác
 * nhận thì cập nhật đồng bộ (dùng CHUNG logic update với import CSV). Thay cho export CSV rồi upload.
 */
export function AutoSellerTierUpdateDialog({ open, onClose }: Props) {
  const [preview, setPreview] = useState<OracleSellerTierPreview | null>(null);

  const previewMutation = usePreviewOracleSellerTiers();
  const importMutation = useImportOracleSellerTiers();
  const result = importMutation.data;
  const running = previewMutation.isPending || importMutation.isPending;

  if (!open) {
    return null;
  }

  const reset = () => {
    setPreview(null);
    previewMutation.reset();
    importMutation.reset();
  };
  const close = () => {
    if (running) {
      return;
    }
    reset();
    onClose();
  };
  const runPreview = () => previewMutation.mutate(undefined, { onSuccess: setPreview });
  const confirm = () => importMutation.mutate();

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
      <div className="flex max-h-[90vh] w-full max-w-3xl flex-col rounded-lg bg-white p-6 shadow-xl">
        <div className="mb-4 flex items-center justify-between">
          <h2 className="text-lg font-bold text-brand-navy">Tự động cập nhật tier seller</h2>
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
            <div className="rounded-md bg-green-50 p-3 text-sm text-green-700">
              Đã cập nhật tier seller từ Oracle xong.
            </div>
            <dl className="grid grid-cols-2 gap-x-4 gap-y-1 text-sm">
              <Stat label="Tổng số dòng đọc được" value={result.rowsTotal} />
              <Stat label="Số dòng thêm mới" value={result.rowsInserted} />
              <Stat label="Số dòng cập nhật" value={result.rowsUpdated} />
              <Stat label="Số dòng bỏ qua (thiếu ID/Tier)" value={result.rowsSkipped} />
            </dl>
            <div className="flex justify-end gap-2">
              <SecondaryButton onClick={reset}>Cập nhật tiếp</SecondaryButton>
              <Button onClick={close}>Xong</Button>
            </div>
          </div>
        ) : (
          <div className="flex min-h-0 flex-col gap-4">
            <p className="text-sm text-zinc-500">
              Lấy tier seller trực tiếp từ Oracle (approved, tier &gt; 0). Bấm <b>Xem trước</b> để
              kiểm tra, rồi <b>Xác nhận</b> để đồng bộ. Seller không còn trong danh sách sẽ được reset
              tier về 0.
            </p>
            <div>
              <button
                type="button"
                onClick={runPreview}
                disabled={previewMutation.isPending}
                className="rounded-md border border-brand px-3 py-2 text-sm font-medium text-brand hover:bg-brand/10 disabled:cursor-not-allowed disabled:opacity-50"
              >
                {previewMutation.isPending ? "Đang query Oracle..." : "Xem trước"}
              </button>
            </div>

            {previewMutation.isError ? (
              <p className="text-sm text-red-600">{authErrorMessage(previewMutation.error)}</p>
            ) : null}
            {importMutation.isError ? (
              <p className="text-sm text-red-600">{authErrorMessage(importMutation.error)}</p>
            ) : null}

            {preview ? <PreviewBlock preview={preview} /> : null}

            <div className="flex justify-end gap-2">
              <SecondaryButton onClick={close}>Huỷ</SecondaryButton>
              <Button
                onClick={confirm}
                loading={importMutation.isPending}
                disabled={!preview || preview.total === 0}
              >
                Xác nhận cập nhật
              </Button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}

/** Bảng xem trước tier query từ Oracle (cuộn dọc nếu nhiều dòng). */
function PreviewBlock({ preview }: { preview: OracleSellerTierPreview }) {
  return (
    <div className="flex min-h-0 flex-col gap-2">
      <p className="text-sm text-zinc-600">
        Query được <b>{preview.total}</b> dòng hợp lệ
        {preview.skipped > 0 ? ` (bỏ qua ${preview.skipped} dòng thiếu ID/tier)` : ""}.
        {preview.truncated ? ` Chỉ hiển thị ${preview.rows.length} dòng đầu.` : ""}
      </p>
      {preview.total === 0 ? (
        <p className="rounded-md bg-amber-50 p-3 text-sm text-amber-700">
          Không có dòng tier nào từ Oracle.
        </p>
      ) : (
        <div className="max-h-72 overflow-auto rounded-md border border-zinc-200">
          <table className="w-full text-left text-xs">
            <thead className="sticky top-0 bg-zinc-50 text-zinc-500">
              <tr className="whitespace-nowrap">
                <th className="px-2 py-1.5">Seller ID</th>
                <th className="px-2 py-1.5">Tên</th>
                <th className="px-2 py-1.5">Email</th>
                <th className="px-2 py-1.5">Tier</th>
                <th className="px-2 py-1.5">Hiệu lực từ</th>
                <th className="px-2 py-1.5">Đến</th>
              </tr>
            </thead>
            <tbody>
              {preview.rows.map((r, idx) => (
                <tr key={`${r.sellerId}|${idx}`} className="border-t border-zinc-100">
                  <td className="px-2 py-1.5 font-mono font-medium text-brand-navy">{r.sellerId}</td>
                  <td className="px-2 py-1.5">{r.sellerName ?? "—"}</td>
                  <td className="px-2 py-1.5">{r.sellerEmail ?? "—"}</td>
                  <td className="px-2 py-1.5">{r.tier ?? "—"}</td>
                  <td className="px-2 py-1.5">{fmtDate(r.effectiveFrom)}</td>
                  <td className="px-2 py-1.5">{fmtDate(r.effectiveTo)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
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

/** LocalDateTime (không TZ) → ngày giờ nguyên văn, không convert. */
function fmtDate(s: string | null): string {
  if (!s) {
    return "—";
  }
  return s.replace("T", " ").replace(/\.\d+$/, "").slice(0, 19);
}

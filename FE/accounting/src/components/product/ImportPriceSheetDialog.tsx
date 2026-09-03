"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { type ReactNode, useEffect, useState } from "react";
import { Button } from "@/components/ui/Button";
import { DateTime24Field } from "@/components/ui/DateTime24Field";
import type { PriceSource } from "@/features/product/api/price-import-api";
import { usePriceImportJob, useSubmitPriceImport } from "@/features/product/hooks/use-price-import";
import {
  useSubmitSupplierPriceImport,
  useSupplierImportJob,
} from "@/features/supplier-price/hooks/use-supplier-price-import";
import { authErrorMessage } from "@/features/auth/api/auth-api";

/**
 * Loại giá chọn trong dialog. SUPPLIER = bảng giá TRẢ SUP (giá vốn xưởng) — đi endpoint riêng
 * /api/v1/supplier-prices, lưu ở bộ bảng supplier_* chứ không phải bảng giá bán.
 */
type ImportKind = PriceSource | "SUPPLIER";

interface Props {
  open: boolean;
  onClose: () => void;
  /** Loại giá chọn sẵn khi mở dialog (tab KM mở sẵn PROMOTION). Mặc định FACTORY. */
  defaultSource?: ImportKind;
}

export function ImportPriceSheetDialog({ open, onClose, defaultSource = "FACTORY" }: Props) {
  const queryClient = useQueryClient();
  const [file, setFile] = useState<File | null>(null);
  const [source, setSource] = useState<ImportKind>(defaultSource);
  // Cửa sổ hiệu lực (ISO yyyy-MM-ddTHH:mm, giờ 24h): start bắt buộc, end tùy chọn — dùng cho giá
  // xưởng và giá trả sup. KM không dùng (đọc cửa sổ từ note trong file).
  const [applyFrom, setApplyFrom] = useState<string>("");
  const [applyTo, setApplyTo] = useState<string>("");
  const [jobId, setJobId] = useState<string | null>(null);

  const isFactory = source === "FACTORY";
  const isSupplier = source === "SUPPLIER";
  const needsWindow = isFactory || isSupplier;
  const missingStart = needsWindow && !applyFrom;
  // End để 00:00 = BE coi như cuối ngày → so sánh hợp lệ cũng phải dùng cuối ngày, tránh báo lỗi oan.
  const endForCompare = applyTo.endsWith("T00:00") ? `${applyTo.slice(0, 10)}T23:59` : applyTo;
  const invalidRange = needsWindow && !!applyTo && !!applyFrom && endForCompare < applyFrom;

  const submit = useSubmitPriceImport();
  const submitSupplier = useSubmitSupplierPriceImport();
  // Hook phải gọi vô điều kiện (§2.7) → bật/tắt bằng jobId: chỉ 1 trong 2 poll chạy.
  const priceJobQuery = usePriceImportJob(isSupplier ? null : jobId);
  const supplierJobQuery = useSupplierImportJob(isSupplier ? jobId : null);
  const job = isSupplier ? supplierJobQuery.data : priceJobQuery.data;
  const submitting = isSupplier ? submitSupplier.isPending : submit.isPending;
  const submitError = isSupplier ? submitSupplier.error : submit.error;
  const isSubmitError = isSupplier ? submitSupplier.isError : submit.isError;
  const running = job?.status === "PENDING" || job?.status === "RUNNING" || submitting;

  // Import xong → refresh dữ liệu liên quan: giá bán làm mới catalog + chi tiết SKU đang mở; giá trả
  // sup làm mới lịch sử import của nó.
  useEffect(() => {
    if (job?.status !== "SUCCEEDED") {
      return;
    }
    if (isSupplier) {
      void queryClient.invalidateQueries({ queryKey: ["supplier-import-history"] });
      void queryClient.invalidateQueries({ queryKey: ["supplier-catalog"] });
      void queryClient.invalidateQueries({ queryKey: ["supplier-catalog-variants"] });
      return;
    }
    void queryClient.invalidateQueries({ queryKey: ["product-catalog"] });
    void queryClient.invalidateQueries({ queryKey: ["product-variants"] });
  }, [job?.status, isSupplier, queryClient]);

  if (!open) {
    return null;
  }

  const reset = () => {
    setFile(null);
    setSource(defaultSource);
    setApplyFrom("");
    setApplyTo("");
    setJobId(null);
    submit.reset();
    submitSupplier.reset();
  };
  const close = () => {
    if (running) {
      return;
    }
    reset();
    onClose();
  };
  const start = () => {
    if (!file || missingStart || invalidRange) {
      return;
    }
    const onSuccess = (j: { jobId: string | null }) => setJobId(j.jobId);
    // Bỏ hẳn key applyTo khi không có (exactOptionalPropertyTypes không nhận undefined tường minh).
    if (isSupplier) {
      const supplierVars: { file: File; applyFrom: string; applyTo?: string } = { file, applyFrom };
      if (applyTo) {
        supplierVars.applyTo = applyTo;
      }
      submitSupplier.mutate(supplierVars, { onSuccess });
      return;
    }
    // Giá xưởng mới gửi window; KM bỏ qua (đọc cửa sổ từ note trong file như cũ).
    const vars: { file: File; source: PriceSource; applyFrom?: string; applyTo?: string } = {
      file,
      source,
    };
    if (isFactory) {
      vars.applyFrom = applyFrom;
      if (applyTo) {
        vars.applyTo = applyTo;
      }
    }
    submit.mutate(vars, { onSuccess });
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
      <div className="w-full max-w-lg rounded-lg bg-white p-6 shadow-xl">
        <div className="mb-4 flex items-center justify-between">
          <h2 className="text-lg font-bold text-brand-navy">Import bảng giá</h2>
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

        {!jobId ? (
          <div className="flex flex-col gap-4">
            <p className="text-sm text-zinc-500">
              {isSupplier
                ? "Chọn file CSV “Bảng giá Dev Vận hành …” của xưởng (giá trả sup)."
                : "Chọn file CSV “Giá bán …” hoặc file khuyến mãi (CTKM)."}{" "}
              Hệ thống tự nhận tag (location) từ file và import nền.
            </p>
            <label className="flex flex-col gap-1 text-sm">
              <span className="font-medium text-zinc-700">Loại giá</span>
              <select
                value={source}
                onChange={(e) => setSource(e.target.value as ImportKind)}
                className="rounded-md border border-zinc-300 px-3 py-2 focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand"
              >
                <option value="FACTORY">Giá xưởng</option>
                <option value="PROMOTION">Giá khuyến mãi (CTKM)</option>
                <option value="SUPPLIER">Giá trả sup (giá vốn xưởng)</option>
              </select>
            </label>
            {needsWindow ? (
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
                  Giờ nhập theo định dạng 24h (00–23). Để trống ngày kết thúc = áp dụng vô thời hạn.
                  Ngày kết thúc để giờ 00:00 = hết hiệu lực cuối ngày đó.{" "}
                  {isSupplier
                    ? "Import lại cùng ngày bắt đầu sẽ ghi đè đúng đợt giá đó (bản cũ giữ làm lịch sử)."
                    : "Đối soát lấy giá theo payment date của đơn."}
                </p>
                {invalidRange ? (
                  <p className="text-xs text-red-600">Ngày kết thúc phải sau ngày bắt đầu.</p>
                ) : null}
              </div>
            ) : null}
            <input
              type="file"
              accept=".csv,text/csv"
              onChange={(e) => setFile(e.target.files?.[0] ?? null)}
              className="block w-full text-sm file:mr-3 file:rounded-md file:border-0 file:bg-brand/10 file:px-3 file:py-2 file:text-brand"
            />
            {isSubmitError ? (
              <p className="text-sm text-red-600">{authErrorMessage(submitError)}</p>
            ) : null}
            <div className="flex justify-end gap-2">
              <SecondaryButton onClick={close}>Huỷ</SecondaryButton>
              <Button
                onClick={start}
                loading={submitting}
                disabled={!file || missingStart || invalidRange}
              >
                Tải lên &amp; import
              </Button>
            </div>
          </div>
        ) : running || !job ? (
          <p className="text-sm text-zinc-600">Đang xử lý import... (tự cập nhật)</p>
        ) : job.status === "FAILED" ? (
          <div className="flex flex-col gap-3">
            <div className="rounded-md bg-red-50 p-3 text-sm text-red-700">
              Import thất bại: {job.errorMessage ?? "Lỗi không rõ"}
            </div>
            <div className="flex justify-end gap-2">
              <SecondaryButton onClick={reset}>Thử file khác</SecondaryButton>
              <Button onClick={close}>Đóng</Button>
            </div>
          </div>
        ) : (
          <ResultSummary
            job={job}
            historyHref={
              isSupplier
                ? "/dashboard/products/supplier-price"
                : "/dashboard/products/import-history"
            }
            onAgain={reset}
            onClose={close}
          />
        )}
      </div>
    </div>
  );
}

/**
 * Phần chung của kết quả import (giá bán và giá trả sup có cùng bộ số liệu + cùng dạng chi tiết) →
 * khai báo cấu trúc tối thiểu thay vì buộc đúng 1 kiểu job.
 */
interface ImportJobSummary {
  sourceFile: string | null;
  rowsTotal: number;
  variantsPriced: number;
  variantsCreated: number;
  rowsSkipped: number;
  details: readonly {
    type: string;
    shortcode: string | null | undefined;
    productName: string | null | undefined;
    sku: string | null | undefined;
    rowNumber: number | null | undefined;
    reason: string | null | undefined;
  }[];
}

function ResultSummary({
  job,
  historyHref,
  onAgain,
  onClose,
}: {
  job: ImportJobSummary;
  historyHref: string;
  onAgain: () => void;
  onClose: () => void;
}) {
  const router = useRouter();
  const skipped = job.details.filter((d) => d.type === "SKIPPED");
  // Nhánh 3: shortcode chưa có product/variant → KHÔNG tạo, chỉ ghi nhận để tạo thủ công sau.
  const pending = job.details.filter((d) => d.type === "PRODUCT_NOT_CREATED");
  const viewHistory = () => {
    onClose();
    router.push(historyHref);
  };
  return (
    <div className="flex flex-col gap-3">
      <div className="rounded-md bg-green-50 p-3 text-sm text-green-700">
        Import thành công file <b>{job.sourceFile}</b>.
      </div>
      <dl className="grid grid-cols-2 gap-x-4 gap-y-1 text-sm">
        <Stat label="Dòng xử lý" value={job.rowsTotal} />
        <Stat label="Variant gán giá" value={job.variantsPriced} />
        <Stat label="Variant tạo mới" value={job.variantsCreated} />
        <Stat label="Product chưa tồn tại (chưa có variant)" value={pending.length} />
        <Stat label="Dòng bỏ qua" value={job.rowsSkipped} />
      </dl>
      {pending.length > 0 ? (
        <details className="rounded-md border border-amber-200 bg-amber-50/40 text-xs">
          <summary className="cursor-pointer px-3 py-2 text-amber-700">
            {pending.length} product chưa tồn tại — cần tạo thủ công (xem chi tiết)
          </summary>
          <ul className="max-h-40 overflow-y-auto px-3 pb-2">
            {pending.slice(0, 100).map((d, i) => (
              <li key={i} className="border-t border-amber-100 py-1 text-zinc-600">
                <code className="text-amber-700">{d.shortcode}</code> — {d.productName ?? ""}
              </li>
            ))}
          </ul>
        </details>
      ) : null}
      {skipped.length > 0 ? (
        <details className="rounded-md border border-zinc-200 text-xs">
          <summary className="cursor-pointer px-3 py-2 text-zinc-600">
            {skipped.length} dòng bỏ qua (xem chi tiết)
          </summary>
          <ul className="max-h-40 overflow-y-auto px-3 pb-2">
            {skipped.slice(0, 100).map((d, i) => (
              <li key={i} className="border-t border-zinc-100 py-1 text-zinc-500">
                dòng {d.rowNumber ?? "?"} · {d.shortcode ?? d.sku ?? ""} — {d.reason ?? ""}
              </li>
            ))}
          </ul>
        </details>
      ) : null}
      <div className="flex justify-end gap-2">
        <SecondaryButton onClick={viewHistory}>Xem lịch sử</SecondaryButton>
        <SecondaryButton onClick={onAgain}>Import file khác</SecondaryButton>
        <Button onClick={onClose}>Xong</Button>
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

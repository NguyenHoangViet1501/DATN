"use client";

import { type ReactNode, useState } from "react";
import { Button } from "@/components/ui/Button";
import { authErrorMessage } from "@/features/auth/api/auth-api";
import {
  useProductUpdateJob,
  useSubmitProductUpdate,
} from "@/features/product/hooks/use-product-update";

interface Props {
  open: boolean;
  onClose: () => void;
}

/**
 * Dialog "Update sản phẩm": upload file CSV master (cột LOCATION_ID, PRODUCT_VARIANT_ID, S_SKU,
 * S_SHORT_CODE, PRODUCT_ID, CATEGORY_ID...). Async: upload → BE đối chiếu nền (tạo bản ghi còn thiếu,
 * đổi SKU variant đã có, KHÔNG đụng bảng giá) → poll trạng thái như import bảng giá.
 */
export function ImportProductUpdateDialog({ open, onClose }: Props) {
  const [file, setFile] = useState<File | null>(null);
  const [jobId, setJobId] = useState<string | null>(null);

  const submit = useSubmitProductUpdate();
  const jobQuery = useProductUpdateJob(jobId);
  const job = jobQuery.data;
  const running = job?.status === "PENDING" || job?.status === "RUNNING" || submit.isPending;

  if (!open) {
    return null;
  }

  const reset = () => {
    setFile(null);
    setJobId(null);
    submit.reset();
  };
  const close = () => {
    if (running) {
      return;
    }
    reset();
    onClose();
  };
  const start = () => {
    if (file) {
      submit.mutate(file, { onSuccess: (j) => setJobId(j.jobId) });
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
      <div className="w-full max-w-lg rounded-lg bg-white p-6 shadow-xl">
        <div className="mb-4 flex items-center justify-between">
          <h2 className="text-lg font-bold text-brand-navy">Update sản phẩm</h2>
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
              Chọn file CSV master từ data server (cột <b>PRODUCT_VARIANT_ID</b>, <b>S_SKU</b>,{" "}
              <b>S_SHORT_CODE</b>, <b>LOCATION_ID</b>, <b>PRODUCT_ID</b>, <b>CATEGORY_ID</b>...).
              Variant chưa có sẽ được tạo mới; variant đã có sẽ đổi SKU mới (không đụng bảng giá).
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
        ) : running || !job ? (
          <p className="text-sm text-zinc-600">Đang đối chiếu &amp; cập nhật... (tự cập nhật)</p>
        ) : job.status === "FAILED" ? (
          <div className="flex flex-col gap-3">
            <div className="rounded-md bg-red-50 p-3 text-sm text-red-700">
              Cập nhật thất bại: {job.errorMessage ?? "Lỗi không rõ"}
            </div>
            <div className="flex justify-end gap-2">
              <SecondaryButton onClick={reset}>Thử file khác</SecondaryButton>
              <Button onClick={close}>Đóng</Button>
            </div>
          </div>
        ) : (
          <div className="flex flex-col gap-3">
            <div className="rounded-md bg-green-50 p-3 text-sm text-green-700">
              Đã cập nhật xong file <b>{job.sourceFile}</b>.
            </div>
            <dl className="grid grid-cols-2 gap-x-4 gap-y-1 text-sm">
              <Stat label="Dòng đọc được" value={job.rowsTotal} />
              <Stat label="Variant đổi SKU" value={job.variantsUpdated} />
              <Stat label="Variant tạo mới" value={job.variantsCreated} />
              <Stat label="Variant giữ nguyên" value={job.variantsUnchanged} />
              <Stat label="Product tạo mới" value={job.productsCreated} />
              <Stat label="Category tạo mới" value={job.categoriesCreated} />
              <Stat label="Location tạo mới" value={job.locationsCreated} />
              <Stat label="Location cập nhật" value={job.locationsUpdated} />
              <Stat label="Dòng bỏ qua" value={job.rowsSkipped} />
            </dl>
            <div className="flex justify-end gap-2">
              <SecondaryButton onClick={reset}>Cập nhật file khác</SecondaryButton>
              <Button onClick={close}>Xong</Button>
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

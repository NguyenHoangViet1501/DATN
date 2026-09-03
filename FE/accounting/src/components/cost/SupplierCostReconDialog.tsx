"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { type ReactNode, useEffect, useState } from "react";
import { Button } from "@/components/ui/Button";
import { authErrorMessage } from "@/features/auth/api/auth-api";
import {
  useSubmitSupplierCostRecon,
  useSupplierCostJob,
} from "@/features/supplier-cost/hooks/use-supplier-cost";
import type { SupplierCostJob } from "@/features/supplier-cost/schemas/supplier-cost-schema";

/**
 * Tạo 1 lần đối soát giá vốn TỰ TÍNH: Sale report (bắt buộc) + file invoice xưởng (tuỳ chọn, áp
 * luôn sau khi tính). Bố cục giống hệt dialog "Import giá vốn" của luồng cũ.
 */
export function SupplierCostReconDialog({
  open,
  onClose,
}: {
  open: boolean;
  onClose: () => void;
}) {
  const router = useRouter();
  const queryClient = useQueryClient();
  const [file, setFile] = useState<File | null>(null);
  const [workshopFile, setWorkshopFile] = useState<File | null>(null);
  const [jobId, setJobId] = useState<string | null>(null);

  const submit = useSubmitSupplierCostRecon();
  const jobQuery = useSupplierCostJob(jobId);
  const job = jobQuery.data;
  const running = job?.status === "PENDING" || job?.status === "RUNNING" || submit.isPending;

  // Import xong → refresh danh sách lịch sử đối soát.
  useEffect(() => {
    if (job?.status === "SUCCEEDED") {
      void queryClient.invalidateQueries({ queryKey: ["supplier-cost-jobs"] });
    }
  }, [job?.status, queryClient]);

  if (!open) {
    return null;
  }

  /** Dọn state (component không unmount) — mở lại là form trắng. */
  const reset = () => {
    setFile(null);
    setWorkshopFile(null);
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
    if (!file) {
      return;
    }
    const vars: { file: File; workshopFile?: File } = { file };
    if (workshopFile) {
      vars.workshopFile = workshopFile;
    }
    submit.mutate(vars, { onSuccess: (j) => setJobId(j.jobId) });
  };

  const openDetail = () => {
    if (job?.jobId) {
      const target = `/dashboard/cost/self-recon/${job.jobId}`;
      close();
      router.push(target);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
      <div className="w-full max-w-lg rounded-lg bg-white p-6 shadow-xl">
        <div className="mb-4 flex items-center justify-between">
          <h2 className="text-lg font-bold text-brand-navy">Đối soát giá vốn</h2>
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
              Chọn file Sale report (CSV). Hệ thống tự tính tiền phải trả xưởng từ bảng giá trả sup
              theo giá hiệu lực ở payment date của từng đơn, rồi so tổng theo package với file
              invoice xưởng.
            </p>
            <FileField
              id="supplier-cost-report-file"
              label="Tệp Sale report"
              required
              onChange={setFile}
            />
            <FileField
              id="supplier-cost-workshop-file"
              label="Tệp xưởng (template)"
              hint="Tùy chọn — khớp theo PackageID"
              onChange={setWorkshopFile}
            />
            {submit.isError ? (
              <p className="text-sm text-red-600">{authErrorMessage(submit.error)}</p>
            ) : null}
            <div className="flex justify-end gap-2">
              <SecondaryButton onClick={close}>Huỷ</SecondaryButton>
              <Button onClick={start} loading={submit.isPending} disabled={!file}>
                Tải lên &amp; đối soát
              </Button>
            </div>
          </div>
        ) : running || !job ? (
          <p className="text-sm text-zinc-600">Đang tính giá vốn... (tự cập nhật)</p>
        ) : job.status === "FAILED" ? (
          <div className="flex flex-col gap-3">
            <div className="rounded-md bg-red-50 p-3 text-sm text-red-700">
              Đối soát thất bại: {job.errorMessage ?? "Lỗi không rõ"}
            </div>
            <div className="flex justify-end gap-2">
              <SecondaryButton onClick={reset}>Thử file khác</SecondaryButton>
              <Button onClick={close}>Đóng</Button>
            </div>
          </div>
        ) : (
          <ResultSummary job={job} onAgain={reset} onOpenDetail={openDetail} />
        )}
      </div>
    </div>
  );
}

function ResultSummary({
  job,
  onAgain,
  onOpenDetail,
}: {
  job: SupplierCostJob;
  onAgain: () => void;
  onOpenDetail: () => void;
}) {
  const conflicts = job.workshopConflicts
    ? job.workshopConflicts.split("\n").filter((line) => line.trim() !== "")
    : [];
  return (
    <div className="flex flex-col gap-3">
      <div className="rounded-md bg-green-50 p-3 text-sm text-green-700">
        Đã tính xong file <b>{job.sourceFile}</b>.
      </div>
      <dl className="grid grid-cols-2 gap-x-4 gap-y-1 text-sm">
        <Stat label="Dòng xử lý" value={job.rowsTotal} />
        <Stat label="Package" value={job.packagesTotal} />
        <Stat label="Package khớp" value={job.packagesMatched} />
        <Stat label="Package lệch" value={job.packagesMismatch} />
        <Stat label="Package thiếu giá" value={job.packagesMissingPrice} />
        <Stat label="Dòng thiếu giá" value={job.linesMissingPrice} />
      </dl>
      {job.workshopMatched != null ? (
        job.workshopMatched === 0 ? (
          <div className="rounded-md bg-amber-50 p-3 text-sm text-amber-700">
            File xưởng không khớp PackageID nào ({job.workshopUnmatched ?? 0} dòng không khớp).
            Kiểm tra lại đúng file chưa.
          </div>
        ) : (
          <div className="rounded-md bg-emerald-50 p-3 text-sm text-emerald-700">
            File xưởng: khớp {job.workshopMatched} dòng (không khớp {job.workshopUnmatched ?? 0}).
          </div>
        )
      ) : (
        <div className="rounded-md bg-zinc-50 p-3 text-sm text-zinc-600">
          Chưa nạp file xưởng — mở chi tiết rồi áp file để ra chênh lệch.
        </div>
      )}
      {conflicts.length > 0 ? (
        <div className="rounded-md border border-amber-300 bg-amber-50 p-3 text-xs text-amber-800">
          <p className="font-semibold">
            ⚠ PackageID xuất hiện với nhiều invoice khác nhau ({conflicts.length} mục):
          </p>
          <ul className="mt-1 max-h-40 list-disc overflow-y-auto pl-5">
            {conflicts.map((line, i) => (
              <li key={i}>{line}</li>
            ))}
          </ul>
        </div>
      ) : null}
      <div className="flex justify-end gap-2">
        <SecondaryButton onClick={onAgain}>Đối soát file khác</SecondaryButton>
        <Button onClick={onOpenDetail}>Xem chi tiết</Button>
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

function FileField({
  id,
  label,
  hint,
  required,
  onChange,
}: {
  id: string;
  label: string;
  hint?: string;
  required?: boolean;
  onChange: (file: File | null) => void;
}) {
  return (
    <div className="flex flex-col gap-1.5">
      <label htmlFor={id} className="text-sm font-medium text-brand-navy">
        {label}
        {required ? <span className="text-red-600"> *</span> : null}
        {hint ? <span className="ml-2 font-normal text-zinc-500">({hint})</span> : null}
      </label>
      <input
        id={id}
        type="file"
        accept=".csv,text/csv,.xlsx,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        onChange={(e) => onChange(e.target.files?.[0] ?? null)}
        className="block w-full text-sm file:mr-3 file:rounded-md file:border-0 file:bg-brand/10 file:px-3 file:py-2 file:text-brand"
      />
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

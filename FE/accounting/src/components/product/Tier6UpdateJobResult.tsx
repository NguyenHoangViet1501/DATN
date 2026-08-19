"use client";

import type { ReactNode } from "react";
import { Button } from "@/components/ui/Button";
import type { ImportJob } from "@/features/product/schemas/price-import-schema";

interface Props {
  job: ImportJob | undefined;
  running: boolean;
  onReset: () => void;
  onClose: () => void;
}

/** Trạng thái job cập nhật giá tier 6 sau khi xác nhận (poll 1.5s/lần): đang chạy / lỗi / xong. */
export function Tier6UpdateJobResult({ job, running, onReset, onClose }: Props) {
  if (running || !job) {
    return <p className="text-sm text-zinc-600">Đang query Oracle &amp; ghi giá tier 6...</p>;
  }
  if (job.status === "FAILED") {
    return (
      <div className="flex flex-col gap-3">
        <div className="rounded-md bg-red-50 p-3 text-sm text-red-700">
          Cập nhật thất bại: {job.errorMessage ?? "Lỗi không rõ"}
        </div>
        <div className="flex justify-end gap-2">
          <SecondaryButton onClick={onReset}>Thử lại</SecondaryButton>
          <Button onClick={onClose}>Đóng</Button>
        </div>
      </div>
    );
  }
  return (
    <div className="flex flex-col gap-3">
      <div className="rounded-md bg-green-50 p-3 text-sm text-green-700">
        Đã cập nhật giá Tier 6 từ Oracle (<b>{job.sourceFile}</b>).
      </div>
      <dl className="grid grid-cols-2 gap-x-4 gap-y-1 text-sm">
        <Stat label="Dòng Oracle đọc được" value={job.rowsTotal} />
        <Stat label="Variant gán giá" value={job.variantsPriced} />
        <Stat label="Dòng bỏ qua" value={job.rowsSkipped} />
      </dl>
      <div className="flex justify-end gap-2">
        <SecondaryButton onClick={onReset}>Cập nhật tiếp</SecondaryButton>
        <Button onClick={onClose}>Xong</Button>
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

export function SecondaryButton({ children, onClick }: { children: ReactNode; onClick: () => void }) {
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

"use client";

import { ArrowRight, RefreshCw, TriangleAlert } from "lucide-react";
import { ImportActions, ImportBanner, ImportStatGrid } from "@/components/import/ImportFeedback";
import { Button } from "@/components/ui/Button";
import type { SupplierCostJob } from "@/features/supplier-cost/schemas/supplier-cost-schema";

interface Props {
  job: SupplierCostJob;
  onAgain: () => void;
  onOpenDetail: () => void;
}

/** Kết quả 1 lần đối soát giá vốn: số liệu package + tình trạng khớp file xưởng + xung đột invoice. */
export function SupplierCostReconResult({ job, onAgain, onOpenDetail }: Props) {
  const conflicts = job.workshopConflicts
    ? job.workshopConflicts.split("\n").filter((line) => line.trim() !== "")
    : [];

  return (
    <div className="flex flex-col gap-4">
      <ImportBanner tone="success">
        Đã tính xong file <b>{job.sourceFile}</b>.
      </ImportBanner>
      <ImportStatGrid
        stats={[
          { label: "Dòng xử lý", value: job.rowsTotal },
          { label: "Package", value: job.packagesTotal },
          { label: "Package khớp", value: job.packagesMatched, tone: "positive" },
          { label: "Package lệch", value: job.packagesMismatch, tone: "warning" },
          { label: "Package thiếu giá", value: job.packagesMissingPrice, tone: "warning" },
          { label: "Dòng thiếu giá", value: job.linesMissingPrice, tone: "warning" },
        ]}
      />
      <WorkshopStatus job={job} />
      {conflicts.length > 0 ? (
        <div className="rounded-lg border border-amber-200 bg-amber-50 p-3 text-xs text-amber-800">
          <p className="flex items-center gap-1.5 font-semibold">
            <TriangleAlert className="h-3.5 w-3.5 shrink-0" />
            PackageID xuất hiện với nhiều invoice khác nhau ({conflicts.length} mục)
          </p>
          <ul className="mt-1.5 max-h-40 list-disc overflow-y-auto pl-5">
            {conflicts.map((line, i) => (
              <li key={`${i}-${line}`}>{line}</li>
            ))}
          </ul>
        </div>
      ) : null}
      <ImportActions>
        <Button variant="outline" leftIcon={<RefreshCw className="h-4 w-4" />} onClick={onAgain}>
          Đối soát file khác
        </Button>
        <Button rightIcon={<ArrowRight className="h-4 w-4" />} onClick={onOpenDetail}>
          Xem chi tiết
        </Button>
      </ImportActions>
    </div>
  );
}

/** Dòng trạng thái file xưởng: chưa nạp / không khớp gì / khớp bao nhiêu dòng. */
function WorkshopStatus({ job }: { job: SupplierCostJob }) {
  if (job.workshopMatched == null) {
    return (
      <p className="rounded-lg bg-zinc-50 px-3 py-2.5 text-sm text-zinc-600">
        Chưa nạp file xưởng — mở chi tiết rồi áp file để ra chênh lệch.
      </p>
    );
  }
  if (job.workshopMatched === 0) {
    return (
      <p className="rounded-lg bg-amber-50 px-3 py-2.5 text-sm text-amber-700">
        File xưởng không khớp PackageID nào ({job.workshopUnmatched ?? 0} dòng không khớp). Kiểm tra
        lại đúng file chưa.
      </p>
    );
  }
  return (
    <p className="rounded-lg bg-emerald-50 px-3 py-2.5 text-sm text-emerald-700">
      File xưởng: khớp {job.workshopMatched} dòng (không khớp {job.workshopUnmatched ?? 0}).
    </p>
  );
}

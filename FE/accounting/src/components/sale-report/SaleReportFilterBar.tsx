import { Calendar, FileUp, Play, Sparkles } from "lucide-react";
import { Button } from "@/components/ui/Button";

interface SaleReportFilterBarProps {
  mode: "DATE_RANGE" | "PACKAGE_IDS";
  from: string;
  onFromChange: (val: string) => void;
  to: string;
  onToChange: (val: string) => void;
  packageFile: File | null;
  onFileChange: (file: File | null) => void;
  onApplyDate: () => void;
  onApplyPackage: () => void;
  canApplyDate: boolean;
  canApplyPackage: boolean;
  jobRunning: boolean;
  exporting: boolean;
}

export function SaleReportFilterBar({
  mode,
  from,
  onFromChange,
  to,
  onToChange,
  packageFile,
  onFileChange,
  onApplyDate,
  onApplyPackage,
  canApplyDate,
  canApplyPackage,
  jobRunning,
  exporting,
}: SaleReportFilterBarProps) {
  return (
    <div className="flex flex-col gap-3 rounded-xl border border-zinc-200/80 bg-white p-4 shadow-2xs">
      {mode === "DATE_RANGE" ? (
        <div className="flex flex-wrap items-center gap-3">
          <div className="flex items-center gap-2 text-xs font-medium text-zinc-500">
            <Calendar className="h-4 w-4 text-zinc-400 shrink-0" />
            <span>Khoảng thời gian:</span>
          </div>

          <div className="flex items-center gap-2">
            <input
              type="date"
              value={from}
              max={to || undefined}
              onChange={(e) => onFromChange(e.target.value)}
              aria-label="Từ ngày"
              className="rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-sm text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/20 cursor-pointer"
            />
            <span className="text-xs text-zinc-400">đến</span>
            <input
              type="date"
              value={to}
              min={from || undefined}
              onChange={(e) => onToChange(e.target.value)}
              aria-label="Đến ngày"
              className="rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-sm text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/20 cursor-pointer"
            />
          </div>

          <Button
            variant="primary"
            leftIcon={<Play className="h-4 w-4 fill-white" />}
            onClick={onApplyDate}
            disabled={!canApplyDate || jobRunning || exporting}
            loading={jobRunning}
          >
            {jobRunning ? "Đang chạy..." : "Xem báo cáo"}
          </Button>
        </div>
      ) : (
        <div className="flex flex-wrap items-center gap-3">
          <div className="flex items-center gap-2 text-xs font-medium text-zinc-500">
            <FileUp className="h-4 w-4 text-zinc-400 shrink-0" />
            <span>File Package ID (.xlsx, .csv):</span>
          </div>

          <label className="flex items-center gap-2 rounded-lg border border-dashed border-zinc-300 bg-zinc-50 px-3 py-1.5 text-sm text-zinc-700 hover:bg-zinc-100 hover:border-brand cursor-pointer transition-colors">
            <span className="truncate max-w-[200px] text-xs font-semibold text-zinc-700">
              {packageFile ? packageFile.name : "Chọn file Excel / CSV..."}
            </span>
            <input
              type="file"
              accept=".xlsx,.xls,.csv"
              onChange={(e) => onFileChange(e.target.files?.[0] ?? null)}
              className="hidden"
            />
          </label>

          <Button
            variant="primary"
            leftIcon={<Sparkles className="h-4 w-4 text-yellow-300" />}
            onClick={onApplyPackage}
            disabled={!canApplyPackage || jobRunning || exporting}
            loading={jobRunning}
          >
            {jobRunning ? "Đang chạy..." : "Lấy báo cáo"}
          </Button>
        </div>
      )}
    </div>
  );
}

"use client";

import { useState } from "react";
import { ArrowUpFromLine, Calendar, ChevronLeft, ChevronRight, CheckCircle2, Clock, FileText, Search, X } from "lucide-react";
import { ImportSaleReportDialog } from "@/components/revenue/ImportSaleReportDialog";
import { SaleReportImportRow } from "@/components/revenue/SaleReportImportRow";
import { Button } from "@/components/ui/Button";
import { useSaleReportImportHistory } from "@/features/revenue/hooks/use-sale-report-import";

const PAGE_SIZE = 10;

export default function ImportReportPage() {
  const [importOpen, setImportOpen] = useState(false);
  const [page, setPage] = useState(0);
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  // Tìm theo tên report — khớp cả tên file gốc lẫn tên đã đổi (BE tìm trên source_file).
  const [name, setName] = useState("");
  const [tab, setTab] = useState<"pending" | "completed">("pending");

  const history = useSaleReportImportHistory(page, PAGE_SIZE, from, to, tab === "completed", name);
  const data = history.data;
  const totalPages = data?.totalPages ?? 0;
  const filtering = from !== "" || to !== "" || name !== "";

  const onFrom = (value: string) => {
    setFrom(value);
    setPage(0);
  };
  const onTo = (value: string) => {
    setTo(value);
    setPage(0);
  };
  const onName = (value: string) => {
    setName(value);
    setPage(0);
  };
  const clearFilter = () => {
    setFrom("");
    setTo("");
    setName("");
    setPage(0);
  };
  const changeTab = (next: "pending" | "completed") => {
    setTab(next);
    setPage(0);
  };

  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <div className="flex items-center gap-2">
            <h1 className="text-2xl font-bold tracking-tight text-brand-navy">Đối soát doanh thu · Import report</h1>
            {data ? (
              <span className="inline-flex items-center gap-1 rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-semibold text-slate-700 border border-slate-200">
                <FileText className="h-3.5 w-3.5 text-slate-500" />
                {data.totalElements} lượt import
              </span>
            ) : null}
          </div>
          <p className="mt-1 text-sm text-zinc-500">
            Import file Sale report (CSV) và xem lịch sử các lần import. Doanh thu tính theo ngày <strong>payment_date</strong>. Bấm <strong>Xem chi tiết</strong> để xem dữ liệu đã lưu.
          </p>
        </div>
        <Button
          variant="primary"
          leftIcon={<ArrowUpFromLine className="h-4 w-4 text-white" />}
          onClick={() => setImportOpen(true)}
          className="bg-blue-600! hover:bg-blue-700! text-white border-0 focus-visible:ring-blue-500"
        >
          Import report(.CSV)
        </Button>
      </div>

      <ImportSaleReportDialog open={importOpen} onClose={() => setImportOpen(false)} />

      {/* Sub-tabs Chuyển trạng thái hoàn thành */}
      <div className="flex flex-wrap items-center gap-2 border-b border-zinc-200 pb-3">
        <button
          type="button"
          onClick={() => changeTab("pending")}
          className={
            "flex items-center gap-2 rounded-lg px-3.5 py-2 text-xs font-semibold transition-all " +
            (tab === "pending"
              ? "bg-amber-50 text-amber-900 border border-amber-200 shadow-2xs"
              : "text-zinc-600 hover:bg-zinc-100")
          }
        >
          <Clock className={"h-3.5 w-3.5 " + (tab === "pending" ? "text-amber-600" : "text-zinc-400")} />
          <span>Đối soát chưa hoàn thành</span>
        </button>

        <button
          type="button"
          onClick={() => changeTab("completed")}
          className={
            "flex items-center gap-2 rounded-lg px-3.5 py-2 text-xs font-semibold transition-all " +
            (tab === "completed"
              ? "bg-emerald-50 text-emerald-900 border border-emerald-200 shadow-2xs"
              : "text-zinc-600 hover:bg-zinc-100")
          }
        >
          <CheckCircle2 className={"h-3.5 w-3.5 " + (tab === "completed" ? "text-emerald-600" : "text-zinc-400")} />
          <span>Đối soát đã hoàn thành</span>
        </button>
      </div>

      <div className="flex flex-wrap items-center gap-3 rounded-xl border border-zinc-200/80 bg-white p-3.5 shadow-2xs">
        <div className="flex items-center gap-2 text-xs font-medium text-zinc-500">
          <Calendar className="h-4 w-4 text-zinc-400 shrink-0" />
          <span>Khoảng thời gian:</span>
        </div>

        <div className="flex items-center gap-2">
          <input
            type="date"
            value={from}
            max={to || undefined}
            onChange={(e) => onFrom(e.target.value)}
            aria-label="Lọc từ ngày"
            className="rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-sm text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/20 cursor-pointer"
          />
          <span className="text-xs text-zinc-400">đến</span>
          <input
            type="date"
            value={to}
            min={from || undefined}
            onChange={(e) => onTo(e.target.value)}
            aria-label="Lọc đến ngày"
            className="rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-sm text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/20 cursor-pointer"
          />
        </div>

        <div className="flex items-center gap-2">
          <label
            htmlFor="sale-report-name-search"
            className="flex items-center gap-2 text-xs font-medium text-zinc-500"
          >
            <Search className="h-4 w-4 text-zinc-400 shrink-0" />
            <span>Tên report:</span>
          </label>
          <input
            id="sale-report-name-search"
            type="search"
            value={name}
            onChange={(e) => onName(e.target.value)}
            placeholder="Tìm theo tên report..."
            className="w-56 rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-sm text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/20"
          />
        </div>

        {filtering ? (
          <Button
            variant="ghost"
            size="sm"
            leftIcon={<X className="h-3.5 w-3.5" />}
            onClick={clearFilter}
          >
            Xóa lọc
          </Button>
        ) : null}
      </div>

      {history.isLoading ? (
        <div className="flex h-32 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
          Đang tải lịch sử import...
        </div>
      ) : history.isError ? (
        <div className="flex flex-col items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          <span>Không tải được lịch sử import.</span>
          <Button variant="outline" size="sm" onClick={() => void history.refetch()}>
            Thử lại
          </Button>
        </div>
      ) : !data || data.items.length === 0 ? (
        <div className="flex h-32 flex-col items-center justify-center gap-2 rounded-xl border border-dashed border-zinc-200 p-6 text-center text-sm text-zinc-500">
          <p>
            {filtering
              ? "Không có bản ghi nào khớp bộ lọc (khoảng ngày / tên report)."
              : tab === "completed"
                ? "Chưa có lượt đối soát nào được đánh dấu hoàn thành."
                : "Chưa có lượt import Sale report nào."}
          </p>
        </div>
      ) : (
        <div className="flex flex-col gap-4">
          <div className="flex flex-col gap-2.5">
            {data.items.map((job) => (
              <SaleReportImportRow key={job.jobId ?? job.createdAt} job={job} />
            ))}
          </div>

          <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between text-xs text-zinc-500">
            <span>
              Hiển thị trang <strong className="font-semibold text-zinc-800">{page + 1}</strong> /{" "}
              <strong className="font-semibold text-zinc-800">{Math.max(totalPages, 1)}</strong> · Tổng số{" "}
              <strong className="font-semibold text-zinc-800">{data.totalElements}</strong> lượt import
            </span>
            <div className="flex items-center gap-2">
              <Button
                variant="outline"
                size="sm"
                leftIcon={<ChevronLeft className="h-4 w-4" />}
                onClick={() => setPage(page - 1)}
                disabled={page <= 0}
              >
                Trang trước
              </Button>
              <Button
                variant="outline"
                size="sm"
                rightIcon={<ChevronRight className="h-4 w-4" />}
                onClick={() => setPage(page + 1)}
                disabled={page + 1 >= totalPages}
              >
                Trang sau
              </Button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

"use client";

import { useState } from "react";
import {
  ArrowUpFromLine,
  CalendarDays,
  CheckCircle2,
  Clock,
  FileSpreadsheet,
  FilterX,
  RotateCcw,
  Search,
} from "lucide-react";
import { SupplierCostImportRow } from "@/components/cost/SupplierCostImportRow";
import { SupplierCostReconDialog } from "@/components/cost/SupplierCostReconDialog";
import { Button } from "@/components/ui/Button";
import { Pagination } from "@/components/ui/Pagination";
import { useSupplierCostJobs } from "@/features/supplier-cost/hooks/use-supplier-cost";

const PAGE_SIZE = 10;

/**
 * Lịch sử đối soát giá vốn TỰ TÍNH — bố cục giống hệt trang "Import report" của đối soát giá vốn
 * (header + nút import xanh, thanh lọc ngày/tên, danh sách dòng, phân trang) để 2 tab nhìn như một.
 */
export function SupplierCostReconList() {
  const [importOpen, setImportOpen] = useState(false);
  // Tab: đối soát chưa hoàn thành (mặc định) / đã hoàn thành — như trang Import report.
  const [tab, setTab] = useState<"pending" | "completed">("pending");
  const [page, setPage] = useState(0);
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  const [name, setName] = useState("");

  const history = useSupplierCostJobs(page, PAGE_SIZE, from, to, name, tab === "completed");
  const data = history.data;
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
            <h1 className="text-2xl font-bold tracking-tight text-brand-navy">
              Đối soát giá vốn · Tự tính theo bảng giá
            </h1>
            {data ? (
              <span className="inline-flex items-center gap-1 rounded-full border border-slate-200 bg-slate-100 px-2.5 py-0.5 text-xs font-semibold text-slate-700">
                <FileSpreadsheet className="h-3.5 w-3.5 text-slate-500" />
                {data.totalElements} lượt đối soát
              </span>
            ) : null}
          </div>
          <p className="mt-1 max-w-2xl text-sm text-zinc-500">
            Import <strong>Sale report (CSV)</strong> + <strong>file invoice xưởng</strong>. Tiền
            phải trả xưởng do hệ thống <strong>tự tính từ bảng giá trả sup</strong> (base + phí in +
            priority · ship · label · thuế) theo giá hiệu lực ở payment date của từng đơn, rồi so
            tổng theo package với số xưởng báo. Bấm <strong>một dòng</strong> để xem chi tiết.
          </p>
        </div>
        <Button
          variant="primary"
          leftIcon={<ArrowUpFromLine className="h-4 w-4 text-white" />}
          onClick={() => setImportOpen(true)}
          className="shrink-0 border-0 bg-blue-600! whitespace-nowrap text-white hover:bg-blue-700! focus-visible:ring-blue-500"
        >
          Đối soát mới(.CSV)
        </Button>
      </div>

      <SupplierCostReconDialog open={importOpen} onClose={() => setImportOpen(false)} />

      {/* Sub-tabs trạng thái hoàn thành — cùng kiểu với trang Import report. */}
      <div className="flex flex-wrap items-center gap-2 border-b border-zinc-200 pb-3">
        <button
          type="button"
          onClick={() => changeTab("pending")}
          className={
            "flex items-center gap-2 rounded-lg px-3.5 py-2 text-xs font-semibold transition-all " +
            (tab === "pending"
              ? "border border-amber-200 bg-amber-50 text-amber-900 shadow-2xs"
              : "text-zinc-600 hover:bg-zinc-100")
          }
        >
          <Clock
            className={"h-3.5 w-3.5 " + (tab === "pending" ? "text-amber-600" : "text-zinc-400")}
          />
          <span>Đối soát chưa hoàn thành</span>
        </button>

        <button
          type="button"
          onClick={() => changeTab("completed")}
          className={
            "flex items-center gap-2 rounded-lg px-3.5 py-2 text-xs font-semibold transition-all " +
            (tab === "completed"
              ? "border border-emerald-200 bg-emerald-50 text-emerald-900 shadow-2xs"
              : "text-zinc-600 hover:bg-zinc-100")
          }
        >
          <CheckCircle2
            className={
              "h-3.5 w-3.5 " + (tab === "completed" ? "text-emerald-600" : "text-zinc-400")
            }
          />
          <span>Đối soát đã hoàn thành</span>
        </button>
      </div>

      {/* Filter Bar — cùng bố cục với trang Import report. */}
      <div className="flex flex-wrap items-center gap-3 rounded-xl border border-zinc-200/80 bg-white p-3.5 shadow-2xs">
        <div className="flex items-center gap-2 text-xs font-medium text-zinc-500">
          <CalendarDays className="h-4 w-4 shrink-0 text-zinc-400" />
          <span>Khoảng thời gian:</span>
        </div>

        <div className="flex items-center gap-2">
          <input
            type="date"
            value={from}
            max={to || undefined}
            onChange={(e) => onFrom(e.target.value)}
            aria-label="Lọc từ ngày"
            className="cursor-pointer rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-sm text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:ring-2 focus:ring-brand/20 focus:outline-none"
          />
          <span className="text-xs text-zinc-400">đến</span>
          <input
            type="date"
            value={to}
            min={from || undefined}
            onChange={(e) => onTo(e.target.value)}
            aria-label="Lọc đến ngày"
            className="cursor-pointer rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-sm text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:ring-2 focus:ring-brand/20 focus:outline-none"
          />
        </div>

        <div className="flex items-center gap-2">
          <label
            htmlFor="supplier-cost-name-search"
            className="flex items-center gap-2 text-xs font-medium text-zinc-500"
          >
            <Search className="h-4 w-4 shrink-0 text-zinc-400" />
            <span>Tên report:</span>
          </label>
          <input
            id="supplier-cost-name-search"
            type="search"
            value={name}
            onChange={(e) => onName(e.target.value)}
            placeholder="Tìm theo tên report..."
            className="w-56 rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-sm text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:ring-2 focus:ring-brand/20 focus:outline-none"
          />
        </div>

        {filtering ? (
          <Button
            variant="ghost"
            size="sm"
            leftIcon={<FilterX className="h-3.5 w-3.5" />}
            onClick={clearFilter}
          >
            Xoá lọc
          </Button>
        ) : null}
      </div>

      {history.isLoading ? (
        <div className="flex h-32 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
          Đang tải lịch sử...
        </div>
      ) : history.isError ? (
        <div className="flex flex-col items-start gap-2 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          <span>Không tải được lịch sử đối soát.</span>
          <button
            type="button"
            onClick={() => void history.refetch()}
            className="flex items-center gap-1.5 rounded-md border border-zinc-300 bg-white px-3 py-1.5 font-medium text-zinc-700 hover:bg-zinc-100"
          >
            <RotateCcw className="h-3.5 w-3.5" />
            Thử lại
          </button>
        </div>
      ) : !data || data.items.length === 0 ? (
        <div className="flex h-32 flex-col items-center justify-center gap-2 rounded-xl border border-dashed border-zinc-200 p-6 text-center text-sm text-zinc-500">
          <p>
            {filtering
              ? "Không có bản ghi nào khớp bộ lọc (khoảng ngày / tên report)."
              : tab === "completed"
                ? "Chưa có đối soát nào được đánh dấu hoàn thành."
                : "Chưa có lần đối soát nào — bấm “Đối soát mới” để bắt đầu."}
          </p>
        </div>
      ) : (
        <div className="flex flex-col gap-3">
          <div className="flex flex-col gap-2">
            {data.items.map((job) => (
              <SupplierCostImportRow key={job.jobId ?? job.createdAt} job={job} />
            ))}
          </div>

          <Pagination
            page={page}
            totalPages={data.totalPages}
            totalElements={data.totalElements}
            onPageChange={setPage}
            itemLabel="lượt đối soát"
          />
        </div>
      )}
    </div>
  );
}

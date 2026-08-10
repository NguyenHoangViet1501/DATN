"use client";

import { useState } from "react";
import { CostImportRow } from "@/components/cost/CostImportRow";
import { ImportCostReportDialog } from "@/components/cost/ImportCostReportDialog";
import { ImportMonthlyInvoiceDialog } from "@/components/cost/ImportMonthlyInvoiceDialog";
import { useCostImportHistory } from "@/features/cost/hooks/use-cost-import";
import {
  ArrowUpFromLine,
  CalendarDays,
  CheckCircle2,
  Clock,
  FileSpreadsheet,
  FilterX,
  ReceiptText,
  RotateCcw,
  Search,
} from "lucide-react";
import { Button } from "@/components/ui/Button";

const PAGE_SIZE = 10;

export default function CostImportReportPage() {
  const [importOpen, setImportOpen] = useState(false);
  const [monthlyImportOpen, setMonthlyImportOpen] = useState(false);
  const [page, setPage] = useState(0);
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  // Tìm theo tên report — khớp cả tên file gốc lẫn tên đã đổi (BE tìm trên source_file).
  const [name, setName] = useState("");
  // Tab: đối soát chưa hoàn thành (mặc định) / đã hoàn thành. Đổi tab reset về trang 0.
  // Thêm tab "Invoice theo tháng": xem GỘP theo tháng thay vì theo từng lần import.
  const [tab, setTab] = useState<"pending" | "completed" | "invoice">("pending");

  // Tab invoice: danh sách các kỳ import theo tháng (kind riêng), KHÔNG tách đã/chưa hoàn thành.
  const monthlyTab = tab === "invoice";
  const history = useCostImportHistory(
    page,
    PAGE_SIZE,
    from,
    to,
    monthlyTab ? null : tab === "completed",
    name,
    monthlyTab ? "MONTHLY_INVOICE" : "COST_RECON",
  );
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
  const changeTab = (next: "pending" | "completed" | "invoice") => {
    setTab(next);
    setPage(0);
  };

  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <div className="flex items-center gap-2">
            <h1 className="text-2xl font-bold tracking-tight text-brand-navy">
              Đối soát giá vốn · Import report
            </h1>
            {data ? (
              <span className="inline-flex items-center gap-1 rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-semibold text-slate-700 border border-slate-200">
                <FileSpreadsheet className="h-3.5 w-3.5 text-slate-500" />
                {data.totalElements} lượt import
              </span>
            ) : null}
          </div>
          <p className="mt-1 text-sm text-zinc-500 max-w-2xl">
            Import file report (CSV) và xem lịch sử các lần import. Hệ thống chỉ lưu các cột giá vốn:{" "}
            <strong>S_ORDER_ID, PACKAGE_ID, BURGER_SKU, SUP_SKU, SUP_COST, SUP_SHIPPING_FEE</strong>. Bấm{" "}
            <strong>Xem</strong> để xem dữ liệu đã lưu.
          </p>
        </div>
        {/* Tab invoice theo tháng dùng nút import RIÊNG (phải chọn tháng) → ẩn nút import report. */}
        <Button
          variant="primary"
          leftIcon={<ArrowUpFromLine className="h-4 w-4 text-white" />}
          onClick={() => (monthlyTab ? setMonthlyImportOpen(true) : setImportOpen(true))}
          className="shrink-0 whitespace-nowrap bg-blue-600! hover:bg-blue-700! text-white border-0 focus-visible:ring-blue-500"
        >
          {monthlyTab ? "Import file theo tháng" : "Import report(.CSV)"}
        </Button>
      </div>

      <ImportCostReportDialog open={importOpen} onClose={() => setImportOpen(false)} />
      <ImportMonthlyInvoiceDialog
        open={monthlyImportOpen}
        onClose={() => setMonthlyImportOpen(false)}
      />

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

        <button
          type="button"
          onClick={() => changeTab("invoice")}
          className={
            "flex items-center gap-2 rounded-lg px-3.5 py-2 text-xs font-semibold transition-all " +
            (tab === "invoice"
              ? "bg-sky-50 text-sky-900 border border-sky-200 shadow-2xs"
              : "text-zinc-600 hover:bg-zinc-100")
          }
        >
          <ReceiptText className={"h-3.5 w-3.5 " + (tab === "invoice" ? "text-sky-600" : "text-zinc-400")} />
          <span>Invoice theo tháng</span>
        </button>
      </div>

      {/* Filter Bar — dùng chung cho cả 3 tab (mỗi tab là 1 danh sách các lần import). */}
      <div className="flex flex-wrap items-center gap-3 rounded-xl border border-zinc-200/80 bg-white p-3.5 shadow-2xs">
        <div className="flex items-center gap-2 text-xs font-medium text-zinc-500">
          <CalendarDays className="h-4 w-4 text-zinc-400 shrink-0" />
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
            htmlFor="cost-report-name-search"
            className="flex items-center gap-2 text-xs font-medium text-zinc-500"
          >
            <Search className="h-4 w-4 text-zinc-400 shrink-0" />
            <span>Tên report:</span>
          </label>
          <input
            id="cost-report-name-search"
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
            leftIcon={<FilterX className="h-3.5 w-3.5" />}
            onClick={clearFilter}
          >
            Xoá lọc
          </Button>
        ) : null}
      </div>

      {/* Content List */}
      {history.isLoading ? (
        <div className="flex h-32 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
          Đang tải lịch sử...
        </div>
      ) : history.isError ? (
        <div className="flex flex-col items-start gap-2 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          <span>Không tải được lịch sử import.</span>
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
              : monthlyTab
                ? "Chưa có kỳ invoice theo tháng nào — bấm “Import file theo tháng” để tạo."
                : tab === "completed"
                  ? "Chưa có đối soát nào được đánh dấu hoàn thành."
                  : "Chưa có lần import nào."}
          </p>
        </div>
      ) : (
        <div className="flex flex-col gap-3">
          <div className="flex flex-col gap-2">
            {data.items.map((job) => (
              <CostImportRow key={job.jobId ?? job.createdAt} job={job} />
            ))}
          </div>

          <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between text-xs text-zinc-500">
            <span>
              Trang <strong className="font-semibold text-zinc-800">{page + 1}</strong> /{" "}
              <strong className="font-semibold text-zinc-800">{Math.max(totalPages, 1)}</strong> · Tổng số{" "}
              <strong className="font-semibold text-zinc-800">{data.totalElements}</strong> lượt import
            </span>
            <div className="flex items-center gap-2">
              <Button
                variant="outline"
                size="sm"
                onClick={() => setPage(page - 1)}
                disabled={page <= 0}
              >
                Trang trước
              </Button>
              <Button
                variant="outline"
                size="sm"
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





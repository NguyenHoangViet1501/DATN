"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { useRef, useState } from "react";
import { CostInvoiceSummaryTab } from "@/components/cost/CostInvoiceSummaryTab";
import { CostRecordsTable } from "@/components/cost/CostRecordsTable";
import { CostSupplementHistoryTab } from "@/components/cost/CostSupplementHistoryTab";
import {
  useAppendCostReport,
  useCostInvoices,
  useCostRecords,
  useExportCostRecords,
  useFillCostInvoices,
  useSaveCostNote,
  useSupplementWorkshopCosts,
  useCostReportImportJob,
  useSetCostImportCompleted,
} from "@/features/cost/hooks/use-cost-import";
import {
  COST_RECON_STATUSES,
  type CostReconStatus,
} from "@/features/cost/schemas/cost-import-schema";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import { SearchableSelect } from "@/components/ui/SearchableSelect";
import { Pagination } from "@/components/ui/Pagination";
import { useToastStore } from "@/stores/toast-store";
import { Button } from "@/components/ui/Button";
import {
  ArrowLeft,
  CheckCircle2,
  Download,
  History,
  ReceiptText,
  RotateCcw,
  TableProperties,
  Upload,
  X,
} from "lucide-react";

const PAGE_SIZE = 50;

const RECON_COUNT_META: { key: string; label: string; cls: string }[] = [
  { key: "MATCHED", label: "khớp", cls: "bg-emerald-50 text-emerald-700 border border-emerald-200" },
  { key: "MISMATCH", label: "lệch", cls: "bg-red-50 text-red-700 font-semibold border border-red-200" },
  { key: "NO_INFO", label: "chưa có TT", cls: "bg-zinc-100 text-zinc-600 border border-zinc-200" },
];

/** Nhãn tiếng Việt cho từng trạng thái ở dropdown lọc. */
const STATUS_LABELS: Record<CostReconStatus, string> = {
  MATCHED: "Khớp",
  MISMATCH: "Lệch",
  NO_INFO: "Không có thông tin",
};

export default function CostImportRecordsPage() {
  const params = useParams<{ jobId: string }>();
  const jobId = params.jobId;
  const topRef = useRef<HTMLDivElement>(null);
  const handlePageChange = (next: number) => {
    setPage(next);
    topRef.current?.scrollIntoView({ behavior: "smooth", block: "start" });
  };
  const [page, setPage] = useState(0);
  const [orderId, setOrderId] = useState("");
  const [packageId, setPackageId] = useState("");
  const [status, setStatus] = useState("");
  const [invoiceNo, setInvoiceNo] = useState("");
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  const [notes, setNotes] = useState<string[] | undefined>(undefined);
  const workshopInputRef = useRef<HTMLInputElement>(null);
  const reportInputRef = useRef<HTMLInputElement>(null);

  // Trạng thái hoàn thành của lần đối soát (để hiện badge + nút Hoàn thành/Đưa lại ở đầu trang).
  const jobQuery = useCostReportImportJob(jobId);
  const completed = jobQuery.data?.completed ?? false;
  const sourceFile = jobQuery.data?.sourceFile ?? "";
  const statusCounts = jobQuery.data?.statusCounts ?? {};
  // Kỳ invoice theo tháng: số xưởng + hoá đơn KHÔNG đến từ file xưởng mà từ các lần đối soát giá vốn
  // đã hoàn thành (nút "Fill hoá đơn") → ẩn nút bổ sung xưởng, hiện nút fill.
  const monthlyInvoice = jobQuery.data?.kind === "MONTHLY_INVOICE";
  const invoiceMonth = jobQuery.data?.invoiceMonth ?? null;
  const invoiceFilledAt = jobQuery.data?.invoiceFilledAt ?? null;
  const setCompleted = useSetCostImportCompleted();
  const showToast = useToastStore((s) => s.show);
  const [completeConfirmOpen, setCompleteConfirmOpen] = useState(false);
  const completeBusy = setCompleted.isPending;
  const confirmToggleCompleted = () => {
    const target = !completed; // true = hoàn thành, false = đưa lại
    setCompleted.mutate(
      { jobId, completed: target },
      {
        onSuccess: () => {
          setCompleteConfirmOpen(false);
          showToast(
            target ? "Đã hoàn thành đối soát." : "Đã đưa lại tab CHƯA HOÀN THÀNH.",
            "success",
          );
        },
      },
    );
  };

  // Chuỗi rỗng = không lọc (api/hook bỏ qua giá trị falsy) → khỏi cần undefined.
  const records = useCostRecords(jobId, page, PAGE_SIZE, { orderId, packageId, status, invoiceNo, from, to, notes });
  const invoicesQuery = useCostInvoices(jobId);
  // Tab: bảng đối soát (mặc định) / tổng hợp tiền theo hoá đơn / lịch sử các lần import bổ sung.
  const [tab, setTab] = useState<"records" | "invoices" | "history">("records");
  const supplement = useSupplementWorkshopCosts(jobId);
  const appendReport = useAppendCostReport(jobId);
  const exportMismatch = useExportCostRecords(jobId);
  const saveNote = useSaveCostNote(jobId);
  const fillInvoices = useFillCostInvoices(jobId);
  const [fillConfirmOpen, setFillConfirmOpen] = useState(false);
  const [fillConflicts, setFillConflicts] = useState<string[]>([]);
  const handleFillInvoices = () => {
    fillInvoices.mutate(undefined, {
      onSuccess: (r) => {
        setFillConfirmOpen(false);
        setFillConflicts(r.conflicts);
        // Gỡ số = package từng fill nhưng lần này kỳ giá vốn không còn hoàn thành → phải nói rõ,
        // không thì kế toán tưởng bảng tự mất số.
        const cleared =
          r.packagesCleared > 0 ? `, gỡ số ${r.packagesCleared} package mất nguồn` : "";
        showToast(
          `Đã fill hoá đơn cho ${r.packagesFilled}/${r.packagesTotal} package (${r.packagesNotFound} chưa có giá vốn${cleared}).`,
          r.packagesFilled === 0 ? "error" : "success",
        );
      },
      onError: () => {
        setFillConfirmOpen(false);
        showToast("Fill hoá đơn thất bại. Thử lại.", "error");
      },
    });
  };
  const data = records.data;
  const totalPages = data?.totalPages ?? 0;

  // Xuất báo cáo CSV: chọn trạng thái (tất cả / khớp / lệch) trong popup rồi xác nhận.
  const [exportOpen, setExportOpen] = useState(false);
  const [exportStatus, setExportStatus] = useState("MISMATCH");
  const handleExport = () => {
    exportMismatch.mutate(
      { orderId, packageId, status: exportStatus, invoiceNo, from, to, notes },
      {
        onSuccess: (r) => {
          setExportOpen(false);
          if (!r.exported) {
            window.alert("Không có dữ liệu để xuất theo trạng thái đã chọn.");
          }
        },
        onError: () => window.alert("Không xuất được file CSV. Vui lòng thử lại."),
      },
    );
  };

  const handleOrderIdChange = (value: string) => {
    setOrderId(value);
    setPage(0);
  };

  const handlePackageIdChange = (value: string) => {
    setPackageId(value);
    setPage(0);
  };

  const handleStatusChange = (value: string) => {
    setStatus(value);
    setPage(0);
  };

  const handleInvoiceNoChange = (value: string) => {
    setInvoiceNo(value);
    setPage(0);
  };

  const handleFromChange = (value: string) => {
    setFrom(value);
    setPage(0);
  };

  const handleToChange = (value: string) => {
    setTo(value);
    setPage(0);
  };

  const onWorkshopFile = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = ""; // cho phép chọn lại cùng file
    if (file) {
      supplement.mutate(file);
    }
  };

  const onAppendReportFile = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = ""; // cho phép chọn lại cùng file
    if (file) {
      appendReport.mutate(file, {
        onSuccess: (r) =>
          showToast(
            `Đã bổ sung report: ${r.rowsImported} dòng (bỏ qua ${r.rowsSkipped}).`,
            "success",
          ),
        onError: () => showToast("Bổ sung report thất bại (kiểm tra đúng file report).", "error"),
      });
    }
  };

  return (
    <div ref={topRef} className="flex flex-col gap-5">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <div className="flex flex-wrap items-center gap-2">
            <h1 className="text-2xl font-bold tracking-tight text-brand-navy">
              {monthlyInvoice ? "Invoice theo tháng" : "Đối soát giá vốn"}
            </h1>
            {monthlyInvoice && invoiceMonth ? (
              <span className="rounded-full border border-sky-200 bg-sky-100 px-2.5 py-0.5 text-xs font-semibold text-sky-800">
                Tháng {invoiceMonth.slice(5, 7)}/{invoiceMonth.slice(0, 4)}
              </span>
            ) : null}
            <span
              className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${completed ? "bg-emerald-100 text-emerald-800 border border-emerald-200" : "bg-amber-100 text-amber-800 border border-amber-200"
                }`}
            >
              {completed ? "● Đã hoàn thành" : "○ Chưa hoàn thành"}
            </span>
            {RECON_COUNT_META.filter((m) => (statusCounts[m.key] ?? 0) > 0).map((m) => (
              <span
                key={m.key}
                className={"inline-flex items-center rounded-md px-2 py-0.5 text-xs font-medium " + m.cls}
              >
                {statusCounts[m.key]} {m.label}
              </span>
            ))}
          </div>
          <p className="mt-1 text-sm text-zinc-500">
            {monthlyInvoice ? (
              <>
                Chỉ gồm đơn có ngày duyệt (D_ACCEPTED) trong tháng. Số xưởng + hoá đơn lấy từ các lần
                đối soát giá vốn ĐÃ HOÀN THÀNH qua nút “Fill hoá đơn”.
                {invoiceFilledAt ? " Đã fill hoá đơn." : " Chưa fill hoá đơn."}
              </>
            ) : (
              "Số CMS từ report; số xưởng + chênh lệch từ file template (khớp theo PackageID)."
            )}
            {data ? <> · Total <strong>{data.totalElements}</strong> dòng</> : null}
          </p>
        </div>
        <div className="flex shrink-0 items-center gap-2">
          {completed ? (
            <Button
              variant="outline"
              leftIcon={<RotateCcw className="h-4 w-4 text-zinc-600" />}
              onClick={() => setCompleteConfirmOpen(true)}
              disabled={completeBusy}
            >
              Đưa lại
            </Button>
          ) : (
            <Button
              variant="primary"
              leftIcon={<CheckCircle2 className="h-4 w-4 text-white" />}
              onClick={() => setCompleteConfirmOpen(true)}
              disabled={completeBusy}
              className="bg-emerald-600 hover:bg-emerald-700 text-white font-medium border-0 focus-visible:ring-emerald-500"
            >
              Hoàn thành
            </Button>
          )}
          <Link href="/dashboard/cost/import-report">
            <Button variant="ghost" leftIcon={<ArrowLeft className="h-4 w-4" />}>
              Quay lại
            </Button>
          </Link>
        </div>
      </div>

      <ConfirmDialog
        open={completeConfirmOpen}
        title={completed ? "Đưa lại CHƯA HOÀN THÀNH" : "Hoàn thành đối soát"}
        message={
          completed
            ? `Đưa lần đối soát "${sourceFile}" về tab CHƯA HOÀN THÀNH?`
            : `Đánh dấu lần đối soát "${sourceFile}" ĐÃ HOÀN THÀNH? Nó sẽ chuyển sang tab đã hoàn thành.`
        }
        confirmLabel={completed ? "Đưa lại" : "Hoàn thành"}
        loading={completeBusy}
        onConfirm={confirmToggleCompleted}
        onCancel={() => setCompleteConfirmOpen(false)}
      />

      <ConfirmDialog
        open={fillConfirmOpen}
        title="Fill hoá đơn"
        message={
          <>
            Lấy số hoá đơn + số xưởng từ các lần <strong>đối soát giá vốn đã hoàn thành</strong> có
            payment date trong tháng của kỳ này, khớp theo Order ID + Package ID. Mỗi lần chạy là
            một <strong>ảnh chụp hiện trạng</strong>: package nào không còn kỳ giá vốn hoàn thành
            làm nguồn (bị đưa về chưa hoàn thành / xoá) sẽ bị <strong>gỡ trắng số đã fill trước
            đó</strong> và quay lại “chưa có thông tin”.
          </>
        }
        confirmLabel="Fill hoá đơn"
        loading={fillInvoices.isPending}
        onConfirm={handleFillInvoices}
        onCancel={() => setFillConfirmOpen(false)}
      />

      {fillConflicts.length > 0 ? (
        <div className="rounded-xl border border-amber-300 bg-amber-50 p-4 text-xs text-amber-800 shadow-xs">
          <p className="text-sm font-semibold">
            ⚠ Package có nhiều số hoá đơn khác nhau ở đối soát giá vốn ({fillConflicts.length} dòng)
            — đang lấy hoá đơn đầu:
          </p>
          <ul className="mt-1.5 max-h-48 list-disc overflow-y-auto pl-5 leading-relaxed">
            {fillConflicts.map((line) => (
              <li key={line}>{line}</li>
            ))}
          </ul>
        </div>
      ) : null}

      {/* Export CSV Modal */}
      {exportOpen ? (
        <div
          className="fixed inset-0 z-[60] flex items-center justify-center bg-black/40 p-4"
          role="dialog"
          aria-modal="true"
          onClick={() => {
            if (!exportMismatch.isPending) setExportOpen(false);
          }}
        >
          <div
            className="w-full max-w-md rounded-xl bg-white p-6 shadow-xl border border-zinc-200/80"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between pb-3 border-b border-zinc-100">
              <h2 className="text-base font-bold text-slate-900">Xuất báo cáo CSV</h2>
              <button
                type="button"
                onClick={() => setExportOpen(false)}
                className="rounded p-1 text-zinc-400 hover:bg-zinc-100 hover:text-zinc-600"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
            <p className="mt-3 text-sm text-zinc-500">
              Chọn trạng thái package cần xuất (vẫn theo bộ lọc order/package/ngày đang xem).
            </p>
            <label className="mt-4 flex flex-col gap-1.5 text-sm font-medium text-slate-800">
              Trạng thái
              <select
                value={exportStatus}
                onChange={(e) => setExportStatus(e.target.value)}
                className="rounded-lg border border-zinc-300 bg-white px-3 py-2 text-sm text-slate-800 focus:border-slate-800 focus:outline-none"
              >
                <option value="">Tất cả</option>
                <option value="MATCHED">Khớp</option>
                <option value="MISMATCH">Lệch</option>
              </select>
            </label>
            <div className="mt-6 flex justify-end gap-2">
              <Button
                variant="outline"
                onClick={() => setExportOpen(false)}
                disabled={exportMismatch.isPending}
              >
                Huỷ
              </Button>
              <Button onClick={handleExport} loading={exportMismatch.isPending}>
                Xác nhận
              </Button>
            </div>
          </div>
        </div>
      ) : null}

      {supplement.isSuccess ? (
        supplement.data.matched === 0 ? (
          <p className="rounded-lg border border-amber-200 bg-amber-50 px-4 py-2 text-sm text-amber-800">
            File xưởng không khớp PackageID nào ({supplement.data.unmatched}/{supplement.data.total}{" "}
            dòng không khớp). Kiểm tra lại đúng file/đúng job chưa.
          </p>
        ) : (
          <p className="rounded-lg border border-emerald-200 bg-emerald-50 px-4 py-2 text-sm text-emerald-800">
            Đã bổ sung dữ liệu xưởng: khớp {supplement.data.matched}/{supplement.data.total} dòng
            (không khớp {supplement.data.unmatched}).
          </p>
        )
      ) : null}
      {supplement.isSuccess && supplement.data.conflicts.length > 0 ? (
        <div className="rounded-xl border border-amber-300 bg-amber-50 p-4 text-xs text-amber-800 shadow-xs">
          <p className="font-semibold text-sm">
            ⚠ PackageID đã được đối soát với 1 invoice khác trước đó (
            {supplement.data.conflicts.length} dòng):
          </p>
          <ul className="mt-1.5 max-h-48 list-disc overflow-y-auto pl-5 leading-relaxed">
            {supplement.data.conflicts.map((line, i) => (
              <li key={i}>{line}</li>
            ))}
          </ul>
        </div>
      ) : null}
      {supplement.isError ? (
        <p className="rounded-lg border border-red-200 bg-red-50 px-4 py-2 text-sm text-red-700">
          Không import được file xưởng. Vui lòng thử lại.
        </p>
      ) : null}

      {/* Tabs: Chi tiết đối soát | Lịch sử bổ sung */}
      <div className="flex flex-wrap items-center gap-2 border-b border-zinc-200 pb-3">
        <button
          type="button"
          onClick={() => setTab("records")}
          className={
            "flex items-center gap-2 rounded-lg px-3.5 py-2 text-xs font-semibold transition-all " +
            (tab === "records"
              ? "bg-sky-50 text-sky-900 border border-sky-200 shadow-2xs"
              : "text-zinc-600 hover:bg-zinc-100")
          }
        >
          <TableProperties
            className={"h-3.5 w-3.5 " + (tab === "records" ? "text-sky-600" : "text-zinc-400")}
          />
          <span>Chi tiết đối soát</span>
        </button>
        <button
          type="button"
          onClick={() => setTab("invoices")}
          className={
            "flex items-center gap-2 rounded-lg px-3.5 py-2 text-xs font-semibold transition-all " +
            (tab === "invoices"
              ? "bg-emerald-50 text-emerald-900 border border-emerald-200 shadow-2xs"
              : "text-zinc-600 hover:bg-zinc-100")
          }
        >
          <ReceiptText
            className={"h-3.5 w-3.5 " + (tab === "invoices" ? "text-emerald-600" : "text-zinc-400")}
          />
          <span>Tổng hợp invoice</span>
        </button>
        <button
          type="button"
          onClick={() => setTab("history")}
          className={
            "flex items-center gap-2 rounded-lg px-3.5 py-2 text-xs font-semibold transition-all " +
            (tab === "history"
              ? "bg-violet-50 text-violet-900 border border-violet-200 shadow-2xs"
              : "text-zinc-600 hover:bg-zinc-100")
          }
        >
          <History
            className={"h-3.5 w-3.5 " + (tab === "history" ? "text-violet-600" : "text-zinc-400")}
          />
          <span>Lịch sử bổ sung</span>
        </button>
      </div>

      {tab === "invoices" ? <CostInvoiceSummaryTab jobId={jobId} /> : null}

      {tab === "history" ? <CostSupplementHistoryTab jobId={jobId} /> : null}

      {tab === "records" ? (
        <>
      {/* Filter Card */}
      <div className="flex flex-col gap-3 rounded-xl border border-zinc-200/80 bg-white p-4 shadow-2xs">
        <div className="flex flex-wrap items-center justify-between gap-3">
          {/* Row 1: Filters */}
          <div className="flex flex-wrap items-center gap-3">
            <div className="flex items-center gap-2 text-xs font-medium text-zinc-600">
              <span>Trạng thái:</span>
              <select
                id="cost-status-filter"
                value={status}
                onChange={(e) => handleStatusChange(e.target.value)}
                className="rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-xs text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none"
              >
                <option value="">Tất cả</option>
                {COST_RECON_STATUSES.map((s) => (
                  <option key={s} value={s}>
                    {STATUS_LABELS[s]}
                  </option>
                ))}
              </select>
            </div>

            <div className="flex items-center gap-2 text-xs font-medium text-zinc-600">
              <span>Invoice no.:</span>
              <SearchableSelect
                value={invoiceNo}
                onChange={handleInvoiceNoChange}
                options={invoicesQuery.data ?? []}
                allLabel="— Tất cả hóa đơn —"
                searchPlaceholder="Tìm Invoice no..."
                loading={invoicesQuery.isLoading}
                widthClass="w-44"
              />
            </div>

            <div className="flex items-center gap-2 text-xs font-medium text-zinc-600">
              <span>Order ID:</span>
              <input
                id="cost-order-search"
                type="search"
                value={orderId}
                onChange={(e) => handleOrderIdChange(e.target.value)}
                placeholder="Tìm Order ID..."
                className="rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-xs text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none"
              />
            </div>

            <div className="flex items-center gap-2 text-xs font-medium text-zinc-600">
              <span>Package ID:</span>
              <input
                id="cost-package-search"
                type="search"
                value={packageId}
                onChange={(e) => handlePackageIdChange(e.target.value)}
                placeholder="Tìm Package ID..."
                className="rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-xs text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none"
              />
            </div>

            <div className="flex items-center gap-2 text-xs font-medium text-zinc-600">
              <span>Payment date:</span>
              <input
                id="cost-date-from"
                type="date"
                aria-label="Từ ngày payment"
                value={from}
                max={to || undefined}
                onChange={(e) => handleFromChange(e.target.value)}
                className="rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-xs text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none"
              />
              <span>→</span>
              <input
                id="cost-date-to"
                type="date"
                aria-label="Đến ngày payment"
                value={to}
                min={from || undefined}
                onChange={(e) => handleToChange(e.target.value)}
                className="rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-xs text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none"
              />
            </div>

            {from || to ? (
              <Button
                variant="ghost"
                size="sm"
                leftIcon={<X className="h-3.5 w-3.5" />}
                onClick={() => {
                  setFrom("");
                  setTo("");
                  setPage(0);
                }}
              >
                Xoá lọc ngày
              </Button>
            ) : null}

            {notes !== undefined ? (
              <Button
                variant="ghost"
                size="sm"
                leftIcon={<X className="h-3.5 w-3.5" />}
                onClick={() => {
                  setNotes(undefined);
                  setPage(0);
                }}
              >
                Xoá lọc ghi chú ({notes.length} giá trị)
              </Button>
            ) : null}
          </div>

          {/* Row 2: Action Buttons inside filter card */}
          <div className="flex flex-wrap items-center gap-2">
            {monthlyInvoice ? (
              <Button
                variant="primary"
                size="sm"
                leftIcon={<ReceiptText className="h-3.5 w-3.5 text-white" />}
                onClick={() => setFillConfirmOpen(true)}
                disabled={fillInvoices.isPending}
                loading={fillInvoices.isPending}
                className="bg-sky-600 hover:bg-sky-700 text-white border-0 focus-visible:ring-sky-500"
                title="Lấy hoá đơn + số xưởng từ các lần đối soát giá vốn đã hoàn thành có payment date trong tháng này"
              >
                {fillInvoices.isPending ? "Đang fill..." : "Fill hoá đơn"}
              </Button>
            ) : null}
            <input
              ref={workshopInputRef}
              type="file"
              accept=".csv,text/csv,.xlsx,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
              onChange={onWorkshopFile}
              className="hidden"
            />
            {monthlyInvoice ? null : (
              <Button
                variant="outline"
                size="sm"
                leftIcon={<Upload className="h-3.5 w-3.5 text-emerald-600" />}
                onClick={() => workshopInputRef.current?.click()}
                disabled={supplement.isPending}
                loading={supplement.isPending}
              >
                {supplement.isPending ? "Đang import..." : "Import bổ sung (xưởng)"}
              </Button>
            )}
            <input
              ref={reportInputRef}
              type="file"
              accept=".csv,text/csv,.xlsx,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
              onChange={onAppendReportFile}
              className="hidden"
            />
            <Button
              variant="outline"
              size="sm"
              leftIcon={<Upload className="h-3.5 w-3.5 text-sky-600" />}
              onClick={() => reportInputRef.current?.click()}
              disabled={appendReport.isPending}
              loading={appendReport.isPending}
              title="Bổ sung thêm file Sale report vào kỳ này: dòng chưa có thì thêm, đã có thì cập nhật số mới"
            >
              {appendReport.isPending ? "Đang bổ sung..." : "Import bổ sung (report)"}
            </Button>
            <Button
              variant="outline"
              size="sm"
              leftIcon={<Download className="h-3.5 w-3.5 text-red-600" />}
              onClick={() => setExportOpen(true)}
              disabled={exportMismatch.isPending}
            >
              {exportMismatch.isPending ? "Đang xuất..." : "Xuất báo cáo CSV"}
            </Button>
          </div>
        </div>
      </div>

      {/* Content Table rendered separately */}
      {records.isLoading ? (
        <div className="flex h-32 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
          Đang tải dữ liệu...
        </div>
      ) : records.isError ? (
        <div className="flex flex-col items-start gap-2 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          <span>Không tải được dữ liệu.</span>
          <Button variant="outline" size="sm" onClick={() => void records.refetch()}>
            Thử lại
          </Button>
        </div>
      ) : !data || data.items.length === 0 ? (
        <div className="flex h-32 flex-col items-center justify-center gap-2 rounded-xl border border-dashed border-zinc-200 p-6 text-center text-sm text-zinc-500">
          <p>
            {orderId || packageId || status || from || to || notes !== undefined
              ? "Không có dòng nào khớp bộ lọc."
              : "Lần import này chưa có dữ liệu."}
          </p>
        </div>
      ) : (
        <>
          <CostRecordsTable
            items={data.items}
            totals={data.totals}
            allNotes={data.allNotes}
            selectedNotes={notes}
            onNoteFilterChange={(newNotes) => {
              setNotes(newNotes);
              setPage(0);
            }}
            onSaveNote={(oid, pid, note) =>
              saveNote.mutate(
                { orderId: oid, packageId: pid, note },
                {
                  onSuccess: () => showToast("Đã lưu ghi chú.", "success"),
                  onError: () => showToast("Không lưu được ghi chú. Thử lại.", "error"),
                },
              )
            }
          />

          <Pagination
            page={page}
            totalPages={totalPages}
            totalElements={data.totalElements}
            onPageChange={handlePageChange}
            itemLabel="dòng"
          />
        </>
      )}
        </>
      ) : null}
    </div>
  );
}

"use client";

import Link from "next/link";
import { useRef, useState } from "react";
import {
  ArrowLeft,
  CheckCircle2,
  Download,
  History,
  Receipt,
  RotateCcw,
  TableProperties,
  Upload,
  X,
} from "lucide-react";
import { SupplierCostInvoiceSummaryTab } from "@/components/cost/SupplierCostInvoiceSummaryTab";
import { SupplierCostSupplementHistoryTab } from "@/components/cost/SupplierCostSupplementHistoryTab";
import { SupplierCostRecordsTable } from "@/components/cost/SupplierCostRecordsTable";
import { SupplierCostWindowRecalcDialog } from "@/components/cost/SupplierCostWindowRecalcDialog";
import { Button } from "@/components/ui/Button";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import { Pagination } from "@/components/ui/Pagination";
import { SearchableSelect } from "@/components/ui/SearchableSelect";
import { useToastStore } from "@/stores/toast-store";
import {
  useSetSupplierCostCompleted,
  useAppendSupplierCostReport,
  useApplySupplierCostWorkshopFile,
  useExportSupplierCostRecords,
  useSupplierCostInvoiceNos,
  useSupplierCostJob,
  useSupplierCostRecords,
} from "@/features/supplier-cost/hooks/use-supplier-cost";
import type { SupplierReconStatus } from "@/features/supplier-cost/schemas/supplier-cost-schema";

const PAGE_SIZE = 50;

/** Nhãn + màu chip cho trạng thái package — cùng bảng màu với lịch sử đối soát giá vốn. */
const STATUS_META: ReadonlyArray<{ key: SupplierReconStatus; label: string; cls: string }> = [
  {
    key: "MATCHED",
    label: "khớp",
    cls: "bg-emerald-50 text-emerald-700 border border-emerald-200",
  },
  {
    key: "MISMATCH",
    label: "lệch",
    cls: "bg-red-50 text-red-700 font-semibold border border-red-200",
  },
  {
    key: "MISSING_PRICE",
    label: "thiếu giá",
    cls: "bg-amber-50 text-amber-800 border border-amber-200",
  },
  { key: "NO_INFO", label: "chưa có TT", cls: "bg-zinc-100 text-zinc-600 border border-zinc-200" },
];

const STATUS_OPTIONS: ReadonlyArray<{ value: SupplierReconStatus; label: string }> = [
  { value: "MISMATCH", label: "Lệch" },
  { value: "MATCHED", label: "Khớp" },
  { value: "MISSING_PRICE", label: "Thiếu giá" },
  { value: "NO_INFO", label: "Chưa có số xưởng" },
];

/**
 * Kết quả 1 lần đối soát giá vốn tự tính — bố cục theo đúng trang chi tiết của đối soát giá vốn:
 * header + chip trạng thái + nút hành động, thẻ bộ lọc, bảng, phân trang.
 */
export function SupplierCostReconDetail({ jobId }: { jobId: string }) {
  const topRef = useRef<HTMLDivElement>(null);
  const [tab, setTab] = useState<"records" | "invoices" | "history">("records");
  const [page, setPage] = useState(0);
  const [status, setStatus] = useState<SupplierReconStatus | "">("");
  const [orderId, setOrderId] = useState("");
  const [packageId, setPackageId] = useState("");
  const [invoiceNo, setInvoiceNo] = useState("");
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  /** Giá trị "Chênh lệch tổng" đang tick ở dropdown lọc của cột; null = không lọc. */
  const [totalDiffs, setTotalDiffs] = useState<Set<string> | null>(null);
  /** Giá trị "Ghi chú" đang tick; null = không lọc. Chuỗi rỗng = dòng chưa có ghi chú. */
  const [notes, setNotes] = useState<Set<string> | null>(null);
  /** Ngày thanh toán (yyyy-MM-dd) đang tick ở dropdown lọc của cột; null = không lọc. */
  const [paymentDates, setPaymentDates] = useState<Set<string> | null>(null);
  /** Xưởng đang tick ở dropdown lọc cột Partner; null = không lọc. */
  const [partners, setPartners] = useState<Set<string> | null>(null);
  /**
   * PACKAGE_ID đang tích để "đối soát lại theo bảng giá". Chỉ tích được khi đang lọc đơn LỆCH —
   * đổi bộ lọc là xoá lựa chọn, tránh gửi package không còn thấy trên bảng.
   */
  const [selectedPackages, setSelectedPackages] = useState<Set<string>>(new Set());
  const [windowDialogOpen, setWindowDialogOpen] = useState(false);
  /** Cột tích chọn chỉ hiện khi đang lọc riêng các đơn lệch. */
  const selectable = status === "MISMATCH";
  const fileInput = useRef<HTMLInputElement>(null);
  const reportInput = useRef<HTMLInputElement>(null);
  const [completeConfirmOpen, setCompleteConfirmOpen] = useState(false);

  const showToast = useToastStore((s) => s.show);
  const jobQuery = useSupplierCostJob(jobId);
  const invoicesQuery = useSupplierCostInvoiceNos(jobId);
  // Dropdown lọc trả chuỗi 2 chữ số; BE nhận số nên đổi lại trước khi gửi.
  const totalDiffFilter = totalDiffs ? Array.from(totalDiffs).map(Number) : undefined;
  const noteFilter = notes ? Array.from(notes) : undefined;
  const paymentDateFilter = paymentDates ? Array.from(paymentDates) : undefined;
  const partnerFilter = partners ? Array.from(partners) : undefined;
  const recordsQuery = useSupplierCostRecords(jobId, page, PAGE_SIZE, {
    ...(status === "" ? {} : { status }),
    ...(orderId ? { orderId } : {}),
    ...(packageId ? { packageId } : {}),
    ...(invoiceNo ? { invoiceNo } : {}),
    ...(from ? { from } : {}),
    ...(to ? { to } : {}),
    ...(totalDiffFilter ? { totalDiffs: totalDiffFilter } : {}),
    ...(noteFilter ? { notes: noteFilter } : {}),
    ...(paymentDateFilter ? { paymentDates: paymentDateFilter } : {}),
    ...(partnerFilter ? { partners: partnerFilter } : {}),
  });
  const applyWorkshop = useApplySupplierCostWorkshopFile(jobId);
  const appendReport = useAppendSupplierCostReport(jobId);
  const setCompleted = useSetSupplierCostCompleted();
  const exportRecords = useExportSupplierCostRecords(jobId);

  // Xuất báo cáo CSV: chọn trạng thái (tất cả / khớp / lệch / …) trong popup rồi xác nhận.
  const [exportOpen, setExportOpen] = useState(false);
  const [exportStatus, setExportStatus] = useState<SupplierReconStatus | "">("MISMATCH");
  const handleExport = () => {
    exportRecords.mutate(
      {
        ...(exportStatus === "" ? {} : { status: exportStatus }),
        ...(orderId ? { orderId } : {}),
        ...(packageId ? { packageId } : {}),
        ...(invoiceNo ? { invoiceNo } : {}),
        ...(from ? { from } : {}),
        ...(to ? { to } : {}),
        ...(totalDiffFilter ? { totalDiffs: totalDiffFilter } : {}),
        ...(noteFilter ? { notes: noteFilter } : {}),
        ...(paymentDateFilter ? { paymentDates: paymentDateFilter } : {}),
        ...(partnerFilter ? { partners: partnerFilter } : {}),
      },
      {
        onSuccess: (r) => {
          setExportOpen(false);
          if (!r.exported) {
            showToast("Không có dòng nào để xuất theo bộ lọc đã chọn.", "error");
          }
        },
        onError: () => showToast("Không xuất được file CSV. Vui lòng thử lại.", "error"),
      },
    );
  };

  const handlePageChange = (next: number) => {
    setPage(next);
    topRef.current?.scrollIntoView({ behavior: "smooth", block: "start" });
  };

  /** Đổi bộ lọc thì quay về trang đầu (như bảng đối soát giá vốn cũ). */
  const applyFilter = (setter: (value: string) => void) => {
    return (value: string) => {
      setter(value);
      setPage(0);
    };
  };

  const job = jobQuery.data;
  const records = recordsQuery.data;

  const noInfo = job
    ? Math.max(
        job.packagesTotal - job.packagesMatched - job.packagesMismatch - job.packagesMissingPrice,
        0,
      )
    : 0;
  const counts: Record<SupplierReconStatus, number> = {
    MATCHED: job?.packagesMatched ?? 0,
    MISMATCH: job?.packagesMismatch ?? 0,
    MISSING_PRICE: job?.packagesMissingPrice ?? 0,
    NO_INFO: noInfo,
  };

  const onWorkshopFile = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = ""; // cho phép chọn lại đúng file đó
    if (file) {
      applyWorkshop.mutate(file, {
        onSuccess: (r) => {
          if (r.matched === 0) {
            showToast(
              `File xưởng không khớp PackageID nào (${r.unmatched}/${r.total} dòng).`,
              "error",
            );
          } else {
            showToast(`Đã áp dữ liệu xưởng: khớp ${r.matched}/${r.total} dòng.`, "success");
          }
        },
        onError: () => showToast("Không áp được file xưởng. Vui lòng thử lại.", "error"),
      });
    }
  };

  const completed = job?.completed ?? false;

  const confirmToggleCompleted = () => {
    const target = !completed;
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
        onError: () => {
          setCompleteConfirmOpen(false);
          showToast("Cập nhật trạng thái thất bại.", "error");
        },
      },
    );
  };

  const onReportFile = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = "";
    if (file) {
      appendReport.mutate(file, {
        onSuccess: (count) => {
          showToast(
            count === 0 ? "File report không có dòng nào mới." : `Đã bổ sung ${count} dòng mới.`,
            "success",
          );
        },
        onError: () => showToast("Bổ sung report thất bại.", "error"),
      });
    }
  };

  return (
    <div ref={topRef} className="flex flex-col gap-5">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <div className="flex flex-wrap items-center gap-2">
            <h1 className="text-2xl font-bold tracking-tight text-brand-navy">Đối soát giá vốn</h1>
            <span
              className={
                "rounded-full px-2.5 py-0.5 text-xs font-semibold " +
                (completed
                  ? "border border-emerald-200 bg-emerald-100 text-emerald-800"
                  : "border border-amber-200 bg-amber-100 text-amber-800")
              }
            >
              {completed ? "● Đã hoàn thành" : "○ Chưa hoàn thành"}
            </span>
            <span
              className={
                "rounded-full px-2.5 py-0.5 text-xs font-semibold " +
                (job?.workshopFile
                  ? "border border-sky-200 bg-sky-100 text-sky-800"
                  : "border border-amber-200 bg-amber-100 text-amber-800")
              }
            >
              {job?.workshopFile ? "● Đã áp file xưởng" : "○ Chưa áp file xưởng"}
            </span>
            {STATUS_META.filter((m) => counts[m.key] > 0).map((m) => (
              <span
                key={m.key}
                className={
                  "inline-flex items-center rounded-md px-2 py-0.5 text-xs font-medium " + m.cls
                }
              >
                {counts[m.key]} {m.label}
              </span>
            ))}
          </div>
          <p className="mt-1 text-sm text-zinc-500">
            Số phải trả do hệ thống tự tính từ bảng giá trả sup (giá theo payment date của đơn); số
            xưởng + chênh lệch từ file invoice (khớp theo PackageID).
            {records ? (
              <>
                {" "}
                · Total <strong>{records.totalElements}</strong> dòng
              </>
            ) : null}
          </p>
        </div>
        <div className="flex shrink-0 items-center gap-2">
          {completed ? (
            <Button
              variant="outline"
              leftIcon={<RotateCcw className="h-4 w-4 text-zinc-600" />}
              onClick={() => setCompleteConfirmOpen(true)}
              disabled={setCompleted.isPending}
            >
              Đưa lại
            </Button>
          ) : (
            <Button
              variant="primary"
              leftIcon={<CheckCircle2 className="h-4 w-4 text-white" />}
              onClick={() => setCompleteConfirmOpen(true)}
              disabled={setCompleted.isPending}
              className="border-0 bg-emerald-600 font-medium text-white hover:bg-emerald-700 focus-visible:ring-emerald-500"
            >
              Hoàn thành
            </Button>
          )}
          <Link href="/dashboard/cost/self-recon">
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
            ? `Đưa lần đối soát "${job?.sourceFile ?? ""}" về tab CHƯA HOÀN THÀNH?`
            : `Đánh dấu lần đối soát "${job?.sourceFile ?? ""}" ĐÃ HOÀN THÀNH? Nó sẽ chuyển sang tab đã hoàn thành.`
        }
        confirmLabel={completed ? "Đưa lại" : "Hoàn thành"}
        loading={setCompleted.isPending}
        onConfirm={confirmToggleCompleted}
        onCancel={() => setCompleteConfirmOpen(false)}
      />

      {/* Popup xuất CSV — cùng bố cục với trang đối soát giá vốn cũ. */}
      {exportOpen ? (
        <div
          className="fixed inset-0 z-[60] flex items-center justify-center bg-black/40 p-4"
          role="dialog"
          aria-modal="true"
          onClick={() => {
            if (!exportRecords.isPending) {
              setExportOpen(false);
            }
          }}
        >
          <div
            className="w-full max-w-md rounded-xl border border-zinc-200/80 bg-white p-6 shadow-xl"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between border-b border-zinc-100 pb-3">
              <h2 className="text-base font-bold text-brand-navy">Xuất báo cáo CSV</h2>
              <button
                type="button"
                onClick={() => setExportOpen(false)}
                aria-label="Đóng"
                className="rounded p-1 text-zinc-400 hover:bg-zinc-100 hover:text-zinc-600"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
            <p className="mt-3 text-sm text-zinc-500">
              Chọn trạng thái package cần xuất (vẫn theo bộ lọc order/package/invoice/ngày đang
              xem).
            </p>
            <label className="mt-4 flex flex-col gap-1.5 text-sm font-medium text-slate-800">
              Trạng thái
              <select
                value={exportStatus}
                onChange={(e) => setExportStatus(e.target.value as SupplierReconStatus | "")}
                className="rounded-lg border border-zinc-300 bg-white px-3 py-2 text-sm text-slate-800 focus:border-slate-800 focus:outline-none"
              >
                <option value="">Tất cả</option>
                {STATUS_OPTIONS.map((s) => (
                  <option key={s.value} value={s.value}>
                    {s.label}
                  </option>
                ))}
              </select>
            </label>
            <div className="mt-6 flex justify-end gap-2">
              <Button
                variant="outline"
                onClick={() => setExportOpen(false)}
                disabled={exportRecords.isPending}
              >
                Huỷ
              </Button>
              <Button onClick={handleExport} loading={exportRecords.isPending}>
                Xác nhận
              </Button>
            </div>
          </div>
        </div>
      ) : null}

      {appendReport.isSuccess ? (
        appendReport.data === 0 ? (
          <p className="rounded-lg border border-zinc-200 bg-zinc-50 px-4 py-2 text-sm text-zinc-600">
            File report không có dòng nào mới (mọi order/SKU đã có trong lần đối soát này).
          </p>
        ) : (
          <p className="rounded-lg border border-emerald-200 bg-emerald-50 px-4 py-2 text-sm text-emerald-800">
            Đã bổ sung {appendReport.data} dòng mới — tiền của các dòng này cũng do hệ thống tự tính
            từ bảng giá trả sup.
          </p>
        )
      ) : null}
      {appendReport.isError ? (
        <p className="rounded-lg border border-red-200 bg-red-50 px-4 py-2 text-sm text-red-700">
          Không bổ sung được report (kiểm tra đúng file Sale report chưa).
        </p>
      ) : null}
      {applyWorkshop.isSuccess ? (
        applyWorkshop.data.matched === 0 ? (
          <p className="rounded-lg border border-amber-200 bg-amber-50 px-4 py-2 text-sm text-amber-800">
            File xưởng không khớp PackageID nào ({applyWorkshop.data.unmatched}/
            {applyWorkshop.data.total} dòng không khớp). Kiểm tra lại đúng file/đúng job chưa.
          </p>
        ) : (
          <p className="rounded-lg border border-emerald-200 bg-emerald-50 px-4 py-2 text-sm text-emerald-800">
            Đã áp dữ liệu xưởng: khớp {applyWorkshop.data.matched}/{applyWorkshop.data.total} dòng
            (không khớp {applyWorkshop.data.unmatched}).
          </p>
        )
      ) : null}
      {applyWorkshop.isSuccess && applyWorkshop.data.conflicts.length > 0 ? (
        <div className="rounded-xl border border-amber-300 bg-amber-50 p-4 text-xs text-amber-800 shadow-xs">
          <p className="text-sm font-semibold">
            ⚠ PackageID xuất hiện với nhiều invoice khác nhau ({applyWorkshop.data.conflicts.length}{" "}
            mục):
          </p>
          <ul className="mt-1.5 max-h-48 list-disc overflow-y-auto pl-5 leading-relaxed">
            {applyWorkshop.data.conflicts.map((line, i) => (
              <li key={i}>{line}</li>
            ))}
          </ul>
        </div>
      ) : null}
      {applyWorkshop.isError ? (
        <p className="rounded-lg border border-red-200 bg-red-50 px-4 py-2 text-sm text-red-700">
          Không áp được file xưởng. Vui lòng thử lại.
        </p>
      ) : null}

      {/* Tabs: Chi tiết đối soát | Tổng hợp invoice — cùng bố cục với trang Import report. */}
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
          <Receipt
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
          <span>Lịch sử</span>
        </button>
      </div>

      {tab === "invoices" ? <SupplierCostInvoiceSummaryTab jobId={jobId} /> : null}

      {tab === "history" ? <SupplierCostSupplementHistoryTab jobId={jobId} /> : null}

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
                id="supplier-cost-status-filter"
                value={status}
                onChange={(e) => {
                  setStatus(e.target.value as SupplierReconStatus | "");
                  // Rời khỏi bộ lọc "đơn lệch" là mất cột tích chọn → xoá luôn lựa chọn cũ.
                  setSelectedPackages(new Set());
                  setPage(0);
                }}
                className="rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-xs text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none"
              >
                <option value="">Tất cả</option>
                {STATUS_OPTIONS.map((s) => (
                  <option key={s.value} value={s.value}>
                    {s.label}
                  </option>
                ))}
              </select>
            </div>

            <div className="flex items-center gap-2 text-xs font-medium text-zinc-600">
              <span>Invoice no.:</span>
              <SearchableSelect
                value={invoiceNo}
                onChange={applyFilter(setInvoiceNo)}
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
                id="supplier-cost-order-search"
                type="search"
                value={orderId}
                onChange={(e) => applyFilter(setOrderId)(e.target.value)}
                placeholder="Tìm Order ID..."
                className="rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-xs text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none"
              />
            </div>

            <div className="flex items-center gap-2 text-xs font-medium text-zinc-600">
              <span>Package ID:</span>
              <input
                id="supplier-cost-package-search"
                type="search"
                value={packageId}
                onChange={(e) => applyFilter(setPackageId)(e.target.value)}
                placeholder="Tìm Package ID..."
                className="rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-xs text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none"
              />
            </div>

            <div className="flex items-center gap-2 text-xs font-medium text-zinc-600">
              <span>Payment date:</span>
              <input
                id="supplier-cost-date-from"
                type="date"
                aria-label="Từ ngày payment"
                value={from}
                max={to || undefined}
                onChange={(e) => applyFilter(setFrom)(e.target.value)}
                className="rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-xs text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none"
              />
              <span>→</span>
              <input
                id="supplier-cost-date-to"
                type="date"
                aria-label="Đến ngày payment"
                value={to}
                min={from || undefined}
                onChange={(e) => applyFilter(setTo)(e.target.value)}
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
          </div>

          {/* Row 2: Action Buttons inside filter card */}
          <div className="flex flex-wrap items-center gap-2">
            <input
              ref={fileInput}
              type="file"
              accept=".xlsx,.xls,.csv"
              className="hidden"
              onChange={onWorkshopFile}
            />
            <Button
              variant="outline"
              size="sm"
              leftIcon={<Upload className="h-3.5 w-3.5 text-emerald-600" />}
              loading={applyWorkshop.isPending}
              disabled={applyWorkshop.isPending}
              onClick={() => fileInput.current?.click()}
            >
              {applyWorkshop.isPending
                ? "Đang import..."
                : job?.workshopFile
                  ? "Bổ sung / áp lại file xưởng"
                  : "Áp file xưởng"}
            </Button>
            <input
              ref={reportInput}
              type="file"
              accept=".csv,text/csv"
              className="hidden"
              onChange={onReportFile}
            />
            <Button
              variant="outline"
              size="sm"
              leftIcon={<Upload className="h-3.5 w-3.5 text-sky-600" />}
              loading={appendReport.isPending}
              disabled={appendReport.isPending}
              onClick={() => reportInput.current?.click()}
              title="Bổ sung thêm file Sale report vào lần đối soát này"
            >
              {appendReport.isPending ? "Đang bổ sung..." : "Import bổ sung (report)"}
            </Button>
            <Button
              variant="outline"
              size="sm"
              leftIcon={<Download className="h-3.5 w-3.5 text-red-600" />}
              onClick={() => setExportOpen(true)}
              disabled={exportRecords.isPending}
            >
              {exportRecords.isPending ? "Đang xuất..." : "Xuất báo cáo CSV"}
            </Button>
          </div>
        </div>
      </div>

      {recordsQuery.isLoading ? (
        <div className="flex h-32 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
          Đang tải dòng đối soát...
        </div>
      ) : recordsQuery.isError ? (
        <div className="flex flex-col items-start gap-2 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          <span>Không tải được dòng đối soát.</span>
          <Button variant="outline" size="sm" onClick={() => void recordsQuery.refetch()}>
            Thử lại
          </Button>
        </div>
      ) : !records || records.items.length === 0 ? (
        <div className="flex h-32 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
          Không có dòng nào khớp bộ lọc.
        </div>
      ) : (
        <div className="flex flex-col gap-3">
          {selectable ? (
            <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-zinc-200/80 bg-white px-4 py-2.5 text-xs text-zinc-600 shadow-2xs">
              <span>
                {selectedPackages.size === 0
                  ? "Tích vào ô ngoài cùng bên trái để chọn package cần đối soát lại theo bảng giá khác."
                  : `Đã chọn ${selectedPackages.size} package.`}
              </span>
              <div className="flex items-center gap-2">
                {selectedPackages.size > 0 ? (
                  <Button variant="ghost" size="sm" onClick={() => setSelectedPackages(new Set())}>
                    Bỏ chọn
                  </Button>
                ) : null}
                <Button
                  size="sm"
                  disabled={selectedPackages.size === 0}
                  onClick={() => setWindowDialogOpen(true)}
                >
                  Đối soát lại theo bảng giá…
                </Button>
              </div>
            </div>
          ) : null}
          <SupplierCostWindowRecalcDialog
            open={windowDialogOpen}
            jobId={jobId}
            packageIds={Array.from(selectedPackages)}
            onClose={() => setWindowDialogOpen(false)}
            onDone={(message) => {
              setWindowDialogOpen(false);
              setSelectedPackages(new Set());
              showToast(message, "success");
            }}
          />
          <SupplierCostRecordsTable
            jobId={jobId}
            rows={records.items}
            totals={records.totals}
            totalDiffOptions={records.allTotalDiffs}
            selectedTotalDiffs={totalDiffs}
            onTotalDiffFilterChange={(values) => {
              setTotalDiffs(values);
              setPage(0);
            }}
            noteOptions={records.allNotes}
            selectedNotes={notes}
            onNoteFilterChange={(values) => {
              setNotes(values);
              setPage(0);
            }}
            paymentDateOptions={records.allPaymentDates}
            selectedPaymentDates={paymentDates}
            onPaymentDateFilterChange={(values) => {
              setPaymentDates(values);
              setSelectedPackages(new Set());
              setPage(0);
            }}
            partnerOptions={records.allPartners}
            selectedPartners={partners}
            onPartnerFilterChange={(values) => {
              setPartners(values);
              // Lọc xưởng khác đi thì package đã tích có thể không còn trên bảng.
              setSelectedPackages(new Set());
              setPage(0);
            }}
            selectable={selectable}
            selectedPackages={selectedPackages}
            onSelectedPackagesChange={setSelectedPackages}
          />
          <Pagination
            page={page}
            totalPages={records.totalPages}
            totalElements={records.totalElements}
            onPageChange={handlePageChange}
            itemLabel="dòng"
          />
        </div>
      )}
        </>
      ) : null}
    </div>
  );
}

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
} from "lucide-react";
import { SupplierCostInvoiceSummaryTab } from "@/components/cost/SupplierCostInvoiceSummaryTab";
import { SupplierCostSupplementHistoryTab } from "@/components/cost/SupplierCostSupplementHistoryTab";
import { SupplierCostRecordsTable } from "@/components/cost/SupplierCostRecordsTable";
import { SupplierCostWindowRecalcDialog } from "@/components/cost/SupplierCostWindowRecalcDialog";
import { Button } from "@/components/ui/Button";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import { Pagination } from "@/components/ui/Pagination";
import { DropdownButton } from "@/components/ui/DropdownButton";
import { FilterSelect } from "@/components/ui/FilterSelect";
import {
  ClearFilterButton,
  DateRangeChip,
  FilterCard,
  FilterLabel,
  ToolbarSearch,
  TotalCount,
} from "@/components/filter-bar/FilterBarParts";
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

/** Trạng thái package cho chip lọc + menu xuất (chấm màu cùng bảng màu chip trạng thái). */
const STATUS_OPTIONS: ReadonlyArray<{
  value: SupplierReconStatus;
  label: string;
  colorDot: string;
}> = [
  { value: "MISMATCH", label: "Lệch", colorDot: "bg-red-500" },
  { value: "MATCHED", label: "Khớp", colorDot: "bg-emerald-500" },
  { value: "MISSING_PRICE", label: "Thiếu giá", colorDot: "bg-amber-500" },
  { value: "NO_INFO", label: "Chưa có số xưởng", colorDot: "bg-zinc-400" },
];

/** Chip lọc trả chuỗi → thu hẹp về trạng thái hợp lệ (không khớp = bỏ lọc). */
function toStatus(value: string): SupplierReconStatus | "" {
  return STATUS_OPTIONS.find((o) => o.value === value)?.value ?? "";
}

const DETAIL_TABS = [
  { id: "records", label: "Chi tiết đối soát", icon: TableProperties },
  { id: "invoices", label: "Tổng hợp invoice", icon: Receipt },
  { id: "history", label: "Lịch sử", icon: History },
] as const;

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

  // Xuất báo cáo CSV: chọn trạng thái ngay trong menu "Xuất báo cáo CSV" (rỗng = tất cả).
  const handleExport = (exportStatus: SupplierReconStatus | "") => {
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

      {/* Tabs: Chi tiết đối soát | Tổng hợp invoice | Lịch sử. */}
      <div className="inline-flex flex-wrap items-center gap-1 self-start rounded-xl border border-zinc-200/80 bg-zinc-100/80 p-1 shadow-2xs">
        {DETAIL_TABS.map((t) => {
          const active = tab === t.id;
          const Icon = t.icon;
          return (
            <button
              key={t.id}
              type="button"
              onClick={() => setTab(t.id)}
              className={
                "flex items-center gap-2 rounded-lg px-3.5 py-2 text-xs font-semibold transition-all " +
                (active ? "bg-white text-brand shadow-xs" : "text-zinc-600 hover:text-zinc-900")
              }
            >
              <Icon className={"h-3.5 w-3.5 " + (active ? "text-brand" : "text-zinc-500")} />
              <span>{t.label}</span>
            </button>
          );
        })}
      </div>

      {tab === "invoices" ? <SupplierCostInvoiceSummaryTab jobId={jobId} /> : null}

      {tab === "history" ? <SupplierCostSupplementHistoryTab jobId={jobId} /> : null}

      {tab === "records" ? (
        <>
          <FilterCard
            toolbar={
              <>
                <div className="flex flex-wrap items-center gap-2.5">
                  <ToolbarSearch
                    id="supplier-cost-order-search"
                    value={orderId}
                    onChange={applyFilter(setOrderId)}
                    placeholder="Tìm kiếm Order ID..."
                    ariaLabel="Tìm Order ID"
                    className="w-56 sm:w-64"
                  />
                  <ToolbarSearch
                    id="supplier-cost-package-search"
                    value={packageId}
                    onChange={applyFilter(setPackageId)}
                    placeholder="Tìm kiếm Package ID..."
                    ariaLabel="Tìm Package ID"
                    className="w-56 sm:w-64"
                  />
                </div>
                <div className="flex flex-wrap items-center gap-2">
                  <input
                    ref={fileInput}
                    type="file"
                    accept=".xlsx,.xls,.csv"
                    className="hidden"
                    onChange={onWorkshopFile}
                  />
                  <input
                    ref={reportInput}
                    type="file"
                    accept=".csv,text/csv"
                    className="hidden"
                    onChange={onReportFile}
                  />
                  <DropdownButton
                    label="Bổ sung"
                    leftIcon={<Upload className="h-3.5 w-3.5 text-emerald-600" />}
                    loading={applyWorkshop.isPending || appendReport.isPending}
                    items={[
                      {
                        key: "workshop-file",
                        label: job?.workshopFile ? "Bổ sung / áp lại file xưởng" : "Áp file xưởng",
                        description: "File invoice xưởng (CSV / Excel), khớp theo PackageID",
                        icon: <Upload className="h-3.5 w-3.5 text-emerald-600" />,
                        onClick: () => fileInput.current?.click(),
                      },
                      {
                        key: "append-report",
                        label: "Nhập bổ sung Sale report",
                        description: "Thêm order/SKU mới vào lần đối soát này",
                        icon: <Upload className="h-3.5 w-3.5 text-sky-600" />,
                        onClick: () => reportInput.current?.click(),
                      },
                    ]}
                  />
                  <DropdownButton
                    label="Xuất báo cáo CSV"
                    leftIcon={<Download className="h-3.5 w-3.5 text-red-600" />}
                    loading={exportRecords.isPending}
                    items={[
                      {
                        key: "export-all",
                        label: "Tất cả trạng thái",
                        description: "Vẫn theo bộ lọc order/package/invoice/ngày đang xem",
                        icon: <Download className="h-3.5 w-3.5 text-zinc-500" />,
                        onClick: () => handleExport(""),
                      },
                      ...STATUS_OPTIONS.map((s) => ({
                        key: `export-${s.value}`,
                        label: `Chỉ package ${s.label.toLowerCase()}`,
                        // "block": span bọc icon của DropdownButton là inline → h-2/w-2 bị bỏ qua.
                        icon: <span className={"block h-2 w-2 rounded-full " + s.colorDot} />,
                        onClick: () => handleExport(s.value),
                      })),
                    ]}
                  />
                </div>
              </>
            }
            filters={
              <>
                <div className="flex flex-wrap items-center gap-2.5">
                  <FilterLabel />
                  <FilterSelect
                    value={status}
                    onChange={(next) => {
                      setStatus(toStatus(next));
                      // Rời khỏi bộ lọc "đơn lệch" là mất cột tích chọn → xoá luôn lựa chọn cũ.
                      setSelectedPackages(new Set());
                      setPage(0);
                    }}
                    labelPrefix="Trạng thái:"
                    icon={<CheckCircle2 className="h-3.5 w-3.5" />}
                    allLabel="Tất cả"
                    options={STATUS_OPTIONS}
                  />
                  <FilterSelect
                    value={invoiceNo}
                    onChange={applyFilter(setInvoiceNo)}
                    labelPrefix="Invoice:"
                    icon={<Receipt className="h-3.5 w-3.5" />}
                    allLabel="Tất cả hóa đơn"
                    searchable
                    searchPlaceholder="Tìm Invoice no..."
                    options={invoicesQuery.data ?? []}
                  />
                  <DateRangeChip
                    idPrefix="supplier-cost"
                    from={from}
                    to={to}
                    onFromChange={applyFilter(setFrom)}
                    onToChange={applyFilter(setTo)}
                  />
                  {status || invoiceNo || from || to || orderId || packageId ? (
                    <ClearFilterButton
                      onClick={() => {
                        setStatus("");
                        setInvoiceNo("");
                        setFrom("");
                        setTo("");
                        setOrderId("");
                        setPackageId("");
                        setSelectedPackages(new Set());
                        setPage(0);
                      }}
                    />
                  ) : null}
                </div>
                <TotalCount value={records?.totalElements ?? 0} unit="dòng" />
              </>
            }
          />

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
                      <Button
                        variant="ghost"
                        size="sm"
                        onClick={() => setSelectedPackages(new Set())}
                      >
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

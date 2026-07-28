"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { useMemo, useRef, useState } from "react";
import {
  ArrowLeft,
  Building2,
  CalendarDays,
  CheckCircle2,
  Download,
  FileText,
  RefreshCw,
  RotateCcw,
  Upload,
  User,
  X,
} from "lucide-react";
import { SaleReportRecordsTable } from "@/components/revenue/SaleReportRecordsTable";
import { SellerSummaryTable } from "@/components/revenue/SellerSummaryTable";
import {
  useExportReconciliationResults,
  useImportLineCorrections,
  useReconciliationLineResults,
  useReconciliationResults,
  useSupplementPaymentHistory,
  useSellerSummaries,
  useSellerDailySummaries,
  useSaveSellerNote,
  useExportSellerSummaries,
  useExportSellerDailySummaries,
  useFactorySummaries,
  usePaymentDateRange,
  useCheckDetail,
  useExportCheckDetail,
  useSaveCheckDetailNote,
  useImportRefunds,
  useImportRemakes,
  useRepriceReconciliation,
  useTierDiffPreview,
} from "@/features/revenue/hooks/use-reconciliation";
import { FactorySummaryTable } from "@/components/revenue/FactorySummaryTable";
import { CheckDetailTable } from "@/components/revenue/CheckDetailTable";
import { SellerDailySummaryTable } from "@/components/revenue/SellerDailySummaryTable";
import {
  useSaleReportImportJob,
  useSaleReportOrders,
  useSaleReportPartners,
  useSetImportCompleted,
} from "@/features/revenue/hooks/use-sale-report-import";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import { Button } from "@/components/ui/Button";
import { useToastStore } from "@/stores/toast-store";
import type { LineRecon, OrderRecon } from "@/features/revenue/schemas/reconciliation-schema";
import { ApiError } from "@/lib/api/client";

const PAGE_SIZE = 20;

const RECON_COUNT_META: { key: string; label: string; cls: string }[] = [
  { key: "MATCHED", label: "khớp", cls: "bg-emerald-50 text-emerald-700 border border-emerald-200" },
  { key: "MISMATCH", label: "lệch", cls: "bg-red-50 text-red-700 font-semibold border border-red-200" },
  { key: "MISSING_PRICE", label: "thiếu giá", cls: "bg-zinc-100 text-zinc-600 border border-zinc-200" },
  { key: "NO_PAYMENT", label: "chưa TT", cls: "bg-zinc-100 text-zinc-600 border border-zinc-200" },
];

function apiErrorMessage(err: unknown, fallback: string): string {
  if (err instanceof ApiError && err.body !== null && typeof err.body === "object") {
    const msg = (err.body as { message?: unknown }).message;
    if (typeof msg === "string" && msg.trim() !== "") {
      return msg;
    }
  }
  return fallback;
}

export default function ImportRecordsPage() {
  const params = useParams<{ jobId: string }>();
  const jobId = params.jobId;

  const jobQuery = useSaleReportImportJob(jobId);
  const completed = jobQuery.data?.completed ?? false;
  const sourceFile = jobQuery.data?.sourceFile ?? "";
  const statusCounts = jobQuery.data?.statusCounts ?? {};
  const setCompleted = useSetImportCompleted();
  const showToast = useToastStore((s) => s.show);
  const [completeConfirmOpen, setCompleteConfirmOpen] = useState(false);
  const completeBusy = setCompleted.isPending;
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
      },
    );
  };

  const [page, setPage] = useState(0);
  const [partner, setPartner] = useState("");
  const [status, setStatus] = useState("");
  const [orderId, setOrderId] = useState("");
  const [dateFrom, setDateFrom] = useState("");
  const [dateTo, setDateTo] = useState("");
  const [activeTab, setActiveTab] = useState<
    "orders" | "sellers" | "seller-daily" | "factories" | "check" | "tiers"
  >("orders");
  // Tab "Chênh lệch giá theo tier": chọn seller + tier đích (0..5) → tính lại giá what-if (không ghi DB).
  const [tierSellerId, setTierSellerId] = useState("");
  const [targetTier, setTargetTier] = useState(0);
  const [tierOrderId, setTierOrderId] = useState("");
  const [tierPage, setTierPage] = useState(0);

  const [sellerFrom, setSellerFrom] = useState("");
  const [sellerTo, setSellerTo] = useState("");
  const [sellerDailySearch, setSellerDailySearch] = useState("");
  const sellerRange = useMemo(
    () => ({ from: sellerFrom || undefined, to: sellerTo || undefined }),
    [sellerFrom, sellerTo],
  );

  const [factoryFrom, setFactoryFrom] = useState("");
  const [factoryTo, setFactoryTo] = useState("");
  const factoryRange = useMemo(
    () => ({ from: factoryFrom || undefined, to: factoryTo || undefined }),
    [factoryFrom, factoryTo],
  );

  const [checkFrom, setCheckFrom] = useState("");
  const [checkTo, setCheckTo] = useState("");
  const [checkPage, setCheckPage] = useState(0);
  const [checkSearch, setCheckSearch] = useState("");
  const [moneyFilters, setMoneyFilters] = useState<Record<string, Set<string> | null>>({});
  const checkRange = useMemo(
    () => ({ from: checkFrom || undefined, to: checkTo || undefined }),
    [checkFrom, checkTo],
  );

  const partnersQuery = useSaleReportPartners(jobId);

  const handleOrderIdChange = (value: string) => {
    setOrderId(value);
    setPage(0);
  };

  const handlePartnerChange = (value: string) => {
    setPartner(value);
    setPage(0);
  };

  const handleStatusChange = (value: string) => {
    setStatus(value);
    setPage(0);
  };

  const handleDateFromChange = (value: string) => {
    setDateFrom(value);
    setPage(0);
  };

  const handleDateToChange = (value: string) => {
    setDateTo(value);
    setPage(0);
  };

  const topRef = useRef<HTMLDivElement>(null);
  const tableScrollRef = useRef<HTMLDivElement>(null);
  const handlePageChange = (next: number) => {
    setPage(next);
    topRef.current?.scrollIntoView({ behavior: "smooth", block: "start" });
    tableScrollRef.current?.scrollTo({ top: 0 });
  };

  const exportMutation = useExportReconciliationResults(jobId);
  const handleExport = (mismatchOnly: boolean) => {
    exportMutation.mutate({
      mismatchOnly,
      ...(partner ? { partner } : {}),
      ...(dateFrom ? { from: dateFrom } : {}),
      ...(dateTo ? { to: dateTo } : {}),
    });
  };

  const paymentInputRef = useRef<HTMLInputElement>(null);
  const supplementMutation = useSupplementPaymentHistory(jobId);
  const handlePaymentSelected = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = "";
    if (file) {
      supplementMutation.mutate(file);
    }
  };

  const correctionInputRef = useRef<HTMLInputElement>(null);
  const correctionMutation = useImportLineCorrections(jobId);
  const handleCorrectionSelected = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = "";
    if (file) {
      correctionMutation.mutate(file);
    }
  };

  // Đối soát lại PHẦN LỆCH theo bảng giá hiện tại: BE chỉ đụng đơn chưa khớp & chưa sửa tay nên
  // không cần chọn phạm vi ở FE.
  const [repriceOpen, setRepriceOpen] = useState(false);
  const repriceMutation = useRepriceReconciliation(jobId);
  const handleReprice = () => {
    repriceMutation.mutate(undefined, { onSuccess: () => setRepriceOpen(false) });
  };

  const remakeInputRef = useRef<HTMLInputElement>(null);
  const remakeMutation = useImportRemakes(jobId);
  const handleRemakeSelected = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = "";
    if (file) {
      remakeMutation.mutate(file);
    }
  };

  const dFrom = dateFrom || undefined;
  const dTo = dateTo || undefined;
  const query = useSaleReportOrders(jobId, page, PAGE_SIZE, partner, status, orderId, dFrom, dTo);
  const reconQuery = useReconciliationResults(
    jobId,
    page,
    PAGE_SIZE,
    partner,
    status,
    orderId,
    dFrom,
    dTo,
  );
  const reconByOrder = useMemo(() => {
    const map = new Map<string, OrderRecon>();
    for (const o of reconQuery.data?.items ?? []) {
      map.set(o.orderId, o);
    }
    return map;
  }, [reconQuery.data]);

  const sellerSummaryQuery = useSellerSummaries(jobId, sellerRange);
  const sellerDailySummaryQuery = useSellerDailySummaries(jobId, sellerRange);
  const exportSellerMutation = useExportSellerSummaries(jobId);
  const exportSellerDailyMutation = useExportSellerDailySummaries(jobId);
  const saveSellerNoteMutation = useSaveSellerNote(jobId);
  const factorySummaryQuery = useFactorySummaries(jobId, factoryRange);
  const paymentDateRangeQuery = usePaymentDateRange(jobId);
  const importRefundMutation = useImportRefunds(jobId);
  const refundInputRef = useRef<HTMLInputElement>(null);
  const checkSellerIdsArr = moneyFilters.sellerId ? Array.from(moneyFilters.sellerId) : undefined;
  const checkNotesArr = moneyFilters.note ? Array.from(moneyFilters.note) : undefined;
  const checkSupsArr = moneyFilters.sup ? Array.from(moneyFilters.sup) : undefined;
  const checkPaymentDatesArr = moneyFilters.paymentDate ? Array.from(moneyFilters.paymentDate) : undefined;
  const checkBuyerPaidSelfsArr = moneyFilters.buyerPaidSelf ? Array.from(moneyFilters.buyerPaidSelf) : undefined;
  const checkBuyerPaidActualsArr = moneyFilters.buyerPaidActual ? Array.from(moneyFilters.buyerPaidActual) : undefined;
  const checkClsArr = moneyFilters.cl ? Array.from(moneyFilters.cl) : undefined;
  const checkTotalSelfWithFeesArr = moneyFilters.totalSelfWithFee ? Array.from(moneyFilters.totalSelfWithFee) : undefined;
  const checkBuyerPaidCmssArr = moneyFilters.buyerPaidCms ? Array.from(moneyFilters.buyerPaidCms) : undefined;
  const checkDiffSelfCmssArr = moneyFilters.diffSelfCms ? Array.from(moneyFilters.diffSelfCms) : undefined;
  const checkScanlabelsArr = moneyFilters.scanlabel ? Array.from(moneyFilters.scanlabel) : undefined;
  const checkDiscountsArr = moneyFilters.discount ? Array.from(moneyFilters.discount) : undefined;
  const checkSellerPaidReportsArr = moneyFilters.sellerPaidReport ? Array.from(moneyFilters.sellerPaidReport) : undefined;

  const checkDetailQuery = useCheckDetail(
    jobId,
    checkPage,
    PAGE_SIZE,
    checkRange,
    checkSearch,
    checkSellerIdsArr,
    checkNotesArr,
    checkSupsArr,
    checkPaymentDatesArr,
    checkBuyerPaidSelfsArr,
    checkBuyerPaidActualsArr,
    checkClsArr,
    checkTotalSelfWithFeesArr,
    checkBuyerPaidCmssArr,
    checkDiffSelfCmssArr,
    checkScanlabelsArr,
    checkDiscountsArr,
    checkSellerPaidReportsArr,
    activeTab === "check",
  );
  const exportCheckMutation = useExportCheckDetail(jobId);
  const saveCheckNoteMutation = useSaveCheckDetailNote(jobId);

  const lineQuery = useReconciliationLineResults(
    jobId,
    page,
    PAGE_SIZE,
    partner,
    status,
    orderId,
    dFrom,
    dTo,
  );
  const reconByLine = useMemo(() => {
    const map = new Map<string, LineRecon>();
    for (const l of lineQuery.data ?? []) {
      map.set(`${l.orderId ?? ""}|${l.packageId ?? ""}|${l.shippingSeq ?? ""}|${l.sku ?? ""}`, l);
    }
    return map;
  }, [lineQuery.data]);

  // Tab "Chênh lệch giá theo tier": dòng report GỐC của seller + đối soát TÍNH LẠI với tier what-if.
  // Cùng page/size/thứ tự order_id (đều lọc theo seller) nên ghép khớp theo order/line.
  const tierRecordsQuery = useSaleReportOrders(
    jobId,
    tierPage,
    PAGE_SIZE,
    "",
    "",
    tierOrderId || undefined,
    undefined,
    undefined,
    tierSellerId || undefined,
    tierSellerId !== "", // chỉ chạy khi đã chọn seller (tab tier đang ẩn → không query thừa)
  );
  const tierPreviewQuery = useTierDiffPreview(
    jobId,
    tierSellerId,
    targetTier,
    tierPage,
    PAGE_SIZE,
    tierOrderId || undefined,
  );
  const tierReconByOrder = useMemo(() => {
    const map = new Map<string, OrderRecon>();
    for (const o of tierPreviewQuery.data?.items ?? []) {
      map.set(o.orderId, o);
    }
    return map;
  }, [tierPreviewQuery.data]);
  const tierReconByLine = useMemo(() => {
    const map = new Map<string, LineRecon>();
    for (const o of tierPreviewQuery.data?.items ?? []) {
      for (const l of o.lines) {
        map.set(`${l.orderId ?? ""}|${l.packageId ?? ""}|${l.shippingSeq ?? ""}|${l.sku ?? ""}`, l);
      }
    }
    return map;
  }, [tierPreviewQuery.data]);
  const handleTierPageChange = (next: number) => {
    setTierPage(next);
    topRef.current?.scrollIntoView({ behavior: "smooth", block: "start" });
    tableScrollRef.current?.scrollTo({ top: 0 });
  };

  const totals = useMemo(() => {
    if (!reconQuery.data) return undefined;
    return {
      buyerPaidSelfTotal: reconQuery.data.buyerPaidSelfTotal,
      buyerPaidActualTotal: reconQuery.data.buyerPaidActualTotal,
      diffTotal: reconQuery.data.diffTotal,
      sellerPaidSystemTotal: reconQuery.data.sellerPaidSystemTotal,
      tierDiffT6T0Total: reconQuery.data.tierDiffT6T0Total,
    };
  }, [reconQuery.data]);

  const data = query.data;
  const totalPages = data?.totalPages ?? 0;

  return (
    <div ref={topRef} className="flex flex-col gap-5">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <div className="flex flex-wrap items-center gap-2">
            <h1 className="text-2xl font-bold tracking-tight text-brand-navy">Dữ liệu Sale report đã import</h1>
            <span
              className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                completed ? "bg-emerald-100 text-emerald-800 border border-emerald-200" : "bg-amber-100 text-amber-800 border border-amber-200"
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
            Dữ liệu chi tiết từng line-item đã lưu từ file import.
            {data ? <> · Total <strong>{data.totalElements}</strong> orders</> : null}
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
          <Link href="/dashboard/revenue/import-report">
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
        open={repriceOpen && !completed}
        title="Đối soát lại theo bảng giá hiện tại"
        message={
          <div className="flex flex-col gap-3">
            <p>
              Tính lại Base/Ship/Thuế bằng bảng giá đang có trong hệ thống — dùng sau khi bổ sung
              bảng giá còn thiếu. Chỉ <strong>đơn chưa khớp</strong> bị tính lại, payment thực tế
              được giữ nguyên.
            </p>
            <ul className="list-disc space-y-1 pl-5 text-xs text-zinc-500">
              <li>Đơn đã khớp: giữ nguyên, không đụng tới.</li>
              <li>Đơn đã sửa tay Base/Ship/Thuế: giữ nguyên số kế toán đã chốt.</li>
              <li>Đơn đã sửa tier mà còn lệch: tính theo giá của đúng tier đã sửa.</li>
            </ul>
          </div>
        }
        confirmLabel="Tính lại"
        loading={repriceMutation.isPending}
        onConfirm={handleReprice}
        onCancel={() => setRepriceOpen(false)}
      />

      {/* Sub-tabs Chuyển đổi giao diện báo cáo */}
      <div className="inline-flex flex-wrap items-center gap-1 rounded-xl border border-zinc-200/80 bg-zinc-100/80 p-1 shadow-2xs">
        <button
          type="button"
          onClick={() => setActiveTab("orders")}
          className={
            "flex items-center gap-2 rounded-lg px-3.5 py-2 text-xs font-semibold transition-all " +
            (activeTab === "orders"
              ? "bg-white text-brand shadow-xs"
              : "text-zinc-600 hover:text-zinc-900")
          }
        >
          <FileText className={"h-3.5 w-3.5 " + (activeTab === "orders" ? "text-brand" : "text-zinc-500")} />
          <span>Chi tiết đối soát</span>
        </button>

        <button
          type="button"
          onClick={() => setActiveTab("check")}
          className={
            "flex items-center gap-2 rounded-lg px-3.5 py-2 text-xs font-semibold transition-all " +
            (activeTab === "check"
              ? "bg-white text-brand shadow-xs"
              : "text-zinc-600 hover:text-zinc-900")
          }
        >
          <CheckCircle2 className={"h-3.5 w-3.5 " + (activeTab === "check" ? "text-brand" : "text-zinc-500")} />
          <span>Check detail</span>
        </button>

        <button
          type="button"
          onClick={() => setActiveTab("sellers")}
          className={
            "flex items-center gap-2 rounded-lg px-3.5 py-2 text-xs font-semibold transition-all " +
            (activeTab === "sellers"
              ? "bg-white text-brand shadow-xs"
              : "text-zinc-600 hover:text-zinc-900")
          }
        >
          <User className={"h-3.5 w-3.5 " + (activeTab === "sellers" ? "text-brand" : "text-zinc-500")} />
          <span>Báo cáo theo Seller</span>
        </button>

        <button
          type="button"
          onClick={() => setActiveTab("seller-daily")}
          className={
            "flex items-center gap-2 rounded-lg px-3.5 py-2 text-xs font-semibold transition-all " +
            (activeTab === "seller-daily"
              ? "bg-white text-brand shadow-xs"
              : "text-zinc-600 hover:text-zinc-900")
          }
        >
          <CalendarDays className={"h-3.5 w-3.5 " + (activeTab === "seller-daily" ? "text-brand" : "text-zinc-500")} />
          <span>Báo cáo Seller theo ngày</span>
        </button>

        <button
          type="button"
          onClick={() => setActiveTab("factories")}
          className={
            "flex items-center gap-2 rounded-lg px-3.5 py-2 text-xs font-semibold transition-all " +
            (activeTab === "factories"
              ? "bg-white text-brand shadow-xs"
              : "text-zinc-600 hover:text-zinc-900")
          }
        >
          <Building2 className={"h-3.5 w-3.5 " + (activeTab === "factories" ? "text-brand" : "text-zinc-500")} />
          <span>Báo cáo doanh thu nhóm xưởng</span>
        </button>

        {/* TẠM ẨN tab "Chênh lệch giá theo tier" — chức năng chưa hoàn chỉnh. Bỏ comment khối nút này
            (và import lại icon Scale) để bật lại; logic + panel bên dưới vẫn giữ nguyên. */}
        {/* <button
          type="button"
          onClick={() => setActiveTab("tiers")}
          className={
            "flex items-center gap-2 rounded-lg px-3.5 py-2 text-xs font-semibold transition-all " +
            (activeTab === "tiers"
              ? "bg-white text-brand shadow-xs"
              : "text-zinc-600 hover:text-zinc-900")
          }
        >
          <Scale className={"h-3.5 w-3.5 " + (activeTab === "tiers" ? "text-brand" : "text-zinc-500")} />
          <span>Chênh lệch giá theo tier</span>
        </button> */}
      </div>

      {activeTab === "orders" ? (
        <div className="flex flex-col gap-3 rounded-xl border border-zinc-200/80 bg-white p-4 shadow-2xs">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="flex flex-wrap items-center gap-3">
              <div className="flex items-center gap-2 text-xs font-medium text-zinc-600">
                <span>Partner:</span>
                <select
                  id="partner-filter"
                  aria-label="Lọc theo partner"
                  value={partner}
                  onChange={(e) => handlePartnerChange(e.target.value)}
                  className="rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-xs text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none"
                >
                  <option value="">Tất cả partner</option>
                  {(partnersQuery.data ?? []).map((p) => (
                    <option key={p} value={p}>
                      {p}
                    </option>
                  ))}
                </select>
              </div>

              <div className="flex items-center gap-2 text-xs font-medium text-zinc-600">
                <span>Trạng thái:</span>
                <select
                  id="status-filter"
                  aria-label="Lọc theo trạng thái đối soát"
                  value={status}
                  onChange={(e) => handleStatusChange(e.target.value)}
                  className="rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-xs text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none"
                >
                  <option value="">Tất cả</option>
                  <option value="MATCHED">Khớp</option>
                  <option value="MISMATCH">Lệch</option>
                  <option value="MISSING_PRICE">Thiếu giá</option>
                  <option value="NO_PAYMENT">Chưa TT</option>
                </select>
              </div>

              <div className="flex items-center gap-2 text-xs font-medium text-zinc-600">
                <span>Order ID:</span>
                <input
                  id="order-search"
                  type="search"
                  value={orderId}
                  onChange={(e) => handleOrderIdChange(e.target.value)}
                  placeholder="Tìm Order ID..."
                  className="rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-xs text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none"
                />
              </div>

              <div className="flex items-center gap-2 text-xs font-medium text-zinc-600">
                <span>Payment date:</span>
                <input
                  id="date-from"
                  type="date"
                  aria-label="Từ ngày payment"
                  value={dateFrom}
                  max={dateTo || undefined}
                  onChange={(e) => handleDateFromChange(e.target.value)}
                  className="rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-xs text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none"
                />
                <span>→</span>
                <input
                  id="date-to"
                  type="date"
                  aria-label="Đến ngày payment"
                  value={dateTo}
                  min={dateFrom || undefined}
                  onChange={(e) => handleDateToChange(e.target.value)}
                  className="rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-xs text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none"
                />
              </div>

              {dateFrom || dateTo ? (
                <Button
                  variant="ghost"
                  size="sm"
                  leftIcon={<X className="h-3.5 w-3.5" />}
                  onClick={() => {
                    setDateFrom("");
                    setDateTo("");
                    setPage(0);
                  }}
                >
                  Xoá lọc ngày
                </Button>
              ) : null}
            </div>

            <div className="flex flex-wrap items-center gap-2">
              {/* Kỳ đã hoàn thành = số đã chốt → ẩn nút tính lại (BE cũng chặn). */}
              {completed ? null : (
                <Button
                  variant="outline"
                  size="sm"
                  leftIcon={<RefreshCw className="h-3.5 w-3.5 text-indigo-600" />}
                  onClick={() => setRepriceOpen(true)}
                  disabled={repriceMutation.isPending}
                  loading={repriceMutation.isPending}
                >
                  Đối soát lại theo bảng giá
                </Button>
              )}
              <Button
                variant="outline"
                size="sm"
                leftIcon={<Download className="h-3.5 w-3.5" />}
                onClick={() => handleExport(false)}
                disabled={exportMutation.isPending}
              >
                Xuất toàn bộ đối soát
              </Button>
              <Button
                variant="outline"
                size="sm"
                leftIcon={<Download className="h-3.5 w-3.5 text-amber-600" />}
                onClick={() => handleExport(true)}
                disabled={exportMutation.isPending}
              >
                Xuất đơn chưa khớp
              </Button>
              <input
                ref={paymentInputRef}
                type="file"
                accept=".csv"
                className="hidden"
                onChange={handlePaymentSelected}
              />
              <Button
                variant="outline"
                size="sm"
                leftIcon={<Upload className="h-3.5 w-3.5 text-emerald-600" />}
                onClick={() => paymentInputRef.current?.click()}
                disabled={supplementMutation.isPending}
                loading={supplementMutation.isPending}
              >
                Bổ sung payment_history
              </Button>
              <input
                ref={correctionInputRef}
                type="file"
                accept=".csv"
                className="hidden"
                onChange={handleCorrectionSelected}
              />
              <Button
                variant="outline"
                size="sm"
                leftIcon={<Upload className="h-3.5 w-3.5 text-sky-600" />}
                onClick={() => correctionInputRef.current?.click()}
                disabled={correctionMutation.isPending}
                loading={correctionMutation.isPending}
              >
                Import sửa đối soát
              </Button>
              <input
                ref={remakeInputRef}
                type="file"
                accept=".csv"
                className="hidden"
                onChange={handleRemakeSelected}
              />
              <Button
                variant="outline"
                size="sm"
                leftIcon={<Upload className="h-3.5 w-3.5 text-purple-600" />}
                onClick={() => remakeInputRef.current?.click()}
                disabled={remakeMutation.isPending}
                loading={remakeMutation.isPending}
              >
                Import remake
              </Button>
            </div>
          </div>
        </div>
      ) : activeTab === "sellers" ? (
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-zinc-200/80 bg-white p-4 shadow-2xs">
          <div className="flex flex-wrap items-center gap-3">
            <div className="flex items-center gap-2 text-xs font-medium text-zinc-600">
              <span>Payment date:</span>
              <input
                type="date"
                aria-label="Từ ngày payment seller"
                value={sellerFrom}
                max={sellerTo || undefined}
                onChange={(e) => setSellerFrom(e.target.value)}
                className="rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-xs text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none"
              />
              <span>→</span>
              <input
                type="date"
                aria-label="Đến ngày payment seller"
                value={sellerTo}
                min={sellerFrom || undefined}
                onChange={(e) => setSellerTo(e.target.value)}
                className="rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-xs text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none"
              />
            </div>
            {sellerFrom || sellerTo ? (
              <Button
                variant="ghost"
                size="sm"
                leftIcon={<X className="h-3.5 w-3.5" />}
                onClick={() => {
                  setSellerFrom("");
                  setSellerTo("");
                }}
              >
                Xoá lọc ngày
              </Button>
            ) : null}
          </div>
          <Button
            variant="outline"
            size="sm"
            leftIcon={<Download className="h-3.5 w-3.5 text-red-600" />}
            onClick={() => exportSellerMutation.mutate(sellerRange)}
            disabled={exportSellerMutation.isPending}
            loading={exportSellerMutation.isPending}
          >
            Xuất báo cáo Seller (CSV)
          </Button>
        </div>
      ) : activeTab === "seller-daily" ? (
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-zinc-200/80 bg-white p-4 shadow-2xs">
          <div className="flex flex-wrap items-center gap-3">
            <div className="flex items-center gap-2 text-xs font-medium text-zinc-600">
              <span>Payment date:</span>
              <input
                type="date"
                aria-label="Từ ngày payment seller daily"
                value={sellerFrom}
                max={sellerTo || undefined}
                onChange={(e) => setSellerFrom(e.target.value)}
                className="rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-xs text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none"
              />
              <span>→</span>
              <input
                type="date"
                aria-label="Đến ngày payment seller daily"
                value={sellerTo}
                min={sellerFrom || undefined}
                onChange={(e) => setSellerTo(e.target.value)}
                className="rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-xs text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none"
              />
            </div>
            {sellerFrom || sellerTo ? (
              <Button
                variant="ghost"
                size="sm"
                leftIcon={<X className="h-3.5 w-3.5" />}
                onClick={() => {
                  setSellerFrom("");
                  setSellerTo("");
                }}
              >
                Xoá lọc ngày
              </Button>
            ) : null}

            <div className="flex items-center gap-2 text-xs font-medium text-zinc-600">
              <span>Seller ID:</span>
              <input
                type="search"
                value={sellerDailySearch}
                onChange={(e) => setSellerDailySearch(e.target.value)}
                placeholder="Tìm Seller ID..."
                className="w-36 rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-xs text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none"
              />
            </div>
          </div>
          <Button
            variant="outline"
            size="sm"
            leftIcon={<Download className="h-3.5 w-3.5 text-red-600" />}
            onClick={() => exportSellerDailyMutation.mutate(sellerRange)}
            disabled={exportSellerDailyMutation.isPending}
            loading={exportSellerDailyMutation.isPending}
          >
            Xuất báo cáo Seller theo ngày (Excel)
          </Button>
        </div>
      ) : activeTab === "factories" ? (
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-zinc-200/80 bg-white p-4 shadow-2xs">
          <div className="flex flex-wrap items-center gap-3">
            <div className="flex items-center gap-2 text-xs font-medium text-zinc-600">
              <span>Payment date:</span>
              <input
                type="date"
                aria-label="Từ ngày payment factory"
                value={factoryFrom}
                max={factoryTo || undefined}
                onChange={(e) => setFactoryFrom(e.target.value)}
                className="rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-xs text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none"
              />
              <span>→</span>
              <input
                type="date"
                aria-label="Đến ngày payment factory"
                value={factoryTo}
                min={factoryFrom || undefined}
                onChange={(e) => setFactoryTo(e.target.value)}
                className="rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-xs text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none"
              />
            </div>
            {factoryFrom || factoryTo ? (
              <Button
                variant="ghost"
                size="sm"
                leftIcon={<X className="h-3.5 w-3.5" />}
                onClick={() => {
                  setFactoryFrom("");
                  setFactoryTo("");
                }}
              >
                Xoá lọc ngày
              </Button>
            ) : null}
          </div>

          <div className="flex items-center gap-2">
            {importRefundMutation.isSuccess ? (
              <span className="text-xs font-medium text-emerald-700">
                Đã nhập {importRefundMutation.data} dòng refund.
              </span>
            ) : null}
            {importRefundMutation.isError ? (
              <span className="text-xs font-medium text-red-600">
                {apiErrorMessage(importRefundMutation.error, "Import refund lỗi (kiểm tra file).")}
              </span>
            ) : null}
            <input
              ref={refundInputRef}
              type="file"
              accept=".csv,text/csv"
              className="hidden"
              onChange={(e) => {
                const file = e.target.files?.[0];
                if (file) {
                  importRefundMutation.mutate(file);
                }
                e.target.value = "";
              }}
            />
            <Button
              variant="outline"
              size="sm"
              leftIcon={<Upload className="h-3.5 w-3.5 text-brand" />}
              onClick={() => refundInputRef.current?.click()}
              disabled={importRefundMutation.isPending}
              loading={importRefundMutation.isPending}
            >
              Import file refund
            </Button>
          </div>
        </div>
      ) : activeTab === "tiers" ? (
        <div className="flex flex-wrap items-end gap-3">
          <label className="flex flex-col gap-1 text-xs font-medium text-zinc-600">
            Seller (chọn để lọc đơn)
            <select
              value={tierSellerId}
              onChange={(e) => {
                setTierSellerId(e.target.value);
                setTierPage(0);
              }}
              className="min-w-[240px] rounded-md border border-zinc-300 px-2.5 py-1.5 text-sm text-zinc-800 focus:border-brand focus:outline-none"
            >
              <option value="">— Chọn seller —</option>
              {(sellerSummaryQuery.data ?? []).map((s) => (
                <option key={s.sellerId ?? ""} value={s.sellerId ?? ""}>
                  {s.sellerId}
                  {s.sellerEmail ? ` · ${s.sellerEmail}` : ""}
                </option>
              ))}
            </select>
          </label>
          <label className="flex flex-col gap-1 text-xs font-medium text-zinc-600">
            Tier muốn đổi sang
            <select
              value={targetTier}
              onChange={(e) => {
                setTargetTier(Number(e.target.value));
                setTierPage(0);
              }}
              className="rounded-md border border-zinc-300 px-2.5 py-1.5 text-sm text-zinc-800 focus:border-brand focus:outline-none"
            >
              {[0, 1, 2, 3, 4, 5].map((t) => (
                <option key={t} value={t}>
                  Tier {t}
                </option>
              ))}
            </select>
          </label>
          <label className="flex flex-col gap-1 text-xs font-medium text-zinc-600">
            Order ID
            <input
              type="search"
              value={tierOrderId}
              onChange={(e) => {
                setTierOrderId(e.target.value);
                setTierPage(0);
              }}
              placeholder="Tìm theo order id"
              className="rounded-md border border-zinc-300 px-2.5 py-1.5 text-sm text-zinc-800 focus:border-brand focus:outline-none"
            />
          </label>
          <p className="max-w-md text-xs text-zinc-500">
            Base/Ship/Tax được tính lại như thể seller ở tier đã chọn — chỉ để xem lệch giá, KHÔNG
            đổi dữ liệu đối soát gốc.
          </p>
        </div>
      ) : null}

      {exportMutation.isError ? (
        <p className="text-xs font-medium text-red-600">Không xuất được file CSV. Vui lòng thử lại.</p>
      ) : null}
      {exportMutation.isSuccess && exportMutation.data?.exported === false ? (
        <p className="text-xs font-medium text-amber-700">
          {exportMutation.data.mismatchOnly
            ? "Không có order lệch — không xuất file."
            : "Không có order để xuất."}
        </p>
      ) : null}
      {supplementMutation.isSuccess ? (
        <p className="text-xs font-medium text-emerald-700">
          Đã bổ sung payment cho {supplementMutation.data} đơn. Kết quả đối soát đã cập nhật.
        </p>
      ) : null}
      {supplementMutation.isError ? (
        <p className="text-xs font-medium text-red-600">
          {apiErrorMessage(
            supplementMutation.error,
            "Không bổ sung được payment_history. Vui lòng thử lại."
          )}
        </p>
      ) : null}
      {correctionMutation.isSuccess ? (
        <p className="text-xs font-medium text-sky-700">
          Đã sửa {correctionMutation.data.linesEdited} dòng ở{" "}
          {correctionMutation.data.ordersAffected} order · {correctionMutation.data.ordersMatched}{" "}
          order chuyển sang khớp. Bảng đã cập nhật.
        </p>
      ) : null}
      {correctionMutation.isError ? (
        <p className="text-xs font-medium text-red-600">
          {apiErrorMessage(
            correctionMutation.error,
            "Không import được file sửa đối soát (kiểm tra đúng file xuất từ \"Xuất đơn chưa khớp\")."
          )}
        </p>
      ) : null}
      {repriceMutation.isSuccess ? (
        repriceMutation.data.ordersScanned === 0 ? (
          <p className="text-xs font-medium text-amber-700">
            Không có đơn lệch nào cần tính lại
            {repriceMutation.data.ordersSkippedManual > 0 ? (
              <> ({repriceMutation.data.ordersSkippedManual} đơn lệch đã sửa tay nên bỏ qua)</>
            ) : null}
            .
          </p>
        ) : (
          <p className="text-xs font-medium text-indigo-700">
            Đã tính lại {repriceMutation.data.ordersScanned} đơn lệch theo bảng giá hiện tại ·{" "}
            {repriceMutation.data.ordersPricedNow} đơn nay đã có giá ·{" "}
            {repriceMutation.data.ordersChanged} đơn đổi số tự tính ·{" "}
            {repriceMutation.data.ordersMatched} đơn chuyển sang khớp
            {repriceMutation.data.ordersStillMissingPrice > 0 ? (
              <> · còn {repriceMutation.data.ordersStillMissingPrice} đơn vẫn thiếu giá</>
            ) : null}
            {repriceMutation.data.ordersSkippedManual > 0 ? (
              <> · bỏ qua {repriceMutation.data.ordersSkippedManual} đơn đã sửa tay</>
            ) : null}
            .
          </p>
        )
      ) : null}
      {repriceMutation.isError ? (
        <p className="text-xs font-medium text-red-600">
          {apiErrorMessage(
            repriceMutation.error,
            "Không tính lại được theo bảng giá hiện tại. Vui lòng thử lại.",
          )}
        </p>
      ) : null}
      {remakeMutation.isSuccess ? (
        <p className="text-xs font-medium text-purple-700">
          Đã loại {remakeMutation.data} package remade khỏi đối soát (cộng dồn) và tính lại. Bảng đã
          cập nhật.
        </p>
      ) : null}
      {remakeMutation.isError ? (
        <p className="text-xs font-medium text-red-600">
          {apiErrorMessage(
            remakeMutation.error,
            "Không import được file remake (cần cột Order ID + Old FF ID, đúng kỳ đối soát).",
          )}
        </p>
      ) : null}

      {activeTab === "orders" ? (
        query.isLoading ? (
          <div className="flex h-32 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
            Đang tải dữ liệu đối soát...
          </div>
        ) : query.isError ? (
          <div className="flex flex-col items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
            <span>Không tải được dữ liệu import.</span>
            <Button variant="outline" size="sm" onClick={() => void query.refetch()}>
              Thử lại
            </Button>
          </div>
        ) : !data || data.items.length === 0 ? (
          <div className="flex h-32 flex-col items-center justify-center gap-1 rounded-xl border border-dashed border-zinc-200 p-6 text-center text-sm text-zinc-500">
            <p>Không có dữ liệu cho lần import này.</p>
          </div>
        ) : (
          <>
            <SaleReportRecordsTable
              orders={data.items}
              reconByLine={reconByLine}
              reconByOrder={reconByOrder}
              scrollRef={tableScrollRef}
              totals={totals}
            />

            <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between text-xs text-zinc-500">
              <span>
                Trang <strong className="font-semibold text-zinc-800">{page + 1}</strong> /{" "}
                <strong className="font-semibold text-zinc-800">{Math.max(totalPages, 1)}</strong> · Tổng số{" "}
                <strong className="font-semibold text-zinc-800">{data.totalElements}</strong> order
              </span>
              <div className="flex items-center gap-2">
                <Button
                  variant="outline"
                  size="sm"
                  onClick={() => handlePageChange(page - 1)}
                  disabled={page <= 0}
                >
                  Trang trước
                </Button>
                <Button
                  variant="outline"
                  size="sm"
                  onClick={() => handlePageChange(page + 1)}
                  disabled={page + 1 >= totalPages}
                >
                  Trang sau
                </Button>
              </div>
            </div>
          </>
        )
      ) : activeTab === "sellers" ? (
        sellerSummaryQuery.isLoading ? (
          <div className="flex h-32 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
            Đang tải báo cáo Seller...
          </div>
        ) : sellerSummaryQuery.isError ? (
          <div className="flex flex-col items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
            <span>Không tải được báo cáo Seller. Vui lòng thử lại.</span>
          </div>
        ) : (
          <SellerSummaryTable
            items={sellerSummaryQuery.data ?? []}
            onSaveNote={(sellerId, note) => saveSellerNoteMutation.mutate({ sellerId, note })}
          />
        )
      ) : activeTab === "seller-daily" ? (
        sellerDailySummaryQuery.isLoading ? (
          <div className="flex h-32 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
            Đang tải báo cáo Seller theo ngày...
          </div>
        ) : sellerDailySummaryQuery.isError ? (
          <div className="flex flex-col items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
            <span>Không tải được báo cáo Seller theo ngày. Vui lòng thử lại.</span>
          </div>
        ) : (
          <SellerDailySummaryTable items={sellerDailySummaryQuery.data ?? []} sellerSearch={sellerDailySearch} />
        )
      ) : activeTab === "factories" ? (
        factorySummaryQuery.isLoading ? (
          <div className="flex h-32 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
            Đang tải báo cáo nhóm xưởng...
          </div>
        ) : factorySummaryQuery.isError ? (
          <div className="flex flex-col items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
            <span>Không tải được báo cáo nhóm xưởng. Vui lòng thử lại.</span>
          </div>
        ) : (
          <FactorySummaryTable
            items={factorySummaryQuery.data ?? []}
            from={factoryFrom || paymentDateRangeQuery.data?.min || ""}
            to={factoryTo || paymentDateRangeQuery.data?.max || ""}
          />
        )
      ) : activeTab === "tiers" ? (
        tierSellerId === "" ? (
          <div className="flex h-32 flex-col items-center justify-center gap-1 rounded-xl border border-dashed border-zinc-200 p-6 text-center text-sm text-zinc-500">
            Chọn một seller ở trên để xem chênh lệch giá khi đổi tier.
          </div>
        ) : tierRecordsQuery.isLoading || tierPreviewQuery.isLoading ? (
          <div className="flex h-32 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
            Đang tính chênh lệch giá theo tier...
          </div>
        ) : tierRecordsQuery.isError || tierPreviewQuery.isError ? (
          <div className="flex flex-col items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
            <span>Không tính được chênh lệch giá theo tier. Vui lòng thử lại.</span>
          </div>
        ) : !tierRecordsQuery.data || tierRecordsQuery.data.items.length === 0 ? (
          <div className="flex h-32 flex-col items-center justify-center gap-1 rounded-xl border border-dashed border-zinc-200 p-6 text-center text-sm text-zinc-500">
            Seller này không có đơn nào trong lần import.
          </div>
        ) : (
          <>
            <SaleReportRecordsTable
              orders={tierRecordsQuery.data.items}
              reconByLine={tierReconByLine}
              reconByOrder={tierReconByOrder}
              scrollRef={tableScrollRef}
              hideStatusColumn
            />

            <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between text-xs text-zinc-500">
              <span>
                Trang <strong className="font-semibold text-zinc-800">{tierPage + 1}</strong> /{" "}
                <strong className="font-semibold text-zinc-800">
                  {Math.max(tierRecordsQuery.data.totalPages, 1)}
                </strong>{" "}
                ·{" "}
                <strong className="font-semibold text-zinc-800">
                  {tierRecordsQuery.data.totalElements}
                </strong>{" "}
                order · Tier {targetTier}
              </span>
              <div className="flex items-center gap-2">
                <Button
                  variant="outline"
                  size="sm"
                  onClick={() => handleTierPageChange(tierPage - 1)}
                  disabled={tierPage <= 0}
                >
                  Trang trước
                </Button>
                <Button
                  variant="outline"
                  size="sm"
                  onClick={() => handleTierPageChange(tierPage + 1)}
                  disabled={tierPage + 1 >= tierRecordsQuery.data.totalPages}
                >
                  Trang sau
                </Button>
              </div>
            </div>
          </>
        )
      ) : (
        <CheckDetailTable
          items={checkDetailQuery.data?.items ?? []}
          loading={checkDetailQuery.isLoading}
          error={checkDetailQuery.isError}
          from={checkFrom}
          to={checkTo}
          onFromChange={(v) => { setCheckFrom(v); setCheckPage(0); }}
          onToChange={(v) => { setCheckTo(v); setCheckPage(0); }}
          onExport={() => exportCheckMutation.mutate(checkRange)}
          exporting={exportCheckMutation.isPending}
          onSaveNote={(orderId, note) => saveCheckNoteMutation.mutate({ orderId, note })}
          page={checkPage}
          totalPages={checkDetailQuery.data?.totalPages ?? 0}
          totalElements={checkDetailQuery.data?.totalElements ?? 0}
          grandTotals={checkDetailQuery.data?.grandTotals}
          search={checkSearch}
          onSearchChange={(v) => { setCheckSearch(v); setCheckPage(0); }}
          selectedFilters={moneyFilters}
          onFilterChange={(key, vals) => {
            setMoneyFilters((prev) => ({ ...prev, [key]: vals }));
            setCheckPage(0);
          }}
          uniqueValues={{
            sellerId: checkDetailQuery.data?.allSellerIds ?? [],
            note: checkDetailQuery.data?.allNotes ?? [],
            sup: checkDetailQuery.data?.allSups ?? [],
            paymentDate: checkDetailQuery.data?.allPaymentDates ?? [],
            buyerPaidSelf: checkDetailQuery.data?.allBuyerPaidSelfs ?? [],
            buyerPaidActual: checkDetailQuery.data?.allBuyerPaidActuals ?? [],
            cl: checkDetailQuery.data?.allCls ?? [],
            totalSelfWithFee: checkDetailQuery.data?.allTotalSelfWithFees ?? [],
            buyerPaidCms: checkDetailQuery.data?.allBuyerPaidCmss ?? [],
            diffSelfCms: checkDetailQuery.data?.allDiffSelfCmss ?? [],
            scanlabel: checkDetailQuery.data?.allScanlabels ?? [],
            discount: checkDetailQuery.data?.allDiscounts ?? [],
            sellerPaidReport: checkDetailQuery.data?.allSellerPaidReports ?? [],
          }}
          onClearAllFilters={() => {
            setMoneyFilters({});
            setCheckPage(0);
          }}
          onPageChange={(p) => {
            setCheckPage(p);
            topRef.current?.scrollIntoView({ behavior: "smooth", block: "start" });
          }}
        />
      )}
    </div>
  );
}

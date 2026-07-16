"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { type ReactNode, useMemo, useRef, useState } from "react";
import { SaleReportRecordsTable } from "@/components/revenue/SaleReportRecordsTable";
import { SellerSummaryTable } from "@/components/revenue/SellerSummaryTable";
import {
  useExportReconciliationResults,
  useImportLineCorrections,
  useReconciliationLineResults,
  useReconciliationResults,
  useTierDiffPreview,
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
import { useToastStore } from "@/stores/toast-store";
import type { LineRecon, OrderRecon } from "@/features/revenue/schemas/reconciliation-schema";
import { ApiError } from "@/lib/api/client";

const PAGE_SIZE = 20;

/** Lấy message lỗi thân thiện từ envelope lỗi của server (ApiError.body.message), fallback nếu không có. */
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

  // Trạng thái hoàn thành của lần đối soát (để hiện badge + nút Hoàn thành/Đưa lại ở đầu trang).
  const jobQuery = useSaleReportImportJob(jobId);
  const completed = jobQuery.data?.completed ?? false;
  const sourceFile = jobQuery.data?.sourceFile ?? "";
  const setCompleted = useSetImportCompleted();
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
          // Hook đã invalidate query job → badge trạng thái tự cập nhật.
          showToast(
            target ? "Đã hoàn thành đối soát." : "Đã đưa lại tab CHƯA HOÀN THÀNH.",
            "success",
          );
        },
      },
    );
  };

  const [page, setPage] = useState(0);
  // Lọc theo partner (rỗng = mọi partner). Đổi partner → về trang đầu để không lệch trang.
  const [partner, setPartner] = useState("");
  // Lọc theo trạng thái đối soát (rỗng = tất cả). Đổi filter → về trang đầu.
  const [status, setStatus] = useState("");
  // Tìm theo order_id (chứa). Đổi → về trang đầu.
  const [orderId, setOrderId] = useState("");
  // Lọc chi tiết đối soát theo payment_date (YYYY-MM-DD, rỗng = không lọc). Đổi → về trang đầu để
  // page của records/recon-results/recon-line-results vẫn khớp nhau.
  const [dateFrom, setDateFrom] = useState("");
  const [dateTo, setDateTo] = useState("");
  // Tab hiện tại: đối soát order / báo cáo seller / báo cáo seller theo ngày / nhóm xưởng / check / chênh lệch giá theo tier
  const [activeTab, setActiveTab] = useState<
    "orders" | "sellers" | "seller-daily" | "factories" | "check" | "tiers"
  >("orders");
  // Tab "Chênh lệch giá theo tier": chọn seller + tier đích (0..5) → tính lại giá what-if.
  const [tierSellerId, setTierSellerId] = useState("");
  const [targetTier, setTargetTier] = useState(0);
  const [tierOrderId, setTierOrderId] = useState("");
  const [tierPage, setTierPage] = useState(0);
  // Lọc báo cáo Seller theo payment_date (YYYY-MM-DD, rỗng = không lọc).
  const [sellerFrom, setSellerFrom] = useState("");
  const [sellerTo, setSellerTo] = useState("");
  const sellerRange = useMemo(
    () => ({ from: sellerFrom || undefined, to: sellerTo || undefined }),
    [sellerFrom, sellerTo],
  );
  // Lọc báo cáo nhóm xưởng theo payment_date (YYYY-MM-DD, rỗng = không lọc).
  const [factoryFrom, setFactoryFrom] = useState("");
  const [factoryTo, setFactoryTo] = useState("");
  const factoryRange = useMemo(
    () => ({ from: factoryFrom || undefined, to: factoryTo || undefined }),
    [factoryFrom, factoryTo],
  );
  // Lọc Check detail theo payment_date (YYYY-MM-DD, rỗng = không lọc).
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

  // Neo đầu trang: vùng cuộn là <main> của layout (overflow-y-auto), KHÔNG phải window — nên cuộn
  // theo phần tử này để hoạt động đúng dù ancestor nào là vùng cuộn.
  const topRef = useRef<HTMLDivElement>(null);
  // Bảng có vùng cuộn dọc RIÊNG (max-h-[70vh] overflow-auto) — phải reset scrollTop của chính nó.
  const tableScrollRef = useRef<HTMLDivElement>(null);
  // Đổi trang (Trước/Sau): cuộn cả trang LẪN bảng về đầu để không giữ vị trí scroll cũ ở cuối.
  const handlePageChange = (next: number) => {
    setPage(next);
    topRef.current?.scrollIntoView({ behavior: "smooth", block: "start" });
    tableScrollRef.current?.scrollTo({ top: 0 });
  };

  const exportMutation = useExportReconciliationResults(jobId);
  const handleExport = (mismatchOnly: boolean) => {
    // Truyền partner + khoảng ngày đang lọc để file xuất KHỚP đúng dữ liệu đang xem trên bảng.
    exportMutation.mutate({
      mismatchOnly,
      ...(partner ? { partner } : {}),
      ...(dateFrom ? { from: dateFrom } : {}),
      ...(dateTo ? { to: dateTo } : {}),
    });
  };

  // Bổ sung payment_history (độc lập): chọn file → cập nhật thanh toán còn thiếu cho job này.
  const paymentInputRef = useRef<HTMLInputElement>(null);
  const supplementMutation = useSupplementPaymentHistory(jobId);
  const handlePaymentSelected = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = ""; // cho phép chọn lại cùng file
    if (file) {
      supplementMutation.mutate(file);
    }
  };

  // Import file "đơn chưa khớp" đã sửa: ghi đè số tự tính theo dòng → tính lại trạng thái.
  const correctionInputRef = useRef<HTMLInputElement>(null);
  const correctionMutation = useImportLineCorrections(jobId);
  const handleCorrectionSelected = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = "";
    if (file) {
      correctionMutation.mutate(file);
    }
  };

  // Import file "Order Remake List": loại package cũ bị remade khỏi đối soát → tính lại snapshot.
  const remakeInputRef = useRef<HTMLInputElement>(null);
  const remakeMutation = useImportRemakes(jobId);
  const handleRemakeSelected = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = "";
    if (file) {
      remakeMutation.mutate(file);
    }
  };

  // Khoảng lọc payment_date (rỗng → undefined = không lọc). Phải truyền GIỐNG nhau cho cả 3 query
  // (records / recon-results / recon-line-results) để phân trang khớp nhau khi ghép theo order.
  const dFrom = dateFrom || undefined;
  const dTo = dateTo || undefined;
  const query = useSaleReportOrders(jobId, page, PAGE_SIZE, partner, status, orderId, dFrom, dTo);
  // Đối soát order-level (chênh lệch + trạng thái) — ghép theo order_id.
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
  // Min–max payment_date của job → tên file CSV nhóm xưởng khi KHÔNG lọc ngày (giống các báo cáo khác).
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

  // Đối soát PER-LINE (base/ship/tổng tự tính từng dòng) — ghép theo order|package|seq|sku.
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

  // Tab "Chênh lệch giá theo tier": dòng report GỐC của seller (để hiện y bảng chi tiết) + đối soát
  // TÍNH LẠI với tier what-if. Cùng page/size/thứ tự order_id (đều lọc theo seller) nên ghép khớp.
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
    <div ref={topRef} className="flex flex-col gap-4">
      <div className="flex items-start justify-between gap-3">
        <div>
          <div className="flex flex-wrap items-center gap-2">
            <h1 className="text-xl font-bold text-brand-navy">Dữ liệu Sale report đã import</h1>
            <span
              className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                completed ? "bg-emerald-100 text-emerald-800" : "bg-amber-100 text-amber-800"
              }`}
            >
              {completed ? "● Đã hoàn thành" : "○ Chưa hoàn thành"}
            </span>
          </div>
          <p className="mt-1 text-sm text-zinc-500">
            Mỗi dòng = 1 line-item (cuộn ngang để xem hết cột; cột định danh ghim bên trái). Dòng
            cùng 1 order tô nền xen kẽ.
            {data ? <> · {data.totalElements} order</> : null}
          </p>
        </div>
        <div className="flex shrink-0 items-center gap-2">
          {completed ? (
            <button
              type="button"
              onClick={() => setCompleteConfirmOpen(true)}
              disabled={completeBusy}
              className="rounded-md border border-zinc-300 px-3 py-2 text-sm font-medium text-zinc-700 hover:bg-zinc-100 disabled:cursor-not-allowed disabled:opacity-40"
            >
              ↩ Đưa lại
            </button>
          ) : (
            <button
              type="button"
              onClick={() => setCompleteConfirmOpen(true)}
              disabled={completeBusy}
              className="rounded-md border border-emerald-300 bg-emerald-50 px-3 py-2 text-sm font-medium text-emerald-800 hover:bg-emerald-100 disabled:cursor-not-allowed disabled:opacity-40"
            >
              ✓ Hoàn thành
            </button>
          )}
          <Link
            href="/dashboard/revenue/import-report"
            className="rounded-md border border-zinc-300 px-3 py-2 text-sm font-medium text-zinc-700 hover:bg-zinc-100"
          >
            ← Quay lại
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

      {/* Tabs chuyển đổi giao diện */}
      <div className="flex gap-2 border-b border-zinc-200 text-sm">
        <button
          type="button"
          onClick={() => setActiveTab("orders")}
          className={`px-4 py-2 font-semibold border-b-2 transition-colors ${
            activeTab === "orders"
              ? "border-brand-navy text-brand-navy border-b-2"
              : "border-transparent text-zinc-500 hover:text-zinc-700"
          }`}
        >
          Chi tiết đối soát
        </button>
        <button
          type="button"
          onClick={() => setActiveTab("check")}
          className={`px-4 py-2 font-semibold border-b-2 transition-colors ${
            activeTab === "check"
              ? "border-brand-navy text-brand-navy border-b-2"
              : "border-transparent text-zinc-500 hover:text-zinc-700"
          }`}
        >
          Check detail
        </button>
        <button
          type="button"
          onClick={() => setActiveTab("sellers")}
          className={`px-4 py-2 font-semibold border-b-2 transition-colors ${
            activeTab === "sellers"
              ? "border-brand-navy text-brand-navy border-b-2"
              : "border-transparent text-zinc-500 hover:text-zinc-700"
          }`}
        >
          Báo cáo theo Seller
        </button>
        <button
          type="button"
          onClick={() => setActiveTab("seller-daily")}
          className={`px-4 py-2 font-semibold border-b-2 transition-colors ${
            activeTab === "seller-daily"
              ? "border-brand-navy text-brand-navy border-b-2"
              : "border-transparent text-zinc-500 hover:text-zinc-700"
          }`}
        >
          Báo cáo Seller theo ngày
        </button>
        <button
          type="button"
          onClick={() => setActiveTab("factories")}
          className={`px-4 py-2 font-semibold border-b-2 transition-colors ${
            activeTab === "factories"
              ? "border-brand-navy text-brand-navy border-b-2"
              : "border-transparent text-zinc-500 hover:text-zinc-700"
          }`}
        >
          Báo cáo doanh thu nhóm xưởng
        </button>
        {/* TẠM ẨN tab "Chênh lệch giá theo tier" — chức năng chưa hoàn chỉnh, chưa demo. Bỏ comment
            khối nút này để bật lại (logic + nội dung tab bên dưới vẫn giữ nguyên). */}
        {/* <button
          type="button"
          onClick={() => setActiveTab("tiers")}
          className={`px-4 py-2 font-semibold border-b-2 transition-colors ${
            activeTab === "tiers"
              ? "border-brand-navy text-brand-navy border-b-2"
              : "border-transparent text-zinc-500 hover:text-zinc-700"
          }`}
        >
          Chênh lệch giá theo tier
        </button> */}
      </div>

      {activeTab === "orders" ? (
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <label htmlFor="partner-filter" className="text-sm font-medium text-zinc-700">
              Partner
            </label>
            <select
              id="partner-filter"
              value={partner}
              onChange={(e) => handlePartnerChange(e.target.value)}
              className="rounded-md border border-zinc-300 px-3 py-2 text-sm text-zinc-700 focus:border-brand-navy focus:outline-none"
            >
              <option value="">Tất cả partner</option>
              {(partnersQuery.data ?? []).map((p) => (
                <option key={p} value={p}>
                  {p}
                </option>
              ))}
            </select>

            <label htmlFor="status-filter" className="ml-2 text-sm font-medium text-zinc-700">
              Đối soát
            </label>
            <select
              id="status-filter"
              value={status}
              onChange={(e) => handleStatusChange(e.target.value)}
              className="rounded-md border border-zinc-300 px-3 py-2 text-sm text-zinc-700 focus:border-brand-navy focus:outline-none"
            >
              <option value="">Tất cả</option>
              <option value="MATCHED">Khớp</option>
              <option value="MISMATCH">Lệch</option>
              <option value="MISSING_PRICE">Thiếu giá</option>
              <option value="NO_PAYMENT">Chưa TT</option>
            </select>

            <label htmlFor="order-search" className="ml-2 text-sm font-medium text-zinc-700">
              Order ID
            </label>
            <input
              id="order-search"
              type="search"
              value={orderId}
              onChange={(e) => handleOrderIdChange(e.target.value)}
              placeholder="Tìm theo order id"
              className="rounded-md border border-zinc-300 px-3 py-2 text-sm text-zinc-700 focus:border-brand-navy focus:outline-none"
            />

            <label htmlFor="date-from" className="ml-2 text-sm font-medium text-zinc-700">
              Payment date
            </label>
            <input
              id="date-from"
              type="date"
              value={dateFrom}
              max={dateTo || undefined}
              onChange={(e) => handleDateFromChange(e.target.value)}
              className="rounded-md border border-zinc-300 px-3 py-2 text-sm text-zinc-700 focus:border-brand-navy focus:outline-none"
            />
            <span className="text-sm text-zinc-500">→</span>
            <input
              id="date-to"
              type="date"
              value={dateTo}
              min={dateFrom || undefined}
              onChange={(e) => handleDateToChange(e.target.value)}
              className="rounded-md border border-zinc-300 px-3 py-2 text-sm text-zinc-700 focus:border-brand-navy focus:outline-none"
            />
            {dateFrom || dateTo ? (
              <button
                type="button"
                onClick={() => {
                  setDateFrom("");
                  setDateTo("");
                  setPage(0);
                }}
                className="rounded-md border border-zinc-300 px-2.5 py-2 text-sm font-medium text-zinc-700 hover:bg-zinc-100"
              >
                Xoá lọc ngày
              </button>
            ) : null}
          </div>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => handleExport(false)}
              disabled={exportMutation.isPending}
              className="rounded-md border border-zinc-300 px-3 py-2 text-sm font-medium text-zinc-700 transition-colors hover:bg-zinc-100 disabled:cursor-not-allowed disabled:opacity-50"
            >
              Xuất toàn bộ đối soát
            </button>
            <button
              type="button"
              onClick={() => handleExport(true)}
              disabled={exportMutation.isPending}
              className="rounded-md border border-amber-300 bg-amber-50 px-3 py-2 text-sm font-medium text-amber-800 transition-colors hover:bg-amber-100 disabled:cursor-not-allowed disabled:opacity-50"
            >
              Xuất đơn chưa khớp
            </button>
            <input
              ref={paymentInputRef}
              type="file"
              accept=".csv"
              className="hidden"
              onChange={handlePaymentSelected}
            />
            <button
              type="button"
              onClick={() => paymentInputRef.current?.click()}
              disabled={supplementMutation.isPending}
              className="rounded-md border border-emerald-300 bg-emerald-50 px-3 py-2 text-sm font-medium text-emerald-800 transition-colors hover:bg-emerald-100 disabled:cursor-not-allowed disabled:opacity-50"
            >
              {supplementMutation.isPending ? "Đang bổ sung..." : "Bổ sung payment_history"}
            </button>
            <input
              ref={correctionInputRef}
              type="file"
              accept=".csv"
              className="hidden"
              onChange={handleCorrectionSelected}
            />
            <button
              type="button"
              onClick={() => correctionInputRef.current?.click()}
              disabled={correctionMutation.isPending}
              title="Tải file đơn chưa khớp đã sửa: đổi cột Base/Ship/Tax/Scan để ghi đè số, HOẶC đổi cột 'Seller tier' để tính lại đơn theo tier mới. 1 dòng chỉ đổi 1 loại (không vừa tier vừa số)."
              className="rounded-md border border-sky-300 bg-sky-50 px-3 py-2 text-sm font-medium text-sky-800 transition-colors hover:bg-sky-100 disabled:cursor-not-allowed disabled:opacity-50"
            >
              {correctionMutation.isPending ? "Đang sửa..." : "Import sửa đối soát"}
            </button>
            <input
              ref={remakeInputRef}
              type="file"
              accept=".csv"
              className="hidden"
              onChange={handleRemakeSelected}
            />
            <button
              type="button"
              onClick={() => remakeInputRef.current?.click()}
              disabled={remakeMutation.isPending}
              title="Tải file Order Remake List (Order ID + Old FF ID) để loại package cũ bị làm lại khỏi đối soát"
              className="rounded-md border border-purple-300 bg-purple-50 px-3 py-2 text-sm font-medium text-purple-800 transition-colors hover:bg-purple-100 disabled:cursor-not-allowed disabled:opacity-50"
            >
              {remakeMutation.isPending ? "Đang xử lý remake..." : "Import remake"}
            </button>
          </div>
        </div>
      ) : activeTab === "sellers" ? (
        <div className="flex flex-wrap items-end justify-between gap-3">
          <div className="flex flex-wrap items-end gap-3">
            <label className="flex flex-col gap-1 text-xs font-medium text-zinc-600">
              Từ ngày (Payment date)
              <input
                type="date"
                value={sellerFrom}
                max={sellerTo || undefined}
                onChange={(e) => setSellerFrom(e.target.value)}
                className="rounded-md border border-zinc-300 px-2.5 py-1.5 text-sm text-zinc-800"
              />
            </label>
            <label className="flex flex-col gap-1 text-xs font-medium text-zinc-600">
              Đến ngày (Payment date)
              <input
                type="date"
                value={sellerTo}
                min={sellerFrom || undefined}
                onChange={(e) => setSellerTo(e.target.value)}
                className="rounded-md border border-zinc-300 px-2.5 py-1.5 text-sm text-zinc-800"
              />
            </label>
            {sellerFrom || sellerTo ? (
              <button
                type="button"
                onClick={() => {
                  setSellerFrom("");
                  setSellerTo("");
                }}
                className="rounded-md border border-zinc-300 px-3 py-1.5 text-sm font-medium text-zinc-600 transition-colors hover:bg-zinc-100"
              >
                Xoá lọc ngày
              </button>
            ) : null}
          </div>
          <button
            type="button"
            onClick={() => exportSellerMutation.mutate(sellerRange)}
            disabled={exportSellerMutation.isPending}
            className="rounded-md border border-brand-navy bg-brand/5 px-3.5 py-2 text-sm font-medium text-brand-navy transition-colors hover:bg-brand/10 disabled:cursor-not-allowed disabled:opacity-50"
          >
            {exportSellerMutation.isPending ? "Đang xuất báo cáo..." : "Xuất báo cáo Seller (CSV)"}
          </button>
        </div>
      ) : activeTab === "seller-daily" ? (
        <div className="flex flex-wrap items-end justify-between gap-3">
          <div className="flex flex-wrap items-end gap-3">
            <label className="flex flex-col gap-1 text-xs font-medium text-zinc-600">
              Từ ngày (Payment date)
              <input
                type="date"
                value={sellerFrom}
                max={sellerTo || undefined}
                onChange={(e) => setSellerFrom(e.target.value)}
                className="rounded-md border border-zinc-300 px-2.5 py-1.5 text-sm text-zinc-800"
              />
            </label>
            <label className="flex flex-col gap-1 text-xs font-medium text-zinc-600">
              Đến ngày (Payment date)
              <input
                type="date"
                value={sellerTo}
                min={sellerFrom || undefined}
                onChange={(e) => setSellerTo(e.target.value)}
                className="rounded-md border border-zinc-300 px-2.5 py-1.5 text-sm text-zinc-800"
              />
            </label>
            {sellerFrom || sellerTo ? (
              <button
                type="button"
                onClick={() => {
                  setSellerFrom("");
                  setSellerTo("");
                }}
                className="rounded-md border border-zinc-300 px-3 py-1.5 text-sm font-medium text-zinc-600 transition-colors hover:bg-zinc-100"
              >
                Xoá lọc ngày
              </button>
            ) : null}
          </div>
          <button
            type="button"
            onClick={() => exportSellerDailyMutation.mutate(sellerRange)}
            disabled={exportSellerDailyMutation.isPending}
            className="rounded-md border border-brand-navy bg-brand/5 px-3.5 py-2 text-sm font-medium text-brand-navy transition-colors hover:bg-brand/10 disabled:cursor-not-allowed disabled:opacity-50"
          >
            {exportSellerDailyMutation.isPending ? "Đang xuất báo cáo..." : "Xuất báo cáo Seller theo ngày (Excel)"}
          </button>
        </div>
      ) : activeTab === "factories" ? (
        <div className="flex flex-wrap items-end gap-3">
          <label className="flex flex-col gap-1 text-xs font-medium text-zinc-600">
            Từ ngày (Payment date)
            <input
              type="date"
              value={factoryFrom}
              max={factoryTo || undefined}
              onChange={(e) => setFactoryFrom(e.target.value)}
              className="rounded-md border border-zinc-300 px-2.5 py-1.5 text-sm text-zinc-800"
            />
          </label>
          <label className="flex flex-col gap-1 text-xs font-medium text-zinc-600">
            Đến ngày (Payment date)
            <input
              type="date"
              value={factoryTo}
              min={factoryFrom || undefined}
              onChange={(e) => setFactoryTo(e.target.value)}
              className="rounded-md border border-zinc-300 px-2.5 py-1.5 text-sm text-zinc-800"
            />
          </label>
          {factoryFrom || factoryTo ? (
            <button
              type="button"
              onClick={() => {
                setFactoryFrom("");
                setFactoryTo("");
              }}
              className="rounded-md border border-zinc-300 px-3 py-1.5 text-sm font-medium text-zinc-600 transition-colors hover:bg-zinc-100"
            >
              Xoá lọc ngày
            </button>
          ) : null}
          <div className="ml-auto flex items-center gap-2">
            {importRefundMutation.isSuccess ? (
              <span className="text-xs text-emerald-700">
                Đã nhập {importRefundMutation.data} dòng refund.
              </span>
            ) : null}
            {importRefundMutation.isError ? (
              <span className="text-xs text-red-600">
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
                e.target.value = ""; // cho phép chọn lại cùng file
              }}
            />
            <button
              type="button"
              onClick={() => refundInputRef.current?.click()}
              disabled={importRefundMutation.isPending}
              className="rounded-md border border-brand-navy bg-brand/5 px-3.5 py-2 text-sm font-medium text-brand-navy transition-colors hover:bg-brand/10 disabled:cursor-not-allowed disabled:opacity-50"
            >
              {importRefundMutation.isPending ? "Đang nhập refund..." : "Import file refund"}
            </button>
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
              className="min-w-[240px] rounded-md border border-zinc-300 px-2.5 py-1.5 text-sm text-zinc-800 focus:border-brand-navy focus:outline-none"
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
              className="rounded-md border border-zinc-300 px-2.5 py-1.5 text-sm text-zinc-800 focus:border-brand-navy focus:outline-none"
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
              className="rounded-md border border-zinc-300 px-2.5 py-1.5 text-sm text-zinc-800 focus:border-brand-navy focus:outline-none"
            />
          </label>
          <p className="max-w-md text-xs text-zinc-500">
            Base/Ship/Tax được tính lại như thể seller ở tier đã chọn — chỉ để xem lệch giá, KHÔNG
            đổi dữ liệu đối soát gốc.
          </p>
        </div>
      ) : null}

      {exportMutation.isError ? (
        <p className="text-sm text-red-600">Không xuất được file CSV. Vui lòng thử lại.</p>
      ) : null}
      {exportMutation.isSuccess && exportMutation.data?.exported === false ? (
        <p className="text-sm text-amber-700">
          {exportMutation.data.mismatchOnly
            ? "Không có order lệch — không xuất file."
            : "Không có order để xuất."}
        </p>
      ) : null}
      {supplementMutation.isSuccess ? (
        <p className="text-sm text-emerald-700">
          Đã bổ sung payment cho {supplementMutation.data} đơn. Kết quả đối soát đã cập nhật.
        </p>
      ) : null}
      {supplementMutation.isError ? (
        <p className="text-sm text-red-600">
          {apiErrorMessage(
            supplementMutation.error,
            "Không bổ sung được payment_history. Vui lòng thử lại."
          )}
        </p>
      ) : null}
      {correctionMutation.isSuccess ? (
        <p className="text-sm text-sky-700">
          Đã sửa {correctionMutation.data.linesEdited} dòng ở{" "}
          {correctionMutation.data.ordersAffected} order · {correctionMutation.data.ordersMatched}{" "}
          order chuyển sang khớp. Bảng đã cập nhật.
        </p>
      ) : null}
      {correctionMutation.isError ? (
        <p className="text-sm text-red-600">
          {apiErrorMessage(
            correctionMutation.error,
            "Không import được file sửa đối soát (kiểm tra đúng file xuất từ \"Xuất đơn chưa khớp\")."
          )}
        </p>
      ) : null}
      {remakeMutation.isSuccess ? (
        <p className="text-sm text-purple-700">
          Đã loại {remakeMutation.data} package remade khỏi đối soát (cộng dồn) và tính lại. Bảng đã
          cập nhật.
        </p>
      ) : null}
      {remakeMutation.isError ? (
        <p className="text-sm text-red-600">
          {apiErrorMessage(
            remakeMutation.error,
            "Không import được file remake (cần cột Order ID + Old FF ID, đúng kỳ đối soát).",
          )}
        </p>
      ) : null}

      {activeTab === "orders" ? (
        query.isLoading ? (
          <p className="text-sm text-zinc-500">Đang tải dữ liệu...</p>
        ) : query.isError ? (
          <div className="flex flex-col items-start gap-2 rounded-md bg-red-50 p-4 text-sm text-red-700">
            <span>Không tải được dữ liệu import.</span>
            <button
              type="button"
              onClick={() => void query.refetch()}
              className="rounded-md border border-zinc-300 px-3 py-1.5 font-medium text-zinc-700 hover:bg-zinc-100"
            >
              Thử lại
            </button>
          </div>
        ) : !data || data.items.length === 0 ? (
          <p className="text-sm text-zinc-500">Không có dữ liệu cho lần import này.</p>
        ) : (
          <>
            <SaleReportRecordsTable
              orders={data.items}
              reconByLine={reconByLine}
              reconByOrder={reconByOrder}
              scrollRef={tableScrollRef}
              totals={totals}
            />

            <div className="flex items-center justify-between text-sm text-zinc-600">
              <span>
                Trang {page + 1} / {Math.max(totalPages, 1)} · {data.totalElements} order
              </span>
              <div className="flex gap-2">
                <PageButton onClick={() => handlePageChange(page - 1)} disabled={page <= 0}>
                  ← Trước
                </PageButton>
                <PageButton
                  onClick={() => handlePageChange(page + 1)}
                  disabled={page + 1 >= totalPages}
                >
                  Sau →
                </PageButton>
              </div>
            </div>
          </>
        )
      ) : activeTab === "sellers" ? (
        sellerSummaryQuery.isLoading ? (
          <p className="text-sm text-zinc-500">Đang tải báo cáo Seller...</p>
        ) : sellerSummaryQuery.isError ? (
          <p className="text-sm text-red-600">Không tải được báo cáo Seller. Vui lòng thử lại.</p>
        ) : (
          <SellerSummaryTable
            items={sellerSummaryQuery.data ?? []}
            onSaveNote={(sellerId, note) => saveSellerNoteMutation.mutate({ sellerId, note })}
          />
        )
      ) : activeTab === "seller-daily" ? (
        sellerDailySummaryQuery.isLoading ? (
          <p className="text-sm text-zinc-500">Đang tải báo cáo Seller theo ngày...</p>
        ) : sellerDailySummaryQuery.isError ? (
          <p className="text-sm text-red-600">Không tải được báo cáo Seller theo ngày. Vui lòng thử lại.</p>
        ) : (
          <SellerDailySummaryTable items={sellerDailySummaryQuery.data ?? []} />
        )
      ) : activeTab === "factories" ? (
        factorySummaryQuery.isLoading ? (
          <p className="text-sm text-zinc-500">Đang tải báo cáo nhóm xưởng...</p>
        ) : factorySummaryQuery.isError ? (
          <p className="text-sm text-red-600">
            Không tải được báo cáo nhóm xưởng. Vui lòng thử lại.
          </p>
        ) : (
          <FactorySummaryTable
            items={factorySummaryQuery.data ?? []}
            from={factoryFrom || paymentDateRangeQuery.data?.min || ""}
            to={factoryTo || paymentDateRangeQuery.data?.max || ""}
          />
        )
      ) : activeTab === "tiers" ? (
        tierSellerId === "" ? (
          <p className="text-sm text-zinc-500">
            Chọn một seller ở trên để xem chênh lệch giá khi đổi tier.
          </p>
        ) : tierRecordsQuery.isLoading || tierPreviewQuery.isLoading ? (
          <p className="text-sm text-zinc-500">Đang tính chênh lệch giá theo tier...</p>
        ) : tierRecordsQuery.isError || tierPreviewQuery.isError ? (
          <p className="text-sm text-red-600">
            Không tính được chênh lệch giá theo tier. Vui lòng thử lại.
          </p>
        ) : !tierRecordsQuery.data || tierRecordsQuery.data.items.length === 0 ? (
          <p className="text-sm text-zinc-500">Seller này không có đơn nào trong lần import.</p>
        ) : (
          <>
            <SaleReportRecordsTable
              orders={tierRecordsQuery.data.items}
              reconByLine={tierReconByLine}
              reconByOrder={tierReconByOrder}
              scrollRef={tableScrollRef}
              hideStatusColumn
            />

            <div className="flex items-center justify-between text-sm text-zinc-600">
              <span>
                Trang {tierPage + 1} / {Math.max(tierRecordsQuery.data.totalPages, 1)} ·{" "}
                {tierRecordsQuery.data.totalElements} order · Tier {targetTier}
              </span>
              <div className="flex gap-2">
                <PageButton
                  onClick={() => handleTierPageChange(tierPage - 1)}
                  disabled={tierPage <= 0}
                >
                  ← Trước
                </PageButton>
                <PageButton
                  onClick={() => handleTierPageChange(tierPage + 1)}
                  disabled={tierPage + 1 >= tierRecordsQuery.data.totalPages}
                >
                  Sau →
                </PageButton>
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

function PageButton({
  children,
  onClick,
  disabled,
}: {
  children: ReactNode;
  onClick: () => void;
  disabled: boolean;
}) {
  return (
    <button
      type="button"
      onClick={onClick}
      disabled={disabled}
      className="rounded-md border border-zinc-300 px-3 py-1.5 font-medium text-zinc-700 transition-colors hover:bg-zinc-100 disabled:cursor-not-allowed disabled:opacity-50"
    >
      {children}
    </button>
  );
}

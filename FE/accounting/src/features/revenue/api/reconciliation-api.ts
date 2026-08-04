import { z } from "zod";
import { ApiError, apiDownload, apiFetch, type DownloadResult } from "@/lib/api/client";
import { apiEnvelope } from "@/lib/api/envelope";
import {
  importReconcileSchema,
  lineCorrectionSummarySchema,
  lineReconListSchema,
  orderReconResultsPageSchema,
  sellerSummaryListSchema,
  sellerDailySummaryListSchema,
  factorySummaryListSchema,
  checkDetailPageSchema,
  repriceSummarySchema,
  type ImportReconcile,
  type LineCorrectionSummary,
  type LineReconList,
  type OrderReconResultsPage,
  type SellerSummaryList,
  type SellerDailySummaryList,
  type FactorySummaryList,
  type CheckDetailPage,
  type RepriceSummary,
} from "../schemas/reconciliation-schema";

const envelope = apiEnvelope(importReconcileSchema);
const resultsEnvelope = apiEnvelope(orderReconResultsPageSchema);
const lineResultsEnvelope = apiEnvelope(lineReconListSchema);
const countEnvelope = apiEnvelope(z.number());
const correctionEnvelope = apiEnvelope(lineCorrectionSummarySchema);
const sellerSummaryEnvelope = apiEnvelope(sellerSummaryListSchema);
const sellerDailySummaryEnvelope = apiEnvelope(sellerDailySummaryListSchema);
const factorySummaryEnvelope = apiEnvelope(factorySummaryListSchema);
const checkDetailEnvelope = apiEnvelope(checkDetailPageSchema);
const repriceEnvelope = apiEnvelope(repriceSummarySchema);

/**
 * POST /api/v1/sale-report-imports/{jobId}/payment-history — BỔ SUNG payment_history cho job đã đối
 * soát (độc lập). Trả số order được cập nhật.
 */
export async function supplementPaymentHistory(jobId: string, file: File): Promise<number> {
  const formData = new FormData();
  formData.append("file", file);
  const res = await apiFetch(
    `/api/v1/sale-report-imports/${encodeURIComponent(jobId)}/payment-history`,
    { method: "POST", body: formData, schema: countEnvelope, timeoutMs: 60_000 },
  );
  return res.data ?? 0;
}

/**
 * POST /api/v1/sale-report-imports/{jobId}/reconciliation-line-corrections — upload file "đơn chưa
 * khớp" đã sửa lại số tự tính → ghi đè dòng + đánh dấu đã sửa tay + tính lại trạng thái order.
 */
export async function importLineCorrections(
  jobId: string,
  file: File,
): Promise<LineCorrectionSummary> {
  const formData = new FormData();
  formData.append("file", file);
  const res = await apiFetch(
    `/api/v1/sale-report-imports/${encodeURIComponent(jobId)}/reconciliation-line-corrections`,
    { method: "POST", body: formData, schema: correctionEnvelope, timeoutMs: 60_000 },
  );
  if (!res.data) {
    throw new ApiError(500, "Phản hồi import sửa đối soát không có dữ liệu");
  }
  return res.data;
}

/** POST /api/v1/sale-report-imports/reconcile — upload CSV → import ĐỒNG BỘ + đối soát luôn. */
export async function importAndReconcile(file: File, size = 100): Promise<ImportReconcile> {
  const formData = new FormData();
  formData.append("file", file);
  const res = await apiFetch(`/api/v1/sale-report-imports/reconcile?page=0&size=${size}`, {
    method: "POST",
    body: formData,
    schema: envelope,
    timeoutMs: 60_000, // import đồng bộ có thể lâu hơn 10s mặc định
  });
  if (!res.data) {
    throw new ApiError(500, "Phản hồi đối soát không có dữ liệu");
  }
  return res.data;
}

/**
 * GET /api/v1/sale-report-imports/{jobId}/reconciliation-results — kết quả đối soát ĐÃ LƯU
 * (snapshot order-level) của 1 job, sắp theo order_id (khớp /records để ghép theo trang).
 */
export async function fetchReconciliationResults(
  jobId: string,
  page: number,
  size: number,
  partner?: string,
  status?: string,
  orderId?: string,
  from?: string,
  to?: string,
): Promise<OrderReconResultsPage> {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  if (partner) {
    params.set("partner", partner);
  }
  if (status) {
    params.set("status", status);
  }
  if (orderId) {
    params.set("orderId", orderId);
  }
  if (from) {
    params.set("from", from);
  }
  if (to) {
    params.set("to", to);
  }
  const res = await apiFetch(
    `/api/v1/sale-report-imports/${encodeURIComponent(jobId)}/reconciliation-results?${params.toString()}`,
    { schema: resultsEnvelope },
  );
  if (!res.data) {
    throw new ApiError(500, "Không lấy được kết quả đối soát đã lưu");
  }
  return res.data;
}

/**
 * GET /api/v1/sale-report-imports/{jobId}/reconciliation-line-results — kết quả đối soát PER-LINE đã
 * lưu cho các order ở trang (page,size). FE ghép theo (order, package, seq, sku).
 */
export async function fetchReconciliationLineResults(
  jobId: string,
  page: number,
  size: number,
  partner?: string,
  status?: string,
  orderId?: string,
  from?: string,
  to?: string,
): Promise<LineReconList> {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  if (partner) {
    params.set("partner", partner);
  }
  if (status) {
    params.set("status", status);
  }
  if (orderId) {
    params.set("orderId", orderId);
  }
  if (from) {
    params.set("from", from);
  }
  if (to) {
    params.set("to", to);
  }
  const res = await apiFetch(
    `/api/v1/sale-report-imports/${encodeURIComponent(jobId)}/reconciliation-line-results?${params.toString()}`,
    { schema: lineResultsEnvelope },
  );
  return res.data ?? [];
}

/**
 * GET /api/v1/sale-report-imports/{jobId}/tier-diff-preview — XEM CHÊNH LỆCH GIÁ THEO TIER (what-if,
 * không ghi DB): tính lại đối soát các đơn của 1 seller như thể seller ở {@code targetTier} (0..5).
 * Trả cùng shape /reconciliation-results (order-level + line lồng trong o.lines).
 */
export async function fetchTierDiffPreview(
  jobId: string,
  sellerId: string,
  targetTier: number,
  page: number,
  size: number,
  orderId?: string,
): Promise<OrderReconResultsPage> {
  const params = new URLSearchParams({
    sellerId,
    targetTier: String(targetTier),
    page: String(page),
    size: String(size),
  });
  if (orderId) {
    params.set("orderId", orderId);
  }
  const res = await apiFetch(
    `/api/v1/sale-report-imports/${encodeURIComponent(jobId)}/tier-diff-preview?${params.toString()}`,
    { schema: resultsEnvelope },
  );
  if (!res.data) {
    throw new ApiError(500, "Không tính được chênh lệch giá theo tier");
  }
  return res.data;
}

/**
 * GET /api/v1/sale-report-imports/{jobId}/reconciliation-results/export — tải CSV kết quả đối soát.
 * mismatchOnly = true → chỉ đơn chưa khớp. partner để lọc theo partner đang xem. from/to lọc theo
 * payment_date (YYYY-MM-DD) để KHỚP đúng bộ lọc ngày đang xem trên bảng.
 */
export async function exportReconciliationResultsCsv(
  jobId: string,
  opts: { mismatchOnly?: boolean; partner?: string; from?: string; to?: string } = {},
): Promise<DownloadResult> {
  const params = new URLSearchParams();
  if (opts.mismatchOnly) {
    params.set("mismatchOnly", "true");
  }
  if (opts.partner) {
    params.set("partner", opts.partner);
  }
  if (opts.from) {
    params.set("from", opts.from);
  }
  if (opts.to) {
    params.set("to", opts.to);
  }
  const qs = params.toString();
  return apiDownload(
    `/api/v1/sale-report-imports/${encodeURIComponent(jobId)}/reconciliation-results/export${
      qs ? `?${qs}` : ""
    }`,
  );
}

/** Khoảng lọc theo payment_date (YYYY-MM-DD). Rỗng = không lọc. */
export type SellerDateRange = { from?: string | undefined; to?: string | undefined };

function sellerDateQuery(range: SellerDateRange): string {
  const params = new URLSearchParams();
  if (range.from) {
    params.set("from", range.from);
  }
  if (range.to) {
    params.set("to", range.to);
  }
  const qs = params.toString();
  return qs ? `?${qs}` : "";
}

/**
 * GET /api/v1/sale-report-imports/{jobId}/seller-summaries — Báo cáo seller. Lọc theo payment_date
 * khi {@code range.from}/{@code range.to} có giá trị.
 */
export async function fetchSellerSummaries(
  jobId: string,
  range: SellerDateRange = {},
): Promise<SellerSummaryList> {
  const res = await apiFetch(
    `/api/v1/sale-report-imports/${encodeURIComponent(jobId)}/seller-summaries${sellerDateQuery(
      range,
    )}`,
    { schema: sellerSummaryEnvelope },
  );
  return res.data ?? [];
}

/**
 * GET /api/v1/sale-report-imports/{jobId}/seller-daily-summaries — Báo cáo seller theo ngày.
 * Lọc theo payment_date khi {@code range.from}/{@code range.to} có giá trị.
 */
export async function fetchSellerDailySummaries(
  jobId: string,
  range: SellerDateRange = {},
): Promise<SellerDailySummaryList> {
  const res = await apiFetch(
    `/api/v1/sale-report-imports/${encodeURIComponent(jobId)}/seller-daily-summaries${sellerDateQuery(
      range,
    )}`,
    { schema: sellerDailySummaryEnvelope },
  );
  return res.data ?? [];
}

/**
 * PUT /api/v1/sale-report-imports/{jobId}/seller-summaries/{sellerId}/note — Lưu ghi chú cho seller.
 */
export async function saveSellerNote(jobId: string, sellerId: string, note: string): Promise<void> {
  await apiFetch(
    `/api/v1/sale-report-imports/${encodeURIComponent(jobId)}/seller-summaries/${encodeURIComponent(
      sellerId,
    )}/note`,
    {
      method: "PUT",
      body: { note },
      schema: apiEnvelope(z.unknown()),
    },
  );
}

/** GET /api/v1/sale-report-imports/{jobId}/seller-summaries/export — Tải CSV báo cáo seller. */
export async function exportSellerSummariesCsv(
  jobId: string,
  range: SellerDateRange = {},
): Promise<DownloadResult> {
  return apiDownload(
    `/api/v1/sale-report-imports/${encodeURIComponent(jobId)}/seller-summaries/export${sellerDateQuery(
      range,
    )}`,
  );
}

/** GET /api/v1/sale-report-imports/{jobId}/seller-daily-summaries/export — Tải Excel báo cáo seller theo ngày. */
export async function exportSellerDailySummariesExcel(
  jobId: string,
  range: SellerDateRange = {},
): Promise<DownloadResult> {
  return apiDownload(
    `/api/v1/sale-report-imports/${encodeURIComponent(jobId)}/seller-daily-summaries/export${sellerDateQuery(
      range,
    )}`,
  );
}

/**
 * POST /api/v1/sale-report-imports/{jobId}/refunds — import file refund cho job (gom Refund quantity
 * + Amount refund vào báo cáo nhóm xưởng). Trả số dòng refund đã lưu.
 */
export async function importRefunds(jobId: string, file: File): Promise<number> {
  const formData = new FormData();
  formData.append("file", file);
  const res = await apiFetch(`/api/v1/sale-report-imports/${encodeURIComponent(jobId)}/refunds`, {
    method: "POST",
    body: formData,
    schema: countEnvelope,
    timeoutMs: 60_000,
  });
  return res.data ?? 0;
}

/**
 * POST /api/v1/sale-report-imports/{jobId}/remakes — import file "Order Remake List" (Order ID + Old
 * FF ID): loại package cũ bị remade khỏi đối soát của job (cộng dồn). Trả số package remade đã lưu.
 */
export async function importRemakes(jobId: string, file: File): Promise<number> {
  const formData = new FormData();
  formData.append("file", file);
  const res = await apiFetch(`/api/v1/sale-report-imports/${encodeURIComponent(jobId)}/remakes`, {
    method: "POST",
    body: formData,
    schema: countEnvelope,
    timeoutMs: 60_000,
  });
  return res.data ?? 0;
}

/**
 * POST /api/v1/sale-report-imports/{jobId}/reprice — đối soát LẠI PHẦN LỆCH theo bảng giá hiện tại
 * (sau khi bổ sung bảng giá còn thiếu). Chỉ đụng đơn chưa khớp & chưa sửa tay; giữ payment.
 */
export async function repriceWithCurrentPrices(jobId: string): Promise<RepriceSummary> {
  const res = await apiFetch(`/api/v1/sale-report-imports/${encodeURIComponent(jobId)}/reprice`, {
    method: "POST",
    schema: repriceEnvelope,
    timeoutMs: 120_000,
  });
  if (!res.data) {
    throw new ApiError(500, "Phản hồi đối soát lại theo bảng giá không có dữ liệu");
  }
  return res.data;
}

/** Khoảng payment_date (min–max, YYYY-MM-DD) của job; null khi job chưa có đơn có payment_date. */
export type PaymentDateRange = { min: string | null; max: string | null };

const paymentDateRangeEnvelope = apiEnvelope(
  z.object({ min: z.string().nullable(), max: z.string().nullable() }),
);

/**
 * GET /api/v1/sale-report-imports/{jobId}/payment-date-range — min/max payment_date của job (để đặt
 * tên file xuất báo cáo nhóm xưởng khi không lọc ngày).
 */
export async function fetchPaymentDateRange(jobId: string): Promise<PaymentDateRange> {
  const res = await apiFetch(
    `/api/v1/sale-report-imports/${encodeURIComponent(jobId)}/payment-date-range`,
    { schema: paymentDateRangeEnvelope },
  );
  return res.data ?? { min: null, max: null };
}

/** GET /api/v1/sale-report-imports/{jobId}/factory-summaries — Báo cáo xưởng. Lọc theo payment_date. */
export async function fetchFactorySummaries(
  jobId: string,
  range: SellerDateRange = {},
): Promise<FactorySummaryList> {
  const res = await apiFetch(
    `/api/v1/sale-report-imports/${encodeURIComponent(jobId)}/factory-summaries${sellerDateQuery(
      range,
    )}`,
    { schema: factorySummaryEnvelope },
  );
  return res.data ?? [];
}

/** GET /api/v1/sale-report-imports/{jobId}/check-detail — Báo cáo Check detail phân trang. Lọc theo payment_date, search, và CL. */
export async function fetchCheckDetail(
  jobId: string,
  page: number,
  size: number,
  range: SellerDateRange = {},
  search?: string,
  sellerIds?: string[],
  notes?: string[],
  sups?: string[],
  paymentDates?: string[],
  buyerPaidSelfs?: string[],
  buyerPaidActuals?: string[],
  cls?: string[],
  totalSelfWithFees?: string[],
  buyerPaidCmss?: string[],
  diffSelfCmss?: string[],
  scanlabels?: string[],
  discounts?: string[],
  sellerPaidReports?: string[],
): Promise<CheckDetailPage> {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  if (range.from) {
    params.set("from", range.from);
  }
  if (range.to) {
    params.set("to", range.to);
  }
  if (search) {
    params.set("search", search);
  }
  if (sellerIds && sellerIds.length > 0) {
    params.set("sellerIds", sellerIds.join(","));
  }
  if (notes && notes.length > 0) {
    params.set("notes", notes.join(","));
  }
  if (sups && sups.length > 0) {
    params.set("sups", sups.join(","));
  }
  if (paymentDates && paymentDates.length > 0) {
    params.set("paymentDates", paymentDates.join(","));
  }
  if (buyerPaidSelfs && buyerPaidSelfs.length > 0) {
    params.set("buyerPaidSelfs", buyerPaidSelfs.join(","));
  }
  if (buyerPaidActuals && buyerPaidActuals.length > 0) {
    params.set("buyerPaidActuals", buyerPaidActuals.join(","));
  }
  if (cls && cls.length > 0) {
    params.set("cls", cls.join(","));
  }
  if (totalSelfWithFees && totalSelfWithFees.length > 0) {
    params.set("totalSelfWithFees", totalSelfWithFees.join(","));
  }
  if (buyerPaidCmss && buyerPaidCmss.length > 0) {
    params.set("buyerPaidCmss", buyerPaidCmss.join(","));
  }
  if (diffSelfCmss && diffSelfCmss.length > 0) {
    params.set("diffSelfCmss", diffSelfCmss.join(","));
  }
  if (scanlabels && scanlabels.length > 0) {
    params.set("scanlabels", scanlabels.join(","));
  }
  if (discounts && discounts.length > 0) {
    params.set("discounts", discounts.join(","));
  }
  if (sellerPaidReports && sellerPaidReports.length > 0) {
     params.set("sellerPaidReports", sellerPaidReports.join(","));
  }
  const res = await apiFetch(
    `/api/v1/sale-report-imports/${encodeURIComponent(jobId)}/check-detail?${params.toString()}`,
    { schema: checkDetailEnvelope },
  );
  if (!res.data) {
    throw new ApiError(500, "Không lấy được dữ liệu Check detail");
  }
  return res.data;
}

/** PUT /api/v1/sale-report-imports/{jobId}/check-detail/{orderId}/note — Lưu ghi chú cho 1 order. */
export async function saveCheckDetailNote(
  jobId: string,
  orderId: string,
  note: string,
): Promise<void> {
  await apiFetch(
    `/api/v1/sale-report-imports/${encodeURIComponent(jobId)}/check-detail/${encodeURIComponent(
      orderId,
    )}/note`,
    { method: "PUT", body: { note }, schema: apiEnvelope(z.unknown()) },
  );
}

/** GET /api/v1/sale-report-imports/{jobId}/check-detail/export — Tải .xlsx báo cáo Check detail. */
export async function exportCheckDetailXlsx(
  jobId: string,
  range: SellerDateRange = {},
): Promise<DownloadResult> {
  return apiDownload(
    `/api/v1/sale-report-imports/${encodeURIComponent(jobId)}/check-detail/export${sellerDateQuery(
      range,
    )}`,
  );
}

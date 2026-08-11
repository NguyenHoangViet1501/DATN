import { z } from "zod";

/** Trạng thái job import giá vốn (khớp CostImportStatus ở BE). */
export type CostImportStatus = "PENDING" | "RUNNING" | "SUCCEEDED" | "FAILED";

/**
 * Loại lần import (khớp CostImportJobKind ở BE): kỳ đối soát giá vốn thường, hay kỳ invoice theo
 * tháng (chỉ giữ đơn có ngày duyệt trong tháng đã chọn + có nút "Fill hoá đơn").
 */
export const COST_IMPORT_KINDS = ["COST_RECON", "MONTHLY_INVOICE"] as const;
export type CostImportKind = (typeof COST_IMPORT_KINDS)[number];

export const costImportJobSchema = z
  .object({
    job_id: z.string().nullish(),
    status: z.string(),
    source_file: z.string().nullish(),
    rows_total: z.number(),
    rows_imported: z.number(),
    rows_skipped: z.number(),
    kind: z.enum(COST_IMPORT_KINDS).nullish(),
    // Chỉ có ở kỳ invoice theo tháng: tháng đã chọn (yyyy-MM-dd, ngày 01), số dòng bị loại vì ngày
    // tạo đơn ngoài tháng, và mốc lần cuối fill hoá đơn.
    invoice_month: z.string().nullish(),
    rows_out_of_month: z.number().default(0),
    invoice_filled_at: z.string().nullish(),
    error_message: z.string().nullish(),
    skipped_reasons: z.string().nullish(),
    workshop_total: z.number().nullish(),
    workshop_matched: z.number().nullish(),
    workshop_unmatched: z.number().nullish(),
    workshop_conflicts: z.string().nullish(),
    completed: z.boolean().default(false),
    completed_at: z.string().nullish(),
    created_at: z.string().nullish(),
    started_at: z.string().nullish(),
    finished_at: z.string().nullish(),
    status_counts: z.record(z.string(), z.number()).default({}),
  })
  .transform((j) => ({
    jobId: j.job_id ?? null,
    status: j.status as CostImportStatus,
    statusCounts: j.status_counts,
    sourceFile: j.source_file ?? null,
    rowsTotal: j.rows_total,
    rowsImported: j.rows_imported,
    rowsSkipped: j.rows_skipped,
    kind: (j.kind ?? "COST_RECON") as CostImportKind,
    invoiceMonth: j.invoice_month ?? null,
    rowsOutOfMonth: j.rows_out_of_month,
    invoiceFilledAt: j.invoice_filled_at ?? null,
    errorMessage: j.error_message ?? null,
    skippedReasons: j.skipped_reasons ?? null,
    workshopTotal: j.workshop_total ?? null,
    workshopMatched: j.workshop_matched ?? null,
    workshopUnmatched: j.workshop_unmatched ?? null,
    workshopConflicts: j.workshop_conflicts ?? null,
    completed: j.completed,
    completedAt: j.completed_at ?? null,
    createdAt: j.created_at ?? null,
    startedAt: j.started_at ?? null,
    finishedAt: j.finished_at ?? null,
  }));
export type CostImportJob = z.infer<typeof costImportJobSchema>;

/** Trang lịch sử import giá vốn (mỗi item = 1 job). */
export const costImportHistoryPageSchema = z
  .object({
    items: z.array(costImportJobSchema),
    page: z.number(),
    size: z.number(),
    total_elements: z.number(),
    total_pages: z.number(),
  })
  .transform((p) => ({
    items: p.items,
    page: p.page,
    size: p.size,
    totalElements: p.total_elements,
    totalPages: p.total_pages,
  }));
export type CostImportHistoryPage = z.infer<typeof costImportHistoryPageSchema>;

/** Trạng thái đối soát giá vốn 1 dòng (khớp ReconStatus ở BE). FE map sang nhãn tiếng Việt. */
export const COST_RECON_STATUSES = ["MATCHED", "MISMATCH", "NO_INFO"] as const;
export type CostReconStatus = (typeof COST_RECON_STATUSES)[number];

/**
 * 1 dòng đối soát giá vốn đã lưu. supCost/supShippingFee = số CMS (từ report); baseCost/shippingFee =
 * số xưởng (file template), kèm chênh lệch base/ship.
 */
const costRecordSchema = z
  .object({
    payment_date: z.string().nullish(),
    // Ngày đơn được duyệt (report D_ACCEPTED) — kỳ invoice theo tháng lọc theo cột này.
    accepted_date: z.string().nullish(),
    order_id: z.string().nullish(),
    package_id: z.string().nullish(),
    burger_sku: z.string().nullish(),
    sup_sku: z.string().nullish(),
    // Trạng thái đơn BÊN REPORT (cột STATE/Status) — khác recon_status là trạng thái đối soát.
    state: z.string().nullish(),
    // 5 cột lấy nguyên từ Sale report — chỉ hiển thị/xuất file, không vào phép tính đối soát.
    quantity: z.number().nullish(),
    side: z.number().nullish(),
    front: z.number().nullish(),
    back: z.number().nullish(),
    other_sides: z.number().nullish(),
    country: z.string().nullish(),
    shipping_method: z.string().nullish(),
    shipping_paid_by: z.string().nullish(),
    shipping_seq: z.string().nullish(),
    partner: z.string().nullish(),
    sup_cost: z.number().nullish(),
    sup_shipping_fee: z.number().nullish(),
    sup_label_cost: z.number().nullish(),
    sup_tax_cost: z.number().nullish(),
    base_cost: z.number().nullish(),
    shipping_fee: z.number().nullish(),
    label_fee: z.number().nullish(),
    tax_cost: z.number().nullish(),
    total_amount: z.number().nullish(),
    pkg_base_cms: z.number().nullish(),
    pkg_ship_cms: z.number().nullish(),
    pkg_label_cms: z.number().nullish(),
    pkg_tax_cms: z.number().nullish(),
    base_diff: z.number().nullish(),
    ship_diff: z.number().nullish(),
    label_diff: z.number().nullish(),
    tax_diff: z.number().nullish(),
    total_cms: z.number().nullish(),
    total_diff: z.number().nullish(),
    recon_status: z.enum(COST_RECON_STATUSES).nullish(),
    invoice_no: z.string().nullish(),
    note: z.string().nullish(),
  })
  .transform((r) => ({
    paymentDate: r.payment_date ?? null,
    acceptedDate: r.accepted_date ?? null,
    orderId: r.order_id ?? null,
    packageId: r.package_id ?? null,
    burgerSku: r.burger_sku ?? null,
    supSku: r.sup_sku ?? null,
    state: r.state ?? null,
    quantity: r.quantity ?? null,
    side: r.side ?? null,
    front: r.front ?? null,
    back: r.back ?? null,
    otherSides: r.other_sides ?? null,
    country: r.country ?? null,
    shippingMethod: r.shipping_method ?? null,
    shippingPaidBy: r.shipping_paid_by ?? null,
    shippingSeq: r.shipping_seq ?? null,
    partner: r.partner ?? null,
    supCost: r.sup_cost ?? null,
    supShippingFee: r.sup_shipping_fee ?? null,
    supLabelCost: r.sup_label_cost ?? null,
    supTaxCost: r.sup_tax_cost ?? null,
    baseCost: r.base_cost ?? null,
    shippingFee: r.shipping_fee ?? null,
    labelFee: r.label_fee ?? null,
    taxCost: r.tax_cost ?? null,
    totalAmount: r.total_amount ?? null,
    pkgBaseCms: r.pkg_base_cms ?? null,
    pkgShipCms: r.pkg_ship_cms ?? null,
    pkgLabelCms: r.pkg_label_cms ?? null,
    pkgTaxCms: r.pkg_tax_cms ?? null,
    baseDiff: r.base_diff ?? null,
    shipDiff: r.ship_diff ?? null,
    labelDiff: r.label_diff ?? null,
    taxDiff: r.tax_diff ?? null,
    totalCms: r.total_cms ?? null,
    totalDiff: r.total_diff ?? null,
    reconStatus: r.recon_status ?? "NO_INFO",
    invoiceNo: r.invoice_no ?? null,
    note: r.note ?? null,
  }));
export type CostRecord = z.infer<typeof costRecordSchema>;

/** Kết quả áp file xưởng: tổng dòng job, số khớp/không khớp, và danh sách cảnh báo trùng invoice. */
export const workshopApplyResultSchema = z
  .object({
    total: z.number(),
    matched: z.number(),
    unmatched: z.number(),
    conflicts: z.array(z.string()).nullish(),
  })
  .transform((r) => ({
    total: r.total,
    matched: r.matched,
    unmatched: r.unmatched,
    conflicts: r.conflicts ?? [],
  }));
export type WorkshopApplyResult = z.infer<typeof workshopApplyResultSchema>;

/**
 * Kết quả nút "Fill hoá đơn": số package của kỳ, số tìm được hoá đơn ở đối soát giá vốn đã hoàn
 * thành, số không tìm được, và cảnh báo package có nhiều số hoá đơn khác nhau.
 */
export const costInvoiceFillResultSchema = z
  .object({
    packages_total: z.number(),
    packages_filled: z.number(),
    packages_not_found: z.number(),
    // Package bị GỠ số của lần fill trước vì lần này không còn kỳ giá vốn hoàn thành nào làm nguồn.
    packages_cleared: z.number().default(0),
    conflicts: z.array(z.string()).nullish(),
  })
  .transform((r) => ({
    packagesTotal: r.packages_total,
    packagesFilled: r.packages_filled,
    packagesNotFound: r.packages_not_found,
    packagesCleared: r.packages_cleared,
    conflicts: r.conflicts ?? [],
  }));
export type CostInvoiceFillResult = z.infer<typeof costInvoiceFillResultSchema>;

/**
 * Một thẻ của tab "Tổng hợp invoice": tiền theo XƯỞNG của 1 số hoá đơn trong kỳ.
 *
 * `invoiceNo` rỗng = nhóm package chưa có số hoá đơn. `refunds` BE đã chuẩn hoá về số âm (hoặc 0) và
 * `amountDue = orderCharges + refunds`, nên FE chỉ hiển thị, không tự tính lại.
 */
export const costInvoiceSummarySchema = z
  .object({
    invoice_no: z.string().nullish(),
    package_count: z.number(),
    refund_package_count: z.number(),
    item_count: z.number(),
    item_charges: z.number(),
    shipping_fee: z.number(),
    label_fee: z.number(),
    tax_fee: z.number(),
    order_charges: z.number(),
    refunds: z.number(),
    amount_due: z.number(),
  })
  .transform((s) => ({
    invoiceNo: s.invoice_no ?? "",
    packageCount: s.package_count,
    refundPackageCount: s.refund_package_count,
    itemCount: s.item_count,
    itemCharges: s.item_charges,
    shippingFee: s.shipping_fee,
    labelFee: s.label_fee,
    taxFee: s.tax_fee,
    orderCharges: s.order_charges,
    refunds: s.refunds,
    amountDue: s.amount_due,
  }));
export type CostInvoiceSummary = z.infer<typeof costInvoiceSummarySchema>;

/**
 * Hàng TỔNG của bảng giá vốn — BE tính trên TOÀN BỘ dòng khớp bộ lọc (không phải trang đang xem).
 * Số rỗng → 0 để bảng luôn có số hiển thị.
 */
export const costRecordTotalsSchema = z
  .object({
    sup_cost: z.number().nullish(),
    pkg_base_cms: z.number().nullish(),
    base_cost: z.number().nullish(),
    base_diff: z.number().nullish(),
    sup_shipping_fee: z.number().nullish(),
    pkg_ship_cms: z.number().nullish(),
    shipping_fee: z.number().nullish(),
    ship_diff: z.number().nullish(),
    sup_label_cost: z.number().nullish(),
    pkg_label_cms: z.number().nullish(),
    label_fee: z.number().nullish(),
    label_diff: z.number().nullish(),
    sup_tax_cost: z.number().nullish(),
    pkg_tax_cms: z.number().nullish(),
    tax_cost: z.number().nullish(),
    tax_diff: z.number().nullish(),
    total_cms: z.number().nullish(),
    total_amount: z.number().nullish(),
    total_diff: z.number().nullish(),
  })
  .transform((t) => ({
    supCost: t.sup_cost ?? 0,
    pkgBaseCms: t.pkg_base_cms ?? 0,
    baseCost: t.base_cost ?? 0,
    baseDiff: t.base_diff ?? 0,
    supShippingFee: t.sup_shipping_fee ?? 0,
    pkgShipCms: t.pkg_ship_cms ?? 0,
    shippingFee: t.shipping_fee ?? 0,
    shipDiff: t.ship_diff ?? 0,
    supLabelCost: t.sup_label_cost ?? 0,
    pkgLabelCms: t.pkg_label_cms ?? 0,
    labelFee: t.label_fee ?? 0,
    labelDiff: t.label_diff ?? 0,
    supTaxCost: t.sup_tax_cost ?? 0,
    pkgTaxCms: t.pkg_tax_cms ?? 0,
    taxCost: t.tax_cost ?? 0,
    taxDiff: t.tax_diff ?? 0,
    totalCms: t.total_cms ?? 0,
    totalAmount: t.total_amount ?? 0,
    totalDiff: t.total_diff ?? 0,
  }));
export type CostRecordTotals = z.infer<typeof costRecordTotalsSchema>;

/** Trang dữ liệu giá vốn của 1 lần import. */
export const costRecordPageSchema = z
  .object({
    items: z.array(costRecordSchema),
    page: z.number(),
    size: z.number(),
    total_elements: z.number(),
    total_pages: z.number(),
    totals: costRecordTotalsSchema,
    // Các ghi chú khác nhau của CẢ KỲ (không theo bộ lọc hiện tại) — nguồn cho dropdown lọc cột
    // "Ghi chú"; lọc rồi vẫn bỏ lọc lại được vì danh sách không bị thu hẹp theo.
    all_notes: z.array(z.string()).nullish(),
  })
  .transform((p) => ({
    items: p.items,
    page: p.page,
    size: p.size,
    totalElements: p.total_elements,
    totalPages: p.total_pages,
    totals: p.totals,
    allNotes: p.all_notes ?? [],
  }));
export type CostRecordPage = z.infer<typeof costRecordPageSchema>;

/** Loại file được import bổ sung (khớp CostSupplementKind ở BE). */
export const COST_SUPPLEMENT_KINDS = ["REPORT", "WORKSHOP"] as const;
export type CostSupplementKind = (typeof COST_SUPPLEMENT_KINDS)[number];

/** Kiểu thay đổi của 1 dòng trong lần bổ sung. */
export const COST_SUPPLEMENT_CHANGE_TYPES = ["ADDED", "UPDATED"] as const;
export type CostSupplementChangeType = (typeof COST_SUPPLEMENT_CHANGE_TYPES)[number];

/**
 * 1 lần import bổ sung trong tab "Lịch sử bổ sung". `canRevoke` chỉ đúng với lần MỚI NHẤT chưa thu
 * hồi — thu hồi lần cũ hơn sẽ ghi đè mất giá của lần mới.
 */
export const costSupplementBatchSchema = z
  .object({
    batch_id: z.string(),
    kind: z.enum(COST_SUPPLEMENT_KINDS),
    source_file: z.string().nullish(),
    rows_added: z.number(),
    rows_updated: z.number(),
    revoked_at: z.string().nullish(),
    can_revoke: z.boolean().default(false),
    created_at: z.string().nullish(),
  })
  .transform((b) => ({
    batchId: b.batch_id,
    kind: b.kind,
    sourceFile: b.source_file ?? null,
    rowsAdded: b.rows_added,
    rowsUpdated: b.rows_updated,
    revokedAt: b.revoked_at ?? null,
    canRevoke: b.can_revoke,
    createdAt: b.created_at ?? null,
  }));
export type CostSupplementBatch = z.infer<typeof costSupplementBatchSchema>;

/**
 * 1 dòng đổi giá trong dropdown lịch sử. Ý nghĩa 5 cặp giá tuỳ `kind` của batch: REPORT là số CMS,
 * WORKSHOP là số xưởng. Không có cột chênh lệch — đây là nhật ký thay đổi.
 */
export const costSupplementDetailSchema = z
  .object({
    order_id: z.string().nullish(),
    package_id: z.string().nullish(),
    burger_sku: z.string().nullish(),
    sup_sku: z.string().nullish(),
    change_type: z.enum(COST_SUPPLEMENT_CHANGE_TYPES),
    old_base: z.number().nullish(),
    new_base: z.number().nullish(),
    old_ship: z.number().nullish(),
    new_ship: z.number().nullish(),
    old_label: z.number().nullish(),
    new_label: z.number().nullish(),
    old_tax: z.number().nullish(),
    new_tax: z.number().nullish(),
    old_total: z.number().nullish(),
    new_total: z.number().nullish(),
    old_shipping_paid_by: z.string().nullish(),
    new_shipping_paid_by: z.string().nullish(),
    recon_status_after: z.enum(COST_RECON_STATUSES).nullish(),
  })
  .transform((d) => ({
    orderId: d.order_id ?? null,
    packageId: d.package_id ?? null,
    burgerSku: d.burger_sku ?? null,
    supSku: d.sup_sku ?? null,
    changeType: d.change_type,
    oldBase: d.old_base ?? null,
    newBase: d.new_base ?? null,
    oldShip: d.old_ship ?? null,
    newShip: d.new_ship ?? null,
    oldLabel: d.old_label ?? null,
    newLabel: d.new_label ?? null,
    oldTax: d.old_tax ?? null,
    newTax: d.new_tax ?? null,
    oldTotal: d.old_total ?? null,
    newTotal: d.new_total ?? null,
    oldShippingPaidBy: d.old_shipping_paid_by ?? null,
    newShippingPaidBy: d.new_shipping_paid_by ?? null,
    reconStatusAfter: d.recon_status_after ?? null,
  }));
export type CostSupplementDetail = z.infer<typeof costSupplementDetailSchema>;

/** Trang chi tiết của 1 lần bổ sung. */
export const costSupplementDetailPageSchema = z
  .object({
    items: z.array(costSupplementDetailSchema),
    page: z.number(),
    size: z.number(),
    total_elements: z.number(),
    total_pages: z.number(),
  })
  .transform((p) => ({
    items: p.items,
    page: p.page,
    size: p.size,
    totalElements: p.total_elements,
    totalPages: p.total_pages,
  }));
export type CostSupplementDetailPage = z.infer<typeof costSupplementDetailPageSchema>;

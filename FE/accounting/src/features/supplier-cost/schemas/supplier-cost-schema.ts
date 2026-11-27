import { z } from "zod";

/** Trạng thái 1 lần đối soát giá vốn tự tính (khớp CostImportStatus ở BE). */
export type SupplierCostJobStatus = "PENDING" | "RUNNING" | "SUCCEEDED" | "FAILED";

/** Trạng thái đối soát của 1 package (khớp SupplierReconStatus ở BE). */
export type SupplierReconStatus = "MATCHED" | "MISMATCH" | "NO_INFO" | "MISSING_PRICE";

export const supplierCostJobSchema = z
  .object({
    job_id: z.string().nullish(),
    status: z.string(),
    source_file: z.string().nullish(),
    workshop_file: z.string().nullish(),
    rows_total: z.number(),
    rows_imported: z.number(),
    rows_skipped: z.number(),
    lines_missing_price: z.number(),
    packages_total: z.number(),
    packages_matched: z.number(),
    packages_mismatch: z.number(),
    packages_missing_price: z.number(),
    error_message: z.string().nullish(),
    completed: z.boolean().nullish(),
    completed_at: z.string().nullish(),
    workshop_matched: z.number().nullish(),
    workshop_unmatched: z.number().nullish(),
    workshop_conflicts: z.string().nullish(),
    workshop_applied_at: z.string().nullish(),
    created_at: z.string().nullish(),
    started_at: z.string().nullish(),
    finished_at: z.string().nullish(),
  })
  .transform((j) => ({
    jobId: j.job_id ?? null,
    status: j.status as SupplierCostJobStatus,
    sourceFile: j.source_file ?? null,
    workshopFile: j.workshop_file ?? null,
    rowsTotal: j.rows_total,
    rowsImported: j.rows_imported,
    rowsSkipped: j.rows_skipped,
    linesMissingPrice: j.lines_missing_price,
    packagesTotal: j.packages_total,
    packagesMatched: j.packages_matched,
    packagesMismatch: j.packages_mismatch,
    packagesMissingPrice: j.packages_missing_price,
    errorMessage: j.error_message ?? null,
    completed: j.completed ?? false,
    completedAt: j.completed_at ?? null,
    workshopMatched: j.workshop_matched ?? null,
    workshopUnmatched: j.workshop_unmatched ?? null,
    workshopConflicts: j.workshop_conflicts ?? null,
    workshopAppliedAt: j.workshop_applied_at ?? null,
    createdAt: j.created_at ?? null,
    startedAt: j.started_at ?? null,
    finishedAt: j.finished_at ?? null,
  }));
export type SupplierCostJob = z.infer<typeof supplierCostJobSchema>;

export const supplierCostJobPageSchema = z
  .object({
    items: z.array(supplierCostJobSchema),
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
export type SupplierCostJobPage = z.infer<typeof supplierCostJobPageSchema>;

/** 1 dòng đối soát: số tự tính + số xưởng (theo package) + chênh lệch. */
const supplierCostRecordSchema = z
  .object({
    id: z.number().nullish(),
    order_id: z.string().nullish(),
    package_id: z.string().nullish(),
    sku: z.string().nullish(),
    ff_sku: z.string().nullish(),
    state: z.string().nullish(),
    workshop_tag: z.string().nullish(),
    qty: z.number().nullish(),
    side_front: z.number().nullish(),
    side_back: z.number().nullish(),
    side_other: z.number().nullish(),
    accepted_date: z.string().nullish(),
    svc_priority: z.boolean().nullish(),
    svc_label: z.boolean().nullish(),
    svc_proactive: z.boolean().nullish(),
    country: z.string().nullish(),
    shipping_method: z.string().nullish(),
    payment_date: z.string().nullish(),
    self_base: z.number().nullish(),
    self_print: z.number().nullish(),
    self_priority: z.number().nullish(),
    self_ship: z.number().nullish(),
    self_label: z.number().nullish(),
    self_tax: z.number().nullish(),
    self_total: z.number().nullish(),
    priced: z.boolean().nullish(),
    missing_reason: z.string().nullish(),
    partner: z.string().nullish(),
    base_cost: z.number().nullish(),
    shipping_fee: z.number().nullish(),
    label_fee: z.number().nullish(),
    tax_cost: z.number().nullish(),
    total_amount: z.number().nullish(),
    invoice_no: z.string().nullish(),
    pkg_self_base: z.number().nullish(),
    pkg_self_ship: z.number().nullish(),
    pkg_self_label: z.number().nullish(),
    pkg_self_tax: z.number().nullish(),
    pkg_self_total: z.number().nullish(),
    base_diff: z.number().nullish(),
    ship_diff: z.number().nullish(),
    label_diff: z.number().nullish(),
    tax_diff: z.number().nullish(),
    total_diff: z.number().nullish(),
    recon_status: z.string().nullish(),
    paid_and_refunded: z.boolean().nullish(),
    refund_total_amount: z.number().nullish(),
    note: z.string().nullish(),
  })
  .transform((r) => ({
    id: r.id ?? null,
    orderId: r.order_id ?? "",
    packageId: r.package_id ?? "",
    sku: r.sku ?? "",
    ffSku: r.ff_sku ?? null,
    state: r.state ?? null,
    workshopTag: r.workshop_tag ?? null,
    qty: r.qty ?? 0,
    sideFront: r.side_front ?? 0,
    sideBack: r.side_back ?? 0,
    sideOther: r.side_other ?? 0,
    acceptedDate: r.accepted_date ?? null,
    svcPriority: r.svc_priority ?? false,
    svcLabel: r.svc_label ?? false,
    svcProactive: r.svc_proactive ?? false,
    country: r.country ?? null,
    shippingMethod: r.shipping_method ?? null,
    paymentDate: r.payment_date ?? null,
    selfBase: r.self_base ?? null,
    selfPrint: r.self_print ?? null,
    selfPriority: r.self_priority ?? null,
    selfShip: r.self_ship ?? null,
    selfLabel: r.self_label ?? null,
    selfTax: r.self_tax ?? null,
    selfTotal: r.self_total ?? null,
    priced: r.priced ?? false,
    missingReason: r.missing_reason ?? null,
    partner: r.partner ?? null,
    baseCost: r.base_cost ?? null,
    shippingFee: r.shipping_fee ?? null,
    labelFee: r.label_fee ?? null,
    taxCost: r.tax_cost ?? null,
    totalAmount: r.total_amount ?? null,
    invoiceNo: r.invoice_no ?? null,
    pkgSelfBase: r.pkg_self_base ?? null,
    pkgSelfShip: r.pkg_self_ship ?? null,
    pkgSelfLabel: r.pkg_self_label ?? null,
    pkgSelfTax: r.pkg_self_tax ?? null,
    pkgSelfTotal: r.pkg_self_total ?? null,
    baseDiff: r.base_diff ?? null,
    shipDiff: r.ship_diff ?? null,
    labelDiff: r.label_diff ?? null,
    taxDiff: r.tax_diff ?? null,
    totalDiff: r.total_diff ?? null,
    reconStatus: (r.recon_status ?? "NO_INFO") as SupplierReconStatus,
    paidAndRefunded: r.paid_and_refunded ?? false,
    refundTotalAmount: r.refund_total_amount ?? null,
    note: r.note ?? "",
  }));
export type SupplierCostRecord = z.infer<typeof supplierCostRecordSchema>;

/** Hàng TỔNG của bảng (tính trên toàn bộ dòng khớp bộ lọc, không chỉ trang đang xem). */
const supplierCostTotalsSchema = z
  .object({
    self_base: z.number().nullish(),
    self_ship: z.number().nullish(),
    self_label: z.number().nullish(),
    self_tax: z.number().nullish(),
    pkg_self_base: z.number().nullish(),
    pkg_self_ship: z.number().nullish(),
    pkg_self_label: z.number().nullish(),
    pkg_self_tax: z.number().nullish(),
    pkg_self_total: z.number().nullish(),
    base_cost: z.number().nullish(),
    shipping_fee: z.number().nullish(),
    label_fee: z.number().nullish(),
    tax_cost: z.number().nullish(),
    total_amount: z.number().nullish(),
    base_diff: z.number().nullish(),
    ship_diff: z.number().nullish(),
    label_diff: z.number().nullish(),
    tax_diff: z.number().nullish(),
    total_diff: z.number().nullish(),
  })
  .transform((t) => ({
    selfBase: t.self_base ?? 0,
    selfShip: t.self_ship ?? 0,
    selfLabel: t.self_label ?? 0,
    selfTax: t.self_tax ?? 0,
    pkgSelfBase: t.pkg_self_base ?? 0,
    pkgSelfShip: t.pkg_self_ship ?? 0,
    pkgSelfLabel: t.pkg_self_label ?? 0,
    pkgSelfTax: t.pkg_self_tax ?? 0,
    pkgSelfTotal: t.pkg_self_total ?? 0,
    baseCost: t.base_cost ?? 0,
    shippingFee: t.shipping_fee ?? 0,
    labelFee: t.label_fee ?? 0,
    taxCost: t.tax_cost ?? 0,
    totalAmount: t.total_amount ?? 0,
    baseDiff: t.base_diff ?? 0,
    shipDiff: t.ship_diff ?? 0,
    labelDiff: t.label_diff ?? 0,
    taxDiff: t.tax_diff ?? 0,
    totalDiff: t.total_diff ?? 0,
  }));
export type SupplierCostTotals = z.infer<typeof supplierCostTotalsSchema>;

export const supplierCostRecordPageSchema = z
  .object({
    items: z.array(supplierCostRecordSchema),
    totals: supplierCostTotalsSchema.nullish(),
    page: z.number(),
    size: z.number(),
    total_elements: z.number(),
    total_pages: z.number(),
    /** Giá trị "Chênh lệch tổng" để dựng dropdown lọc — tính trên toàn bộ dòng khớp bộ lọc khác. */
    all_total_diffs: z.array(z.number()).nullish(),
    /** Giá trị "Ghi chú" để dựng dropdown lọc (dòng chưa có ghi chú mang nhãn riêng). */
    all_notes: z.array(z.string()).nullish(),
    /** Các NGÀY thanh toán (yyyy-MM-dd) để dựng dropdown lọc của cột Payment date. */
    all_payment_dates: z.array(z.string()).nullish(),
    /** Các XƯỞNG để dựng dropdown lọc của cột Partner (dòng chưa rõ xưởng mang nhãn riêng). */
    all_partners: z.array(z.string()).nullish(),
  })
  .transform((p) => ({
    items: p.items,
    totals: p.totals ?? null,
    page: p.page,
    size: p.size,
    totalElements: p.total_elements,
    totalPages: p.total_pages,
    allTotalDiffs: p.all_total_diffs ?? [],
    allNotes: p.all_notes ?? [],
    allPaymentDates: p.all_payment_dates ?? [],
    allPartners: p.all_partners ?? [],
  }));
export type SupplierCostRecordPage = z.infer<typeof supplierCostRecordPageSchema>;

/** Một ĐỢT bảng giá trả sup của xưởng — lựa chọn cho "đối soát lại theo bảng giá ngày …". */
export const supplierCostPriceWindowSchema = z
  .object({
    apply_from: z.string(),
    apply_to: z.string().nullish(),
    source_file: z.string().nullish(),
    row_count: z.number().nullish(),
  })
  .transform((w) => ({
    applyFrom: w.apply_from,
    applyTo: w.apply_to ?? null,
    sourceFile: w.source_file ?? null,
    rowCount: w.row_count ?? 0,
  }));
export type SupplierCostPriceWindow = z.infer<typeof supplierCostPriceWindowSchema>;

/** Kết quả tính lại theo đợt giá đã chọn. */
export const supplierCostWindowRecalcSchema = z
  .object({
    packages: z.number(),
    lines: z.number(),
    still_missing_price: z.number().nullish(),
    matched_packages: z.number().nullish(),
    guessed_tax_flag_lines: z.number().nullish(),
  })
  .transform((r) => ({
    packages: r.packages,
    lines: r.lines,
    stillMissingPrice: r.still_missing_price ?? 0,
    matchedPackages: r.matched_packages ?? 0,
    guessedTaxFlagLines: r.guessed_tax_flag_lines ?? 0,
  }));
export type SupplierCostWindowRecalc = z.infer<typeof supplierCostWindowRecalcSchema>;

/** Kết quả áp file invoice xưởng. */
export const workshopApplyResultSchema = z
  .object({
    total: z.number(),
    matched: z.number(),
    unmatched: z.number(),
    conflicts: z.array(z.string()).default([]),
  })
  .transform((r) => ({
    total: r.total,
    matched: r.matched,
    unmatched: r.unmatched,
    conflicts: r.conflicts,
  }));
export type WorkshopApplyResult = z.infer<typeof workshopApplyResultSchema>;

/**
 * Loại thao tác được ghi lịch sử của 1 lần đối soát (khớp CostSupplementKind ở BE): 2 loại nạp
 * file + lượt đối soát lại theo một đợt bảng giá.
 */
export const SUPPLIER_SUPPLEMENT_KINDS = ["REPORT", "WORKSHOP", "PRICE_WINDOW"] as const;
export type SupplierSupplementKind = (typeof SUPPLIER_SUPPLEMENT_KINDS)[number];

/** Kiểu thay đổi của 1 dòng trong lần bổ sung. */
export const SUPPLIER_SUPPLEMENT_CHANGE_TYPES = ["ADDED", "UPDATED"] as const;
export type SupplierSupplementChangeType = (typeof SUPPLIER_SUPPLEMENT_CHANGE_TYPES)[number];

const SUPPLIER_RECON_STATUSES = ["MATCHED", "MISMATCH", "NO_INFO", "MISSING_PRICE"] as const;

/**
 * 1 lần import bổ sung trong tab "Lịch sử bổ sung". `canRevoke` chỉ đúng với lần MỚI NHẤT chưa thu
 * hồi — thu hồi lần cũ hơn sẽ ghi đè mất số của lần mới.
 */
export const supplierSupplementBatchSchema = z
  .object({
    batch_id: z.string(),
    kind: z.enum(SUPPLIER_SUPPLEMENT_KINDS),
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
export type SupplierSupplementBatch = z.infer<typeof supplierSupplementBatchSchema>;

/**
 * 1 dòng của lần bổ sung. WORKSHOP có đủ 5 cặp số cũ/mới (số xưởng); REPORT là dòng MỚI thêm nên 5
 * cặp đều null — tiền do hệ thống tự tính, không có "số cũ" để so.
 */
export const supplierSupplementDetailSchema = z
  .object({
    order_id: z.string().nullish(),
    package_id: z.string().nullish(),
    burger_sku: z.string().nullish(),
    sup_sku: z.string().nullish(),
    change_type: z.enum(SUPPLIER_SUPPLEMENT_CHANGE_TYPES),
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
    recon_status_after: z.enum(SUPPLIER_RECON_STATUSES).nullish(),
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
    reconStatusAfter: d.recon_status_after ?? null,
  }));
export type SupplierSupplementDetail = z.infer<typeof supplierSupplementDetailSchema>;

/** Trang chi tiết của 1 lần bổ sung. */
export const supplierSupplementDetailPageSchema = z
  .object({
    items: z.array(supplierSupplementDetailSchema),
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
export type SupplierSupplementDetailPage = z.infer<typeof supplierSupplementDetailPageSchema>;

/**
 * Một thẻ của tab "Tổng hợp invoice": tiền theo XƯỞNG của 1 số hoá đơn trong lần đối soát.
 *
 * `invoiceNo` rỗng = nhóm package chưa có số hoá đơn. `refunds` BE đã chuẩn hoá về số âm (hoặc 0) và
 * `amountDue = orderCharges + refunds`, nên FE chỉ hiển thị, không tự tính lại.
 */
export const supplierCostInvoiceSummarySchema = z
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
export type SupplierCostInvoiceSummary = z.infer<typeof supplierCostInvoiceSummarySchema>;

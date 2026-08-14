import z from "zod";

/**
 * 1 dòng thuế suất EU (§2.9 validate Zod). Wire snake_case → camelCase. {@code rate} là phân số
 * (0.2 = 20%) — UI tự nhân 100 để hiển thị %.
 */
export const euTaxRateSchema = z
  .object({
    code: z.string(),
    country_name: z.string(),
    rate: z.number(),
  })
  .transform((r) => ({
    code: r.code,
    countryName: r.country_name,
    rate: r.rate,
  }));
export type EuTaxRate = z.infer<typeof euTaxRateSchema>;

export const euTaxRateListSchema = z.array(euTaxRateSchema);

/** 1 dòng thuế suất US theo bang. {@code rate} là phân số (0.0875 = 8.75%). */
export const usTaxRateSchema = z
  .object({
    code: z.string(),
    state_name: z.string(),
    rate: z.number(),
  })
  .transform((r) => ({
    code: r.code,
    stateName: r.state_name,
    rate: r.rate,
  }));
export type UsTaxRate = z.infer<typeof usTaxRateSchema>;

export const usTaxRateListSchema = z.array(usTaxRateSchema);

/**
 * 1 seller được miễn thuế VAT (nguồn Oracle TB_USER_VAT_NUMBERS). Wire snake_case → camelCase.
 * {@code sourceCreated}/{@code sourceUpdated} là ngày ISO (yyyy-MM-dd) hoặc null.
 */
export const vatExemptSellerSchema = z
  .object({
    id: z.string(),
    user_id: z.string(),
    // BE cấu hình non_null → key null bị BỎ khỏi JSON, nên field nullable phải .nullish()
    // (chấp nhận cả null lẫn key thiếu); transform chuẩn hóa undefined → null.
    vat_number: z.string().nullish(),
    country_code: z.string().nullish(),
    company: z.string().nullish(),
    valid: z.boolean(),
    state: z.string(),
    source_created: z.string().nullish(),
    source_updated: z.string().nullish(),
  })
  .transform((s) => ({
    id: s.id,
    userId: s.user_id,
    vatNumber: s.vat_number ?? null,
    countryCode: s.country_code ?? null,
    company: s.company ?? null,
    valid: s.valid,
    state: s.state,
    sourceCreated: s.source_created ?? null,
    sourceUpdated: s.source_updated ?? null,
  }));
export type VatExemptSeller = z.infer<typeof vatExemptSellerSchema>;

export const vatExemptSellerListSchema = z.array(vatExemptSellerSchema);

/** Kết quả đồng bộ seller miễn VAT từ Oracle (total dòng; thêm/cập nhật approved; xoá mềm cũ). */
export const vatExemptSyncResultSchema = z.object({
  total: z.number(),
  inserted: z.number(),
  updated: z.number(),
  deleted: z.number(),
});
export type VatExemptSyncResult = z.infer<typeof vatExemptSyncResultSchema>;

/** Xem trước đồng bộ Oracle: số sẽ thêm/cập nhật/xoá + danh sách dòng Oracle (cùng shape seller). */
export const vatExemptPreviewSchema = z
  .object({
    total: z.number(),
    will_insert: z.number(),
    will_update: z.number(),
    will_delete: z.number(),
    truncated: z.boolean(),
    rows: vatExemptSellerListSchema,
  })
  .transform((p) => ({
    total: p.total,
    willInsert: p.will_insert,
    willUpdate: p.will_update,
    willDelete: p.will_delete,
    truncated: p.truncated,
    rows: p.rows,
  }));
export type VatExemptPreview = z.infer<typeof vatExemptPreviewSchema>;

/** Form thêm seller thủ công (§2.13). Chỉ user_id bắt buộc; field khác tuỳ chọn. */
export const createVatExemptSellerSchema = z.object({
  userId: z.string().trim().min(1, "Bắt buộc nhập User ID").max(32),
  vatNumber: z.string().trim().max(32).optional(),
  countryCode: z.string().trim().max(2).optional(),
  company: z.string().trim().max(255).optional(),
});
export type CreateVatExemptSellerInput = z.infer<typeof createVatExemptSellerSchema>;

export const importTaxRowSchema = z
  .object({
    size: z.string().nullish(),
    color: z.string().nullish(),
    location_name: z.string().nullish(),
    location_id: z.string().nullish(),
    sku: z.string().nullish(),
    tax_us: z.number().nullish(),
    tax_eu: z.number().nullish(),
    tax_ww: z.number().nullish(),
    id: z.number().nullish(),
  })
  .transform((r) => ({
    size: r.size ?? null,
    color: r.color ?? null,
    locationName: r.location_name ?? null,
    locationId: r.location_id ?? null,
    sku: r.sku ?? null,
    taxUs: r.tax_us ?? null,
    taxEu: r.tax_eu ?? null,
    taxWw: r.tax_ww ?? null,
    id: r.id ?? null,
  }));
export type ImportTaxRow = z.infer<typeof importTaxRowSchema>;

export const importTaxRowListSchema = z.array(importTaxRowSchema);

export const importTaxProductGroupSchema = z
  .object({
    shortcode: z.string(),
    product_name: z.string(),
    category: z.string().nullish(),
    rows: z.array(importTaxRowSchema),
  })
  .transform((g) => ({
    shortcode: g.shortcode,
    productName: g.product_name,
    category: g.category ?? null,
    rows: g.rows,
  }));
export type ImportTaxProductGroup = z.infer<typeof importTaxProductGroupSchema>;

export const importTaxCatalogPageSchema = z
  .object({
    items: z.array(importTaxProductGroupSchema),
    total_elements: z.number(),
    total_pages: z.number(),
  })
  .transform((p) => ({
    items: p.items,
    totalElements: p.total_elements,
    totalPages: p.total_pages,
  }));
export type ImportTaxCatalogPage = z.infer<typeof importTaxCatalogPageSchema>;

export const importTaxSummarySchema = z
  .object({
    job_id: z.string().nullish(),
    total_rows: z.number(),
    priced_rows: z.number(),
    created_rows: z.number(),
    skipped_rows: z.number(),
    details: z.array(z.string()),
  })
  .transform((s) => ({
    jobId: s.job_id ?? null,
    totalRows: s.total_rows,
    pricedRows: s.priced_rows,
    createdRows: s.created_rows,
    skippedRows: s.skipped_rows,
    details: s.details,
  }));
export type ImportTaxSummary = z.infer<typeof importTaxSummarySchema>;

/** Trạng thái job import thuế (khớp ImportTaxJobStatus ở BE). */
export type ImportTaxJobStatus = "PENDING" | "RUNNING" | "SUCCEEDED" | "FAILED";

/** 1 mục chi tiết job import thuế (base chưa có trên DB hoặc dòng bị bỏ). */
const importTaxJobDetailSchema = z
  .object({
    type: z.string(),
    shortcode: z.string().nullish(),
    product_name: z.string().nullish(),
    size_name: z.string().nullish(),
    color_name: z.string().nullish(),
    location_id: z.string().nullish(),
    sku: z.string().nullish(),
    variant_id: z.string().nullish(),
    row_number: z.number().nullish(),
    reason: z.string().nullish(),
  })
  .transform((d) => ({
    type: d.type,
    shortcode: d.shortcode,
    productName: d.product_name,
    sizeName: d.size_name,
    colorName: d.color_name,
    locationId: d.location_id,
    sku: d.sku,
    variantId: d.variant_id,
    rowNumber: d.row_number,
    reason: d.reason,
  }));
export type ImportTaxJobDetail = z.infer<typeof importTaxJobDetailSchema>;

export const importTaxJobSchema = z
  .object({
    job_id: z.string().nullish(),
    status: z.string(),
    source_file: z.string().nullish(),
    calc_type: z.string().nullish(),
    apply_from: z.string().nullish(),
    apply_to: z.string().nullish(),
    revoked_at: z.string().nullish(),
    rows_total: z.number(),
    variants_priced: z.number(),
    variants_created: z.number(),
    products_not_found: z.number(),
    rows_skipped: z.number(),
    error_message: z.string().nullish(),
    created_at: z.string().nullish(),
    started_at: z.string().nullish(),
    finished_at: z.string().nullish(),
    details: z.array(importTaxJobDetailSchema).default([]),
  })
  .transform((j) => ({
    jobId: j.job_id ?? null,
    status: j.status as ImportTaxJobStatus,
    sourceFile: j.source_file ?? null,
    calcType: j.calc_type ?? null,
    applyFrom: j.apply_from ?? null,
    applyTo: j.apply_to ?? null,
    revokedAt: j.revoked_at ?? null,
    rowsTotal: j.rows_total,
    variantsPriced: j.variants_priced,
    variantsCreated: j.variants_created,
    productsNotFound: j.products_not_found,
    rowsSkipped: j.rows_skipped,
    errorMessage: j.error_message ?? null,
    createdAt: j.created_at ?? null,
    startedAt: j.started_at ?? null,
    finishedAt: j.finished_at ?? null,
    details: j.details,
  }));
export type ImportTaxJob = z.infer<typeof importTaxJobSchema>;

/** Trang lịch sử import thuế (§1.16 list shape): mỗi item là 1 job, KHÔNG kèm details. */
export const importTaxJobPageSchema = z
  .object({
    items: z.array(importTaxJobSchema),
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
export type ImportTaxJobPage = z.infer<typeof importTaxJobPageSchema>;

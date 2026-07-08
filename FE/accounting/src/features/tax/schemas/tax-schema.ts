import { z } from "zod";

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

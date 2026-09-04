import { z } from "zod";

/** 1 dòng bảng ship theo cân: một nước × một nhóm sản phẩm, giá theo từng bậc. */
const shipWeightRowSchema = z
  .object({
    country_label: z.string().nullish(),
    dest_country: z.string(),
    product_label: z.string().nullish(),
    product_group: z.string(),
    // Khoá = trần cân dạng chuỗi ("249"). Bậc xưởng không nhận thì KHÔNG có khoá → ô để trống.
    prices: z.record(z.string(), z.number()),
  })
  .transform((r) => ({
    countryLabel: r.country_label,
    destCountry: r.dest_country,
    productLabel: r.product_label,
    productGroup: r.product_group,
    prices: r.prices,
  }));

export const shipWeightTableSchema = z
  .object({
    workshop_key: z.string(),
    apply_from: z.string().nullish(),
    apply_to: z.string().nullish(),
    weight_caps: z.array(z.number()),
    rows: z.array(shipWeightRowSchema),
  })
  .transform((t) => ({
    workshopKey: t.workshop_key,
    applyFrom: t.apply_from,
    applyTo: t.apply_to,
    weightCaps: t.weight_caps,
    rows: t.rows,
  }));

export const shipWeightWorkshopListSchema = z.array(
  z
    .object({
      workshop_key: z.string(),
      windows: z.number(),
      latest_apply_from: z.string().nullish(),
    })
    .transform((w) => ({
      workshopKey: w.workshop_key,
      windows: w.windows,
      latestApplyFrom: w.latest_apply_from,
    })),
);

export const shipWeightImportSchema = z
  .object({
    batch_id: z.string(),
    workshop_key: z.string(),
    source_file: z.string().nullish(),
    apply_from: z.string().nullish(),
    apply_to: z.string().nullish(),
    rows: z.number(),
    prices: z.number(),
    deactivated: z.number(),
  })
  .transform((r) => ({
    batchId: r.batch_id,
    workshopKey: r.workshop_key,
    sourceFile: r.source_file,
    applyFrom: r.apply_from,
    applyTo: r.apply_to,
    rows: r.rows,
    prices: r.prices,
    deactivated: r.deactivated,
  }));

/** 1 dòng lịch sử import; revokedAt != null = đã thu hồi. */
const shipImportJobSchema = z
  .object({
    id: z.string(),
    workshop_key: z.string(),
    source_file: z.string().nullish(),
    apply_from: z.string().nullish(),
    apply_to: z.string().nullish(),
    country_rows: z.number(),
    price_rows: z.number(),
    replaced_rows: z.number(),
    revoked_at: z.string().nullish(),
    created_at: z.string().nullish(),
  })
  .transform((j) => ({
    id: j.id,
    workshopKey: j.workshop_key,
    sourceFile: j.source_file,
    applyFrom: j.apply_from,
    applyTo: j.apply_to,
    countryRows: j.country_rows,
    priceRows: j.price_rows,
    replacedRows: j.replaced_rows,
    revokedAt: j.revoked_at,
    createdAt: j.created_at,
  }));

export const shipImportJobResponseSchema = shipImportJobSchema;

export const shipImportHistorySchema = z
  .object({
    items: z.array(shipImportJobSchema),
    page: z.number(),
    size: z.number(),
    total_elements: z.number(),
    total_pages: z.number(),
  })
  .transform((h) => ({
    items: h.items,
    page: h.page,
    size: h.size,
    totalElements: h.total_elements,
    totalPages: h.total_pages,
  }));

export type ShipImportJob = z.infer<typeof shipImportJobSchema>;
export type ShipImportHistory = z.infer<typeof shipImportHistorySchema>;
export type ShipWeightTable = z.infer<typeof shipWeightTableSchema>;
export type ShipWeightRow = ShipWeightTable["rows"][number];
export type ShipWeightWorkshop = z.infer<typeof shipWeightWorkshopListSchema>[number];
export type ShipWeightImportResult = z.infer<typeof shipWeightImportSchema>;

import { z } from "zod";

/** 1 dòng kết quả query Oracle để xem trước (khớp OracleProductRowResponse ở BE). */
export const oracleProductRowSchema = z
  .object({
    location_id: z.string().nullish(),
    location_name: z.string().nullish(),
    location_tag: z.string().nullish(),
    variant_id: z.string().nullish(),
    sku: z.string().nullish(),
    shortcode: z.string().nullish(),
    color: z.string().nullish(),
    size: z.string().nullish(),
    product_name: z.string().nullish(),
    category_name: z.string().nullish(),
  })
  .transform((r) => ({
    locationId: r.location_id ?? null,
    locationName: r.location_name ?? null,
    locationTag: r.location_tag ?? null,
    variantId: r.variant_id ?? null,
    sku: r.sku ?? null,
    shortcode: r.shortcode ?? null,
    color: r.color ?? null,
    size: r.size ?? null,
    productName: r.product_name ?? null,
    categoryName: r.category_name ?? null,
  }));
export type OracleProductRow = z.infer<typeof oracleProductRowSchema>;

/** Kết quả xem trước query Oracle (khớp OracleProductPreviewResponse ở BE). */
export const oracleProductPreviewSchema = z
  .object({
    total: z.number(),
    skipped: z.number(),
    truncated: z.boolean(),
    rows: z.array(oracleProductRowSchema),
  })
  .transform((p) => ({
    total: p.total,
    skipped: p.skipped,
    truncated: p.truncated,
    rows: p.rows,
  }));
export type OracleProductPreview = z.infer<typeof oracleProductPreviewSchema>;

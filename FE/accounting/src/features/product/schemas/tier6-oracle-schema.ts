import { z } from "zod";

/** Phân loại 1 dòng khi đối chiếu giá tier 6 (khớp enum Tier6DiffAction ở BE). */
export const TIER6_DIFF_ACTIONS = ["CHANGED", "ADDED", "SKU_NOT_FOUND"] as const;
export type Tier6DiffAction = (typeof TIER6_DIFF_ACTIONS)[number];

/** 1 dòng chênh lệch giá tier 6 (khớp Tier6DiffRowResponse ở BE). */
export const tier6DiffRowSchema = z
  .object({
    action: z.enum(TIER6_DIFF_ACTIONS),
    sku: z.string(),
    variant_id: z.string().nullish(),
    shortcode: z.string().nullish(),
    product_name: z.string().nullish(),
    size_name: z.string().nullish(),
    color_name: z.string().nullish(),
    location_tag: z.string().nullish(),
    old_price: z.number().nullish(),
    new_price: z.number(),
  })
  .transform((r) => ({
    action: r.action,
    sku: r.sku,
    variantId: r.variant_id ?? null,
    shortcode: r.shortcode ?? null,
    productName: r.product_name ?? null,
    sizeName: r.size_name ?? null,
    colorName: r.color_name ?? null,
    locationTag: r.location_tag ?? null,
    oldPrice: r.old_price ?? null,
    newPrice: r.new_price,
  }));
export type Tier6DiffRow = z.infer<typeof tier6DiffRowSchema>;

/**
 * Kết quả xem trước (khớp Tier6DiffPreviewResponse ở BE). Số đếm 4 nhóm luôn ĐẦY ĐỦ; {@code rows}
 * chỉ chứa 3 nhóm đáng xem — nhóm "giữ nguyên" (chiếm gần hết hơn 20k dòng Oracle) không liệt kê.
 */
export const tier6DiffPreviewSchema = z
  .object({
    rows_total: z.number(),
    skus_total: z.number(),
    rows_skipped: z.number(),
    changed: z.number(),
    added: z.number(),
    unchanged: z.number(),
    sku_not_found: z.number(),
    truncated: z.boolean(),
    rows: z.array(tier6DiffRowSchema),
  })
  .transform((p) => ({
    rowsTotal: p.rows_total,
    skusTotal: p.skus_total,
    rowsSkipped: p.rows_skipped,
    changed: p.changed,
    added: p.added,
    unchanged: p.unchanged,
    skuNotFound: p.sku_not_found,
    truncated: p.truncated,
    rows: p.rows,
  }));
export type Tier6DiffPreview = z.infer<typeof tier6DiffPreviewSchema>;

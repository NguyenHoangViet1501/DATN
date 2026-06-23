import { z } from "zod";

/**
 * Catalog sản phẩm + giá (như bảng giá xlsx). BE trả JSON snake_case → validate + transform tên
 * field top-level sang camelCase; key của các Map giá (STARTER, STANDARD_US_STATE...) giữ nguyên.
 * Giá = number | null (null = "Na"/chưa import).
 */
const amountPairSchema = z.object({
  first: z.number().nullish(),
  adding: z.number().nullish(),
});
export type AmountPair = z.infer<typeof amountPairSchema>;

const pricedCellsSchema = z
  .object({
    tiers: z.record(z.string(), z.number().nullable()),
    side_fees: z.record(z.string(), z.number().nullable()),
    addons: z.record(z.string(), amountPairSchema),
    shipping: z.record(z.string(), amountPairSchema),
  })
  .transform((c) => ({
    tiers: c.tiers,
    sideFees: c.side_fees,
    addons: c.addons,
    shipping: c.shipping,
  }));
export type PricedCells = z.infer<typeof pricedCellsSchema>;

// BE cấu hình Jackson NON_NULL → field null bị bỏ khỏi JSON → dùng nullish (cho phép vắng mặt).
const productRowSchema = z
  .object({
    size: z.string().nullish(),
    color: z.string().nullish(),
    location: z.string().nullish(),
    location_id: z.string().nullish(),
    sku: z.string().nullish(),
    prices: pricedCellsSchema,
    apply_from: z.string().nullish(),
    apply_to: z.string().nullish(),
  })
  .transform((r) => ({
    size: r.size,
    color: r.color,
    location: r.location,
    locationId: r.location_id ?? null,
    sku: r.sku,
    prices: r.prices,
    applyFrom: r.apply_from ?? null,
    applyTo: r.apply_to ?? null,
  }));
export type ProductRow = z.infer<typeof productRowSchema>;

const productGroupSchema = z
  .object({
    shortcode: z.string(),
    product_name: z.string(),
    category: z.string().nullish(),
    rows: z.array(productRowSchema),
  })
  .transform((g) => ({
    shortcode: g.shortcode,
    productName: g.product_name,
    category: g.category,
    rows: g.rows,
  }));
export type ProductGroup = z.infer<typeof productGroupSchema>;

const catalogColumnsSchema = z
  .object({
    tiers: z.array(z.string()),
    side_fees: z.array(z.string()),
    addons: z.array(z.string()),
    shipping: z.array(z.string()),
  })
  .transform((c) => ({
    tiers: c.tiers,
    sideFees: c.side_fees,
    addons: c.addons,
    shipping: c.shipping,
  }));
export type CatalogColumns = z.infer<typeof catalogColumnsSchema>;

export const productCatalogPageSchema = z
  .object({
    items: z.array(productGroupSchema),
    columns: catalogColumnsSchema,
    page: z.number().int(),
    size: z.number().int(),
    total_elements: z.number().int(),
    total_pages: z.number().int(),
  })
  .transform((r) => ({
    items: r.items,
    columns: r.columns,
    page: r.page,
    size: r.size,
    totalElements: r.total_elements,
    totalPages: r.total_pages,
  }));
export type ProductCatalogPage = z.infer<typeof productCatalogPageSchema>;

export const productRowListSchema = z.array(productRowSchema);

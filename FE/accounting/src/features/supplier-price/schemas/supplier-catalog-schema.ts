import { z } from "zod";

/**
 * Bảng giá TRẢ SUP (giá vốn xưởng). BE trả JSON snake_case → validate + đổi tên field top-level
 * sang camelCase; key của các Map giá (FRONT_PRINT, STANDARD_US_STATE…) giữ nguyên. Giá =
 * number | null (null = "Na"/không áp dụng). BE cấu hình NON_NULL nên field null có thể vắng mặt.
 */
const amountPairSchema = z.object({
  first: z.number().nullish(),
  adding: z.number().nullish(),
});
export type SupplierAmountPair = z.infer<typeof amountPairSchema>;

const supplierCellsSchema = z
  .object({
    sup_base_code: z.string().nullish(),
    weight_oz: z.number().nullish(),
    weight_gram: z.number().nullish(),
    blank_price: z.number().nullish(),
    print_fees: z.record(z.string(), z.number().nullable()).default({}),
    addons: z.record(z.string(), amountPairSchema).default({}),
    shipping: z.record(z.string(), amountPairSchema).default({}),
  })
  .transform((c) => ({
    supBaseCode: c.sup_base_code ?? null,
    weightOz: c.weight_oz ?? null,
    weightGram: c.weight_gram ?? null,
    blankPrice: c.blank_price ?? null,
    printFees: c.print_fees,
    addons: c.addons,
    shipping: c.shipping,
  }));
export type SupplierPriceCells = z.infer<typeof supplierCellsSchema>;

const supplierRowSchema = z
  .object({
    size: z.string().nullish(),
    color: z.string().nullish(),
    location: z.string().nullish(),
    location_id: z.string().nullish(),
    sku: z.string().nullish(),
    prices: supplierCellsSchema,
    apply_from: z.string().nullish(),
    apply_to: z.string().nullish(),
  })
  .transform((r) => ({
    size: r.size ?? "",
    color: r.color ?? "",
    location: r.location ?? "",
    locationId: r.location_id ?? null,
    sku: r.sku ?? null,
    prices: r.prices,
    applyFrom: r.apply_from ?? null,
    applyTo: r.apply_to ?? null,
  }));
export type SupplierPriceRow = z.infer<typeof supplierRowSchema>;

const supplierGroupSchema = z
  .object({
    shortcode: z.string(),
    product_name: z.string(),
    category: z.string().nullish(),
    rows: z.array(supplierRowSchema),
  })
  .transform((g) => ({
    shortcode: g.shortcode,
    productName: g.product_name,
    category: g.category ?? "",
    rows: g.rows,
  }));
export type SupplierPriceGroup = z.infer<typeof supplierGroupSchema>;

const supplierColumnsSchema = z
  .object({
    print_fees: z.array(z.string()).default([]),
    addons: z.array(z.string()).default([]),
    shipping: z.array(z.string()).default([]),
  })
  .transform((c) => ({
    printFees: c.print_fees,
    addons: c.addons,
    shipping: c.shipping,
  }));
export type SupplierCatalogColumns = z.infer<typeof supplierColumnsSchema>;

export const supplierCatalogPageSchema = z
  .object({
    items: z.array(supplierGroupSchema),
    columns: supplierColumnsSchema,
    page: z.number(),
    size: z.number(),
    total_elements: z.number(),
    total_pages: z.number(),
  })
  .transform((p) => ({
    items: p.items,
    columns: p.columns,
    page: p.page,
    size: p.size,
    totalElements: p.total_elements,
    totalPages: p.total_pages,
  }));
export type SupplierCatalogPage = z.infer<typeof supplierCatalogPageSchema>;

export const supplierRowListSchema = z.array(supplierRowSchema);

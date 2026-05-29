import { z } from "zod";

/**
 * Handbook §2.9 (validate Zod) + §1.8 (wire snake_case → code camelCase).
 * BE trả JSON snake_case; ta validate rồi transform sang camelCase để dùng trong code.
 * Product lấy từ bảng giá: Category, Product, Size, Color, Shortcode, Location, Point.
 */
export const productSchema = z
  .object({
    id: z.uuid().optional(),
    category: z.string().min(1),
    product: z.string().min(1),
    size_name: z.string().min(1),
    color: z.string().min(1),
    shortcode: z.string().min(1),
    location: z.string().min(1),
    point: z.coerce.number().nonnegative(),
  })
  .transform((p) => ({
    id: p.id,
    category: p.category,
    name: p.product,
    sizeName: p.size_name,
    color: p.color,
    shortcode: p.shortcode,
    location: p.location,
    point: p.point,
  }));

export type Product = z.infer<typeof productSchema>;

/** Response list dạng paginated theo §1.16. */
export const productListSchema = z
  .object({
    items: z.array(productSchema),
    page: z.number().int(),
    size: z.number().int(),
    total_elements: z.number().int(),
    total_pages: z.number().int(),
  })
  .transform((r) => ({
    items: r.items,
    page: r.page,
    size: r.size,
    totalElements: r.total_elements,
    totalPages: r.total_pages,
  }));

export type ProductList = z.infer<typeof productListSchema>;

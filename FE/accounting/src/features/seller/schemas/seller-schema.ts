import { z } from "zod";

/**
 * 1 kỳ tier của seller (§2.9 validate Zod). Wire snake_case → camelCase. BE trả đủ dữ liệu DB trừ
 * created/updated/version. {@code tier} nguyên bản 0–6. {@code effectiveFrom/To} là LocalDateTime
 * (chuỗi ISO, có thể null).
 */
export const sellerTierSchema = z
  .object({
    id: z.number(),
    seller_id: z.string(),
    seller_name: z.string().nullish(),
    seller_email: z.string().nullish(),
    tier: z.number(),
    effective_from: z.string().nullish(),
    effective_to: z.string().nullish(),
  })
  .transform((s) => ({
    id: s.id,
    sellerId: s.seller_id,
    sellerName: s.seller_name ?? null,
    sellerEmail: s.seller_email ?? null,
    tier: s.tier,
    effectiveFrom: s.effective_from ?? null,
    effectiveTo: s.effective_to ?? null,
  }));
export type SellerTier = z.infer<typeof sellerTierSchema>;

/** Trang danh sách tier seller (§1.16 list shape). */
export const sellerTierPageSchema = z
  .object({
    items: z.array(sellerTierSchema),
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
export type SellerTierPage = z.infer<typeof sellerTierPageSchema>;

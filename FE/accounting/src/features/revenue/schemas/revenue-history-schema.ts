import { z } from "zod";

/** Loại thao tác được ghi lịch sử trong kỳ đối soát doanh thu (khớp RevenueHistoryKind ở BE). */
export const REVENUE_HISTORY_KINDS = [
  "PAYMENT_HISTORY",
  "LINE_CORRECTION",
  "REMAKE",
  "REPRICE",
] as const;
export type RevenueHistoryKind = (typeof REVENUE_HISTORY_KINDS)[number];

/**
 * 1 đợt thay đổi. `canRevoke` chỉ đúng với đợt CHƯA thu hồi mới nhất của kỳ chưa hoàn thành — thu hồi
 * đợt cũ hơn sẽ ghi đè mất kết quả của các đợt sau.
 */
export const revenueHistoryBatchSchema = z
  .object({
    batch_id: z.string(),
    kind: z.enum(REVENUE_HISTORY_KINDS),
    source_file: z.string().nullish(),
    orders_changed: z.number(),
    changes_count: z.number(),
    orders_matched_after: z.number(),
    remakes_added: z.number(),
    created_by: z.string().nullish(),
    created_at: z.string().nullish(),
    revoked_at: z.string().nullish(),
    revoked_by: z.string().nullish(),
    can_revoke: z.boolean().default(false),
  })
  .transform((b) => ({
    batchId: b.batch_id,
    kind: b.kind,
    sourceFile: b.source_file ?? null,
    ordersChanged: b.orders_changed,
    changesCount: b.changes_count,
    ordersMatchedAfter: b.orders_matched_after,
    remakesAdded: b.remakes_added,
    createdBy: b.created_by ?? null,
    createdAt: b.created_at ?? null,
    revokedAt: b.revoked_at ?? null,
    revokedBy: b.revoked_by ?? null,
    canRevoke: b.can_revoke,
  }));
export type RevenueHistoryBatch = z.infer<typeof revenueHistoryBatchSchema>;

/** 1 mục thay đổi của 1 đơn: trường + giá trị trước / sau (null = chưa có / không còn). */
export const revenueHistoryChangeSchema = z
  .object({
    order_id: z.string(),
    field: z.string(),
    before: z.string().nullish(),
    after: z.string().nullish(),
  })
  .transform((c) => ({
    orderId: c.order_id,
    field: c.field,
    before: c.before ?? null,
    after: c.after ?? null,
  }));
export type RevenueHistoryChange = z.infer<typeof revenueHistoryChangeSchema>;

export const revenueHistoryChangePageSchema = z
  .object({
    items: z.array(revenueHistoryChangeSchema),
    page: z.number(),
    size: z.number(),
    total_elements: z.number(),
    total_pages: z.number(),
  })
  .transform((p) => ({
    items: p.items,
    page: p.page,
    totalElements: p.total_elements,
    totalPages: p.total_pages,
  }));
export type RevenueHistoryChangePage = z.infer<typeof revenueHistoryChangePageSchema>;

export const revenueRevokeSchema = z
  .object({ orders_restored: z.number(), remakes_removed: z.number() })
  .transform((r) => ({ ordersRestored: r.orders_restored, remakesRemoved: r.remakes_removed }));
export type RevenueRevokeResult = z.infer<typeof revenueRevokeSchema>;

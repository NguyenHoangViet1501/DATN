import { z } from "zod";

/**
 * Envelope chung của BE (§1.16 / ApiResponse): { success, code, message, data, errors, ... }.
 * Bọc schema của `data` để validate cả phong bì. Dùng chung mọi feature.
 */
export function apiEnvelope<T>(dataSchema: z.ZodType<T>) {
  return z.object({
    success: z.boolean(),
    code: z.string(),
    message: z.string().nullish(),
    data: dataSchema.nullable(),
    errors: z.array(z.object({ field: z.string(), message: z.string() })).nullish(),
    trace_id: z.string().nullish(),
    timestamp: z.string().nullish(),
  });
}

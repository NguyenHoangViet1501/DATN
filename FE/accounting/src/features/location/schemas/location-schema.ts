import { z } from "zod";

/**
 * Location/xưởng (§2.9 validate Zod). BE chỉ trả location có tag (đã bỏ tag NULL). Field 1 từ →
 * wire snake_case trùng camelCase, không cần transform. `info` có thể null.
 */
export const locationSchema = z.object({
  id: z.string(),
  name: z.string(),
  info: z.string().nullable(),
  tag: z.string(),
});

export type Location = z.infer<typeof locationSchema>;

export const locationListSchema = z.array(locationSchema);

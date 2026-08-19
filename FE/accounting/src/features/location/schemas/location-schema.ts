import { z } from "zod";

/**
 * Location/xưởng (§2.9 validate Zod).
 */
export const locationSchema = z.object({
  id: z.string(),
  name: z.string(),
  info: z.string().nullable(),
  tag: z.string(),
  eu: z.boolean(),
  us: z.boolean(),
  uk: z.boolean(),
});

export type Location = z.infer<typeof locationSchema>;

export const locationListSchema = z.array(locationSchema);

/** Cờ EU/US/UK cho 1 tag (gửi lên khi lưu chỉnh sửa ở màn Quản lý xưởng; loại trừ nhau). */
export const tagFlagsSchema = z.object({
  tag: z.string(),
  eu: z.boolean(),
  us: z.boolean(),
  uk: z.boolean(),
});

export type TagFlags = z.infer<typeof tagFlagsSchema>;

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
  eu: z.boolean(),
});

export type Location = z.infer<typeof locationSchema>;

export const locationListSchema = z.array(locationSchema);

/** Cờ EU cho 1 tag (gửi lên khi lưu chỉnh sửa ở màn Quản lý xưởng). */
export const tagEuFlagSchema = z.object({
  tag: z.string(),
  eu: z.boolean(),
});

export type TagEuFlag = z.infer<typeof tagEuFlagSchema>;

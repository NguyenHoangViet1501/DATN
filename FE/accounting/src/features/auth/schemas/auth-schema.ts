import { z } from "zod";

/** §2.13: form validate bằng Zod. §1.8: wire snake_case → code camelCase. */

/** Đăng nhập: chỉ bắt buộc nhập (không validate định dạng — theo yêu cầu). */
export const loginSchema = z.object({
  email: z.string().min(1, "Bạn chưa nhập email"),
  password: z.string().min(1, "Bạn chưa nhập mật khẩu"),
});
export type LoginInput = z.infer<typeof loginSchema>;

/** Quy tắc mật khẩu — khớp validation BE (≥8, ≥1 hoa, ≥1 ký tự đặc biệt). Dùng cho checklist live. */
export const PASSWORD_RULES = [
  { label: "Ít nhất 8 ký tự", test: (p: string) => p.length >= 8 },
  { label: "Có ít nhất 1 chữ in hoa", test: (p: string) => /[A-Z]/.test(p) },
  { label: "Có ít nhất 1 ký tự đặc biệt", test: (p: string) => /[^A-Za-z0-9]/.test(p) },
] as const;

export const registerSchema = z
  .object({
    displayName: z.string().min(1, "Bạn chưa nhập tên hiển thị").max(255),
    email: z.string().min(1, "Bạn chưa nhập email").pipe(z.email("Email không hợp lệ").max(255)),
    password: z
      .string()
      .min(8, "Mật khẩu phải có ít nhất 8 ký tự")
      .max(72, "Mật khẩu tối đa 72 ký tự")
      .regex(/[A-Z]/, "Mật khẩu phải có ít nhất 1 chữ in hoa")
      .regex(/[^A-Za-z0-9]/, "Mật khẩu phải có ít nhất 1 ký tự đặc biệt"),
    confirmPassword: z.string().min(1, "Bạn chưa xác nhận mật khẩu"),
  })
  .refine((d) => d.password === d.confirmPassword, {
    message: "Mật khẩu xác nhận không khớp",
    path: ["confirmPassword"],
  });
export type RegisterInput = z.infer<typeof registerSchema>;

/** Đổi mật khẩu: mật khẩu hiện tại + mật khẩu mới (cùng quy tắc PASSWORD_RULES) + xác nhận. */
export const changePasswordSchema = z
  .object({
    oldPassword: z.string().min(1, "Bạn chưa nhập mật khẩu hiện tại"),
    newPassword: z
      .string()
      .min(8, "Mật khẩu phải có ít nhất 8 ký tự")
      .max(72, "Mật khẩu tối đa 72 ký tự")
      .regex(/[A-Z]/, "Mật khẩu phải có ít nhất 1 chữ in hoa")
      .regex(/[^A-Za-z0-9]/, "Mật khẩu phải có ít nhất 1 ký tự đặc biệt"),
    confirmNewPassword: z.string().min(1, "Bạn chưa xác nhận mật khẩu mới"),
  })
  .refine((d) => d.newPassword === d.confirmNewPassword, {
    message: "Mật khẩu xác nhận không khớp",
    path: ["confirmNewPassword"],
  });
export type ChangePasswordInput = z.infer<typeof changePasswordSchema>;

/** User trả về từ BE (snake_case) → camelCase dùng trong code. */
export const userSchema = z
  .object({
    id: z.string(),
    email: z.string(),
    display_name: z.string().nullish(),
    status: z.string(),
    role: z.string(),
    email_verified: z.boolean(),
    created_at: z.string().nullish(),
  })
  .transform((u) => ({
    id: u.id,
    email: u.email,
    displayName: u.display_name ?? null,
    status: u.status,
    role: u.role,
    emailVerified: u.email_verified,
    createdAt: u.created_at ?? null,
  }));
export type AuthUser = z.infer<typeof userSchema>;

/** Envelope ApiResponse<T> chung của BE (§1.16). */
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

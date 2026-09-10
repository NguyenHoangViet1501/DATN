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

/**
 * Vai trò — khớp bảng `roles` ở BE (V118 đã gộp ACCOUNTANT cũ vào USER).
 *
 * USER = nhân viên nghiệp vụ (kế toán): dùng được toàn bộ chức năng đối soát.
 * ADMIN = USER + quyền quản lý tài khoản người dùng.
 */
export const ROLES = ["USER", "ADMIN"] as const;
export type Role = (typeof ROLES)[number];

/** User trả về từ BE (snake_case) → camelCase dùng trong code. */
export const userSchema = z
  .object({
    id: z.string(),
    email: z.string(),
    display_name: z.string().nullish(),
    status: z.string(),
    // Một người có thể có nhiều vai trò (bảng nối user_roles), không còn 1 cột role.
    roles: z.array(z.string()).nullish(),
    email_verified: z.boolean(),
    created_at: z.string().nullish(),
  })
  .transform((u) => ({
    id: u.id,
    email: u.email,
    displayName: u.display_name ?? null,
    status: u.status,
    roles: u.roles ?? [],
    emailVerified: u.email_verified,
    createdAt: u.created_at ?? null,
  }));
export type AuthUser = z.infer<typeof userSchema>;

/**
 * Cặp token từ BE. KHÔNG transform sang camelCase một cách máy móc cho phần token: tên
 * access_token/refresh_token giữ nguyên ý nghĩa chuẩn OAuth2, chỉ đổi ở biên vào code.
 */
export const tokenSchema = z
  .object({
    access_token: z.string(),
    refresh_token: z.string(),
    token_type: z.string(),
    expires_in: z.number(),
    user: userSchema,
  })
  .transform((t) => ({
    accessToken: t.access_token,
    refreshToken: t.refresh_token,
    tokenType: t.token_type,
    expiresIn: t.expires_in,
    user: t.user,
  }));
export type AuthSession = z.infer<typeof tokenSchema>;

/** Dùng để ẩn/hiện nút trên UI. Quyền THẬT do BE quyết định — đây chỉ là lớp trải nghiệm. */
export function hasRole(user: { roles: string[] } | null, ...allowed: Role[]): boolean {
  if (!user) {
    return false;
  }
  return user.roles.some((r) => allowed.includes(r as Role));
}

/** Được phép quản lý tài khoản người dùng: chỉ ADMIN. */
export function canManageUsers(user: { roles: string[] } | null): boolean {
  return hasRole(user, "ADMIN");
}

/** Envelope ApiResponse<T> chung của BE (§1.16). */
export function apiEnvelope<T>(dataSchema: z.ZodType<T>) {
  return z.object({
    success: z.boolean(),
    code: z.string(),
    message: z.string().nullish(),
    data: dataSchema.nullish(),
    errors: z.array(z.object({ field: z.string(), message: z.string() })).nullish(),
    trace_id: z.string().nullish(),
    timestamp: z.string().nullish(),
  });
}

import { z } from "zod";
import { apiEnvelope, userSchema } from "@/features/auth/schemas/auth-schema";

/** §2.13: form validate bằng Zod. §1.8: wire snake_case → code camelCase. */

/** Quy tắc mật khẩu — khớp validation BE (≥8, ≥1 hoa, ≥1 ký tự đặc biệt). */
const passwordField = z
  .string()
  .min(8, "Mật khẩu phải có ít nhất 8 ký tự")
  .max(72, "Mật khẩu tối đa 72 ký tự")
  .regex(/[A-Z]/, "Mật khẩu phải có ít nhất 1 chữ in hoa")
  .regex(/[^A-Za-z0-9]/, "Mật khẩu phải có ít nhất 1 ký tự đặc biệt");

/** Vai trò gán được khi tạo tài khoản. BE luôn kèm USER nên ADMIN thực chất là "USER + quản trị". */
export const ASSIGNABLE_ROLES = [
  { value: "USER", label: "Kế toán viên", hint: "Dùng được toàn bộ nghiệp vụ đối soát" },
  {
    value: "ADMIN",
    label: "Quản trị viên",
    hint: "Như kế toán viên, thêm quyền quản lý tài khoản",
  },
] as const;

export const createUserSchema = z
  .object({
    displayName: z.string().min(1, "Bạn chưa nhập tên hiển thị").max(255),
    email: z.string().min(1, "Bạn chưa nhập email").pipe(z.email("Email không hợp lệ").max(255)),
    role: z.enum(["USER", "ADMIN"]),
    password: passwordField,
    confirmPassword: z.string().min(1, "Bạn chưa xác nhận mật khẩu"),
  })
  .refine((d) => d.password === d.confirmPassword, {
    message: "Mật khẩu xác nhận không khớp",
    path: ["confirmPassword"],
  });
export type CreateUserInput = z.infer<typeof createUserSchema>;

/**
 * Quản trị viên đặt lại mật khẩu cho người khác: chỉ cần nhập 2 lần khớp nhau, KHÔNG cần mật khẩu
 * cũ (đây chính là luồng dùng khi người kia quên mật khẩu).
 */
export const resetPasswordSchema = z
  .object({
    newPassword: passwordField,
    confirmNewPassword: z.string().min(1, "Bạn chưa xác nhận mật khẩu mới"),
  })
  .refine((d) => d.newPassword === d.confirmNewPassword, {
    message: "Mật khẩu xác nhận không khớp",
    path: ["confirmNewPassword"],
  });
export type ResetPasswordInput = z.infer<typeof resetPasswordSchema>;

/** Trang danh sách tài khoản từ BE (§1.16). */
export const userPageSchema = z
  .object({
    items: z.array(userSchema),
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
export type UserPage = z.infer<typeof userPageSchema>;

export const userPageEnvelope = apiEnvelope(userPageSchema);

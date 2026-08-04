import { z } from "zod";
import { ApiError, apiFetch } from "@/lib/api/client";
import {
  apiEnvelope,
  userSchema,
  type AuthUser,
  type LoginInput,
  type RegisterInput,
} from "../schemas/auth-schema";

const userEnvelope = apiEnvelope(userSchema);
const voidEnvelope = apiEnvelope(z.null());

function requireUser(data: AuthUser | null | undefined): AuthUser {
  if (!data) {
    throw new ApiError(500, "Phản hồi không có dữ liệu user");
  }
  return data;
}

/** POST /api/v1/auth/login — trả thông tin user (chưa JWT). */
export async function login(input: LoginInput): Promise<AuthUser> {
  const res = await apiFetch("/api/v1/auth/login", {
    method: "POST",
    body: { email: input.email, password: input.password },
    schema: userEnvelope,
  });
  return requireUser(res.data);
}

/** POST /api/v1/auth/register — tạo tài khoản (gửi email/password/display_name). */
export async function register(input: RegisterInput): Promise<AuthUser> {
  const res = await apiFetch("/api/v1/auth/register", {
    method: "POST",
    body: { email: input.email, password: input.password, display_name: input.displayName },
    schema: userEnvelope,
  });
  return requireUser(res.data);
}

/** POST /api/v1/auth/change-password. */
export async function changePassword(input: {
  email: string;
  oldPassword: string;
  newPassword: string;
}): Promise<void> {
  await apiFetch("/api/v1/auth/change-password", {
    method: "POST",
    body: {
      email: input.email,
      old_password: input.oldPassword,
      new_password: input.newPassword,
    },
    schema: voidEnvelope,
  });
}

/** Lấy thông điệp lỗi thân thiện từ ApiError (đọc code/message trong ApiResponse lỗi). */
export function authErrorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    const body = error.body as { code?: string; message?: string } | null;
    if (body?.message) {
      return body.message;
    }
    if (error.status === 401) {
      return "Email hoặc mật khẩu không đúng";
    }
  }
  return "Có lỗi xảy ra, vui lòng thử lại";
}

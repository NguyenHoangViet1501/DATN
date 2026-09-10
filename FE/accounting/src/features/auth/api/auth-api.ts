import { z } from "zod";
import { ApiError, apiFetch } from "@/lib/api/client";
import {
  apiEnvelope,
  tokenSchema,
  userSchema,
  type AuthSession,
  type AuthUser,
  type LoginInput,
  type RegisterInput,
} from "../schemas/auth-schema";

const userEnvelope = apiEnvelope(userSchema);
const tokenEnvelope = apiEnvelope(tokenSchema);
const voidEnvelope = apiEnvelope(z.null());

function require<T>(data: T | null | undefined, what: string): T {
  if (data === null || data === undefined) {
    throw new ApiError(500, `Phản hồi không có dữ liệu ${what}`);
  }
  return data;
}

/** POST /api/v1/auth/login — trả access token + refresh token + thông tin user. */
export async function login(input: LoginInput): Promise<AuthSession> {
  const res = await apiFetch("/api/v1/auth/login", {
    method: "POST",
    body: { email: input.email, password: input.password },
    schema: tokenEnvelope,
  });
  return require(res.data, "phiên đăng nhập");
}

/**
 * POST /api/v1/auth/register — theo use_case_spec đây là use case của Admin (tạo tài khoản cho
 * người khác), nên gọi được chỉ khi đang đăng nhập bằng tài khoản ADMIN.
 */
export async function register(input: RegisterInput): Promise<AuthUser> {
  const res = await apiFetch("/api/v1/auth/register", {
    method: "POST",
    body: { email: input.email, password: input.password, display_name: input.displayName },
    schema: userEnvelope,
  });
  return require(res.data, "user");
}

/** POST /api/v1/auth/refresh — đổi refresh token lấy cặp token mới (token cũ bị thu hồi ngay). */
export async function refreshSession(refreshToken: string): Promise<AuthSession> {
  const res = await apiFetch("/api/v1/auth/refresh", {
    method: "POST",
    body: { refresh_token: refreshToken },
    schema: tokenEnvelope,
  });
  return require(res.data, "phiên đăng nhập");
}

/** POST /api/v1/auth/logout — thu hồi refresh token phía server. */
export async function logout(refreshToken: string): Promise<void> {
  await apiFetch("/api/v1/auth/logout", {
    method: "POST",
    body: { refresh_token: refreshToken },
    schema: voidEnvelope,
  });
}

/** GET /api/v1/auth/me — thông tin cá nhân, đọc từ DB nên phản ánh quyền mới nhất. */
export async function me(): Promise<AuthUser> {
  const res = await apiFetch("/api/v1/auth/me", { schema: userEnvelope });
  return require(res.data, "user");
}

/** POST /api/v1/auth/change-password — user lấy từ access token, KHÔNG gửi email lên. */
export async function changePassword(input: {
  oldPassword: string;
  newPassword: string;
}): Promise<void> {
  await apiFetch("/api/v1/auth/change-password", {
    method: "POST",
    body: { old_password: input.oldPassword, new_password: input.newPassword },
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
    if (error.status === 403) {
      return "Bạn không có quyền thực hiện thao tác này";
    }
  }
  return "Có lỗi xảy ra, vui lòng thử lại";
}

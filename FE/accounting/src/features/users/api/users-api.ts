import { z } from "zod";
import { apiEnvelope, userSchema, type AuthUser } from "@/features/auth/schemas/auth-schema";
import { ApiError, apiFetch } from "@/lib/api/client";
import { userPageEnvelope, type UserPage } from "../schemas/user-schema";

const userEnvelope = apiEnvelope(userSchema);
const voidEnvelope = apiEnvelope(z.null());

/** GET /api/v1/users — danh sách tài khoản, tìm theo tên hoặc email. Chỉ ADMIN gọi được. */
export async function listUsers(params: {
  search: string;
  page: number;
  size: number;
}): Promise<UserPage> {
  const query = new URLSearchParams({
    page: String(params.page),
    size: String(params.size),
  });
  if (params.search.trim()) {
    query.set("search", params.search.trim());
  }
  const res = await apiFetch(`/api/v1/users?${query.toString()}`, { schema: userPageEnvelope });
  if (!res.data) {
    throw new ApiError(500, "Phản hồi không có dữ liệu danh sách tài khoản");
  }
  return res.data;
}

/** POST /api/v1/users — tạo tài khoản. */
export async function createUser(input: {
  email: string;
  password: string;
  displayName: string;
  role: string;
}): Promise<AuthUser> {
  const res = await apiFetch("/api/v1/users", {
    method: "POST",
    body: {
      email: input.email,
      password: input.password,
      display_name: input.displayName,
      roles: [input.role],
    },
    schema: userEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Phản hồi không có dữ liệu user");
  }
  return res.data;
}

const emailAvailabilityEnvelope = apiEnvelope(z.object({ available: z.boolean() }));

/**
 * GET /api/v1/users/email-availability — email đã có tài khoản chưa. Form tạo tài khoản gọi khi
 * đang gõ để báo trùng ngay; BE vẫn kiểm tra lại lúc tạo.
 */
export async function checkEmailAvailability(email: string): Promise<boolean> {
  const query = new URLSearchParams({ email: email.trim() });
  const res = await apiFetch(`/api/v1/users/email-availability?${query.toString()}`, {
    schema: emailAvailabilityEnvelope,
  });
  if (!res.data) {
    throw new ApiError(500, "Phản hồi không có kết quả kiểm tra email");
  }
  return res.data.available;
}

/** PUT /api/v1/users/{id}/password — quản trị viên đặt lại mật khẩu, không cần mật khẩu cũ. */
export async function resetUserPassword(userId: string, newPassword: string): Promise<void> {
  await apiFetch(`/api/v1/users/${userId}/password`, {
    method: "PUT",
    body: { new_password: newPassword },
    schema: voidEnvelope,
  });
}

/** DELETE /api/v1/users/{id}. */
export async function deleteUser(userId: string): Promise<void> {
  await apiFetch(`/api/v1/users/${userId}`, { method: "DELETE", schema: voidEnvelope });
}

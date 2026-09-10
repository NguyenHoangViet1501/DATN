"use client";

import { useMutation } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { useAuthStore } from "@/stores/auth-store";
import { useToastStore } from "@/stores/toast-store";
import { changePassword, login, logout as logoutApi, register } from "../api/auth-api";
import type { AuthSession } from "../schemas/auth-schema";

/** §2.8: gọi API qua TanStack Query mutation; thành công → lưu phiên + toast + sang dashboard. */
export function useLogin() {
  const router = useRouter();
  const setSession = useAuthStore((s) => s.setSession);
  return useMutation({
    mutationFn: login,
    onSuccess: (session: AuthSession) => {
      setSession(session);
      // Toast sống sót qua điều hướng → hiện ở /dashboard.
      useToastStore.getState().show("Đăng nhập thành công", "success");
      router.replace("/dashboard");
    },
  });
}

/**
 * Tạo tài khoản. Theo use_case_spec đây là use case của Admin (tạo cho người khác) nên KHÔNG tự
 * đăng nhập bằng tài khoản vừa tạo — phiên của quản trị viên phải được giữ nguyên.
 */
export function useRegister() {
  return useMutation({
    mutationFn: register,
    onSuccess: () => {
      useToastStore.getState().show("Tạo tài khoản thành công.", "success");
    },
  });
}

/**
 * Đăng xuất: thu hồi refresh token ở server rồi mới xoá phiên ở client.
 *
 * Server lỗi/mất mạng vẫn xoá phiên phía client — người dùng bấm đăng xuất thì phải được đăng xuất,
 * không thể kẹt lại trong ứng dụng vì một lời gọi mạng hỏng.
 */
export function useLogout() {
  const router = useRouter();
  return useMutation({
    mutationFn: async () => {
      const { refreshToken } = useAuthStore.getState();
      if (refreshToken) {
        try {
          await logoutApi(refreshToken);
        } catch {
          // Bỏ qua có chủ đích: xem javadoc ở trên.
        }
      }
    },
    onSettled: () => {
      useAuthStore.getState().logout();
      router.replace("/login");
    },
  });
}

/** Đổi mật khẩu. User được xác định từ access token nên chỉ cần {oldPassword, newPassword}. */
export function useChangePassword() {
  return useMutation({ mutationFn: changePassword });
}

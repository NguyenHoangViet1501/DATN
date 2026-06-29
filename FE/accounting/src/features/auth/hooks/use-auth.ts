"use client";

import { useMutation } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { useAuthStore } from "@/stores/auth-store";
import { useToastStore } from "@/stores/toast-store";
import { changePassword, login, register } from "../api/auth-api";
import type { AuthUser } from "../schemas/auth-schema";

/** §2.8: gọi API qua TanStack Query mutation; thành công → lưu user + toast + sang dashboard. */
export function useLogin() {
  const router = useRouter();
  const setUser = useAuthStore((s) => s.setUser);
  return useMutation({
    mutationFn: login,
    onSuccess: (user: AuthUser) => {
      setUser(user);
      // Toast sống sót qua điều hướng → hiện ở /dashboard.
      useToastStore.getState().show("Đăng nhập thành công", "success");
      router.replace("/dashboard");
    },
  });
}

/**
 * Đăng ký thành công KHÔNG tự đăng nhập — chuyển sang /login để người dùng đăng nhập trước rồi mới
 * vào dashboard (guard ở dashboard layout). Không setUser. Toast hiện ở /login sau điều hướng.
 */
export function useRegister() {
  const router = useRouter();
  return useMutation({
    mutationFn: register,
    onSuccess: () => {
      useToastStore.getState().show("Đăng ký thành công. Vui lòng đăng nhập để tiếp tục.", "success");
      router.replace("/login");
    },
  });
}

/** Đổi mật khẩu (gọi BE). Component truyền {email, oldPassword, newPassword}. */
export function useChangePassword() {
  return useMutation({ mutationFn: changePassword });
}

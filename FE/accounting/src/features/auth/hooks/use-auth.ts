"use client";

import { useMutation } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { useAuthStore } from "@/stores/auth-store";
import { changePassword, login, register } from "../api/auth-api";
import type { AuthUser } from "../schemas/auth-schema";

/** §2.8: gọi API qua TanStack Query mutation; thành công → lưu user + sang dashboard. */
export function useLogin() {
  const router = useRouter();
  const setUser = useAuthStore((s) => s.setUser);
  return useMutation({
    mutationFn: login,
    onSuccess: (user: AuthUser) => {
      setUser(user);
      router.replace("/dashboard");
    },
  });
}

export function useRegister() {
  const router = useRouter();
  const setUser = useAuthStore((s) => s.setUser);
  return useMutation({
    mutationFn: register,
    onSuccess: (user: AuthUser) => {
      setUser(user);
      router.replace("/dashboard");
    },
  });
}

/** Đổi mật khẩu (gọi BE). Component truyền {email, oldPassword, newPassword}. */
export function useChangePassword() {
  return useMutation({ mutationFn: changePassword });
}

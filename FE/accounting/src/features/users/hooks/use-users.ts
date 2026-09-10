"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useToastStore } from "@/stores/toast-store";
import { createUser, deleteUser, listUsers, resetUserPassword } from "../api/users-api";

/** Một key gốc cho mọi truy vấn danh sách tài khoản — mutation nào xong cũng invalidate nó. */
const USERS_KEY = ["users"] as const;

export function useUsers(params: { search: string; page: number; size: number }) {
  return useQuery({
    queryKey: [...USERS_KEY, params.search, params.page, params.size],
    queryFn: () => listUsers(params),
    // Giữ dữ liệu trang cũ trong lúc tải trang mới → bảng không nhấp nháy khi gõ tìm kiếm.
    placeholderData: (previous) => previous,
  });
}

export function useCreateUser() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: createUser,
    onSuccess: (user) => {
      void queryClient.invalidateQueries({ queryKey: USERS_KEY });
      useToastStore.getState().show(`Đã tạo tài khoản ${user.email}`, "success");
    },
  });
}

export function useResetUserPassword() {
  return useMutation({
    mutationFn: (input: { userId: string; newPassword: string }) =>
      resetUserPassword(input.userId, input.newPassword),
    onSuccess: () => {
      // Không invalidate: mật khẩu không hiển thị trong danh sách nên không có gì để tải lại.
      useToastStore
        .getState()
        .show("Đã đổi mật khẩu. Người dùng này đã bị đăng xuất khỏi mọi thiết bị.", "success");
    },
  });
}

export function useDeleteUser() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: deleteUser,
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: USERS_KEY });
      useToastStore.getState().show("Đã xoá tài khoản", "success");
    },
  });
}

"use client";

import { useEffect } from "react";
import { setAuthRefreshHandler, setAuthTokenProvider } from "@/lib/api/client";
import { useAuthStore } from "@/stores/auth-store";
import { refreshSession } from "./api/auth-api";

/**
 * Nối auth store vào API client.
 *
 * Tồn tại để giữ chiều phụ thuộc một hướng: `lib/api/client` là tầng thấp nhất và không được biết
 * gì về store hay feature auth (import ngược sẽ tạo vòng client → auth-api → client). Client chỉ
 * khai báo hai chỗ cắm, còn ai cắm vào thì do lớp này quyết định.
 *
 * Không render gì — đặt trong Providers, chạy một lần.
 */
export function AuthBridge() {
  useEffect(() => {
    // Đọc trực tiếp từ store (getState) thay vì qua hook: token thay đổi liên tục sau mỗi lần
    // refresh, subscribe sẽ khiến toàn bộ cây component render lại vô ích.
    setAuthTokenProvider(() => useAuthStore.getState().accessToken);

    setAuthRefreshHandler(async () => {
      const { refreshToken, setSession, logout } = useAuthStore.getState();
      if (!refreshToken) {
        return false;
      }
      try {
        setSession(await refreshSession(refreshToken));
        return true;
      } catch {
        // Refresh token cũng hết hạn / đã bị thu hồi → dọn phiên. Guard ở dashboard layout thấy
        // user null sẽ tự đẩy về /login, nên không điều hướng ở đây (tránh hai chỗ cùng điều hướng).
        logout();
        return false;
      }
    });

    return () => {
      setAuthTokenProvider(() => null);
      setAuthRefreshHandler(null);
    };
  }, []);

  return null;
}

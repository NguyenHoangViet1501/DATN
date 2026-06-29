import { create } from "zustand";
import { persist } from "zustand/middleware";
import type { AuthUser } from "@/features/auth/schemas/auth-schema";

/**
 * §2.8: global client state (user đăng nhập) → Zustand. Persist localStorage để giữ phiên qua
 * reload. CHƯA JWT: đây chỉ là trạng thái client (không bảo mật server-side).
 */
interface AuthState {
  user: AuthUser | null;
  /** Đã rehydrate xong từ localStorage chưa. Guard chỉ chạy khi true để F5 không mất route đang xem. */
  hydrated: boolean;
  setUser: (user: AuthUser) => void;
  logout: () => void;
  setHydrated: () => void;
}

export const useAuthStore = create<AuthState>()(
  persist(
    (set) => ({
      user: null,
      hydrated: false,
      setUser: (user) => set({ user }),
      logout: () => set({ user: null }),
      setHydrated: () => set({ hydrated: true }),
    }),
    {
      name: "accounting-auth",
      // Chỉ persist user; cờ hydrated luôn tính lại mỗi lần load (không lưu vào localStorage).
      partialize: (state) => ({ user: state.user }),
      // Gọi sau khi đọc xong localStorage (kể cả khi rỗng) → đánh dấu đã rehydrate.
      onRehydrateStorage: () => (state) => {
        state?.setHydrated();
      },
    },
  ),
);

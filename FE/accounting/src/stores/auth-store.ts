import { create } from "zustand";
import { persist } from "zustand/middleware";
import type { AuthUser } from "@/features/auth/schemas/auth-schema";

/**
 * §2.8: global client state (user đăng nhập) → Zustand. Persist localStorage để giữ phiên qua
 * reload. CHƯA JWT: đây chỉ là trạng thái client (không bảo mật server-side).
 */
interface AuthState {
  user: AuthUser | null;
  setUser: (user: AuthUser) => void;
  logout: () => void;
}

export const useAuthStore = create<AuthState>()(
  persist(
    (set) => ({
      user: null,
      setUser: (user) => set({ user }),
      logout: () => set({ user: null }),
    }),
    { name: "accounting-auth" },
  ),
);

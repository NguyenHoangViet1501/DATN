import { create } from "zustand";
import { persist } from "zustand/middleware";
import { hasRole, type AuthSession, type AuthUser } from "@/features/auth/schemas/auth-schema";

/**
 * §2.8: global client state (phiên đăng nhập) → Zustand, persist localStorage để giữ phiên qua
 * reload.
 *
 * <p>Lưu ý về bảo mật: token nằm trong localStorage nên script chạy được trên trang này đọc được —
 * đó là lý do §2.15 cấm `dangerouslySetInnerHTML` không sanitize. Cách kín hơn là để BE đặt refresh
 * token vào cookie httpOnly; đổi được sau mà không ảnh hưởng phần còn lại vì mọi nơi khác chỉ gọi
 * qua store này chứ không đụng thẳng vào localStorage.
 */
interface AuthState {
  user: AuthUser | null;
  accessToken: string | null;
  refreshToken: string | null;
  /** Đã rehydrate xong từ localStorage chưa. Guard chỉ chạy khi true để F5 không mất route đang xem. */
  hydrated: boolean;
  setSession: (session: AuthSession) => void;
  /** Cập nhật user (vd sau khi gọi /me) mà không đụng tới token. */
  setUser: (user: AuthUser) => void;
  logout: () => void;
  setHydrated: () => void;
}

/**
 * Nguồn sự thật DUY NHẤT cho câu hỏi "đã đăng nhập chưa".
 *
 * Mọi guard phải dùng hàm này. Trước đây `(auth)/layout` chỉ kiểm `user` còn `(dashboard)/layout`
 * kiểm cả `accessToken`; ai còn state cũ (có user, chưa có token) sẽ bị hai guard đẩy qua đẩy lại
 * giữa /login và /dashboard không dừng.
 */
export function useIsSignedIn(): boolean {
  return useAuthStore((s) => Boolean(s.user && s.accessToken));
}

/**
 * Người đang đăng nhập có phải quản trị viên không.
 *
 * Dùng để ẩn/vô hiệu hoá các nút chỉ ADMIN mới bấm được. CHỈ là lớp trải nghiệm — quyền thật do BE
 * quyết định (`@PreAuthorize` trên từng endpoint). Ẩn nút mà quên chặn ở BE thì vẫn hở.
 */
export function useIsAdmin(): boolean {
  return useAuthStore((s) => hasRole(s.user, "ADMIN"));
}

export const useAuthStore = create<AuthState>()(
  persist(
    (set) => ({
      user: null,
      accessToken: null,
      refreshToken: null,
      hydrated: false,
      setSession: (session) =>
        set({
          user: session.user,
          accessToken: session.accessToken,
          refreshToken: session.refreshToken,
        }),
      setUser: (user) => set({ user }),
      logout: () => set({ user: null, accessToken: null, refreshToken: null }),
      setHydrated: () => set({ hydrated: true }),
    }),
    {
      name: "accounting-auth",
      // v1 = bản trước JWT, chỉ lưu `user` và không có token. Giữ lại state đó sẽ tạo ra trạng
      // thái nửa vời "có user nhưng không có token" → vòng lặp chuyển hướng. Bỏ đi, bắt đăng
      // nhập lại một lần: state cũ dù sao cũng không gọi được API nào nữa.
      version: 2,
      migrate: () => ({ user: null, accessToken: null, refreshToken: null }),
      // Cờ hydrated luôn tính lại mỗi lần load (không lưu vào localStorage).
      partialize: (state) => ({
        user: state.user,
        accessToken: state.accessToken,
        refreshToken: state.refreshToken,
      }),
      // Gọi sau khi đọc xong localStorage (kể cả khi rỗng) → đánh dấu đã rehydrate.
      onRehydrateStorage: () => (state) => {
        state?.setHydrated();
      },
    },
  ),
);

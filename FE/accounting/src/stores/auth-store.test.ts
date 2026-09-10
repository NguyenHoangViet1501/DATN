import { beforeEach, describe, expect, it } from "vitest";
import type { AuthSession } from "@/features/auth/schemas/auth-schema";
import { useAuthStore } from "./auth-store";

/**
 * Trạng thái "có user nhưng không có token" từng làm người dùng bị đẩy qua lại giữa /login và
 * /dashboard không dừng: guard của (auth) chỉ kiểm `user`, guard của (dashboard) kiểm cả token.
 * Các test dưới khoá bất biến: đã đăng nhập ⇔ có ĐỦ user và accessToken.
 */
describe("auth-store", () => {
  const session: AuthSession = {
    accessToken: "access-token",
    refreshToken: "refresh-token",
    tokenType: "Bearer",
    expiresIn: 900,
    user: {
      id: "u1",
      email: "a@x.com",
      displayName: "A",
      status: "ACTIVE",
      roles: ["ADMIN"],
      emailVerified: false,
      createdAt: null,
    },
  };

  const signedIn = () => {
    const s = useAuthStore.getState();
    return Boolean(s.user && s.accessToken);
  };

  beforeEach(() => {
    useAuthStore.getState().logout();
  });

  it("chưa đăng nhập thì không có user lẫn token", () => {
    expect(signedIn()).toBe(false);
  });

  it("setSession lưu đủ user và cả hai token", () => {
    useAuthStore.getState().setSession(session);

    const s = useAuthStore.getState();
    expect(s.user?.email).toBe("a@x.com");
    expect(s.accessToken).toBe("access-token");
    expect(s.refreshToken).toBe("refresh-token");
    expect(signedIn()).toBe(true);
  });

  it("logout xoá SẠCH cả user lẫn token", () => {
    useAuthStore.getState().setSession(session);

    useAuthStore.getState().logout();

    const s = useAuthStore.getState();
    expect(s.user).toBeNull();
    expect(s.accessToken).toBeNull();
    // Sót refreshToken thì lần vào sau sẽ tự refresh và "hồi sinh" phiên vừa đăng xuất.
    expect(s.refreshToken).toBeNull();
    expect(signedIn()).toBe(false);
  });

  /** Đây chính là trạng thái gây vòng lặp chuyển hướng. */
  it("có user nhưng không có accessToken KHÔNG được tính là đã đăng nhập", () => {
    useAuthStore.getState().setSession(session);
    useAuthStore.setState({ accessToken: null });

    expect(useAuthStore.getState().user).not.toBeNull();
    expect(signedIn()).toBe(false);
  });

  it("setUser cập nhật user mà không đụng token", () => {
    useAuthStore.getState().setSession(session);

    useAuthStore.getState().setUser({ ...session.user, displayName: "Tên mới" });

    const s = useAuthStore.getState();
    expect(s.user?.displayName).toBe("Tên mới");
    expect(s.accessToken).toBe("access-token");
  });
});

import { describe, expect, it } from "vitest";
import { changePasswordSchema, loginSchema, registerSchema, userSchema } from "./auth-schema";

describe("loginSchema", () => {
  it("chấp nhận khi nhập đủ (không bắt định dạng email)", () => {
    expect(loginSchema.safeParse({ email: "a@x.com", password: "x" }).success).toBe(true);
  });

  it("từ chối khi email rỗng", () => {
    expect(loginSchema.safeParse({ email: "", password: "x" }).success).toBe(false);
  });

  it("từ chối khi mật khẩu rỗng", () => {
    expect(loginSchema.safeParse({ email: "a@x.com", password: "" }).success).toBe(false);
  });
});

describe("registerSchema", () => {
  const base = {
    displayName: "A",
    email: "a@x.com",
    password: "Secret@12",
    confirmPassword: "Secret@12",
  };

  it("chấp nhận khi đủ trường + mật khẩu khớp", () => {
    expect(registerSchema.safeParse(base).success).toBe(true);
  });

  it("từ chối khi xác nhận mật khẩu không khớp", () => {
    const res = registerSchema.safeParse({ ...base, confirmPassword: "different" });
    expect(res.success).toBe(false);
    if (!res.success) {
      expect(res.error.issues.some((i) => i.path.includes("confirmPassword"))).toBe(true);
    }
  });

  it("từ chối mật khẩu ngắn hơn 8 ký tự", () => {
    expect(registerSchema.safeParse({ ...base, password: "short", confirmPassword: "short" }).success).toBe(
      false,
    );
  });

  it("từ chối mật khẩu thiếu chữ hoa hoặc ký tự đặc biệt", () => {
    expect(
      registerSchema.safeParse({ ...base, password: "lowercase12", confirmPassword: "lowercase12" })
        .success,
    ).toBe(false);
  });

  it("từ chối email sai định dạng", () => {
    expect(registerSchema.safeParse({ ...base, email: "abc" }).success).toBe(false);
  });

  it("từ chối khi bỏ trống tên hiển thị", () => {
    expect(registerSchema.safeParse({ ...base, displayName: "" }).success).toBe(false);
  });
});

describe("changePasswordSchema", () => {
  const base = {
    oldPassword: "Old@pass1",
    newPassword: "New@pass1",
    confirmNewPassword: "New@pass1",
  };

  it("chấp nhận khi hợp lệ", () => {
    expect(changePasswordSchema.safeParse(base).success).toBe(true);
  });

  it("từ chối khi xác nhận không khớp", () => {
    expect(
      changePasswordSchema.safeParse({ ...base, confirmNewPassword: "Other@1x" }).success,
    ).toBe(false);
  });

  it("từ chối mật khẩu mới không đạt độ phức tạp", () => {
    expect(
      changePasswordSchema.safeParse({ ...base, newPassword: "lowercase12", confirmNewPassword: "lowercase12" })
        .success,
    ).toBe(false);
  });
});

describe("userSchema", () => {
  it("transform snake_case → camelCase", () => {
    const parsed = userSchema.parse({
      id: "1",
      email: "a@x.com",
      display_name: "Alice",
      status: "ACTIVE",
      role: "USER",
      email_verified: false,
      created_at: "2026-01-01T00:00:00Z",
    });
    expect(parsed.displayName).toBe("Alice");
    expect(parsed.emailVerified).toBe(false);
  });
});

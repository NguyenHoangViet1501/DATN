import { describe, expect, it } from "vitest";
import { createUserSchema, resetPasswordSchema } from "./user-schema";

/**
 * Các luật ở đây phải KHỚP validation của BE (`@Pattern`/`@Size` trong CreateUserRequest và
 * ResetPasswordRequest). Lệch một luật là người dùng nhập xong mới nhận lỗi 400 từ server thay vì
 * thấy lỗi ngay tại ô nhập.
 */
describe("createUserSchema", () => {
  const base = {
    displayName: "Nguyen Van A",
    email: "a@x.com",
    role: "USER" as const,
    password: "Matkhau@1",
    confirmPassword: "Matkhau@1",
  };

  it("chấp nhận dữ liệu hợp lệ", () => {
    expect(createUserSchema.safeParse(base).success).toBe(true);
  });

  it("từ chối khi xác nhận mật khẩu không khớp", () => {
    expect(createUserSchema.safeParse({ ...base, confirmPassword: "Khac@12345" }).success).toBe(
      false,
    );
  });

  it("từ chối mật khẩu dưới 8 ký tự", () => {
    expect(
      createUserSchema.safeParse({ ...base, password: "Ma@1", confirmPassword: "Ma@1" }).success,
    ).toBe(false);
  });

  it("từ chối mật khẩu không có chữ in hoa", () => {
    expect(
      createUserSchema.safeParse({ ...base, password: "matkhau@1", confirmPassword: "matkhau@1" })
        .success,
    ).toBe(false);
  });

  it("từ chối mật khẩu không có ký tự đặc biệt", () => {
    expect(
      createUserSchema.safeParse({ ...base, password: "Matkhau123", confirmPassword: "Matkhau123" })
        .success,
    ).toBe(false);
  });

  it("từ chối email sai định dạng", () => {
    expect(createUserSchema.safeParse({ ...base, email: "abc" }).success).toBe(false);
  });

  it("từ chối khi thiếu tên hiển thị", () => {
    expect(createUserSchema.safeParse({ ...base, displayName: "" }).success).toBe(false);
  });

  /** Chỉ còn 2 vai trò sau V118; nhận vai trò lạ sẽ tạo tài khoản BE không hiểu. */
  it("từ chối vai trò không tồn tại", () => {
    expect(createUserSchema.safeParse({ ...base, role: "ACCOUNTANT" }).success).toBe(false);
  });

  it("chấp nhận vai trò ADMIN", () => {
    expect(createUserSchema.safeParse({ ...base, role: "ADMIN" }).success).toBe(true);
  });
});

describe("resetPasswordSchema", () => {
  const base = { newPassword: "Matkhau@1", confirmNewPassword: "Matkhau@1" };

  /** Quản trị viên đặt lại hộ nên KHÔNG cần mật khẩu cũ — chỉ cần 2 lần nhập khớp nhau. */
  it("chỉ cần 2 lần nhập khớp nhau, không cần mật khẩu cũ", () => {
    expect(resetPasswordSchema.safeParse(base).success).toBe(true);
  });

  it("từ chối khi 2 lần nhập khác nhau", () => {
    expect(
      resetPasswordSchema.safeParse({ ...base, confirmNewPassword: "Khac@12345" }).success,
    ).toBe(false);
  });

  it("vẫn áp cùng quy tắc độ mạnh như mọi nơi khác", () => {
    expect(
      resetPasswordSchema.safeParse({ newPassword: "yeu", confirmNewPassword: "yeu" }).success,
    ).toBe(false);
  });
});

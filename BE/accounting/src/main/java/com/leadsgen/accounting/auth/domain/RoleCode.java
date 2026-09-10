package com.leadsgen.accounting.auth.domain;

/**
 * Mã vai trò — khớp cột {@code roles.code}.
 *
 * <p>Hai mức: {@link #USER} là nhân viên nghiệp vụ (kế toán) — dùng được toàn bộ chức năng đối
 * soát; {@link #ADMIN} thêm quyền quản lý tài khoản người dùng.
 *
 * <p>V118 đã gộp vai trò ACCOUNTANT cũ vào {@link #USER}. doc/use_case_spec.md §1 vẫn mô tả 3
 * Actor — tài liệu cần sửa lại cho khớp.
 *
 * <p>Spring Security quy ước authority của role có tiền tố {@code ROLE_} ({@code hasRole('ADMIN')}
 * so khớp authority {@code ROLE_ADMIN}) — dùng {@link #authority()} thay vì tự nối chuỗi.
 */
public enum RoleCode {
  USER,
  ADMIN;

  public static final String PREFIX = "ROLE_";

  public String authority() {
    return PREFIX + name();
  }
}

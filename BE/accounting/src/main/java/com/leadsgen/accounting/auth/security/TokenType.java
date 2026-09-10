package com.leadsgen.accounting.auth.security;

/**
 * Loại token, lưu ở claim {@code typ}.
 *
 * <p>Bắt buộc phải phân biệt: nếu không, refresh token (hạn dài) có thể dùng thay access token để
 * gọi API, biến hạn 15 phút thành 7 ngày.
 */
public enum TokenType {
  ACCESS,
  REFRESH
}

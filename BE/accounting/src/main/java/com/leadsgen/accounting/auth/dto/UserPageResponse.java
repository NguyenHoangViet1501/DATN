package com.leadsgen.accounting.auth.dto;

import java.util.List;

/** Trang danh sách tài khoản (§1.16 shape response phân trang). */
public record UserPageResponse(
    List<UserResponse> items, int page, int size, long totalElements, int totalPages) {}

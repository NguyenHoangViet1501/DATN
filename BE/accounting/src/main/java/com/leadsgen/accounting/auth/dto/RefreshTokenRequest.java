package com.leadsgen.accounting.auth.dto;

import jakarta.validation.constraints.NotBlank;

/** Body của {@code POST /api/v1/auth/refresh} và {@code /logout}. */
public record RefreshTokenRequest(@NotBlank String refreshToken) {}

package com.leadsgen.accounting.location.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

/**
 * Cập nhật cờ EU theo tag (mỗi tag gồm nhiều location → set đồng loạt). Wire JSON snake_case.
 * Dùng cho màn Quản lý xưởng khi bấm "Lưu" sau khi chỉnh checkbox EU.
 */
public record UpdateLocationEuRequest(@NotEmpty List<@Valid TagEuFlag> items) {

  /** Cờ EU cho 1 tag. */
  public record TagEuFlag(@NotBlank String tag, boolean eu) {}
}

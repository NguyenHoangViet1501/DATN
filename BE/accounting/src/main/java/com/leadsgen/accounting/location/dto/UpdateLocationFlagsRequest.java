package com.leadsgen.accounting.location.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

/**
 * Cap nhat co EU/US theo tag. JSON key -> snake_case.
 */
public record UpdateLocationFlagsRequest(@NotEmpty List<@Valid TagFlags> items) {

  /** Co EU va US cho 1 tag. */
  public record TagFlags(
      @NotBlank String tag,
      boolean eu,
      boolean us
  ) {}
}

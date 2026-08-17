package com.leadsgen.accounting.location.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

/**
 * Cap nhat co EU/US/UK theo tag. JSON key -> snake_case.
 */
public record UpdateLocationFlagsRequest(@NotEmpty List<@Valid TagFlags> items) {

  /** Co EU, US va UK cho 1 tag (loai tru nhau: nhieu nhat 1 co bat). */
  public record TagFlags(
      @NotBlank String tag,
      boolean eu,
      boolean us,
      boolean uk
  ) {}
}

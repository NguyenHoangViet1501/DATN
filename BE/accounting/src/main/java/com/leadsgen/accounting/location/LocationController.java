package com.leadsgen.accounting.location;

import com.leadsgen.accounting.location.dto.LocationResponse;
import com.leadsgen.accounting.location.dto.UpdateLocationEuRequest;
import com.leadsgen.accounting.shared.web.ApiResponse;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Danh sách xưởng (location) cho trang Quản lý xưởng. */
@RestController
@RequestMapping("/api/v1/locations")
@RequiredArgsConstructor
public class LocationController {

  private final LocationService locationService;

  /** GET /api/v1/locations — location có tag (bỏ tag NULL), sắp theo tag → name. */
  @GetMapping
  public ApiResponse<List<LocationResponse>> list() {
    return ApiResponse.ok(locationService.listTagged());
  }

  /** PATCH /api/v1/locations/eu-flags — đặt cờ EU theo tag, trả danh sách gom nhóm đã cập nhật. */
  @PatchMapping("/eu-flags")
  public ApiResponse<List<LocationResponse>> updateEuFlags(
      @Valid @RequestBody UpdateLocationEuRequest request) {
    return ApiResponse.ok(locationService.updateEuFlags(request));
  }
}

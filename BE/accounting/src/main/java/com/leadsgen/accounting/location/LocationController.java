package com.leadsgen.accounting.location;

import com.leadsgen.accounting.location.dto.LocationResponse;
import com.leadsgen.accounting.location.dto.UpdateLocationFlagsRequest;
import com.leadsgen.accounting.shared.web.ApiResponse;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller xu ly thong tin location/xuong cho trang Quan ly xuong.
 */
@RestController
@RequestMapping("/api/v1/locations")
@RequiredArgsConstructor
public class LocationController {

  private final LocationService locationService;

  /** GET /api/v1/locations - location co tag (bo tag NULL), sap theo tag -> name. */
  @GetMapping
  public ApiResponse<List<LocationResponse>> list() {
    return ApiResponse.ok(locationService.listTagged());
  }

  /** PATCH /api/v1/locations/flags - dat co EU/US theo tag. */
  @PatchMapping("/flags")
  public ApiResponse<List<LocationResponse>> updateFlags(
      @Valid @RequestBody UpdateLocationFlagsRequest request) {
    return ApiResponse.ok(locationService.updateFlags(request));
  }
}

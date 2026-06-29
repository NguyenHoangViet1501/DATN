package com.leadsgen.accounting.tax.us;

import com.leadsgen.accounting.shared.web.ApiResponse;
import com.leadsgen.accounting.tax.us.dto.UsTaxRateResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Quản lý tax — thuế suất bán hàng theo bang US. Đợt này: xem bảng tham chiếu. */
@RestController
@RequestMapping("/api/v1/tax/us/rates")
@RequiredArgsConstructor
public class UsTaxRateController {

  private final UsTaxRateService usTaxRateService;

  /** GET /api/v1/tax/us/rates — toàn bộ thuế suất US (bảng tham chiếu theo bang). */
  @GetMapping
  public ApiResponse<List<UsTaxRateResponse>> list() {
    return ApiResponse.ok(usTaxRateService.listRates());
  }
}

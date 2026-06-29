package com.leadsgen.accounting.tax.eu;

import com.leadsgen.accounting.shared.web.ApiResponse;
import com.leadsgen.accounting.tax.eu.dto.EuTaxRateResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Quản lý tax — thuế suất EU (IOSS). Đợt này: xem bảng tham chiếu. */
@RestController
@RequestMapping("/api/v1/tax/eu/rates")
@RequiredArgsConstructor
public class EuTaxRateController {

  private final EuTaxRateService euTaxRateService;

  /** GET /api/v1/tax/eu/rates — toàn bộ thuế suất EU (bảng tham chiếu ~28 nước). */
  @GetMapping
  public ApiResponse<List<EuTaxRateResponse>> list() {
    return ApiResponse.ok(euTaxRateService.listRates());
  }
}

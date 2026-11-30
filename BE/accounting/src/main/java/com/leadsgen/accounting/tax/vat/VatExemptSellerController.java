package com.leadsgen.accounting.tax.vat;

import com.leadsgen.accounting.shared.web.ApiResponse;
import com.leadsgen.accounting.tax.vat.dto.CreateVatExemptSellerRequest;
import com.leadsgen.accounting.tax.vat.dto.VatExemptSellerResponse;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Quản lý tax — seller miễn VAT: xem (approved), xoá mềm, thêm tay. */
@RestController
@RequestMapping("/api/v1/tax/vat-exempt-sellers")
@RequiredArgsConstructor
public class VatExemptSellerController {

  private final VatExemptSellerService vatExemptSellerService;

  /** GET — danh sách seller miễn VAT đang approved (sắp theo tên công ty). */
  @GetMapping
  public ApiResponse<List<VatExemptSellerResponse>> list() {
    return ApiResponse.ok(vatExemptSellerService.listApproved());
  }

  /** POST — thêm seller miễn VAT thủ công (chỉ bắt buộc user_id). CHỈ ADMIN — nút "Thêm seller". */
  @PreAuthorize("hasRole('ADMIN')")
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<VatExemptSellerResponse> create(
      @Valid @RequestBody CreateVatExemptSellerRequest request) {
    return ApiResponse.ok(vatExemptSellerService.addManual(request));
  }

  /**
   * DELETE /{id} — xoá mềm 1 seller (chuyển state 'deleted'). CHỈ ADMIN.
   *
   * <p>Xoá mềm nhưng vẫn ảnh hưởng nghiệp vụ thật: seller bị bỏ khỏi danh sách miễn VAT sẽ bị tính
   * thuế khi đối soát.
   */
  @PreAuthorize("hasRole('ADMIN')")
  @DeleteMapping("/{id}")
  public ApiResponse<VatExemptSellerResponse> softDelete(@PathVariable String id) {
    return ApiResponse.ok(vatExemptSellerService.softDelete(id));
  }
}

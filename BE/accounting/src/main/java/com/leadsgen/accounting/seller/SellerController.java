package com.leadsgen.accounting.seller;

import com.leadsgen.accounting.seller.dto.SellerImportResultResponse;
import com.leadsgen.accounting.seller.dto.SellerTierPageResponse;
import com.leadsgen.accounting.seller.dto.SellerTierPreviewResponse;
import com.leadsgen.accounting.shared.web.ApiResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Trang quản lý seller: xem tier theo kỳ (phân trang + tìm kiếm). */
@RestController
@RequestMapping("/api/v1/sellers")
@RequiredArgsConstructor
public class SellerController {

  private static final int MAX_SIZE = 100;

  private final SellerService sellerService;

  /**
   * GET /api/v1/sellers?page=0&size=20&q=&tier= — danh sách kỳ tier seller (mới nhất theo
   * effective_from). {@code tier} (0–6) lọc đúng bậc, bỏ trống = mọi bậc.
   */
  @GetMapping
  public ApiResponse<SellerTierPageResponse> list(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) String q,
      @RequestParam(required = false) Integer tier,
      @RequestParam(required = false) String month) {
    int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
    return ApiResponse.ok(sellerService.listTiers(Math.max(page, 0), safeSize, q, tier, month));
  }

  /**
   * POST /api/v1/sellers/import — upload file CSV tier seller (user_tier.csv). ĐỒNG BỘ: nạp và trả
   * kết quả ngay. CHỈ ADMIN — nút "Import File Tier" trên trang Quản lý seller.
   */
  @PreAuthorize("hasRole('ADMIN')")
  @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ApiResponse<SellerImportResultResponse> importSellers(
      @RequestParam("file") MultipartFile file) throws IOException {
    return ApiResponse.ok(sellerService.importSellers(file.getBytes()));
  }

  /**
   * POST /oracle/preview — query Oracle tier seller để xem trước (không đổi dữ liệu). CHỈ ADMIN.
   *
   * <p>Bước xem trước tuy không ghi gì nhưng vẫn chặn: nó là bước ĐẦU của nút "Tự động cập nhật
   * (Oracle)", mở cho kế toán viên thì họ bấm được nút rồi mới nhận 403 ở bước áp dụng.
   */
  @PreAuthorize("hasRole('ADMIN')")
  @PostMapping("/oracle/preview")
  public ApiResponse<SellerTierPreviewResponse> previewOracle() {
    return ApiResponse.ok(sellerService.previewOracleTiers());
  }

  /**
   * POST /oracle — cập nhật tier seller lấy trực tiếp từ Oracle (đồng bộ, logic như import CSV).
   * CHỈ ADMIN — bước áp dụng của nút "Tự động cập nhật (Oracle)".
   */
  @PreAuthorize("hasRole('ADMIN')")
  @PostMapping("/oracle")
  public ApiResponse<SellerImportResultResponse> importOracle() {
    return ApiResponse.ok(sellerService.importSellersFromOracle());
  }

  /**
   * DELETE /{id} — xoá mềm 1 kỳ tier seller (import tay sai); ẩn khỏi danh sách + đối soát.
   * CHỈ ADMIN.
   *
   * <p>Xoá mềm nhưng vẫn là mất dữ liệu về mặt nghiệp vụ: kỳ tier bị ẩn sẽ không còn được dùng khi
   * đối soát, làm sai giá base của seller đó.
   */
  @PreAuthorize("hasRole('ADMIN')")
  @DeleteMapping("/{id}")
  public ApiResponse<Void> softDelete(@PathVariable Long id) {
    sellerService.softDeleteTier(id);
    return ApiResponse.ok(null);
  }
}

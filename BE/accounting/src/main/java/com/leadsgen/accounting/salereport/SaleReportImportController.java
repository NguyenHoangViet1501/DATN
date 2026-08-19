package com.leadsgen.accounting.salereport;

import com.leadsgen.accounting.reconciliation.CheckDetailService;
import com.leadsgen.accounting.reconciliation.RefundImportService;
import com.leadsgen.accounting.reconciliation.RevenueReconciliationService;
import com.leadsgen.accounting.reconciliation.dto.CheckDetailFilter;
import com.leadsgen.accounting.reconciliation.dto.CheckDetailPageResponse;
import com.leadsgen.accounting.reconciliation.dto.CheckDetailRow;
import com.leadsgen.accounting.reconciliation.dto.FactorySummaryResponse;
import com.leadsgen.accounting.reconciliation.dto.ImportReconcileResponse;
import com.leadsgen.accounting.reconciliation.dto.LineCorrectionSummary;
import com.leadsgen.accounting.reconciliation.dto.LineReconResponse;
import com.leadsgen.accounting.reconciliation.dto.OrderReconPageResponse;
import com.leadsgen.accounting.reconciliation.dto.PaymentDateRange;
import com.leadsgen.accounting.reconciliation.dto.ReconciliationResponse;
import com.leadsgen.accounting.reconciliation.dto.RepriceSummary;
import com.leadsgen.accounting.reconciliation.dto.SellerDailySummaryResponse;
import com.leadsgen.accounting.reconciliation.dto.SellerNoteRequest;
import com.leadsgen.accounting.reconciliation.dto.SellerSummaryResponse;
import com.leadsgen.accounting.salereport.domain.SaleReportImportJob;
import com.leadsgen.accounting.salereport.dto.SaleReportImportJobPageResponse;
import com.leadsgen.accounting.salereport.dto.SaleReportImportJobResponse;
import com.leadsgen.accounting.salereport.dto.SaleReportJobRenameRequest;
import com.leadsgen.accounting.salereport.dto.SaleReportOrderPageResponse;
import com.leadsgen.accounting.shared.web.ApiResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Import file Sale report theo cơ chế ASYNC (§1.21): POST nhận file → trả 202 + job_id, import chạy
 * nền. Client poll GET /{jobId} để xem tiến độ/kết quả.
 */
@RestController
@RequestMapping("/api/v1/sale-report-imports")
@RequiredArgsConstructor
public class SaleReportImportController {

  private static final int MAX_SIZE = 100;

  private final SaleReportImportJobService jobService;
  private final SaleReportRecordService recordService;
  private final RevenueReconciliationService reconciliationService;
  private final CheckDetailService checkDetailService;
  private final RefundImportService refundImportService;

  @GetMapping
  public ApiResponse<SaleReportImportJobPageResponse> list(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "10") int size,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      @RequestParam(defaultValue = "false") boolean completed,
      @RequestParam(required = false) String name) {
    int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
    return ApiResponse.ok(
        jobService.listJobs(Math.max(page, 0), safeSize, from, to, completed, name));
  }

  /** Đánh dấu 1 lần đối soát ĐÃ HOÀN THÀNH (chuyển sang tab đã hoàn thành). */
  @PutMapping("/{jobId}/complete")
  public ApiResponse<Void> completeReconciliation(@PathVariable UUID jobId) {
    jobService.setCompleted(jobId, true);
    return ApiResponse.ok(null);
  }

  /** PUT /{jobId}/name — đổi tên hiển thị của job (mặc định lấy theo tên file import). */
  @PutMapping("/{jobId}/name")
  public ApiResponse<Void> rename(
      @PathVariable UUID jobId, @Valid @RequestBody SaleReportJobRenameRequest request) {
    jobService.rename(jobId, request.name().trim());
    return ApiResponse.ok(null);
  }

  /** Đưa 1 lần đối soát VỀ chưa hoàn thành. */
  @PutMapping("/{jobId}/reopen")
  public ApiResponse<Void> reopenReconciliation(@PathVariable UUID jobId) {
    jobService.setCompleted(jobId, false);
    return ApiResponse.ok(null);
  }

  /**
   * DELETE /{jobId} — xoá MỀM 1 lần đối soát (ẩn khỏi danh sách, giữ dữ liệu đã import). Đối soát ĐÃ
   * HOÀN THÀNH trả 422.
   */
  @DeleteMapping("/{jobId}")
  public ApiResponse<Void> softDelete(@PathVariable UUID jobId) {
    jobService.softDelete(jobId);
    return ApiResponse.ok(null);
  }

  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<ApiResponse<SaleReportImportJobResponse>> submit(
      @RequestParam("file") MultipartFile file,
      @RequestParam(value = "paymentFile", required = false) MultipartFile paymentFile)
      throws IOException {
    byte[] paymentContent =
        paymentFile == null || paymentFile.isEmpty() ? null : paymentFile.getBytes();
    SaleReportImportJob job =
        jobService.submit(file.getBytes(), file.getOriginalFilename(), paymentContent);
    URI statusUri =
        ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(job.getId())
            .toUri();
    return ResponseEntity.accepted()
        .location(statusUri)
        .body(ApiResponse.ok(SaleReportImportJobResponse.from(job)));
  }

  @GetMapping("/{jobId}")
  public ApiResponse<SaleReportImportJobResponse> status(@PathVariable UUID jobId) {
    return ApiResponse.ok(jobService.getJobResponse(jobId));
  }

  /**
   * Upload file → import ĐỒNG BỘ rồi đối soát LUÔN, trả kết quả trong 1 lần gọi (test/đối soát
   * nhanh). Khác POST thường (async + poll). Phù hợp file nhỏ/vừa.
   */
  @PostMapping(path = "/reconcile", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ApiResponse<ImportReconcileResponse> importAndReconcile(
      @RequestParam("file") MultipartFile file,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size)
      throws IOException {
    int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
    return ApiResponse.ok(
        jobService.importAndReconcile(
            file.getBytes(), file.getOriginalFilename(), Math.max(page, 0), safeSize));
  }

  /**
   * Dữ liệu đã lưu của 1 lần import, gom theo order (phân trang theo order). Lọc theo {@code
   * partner} (partner_name) khi truyền — bỏ trống = mọi partner.
   */
  @GetMapping("/{jobId}/records")
  public ApiResponse<SaleReportOrderPageResponse> records(
      @PathVariable UUID jobId,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) String partner,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String orderId,
      @RequestParam(required = false) String sellerId,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
    return ApiResponse.ok(
        recordService.ordersForJob(
            jobId, Math.max(page, 0), safeSize, partner, status, orderId, sellerId, from, to));
  }

  /** Danh sách partner (distinct) có trong 1 job — đổ vào dropdown lọc trên trang chi tiết. */
  @GetMapping("/{jobId}/partners")
  public ApiResponse<List<String>> partners(@PathVariable UUID jobId) {
    return ApiResponse.ok(recordService.partnersForJob(jobId));
  }

  /**
   * XEM CHÊNH LỆCH GIÁ THEO TIER (what-if, KHÔNG ghi DB): tính LẠI đối soát các đơn của 1 {@code
   * sellerId} như thể seller đó ở {@code targetTier} (0..5) thay vì tier theo lịch sử — để so giá
   * khi đổi tier. Dùng chung công thức đối soát hiện có; trả cùng shape với /reconciliation-results
   * (order-level + line lồng trong) để FE dựng bảng giống trang chi tiết.
   */
  @GetMapping("/{jobId}/tier-diff-preview")
  public ApiResponse<OrderReconPageResponse> tierDiffPreview(
      @PathVariable UUID jobId,
      @RequestParam String sellerId,
      @RequestParam int targetTier,
      @RequestParam(required = false) String orderId,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
    return ApiResponse.ok(
        reconciliationService.previewSellerTierDiff(
            jobId, sellerId, targetTier, orderId, Math.max(page, 0), safeSize));
  }

  /** Đối soát doanh thu (B1) của 1 lần import: doanh thu theo ngày + đối soát từng order (LIVE). */
  @GetMapping("/{jobId}/reconciliation")
  public ApiResponse<ReconciliationResponse> reconciliation(
      @PathVariable UUID jobId,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
    return ApiResponse.ok(reconciliationService.reconcile(jobId, Math.max(page, 0), safeSize));
  }

  /**
   * Kết quả đối soát ĐÃ LƯU (snapshot order-level) của 1 job — cho trang chi tiết ghép cạnh dữ liệu
   * report. Đọc từ bảng (không tính lại) nên ổn định dù giá đổi sau này; sắp theo order_id khớp thứ
   * tự /records để FE merge theo trang.
   */
  @GetMapping("/{jobId}/reconciliation-results")
  public ApiResponse<OrderReconPageResponse> reconciliationResults(
      @PathVariable UUID jobId,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) String partner,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String orderId,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
    return ApiResponse.ok(
        reconciliationService.storedResults(
            jobId, Math.max(page, 0), safeSize, partner, status, orderId, from, to));
  }

  /**
   * Snapshot đối soát theo TỪNG DÒNG (đã lưu) cho các order ở trang (page,size) — FE ghép theo
   * (order, package, seq, sku) để hiện base/ship/tổng tự tính per-line giống bảng tính kế toán.
   */
  @GetMapping("/{jobId}/reconciliation-line-results")
  public ApiResponse<List<LineReconResponse>> reconciliationLineResults(
      @PathVariable UUID jobId,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) String partner,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String orderId,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
    return ApiResponse.ok(
        reconciliationService.storedLineResults(
            jobId, Math.max(page, 0), safeSize, partner, status, orderId, from, to));
  }

  /**
   * Xuất CSV kết quả đối soát đã lưu của 1 job. {@code mismatchOnly=true} → chỉ đơn chưa khớp
   * (status != MATCHED). Lọc theo {@code partner} khi truyền. Trả file đính kèm (UTF-8, có BOM cho
   * Excel).
   */
  @GetMapping("/{jobId}/reconciliation-results/export")
  public ResponseEntity<byte[]> exportReconciliationResults(
      @PathVariable UUID jobId,
      @RequestParam(required = false) String partner,
      @RequestParam(defaultValue = "false") boolean mismatchOnly,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    byte[] csv = reconciliationService.exportResultsCsv(jobId, partner, mismatchOnly, from, to);
    String filename =
        "doi-soat" + (mismatchOnly ? "-chua-khop" : "-tat-ca") + "_" + dateSuffix(jobId, from, to)
            + ".csv";
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
        .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
        .body(csv);
  }

  /**
   * BỔ SUNG payment_history cho 1 job đã đối soát (độc lập với import): chỉ cập nhật order CÓ trong
   * file, không reset order khác. Trả số order được cập nhật.
   */
  @PostMapping(path = "/{jobId}/payment-history", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ApiResponse<Integer> supplementPaymentHistory(
      @PathVariable UUID jobId, @RequestParam("file") MultipartFile file) throws IOException {
    return ApiResponse.ok(reconciliationService.supplementPaymentHistory(jobId, file.getBytes()));
  }

  /**
   * Import file "đơn chưa khớp" đã sửa lại số tự tính (Base/Ship/Tax/Scan tính): ghi đè đúng dòng +
   * đánh dấu đã sửa tay rồi tính lại trạng thái order. Trả thống kê (số dòng sửa, order khớp lại).
   */
  @PostMapping(
      path = "/{jobId}/reconciliation-line-corrections",
      consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ApiResponse<LineCorrectionSummary> importLineCorrections(
      @PathVariable UUID jobId, @RequestParam("file") MultipartFile file) throws IOException {
    return ApiResponse.ok(reconciliationService.importLineCorrections(jobId, file.getBytes()));
  }

  /**
   * Import file "Order Remake List" (cột Order ID + Old FF ID): loại package CŨ bị remade khỏi đối
   * soát của job (cộng dồn) rồi tính lại. Trả số package remade thuộc kỳ đã lưu.
   */
  @PostMapping(path = "/{jobId}/remakes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ApiResponse<Integer> importRemakes(
      @PathVariable UUID jobId, @RequestParam("file") MultipartFile file) throws IOException {
    return ApiResponse.ok(reconciliationService.importRemakes(jobId, file.getBytes()));
  }

  /**
   * ĐỐI SOÁT LẠI PHẦN LỆCH theo bảng giá hiện tại (dùng khi vừa bổ sung bảng giá còn thiếu). Chỉ
   * đụng đơn CHƯA khớp và CHƯA sửa tay; đơn đã sửa tier còn lệch thì tính theo đúng tier đã sửa.
   */
  @PostMapping("/{jobId}/reprice")
  public ApiResponse<RepriceSummary> reprice(@PathVariable UUID jobId) {
    return ApiResponse.ok(reconciliationService.repriceWithCurrentPrices(jobId));
  }

  /** Đọc báo cáo Seller của job. Lọc theo payment_date khi {@code from}/{@code to} != null. */
  @GetMapping("/{jobId}/seller-summaries")
  public ApiResponse<List<SellerSummaryResponse>> sellerSummaries(
      @PathVariable UUID jobId,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    return ApiResponse.ok(reconciliationService.storedSellerSummaries(jobId, from, to));
  }

  /** Đọc báo cáo Seller theo ngày của job. Lọc theo payment_date khi {@code from}/{@code to} != null. */
  @GetMapping("/{jobId}/seller-daily-summaries")
  public ApiResponse<List<SellerDailySummaryResponse>> sellerDailySummaries(
      @PathVariable UUID jobId,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    return ApiResponse.ok(reconciliationService.storedSellerDailySummaries(jobId, from, to));
  }

  /**
   * Khoảng payment_date (min–max) của job — để FE đặt tên file khi xuất báo cáo nhóm xưởng lúc KHÔNG
   * lọc ngày (bảng đó dựng CSV client-side, không tự suy được min–max từ dữ liệu).
   */
  @GetMapping("/{jobId}/payment-date-range")
  public ApiResponse<PaymentDateRange> paymentDateRange(@PathVariable UUID jobId) {
    return ApiResponse.ok(reconciliationService.paymentDateRange(jobId));
  }

  /**
   * Đọc báo cáo xưởng của job: số lượng và doanh thu tự tính của từng xưởng. Lọc theo payment_date
   * khi {@code from}/{@code to} != null.
   */
  @GetMapping("/{jobId}/factory-summaries")
  public ApiResponse<List<FactorySummaryResponse>> factorySummaries(
      @PathVariable UUID jobId,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    return ApiResponse.ok(reconciliationService.getFactorySummaries(jobId, from, to));
  }

  /**
   * Import file refund cho 1 job (gom Refund quantity + Amount refund vào báo cáo nhóm xưởng). Chỉ
   * nhận dòng Refund Type=refund; re-import = ghi đè. Trả số dòng refund đã lưu.
   */
  @PostMapping(path = "/{jobId}/refunds", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ApiResponse<Integer> importRefunds(
      @PathVariable UUID jobId, @RequestParam("file") MultipartFile file) throws IOException {
    return ApiResponse.ok(refundImportService.importRefunds(jobId, file.getBytes()));
  }

  /** Lưu ghi chú (note) cho 1 order trong báo cáo Check detail của job. */
  @PutMapping("/{jobId}/check-detail/{orderId}/note")
  public ApiResponse<Void> saveCheckDetailNote(
      @PathVariable UUID jobId,
      @PathVariable String orderId,
      @Valid @RequestBody SellerNoteRequest request) {
    checkDetailService.saveNote(jobId, orderId, request.note());
    return ApiResponse.ok(null);
  }

  /**
   * Báo cáo "Check detail" phân trang (đối soát theo order, cột sup gom theo tag xưởng). Lọc theo
   * payment_date khi {@code from}/{@code to} != null. Phân trang server-side (20 order/trang mặc
   * định) để giảm payload và tránh FE render quá nhiều dòng cùng lúc.
   */
  @GetMapping("/{jobId}/check-detail")
  public ApiResponse<CheckDetailPageResponse> checkDetail(
      @PathVariable UUID jobId,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) String search,
      @RequestParam(required = false) List<String> sellerIds,
      @RequestParam(required = false) List<String> notes,
      @RequestParam(required = false) List<String> sups,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) List<LocalDate> paymentDates,
      @RequestParam(required = false) List<java.math.BigDecimal> buyerPaidSelfs,
      @RequestParam(required = false) List<java.math.BigDecimal> buyerPaidActuals,
      @RequestParam(required = false) List<java.math.BigDecimal> cls,
      @RequestParam(required = false) List<java.math.BigDecimal> totalSelfWithFees,
      @RequestParam(required = false) List<java.math.BigDecimal> buyerPaidCmss,
      @RequestParam(required = false) List<java.math.BigDecimal> diffSelfCmss,
      @RequestParam(required = false) List<java.math.BigDecimal> scanlabels,
      @RequestParam(required = false) List<java.math.BigDecimal> discounts,
      @RequestParam(required = false) List<java.math.BigDecimal> sellerPaidReports,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
    CheckDetailFilter filter = new CheckDetailFilter(
        from, to, search, sellerIds, notes, sups, paymentDates, buyerPaidSelfs, buyerPaidActuals, cls,
        totalSelfWithFees, buyerPaidCmss, diffSelfCmss, scanlabels, discounts, sellerPaidReports);
    return ApiResponse.ok(
        checkDetailService.getCheckDetailPaged(jobId, filter, Math.max(page, 0), safeSize));
  }

  /** Xuất Excel (.xlsx có màu) báo cáo Check detail. Lọc theo payment_date khi từ/đến != null. */
  @GetMapping("/{jobId}/check-detail/export")
  public ResponseEntity<byte[]> exportCheckDetail(
      @PathVariable UUID jobId,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    byte[] xlsx = checkDetailService.exportXlsx(jobId, from, to);
    String filename = "check-detail_" + dateSuffix(jobId, from, to) + ".xlsx";
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
        .contentType(
            MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
        .body(xlsx);
  }

  /** Lưu ghi chú (note) cho 1 seller trong báo cáo Seller của job. */
  @PutMapping("/{jobId}/seller-summaries/{sellerId}/note")
  public ApiResponse<Void> saveSellerNote(
      @PathVariable UUID jobId,
      @PathVariable String sellerId,
      @Valid @RequestBody SellerNoteRequest request) {
    reconciliationService.saveSellerNote(jobId, sellerId, request.note());
    return ApiResponse.ok(null);
  }

  /** Xuất CSV báo cáo Seller của job (lọc theo payment_date như endpoint đọc). */
  @GetMapping("/{jobId}/seller-summaries/export")
  public ResponseEntity<byte[]> exportSellerSummaries(
      @PathVariable UUID jobId,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    byte[] csv = reconciliationService.exportSellerSummariesCsv(jobId, from, to);
    String filename = "bao-cao-seller_" + dateSuffix(jobId, from, to) + ".csv";
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
        .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
        .body(csv);
  }

  /** Xuất Excel báo cáo Seller theo ngày (cùng cấu trúc bảng trên FE). */
  @GetMapping("/{jobId}/seller-daily-summaries/export")
  public ResponseEntity<byte[]> exportSellerDailySummaries(
      @PathVariable UUID jobId,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    byte[] xlsx = reconciliationService.exportSellerDailySummariesExcel(jobId, from, to);
    String filename = "bao-cao-seller-theo-ngay_" + dateSuffix(jobId, from, to) + ".xlsx";
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
        .contentType(MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
        .body(xlsx);
  }

  private static final DateTimeFormatter FILE_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

  /**
   * Hậu tố NGÀY cho tên file xuất, phản ánh đúng payment_date của dữ liệu: có lọc → dùng from/to
   * (from==to → 1 ngày); không lọc → khoảng min–max payment_date của job. Job chưa có payment_date →
   * fallback về jobId để tên file không rỗng. {@code to} là ngày người dùng chọn (inclusive) nên
   * hiển thị nguyên văn.
   */
  private String dateSuffix(UUID jobId, LocalDate from, LocalDate to) {
    LocalDate lo = from;
    LocalDate hi = to;
    if (lo == null || hi == null) {
      PaymentDateRange range = reconciliationService.paymentDateRange(jobId);
      if (lo == null) {
        lo = range.min();
      }
      if (hi == null) {
        hi = range.max();
      }
    }
    if (lo == null && hi == null) {
      return jobId.toString();
    }
    if (lo != null && hi != null && !lo.equals(hi)) {
      return FILE_DATE.format(lo) + "_den_" + FILE_DATE.format(hi);
    }
    return FILE_DATE.format(lo != null ? lo : hi);
  }
}

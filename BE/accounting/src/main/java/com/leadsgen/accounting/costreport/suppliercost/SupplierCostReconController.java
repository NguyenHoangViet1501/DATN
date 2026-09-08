package com.leadsgen.accounting.costreport.suppliercost;

import com.leadsgen.accounting.costreport.dto.CostInvoiceSummaryResponse;
import com.leadsgen.accounting.costreport.dto.WorkshopApplyResult;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostImportJob;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierReconStatus;
import com.leadsgen.accounting.costreport.suppliercost.dto.SupplierCostJobPageResponse;
import com.leadsgen.accounting.costreport.suppliercost.dto.SupplierCostJobResponse;
import com.leadsgen.accounting.costreport.suppliercost.dto.SupplierCostNoteRequest;
import com.leadsgen.accounting.costreport.suppliercost.dto.SupplierCostPriceWindowResponse;
import com.leadsgen.accounting.costreport.suppliercost.dto.SupplierCostRecordPageResponse;
import com.leadsgen.accounting.costreport.suppliercost.dto.SupplierCostRenameRequest;
import com.leadsgen.accounting.costreport.suppliercost.dto.SupplierCostSupplementBatchResponse;
import com.leadsgen.accounting.costreport.suppliercost.dto.SupplierCostSupplementDetailPageResponse;
import com.leadsgen.accounting.costreport.suppliercost.dto.SupplierCostWindowRecalcRequest;
import com.leadsgen.accounting.costreport.suppliercost.dto.SupplierCostWindowRecalcResponse;
import com.leadsgen.accounting.costreport.suppliercost.export.SupplierCostCsvWriter;
import com.leadsgen.accounting.shared.web.ApiResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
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
 * ĐỐI SOÁT GIÁ VỐN TỰ TÍNH — endpoint RIÊNG, không dùng chung với đối soát giá vốn cũ ({@code
 * /api/v1/cost-report-imports}).
 *
 * <p>Hai bước: (1) POST Sale report → 202 + job_id, tính nền theo bảng giá trả sup; (2) POST file
 * invoice xưởng vào job đó để ra chênh lệch theo package.
 */
@RestController
@RequestMapping("/api/v1/supplier-cost-recons")
@RequiredArgsConstructor
public class SupplierCostReconController {

  private static final int MAX_SIZE = 100;

  private final SupplierCostJobService jobService;
  private final SupplierCostInvoiceSummaryService invoiceSummaryService;
  private final SupplierCostSupplementHistoryService supplementHistoryService;
  private final SupplierCostWindowRecalcService windowRecalcService;

  /**
   * POST — nạp Sale report (bắt buộc) + file invoice xưởng (tuỳ chọn, áp luôn sau khi tính). Giá
   * của mỗi đơn tra theo payment_date của chính đơn đó.
   */
  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<ApiResponse<SupplierCostJobResponse>> submit(
      @RequestParam("file") MultipartFile file,
      @RequestParam(value = "workshopFile", required = false) MultipartFile workshopFile)
      throws IOException {
    boolean hasWorkshop = workshopFile != null && !workshopFile.isEmpty();
    SupplierCostImportJob job =
        jobService.submit(
            file.getBytes(),
            file.getOriginalFilename(),
            hasWorkshop ? workshopFile.getBytes() : null,
            hasWorkshop ? workshopFile.getOriginalFilename() : null);
    URI statusUri =
        ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(job.getId())
            .toUri();
    return ResponseEntity.accepted()
        .location(statusUri)
        .body(ApiResponse.ok(SupplierCostJobResponse.from(job)));
  }

  /** GET — lịch sử các lần đối soát (mới nhất trước), lọc ngày + tên file. */
  @GetMapping
  public ApiResponse<SupplierCostJobPageResponse> list(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "10") int size,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      @RequestParam(required = false) Boolean completed,
      @RequestParam(required = false) String q) {
    Page<SupplierCostImportJob> result =
        jobService.list(Math.max(page, 0), safeSize(size), from, to, completed, q);
    return ApiResponse.ok(
        new SupplierCostJobPageResponse(
            result.getContent().stream().map(SupplierCostJobResponse::from).toList(),
            result.getNumber(),
            result.getSize(),
            result.getTotalElements(),
            result.getTotalPages()));
  }

  @GetMapping("/{jobId}")
  public ApiResponse<SupplierCostJobResponse> status(@PathVariable UUID jobId) {
    return ApiResponse.ok(SupplierCostJobResponse.from(jobService.get(jobId)));
  }

  /**
   * GET — dòng đối soát của 1 lần chạy + hàng tổng. Lọc: trạng thái package · order · package ·
   * invoice no. · khoảng payment_date.
   */
  @GetMapping("/{jobId}/records")
  public ApiResponse<SupplierCostRecordPageResponse> records(
      @PathVariable UUID jobId,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) SupplierReconStatus status,
      @RequestParam(required = false) String orderId,
      @RequestParam(required = false) String packageId,
      @RequestParam(required = false) String invoiceNo,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      @RequestParam(required = false) List<BigDecimal> totalDiffs,
      @RequestParam(required = false) List<String> notes,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          List<LocalDate> paymentDates,
      @RequestParam(required = false) List<String> partners) {
    SupplierCostRecordQuery query =
        new SupplierCostRecordQuery(
            jobId,
            Math.max(page, 0),
            safeSize(size),
            orderId,
            packageId,
            status,
            invoiceNo,
            from,
            to,
            totalDiffs,
            notes,
            paymentDates,
            partners);
    return ApiResponse.ok(jobService.records(query));
  }

  /**
   * GET — xuất CSV các dòng đối soát theo CÙNG bộ lọc của bảng (không phân trang). Tên file kèm tên
   * lần đối soát để tải nhiều lần về cùng thư mục vẫn phân biệt được.
   */
  @GetMapping("/{jobId}/records/export")
  public ResponseEntity<byte[]> exportRecords(
      @PathVariable UUID jobId,
      @RequestParam(required = false) SupplierReconStatus status,
      @RequestParam(required = false) String orderId,
      @RequestParam(required = false) String packageId,
      @RequestParam(required = false) String invoiceNo,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      @RequestParam(required = false) List<BigDecimal> totalDiffs,
      @RequestParam(required = false) List<String> notes,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          List<LocalDate> paymentDates,
      @RequestParam(required = false) List<String> partners) {
    SupplierCostRecordQuery query =
        new SupplierCostRecordQuery(
            jobId,
            0,
            MAX_SIZE,
            orderId,
            packageId,
            status,
            invoiceNo,
            from,
            to,
            totalDiffs,
            notes,
            paymentDates,
            partners);
    byte[] csv = jobService.exportCsv(query);
    String reconName = jobService.get(jobId).getSourceFile();
    return ResponseEntity.ok()
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            SupplierCostCsvWriter.contentDisposition(status, reconName))
        .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
        .body(csv);
  }

  /**
   * GET — các ĐỢT bảng giá trả sup của xưởng đang xét, cho hộp thoại "đối soát lại theo bảng giá
   * ngày …". Các package truyền vào phải cùng một xưởng (khác xưởng → 422).
   */
  @GetMapping("/{jobId}/price-windows")
  public ApiResponse<List<SupplierCostPriceWindowResponse>> priceWindows(
      @PathVariable UUID jobId, @RequestParam List<String> packageIds) {
    return ApiResponse.ok(windowRecalcService.windowsOf(jobId, packageIds));
  }

  /**
   * POST — tính lại các package đã chọn bằng ĐÚNG đợt giá được chỉ định (thay vì suy đợt theo ngày
   * thanh toán), rồi dựng lại tổng + chênh lệch của lần đối soát.
   */
  @PostMapping("/{jobId}/recalc-window")
  public ApiResponse<SupplierCostWindowRecalcResponse> recalcWindow(
      @PathVariable UUID jobId, @Valid @RequestBody SupplierCostWindowRecalcRequest request) {
    return ApiResponse.ok(
        windowRecalcService.recalcWithWindow(jobId, request.packageIds(), request.applyFrom()));
  }

  /** PUT — đánh dấu lần đối soát ĐÃ HOÀN THÀNH (chuyển sang tab đã hoàn thành). */
  @PutMapping("/{jobId}/complete")
  public ApiResponse<Void> completeReconciliation(@PathVariable UUID jobId) {
    jobService.setCompleted(jobId, true);
    return ApiResponse.ok(null);
  }

  /**
   * DELETE — xoá MỀM 1 lần đối soát (ẩn khỏi danh sách, giữ dữ liệu đã tính). Đối soát ĐÃ HOÀN
   * THÀNH trả 422.
   */
  @DeleteMapping("/{jobId}")
  public ApiResponse<Void> softDelete(@PathVariable UUID jobId) {
    jobService.softDelete(jobId);
    return ApiResponse.ok(null);
  }

  /** PUT — đưa lần đối soát VỀ chưa hoàn thành. */
  @PutMapping("/{jobId}/reopen")
  public ApiResponse<Void> reopenReconciliation(@PathVariable UUID jobId) {
    jobService.setCompleted(jobId, false);
    return ApiResponse.ok(null);
  }

  /**
   * GET — thẻ "Tổng hợp invoice": mỗi số hoá đơn 1 thẻ tổng tiền THEO XƯỞNG của lần đối soát. Cùng
   * shape với tab cùng tên của Import report nên FE dùng lại được schema.
   */
  @GetMapping("/{jobId}/invoice-summaries")
  public ApiResponse<List<CostInvoiceSummaryResponse>> invoiceSummaries(@PathVariable UUID jobId) {
    return ApiResponse.ok(invoiceSummaryService.invoiceSummaries(jobId));
  }

  /** GET — lịch sử các lần bổ sung (report / file xưởng) của lần đối soát, mới nhất trước. */
  @GetMapping("/{jobId}/supplements")
  public ApiResponse<List<SupplierCostSupplementBatchResponse>> supplements(
      @PathVariable UUID jobId) {
    return ApiResponse.ok(supplementHistoryService.listBatches(jobId));
  }

  /** GET — chi tiết các dòng của 1 lần bổ sung (phân trang). */
  @GetMapping("/{jobId}/supplements/{batchId}")
  public ApiResponse<SupplierCostSupplementDetailPageResponse> supplementDetails(
      @PathVariable UUID jobId,
      @PathVariable UUID batchId,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
    return ApiResponse.ok(
        supplementHistoryService.details(jobId, batchId, Math.max(page, 0), safeSize));
  }

  /** POST — thu hồi 1 lần bổ sung (chỉ lần mới nhất chưa thu hồi). */
  @PostMapping("/{jobId}/supplements/{batchId}/revoke")
  public ApiResponse<SupplierCostSupplementBatchResponse> revokeSupplement(
      @PathVariable UUID jobId, @PathVariable UUID batchId) {
    return ApiResponse.ok(supplementHistoryService.revoke(jobId, batchId));
  }

  /** GET — danh sách invoice no. của lần đối soát (dropdown lọc). */
  @GetMapping("/{jobId}/invoices")
  public ApiResponse<List<String>> invoices(@PathVariable UUID jobId) {
    return ApiResponse.ok(jobService.invoiceNos(jobId));
  }

  /**
   * POST — BỔ SUNG Sale report vào lần đối soát: chỉ thêm order/SKU chưa có, tiền vẫn tự tính từ
   * bảng giá trả sup. Trả về số dòng đã thêm.
   */
  @PostMapping(value = "/{jobId}/report", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ApiResponse<Integer> appendReport(
      @PathVariable UUID jobId, @RequestParam("file") MultipartFile file) throws IOException {
    return ApiResponse.ok(
        jobService.appendSaleReport(jobId, file.getBytes(), file.getOriginalFilename()));
  }

  /** PUT — đổi tên hiển thị của lần đối soát (mặc định lấy theo tên file import). */
  @PutMapping("/{jobId}/name")
  public ApiResponse<Void> rename(
      @PathVariable UUID jobId, @Valid @RequestBody SupplierCostRenameRequest request) {
    jobService.rename(jobId, request.name().trim());
    return ApiResponse.ok(null);
  }

  /** PUT — ghi chú kế toán cho 1 package (rỗng = xoá). */
  @PutMapping("/{jobId}/note")
  public ApiResponse<Void> saveNote(
      @PathVariable UUID jobId, @Valid @RequestBody SupplierCostNoteRequest request) {
    jobService.saveNote(jobId, request.orderId(), request.packageId(), request.note());
    return ApiResponse.ok(null);
  }

  /** POST — áp / bổ sung file invoice xưởng vào lần đối soát đã nạp xong (đồng bộ, file nhỏ). */
  @PostMapping(value = "/{jobId}/workshop", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ApiResponse<WorkshopApplyResult> applyWorkshop(
      @PathVariable UUID jobId, @RequestParam("file") MultipartFile file) throws IOException {
    return ApiResponse.ok(
        jobService.applyWorkshopFile(jobId, file.getBytes(), file.getOriginalFilename(), true));
  }

  private static int safeSize(int size) {
    return Math.min(Math.max(size, 1), MAX_SIZE);
  }
}

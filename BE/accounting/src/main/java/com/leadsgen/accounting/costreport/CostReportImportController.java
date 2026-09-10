package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.domain.CostImportJob;
import com.leadsgen.accounting.costreport.domain.CostImportJobKind;
import com.leadsgen.accounting.costreport.dto.CostImportJobPageResponse;
import com.leadsgen.accounting.costreport.dto.CostImportJobResponse;
import com.leadsgen.accounting.costreport.dto.CostImportSummary;
import com.leadsgen.accounting.costreport.dto.CostInvoiceFillResult;
import com.leadsgen.accounting.costreport.dto.CostInvoiceSummaryResponse;
import com.leadsgen.accounting.costreport.dto.CostJobRenameRequest;
import com.leadsgen.accounting.costreport.dto.CostNoteRequest;
import com.leadsgen.accounting.costreport.dto.CostRecordPageResponse;
import com.leadsgen.accounting.costreport.dto.CostSupplementBatchResponse;
import com.leadsgen.accounting.costreport.dto.CostSupplementDetailPageResponse;
import com.leadsgen.accounting.costreport.dto.WorkshopApplyResult;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import com.leadsgen.accounting.shared.web.ApiResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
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
 * Import file giá vốn theo cơ chế ASYNC (§1.21, mirror Sale report): POST nhận file → trả 202 +
 * job_id, import chạy nền. Client poll GET /{jobId} để xem tiến độ/kết quả. File import là Sale
 * report nhưng chỉ lưu 6 cột giá vốn.
 *
 * <h2>⚠️ TOÀN BỘ CONTROLLER NÀY HIỆN KHÔNG ĐƯỢC SỬ DỤNG</h2>
 *
 * <p>Từ 2026-09-10, tab <b>"Import report"</b> của phân hệ Đối soát giá vốn đã bị ẨN khỏi menu
 * frontend cho MỌI vai trò (kể cả quản trị viên) — chức năng này nằm ngoài phạm vi đồ án. Xem
 * {@code FE/accounting/src/components/dashboard/nav-items.ts}.
 *
 * <p>Code phía backend được GIỮ NGUYÊN, không sửa gì: logic ở đây phức tạp (import async, bổ sung
 * file xưởng, đối chiếu hoá đơn tháng, xoá mềm...) nên đụng vào rủi ro cao hơn là để yên.
 *
 * <p>Hệ quả cần biết:
 *
 * <ul>
 *   <li>Các endpoint vẫn <b>sống và gọi được</b> — chỉ mất đường vào từ giao diện. Trang
 *       {@code /dashboard/cost/import-report} vẫn còn, gõ thẳng URL vẫn mở được.
 *   <li>Chưa gắn {@code @PreAuthorize}, nên bất kỳ ai đã đăng nhập vẫn gọi được. Nếu sau này quyết
 *       định bỏ hẳn chức năng, nên xoá cả controller + service + trang FE thay vì chỉ ẩn menu.
 *   <li>Phân hệ Đối soát giá vốn còn tab <b>"Tự tính theo bảng giá"</b> vẫn dùng bình thường —
 *       tab đó chạy trên {@code SupplierCostReconController} (/api/v1/supplier-cost-recons),
 *       KHÔNG liên quan tới controller này.
 * </ul>
 */
@RestController
@RequestMapping("/api/v1/cost-report-imports")
@RequiredArgsConstructor
public class CostReportImportController {

  private static final int MAX_SIZE = 100;

  private final CostImportJobService jobService;
  private final CostRecordService recordService;
  private final CostReportImportService importService;
  private final CostSupplementHistoryService supplementHistoryService;
  private final CostInvoiceFillService invoiceFillService;
  private final CostInvoiceSummaryService invoiceSummaryService;

  // [KHÔNG DÙNG] Tab "Import report" đã ẩn ở FE — xem javadoc đầu class.
  @GetMapping
  public ApiResponse<CostImportJobPageResponse> list(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "10") int size,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      // null = cả đã và chưa hoàn thành (tab invoice theo tháng không tách 2 trạng thái này).
      @RequestParam(required = false) Boolean completed,
      @RequestParam(required = false) String name,
      @RequestParam(required = false) String kind) {
    int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
    return ApiResponse.ok(
        jobService.listJobs(
            Math.max(page, 0), safeSize, from, to, completed, name, parseKind(kind)));
  }

  /** Rỗng/không truyền = kỳ đối soát giá vốn (hành vi cũ); giá trị lạ trả 400. */
  private static CostImportJobKind parseKind(String value) {
    if (value == null || value.isBlank()) {
      return CostImportJobKind.COST_RECON;
    }
    try {
      return CostImportJobKind.valueOf(value.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException e) {
      throw new BusinessException(
          ErrorCode.VALIDATION_ERROR, "kind phải là COST_RECON | MONTHLY_INVOICE");
    }
  }

  /** PUT /{jobId}/complete — đánh dấu đối soát ĐÃ hoàn thành. */
  // [KHÔNG DÙNG] Tab "Import report" đã ẩn ở FE — xem javadoc đầu class.
  @PutMapping("/{jobId}/complete")
  public ApiResponse<Void> completeReconciliation(@PathVariable UUID jobId) {
    jobService.setCompleted(jobId, true);
    return ApiResponse.ok(null);
  }

  /** PUT /{jobId}/reopen — đưa đối soát VỀ chưa hoàn thành. */
  // [KHÔNG DÙNG] Tab "Import report" đã ẩn ở FE — xem javadoc đầu class.
  @PutMapping("/{jobId}/reopen")
  public ApiResponse<Void> reopenReconciliation(@PathVariable UUID jobId) {
    jobService.setCompleted(jobId, false);
    return ApiResponse.ok(null);
  }

  /**
   * DELETE /{jobId} — xoá MỀM 1 lần đối soát (ẩn khỏi danh sách, giữ dữ liệu đã import). Đối soát
   * ĐÃ HOÀN THÀNH trả 422.
   */
  // [KHÔNG DÙNG] Tab "Import report" đã ẩn ở FE — xem javadoc đầu class.
  @DeleteMapping("/{jobId}")
  public ApiResponse<Void> softDelete(@PathVariable UUID jobId) {
    jobService.softDelete(jobId);
    return ApiResponse.ok(null);
  }

  // [KHÔNG DÙNG] Tab "Import report" đã ẩn ở FE — xem javadoc đầu class.
  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<ApiResponse<CostImportJobResponse>> submit(
      @RequestParam("file") MultipartFile file,
      @RequestParam(value = "workshopFile", required = false) MultipartFile workshopFile)
      throws IOException {
    byte[] workshopContent =
        workshopFile == null || workshopFile.isEmpty() ? null : workshopFile.getBytes();
    CostImportJob job =
        jobService.submit(
            file.getBytes(),
            file.getOriginalFilename(),
            workshopContent,
            workshopFile == null ? null : workshopFile.getOriginalFilename());
    return accepted(job);
  }

  /**
   * POST /monthly-invoice — import INVOICE THEO THÁNG: cùng file report, chỉ giữ đơn có ngày duyệt
   * (D_ACCEPTED) trong {@code month} (dạng {@code yyyy-MM}). Cũng chạy nền như import thường.
   */
  // [KHÔNG DÙNG] Tab "Import report" đã ẩn ở FE — xem javadoc đầu class.
  @PostMapping(path = "/monthly-invoice", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<ApiResponse<CostImportJobResponse>> submitMonthlyInvoice(
      @RequestParam("file") MultipartFile file, @RequestParam("month") String month)
      throws IOException {
    CostImportJob job =
        jobService.submitMonthlyInvoice(
            file.getBytes(), file.getOriginalFilename(), parseMonth(month));
    return accepted(job);
  }

  /**
   * 202 + Location trỏ tới endpoint poll trạng thái của job. Dựng từ CONTEXT PATH chứ không từ URL
   * request: hai endpoint submit có path khác nhau (`""` và `/monthly-invoice`) nhưng poll thì dùng
   * chung `/{jobId}`.
   */
  private static ResponseEntity<ApiResponse<CostImportJobResponse>> accepted(CostImportJob job) {
    URI statusUri =
        ServletUriComponentsBuilder.fromCurrentContextPath()
            .path("/api/v1/cost-report-imports/{id}")
            .buildAndExpand(job.getId())
            .toUri();
    return ResponseEntity.accepted()
        .location(statusUri)
        .body(ApiResponse.ok(CostImportJobResponse.from(job)));
  }

  // [KHÔNG DÙNG] Tab "Import report" đã ẩn ở FE — xem javadoc đầu class.
  @GetMapping("/{jobId}")
  public ApiResponse<CostImportJobResponse> status(@PathVariable UUID jobId) {
    return ApiResponse.ok(jobService.getJobResponse(jobId));
  }

  /**
   * Bổ sung dữ liệu XƯỞNG (file template) cho 1 job đã import: khớp theo PackageID → cập nhật giá
   * xưởng + chênh lệch. Trả số dòng được cập nhật.
   */
  // [KHÔNG DÙNG] Tab "Import report" đã ẩn ở FE — xem javadoc đầu class.
  @PostMapping(path = "/{jobId}/workshop-costs", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ApiResponse<WorkshopApplyResult> supplementWorkshopCosts(
      @PathVariable UUID jobId, @RequestParam("file") MultipartFile file) throws IOException {
    return ApiResponse.ok(
        importService.supplementWorkshopCosts(jobId, file.getBytes(), file.getOriginalFilename()));
  }

  /**
   * BỔ SUNG thêm file Sale report vào 1 job ĐÃ import (đồng bộ): upsert theo (order, package,
   * burger, sup, seq) — dòng chưa có thì thêm, đã có thì cập nhật số mới; rồi tính lại tổng
   * CMS/chênh lệch theo package. Trả thống kê dòng bổ sung.
   */
  // [KHÔNG DÙNG] Tab "Import report" đã ẩn ở FE — xem javadoc đầu class.
  @PostMapping(path = "/{jobId}/append-report", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ApiResponse<CostImportSummary> appendReport(
      @PathVariable UUID jobId, @RequestParam("file") MultipartFile file) throws IOException {
    CostImportJob job = jobService.get(jobId); // 404 nếu job không tồn tại
    // Kỳ invoice theo tháng thì file bổ sung cũng phải lọc theo ĐÚNG tháng của kỳ, không thì dòng
    // ngoài tháng lọt vào làm sai hoá đơn tháng đó.
    CostImportSummary summary =
        importService.appendCostReport(
            file.getBytes(),
            file.getOriginalFilename(),
            jobId,
            job.getInvoiceMonth() == null ? null : YearMonth.from(job.getInvoiceMonth()));
    jobService.addImportedRows(jobId, summary);
    return ApiResponse.ok(summary);
  }

  /** Tab "Lịch sử bổ sung": các lần import bổ sung của kỳ, mới nhất trước. */
  // [KHÔNG DÙNG] Tab "Import report" đã ẩn ở FE — xem javadoc đầu class.
  @GetMapping("/{jobId}/supplements")
  public ApiResponse<List<CostSupplementBatchResponse>> supplements(@PathVariable UUID jobId) {
    return ApiResponse.ok(supplementHistoryService.listBatches(jobId));
  }

  /** Dropdown 1 lần bổ sung: các dòng ĐỔI GIÁ kèm giá cũ/mới (phân trang). */
  // [KHÔNG DÙNG] Tab "Import report" đã ẩn ở FE — xem javadoc đầu class.
  @GetMapping("/{jobId}/supplements/{batchId}/details")
  public ApiResponse<CostSupplementDetailPageResponse> supplementDetails(
      @PathVariable UUID jobId,
      @PathVariable UUID batchId,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "50") int size) {
    int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
    return ApiResponse.ok(
        supplementHistoryService.details(jobId, batchId, Math.max(page, 0), safeSize));
  }

  /** Thu hồi 1 lần bổ sung nhập nhầm: trả giá về như trước lần đó rồi đối soát lại. */
  // [KHÔNG DÙNG] Tab "Import report" đã ẩn ở FE — xem javadoc đầu class.
  @PostMapping("/{jobId}/supplements/{batchId}/revoke")
  public ApiResponse<CostSupplementBatchResponse> revokeSupplement(
      @PathVariable UUID jobId, @PathVariable UUID batchId) {
    return ApiResponse.ok(supplementHistoryService.revoke(jobId, batchId));
  }

  /** PUT /{jobId}/name — đổi tên hiển thị của job (mặc định lấy theo tên file import). */
  // [KHÔNG DÙNG] Tab "Import report" đã ẩn ở FE — xem javadoc đầu class.
  @PutMapping("/{jobId}/name")
  public ApiResponse<Void> rename(
      @PathVariable UUID jobId, @Valid @RequestBody CostJobRenameRequest request) {
    jobService.rename(jobId, request.name().trim());
    return ApiResponse.ok(null);
  }

  /**
   * Dữ liệu giá vốn đã lưu của 1 lần import (phân trang phẳng theo line-item). Lọc theo order id,
   * trạng thái đối soát (MATCHED/MISMATCH/NO_INFO), và khoảng payment_date [from, to].
   */
  // [KHÔNG DÙNG] Tab "Import report" đã ẩn ở FE — xem javadoc đầu class.
  @GetMapping("/{jobId}/records")
  public ApiResponse<CostRecordPageResponse> records(
      @PathVariable UUID jobId,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) String orderId,
      @RequestParam(required = false) String packageId,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String invoiceNo,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      @RequestParam(required = false) List<String> notes) {
    int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
    return ApiResponse.ok(
        recordService.recordsForJob(
            jobId,
            Math.max(page, 0),
            safeSize,
            orderId,
            packageId,
            status,
            invoiceNo,
            from,
            to,
            notes));
  }

  /**
   * POST /{jobId}/fill-invoices — nút "Fill hoá đơn" của kỳ invoice theo tháng: lấy hoá đơn + số
   * xưởng từ các lần đối soát giá vốn ĐÃ HOÀN THÀNH (payment date trong tháng của kỳ), khớp theo
   * cặp (order, package) của chính kỳ này, rồi đối soát lại.
   */
  // [KHÔNG DÙNG] Tab "Import report" đã ẩn ở FE — xem javadoc đầu class.
  @PostMapping("/{jobId}/fill-invoices")
  public ApiResponse<CostInvoiceFillResult> fillInvoices(@PathVariable UUID jobId) {
    return ApiResponse.ok(invoiceFillService.fillInvoices(jobId));
  }

  /** {@code yyyy-MM} → YearMonth; sai định dạng trả 400 thay vì 500. */
  private static YearMonth parseMonth(String month) {
    try {
      return YearMonth.parse(month);
    } catch (DateTimeParseException e) {
      throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Tháng phải có dạng yyyy-MM");
    }
  }

  /**
   * GET /{jobId}/records/invoices — danh sách invoice_no distinct của job (dropdown lọc hóa đơn).
   */
  // [KHÔNG DÙNG] Tab "Import report" đã ẩn ở FE — xem javadoc đầu class.
  @GetMapping("/{jobId}/records/invoices")
  public ApiResponse<java.util.List<String>> invoiceNos(@PathVariable UUID jobId) {
    return ApiResponse.ok(recordService.invoiceNos(jobId));
  }

  /**
   * GET /{jobId}/records/invoice-summary — tab "Tổng hợp invoice": mỗi số hoá đơn của kỳ là 1 thẻ
   * tổng tiền theo xưởng (item/ship/label/tax → order charges, trừ refund → amount due).
   */
  // [KHÔNG DÙNG] Tab "Import report" đã ẩn ở FE — xem javadoc đầu class.
  @GetMapping("/{jobId}/records/invoice-summary")
  public ApiResponse<List<CostInvoiceSummaryResponse>> invoiceSummary(@PathVariable UUID jobId) {
    return ApiResponse.ok(invoiceSummaryService.invoiceSummaries(jobId));
  }

  /** PUT /{jobId}/records/note — lưu ghi chú kế toán cho 1 package (order + package). */
  // [KHÔNG DÙNG] Tab "Import report" đã ẩn ở FE — xem javadoc đầu class.
  @PutMapping("/{jobId}/records/note")
  public ApiResponse<Void> saveNote(
      @PathVariable UUID jobId, @Valid @RequestBody CostNoteRequest request) {
    String ord = request.orderId() == null ? "" : request.orderId().trim();
    recordService.saveNote(jobId, ord, request.packageId(), request.note());
    return ApiResponse.ok(null);
  }

  /**
   * Xuất CSV dữ liệu giá vốn (1 dòng/package) theo cùng bộ lọc bảng. status=MISMATCH → chỉ package
   * lệch.
   */
  // [KHÔNG DÙNG] Tab "Import report" đã ẩn ở FE — xem javadoc đầu class.
  @GetMapping("/{jobId}/records/export")
  public ResponseEntity<byte[]> exportRecords(
      @PathVariable UUID jobId,
      @RequestParam(required = false) String orderId,
      @RequestParam(required = false) String packageId,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String invoiceNo,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      @RequestParam(required = false) List<String> notes) {
    byte[] csv =
        recordService.exportCsv(jobId, orderId, packageId, status, invoiceNo, from, to, notes);
    // Kèm TÊN KỲ vào cuối tên file (404 nếu kỳ không tồn tại).
    String periodName = jobService.get(jobId).getSourceFile();
    return ResponseEntity.ok()
        .header(
            HttpHeaders.CONTENT_DISPOSITION, CostCsvFileName.contentDisposition(status, periodName))
        .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
        .body(csv);
  }
}

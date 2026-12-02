package com.leadsgen.accounting.reconciliation;

import com.leadsgen.accounting.location.LocationRepository;
import com.leadsgen.accounting.location.domain.Location;
import com.leadsgen.accounting.pricing.CountryCodeResolver;
import com.leadsgen.accounting.pricing.PriceImportJobRepository;
import com.leadsgen.accounting.pricing.PriceWindowResolver;
import com.leadsgen.accounting.pricing.ShippingZoneResolver;
import com.leadsgen.accounting.pricing.VariantAddonFeeRepository;
import com.leadsgen.accounting.pricing.VariantPriceSheetRepository;
import com.leadsgen.accounting.pricing.VariantShippingPriceRepository;
import com.leadsgen.accounting.pricing.VariantSideFeeRepository;
import com.leadsgen.accounting.pricing.VariantTierPriceRepository;
import com.leadsgen.accounting.pricing.domain.AddonType;
import com.leadsgen.accounting.pricing.domain.PriceImportJob;
import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.domain.ShippingZones;
import com.leadsgen.accounting.pricing.domain.TierCode;
import com.leadsgen.accounting.pricing.domain.VariantAddonFee;
import com.leadsgen.accounting.pricing.domain.VariantShippingPrice;
import com.leadsgen.accounting.pricing.domain.VariantTierPrice;
import com.leadsgen.accounting.product.ProductRepository;
import com.leadsgen.accounting.product.ProductVariantRepository;
import com.leadsgen.accounting.product.domain.ProductVariant;
import com.leadsgen.accounting.reconciliation.calc.AdditionalServiceFlags;
import com.leadsgen.accounting.reconciliation.calc.CorrectionNotes;
import com.leadsgen.accounting.reconciliation.calc.SellerA27123PriceRule;
import com.leadsgen.accounting.reconciliation.domain.OrderReconciliationLineResult;
import com.leadsgen.accounting.reconciliation.domain.OrderReconciliationResult;
import com.leadsgen.accounting.reconciliation.domain.RefundRecord;
import com.leadsgen.accounting.reconciliation.domain.RemadePackage;
import com.leadsgen.accounting.reconciliation.domain.SellerSummaryNote;
import com.leadsgen.accounting.reconciliation.dto.FactorySummaryResponse;
import com.leadsgen.accounting.reconciliation.dto.LineCorrection;
import com.leadsgen.accounting.reconciliation.dto.LineCorrectionSummary;
import com.leadsgen.accounting.reconciliation.dto.LineReconResponse;
import com.leadsgen.accounting.reconciliation.dto.OrderReconPageResponse;
import com.leadsgen.accounting.reconciliation.dto.OrderReconResponse;
import com.leadsgen.accounting.reconciliation.dto.PaymentDateRange;
import com.leadsgen.accounting.reconciliation.dto.ReconciliationResponse;
import com.leadsgen.accounting.reconciliation.dto.RepriceSummary;
import com.leadsgen.accounting.reconciliation.dto.RevenueSummaryResponse;
import com.leadsgen.accounting.reconciliation.dto.SellerDailySummaryResponse;
import com.leadsgen.accounting.reconciliation.dto.SellerSummaryResponse;
import com.leadsgen.accounting.reconciliation.exception.ReconciliationException;
import com.leadsgen.accounting.salereport.SaleReportImportJobRepository;
import com.leadsgen.accounting.salereport.SaleReportRecordRepository;
import com.leadsgen.accounting.salereport.domain.SaleReportImportJob;
import com.leadsgen.accounting.salereport.domain.SaleReportRecord;
import com.leadsgen.accounting.salereport.parse.PaymentHistoryParser;
import com.leadsgen.accounting.seller.SellerTierHistoryRepository;
import com.leadsgen.accounting.seller.domain.SellerTierHistory;
import com.leadsgen.accounting.shared.tax.UsStateSaleTax;
import com.leadsgen.accounting.tax.eu.EuTaxRateRepository;
import com.leadsgen.accounting.tax.eu.domain.EuTaxRate;
import com.leadsgen.accounting.tax.importtax.VariantImportTaxRepository;
import com.leadsgen.accounting.tax.importtax.calc.ImportTaxWindowPicker;
import com.leadsgen.accounting.tax.importtax.domain.VariantImportTax;
import com.leadsgen.accounting.tax.vat.VatExemptSellerRepository;
import com.leadsgen.accounting.tax.vat.domain.VatExemptSeller;
import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Đối soát doanh thu B1: tổng đối chiếu = base + ship (tax = 0 chưa tính; scan KHÔNG cộng vì seller
 * không bị thu phí scan) so với seller_paid. scan tính riêng (scanSelf) để hiển thị + "buyer paid".
 * Batch load giá theo lô order (tránh N+1). Thiếu variant/tier price → order MISSING_PRICE (vẫn
 * trả).
 */
@Service
@RequiredArgsConstructor
public class RevenueReconciliationServiceImpl implements RevenueReconciliationService {

  private static final org.slf4j.Logger log =
      org.slf4j.LoggerFactory.getLogger(RevenueReconciliationServiceImpl.class);

  // Dung sai = 0 (khớp TUYỆT ĐỐI): base/ship/tax VÀ tổng/payment đều phải khớp đúng từng cent. Đơn
  // có 3 phần khớp nhưng tổng lệch 1 cent (do nguồn làm tròn cột TAX nửa-lên còn SELLER_PAID cắt
  // cụt)
  // vẫn tính LỆCH — vì report thật sự lệch với số mình tính (theo yêu cầu: "có lệch là báo").
  private static final BigDecimal TOLERANCE = new BigDecimal("0.00");
  private static final String SIDE_FEE_TYPE = "FRONT_BACK";
  // Mặt in "other" (vd in tay áo) tính theo phí SLEEVE, KHÔNG gộp vào FRONT_BACK.
  private static final String SLEEVE_FEE_TYPE = "SLEEVE";
  // Nhãn ghi chú MẶC ĐỊNH cho đơn seller-paid-only (state=not processed & buyer_paid=0). Chỉ để
  // hiển
  // thị cho người dùng (sửa tay được) — KHÔNG dùng làm cờ logic (logic dùng cờ sellerPaidOnly).
  private static final String NOT_PROCESSED_NOTE = "state: not processed";
  // Nhãn ghi chú MẶC ĐỊNH cho đơn refund (report có giá trị ở cột refund_amount). Đối soát giống
  // đơn
  // not processed (seller-paid-only: chỉ so seller_paid tổng đơn với payment, bỏ base/ship). Chỉ để
  // hiển thị (sửa tay được) — KHÔNG dùng làm cờ logic (logic dùng cờ sellerPaidOnly).
  private static final String REFUND_NOTE = "đơn refund";
  // Nhãn ghi chú khi đơn tier6 KHỚP theo rule (chênh tier0 đúng bằng cashback tier6). Chỉ để hiển
  // thị (sửa tay được) — KHÔNG dùng làm cờ logic.
  private static final String TIER6_CASHBACK_NOTE = "cashback tier 6";

  /**
   * Phụ phí bậc 6 trên MỖI ITEM: xưởng thu {@code giá tier0 của đợt đang dùng + 3.50}. Đối soát
   * KHÔNG đọc bảng giá bậc 6 nữa — bảng đó nạp rời (file) nên mỗi lần giá tier0 hoặc KM đổi
   * là nó lệch nhịp, và vì nó không có cửa sổ ngày, sửa nó một lần là MỌI kỳ đã chốt đổi số theo.
   *
   * <p>Đo trên report thật (job 24-31.08, đơn tier 6 một dòng không phí in): 328/333 đơn report thu
   * đúng tier0 + 3.50 — Matterhorn 256, Helia 55, Grand 16, Barnett 1. Các mức chênh lạ trong bảng
   * giá bậc 6 (2.75 · 0.50 · 3.25…) là hệ quả bảng lệch nhịp, không phải chính sách riêng.
   *
   * <p>Xưởng thu đúng tier0 (không phụ phí) vẫn khớp bình thường qua điểm {@code diff ≈ 0} của
   * {@link #tier6Match} — xem javadoc hàm đó.
   */
  private static final BigDecimal TIER6_SURCHARGE = new BigDecimal("3.50");

  private static final String REMAKE_NOTE = "remake";
  private static final String TIER_EDIT_NOTE = "sửa tier";
  private static final String DISCOUNT_EDIT_NOTE = "sửa discount";

  /**
   * Xưởng (tag của location) mà giá KM áp cho MỌI đơn, KHÔNG xét apply_from/apply_to. Xưởng khác
   * vẫn gate theo cửa sổ đang lưu ở bảng giá KM (xem usePromo).
   */
  private static final String PROMO_ALWAYS_WORKSHOP_TAG = "Zion";

  private static final Pattern INT_FIELD = Pattern.compile("\"(front|back|other)\"\\s*:\\s*(\\d+)");

  private final SaleReportRecordRepository recordRepository;
  private final ProductVariantRepository variantRepository;
  private final VariantTierPriceRepository tierRepository;
  private final VariantSideFeeRepository sideFeeRepository;
  private final VariantAddonFeeRepository addonRepository;
  private final VariantShippingPriceRepository shippingRepository;
  private final SellerTierHistoryRepository tierHistoryRepository;
  private final ShippingZoneResolver zoneResolver;
  private final OrderReconciliationResultRepository resultRepository;
  private final OrderReconciliationLineResultRepository lineResultRepository;
  private final SellerSummaryNoteRepository sellerNoteRepository;
  private final PaymentHistoryParser paymentHistoryParser;
  private final EuTaxRateRepository euTaxRateRepository;
  private final CountryCodeResolver countryCodeResolver;
  private final ProductRepository productRepository;
  private final PriceImportJobRepository priceImportJobRepository;
  private final VariantPriceSheetRepository priceSheetRepository;
  private final ReconciliationCorrectionParser correctionParser;
  private final FactorySupResolver factorySupResolver;
  private final RefundRecordRepository refundRecordRepository;
  private final LocationRepository locationRepository;
  private final VatExemptSellerRepository vatExemptSellerRepository;
  private final VariantImportTaxRepository variantImportTaxRepository;
  private final RemadePackageRepository remadePackageRepository;
  private final SaleReportImportJobRepository importJobRepository;

  private static final int PERSIST_CHUNK = 200;

  private static final String MISSING_PRICE = "MISSING_PRICE";

  private static final String MATCHED = "MATCHED";

  /** Số order mỗi lô khi đối soát lại theo bảng giá hiện tại (giới hạn RAM + độ dài mệnh đề IN). */
  private static final int REPRICE_CHUNK = 200;

  @Override
  @Transactional(readOnly = true)
  public ReconciliationResponse reconcile(UUID jobId, int page, int size) {
    return new ReconciliationResponse(buildRevenue(jobId), buildOrders(jobId, page, size));
  }

  @Override
  @Transactional(readOnly = true)
  public Map<UUID, Map<String, Long>> countStatusByJob(Collection<UUID> jobIds) {
    Map<UUID, Map<String, Long>> out = new HashMap<>();
    if (jobIds == null || jobIds.isEmpty()) {
      return out;
    }
    for (Object[] row : resultRepository.countByStatus(jobIds)) {
      UUID jobId = (UUID) row[0];
      String status = (String) row[1];
      long count = ((Number) row[2]).longValue();
      out.computeIfAbsent(jobId, k -> new HashMap<>()).put(status, count);
    }
    return out;
  }

  @Override
  public void reconcileAndPersist(UUID jobId) {
    long startedAt = System.currentTimeMillis();
    resultRepository.deleteByJobId(jobId);
    lineResultRepository.deleteByJobId(jobId);
    // Nạp TOÀN BỘ dòng + bảng giá (loadPrices) + thuế suất 1 LẦN. Trước đây mỗi chunk 200 order gọi
    // lại computeOrders→loadPrices (~8 query bảng giá/chunk) → với 6000 dòng (~30 chunk) là ~240
    // query lặp trên cùng catalog. Giờ chỉ ~8 query, rồi chỉ chia chunk cho phần GHI (saveAll).
    List<SaleReportRecord> records =
        excludeRemade(
            jobId,
            recordRepository.findByImportJobIdOrderByOrderIdAscPackageIdAscShippingSeqAsc(jobId));
    if (records.isEmpty()) {
      return;
    }
    PriceCtx ctx = loadPrices(records);
    Map<String, BigDecimal> euTaxRates = loadEuTaxRates();
    ImportTaxCtx importTaxCtx = loadImportTaxCtx();
    Set<String> exemptSellerIds = loadExemptSellerIds();
    Map<String, Location> locationsMap =
        locationRepository.findAll().stream()
            .collect(Collectors.toMap(Location::getId, Function.identity()));
    Map<String, List<SaleReportRecord>> byOrder = new LinkedHashMap<>();
    records.forEach(r -> byOrder.computeIfAbsent(r.getOrderId(), k -> new ArrayList<>()).add(r));
    List<String> orderIds = new ArrayList<>(byOrder.keySet());
    for (int from = 0; from < orderIds.size(); from += PERSIST_CHUNK) {
      List<String> chunk = orderIds.subList(from, Math.min(from + PERSIST_CHUNK, orderIds.size()));
      List<OrderReconResponse> recon =
          chunk.stream()
              .map(
                  id ->
                      reconcileOrder(
                          id,
                          byOrder.get(id),
                          ctx,
                          euTaxRates,
                          importTaxCtx,
                          exemptSellerIds,
                          locationsMap))
              .toList();
      resultRepository.saveAll(recon.stream().map(o -> toEntity(jobId, o)).toList());
      List<OrderReconciliationLineResult> lineRows =
          recon.stream().flatMap(o -> o.lines().stream()).map(l -> toLineEntity(jobId, l)).toList();
      lineResultRepository.saveAll(lineRows);
    }
    log.info(
        "reconcileAndPersist job {}: {} đơn / {} dòng trong {} ms",
        jobId,
        orderIds.size(),
        records.size(),
        System.currentTimeMillis() - startedAt);
  }

  @Override
  @Transactional
  public void applyPaymentHistory(UUID jobId, byte[] paymentContent) {
    // Không có file payment (import mỗi report) → map rỗng → mọi order về "Chưa TT" (NO_PAYMENT),
    // KHÔNG để nguyên trạng thái so seller_paid (MATCHED/MISMATCH) của bước reconcile.
    Map<String, BigDecimal> paid =
        (paymentContent == null || paymentContent.length == 0)
            ? Map.of()
            : paymentHistoryParser.parse(paymentContent);
    List<OrderReconciliationResult> results = resultRepository.findByJobId(jobId);
    for (OrderReconciliationResult result : results) {
      BigDecimal actual = paid.get(result.getOrderId());
      result.setBuyerPaidActual(actual == null ? null : scale2(actual));
      // Đơn seller-paid-only (state=not processed & buyer_paid=0): chỉ so buyer_paid tự tính với
      // amount payment (theo order_id), KHÔNG đối soát base/ship (kể cả khi đang MISSING_PRICE).
      if (result.isSellerPaidOnly()) {
        if (actual == null) {
          result.setStatus("NO_PAYMENT");
          result.setDiff(null);
        } else {
          BigDecimal buyerPaidSelf = result.getBuyerPaidSelf();
          BigDecimal scan = result.getScanSelf();

          // seller_paid (report) đã net discount → KHÔNG trừ discount lần nữa (tránh trừ 2 lần).
          // Report value = seller_paid + scan — lấy ĐÚNG số report (cột "Tổng Buyer Paid
          // (report)"),
          // KHÔNG lấy self_total (self_total là số TỰ TÍNH; lấy nó thì chân "report" bị thay bằng
          // chính số tự tính và phép so 3 cột co lại còn 2 chân).
          // Nay buyer_paid_self của đơn not-processed cũng là số tự tính (xem reconcileOrder) nên
          // cả
          // 3 chân dưới đây thực sự độc lập.
          BigDecimal reportCompareValue = nz(result.getSellerPaidSystem()).add(nz(scan));

          // Đơn tier6 CÓ BẢNG GIÁ: buyer_paid tự tính đã theo giá tier0 (tính như đơn tier6 thường)
          // → xét khớp GIỐNG đơn tier6 thường: lệch so payment đúng bằng chênh T6−T0 = khớp
          // cashback
          // ("vì là not processed nên bù chênh T6−T0 vào rồi mới so 2 tổng còn lại"). Đơn tier khác
          // (tier_diff_t6_t0 = null) đi tiếp xuống phép so 3 chiều — GIỮ NGUYÊN hành vi cũ.
          BigDecimal diff = scale2(nz(buyerPaidSelf).subtract(scale2(actual)));
          if (isTier6Rule(result)) {
            String[] r = tier6Match(diff, result.getTierDiffT6T0());
            result.setDiff(diff);
            result.setStatus(r[0]);
            if (TIER6_CASHBACK_NOTE.equals(r[1])) {
              result.setNote(appendNoteOnce(result.getNote(), TIER6_CASHBACK_NOTE));
            }
            continue;
          }

          BigDecimal diffSelfReport = nz(buyerPaidSelf).subtract(reportCompareValue).abs();
          BigDecimal diffSelfActual = nz(buyerPaidSelf).subtract(scale2(actual)).abs();
          BigDecimal diffReportActual = reportCompareValue.subtract(scale2(actual)).abs();

          boolean matched =
              diffSelfReport.compareTo(TOLERANCE) <= 0
                  && diffSelfActual.compareTo(TOLERANCE) <= 0
                  && diffReportActual.compareTo(TOLERANCE) <= 0;

          // Điểm khớp THỨ HAI: tính theo DÒNG (base+ship+tax+scan−discount) thay vì lối tắt
          // "seller_paid + scan". Lối tắt giả định SELLER_PAID của report chưa gồm phí ProActive —
          // đúng với hầu hết đơn, nhưng có đơn report đã gộp sẵn (A44536-CT-5836291) nên lối tắt
          // cộng scan lần nữa và báo lệch, trong khi tính lại theo dòng thì khớp. Trước đây chỉ nút
          // "đối soát lại" mới đi đường dòng nên cùng 1 đơn cứ import là lệch, tính lại là khớp.
          if (!matched && matchesLineTotals(result, actual)) {
            matched = true;
            diff = scale2(nz(result.getBuyerPaidSelf()).subtract(scale2(actual)));
          }

          result.setDiff(diff);
          result.setStatus(matched ? "MATCHED" : "MISMATCH");
        }
        continue;
      }
      if ("MISSING_PRICE".equals(result.getStatus())) {
        continue;
      }
      if (actual == null) {
        result.setStatus("NO_PAYMENT");
        result.setDiff(null);
        continue;
      }
      BigDecimal diff = scale2(nz(result.getBuyerPaidSelf()).subtract(scale2(actual)));
      result.setDiff(diff);
      // Rule tier6 (buyer_paid tính theo tier0): 2 điểm khớp — diff≈0 (không gửi giá, tier0) khớp
      // thường; diff≈Lệch T6-T0 (gửi giá, tier6) khớp cashback. Xem tier6Match.
      if (isTier6Rule(result)) {
        String[] r = tier6Match(diff, result.getTierDiffT6T0());
        result.setStatus(r[0]);
        result.setNote(r[1]);
        continue;
      }
      // Khớp khi base/ship/tax đều khớp report (diff=0) VÀ tổng (buyer paid) trong dung sai.
      result.setStatus(
          componentsMatched(result) && diff.abs().compareTo(TOLERANCE) <= 0
              ? "MATCHED"
              : "MISMATCH");
    }
    resultRepository.saveAll(results);
  }

  @Override
  @Transactional
  public int supplementPaymentHistory(UUID jobId, byte[] paymentContent) {
    Map<String, BigDecimal> paid = paymentHistoryParser.parse(paymentContent);
    if (paid.isEmpty()) {
      return 0;
    }
    List<OrderReconciliationResult> results = resultRepository.findByJobId(jobId);
    int updated = 0;
    for (OrderReconciliationResult result : results) {
      BigDecimal actual = paid.get(result.getOrderId());
      if (actual == null) {
        // Không có trong file bổ sung này:
        //  - đã có buyer payment từ lần bổ sung TRƯỚC → GIỮ NGUYÊN (không reset, cho phép bổ sung
        //    nhiều file).
        //  - CHƯA từng có buyer payment (vẫn mang trạng thái đối soát seller_paid ban đầu là
        //    MATCHED/MISMATCH) → đánh dấu "Chưa TT" để lọc NO_PAYMENT đúng (không lẫn vào "Khớp").
        if (result.getBuyerPaidActual() == null && !"MISSING_PRICE".equals(result.getStatus())) {
          result.setStatus("NO_PAYMENT");
          result.setDiff(null);
        }
        continue;
      }
      result.setBuyerPaidActual(scale2(actual));
      if (result.isSellerPaidOnly()) {
        // Đơn seller-paid-only: chỉ so buyer_paid tự tính với amount payment.
        BigDecimal diff = scale2(nz(result.getBuyerPaidSelf()).subtract(scale2(actual)));
        result.setDiff(diff);
        // Đơn tier6 có bảng giá: buyer_paid tự tính theo giá tier0 → khớp khi lệch đúng bằng chênh
        // T6−T0 (xem applyPaymentHistory). Tier khác giữ nguyên phép so cũ.
        if (isTier6Rule(result)) {
          String[] r = tier6Match(diff, result.getTierDiffT6T0());
          result.setStatus(r[0]);
          if (TIER6_CASHBACK_NOTE.equals(r[1])) {
            result.setNote(appendNoteOnce(result.getNote(), TIER6_CASHBACK_NOTE));
          }
        } else if (diff.abs().compareTo(TOLERANCE) <= 0) {
          result.setStatus("MATCHED");
        } else if (matchesLineTotals(result, actual)) {
          // Điểm khớp thứ hai (tính theo dòng) — xem applyPaymentHistory.
          result.setDiff(scale2(nz(result.getBuyerPaidSelf()).subtract(scale2(actual))));
          result.setStatus("MATCHED");
        } else {
          result.setStatus("MISMATCH");
        }
      } else if (!"MISSING_PRICE".equals(result.getStatus())) {
        BigDecimal diff = scale2(nz(result.getBuyerPaidSelf()).subtract(scale2(actual)));
        result.setDiff(diff);
        // Rule tier6 (giống applyPaymentHistory): 2 điểm khớp — diff≈0 (không gửi giá) khớp thường;
        // diff≈Lệch T6-T0 (gửi giá) khớp cashback. Xem tier6Match.
        if (isTier6Rule(result)) {
          String[] r = tier6Match(diff, result.getTierDiffT6T0());
          result.setStatus(r[0]);
          result.setNote(r[1]);
        } else {
          result.setStatus(
              componentsMatched(result) && diff.abs().compareTo(TOLERANCE) <= 0
                  ? "MATCHED"
                  : "MISMATCH");
        }
      }
      updated++;
    }
    resultRepository.saveAll(results);
    return updated;
  }

  @Override
  @Transactional(readOnly = true)
  public List<LineReconResponse> storedLineResults(
      UUID jobId,
      int page,
      int size,
      String partner,
      String status,
      String orderId,
      LocalDate from,
      LocalDate to) {
    Page<OrderReconciliationResult> orderPage =
        resultRepository.findByJobIdAndPartner(
            jobId,
            blankToNull(partner),
            blankToNull(status),
            blankToNull(orderId),
            dayStart(from),
            nextDayStart(to),
            PageRequest.of(page, size));
    List<String> orderIds =
        orderPage.getContent().stream().map(OrderReconciliationResult::getOrderId).toList();
    if (orderIds.isEmpty()) {
      return List.of();
    }
    List<OrderReconciliationLineResult> lines =
        lineResultRepository.findByJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
            jobId, orderIds);
    // Resolve batch_id → job import (file + thời điểm) để FE hiện "phiên bản giá đã dùng" mỗi dòng.
    Map<UUID, PriceImportJob> batchJobs = loadBatchJobs(lines);
    return lines.stream().map(e -> toLineResponse(e, batchJobs)).toList();
  }

  /** Gom batch_id (xưởng + KM) của các dòng rồi nạp price_import_jobs 1 lượt (tránh N+1). */
  private Map<UUID, PriceImportJob> loadBatchJobs(List<OrderReconciliationLineResult> lines) {
    java.util.Set<UUID> ids = new java.util.HashSet<>();
    for (OrderReconciliationLineResult e : lines) {
      if (e.getFactoryBatchId() != null) {
        ids.add(e.getFactoryBatchId());
      }
      if (e.getPromotionBatchId() != null) {
        ids.add(e.getPromotionBatchId());
      }
    }
    if (ids.isEmpty()) {
      return Map.of();
    }
    return priceImportJobRepository.findAllById(ids).stream()
        .collect(Collectors.toMap(PriceImportJob::getId, j -> j));
  }

  // ----- Import danh sách REMAKE (loại package cũ khỏi đối soát) -----

  @Override
  @Transactional
  public int importRemakes(UUID jobId, byte[] content) {
    // Parse (order_id, new_ff_id) từ file "Order Remake List". Chỉ giữ remake thuộc job này
    // (order_id
    // có trong report) → tránh lưu rác + phát hiện upload nhầm file kỳ khác.
    Set<String> jobOrderIds = new HashSet<>(recordRepository.findOrderIdsByImportJobId(jobId));
    List<String[]> pairs =
        parseRemakes(content); // mỗi phần tử = {order_id, new_ff_id (package loại)}
    int stored = 0;
    for (String[] pair : pairs) {
      String orderId = pair[0];
      String remadePackage = pair[1];
      if (!jobOrderIds.contains(orderId)) {
        continue; // remake của order không thuộc kỳ này → bỏ qua
      }
      // Cộng dồn: chỉ thêm khi chưa có (job, order, package).
      if (!remadePackageRepository.existsByJobIdAndOrderIdAndPackageId(
          jobId, orderId, remadePackage)) {
        remadePackageRepository.save(
            RemadePackage.builder().jobId(jobId).orderId(orderId).packageId(remadePackage).build());
      }
      stored++;
    }
    if (!jobOrderIds.isEmpty() && stored == 0) {
      throw new ReconciliationException(
          "File remake không có đơn nào thuộc kỳ đối soát này (có thể là file kỳ khác).");
    }
    log.info("Import remake job {}: {} package remade thuộc kỳ (đã cộng dồn).", jobId, stored);
    // CHỈ tính lại các order có package remade (giữ payment + sửa tay của phần còn lại), KHÔNG
    // recompute toàn job để tránh mất "sửa đối soát"/payment và xoá hàng loạt (an toàn khi song
    // song).
    Set<String> affectedOrders =
        remadePackageRepository.findByJobId(jobId).stream()
            .map(RemadePackage::getOrderId)
            .collect(Collectors.toSet());
    applyRemakeToOrders(jobId, affectedOrders);
    return stored;
  }

  /**
   * Áp remake vào snapshot CHỈ cho các order bị ảnh hưởng: tính lại (system + self) từ record đã
   * loại package cũ, GIỮ NGUYÊN buyer_paid_actual (payment) và các ô đã sửa tay của dòng còn lại.
   */
  private void applyRemakeToOrders(UUID jobId, Set<String> orderIds) {
    if (orderIds.isEmpty()) {
      return;
    }
    List<OrderReconResponse> recon = computeOrders(jobId, new ArrayList<>(orderIds));
    recomputeAndPersistOrders(jobId, orderIds, recon, REMAKE_NOTE, false);
  }

  /**
   * Ghi đè snapshot của {@code orderIds} bằng bản tính lại {@code recon} (system + self), GIỮ
   * buyer_paid_actual (payment) và đắp lại các ô đã sửa tay của dòng còn lại; thêm {@code noteTag}
   * vào Ghi chú order (null → không thêm). Xoá/ghi lại CHỈ dòng của các order này (không đụng order
   * khác → an toàn khi có op song song).
   */
  private void recomputeAndPersistOrders(
      UUID jobId,
      Set<String> orderIds,
      List<OrderReconResponse> recon,
      String noteTag,
      boolean markTierEdited) {
    if (orderIds.isEmpty()) {
      return;
    }
    // Giữ ô đã sửa tay của các dòng CÒN LẠI (theo line key) để đắp lại sau khi tính lại.
    Map<String, LineEdit> editsByKey = new HashMap<>();
    for (OrderReconciliationLineResult l :
        lineResultRepository.findByJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
            jobId, orderIds)) {
      if (l.isManuallyEdited()) {
        editsByKey.put(
            lineKey(l.getOrderId(), l.getPackageId(), l.getShippingSeq(), l.getSku()),
            new LineEdit(
                l.isBaseEdited(),
                l.getBaseSelf(),
                l.isShipEdited(),
                l.getShipSelf(),
                l.isTaxEdited(),
                l.getTaxSelf(),
                l.isScanEdited(),
                l.getScanSelf(),
                l.isDiscountEdited(),
                l.getDiscountSelf(),
                l.getNote()));
      }
    }
    Map<String, OrderReconResponse> reconByOrder =
        recon.stream().collect(Collectors.toMap(OrderReconResponse::orderId, r -> r, (a, b) -> a));
    // Ghi lại DÒNG của các order này: xoá dòng cũ (scoped) rồi insert dòng mới + đắp lại sửa tay.
    lineResultRepository.deleteByJobIdAndOrderIdIn(jobId, orderIds);
    Map<String, List<OrderReconciliationLineResult>> newLinesByOrder = new HashMap<>();
    List<OrderReconciliationLineResult> newLines = new ArrayList<>();
    for (OrderReconResponse o : recon) {
      for (LineReconResponse lr : o.lines()) {
        OrderReconciliationLineResult e = toLineEntity(jobId, lr);
        carryEdits(
            e,
            editsByKey.get(
                lineKey(e.getOrderId(), e.getPackageId(), e.getShippingSeq(), e.getSku())));
        newLines.add(e);
        newLinesByOrder.computeIfAbsent(e.getOrderId(), k -> new ArrayList<>()).add(e);
      }
    }
    lineResultRepository.saveAll(newLines);
    // Cập nhật ORDER tại chỗ: system side + tier từ bản tính lại, self side + status từ dòng (đã
    // đắp
    // sửa tay); GIỮ buyer_paid_actual để không mất payment.
    List<OrderReconciliationResult> existing =
        resultRepository.findByJobIdAndOrderIdIn(jobId, orderIds);
    for (OrderReconciliationResult o : existing) {
      OrderReconResponse fresh = reconByOrder.get(o.getOrderId());
      if (fresh == null) {
        continue;
      }
      o.setSellerTier(fresh.sellerTier());
      o.setTierEdited(markTierEdited);
      o.setBaseSystem(fresh.baseSystem());
      o.setShipSystem(fresh.shipSystem());
      o.setTaxSystem(fresh.taxSystem());
      o.setSellerPaidSystem(fresh.sellerPaidSystem());
      o.setDiscount(fresh.discount());
      o.setTierDiffT6T0(fresh.tierDiffT6T0());
      o.setSellerPaidOnly(fresh.sellerPaidOnly());
      recomputeOrder(o, newLinesByOrder.getOrDefault(o.getOrderId(), List.of()), fresh.refunded());
      // Đánh dấu ở Ghi chú (không nhân đôi khi áp lại).
      if (noteTag != null && (o.getNote() == null || !o.getNote().contains(noteTag))) {
        o.setNote(appendNote(o.getNote(), noteTag));
      }
    }
    resultRepository.saveAll(existing);
  }

  /**
   * Áp SỬA TIER cho các đơn lệch: tính lại đơn theo tier mới (base/ship/tax theo bảng giá tier đó),
   * GIỮ payment + các ô đã sửa tay. Gom theo (seller, tier) vì {@link
   * #computeOrdersWithTierOverride} ép 1 seller mỗi lần. Đánh dấu Ghi chú "sửa tier".
   */
  /**
   * Discount đã sửa tay từ các lần import TRƯỚC (lineKey → số tiền). Phải nạp lại mỗi lần tính lại
   * đơn, nếu không thuế sẽ quay về tính theo discount gốc của report dù kế toán đã sửa.
   */
  private Map<String, BigDecimal> editedDiscountByLine(UUID jobId, Set<String> orderIds) {
    Map<String, BigDecimal> out = new HashMap<>();
    for (OrderReconciliationLineResult l :
        lineResultRepository.findByJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
            jobId, orderIds)) {
      if (l.isDiscountEdited() && l.getDiscountSelf() != null) {
        out.put(
            lineKey(l.getOrderId(), l.getPackageId(), l.getShippingSeq(), l.getSku()),
            l.getDiscountSelf());
      }
    }
    return out;
  }

  /** Discount GỐC của report theo lineKey — mốc so sánh để biết ô Discount có thực sự bị sửa. */
  private Map<String, BigDecimal> reportDiscountByLine(UUID jobId, Set<String> orderIds) {
    Map<String, BigDecimal> out = new HashMap<>();
    for (SaleReportRecord r :
        recordRepository.findByImportJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
            jobId, orderIds)) {
      out.put(
          lineKey(r.getOrderId(), r.getPackageId(), r.getShippingSeq(), r.getSku()),
          nz(r.getDiscount()));
    }
    return out;
  }

  /**
   * Ô Discount trong file có khác discount ĐANG ÁP của dòng không. Discount đang áp = số đã sửa tay
   * trước đó, chưa sửa thì là số gốc của report. Ô trống = không sửa.
   */
  private static boolean discountDiffers(
      LineCorrection c,
      List<OrderReconciliationLineResult> storedLines,
      BigDecimal reportDiscount) {
    if (c.discountSelf() == null || storedLines == null || storedLines.isEmpty()) {
      return false;
    }
    BigDecimal edited = storedLines.get(0).getDiscountSelf();
    BigDecimal current = edited != null ? edited : nz(reportDiscount);
    return c.discountSelf().compareTo(current) != 0;
  }

  /**
   * 1 đơn chỉ được nằm trong ĐÚNG MỘT nhóm sửa mỗi lần import (tier / discount / base-ship-tax).
   */
  private static void assertSingleEditGroupPerOrder(
      Set<String> tierOrders, Set<String> discountOrders, Set<String> numericOrders) {
    for (String orderId : tierOrders) {
      if (discountOrders.contains(orderId) || numericOrders.contains(orderId)) {
        throw new ReconciliationException(
            "Order "
                + orderId
                + ": 1 lần chỉ sửa TIER, hoặc Discount, hoặc base/ship/tax"
                + " — tách thành nhiều lần import.");
      }
    }
    for (String orderId : discountOrders) {
      if (numericOrders.contains(orderId)) {
        throw new ReconciliationException(
            "Order "
                + orderId
                + ": 1 lần chỉ sửa Discount hoặc base/ship/tax, không cả hai"
                + " — tách thành 2 lần import.");
      }
    }
  }

  /**
   * SỬA DISCOUNT: tính lại đơn ĐÚNG NHƯ lúc import sale report nhưng với discount mới — base/ship
   * theo bảng giá hiện tại, thuế theo {@code rate × (base + ship − discount mới)}. Ô đã sửa tay
   * trước đó (kể cả TAX) được {@code recomputeAndPersistOrders} đắp lại nên KHÔNG bị ghi đè.
   */
  private void applyDiscountCorrections(
      UUID jobId, Set<String> orderIds, Map<String, BigDecimal> discountByLineKey) {
    // Discount sửa lần này ĐÈ lên discount đã sửa các lần trước của cùng đơn (dòng khác giữ
    // nguyên).
    Map<String, BigDecimal> merged = new HashMap<>(editedDiscountByLine(jobId, orderIds));
    merged.putAll(discountByLineKey);
    List<OrderReconciliationResult> orders =
        resultRepository.findByJobIdAndOrderIdIn(jobId, orderIds);

    // Đơn CHƯA sửa tier: tính lại bình thường, tier suy theo lịch sử seller.
    List<String> plain =
        orders.stream()
            .filter(o -> !o.isTierEdited())
            .map(OrderReconciliationResult::getOrderId)
            .toList();
    if (!plain.isEmpty()) {
      recomputeAndPersistOrders(
          jobId,
          new LinkedHashSet<>(plain),
          computeOrdersOverriding(jobId, plain, null, null, merged),
          DISCOUNT_EDIT_NOTE,
          false);
    }
    applyDiscountForTierEdited(
        jobId, orders.stream().filter(OrderReconciliationResult::isTierEdited).toList(), merged);
    stampDiscountEdits(jobId, orderIds, discountByLineKey);
  }

  /**
   * Đơn ĐÃ SỬA TIER: phải ÉP LẠI đúng tier kế toán đã chọn khi tính lại theo discount, nếu không
   * base sẽ quay về giá của tier suy theo lịch sử seller (tier cũ) và cờ {@code tierEdited} bị xoá.
   * Gom theo (seller, tier) vì mỗi lần chỉ ép được 1 tier cho 1 seller — mirror {@code
   * repriceTierEdited}.
   */
  private void applyDiscountForTierEdited(
      UUID jobId,
      List<OrderReconciliationResult> tierEdited,
      Map<String, BigDecimal> discountByLineKey) {
    Map<String, List<String>> byGroup = new LinkedHashMap<>(); // "sellerId|tier" → orderIds
    for (OrderReconciliationResult o : tierEdited) {
      if (o.getSellerId() == null || o.getSellerTier() == null) {
        continue; // không đủ thông tin ép tier → giữ nguyên, không tính lại (an toàn hơn tính sai)
      }
      byGroup
          .computeIfAbsent(o.getSellerId() + "|" + o.getSellerTier(), k -> new ArrayList<>())
          .add(o.getOrderId());
    }
    for (Map.Entry<String, List<String>> g : byGroup.entrySet()) {
      int sep = g.getKey().lastIndexOf('|');
      String sellerId = g.getKey().substring(0, sep);
      int tier = Integer.parseInt(g.getKey().substring(sep + 1));
      recomputeAndPersistOrders(
          jobId,
          new LinkedHashSet<>(g.getValue()),
          computeOrdersOverriding(jobId, g.getValue(), sellerId, tier, discountByLineKey),
          DISCOUNT_EDIT_NOTE,
          true); // giữ cờ tierEdited
    }
  }

  /** Ghi số discount đã sửa vào dòng để lần tính lại sau còn dùng (mirror các ô *_edited khác). */
  private void stampDiscountEdits(
      UUID jobId, Set<String> orderIds, Map<String, BigDecimal> discountByLineKey) {
    List<OrderReconciliationLineResult> lines =
        lineResultRepository.findByJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
            jobId, orderIds);
    for (OrderReconciliationLineResult l : lines) {
      BigDecimal edited =
          discountByLineKey.get(
              lineKey(l.getOrderId(), l.getPackageId(), l.getShippingSeq(), l.getSku()));
      if (edited != null) {
        l.setDiscountSelf(scale2(edited));
        l.setDiscountEdited(true);
        l.setManuallyEdited(true);
      }
    }
    lineResultRepository.saveAll(lines);
  }

  private void applyTierCorrections(UUID jobId, Map<String, Integer> tierByOrder) {
    if (tierByOrder.isEmpty()) {
      return;
    }
    Set<String> orderIds = tierByOrder.keySet();
    Map<String, String> sellerByOrder =
        resultRepository.findByJobIdAndOrderIdIn(jobId, orderIds).stream()
            .filter(o -> o.getSellerId() != null)
            .collect(
                Collectors.toMap(
                    OrderReconciliationResult::getOrderId,
                    OrderReconciliationResult::getSellerId,
                    (a, b) -> a));
    Map<String, List<String>> byGroup = new LinkedHashMap<>(); // "sellerId|tier" → orderIds
    for (String orderId : orderIds) {
      String sellerId = sellerByOrder.get(orderId);
      if (sellerId == null) {
        continue; // order không có trong snapshot (chưa đối soát) → bỏ qua
      }
      byGroup
          .computeIfAbsent(sellerId + "|" + tierByOrder.get(orderId), k -> new ArrayList<>())
          .add(orderId);
    }
    List<OrderReconResponse> recon = new ArrayList<>();
    for (Map.Entry<String, List<String>> g : byGroup.entrySet()) {
      int sep = g.getKey().lastIndexOf('|');
      String sellerId = g.getKey().substring(0, sep);
      int tier = Integer.parseInt(g.getKey().substring(sep + 1));
      recon.addAll(computeOrdersWithTierOverride(jobId, g.getValue(), sellerId, tier));
    }
    recomputeAndPersistOrders(jobId, orderIds, recon, TIER_EDIT_NOTE, true);
  }

  // ----- Đối soát lại theo bảng giá HIỆN TẠI (sau khi bổ sung bảng giá còn thiếu) -----

  @Override
  @Transactional
  public RepriceSummary repriceWithCurrentPrices(UUID jobId) {
    long startedAt = System.currentTimeMillis();
    // Kỳ đã CHỐT (hoàn thành đối soát) thì số liệu không được đổi nữa — muốn tính lại phải đưa về
    // "chưa hoàn thành" trước. Chặn ở BE để tránh sửa số qua API dù FE đã ẩn nút.
    boolean completed =
        importJobRepository.findById(jobId).map(SaleReportImportJob::isCompleted).orElse(false);
    if (completed) {
      throw new ReconciliationException(
          "Lần đối soát này đã hoàn thành nên không tính lại được."
              + " Hãy bấm \"Đưa lại\" về chưa hoàn thành trước khi đối soát lại theo bảng giá mới.");
    }
    List<OrderReconciliationResult> snapshot = resultRepository.findByJobId(jobId);
    if (snapshot.isEmpty()) {
      throw new ReconciliationException(
          "Lần đối soát này chưa có kết quả đã lưu để tính lại theo bảng giá hiện tại.");
    }
    // CHỈ tính lại PHẦN LỆCH: đơn đã KHỚP là số đã chốt → không đụng vào (kể cả đơn đã sửa tier mà
    // khớp). Đơn có dòng SỬA TAY (base/ship/tax/scan) cũng bỏ qua — kế toán đã chốt số bằng tay,
    // giá mới không được ghi đè.
    Set<String> manuallyEdited =
        new HashSet<>(lineResultRepository.findManuallyEditedOrderIds(jobId));
    List<OrderReconciliationResult> targets =
        snapshot.stream()
            .filter(o -> !MATCHED.equals(o.getStatus()))
            .filter(o -> !manuallyEdited.contains(o.getOrderId()))
            .toList();
    int skippedManual =
        (int)
            snapshot.stream()
                .filter(o -> !MATCHED.equals(o.getStatus()))
                .filter(o -> manuallyEdited.contains(o.getOrderId()))
                .count();
    if (targets.isEmpty()) {
      return new RepriceSummary(0, 0, 0, 0, 0, skippedManual);
    }
    // Trạng thái + số tự tính TRƯỚC khi tính lại (entity đang managed sẽ bị ghi đè tại chỗ) → để
    // báo đúng "bao nhiêu đơn nay đã có giá / đổi số".
    Map<String, String> statusBefore = new HashMap<>();
    Map<String, BigDecimal> selfBefore = new HashMap<>();
    for (OrderReconciliationResult o : targets) {
      statusBefore.put(o.getOrderId(), o.getStatus());
      selfBefore.put(o.getOrderId(), o.getBuyerPaidSelf());
    }
    repriceOrders(jobId, targets);
    RepriceSummary summary = summarizeReprice(targets, statusBefore, selfBefore, skippedManual);
    log.info(
        "repriceWithCurrentPrices job {}: {} đơn lệch tính lại ({} bỏ qua vì đã sửa tay),"
            + " {} đơn có giá mới, {} đơn chuyển sang khớp, {} đơn vẫn thiếu giá trong {} ms",
        jobId,
        summary.ordersScanned(),
        summary.ordersSkippedManual(),
        summary.ordersPricedNow(),
        summary.ordersMatched(),
        summary.ordersStillMissingPrice(),
        System.currentTimeMillis() - startedAt);
    return summary;
  }

  /**
   * Tính lại {@code targets} theo bảng giá hiện tại, chia lô {@link #REPRICE_CHUNK} order để không
   * nạp cả job vào bộ nhớ và không sinh mệnh đề IN quá dài. Đơn ĐÃ SỬA TIER đi nhánh riêng để giữ
   * tier kế toán đã chỉnh.
   */
  private void repriceOrders(UUID jobId, List<OrderReconciliationResult> targets) {
    for (int from = 0; from < targets.size(); from += REPRICE_CHUNK) {
      List<OrderReconciliationResult> chunk =
          targets.subList(from, Math.min(from + REPRICE_CHUNK, targets.size()));
      List<String> plain =
          chunk.stream()
              .filter(o -> !o.isTierEdited())
              .map(OrderReconciliationResult::getOrderId)
              .toList();
      if (!plain.isEmpty()) {
        recomputeAndPersistOrders(
            jobId, new LinkedHashSet<>(plain), computeOrders(jobId, plain), null, false);
      }
      repriceTierEdited(
          jobId, chunk.stream().filter(OrderReconciliationResult::isTierEdited).toList());
    }
  }

  /**
   * Tính lại các đơn ĐÃ SỬA TIER bằng bảng giá mới nhưng ÉP lại tier đang lưu trong snapshot — nếu
   * tính theo tier lịch sử sẽ xoá mất chỉnh tay của kế toán. Gom theo (seller, tier) vì {@link
   * #computeOrdersWithTierOverride} ép 1 seller mỗi lần.
   */
  private void repriceTierEdited(UUID jobId, List<OrderReconciliationResult> tierEdited) {
    if (tierEdited.isEmpty()) {
      return;
    }
    Map<String, List<String>> byGroup = new LinkedHashMap<>(); // "sellerId|tier" → orderIds
    for (OrderReconciliationResult o : tierEdited) {
      if (o.getSellerId() == null || o.getSellerTier() == null) {
        continue; // không đủ thông tin ép tier → giữ nguyên, không tính lại (an toàn hơn tính sai)
      }
      byGroup
          .computeIfAbsent(o.getSellerId() + "|" + o.getSellerTier(), k -> new ArrayList<>())
          .add(o.getOrderId());
    }
    for (Map.Entry<String, List<String>> g : byGroup.entrySet()) {
      int sep = g.getKey().lastIndexOf('|');
      String sellerId = g.getKey().substring(0, sep);
      int tier = Integer.parseInt(g.getKey().substring(sep + 1));
      recomputeAndPersistOrders(
          jobId,
          new LinkedHashSet<>(g.getValue()),
          computeOrdersWithTierOverride(jobId, g.getValue(), sellerId, tier),
          null,
          true);
    }
  }

  /**
   * Đối chiếu trạng thái/số tự tính trước–sau của tập đơn vừa tính lại thành số liệu trả về FE. Mọi
   * đơn trong {@code targets} đều CHƯA khớp trước khi tính lại → {@code ordersMatched} chính là số
   * đơn VỪA chuyển sang khớp nhờ bảng giá mới.
   */
  private static RepriceSummary summarizeReprice(
      List<OrderReconciliationResult> targets,
      Map<String, String> statusBefore,
      Map<String, BigDecimal> selfBefore,
      int skippedManual) {
    int pricedNow = 0;
    int stillMissing = 0;
    int changed = 0;
    int matched = 0;
    for (OrderReconciliationResult o : targets) {
      boolean wasMissing = MISSING_PRICE.equals(statusBefore.get(o.getOrderId()));
      if (MISSING_PRICE.equals(o.getStatus())) {
        stillMissing++;
      } else if (wasMissing) {
        pricedNow++;
      }
      if (amountChanged(selfBefore.get(o.getOrderId()), o.getBuyerPaidSelf())) {
        changed++;
      }
      if (MATCHED.equals(o.getStatus())) {
        matched++;
      }
    }
    return new RepriceSummary(
        targets.size(), pricedNow, stillMissing, changed, matched, skippedManual);
  }

  /**
   * So 2 số tiền có thể null (null = chưa tính được): khác nhau khi lệch quá 2 chữ số thập phân.
   */
  private static boolean amountChanged(BigDecimal before, BigDecimal after) {
    if (before == null || after == null) {
      return before != after;
    }
    return scale2(before).compareTo(scale2(after)) != 0;
  }

  /** Ô đã sửa tay cần bảo toàn khi tính lại dòng (remake). */
  private record LineEdit(
      boolean baseEdited,
      BigDecimal baseSelf,
      boolean shipEdited,
      BigDecimal shipSelf,
      boolean taxEdited,
      BigDecimal taxSelf,
      boolean scanEdited,
      BigDecimal scanSelf,
      boolean discountEdited,
      BigDecimal discountSelf,
      String note) {}

  /** Đắp lại các ô đã sửa tay từ snapshot cũ vào dòng vừa tính lại (giữ "sửa đối soát"). */
  private static void carryEdits(OrderReconciliationLineResult fresh, LineEdit edit) {
    if (edit == null) {
      return;
    }
    if (edit.baseEdited()) {
      fresh.setBaseSelf(edit.baseSelf());
      fresh.setBaseEdited(true);
    }
    if (edit.shipEdited()) {
      fresh.setShipSelf(edit.shipSelf());
      fresh.setShipEdited(true);
    }
    if (edit.taxEdited()) {
      fresh.setTaxSelf(edit.taxSelf());
      fresh.setTaxEdited(true);
    }
    if (edit.scanEdited()) {
      fresh.setScanSelf(edit.scanSelf());
      fresh.setScanEdited(true);
    }
    if (edit.discountEdited()) {
      fresh.setDiscountSelf(edit.discountSelf());
      fresh.setDiscountEdited(true);
    }
    fresh.setLineTotal(
        scale2(nz(fresh.getBaseSelf()).add(nz(fresh.getShipSelf())).add(nz(fresh.getTaxSelf()))));
    fresh.setPriced(fresh.getBaseSelf() != null);
    fresh.setManuallyEdited(true);
    fresh.setNote(edit.note());
  }

  /**
   * Parse file Order Remake List → danh sách cặp {order_id, New FF ID}. Dedupe; bỏ dòng thiếu cột.
   */
  private static List<String[]> parseRemakes(byte[] content) {
    String text = new String(content, StandardCharsets.UTF_8);
    if (!text.isEmpty() && text.charAt(0) == '﻿') {
      text = text.substring(1); // bỏ BOM UTF-8
    }
    CSVFormat fmt =
        CSVFormat.DEFAULT
            .builder()
            .setHeader()
            .setSkipHeaderRecord(true)
            .setAllowMissingColumnNames(true)
            .setAllowDuplicateHeaderNames(true)
            .setTrim(true)
            .setIgnoreEmptyLines(true)
            .build();
    Map<String, String[]> deduped = new LinkedHashMap<>();
    try (CSVParser parser = CSVParser.parse(new StringReader(text), fmt)) {
      for (CSVRecord r : parser) {
        String orderId = csvCol(r, "Order ID");
        // Loại package theo cột NEW FF ID (package remake mới) khỏi đối soát — KHÔNG dùng Old FF
        // ID.
        String newFf = csvCol(r, "New FF ID");
        if (orderId.isEmpty() || newFf.isEmpty()) {
          continue;
        }
        deduped.putIfAbsent(
            orderId + "|" + newFf, new String[] {orderId, newFf}); // tránh nhân đôi dòng trùng
      }
    } catch (IOException e) {
      throw new ReconciliationException("Không đọc được file remake.");
    }
    return new ArrayList<>(deduped.values());
  }

  /** Lấy cột CSV theo tên (an toàn khi thiếu); trim, "" nếu không có. */
  private static String csvCol(CSVRecord r, String name) {
    if (!r.isMapped(name) || !r.isSet(name)) {
      return "";
    }
    String v = r.get(name);
    return v == null ? "" : v.trim();
  }

  /**
   * Loại các dòng thuộc package REMAKE (New FF ID trong file Order Remake List) khỏi tập record của
   * job trước khi đối soát: package làm lại không tính vào giá. Không có remake → trả nguyên list.
   */
  private List<SaleReportRecord> excludeRemade(UUID jobId, List<SaleReportRecord> records) {
    List<RemadePackage> remade = remadePackageRepository.findByJobId(jobId);
    if (remade.isEmpty() || records.isEmpty()) {
      return records;
    }
    Set<String> excluded =
        remade.stream()
            .map(rp -> rp.getOrderId() + "|" + rp.getPackageId())
            .collect(Collectors.toSet());
    return records.stream()
        .filter(r -> !excluded.contains(r.getOrderId() + "|" + r.getPackageId()))
        .toList();
  }

  // ----- Import file sửa đối soát (override từng dòng) -----

  @Override
  @Transactional
  public LineCorrectionSummary importLineCorrections(UUID jobId, byte[] content) {
    List<LineCorrection> corrections = correctionParser.parse(content);
    if (corrections.isEmpty()) {
      throw new ReconciliationException("File không có dòng nào để sửa.");
    }
    Set<String> fileOrderIds =
        corrections.stream().map(LineCorrection::orderId).collect(Collectors.toSet());
    List<OrderReconciliationResult> storedResults =
        resultRepository.findByJobIdAndOrderIdIn(jobId, fileOrderIds);
    Set<String> matchedOrderIds =
        storedResults.stream()
            .filter(o -> "MATCHED".equals(o.getStatus()))
            .map(OrderReconciliationResult::getOrderId)
            .collect(Collectors.toSet());

    List<LineCorrection> activeCorrections =
        corrections.stream().filter(c -> !matchedOrderIds.contains(c.orderId())).toList();

    // Snapshot HIỆN TẠI (trước mọi thay đổi) để so sánh "đã đổi": tier theo order + dòng theo line
    // key. Cột "Seller tier"/base/ship/tax trong file xuất đều PRE-FILL số đang lưu → chỉ coi là
    // sửa
    // khi giá trị KHÁC snapshot (giống differs của base/ship/tax).
    final Map<String, Integer> storedTierByOrder =
        storedResults.stream()
            .filter(o -> o.getSellerTier() != null)
            .collect(
                Collectors.toMap(
                    OrderReconciliationResult::getOrderId,
                    OrderReconciliationResult::getSellerTier,
                    (a, b) -> a));
    List<OrderReconciliationLineResult> storedLines =
        lineResultRepository.findByJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
            jobId, fileOrderIds);
    Map<String, List<OrderReconciliationLineResult>> storedByKey = new HashMap<>();
    for (OrderReconciliationLineResult l : storedLines) {
      storedByKey
          .computeIfAbsent(
              lineKey(l.getOrderId(), l.getPackageId(), l.getShippingSeq(), l.getSku()),
              k -> new ArrayList<>())
          .add(l);
    }

    // Ô "Ghi chú" đổi nội dung → lưu kể cả khi dòng không sửa số, kể cả đơn đã khớp (ghi chú không
    // làm đổi số nên không cần chặn như sửa số). So với đúng bản file đã xuất ra.
    Map<String, String> orderNoteById = new HashMap<>();
    storedResults.forEach(o -> orderNoteById.put(o.getOrderId(), o.getNote()));
    Map<String, NoteEdit> noteEdits = noteEditsByLineKey(corrections, storedByKey, orderNoteById);
    if (activeCorrections.isEmpty() && noteEdits.isEmpty()) {
      return new LineCorrectionSummary(corrections.size(), 0, 0, 0);
    }

    // Discount GỐC của report theo dòng: file xuất ra đã điền sẵn số này, nhập lại y nguyên thì
    // KHÔNG tính là sửa (tránh tính lại cả đơn chỉ vì kế toán không đụng tới ô đó).
    Map<String, BigDecimal> reportDiscountByKey = reportDiscountByLine(jobId, fileOrderIds);

    // Phân loại từng dòng: đổi TIER (khác tier snapshot), đổi DISCOUNT, hoặc đổi SỐ
    // (base/ship/tax/scan khác dòng snapshot). 3 nhóm LOẠI TRỪ nhau trong cùng 1 đơn.
    Map<String, Integer> tierByOrder = new LinkedHashMap<>();
    Map<String, BigDecimal> discountByLineKey = new LinkedHashMap<>();
    Set<String> discountOrders = new LinkedHashSet<>();
    Set<String> numericOrders = new HashSet<>();
    for (LineCorrection c : activeCorrections) {
      Integer storedTier = storedTierByOrder.get(c.orderId());
      boolean tierChanged = c.tier() != null && storedTier != null && !c.tier().equals(storedTier);
      boolean numChanged = false;
      String key = lineKey(c.orderId(), c.packageId(), c.shippingSeq(), c.sku());
      for (OrderReconciliationLineResult l : storedByKey.getOrDefault(key, List.of())) {
        if (numericDiffers(l, c)) {
          numChanged = true;
          break;
        }
      }
      boolean discountChanged =
          discountDiffers(c, storedByKey.get(key), reportDiscountByKey.get(key));
      int groups = (tierChanged ? 1 : 0) + (numChanged ? 1 : 0) + (discountChanged ? 1 : 0);
      if (groups > 1) {
        throw new ReconciliationException(
            "Order "
                + c.orderId()
                + " (SKU "
                + c.sku()
                + "): 1 dòng chỉ đổi MỘT trong Seller tier / Discount / base-ship-tax.");
      }
      if (tierChanged) {
        Integer prev = tierByOrder.putIfAbsent(c.orderId(), c.tier());
        if (prev != null && !prev.equals(c.tier())) {
          throw new ReconciliationException(
              "Order " + c.orderId() + " có nhiều Seller tier khác nhau trong file.");
        }
      }
      if (discountChanged) {
        discountByLineKey.put(key, c.discountSelf());
        discountOrders.add(c.orderId());
      }
      if (numChanged) {
        numericOrders.add(c.orderId());
      }
    }
    assertSingleEditGroupPerOrder(tierByOrder.keySet(), discountOrders, numericOrders);

    // 1) SỬA TIER: tính lại đơn theo tier mới (giữ payment + ô đã sửa tay).
    if (!tierByOrder.isEmpty()) {
      applyTierCorrections(jobId, tierByOrder);
    }

    // 1b) SỬA DISCOUNT: tính lại đơn với discount mới (như lúc import sale report có discount đó).
    if (!discountOrders.isEmpty()) {
      applyDiscountCorrections(jobId, discountOrders, discountByLineKey);
    }

    // 2) SỬA SỐ (chỉ order KHÔNG đổi tier; dùng lại dòng snapshot đã load — dòng order tier đã bị
    // xoá/ghi lại ở bước 1 nên KHÔNG đụng vào để tránh ghi đè bản tính-lại-theo-tier).
    int editedLines = 0;
    Set<String> touchedOrders = new HashSet<>();
    Set<String> notedKeys = new HashSet<>();
    for (LineCorrection c : activeCorrections) {
      if (tierByOrder.containsKey(c.orderId()) || discountOrders.contains(c.orderId())) {
        continue; // đơn đã được TÍNH LẠI ở bước 1/1b → không ghi đè bản vừa tính
      }
      String key = lineKey(c.orderId(), c.packageId(), c.shippingSeq(), c.sku());
      for (OrderReconciliationLineResult l : storedByKey.getOrDefault(key, List.of())) {
        if (applyCorrection(l, c, noteEdits.get(key))) {
          editedLines++;
          touchedOrders.add(l.getOrderId());
          notedKeys.add(key);
        }
      }
    }
    if (editedLines > 0) {
      lineResultRepository.saveAll(
          storedLines.stream().filter(l -> !tierByOrder.containsKey(l.getOrderId())).toList());
      recomputeTouchedOrders(jobId, touchedOrders);
    }

    // 3) CHỈ SỬA GHI CHÚ: dòng có ô ghi chú đổi mà bước 2 chưa ghi (không sửa số, đơn sửa
    // tier/discount, đơn đã khớp). Đọc lại từ DB vì bước 1/1b có thể đã ghi lại dòng của đơn.
    noteEdits.keySet().removeAll(notedKeys);
    final Set<String> notedOrders = applyNoteOnlyEdits(jobId, noteEdits);
    editedLines += noteEdits.size();

    if (editedLines == 0 && tierByOrder.isEmpty() && discountOrders.isEmpty()) {
      return new LineCorrectionSummary(corrections.size(), 0, 0, 0);
    }
    // Order bị ảnh hưởng = order sửa số + sửa tier + sửa discount + sửa ghi chú; đếm lại số order
    // đã KHỚP.
    Set<String> affected = new HashSet<>(touchedOrders);
    affected.addAll(tierByOrder.keySet());
    affected.addAll(discountOrders);
    affected.addAll(notedOrders);
    int matched =
        (int)
            resultRepository.findByJobIdAndOrderIdIn(jobId, affected).stream()
                .filter(o -> "MATCHED".equals(o.getStatus()))
                .count();
    return new LineCorrectionSummary(corrections.size(), editedLines, affected.size(), matched);
  }

  /**
   * Đơn seller-paid-only có khớp payment khi tính theo DÒNG không (base+ship+tax+scan−discount) —
   * đúng công thức {@link #recomputeOrder} dùng khi bấm "đối soát lại". Khớp thì ghi lại luôn
   * self_total/buyer_paid_self theo cách tính này để số hiển thị giống hệt bản tính lại, không còn
   * cảnh cùng một đơn mà import ra số khác, tính lại ra số khác.
   *
   * @return false nếu chưa có giá (base null) hoặc lệch quá dung sai — khi đó KHÔNG đụng vào số.
   */
  private static boolean matchesLineTotals(OrderReconciliationResult o, BigDecimal actual) {
    if (o.getBaseSelf() == null) {
      return false;
    }
    BigDecimal lineSelfTotal =
        scale2(nz(o.getBaseSelf()).add(nz(o.getShipSelf())).add(nz(o.getTaxSelf())));
    BigDecimal lineBuyerPaid =
        scale2(lineSelfTotal.add(nz(o.getScanSelf())).subtract(nz(o.getDiscount())));
    if (lineBuyerPaid.subtract(scale2(actual)).abs().compareTo(TOLERANCE) > 0) {
      return false;
    }
    o.setSelfTotal(lineSelfTotal);
    o.setBuyerPaidSelf(lineBuyerPaid);
    return true;
  }

  /** True nếu dòng file có ô base/ship/tax/scan KHÁC số đang lưu (dùng nhận diện "sửa số"). */
  private static boolean numericDiffers(OrderReconciliationLineResult l, LineCorrection c) {
    return (c.baseSelf() != null && differs(l.getBaseSelf(), c.baseSelf()))
        || (c.shipSelf() != null && differs(l.getShipSelf(), c.shipSelf()))
        || (c.taxSelf() != null && differs(l.getTaxSelf(), c.taxSelf()))
        || (c.scanSelf() != null && differs(l.getScanSelf(), c.scanSelf()));
  }

  /**
   * Ghi đè các ô có giá trị KHÁC số đang lưu; trả true nếu dòng thực sự đổi. {@code noteEdit} khác
   * null = ô ghi chú cũng đổi → dùng đúng nội dung đó, không thì chỉ gắn nhãn "đã sửa tay".
   */
  private boolean applyCorrection(
      OrderReconciliationLineResult l, LineCorrection c, NoteEdit noteEdit) {
    boolean changed = false;
    if (c.baseSelf() != null && differs(l.getBaseSelf(), c.baseSelf())) {
      l.setBaseSelf(scale2(c.baseSelf()));
      l.setBaseEdited(true);
      changed = true;
    }
    if (c.shipSelf() != null && differs(l.getShipSelf(), c.shipSelf())) {
      l.setShipSelf(scale2(c.shipSelf()));
      l.setShipEdited(true);
      changed = true;
    }
    if (c.taxSelf() != null && differs(l.getTaxSelf(), c.taxSelf())) {
      l.setTaxSelf(scale2(c.taxSelf()));
      l.setTaxEdited(true);
      changed = true;
    }
    if (c.scanSelf() != null && differs(l.getScanSelf(), c.scanSelf())) {
      l.setScanSelf(scale2(c.scanSelf()));
      l.setScanEdited(true);
      changed = true;
    }
    if (!changed) {
      return false;
    }
    // lineTotal = base + ship + tax (KHÔNG gồm scan) — khớp công thức lúc tính tự động.
    l.setLineTotal(scale2(nz(l.getBaseSelf()).add(nz(l.getShipSelf())).add(nz(l.getTaxSelf()))));
    l.setPriced(l.getBaseSelf() != null);
    l.setManuallyEdited(true);
    // File xuất đã điền sẵn ghi chú cũ vào ô → nối thêm ô đó sẽ lặp lại ghi chú cũ. Ô đổi thì thay
    // bằng nội dung mới; ô giữ nguyên thì chỉ gắn nhãn "đã sửa tay" (không lặp nếu đã có).
    l.setNote(
        noteEdit != null
            ? CorrectionNotes.forLine(noteEdit.note())
            : CorrectionNotes.withManualEditMark(l.getNote()));
    return true;
  }

  /** 1 ô "Ghi chú" đã đổi trong file sửa đối soát: đơn chứa dòng đó + nội dung mới. */
  private record NoteEdit(String orderId, String note) {}

  /**
   * Các dòng có ô ghi chú KHÁC bản đã xuất (ghi chú dòng, không có thì ghi chú đơn). Khoá = line
   * key; dòng không còn trong kỳ thì bỏ qua.
   */
  private static Map<String, NoteEdit> noteEditsByLineKey(
      List<LineCorrection> corrections,
      Map<String, List<OrderReconciliationLineResult>> storedByKey,
      Map<String, String> orderNoteById) {
    Map<String, NoteEdit> out = new LinkedHashMap<>();
    for (LineCorrection c : corrections) {
      String key = lineKey(c.orderId(), c.packageId(), c.shippingSeq(), c.sku());
      List<OrderReconciliationLineResult> lines = storedByKey.get(key);
      if (lines == null || lines.isEmpty()) {
        continue;
      }
      String exported =
          CorrectionNotes.exported(lines.get(0).getNote(), orderNoteById.get(c.orderId()));
      if (CorrectionNotes.changed(c.note(), exported)) {
        out.put(key, new NoteEdit(c.orderId(), c.note()));
      }
    }
    return out;
  }

  /**
   * Ghi các ô ghi chú đã đổi vào dòng và gộp vào ghi chú đơn (cột "Ghi chú" trên bảng đơn đọc ghi
   * chú cấp đơn). KHÔNG đánh dấu sửa tay: chỉ đổi chữ, số không đổi nên "đối soát lại" vẫn được
   * chạy trên đơn đó. Trả các đơn đã ghi.
   */
  private Set<String> applyNoteOnlyEdits(UUID jobId, Map<String, NoteEdit> noteEdits) {
    if (noteEdits.isEmpty()) {
      return Set.of();
    }
    Set<String> orderIds =
        noteEdits.values().stream().map(NoteEdit::orderId).collect(Collectors.toSet());
    List<OrderReconciliationLineResult> lines =
        lineResultRepository.findByJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
            jobId, orderIds);
    Map<String, OrderReconciliationResult> orders =
        resultRepository.findByJobIdAndOrderIdIn(jobId, orderIds).stream()
            .collect(
                Collectors.toMap(
                    OrderReconciliationResult::getOrderId, Function.identity(), (a, b) -> a));
    Set<String> touched = new HashSet<>();
    for (OrderReconciliationLineResult l : lines) {
      NoteEdit edit =
          noteEdits.get(lineKey(l.getOrderId(), l.getPackageId(), l.getShippingSeq(), l.getSku()));
      if (edit == null) {
        continue;
      }
      l.setNote(CorrectionNotes.forLine(edit.note()));
      OrderReconciliationResult o = orders.get(l.getOrderId());
      if (o != null) {
        o.setNote(CorrectionNotes.mergeIntoOrder(o.getNote(), edit.note()));
      }
      touched.add(l.getOrderId());
    }
    lineResultRepository.saveAll(lines);
    resultRepository.saveAll(orders.values());
    return touched;
  }

  /**
   * order_id có refund trong lô — suy từ REPORT (cột {@code refund_amount}), KHÔNG dùng note vì
   * note là nhãn cho người xem và sửa tay được.
   */
  private Set<String> refundedOrderIds(UUID jobId, Set<String> orderIds) {
    if (orderIds.isEmpty()) {
      return Set.of();
    }
    return recordRepository
        .findByImportJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(jobId, orderIds)
        .stream()
        .filter(RevenueReconciliationServiceImpl::hasRefund)
        .map(SaleReportRecord::getOrderId)
        .collect(Collectors.toSet());
  }

  /** Tính lại trạng thái các order bị sửa từ TOÀN BỘ dòng của order (gồm cả dòng không sửa). */
  private int recomputeTouchedOrders(UUID jobId, Set<String> orderIds) {
    List<OrderReconciliationResult> orders =
        resultRepository.findByJobId(jobId).stream()
            .filter(o -> orderIds.contains(o.getOrderId()))
            .toList();
    Map<String, List<OrderReconciliationLineResult>> linesByOrder = new HashMap<>();
    for (OrderReconciliationLineResult l :
        lineResultRepository.findByJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
            jobId, orderIds)) {
      linesByOrder.computeIfAbsent(l.getOrderId(), k -> new ArrayList<>()).add(l);
    }
    Set<String> refundedOrders = refundedOrderIds(jobId, orderIds);
    int matched = 0;
    for (OrderReconciliationResult o : orders) {
      recomputeOrder(
          o,
          linesByOrder.getOrDefault(o.getOrderId(), List.of()),
          refundedOrders.contains(o.getOrderId()));
      if ("MATCHED".equals(o.getStatus())) {
        matched++;
      }
    }
    resultRepository.saveAll(orders);
    return matched;
  }

  /**
   * @param refunded đơn refund (từ REPORT, không lấy từ note) — vẫn phải tính lại từ dòng khi sửa
   *     tier/sửa số, khác đơn not-processed (đối soát theo seller_paid nên bỏ qua).
   */
  private void recomputeOrder(
      OrderReconciliationResult o, List<OrderReconciliationLineResult> lines, boolean refunded) {
    if ((o.isSellerPaidOnly() && !refunded) || lines.isEmpty()) {
      return; // đơn not-processed: đối soát theo seller_paid, không suy từ line
    }
    boolean edited = lines.stream().anyMatch(OrderReconciliationLineResult::isManuallyEdited);
    // Ghi chú cấp order = gom note các dòng đã sửa tay (để cột "Ghi chú" hiện rõ đơn này đã sửa).
    String editNote =
        lines.stream()
            .filter(OrderReconciliationLineResult::isManuallyEdited)
            .map(OrderReconciliationLineResult::getNote)
            .filter(n -> n != null && !n.isBlank())
            .distinct()
            .collect(Collectors.joining(" | "));
    if (!editNote.isBlank()) {
      o.setNote(editNote.length() <= 255 ? editNote : editNote.substring(0, 255));
    }
    boolean missing = lines.stream().anyMatch(l -> !l.isPriced() || l.getBaseSelf() == null);
    if (missing) {
      o.setStatus("MISSING_PRICE");
      o.setSelfTotal(null);
      o.setBuyerPaidSelf(null);
      o.setTaxSelf(null);
      o.setDiff(null);
      return;
    }
    BigDecimal base = sumLines(lines, OrderReconciliationLineResult::getBaseSelf);
    BigDecimal ship = sumLines(lines, OrderReconciliationLineResult::getShipSelf);
    BigDecimal tax = sumLines(lines, OrderReconciliationLineResult::getTaxSelf);
    BigDecimal scan = sumLines(lines, OrderReconciliationLineResult::getScanSelf);
    BigDecimal selfTotal = scale2(base.add(ship).add(tax));
    // Trừ discount cấp order (đã lưu sẵn từ lần tính đầy đủ gần nhất) — trước đây nhánh này BỎ QUÊN
    // discount nên đơn có discount mà bị sửa tay là buyer paid vọt lên đúng bằng số discount.
    BigDecimal buyerPaidSelf = scale2(selfTotal.add(scan).subtract(nz(o.getDiscount())));
    o.setBaseSelf(scale2(base));
    o.setShipSelf(scale2(ship));
    o.setScanSelf(scale2(scan));
    o.setTaxSelf(scale2(tax));
    o.setSelfTotal(selfTotal);
    o.setBuyerPaidSelf(buyerPaidSelf);
    // recomputeOrder chỉ chạy SAU import (remake/sửa đối soát/tier) → buyer_paid_actual == null
    // nghĩa là ĐƠN CHƯA CÓ PAYMENT THỰC TẾ → luôn "Chưa TT" (NO_PAYMENT), KHÔNG được đánh
    // MATCHED/MISMATCH khi chưa có payment (đồng bộ applyPaymentHistory + displayStatusText). Trước
    // đây nhánh else so selfTotal vs seller_paid → đánh MATCHED sai cho đơn chưa có payment (vd đơn
    // not processed sau khi import remake).
    if (o.getBuyerPaidActual() != null) {
      BigDecimal diff = scale2(buyerPaidSelf.subtract(o.getBuyerPaidActual()));
      o.setDiff(diff);
      // Rule tier6 (giống applyPaymentHistory/supplementPaymentHistory): base/buyer_paid tự tính
      // theo giá tier0 → 2 điểm khớp — diff≈0 (không gửi giá) khớp thường; diff≈Lệch T6-T0 (gửi
      // giá) khớp cashback. Nhánh này chạy SAU remake/sửa đối soát/SỬA TIER: đơn được sửa tier về 6
      // phải khớp y như đơn tier6 tính tự động. KHÔNG dùng componentsMatched cho đơn tier6 vì
      // base_self (giá tier0) không bao giờ bằng base report (giá tier6) → luôn bị đánh MISMATCH.
      if (isTier6Rule(o)) {
        String[] r = tier6Match(diff, o.getTierDiffT6T0());
        o.setStatus(r[0]);
        // GIỮ nhãn nghiệp vụ đang có ("sửa tier", note sửa tay) và chỉ THÊM nhãn cashback; nhãn
        // "lệch: x" không ghi vào note để lần tính lại sau không tích luỹ nhiều mức lệch cũ.
        o.setNote(appendNoteOnce(o.getNote(), TIER6_CASHBACK_NOTE.equals(r[1]) ? r[1] : null));
        return;
      }
      // Đơn refund: report ZERO base/ship/tax → chỉ so TỔNG (xem reconcileOrder).
      // Đơn ĐÃ SỬA TAY cũng chỉ so TỔNG: sửa tay chính là kế toán khẳng định "số report sai, số tôi
      // sửa mới đúng", nên bắt base/ship/tax phải bằng report nữa thì thành thế kẹt — chưa sửa thì
      // lệch tổng, sửa cho tổng khớp thì lệch thành phần, đơn không bao giờ về MATCHED được. Cùng
      // lý
      // do đã miễn cho tier 6 (ở trên) và refund. Chốt chặn thật vẫn giữ nguyên: TỔNG tự tính phải
      // khớp tiền THỰC THU (diff ≤ TOLERANCE) — sửa tay không "tạo" ra khớp được. Cột lệch từng
      // phần
      // vẫn hiện để truy vết.
      o.setStatus(
          (refunded || edited || componentsMatched(o)) && diff.abs().compareTo(TOLERANCE) <= 0
              ? "MATCHED"
              : "MISMATCH");
    } else {
      o.setStatus("NO_PAYMENT");
      o.setDiff(null);
    }
  }

  private static BigDecimal sumLines(
      List<OrderReconciliationLineResult> lines,
      java.util.function.Function<OrderReconciliationLineResult, BigDecimal> getter) {
    return lines.stream()
        .map(getter)
        .map(RevenueReconciliationServiceImpl::nz)
        .reduce(BigDecimal.ZERO, BigDecimal::add);
  }

  /**
   * Tổng 1 cột giá trị hệ thống (report) của các dòng order, làm tròn 2 chữ số. Trả {@code null}
   * khi KHÔNG dòng nào cung cấp giá trị (report không có cột đó) → component đó không bị đối soát
   * chặt.
   */
  private static BigDecimal sumSystem(
      List<SaleReportRecord> lines,
      java.util.function.Function<SaleReportRecord, BigDecimal> getter) {
    if (lines.stream().map(getter).noneMatch(v -> v != null)) {
      return null;
    }
    return scale2(
        lines.stream()
            .map(getter)
            .map(RevenueReconciliationServiceImpl::nz)
            .reduce(BigDecimal.ZERO, BigDecimal::add));
  }

  /**
   * Tổng BASE report cấp order = Σ(system_base_cost × qty) — BUYER_COST là giá per-unit nên nhân
   * qty để so với base_self (đã ×qty). Trả null khi report không có cột base (đơn cũ/thiếu dữ
   * liệu).
   */
  private static BigDecimal sumSystemBase(List<SaleReportRecord> lines) {
    if (lines.stream().map(SaleReportRecord::getSystemBaseCost).noneMatch(v -> v != null)) {
      return null;
    }
    return scale2(
        lines.stream()
            .map(
                r ->
                    nz(r.getSystemBaseCost())
                        .multiply(BigDecimal.valueOf(r.getQty() == null ? 1 : r.getQty())))
            .reduce(BigDecimal.ZERO, BigDecimal::add));
  }

  /**
   * 1 component khớp report khi chênh lệch self − system = 0 (đã scale2, so chính xác không float).
   * {@code system == null}: report KHÔNG cung cấp phần này → không chặn (đối soát rơi về so tổng).
   * Báo cáo thực tế luôn có base/ship (cột V/X) → nhánh này chỉ là phòng thủ cho dữ liệu thiếu/đơn
   * cũ.
   */
  private static boolean componentMatched(BigDecimal self, BigDecimal system) {
    return system == null || scale2(nz(self)).compareTo(scale2(system)) == 0;
  }

  /**
   * Đơn áp rule tier6: seller tier = 6 và đã tính được tổng chênh T6→T0 (giá tier0 có sẵn). Khi đó
   * base/buyer_paid lưu theo tier0, đối soát theo phần dư sau khi trừ cashback (Lệch T6→T0).
   */
  /**
   * Đơn áp luật tier6. Với đơn seller-paid-only, {@code tier_diff_t6_t0 != null} còn mang thêm
   * nghĩa "ĐÃ GỬI GIÁ" — vì đơn ăn giá tier0 đã bị xoá chênh T6→T0 ngay ở bước reconcile. Cố ý
   * KHÔNG dùng note làm cờ (note là nhãn cho người xem, sửa tay được).
   */
  private static boolean isTier6Rule(OrderReconciliationResult o) {
    return o.getSellerTier() != null && o.getSellerTier() == 6 && o.getTierDiffT6T0() != null;
  }

  /**
   * Có dùng được bằng chứng "gửi giá theo TỪNG ITEM" cho đơn này? Cần MỌI dòng bậc 6 tính được giá
   * đều còn base ở report. Đơn refund / not-processed bị report xoá sạch base/ship/tax → không có
   * bằng chứng nào để xét từng item → quay về luật CŨ ở cấp đơn (cả đơn gửi giá, hoặc cả đơn
   * không), đúng như trước khi có thay đổi này.
   */
  private static boolean tier6EvidenceUsable(
      List<SaleReportRecord> lines, Map<SaleReportRecord, LineCalc> calcByLine) {
    boolean anyTier6Line = false;
    for (SaleReportRecord r : lines) {
      LineCalc c = calcByLine.get(r);
      if (c == null || c.tierDiffT6T0() == null) {
        continue;
      }
      anyTier6Line = true;
      BigDecimal reportBase = baseReport(r);
      if (reportBase == null || reportBase.signum() == 0) {
        return false;
      }
    }
    return anyTier6Line;
  }

  /**
   * Dòng bậc 6 CÓ gửi giá bậc 6? Bằng chứng lấy từ CHÍNH report: {@code base report của dòng = base
   * tính (theo tier0) + 3.50 × qty}. Xưởng gửi giá theo TỪNG ITEM nên phải xét từng dòng — đơn
   * nhiều item hoàn toàn có thể một phần ăn tier0, phần còn lại ăn tier6. Chỉ gọi khi {@link
   * #tier6EvidenceUsable} đúng.
   */
  private static boolean tier6PriceSent(SaleReportRecord r, LineCalc c) {
    if (c.tierDiffT6T0() == null) {
      return false;
    }
    BigDecimal reportBase = baseReport(r);
    if (reportBase == null) {
      return false;
    }
    // tierDiffT6T0 = −3.50 × qty → report − self + tierDiff = 0 khi report đúng bằng self + phụ
    // phí.
    return scale2(reportBase.subtract(c.baseLine).add(c.tierDiffT6T0())).signum() == 0;
  }

  /**
   * Đối soát đơn tier 6 với HAI điểm khớp (buyer_paid tính theo giá tier0). {@code tierDiffT6T0} là
   * cashback THỰC ÁP của đơn — tổng chênh của những item ĐÃ gửi giá bậc 6, không phải tiềm năng của
   * mọi item (xem {@link #tier6PriceSent}):
   *
   * <ul>
   *   <li><b>Không item nào gửi giá</b>: thực tế trả theo giá tier0 → {@code diff ≈ 0} → KHỚP,
   *       KHÔNG note.
   *   <li><b>Có item gửi giá</b>: {@code diff ≈ Lệch T6-T0} của đúng các item đó → KHỚP, note
   *       "cashback tier 6". Đơn TRỘN (một phần item gửi giá) vào đúng điểm này.
   * </ul>
   *
   * Ngoài 2 điểm trên → LỆCH; mức lệch lấy khoảng cách tới điểm khớp GẦN NHẤT. Trả {@code [status,
   * note]} ({@code note} = null khi khớp thường).
   */
  static String[] tier6Match(BigDecimal diff, BigDecimal tierDiffT6T0) {
    BigDecimal residual = scale2(diff.subtract(scale2(tierDiffT6T0)));
    if (diff.abs().compareTo(TOLERANCE) <= 0) {
      return new String[] {"MATCHED", null};
    }
    if (residual.abs().compareTo(TOLERANCE) <= 0) {
      return new String[] {"MATCHED", TIER6_CASHBACK_NOTE};
    }
    BigDecimal nearest = diff.abs().compareTo(residual.abs()) <= 0 ? diff : residual;
    return new String[] {"MISMATCH", "lệch: " + nearest.toPlainString()};
  }

  /** Đối soát component-wise (§2.1): base/ship/tax mỗi phần phải khớp report (diff = 0). */
  private static boolean componentsMatched(OrderReconciliationResult o) {
    return componentMatched(o.getBaseSelf(), o.getBaseSystem())
        && componentMatched(o.getShipSelf(), o.getShipSystem())
        && componentMatched(o.getTaxSelf(), o.getTaxSystem());
  }

  /**
   * Base report PER-LINE = BUYER_COST (giá per-unit, cột {@code systemBaseCost}) × qty → cùng cơ sở
   * với base(tính) đã ×qty. null khi report không có base.
   */
  private static BigDecimal baseReport(SaleReportRecord r) {
    if (r.getSystemBaseCost() == null) {
      return null;
    }
    return scale2(
        r.getSystemBaseCost().multiply(BigDecimal.valueOf(r.getQty() == null ? 1 : r.getQty())));
  }

  /** Lệch 1 component = self − system (đã scale2); null khi thiếu self/system (report không có). */
  private static BigDecimal compDiff(BigDecimal self, BigDecimal system) {
    if (self == null || system == null) {
      return null;
    }
    return scale2(self.subtract(system));
  }

  /**
   * Base tính KHỚP base report (chênh 0, dung sai 0 như cột "Lệch base")? report null → coi KHÔNG
   * khớp.
   */
  private static boolean baseMatches(BigDecimal selfBase, BigDecimal reportBase) {
    BigDecimal d = compDiff(selfBase, reportBase);
    return d != null && d.signum() == 0;
  }

  private static boolean differs(BigDecimal current, BigDecimal next) {
    BigDecimal a = current == null ? null : current.setScale(2, RoundingMode.HALF_UP);
    BigDecimal b = next.setScale(2, RoundingMode.HALF_UP);
    return a == null || a.compareTo(b) != 0;
  }

  private static String appendNote(String existing, String add) {
    String text = (existing == null || existing.isBlank()) ? add : existing + " | " + add;
    return text.length() <= 255 ? text : text.substring(0, 255);
  }

  /**
   * Như {@link #appendNote} nhưng KHÔNG nhân đôi khi nhãn đã có — dùng cho các bước có thể chạy lại
   * nhiều lần trên cùng 1 order (bổ sung payment nhiều đợt, tính lại theo bảng giá).
   */
  private static String appendNoteOnce(String existing, String add) {
    if (add == null) {
      return existing;
    }
    if (existing != null && existing.contains(add)) {
      return existing;
    }
    return appendNote(existing, add);
  }

  private static OrderReconciliationLineResult toLineEntity(UUID jobId, LineReconResponse l) {
    return OrderReconciliationLineResult.builder()
        .jobId(jobId)
        .orderId(l.orderId())
        .packageId(l.packageId() == null ? "" : l.packageId())
        .shippingSeq(l.shippingSeq() == null ? "" : l.shippingSeq())
        .sku(l.sku())
        .qty(l.qty())
        .baseSelf(l.baseLine())
        .printSelf(l.printSelf())
        .shipSelf(l.shipSelf())
        .scanSelf(l.scanFee())
        .taxSelf(l.taxSelf())
        .taxSurchargeSelf(l.taxSurchargeSelf())
        .lineTotal(l.lineTotal())
        .priced(l.priced())
        .factoryBatchId(l.factoryBatchId())
        .promotionBatchId(l.promotionBatchId())
        .note(l.note())
        .tierDiffT6T0(l.tierDiffT6T0())
        .build();
  }

  private static LineReconResponse toLineResponse(
      OrderReconciliationLineResult e, Map<UUID, PriceImportJob> batchJobs) {
    PriceImportJob fj = e.getFactoryBatchId() == null ? null : batchJobs.get(e.getFactoryBatchId());
    PriceImportJob pj =
        e.getPromotionBatchId() == null ? null : batchJobs.get(e.getPromotionBatchId());
    return new LineReconResponse(
        e.getOrderId(),
        e.getPackageId(),
        e.getShippingSeq(),
        e.getSku(),
        null,
        e.getQty(),
        null,
        null,
        null,
        e.getScanSelf(),
        e.getShipSelf(),
        e.getBaseSelf(),
        e.getPrintSelf(),
        e.getTaxSelf(),
        e.getLineTotal(),
        e.isPriced(),
        e.getNote(),
        e.getFactoryBatchId(),
        e.getPromotionBatchId(),
        fj == null ? null : fj.getSourceFile(),
        fj == null ? null : fj.getCreatedAt(),
        pj == null ? null : pj.getSourceFile(),
        pj == null ? null : pj.getCreatedAt(),
        e.isManuallyEdited(),
        scale2(e.getTierDiffT6T0()),
        e.isBaseEdited(),
        e.isShipEdited(),
        e.isTaxEdited(),
        e.isScanEdited(),
        e.getTaxSurchargeSelf(),
        e.getDiscountSelf(),
        e.isDiscountEdited());
  }

  @Override
  @Transactional(readOnly = true)
  public OrderReconPageResponse storedResults(
      UUID jobId,
      int page,
      int size,
      String partner,
      String status,
      String orderId,
      LocalDate from,
      LocalDate to) {
    Pageable pageable = PageRequest.of(page, size);
    LocalDateTime fromDt = dayStart(from);
    LocalDateTime toDt = nextDayStart(to);
    Page<OrderReconciliationResult> result =
        resultRepository.findByJobIdAndPartner(
            jobId,
            blankToNull(partner),
            blankToNull(status),
            blankToNull(orderId),
            fromDt,
            toDt,
            pageable);
    List<OrderReconResponse> items =
        result.getContent().stream().map(RevenueReconciliationServiceImpl::toResponse).toList();
    OrderReconciliationResultRepository.ReconciliationSummaryProjection summary =
        resultRepository.sumReconciliationResults(
            jobId, blankToNull(partner), blankToNull(status), blankToNull(orderId), fromDt, toDt);
    BigDecimal selfTotal =
        summary != null ? scale2(summary.getBuyerPaidSelfTotal()) : BigDecimal.ZERO;
    BigDecimal actualTotal =
        summary != null ? scale2(summary.getBuyerPaidActualTotal()) : BigDecimal.ZERO;
    // Tổng chênh lệch CÓ DẤU (net) = tổng tính − tổng payment (đơn payment lớn/nhỏ hơn lúc tính bù
    // trừ nhau). Theo yêu cầu kế toán: ĐỂ NGUYÊN hiệu THÔ, KHÔNG trừ phần gửi giá tier6 (Lệch
    // T6-T0) — để tổng chênh lệch khớp với báo cáo plf V3 (hiệu tổng tính − tổng thực tế).
    BigDecimal diffTotal = selfTotal.subtract(actualTotal);
    BigDecimal sellerPaidSystemTotal =
        summary != null ? scale2(summary.getSellerPaidSystemTotal()) : BigDecimal.ZERO;
    // Tổng Lệch T6−T0 cả report theo bộ lọc (cấp dòng) — KHÔNG cộng theo trang.
    BigDecimal tierDiffT6T0Total =
        scale2(
            nz(
                lineResultRepository.sumTierDiffT6T0(
                    jobId,
                    blankToNull(partner),
                    blankToNull(status),
                    blankToNull(orderId),
                    fromDt,
                    toDt)));
    return new OrderReconPageResponse(
        items,
        result.getNumber(),
        result.getSize(),
        result.getTotalElements(),
        result.getTotalPages(),
        selfTotal,
        actualTotal,
        diffTotal,
        sellerPaidSystemTotal,
        tierDiffT6T0Total);
  }

  @Override
  @Transactional(readOnly = true)
  public byte[] exportResultsCsv(
      UUID jobId, String partner, boolean mismatchOnly, LocalDate from, LocalDate to) {
    // Xuất CHI TIẾT theo từng dòng (giống bảng FE): ghép report (sale_report_records) ⟷ số tự tính
    // (line snapshot) + chênh lệch/trạng thái cấp order. Lọc theo order đã đối soát (partner +
    // mismatchOnly) và theo payment_date (from/to) để KHỚP đúng bộ lọc đang xem trên bảng.
    List<OrderReconciliationResult> orders =
        resultRepository.findForExport(
            jobId, blankToNull(partner), mismatchOnly, dayStart(from), nextDayStart(to));
    // Không có order khớp bộ lọc (mismatchOnly = không có đơn lệch) → trả RỖNG để FE báo và KHÔNG
    // tải file (tránh xuất file chỉ có dòng header).
    if (orders.isEmpty()) {
      return new byte[0];
    }
    List<String> orderIds = orders.stream().map(OrderReconciliationResult::getOrderId).toList();
    Map<String, OrderReconciliationResult> orderById =
        orders.stream()
            .collect(Collectors.toMap(OrderReconciliationResult::getOrderId, o -> o, (a, b) -> a));
    List<SaleReportRecord> records =
        orderIds.isEmpty()
            ? List.of()
            : excludeRemade(
                jobId,
                recordRepository
                    .findByImportJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
                        jobId, orderIds));
    List<OrderReconciliationLineResult> lineList =
        orderIds.isEmpty()
            ? List.of()
            : lineResultRepository
                .findByJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
                    jobId, orderIds);
    Map<String, OrderReconciliationLineResult> lineByKey =
        lineList.stream()
            .collect(
                Collectors.toMap(
                    l -> lineKey(l.getOrderId(), l.getPackageId(), l.getShippingSeq(), l.getSku()),
                    l -> l,
                    (a, b) -> a));
    // Resolve batch_id → file/ngày import để xuất cột "Phiên bản giá" (giống bảng FE).
    Map<UUID, PriceImportJob> batchJobs = loadBatchJobs(lineList);

    StringWriter sw = new StringWriter();
    sw.write('﻿'); // BOM UTF-8 để Excel mở file tiếng Việt đúng encoding
    // Xuất ĐẦY ĐỦ cột như bảng "Chi tiết đối soát" trên FE (PINNED + SCROLL + đối soát +
    // order-level).
    CSVFormat fmt =
        CSVFormat.DEFAULT
            .builder()
            .setHeader(
                // Thứ tự cột KHỚP ĐÚNG bảng "Chi tiết đối soát" trên FE (SaleReportRecordsTable):
                // pinned (Payment date đầu tiên) → scroll → khối đối soát (mỗi phần: tính rồi
                // report)
                // → order-level. Đổi thứ tự phải sửa CẢ printRecord bên dưới cho khớp.
                "Payment date",
                "Order ID",
                "Package",
                "Seller ID",
                "Seller tier",
                "Product",
                "SKU",
                "Partner",
                "Ship seq",
                "FF SKU",
                "Qty",
                "Side",
                "Addons",
                "Production",
                "Ship method",
                "Ship group",
                "Status",
                "Country",
                "State",
                "Zip",
                "Buyer paid",
                "Refund",
                "Order date",
                "Tracking",
                "Base (tính)",
                "Phí in (tính)",
                "Tổng base tính",
                "Base (report)",
                "Lệch base",
                "Ship (tính)",
                "Ship (report)",
                "Lệch ship",
                "Tax VAT/IOSS (tính)",
                "Tax nhập khẩu (tính)",
                "Tổng tax (tính)",
                "Tax (report)",
                "Lệch tax",
                "Tổng (tính)",
                "Discount",
                "Buyer paid (tính)",
                "Tổng (report)",
                "Lệch T6 - T0",
                "Phiên bản giá",
                "ProActive (tính)",
                "Tổng Buyer Paid (tính)",
                "Tổng Buyer Paid (report)",
                "Buyer Paid thực tế",
                "Chênh lệch tự tính - thực tế",
                "Đối soát",
                "Ghi chú")
            .build();
    // Hàng TỔNG CỘNG ngay dưới header (giống bảng FE): tổng cấp order của TẬP đang xuất. buyer paid
    // tự tính chỉ cộng đơn ĐÃ có payment (khớp storedResults); diff = tổng tính − tổng thực tế.
    BigDecimal buyerPaidSelfTotal =
        orders.stream()
            .filter(o -> o.getBuyerPaidActual() != null)
            .map(o -> nz(o.getBuyerPaidSelf()))
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    BigDecimal buyerPaidActualTotal =
        orders.stream()
            .map(o -> nz(o.getBuyerPaidActual()))
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    BigDecimal sellerPaidSystemTotal =
        orders.stream()
            .map(o -> nz(o.getSellerPaidSystem()))
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    BigDecimal diffTotal = buyerPaidSelfTotal.subtract(buyerPaidActualTotal);
    BigDecimal t6t0DiffTotal =
        lineList.stream()
            .map(l -> nz(l.getTierDiffT6T0()))
            .reduce(BigDecimal.ZERO, BigDecimal::add);

    try (CSVPrinter csv = new CSVPrinter(sw, fmt)) {
      // Thứ tự PHẢI khớp header (48 cột): chỉ điền ô có tổng, còn lại null (in ra rỗng).
      csv.printRecord(
          "TỔNG CỘNG",
          null,
          null,
          null,
          null,
          null,
          null,
          null, // Payment date..Partner
          null,
          null,
          null,
          null,
          null,
          null,
          null,
          null, // Ship seq..Ship group
          null,
          null,
          null,
          null, // Status, Country, State, Zip
          scale2(sellerPaidSystemTotal), // Buyer paid (maps to sellerPaid report total)
          null,
          null,
          null, // Refund, Order date, Tracking
          null,
          null,
          null,
          null,
          null, // Base(tính)..Lệch base
          null,
          null,
          null, // Ship (tính/report/lệch)
          null,
          null,
          null,
          null,
          null, // Tax VAT/Tax nhập khẩu/Tổng tax + Tax report + Lệch tax
          null,
          null, // Tổng (tính), Discount
          scale2(buyerPaidSelfTotal), // Buyer paid (tính)
          scale2(sellerPaidSystemTotal), // Tổng (report)
          scale2(t6t0DiffTotal), // Lệch T6 - T0
          null, // Phiên bản giá
          null, // ProActive (tính)
          scale2(buyerPaidSelfTotal), // Tổng Buyer Paid (tính)
          scale2(sellerPaidSystemTotal), // Tổng Buyer Paid (report)
          scale2(buyerPaidActualTotal), // Buyer Paid thực tế
          scale2(diffTotal), // Chênh lệch tự tính - thực tế
          null, // Đối soát
          null); // Ghi chú
      for (SaleReportRecord r : records) {
        OrderReconciliationResult o = orderById.get(r.getOrderId());
        OrderReconciliationLineResult lr =
            lineByKey.get(
                lineKey(r.getOrderId(), r.getPackageId(), r.getShippingSeq(), r.getSku()));
        // Giá trị PHẢI cùng thứ tự với setHeader ở trên (khớp bảng FE). base/ship/tax: cột "tính"
        // đứng trước cột "report" (giống FE); Tổng (tính) → Discount → Buyer paid (tính) → Tổng
        // (report); ProActive (tính) đặt sau "Phiên bản giá".
        csv.printRecord(
            r.getPaymentDate(),
            r.getOrderId(),
            r.getPackageId(),
            r.getSellerId(),
            o == null ? null : o.getSellerTier(),
            r.getProductName(),
            r.getSku(),
            r.getPartnerName(),
            r.getShippingSeq(),
            r.getFfSku(),
            r.getQty(),
            r.getSide(),
            r.getAddons(),
            r.getProductionMethod(),
            r.getShippingMethod(),
            r.getShippingGroup(),
            r.getStatus(),
            r.getCountry(),
            r.getAddState(),
            r.getZipCode(),
            r.getSellerPaid(),
            r.getRefundAmount(),
            r.getOrderDate(),
            r.getTrackingCode(),
            // Base (tính) THUẦN = tổng base − phí in; Phí in tách riêng; Tổng base tính =
            // base_self.
            basePure(lr),
            lr == null ? null : lr.getPrintSelf(),
            lr == null ? null : lr.getBaseSelf(),
            // Base report (BUYER_COST) là giá PER-UNIT → ×qty để cùng cơ sở với base(tính) đã ×qty.
            baseReport(r),
            compDiff(lr == null ? null : lr.getBaseSelf(), baseReport(r)),
            lr == null ? null : lr.getShipSelf(),
            r.getSystemShippingFee(),
            compDiff(lr == null ? null : lr.getShipSelf(), r.getSystemShippingFee()),
            // Tax (tính) tách 3: VAT tính (= taxSelf − phụ phí) · Tax nhập khẩu (Spire/Helia) ·
            // Tổng tax.
            lr == null || lr.getTaxSelf() == null
                ? null
                : nz(lr.getTaxSelf()).subtract(nz(lr.getTaxSurchargeSelf())),
            lr == null ? null : lr.getTaxSurchargeSelf(),
            lr == null ? null : lr.getTaxSelf(),
            r.getSystemTax(),
            compDiff(lr == null ? null : lr.getTaxSelf(), r.getSystemTax()),
            lr == null ? null : lr.getLineTotal(),
            // Discount ĐANG ÁP: số kế toán đã sửa nếu có, chưa sửa thì số gốc của report. Phải xuất
            // số đã sửa, nếu không thì mở file ra không thấy thay đổi mình vừa nhập, và import lại
            // chính file đó sẽ bị hiểu là quay discount về giá trị gốc.
            lr != null && lr.getDiscountSelf() != null ? lr.getDiscountSelf() : r.getDiscount(),
            // Buyer paid (tính) PER-LINE = tổng dòng + ProActive (giống cột buyer_sf trên FE).
            lr == null ? null : nz(lr.getLineTotal()).add(nz(lr.getScanSelf())),
            r.getSellerPaid(),
            lr == null ? null : lr.getTierDiffT6T0(),
            priceVersionText(lr, batchJobs),
            lr == null ? null : lr.getScanSelf(),
            o == null ? null : o.getBuyerPaidSelf(),
            o == null ? null : o.getSellerPaidSystem(),
            o == null ? null : o.getBuyerPaidActual(),
            o == null ? null : o.getDiff(),
            displayStatusText(o),
            lr != null && lr.getNote() != null ? lr.getNote() : (o != null ? o.getNote() : null));
      }
    } catch (IOException e) {
      // StringWriter không ném IOException — wrap fail-fast (không nuốt lỗi) nếu bất ngờ xảy ra.
      throw new IllegalStateException("Không tạo được CSV đối soát cho job " + jobId, e);
    }
    return sw.toString().getBytes(StandardCharsets.UTF_8);
  }

  /** Base THUẦN (không gồm phí in) = tổng base (base_self) − phí in (print_self). */
  private static BigDecimal basePure(OrderReconciliationLineResult lr) {
    return (lr == null || lr.getBaseSelf() == null)
        ? null
        : lr.getBaseSelf().subtract(nz(lr.getPrintSelf()));
  }

  /** Trạng thái đối soát hiển thị (khớp displayStatus của FE): NO_PAYMENT khi chưa có payment. */
  private static String displayStatusText(OrderReconciliationResult o) {
    if (o == null) {
      return null;
    }
    String status = o.getStatus();
    if ("MISSING_PRICE".equals(status) || o.isSellerPaidOnly()) {
      return status;
    }
    return o.getBuyerPaidActual() == null ? "NO_PAYMENT" : status;
  }

  /**
   * "Phiên bản giá" = file/ngày import batch xưởng (GX) + KM (giống cột trên FE); null nếu không
   * có.
   */
  private static String priceVersionText(
      OrderReconciliationLineResult lr, Map<UUID, PriceImportJob> jobs) {
    if (lr == null) {
      return null;
    }
    PriceImportJob fx = lr.getFactoryBatchId() == null ? null : jobs.get(lr.getFactoryBatchId());
    PriceImportJob km =
        lr.getPromotionBatchId() == null ? null : jobs.get(lr.getPromotionBatchId());
    StringBuilder sb = new StringBuilder();
    if (fx != null) {
      sb.append("GX: ").append(batchLabel(fx));
    }
    if (km != null) {
      if (sb.length() > 0) {
        sb.append(" | ");
      }
      sb.append("KM: ").append(batchLabel(km));
    }
    return sb.length() == 0 ? null : sb.toString();
  }

  private static String batchLabel(PriceImportJob j) {
    return j.getCreatedAt() == null
        ? nzs(j.getSourceFile())
        : nzs(j.getSourceFile()) + " (" + j.getCreatedAt() + ")";
  }

  /** Khóa ghép dòng report ⟷ line snapshot: order|package|seq|sku (khớp cách FE ghép). */
  private static String lineKey(String orderId, String packageId, String shippingSeq, String sku) {
    return nzs(orderId) + "|" + nzs(packageId) + "|" + nzs(shippingSeq) + "|" + nzs(sku);
  }

  // Nhóm "BGP-SG-<số>-<xưởng>": phần "-<xưởng>" ở cuối CHỈ là xưởng giao, KHÔNG tạo shipping group
  // mới. Bỏ đuôi này để các dòng cùng số gom chung 1 shipment khi đối soát ship/label.
  private static final Pattern SHIPPING_GROUP_WORKSHOP =
      Pattern.compile("^(BGP-SG-[A-Za-z0-9]+)-.+$", Pattern.CASE_INSENSITIVE);

  /**
   * Chuẩn hoá shipping_group: bỏ phần "-&lt;xưởng&gt;" ở cuối để gom chung 1 shipping group. VD
   * "BGP-SG-201-240Express" và "BGP-SG-201-Snapfox" → đều thành "BGP-SG-201". Giá trị không khớp
   * mẫu BGP-SG-&lt;số&gt;-&lt;xưởng&gt; giữ nguyên (vd "BGP-SG-201" hay nhóm khác hệ).
   */
  static String normalizeShippingGroup(String raw) {
    String s = nzs(raw).trim();
    Matcher m = SHIPPING_GROUP_WORKSHOP.matcher(s);
    return m.matches() ? m.group(1) : s;
  }

  /**
   * Khóa 1 shipment (dùng chung cho ship/label/scan). Report tính phí "first" MỘT LẦN cho mỗi
   * shipping_group, KỂ CẢ khi các dòng của group nằm ở package khác nhau — nên khi CÓ
   * shipping_group thì gom theo group (đã chuẩn hoá bỏ đuôi xưởng), KHÔNG gộp package. Chỉ khi
   * thiếu shipping_group mới fallback gom theo package (order) để các dòng không có group không dồn
   * nhầm vào 1 shipment.
   */
  private static String shipmentKey(SaleReportRecord r) {
    String group = normalizeShippingGroup(r.getShippingGroup());
    if (!group.isBlank()) {
      return "G|" + group;
    }
    String delivery = nzs(r.getPackageId()).isBlank() ? nzs(r.getOrderId()) : nzs(r.getPackageId());
    return "P|" + delivery;
  }

  private static OrderReconciliationResult toEntity(UUID jobId, OrderReconResponse o) {
    return OrderReconciliationResult.builder()
        .jobId(jobId)
        .orderId(o.orderId())
        .sellerId(o.sellerId())
        .sellerTier(o.sellerTier())
        .partnerName(o.partnerName())
        .paymentDate(o.paymentDate())
        .sellerPaidSystem(o.sellerPaidSystem())
        .selfTotal(o.selfTotal())
        .baseSelf(o.baseSelf())
        .shipSelf(o.shipSelf())
        .scanSelf(o.scanSelf())
        .taxSelf(o.taxSelf())
        .baseSystem(o.baseSystem())
        .shipSystem(o.shipSystem())
        .taxSystem(o.taxSystem())
        .discount(o.discount())
        .buyerPaidSelf(o.buyerPaidSelf())
        .buyerPaidActual(o.buyerPaidActual())
        .diff(o.diff())
        .status(o.status())
        .note(o.note())
        .sellerPaidOnly(o.sellerPaidOnly())
        .tierDiffT6T0(o.tierDiffT6T0())
        .tierEdited(o.tierEdited())
        .build();
  }

  /** Snapshot → DTO (KHÔNG kèm line: trang chi tiết chỉ hiện tổng order-level). */
  private static OrderReconResponse toResponse(OrderReconciliationResult e) {
    return new OrderReconResponse(
        e.getOrderId(),
        e.getSellerId(),
        e.getSellerTier(),
        e.getPartnerName(),
        e.getPaymentDate(),
        e.getSellerPaidSystem(),
        e.getSelfTotal(),
        e.getBaseSelf(),
        e.getShipSelf(),
        e.getScanSelf(),
        e.getTaxSelf(),
        e.getBaseSystem(),
        e.getShipSystem(),
        e.getTaxSystem(),
        e.getDiscount(),
        e.getBuyerPaidSelf(),
        e.getBuyerPaidActual(),
        e.getDiff(),
        e.getStatus(),
        e.getNote(),
        e.isSellerPaidOnly(),
        // Snapshot không lưu cờ refunded (không cần cho hiển thị) — luồng tính lại tự suy từ
        // report.
        false,
        e.getTierDiffT6T0(),
        e.isTierEdited(),
        List.of());
  }

  // ----- Doanh thu (toàn import) -----

  private RevenueSummaryResponse buildRevenue(UUID jobId) {
    List<RevenueSummaryResponse.ByDay> byDay =
        recordRepository.revenueByDay(jobId).stream()
            .map(
                v ->
                    new RevenueSummaryResponse.ByDay(
                        v.getDay(), v.getOrderCount(), scale2(v.getSellerPaidTotal())))
            .toList();
    BigDecimal grand =
        byDay.stream()
            .map(RevenueSummaryResponse.ByDay::sellerPaidTotal)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    return new RevenueSummaryResponse(byDay, scale2(grand));
  }

  // ----- Đối soát order (phân trang) -----

  private OrderReconPageResponse buildOrders(UUID jobId, int page, int size) {
    Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "orderId"));
    Page<String> orderIdsPage =
        recordRepository.findDistinctOrderIdsByImportJobId(
            jobId, null, null, null, null, null, null, pageable);
    List<String> orderIds = orderIdsPage.getContent();
    List<OrderReconResponse> items =
        orderIds.isEmpty() ? List.of() : computeOrders(jobId, orderIds);
    return new OrderReconPageResponse(
        items,
        orderIdsPage.getNumber(),
        orderIdsPage.getSize(),
        orderIdsPage.getTotalElements(),
        orderIdsPage.getTotalPages(),
        BigDecimal.ZERO,
        BigDecimal.ZERO,
        BigDecimal.ZERO,
        BigDecimal.ZERO,
        BigDecimal.ZERO);
  }

  private List<OrderReconResponse> computeOrders(UUID jobId, List<String> orderIds) {
    List<SaleReportRecord> records =
        excludeRemade(
            jobId,
            recordRepository
                .findByImportJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
                    jobId, orderIds));
    PriceCtx ctx = loadPrices(records);
    Map<String, BigDecimal> euTaxRates = loadEuTaxRates();
    ImportTaxCtx importTaxCtx = loadImportTaxCtx();
    Set<String> exemptSellerIds = loadExemptSellerIds();
    Map<String, Location> locationsMap =
        locationRepository.findAll().stream()
            .collect(Collectors.toMap(Location::getId, Function.identity()));
    Map<String, List<SaleReportRecord>> byOrder = new LinkedHashMap<>();
    orderIds.forEach(id -> byOrder.put(id, new ArrayList<>()));
    records.forEach(r -> byOrder.get(r.getOrderId()).add(r));
    List<OrderReconResponse> out = new ArrayList<>(byOrder.size());
    byOrder.forEach(
        (orderId, lines) ->
            out.add(
                reconcileOrder(
                    orderId, lines, ctx, euTaxRates, importTaxCtx, exemptSellerIds, locationsMap)));
    return out;
  }

  /**
   * Như {@link #computeOrders} nhưng ÉP {@code sellerId} về {@code targetTier} khi tính (what-if
   * xem chênh lệch giá theo tier) — dùng lại nguyên công thức {@code reconcileOrder}/{@code
   * computeLine}, chỉ khác nguồn tier. KHÔNG ghi DB.
   */
  private List<OrderReconResponse> computeOrdersWithTierOverride(
      UUID jobId, List<String> orderIds, String sellerId, int targetTier) {
    // Giữ discount kế toán đã sửa: đổi tier KHÔNG được làm thuế quay về discount gốc của report.
    return computeOrdersOverriding(
        jobId,
        orderIds,
        sellerId,
        targetTier,
        editedDiscountByLine(jobId, new LinkedHashSet<>(orderIds)));
  }

  /**
   * Lõi tính lại đơn theo bảng giá HIỆN TẠI, có thể ép tier và/hoặc ép discount theo dòng.
   *
   * @param sellerId ép tier cho seller này; null = không ép, tier suy theo lịch sử như thường.
   * @param targetTier tier bị ép; null = không ép.
   * @param discountByLineKey discount ép theo dòng; rỗng = dùng discount gốc của report.
   */
  private List<OrderReconResponse> computeOrdersOverriding(
      UUID jobId,
      List<String> orderIds,
      String sellerId,
      Integer targetTier,
      Map<String, BigDecimal> discountByLineKey) {
    List<SaleReportRecord> records =
        excludeRemade(
            jobId,
            recordRepository
                .findByImportJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
                    jobId, orderIds));
    PriceCtx ctx = loadPrices(records);
    if (sellerId != null && targetTier != null) {
      ctx.forceTier(sellerId, targetTier);
    }
    ctx.forceDiscount(discountByLineKey);
    Map<String, BigDecimal> euTaxRates = loadEuTaxRates();
    ImportTaxCtx importTaxCtx = loadImportTaxCtx();
    Set<String> exemptSellerIds = loadExemptSellerIds();
    Map<String, Location> locationsMap =
        locationRepository.findAll().stream()
            .collect(Collectors.toMap(Location::getId, Function.identity()));
    Map<String, List<SaleReportRecord>> byOrder = new LinkedHashMap<>();
    orderIds.forEach(id -> byOrder.put(id, new ArrayList<>()));
    records.forEach(r -> byOrder.get(r.getOrderId()).add(r));
    List<OrderReconResponse> out = new ArrayList<>(byOrder.size());
    byOrder.forEach(
        (orderId, lines) ->
            out.add(
                reconcileOrder(
                    orderId, lines, ctx, euTaxRates, importTaxCtx, exemptSellerIds, locationsMap)));
    return out;
  }

  /**
   * Mã seller được duyệt MIỄN VAT. Lấy {@code user_id} (mã seller, vd "A26261") vì tập này đem so
   * với {@code sale_report_records.seller_id}.
   *
   * <p>Trước đây lấy {@code getId()} — tức {@code s_id}, id nội bộ của hệ thống nguồn (vd
   * "Ue8tuBK2f2ls7Wb4") — nên không bao giờ khớp mã seller và việc miễn VAT không có tác dụng. Dùng
   * chung định nghĩa với giá vốn tự tính ({@code SupplierCostContextLoader}) để 2 báo cáo miễn VAT
   * cho cùng một tập seller.
   */
  private Set<String> loadExemptSellerIds() {
    return vatExemptSellerRepository.findByState("approved").stream()
        .map(VatExemptSeller::getUserId)
        .filter(id -> id != null && !id.isBlank())
        .collect(Collectors.toSet());
  }

  /**
   * Bảng thuế suất EU (ISO-2 → rate phân số). Bảng tham chiếu nhỏ (~28 dòng) → nạp toàn bộ 1 lần.
   */
  private Map<String, BigDecimal> loadEuTaxRates() {
    return euTaxRateRepository.findAll().stream()
        .collect(Collectors.toMap(EuTaxRate::getCode, EuTaxRate::getRate));
  }

  // Thuế nhập khẩu vào EU (cột tax_eu, calc_type=package của bảng Import Tax): áp cho đơn có
  // payment_date trong [IMPORT_TAX_FROM, IMPORT_TAX_TO] (hết 24h ngày 10/7). Sau 10/7 sẽ có công
  // thức
  // thuế mới (làm sau). Report gộp khoản này vào cột TAX nên phải cộng vào tax tính để KHỚP.
  private static final LocalDate IMPORT_TAX_FROM = LocalDate.of(2026, 7, 1);
  private static final LocalDate IMPORT_TAX_TO = LocalDate.of(2026, 7, 10);
  // calc_type = "quantity" → tính rate × qty mỗi dòng; khác (mặc định "package") → 1 lần/package.
  private static final String IMPORT_TAX_US_CALC_TYPE = "quantity";
  // Mốc bắt đầu công thức thuế VAT/IOSS MỚI (cộng thuế nhập khẩu vào base rồi mới ×rate): đơn có
  // payment_date >= 00:00 ngày 10/7 dùng công thức mới; trước đó dùng công thức cũ (cửa sổ 1/7).
  private static final LocalDateTime NEW_TAX_FROM = LocalDateTime.of(2026, 7, 10, 0, 0, 0);
  // Mốc bắt đầu cửa sổ tính thuế theo công thức 2026 (1/7).
  private static final LocalDateTime TAX_WINDOW_START = LocalDateTime.of(2026, 7, 1, 0, 0, 0);

  /** Rate + cách tính (calc_type) thuế nhập khẩu của 1 variant cho 1 vùng. */
  private record RegionRate(BigDecimal rate, String calcType) {}

  /**
   * Thuế nhập khẩu nạp 1 lần/đối soát: TẤT CẢ cửa sổ đang hoạt động, gom theo variant. Rate dùng
   * cho 1 dòng chỉ chốt được khi biết payment_date của dòng đó → xem {@link #importRateAt}.
   */
  private record ImportTaxCtx(Map<String, List<VariantImportTax>> byVariant) {}

  /**
   * Nạp thuế nhập khẩu theo variant từ bảng Import Tax (mọi cửa sổ đang hoạt động). KHÔNG suy theo
   * xưởng: variant cố định 1 location nên bản thân variant đã "gói" xưởng — chỉ cần biết đơn ship
   * đến vùng nào để lấy đúng rate, và ngày thanh toán để lấy đúng CỬA SỔ hiệu lực.
   */
  private ImportTaxCtx loadImportTaxCtx() {
    Map<String, List<VariantImportTax>> byVariant = new HashMap<>();
    for (VariantImportTax t : variantImportTaxRepository.findByDeletedFalse()) {
      byVariant.computeIfAbsent(t.getVariantId(), k -> new ArrayList<>()).add(t);
    }
    return new ImportTaxCtx(byVariant);
  }

  /**
   * Rate + calc_type của variant tại mốc {@code at} cho vùng đích: cửa sổ thắng theo ngày (giống
   * bảng giá xưởng), rồi lấy tax_eu hay tax_us tuỳ vùng. Variant chưa cấu hình / cửa sổ không có
   * rate cho vùng đó → null (không cộng thuế).
   */
  private static RegionRate importRateAt(
      ImportTaxCtx ctx, String variantId, boolean shipToEu, LocalDateTime at) {
    VariantImportTax win = ImportTaxWindowPicker.pick(ctx.byVariant().get(variantId), at);
    if (win == null) {
      return null;
    }
    BigDecimal rate = shipToEu ? win.getTaxEu() : win.getTaxUs();
    return rate == null ? null : new RegionRate(rate, win.getCalcType());
  }

  /** Xưởng của dòng có ở EU không (theo location_id dòng, fallback location của variant). */
  private static boolean workshopInEu(
      SaleReportRecord r, ProductVariant variant, Map<String, Location> locationsMap) {
    Location location = workshopLocation(r, variant, locationsMap);
    return location != null && location.isEu();
  }

  /** TAG xưởng của dòng — dùng để tra bảng sale tax Mỹ theo xưởng ({@link UsStateSaleTax}). */
  private static String workshopTag(
      SaleReportRecord r, ProductVariant variant, Map<String, Location> locationsMap) {
    Location location = workshopLocation(r, variant, locationsMap);
    return location == null ? null : location.getTag();
  }

  /** Xưởng của dòng có ở UK không (theo location_id dòng, fallback location của variant). */
  private static boolean workshopInUk(
      SaleReportRecord r, ProductVariant variant, Map<String, Location> locationsMap) {
    Location location = workshopLocation(r, variant, locationsMap);
    return location != null && location.isUk();
  }

  private static Location workshopLocation(
      SaleReportRecord r, ProductVariant variant, Map<String, Location> locationsMap) {
    String locationId =
        r.getLocationId() != null && !r.getLocationId().isBlank()
            ? r.getLocationId()
            : (variant != null ? variant.getLocationId() : null);
    return locationId != null ? locationsMap.get(locationId) : null;
  }

  /** Đơn ship đến US (report ghi "United States"; hoặc mã ISO-2 "US"). */
  private static boolean isShipToUs(String country, String iso2) {
    if ("US".equals(iso2)) {
      return true;
    }
    if (country == null) {
      return false;
    }
    String c = country.trim();
    return c.equalsIgnoreCase("United States") || c.equalsIgnoreCase("USA");
  }

  /**
   * Thuế nhập khẩu theo VÙNG ĐÍCH (EU/US) cho đơn — KHÔNG suy theo xưởng nữa: chỉ cần variant CÓ
   * cấu hình thuế cho vùng đơn ship đến ({@code ratesByVariant} = map của vùng đó) VÀ dòng CÓ thuế
   * theo report ({@link #hasReportTax} — gồm cả dòng refund/not-processed bị report xoá trắng số)
   * VÀ payment_date từ {@link #IMPORT_TAX_FROM} (1/7) trở đi. {@code applies} = đơn có ship đến
   * vùng tương ứng.
   *
   * <p>Cách tính lấy theo {@code calc_type} của chính bản ghi variant:
   *
   * <ul>
   *   <li><b>quantity</b>: mỗi dòng = rate × qty.
   *   <li><b>package</b> (mặc định): thu 1 LẦN mỗi package — gắn dòng thoả điều kiện ĐẦU TIÊN (các
   *       dòng còn lại 0) để tax per-line vẫn cộng đúng tổng order.
   * </ul>
   *
   * <p>Cách CỘNG vào tax đổi theo ngày ở {@code reconcileOrder}: 1–10/7 cộng RIÊNG sau VAT; từ 10/7
   * cộng vào BASE rồi mới nhân tax rate (chỉ ảnh hưởng vùng EU có VAT; US không có VAT).
   */
  private static Map<SaleReportRecord, BigDecimal> perLineImportTax(
      List<SaleReportRecord> lines,
      ImportTaxCtx taxCtx,
      boolean shipToEu,
      boolean applies,
      PriceCtx ctx) {
    if (taxCtx.byVariant().isEmpty() || !applies) {
      return Map.of();
    }
    Map<SaleReportRecord, BigDecimal> out = new HashMap<>();
    Set<String> chargedPackages = new HashSet<>();
    for (SaleReportRecord r : lines) {
      LocalDateTime pd = r.getPaymentDate();
      if (pd == null || pd.toLocalDate().isBefore(IMPORT_TAX_FROM)) {
        continue;
      }
      // Chỉ dòng/package report CÓ thuế mới bị tính — dùng CHUNG cờ với VAT/IOSS (xem
      // hasReportTax), nên dòng refund/not-processed bị report xoá trắng số vẫn được cộng thuế
      // nhập khẩu thay vì chỉ có mỗi VAT.
      if (!hasReportTax(r)) {
        continue;
      }
      ProductVariant variant = ctx.variantOf(r.getSku(), r.getFfSku(), r.getLocationId());
      if (variant == null) {
        continue;
      }
      // Cửa sổ thuế theo NGÀY THANH TOÁN của chính dòng đó (giống cách chọn bảng giá xưởng).
      RegionRate rr = importRateAt(taxCtx, variant.getId(), shipToEu, pd);
      if (rr == null || rr.rate() == null) {
        continue; // variant chưa cấu hình thuế nhập khẩu cho vùng/kỳ này → không cộng
      }
      if (IMPORT_TAX_US_CALC_TYPE.equalsIgnoreCase(rr.calcType())) {
        int qty = r.getQty() == null ? 1 : r.getQty();
        out.put(r, scale2(rr.rate().multiply(BigDecimal.valueOf(qty))));
      } else {
        String pkg = r.getPackageId() == null ? "" : r.getPackageId();
        if (chargedPackages.add(pkg)) {
          out.put(r, rr.rate());
        }
      }
    }
    return out;
  }

  /**
   * Đối soát 1 order. Mặc định định giá theo {@code payment_date}, mỗi dòng tự thử {@code D_ORDER}
   * khi lệch so report (xem vòng chọn ngày giá bên trong).
   *
   * <p>NGOẠI LỆ — đơn seller-paid-only mà report XOÁ TRẮNG base/ship/tax (not processed / refund):
   * phép thử theo dòng ở trên vô dụng vì tiêu chí nghiệm thu của nó là "khớp base/ship report", mà
   * report không còn số nào để khớp (base report = 0 thì giá tính ra 7.00 hay 7.50 đều trượt). Đơn
   * loại này vốn chỉ so TỔNG (xem {@code applyPaymentHistory}) nên ở đây cũng chọn ngày giá bằng
   * TỔNG: tính lại CẢ ĐƠN theo {@code D_ORDER} và chỉ nhận khi tổng tự tính khớp tổng report. Đơn
   * not-processed/refund mà report VẪN còn base/ship thì giữ nguyên đường cũ (so theo dòng).
   */
  private OrderReconResponse reconcileOrder(
      String orderId,
      List<SaleReportRecord> lines,
      PriceCtx ctx,
      Map<String, BigDecimal> euTaxRates,
      ImportTaxCtx importTaxCtx,
      Set<String> exemptSellerIds,
      Map<String, Location> locationsMap) {
    OrderReconResponse byPaymentDate =
        reconcileOrderPriced(
            orderId, lines, ctx, euTaxRates, importTaxCtx, exemptSellerIds, locationsMap, false);
    if (!needsOrderDatePriceRetry(byPaymentDate, lines)) {
      return byPaymentDate;
    }
    OrderReconResponse byOrderDate =
        reconcileOrderPriced(
            orderId, lines, ctx, euTaxRates, importTaxCtx, exemptSellerIds, locationsMap, true);
    BigDecimal gap = sellerPaidOnlyGap(byOrderDate);
    return gap != null && gap.compareTo(TOLERANCE) <= 0 ? byOrderDate : byPaymentDate;
  }

  /**
   * Chênh giữa TỔNG tự tính và TỔNG report của đơn seller-paid-only — đúng phép so {@code
   * diffSelfReport} ở {@code applyPaymentHistory} (report = seller_paid + scan; seller_paid đã net
   * discount nên KHÔNG trừ discount lần nữa). null = chưa định giá được (MISSING_PRICE).
   */
  private static BigDecimal sellerPaidOnlyGap(OrderReconResponse o) {
    if (o.buyerPaidSelf() == null) {
      return null;
    }
    return o.buyerPaidSelf().subtract(nz(o.sellerPaidSystem()).add(nz(o.scanSelf()))).abs();
  }

  /**
   * Có đáng tính lại cả đơn theo {@code D_ORDER} không: đơn seller-paid-only, report xoá trắng
   * base/ship/tax ở MỌI dòng, có dòng D_ORDER khác payment_date, và tổng tự tính đang LỆCH tổng
   * report. Đơn tier6 (đã có chênh T6→T0) đứng ngoài — điểm khớp của nó là "lệch đúng bằng
   * cashback", không phải lệch 0, nên phép so tổng ở đây không kết luận được.
   */
  private static boolean needsOrderDatePriceRetry(
      OrderReconResponse o, List<SaleReportRecord> lines) {
    if (!o.sellerPaidOnly() || o.tierDiffT6T0() != null) {
      return false;
    }
    if (!lines.stream().allMatch(RevenueReconciliationServiceImpl::reportZeroed)) {
      return false;
    }
    boolean anyOrderDate =
        lines.stream()
            .anyMatch(
                r ->
                    r.getOrderDate() != null
                        && r.getPaymentDate() != null
                        && !r.getOrderDate().equals(r.getPaymentDate()));
    if (!anyOrderDate) {
      return false;
    }
    BigDecimal gap = sellerPaidOnlyGap(o);
    return gap != null && gap.compareTo(TOLERANCE) > 0;
  }

  /**
   * Bậc giá dùng khi định giá dòng theo {@code D_ORDER}: tier lấy theo lịch sử tại NGÀY ĐẶT, nhưng
   * {@code priceTierOf} vẫn gate theo {@code payment_date} của đơn (luật riêng theo ngày thanh
   * toán). Tier what-if đang bật ({@code forced}) thì giữ nguyên bậc đang xem.
   */
  private TierCode orderDateTier(
      SaleReportRecord head, PriceCtx ctx, Integer forced, TierCode tierCode, LocalDateTime ordAt) {
    return forced != null
        ? tierCode
        : priceTierOf(
            head.getSellerId(), resolveTier(head.getSellerId(), ordAt, ctx), head.getPaymentDate());
  }

  /**
   * @param useOrderDatePrice ép MỌI dòng định giá theo {@code D_ORDER} (lượt 2 của {@link
   *     #reconcileOrder}); false = luồng thường theo {@code payment_date}.
   */
  private OrderReconResponse reconcileOrderPriced(
      String orderId,
      List<SaleReportRecord> lines,
      PriceCtx ctx,
      Map<String, BigDecimal> euTaxRates,
      ImportTaxCtx importTaxCtx,
      Set<String> exemptSellerIds,
      Map<String, Location> locationsMap,
      boolean useOrderDatePrice) {
    SaleReportRecord head = lines.get(0);
    // Tier what-if (nếu đang xem chênh lệch giá theo tier cho seller này) đè tier theo lịch sử.
    Integer forced = ctx.forcedTierFor(head.getSellerId());
    int tier =
        forced != null ? forced : resolveTier(head.getSellerId(), head.getPaymentDate(), ctx);
    TierCode tierCode = priceTierOf(head.getSellerId(), tier, head.getPaymentDate());

    BigDecimal base = BigDecimal.ZERO;
    BigDecimal scan = BigDecimal.ZERO;
    BigDecimal tax = BigDecimal.ZERO;
    BigDecimal sellerPaid = BigDecimal.ZERO;
    // Tổng discount của order (Σ DISCOUNT các dòng) — trừ vào buyer paid tính để ra số cuối cùng.
    BigDecimal discount = BigDecimal.ZERO;
    // Rule tier6: tổng chênh T6→T0 toàn order (Σ line tierDiff). Chỉ != 0 với seller tier6 có giá
    // tier0.
    BigDecimal tierDiffTotal = BigDecimal.ZERO;
    // Cashback bậc 6 THỰC ÁP: chỉ tính các dòng CÓ bằng chứng gửi giá bậc 6 (xem tier6PriceSent).
    // Khác tierDiffTotal ở chỗ tierDiffTotal là tiềm năng (mọi item), còn đây là số thật để so.
    BigDecimal tierDiffApplied = BigDecimal.ZERO;
    boolean missing = false;
    List<LineReconResponse> lineResults = new ArrayList<>(lines.size());

    // Thuế suất EU theo nước của order (cùng nước cho mọi dòng). null = non-EU / không có thuế suất
    // (vd US — report hiện chưa phát sinh thuế) → tax 0.
    BigDecimal taxRate = euRate(head.getCountry(), euTaxRates);
    String iso2 = countryCodeResolver.toIso2(head.getCountry());
    boolean isShipToEu = iso2 != null && !iso2.equals("GB") && euTaxRates.containsKey(iso2);
    boolean isShipToUk = iso2 != null && iso2.equals("GB");
    boolean isShipToUs = isShipToUs(head.getCountry(), iso2);
    LocalDateTime paymentAt = head.getPaymentDate();
    // Công thức MỚI (VAT/IOSS cộng thuế nhập khẩu vào base) áp từ 10/7 10:00; trước đó (từ 1/7)
    // dùng
    // công thức cũ; trước 1/7 dùng công thức legacy (nhánh else).
    boolean fromNewTax = paymentAt != null && !paymentAt.isBefore(NEW_TAX_FROM);
    boolean inWindow =
        paymentAt != null
            && !paymentAt.isBefore(TAX_WINDOW_START)
            && paymentAt.isBefore(NEW_TAX_FROM);
    boolean isSellerVatExempt = exemptSellerIds.contains(head.getSellerId());

    // CHỌN NGÀY GIÁ theo TỪNG DÒNG: mặc định payment_date. Nếu base HOẶC ship tính (theo
    // payment_date)
    // LỆCH so report, thử tính lại theo D_ORDER (giá xưởng/KM đúng ngày ĐẶT đơn — vd đơn thanh toán
    // trễ đã quá hạn KM nhưng lúc ĐẶT vẫn còn KM).
    // NHẬN order_date CHỈ KHI base VÀ ship ĐỀU khớp report. Còn lệch 1 trong 2 → TRẢ VỀ HẾT theo
    // payment_date để dò nguyên nhân cho dễ: KHÔNG để dòng nửa nạc nửa mỡ (ship theo order_date mà
    // base theo payment_date hoặc ngược lại). Chỉ "chữa" đơn đang lệch, không đụng đơn đang khớp.
    // Xét CẢ ship (không chỉ base) vì bảng giá ship cũng đổi theo cửa sổ: có đợt chỉ sửa giá ship,
    // base giữ nguyên → chỉ check base thì thấy khớp và bỏ qua, đơn cứ lệch ở ship. Ship phụ thuộc
    // CẢ
    // SHIPMENT (dòng "first" + adding) nên phải dựng SẴN 2 kịch bản — mọi dòng theo payment_date và
    // mọi dòng theo order_date — rồi mới so từng dòng, không tính ship lẻ cho 1 dòng được.
    // Phí "Order with Label" = phụ phí SHIP theo report (cột shipping), KHÔNG vào base. Thu 1 LẦN
    // cho
    // mỗi PRODUCT (gom theo product_shortcode + location, bỏ qua size/color): cùng product → first
    // +
    // adding*(n-1); product KHÁC nhau (dù cùng đơn) → mỗi product 1 phí. Cộng vào ship per-line
    // (nên
    // phải cộng ở CẢ 2 kịch bản mới so được với cột ship của report).
    Map<SaleReportRecord, BigDecimal> labelFee = perLineLabel(lines, ctx);
    Map<SaleReportRecord, BigDecimal> shipByPaymentDate =
        shipWithLabel(lines, ctx, lineDates(lines, false), labelFee);
    boolean anyOrderDate =
        lines.stream()
            .anyMatch(
                r ->
                    r.getOrderDate() != null
                        && r.getPaymentDate() != null
                        && !r.getOrderDate().equals(r.getPaymentDate()));
    Map<SaleReportRecord, BigDecimal> shipByOrderDate =
        anyOrderDate ? shipWithLabel(lines, ctx, lineDates(lines, true), labelFee) : Map.of();

    Map<SaleReportRecord, LocalDateTime> priceDate = new HashMap<>();
    Map<SaleReportRecord, LineCalc> calcByLine = new HashMap<>();
    boolean anyFallback = false;
    for (SaleReportRecord r : lines) {
      ProductVariant v = ctx.variantOf(r.getSku(), r.getFfSku(), r.getLocationId());
      LocalDateTime payAt = r.getPaymentDate();
      // Phụ phí giá base theo luật riêng của seller (0 với mọi seller/short code khác). Gate theo
      // ngày thanh toán của ĐƠN, không theo ngày giá của dòng — xem priceTierOf.
      BigDecimal baseSurcharge =
          SellerA27123PriceRule.perItemSurcharge(
              head.getSellerId(),
              tier,
              v == null ? null : v.getProductShortcode(),
              head.getPaymentDate());
      LineCalc chosen = computeLine(r, v, tierCode, ctx, payAt, baseSurcharge);
      LocalDateTime chosenDate = payAt;
      BigDecimal reportBase = baseReport(r);
      BigDecimal reportShip = r.getSystemShippingFee();
      boolean payOk =
          baseMatches(chosen.baseLine(), reportBase)
              && componentMatched(shipByPaymentDate.get(r), reportShip);
      if (useOrderDatePrice) {
        // Lượt 2 (đơn seller-paid-only bị report xoá trắng số): ép theo D_ORDER, KHÔNG nghiệm thu
        // theo base/ship report — người gọi so TỔNG rồi mới quyết giữ lượt nào.
        LocalDateTime ordAt = r.getOrderDate();
        if (ordAt != null && payAt != null && !ordAt.equals(payAt)) {
          LineCalc cOrd =
              computeLine(
                  r,
                  v,
                  orderDateTier(head, ctx, forced, tierCode, ordAt),
                  ctx,
                  ordAt,
                  baseSurcharge);
          if (cOrd.priced()) {
            chosen = cOrd;
            chosenDate = ordAt;
            anyFallback = true;
          }
        }
      } else if (chosen.priced() && payAt != null && reportBase != null && !payOk) {
        LocalDateTime ordAt = r.getOrderDate();
        if (ordAt != null && !ordAt.equals(payAt)) {
          LineCalc cOrd =
              computeLine(
                  r,
                  v,
                  orderDateTier(head, ctx, forced, tierCode, ordAt),
                  ctx,
                  ordAt,
                  baseSurcharge);
          if (cOrd.priced()
              && baseMatches(cOrd.baseLine(), reportBase)
              && componentMatched(shipByOrderDate.get(r), reportShip)) {
            chosen = cOrd;
            chosenDate = ordAt;
            anyFallback = true;
          }
        }
      }
      calcByLine.put(r, chosen);
      priceDate.put(r, chosenDate);
    }

    // Ship tính theo TỪNG DÒNG (mỗi shipping group: 1 dòng "first" = first+adding*(qty-1), còn lại
    // adding*qty) → hiển thị per-line như bảng tính kế toán; tổng = order ship. Ship theo NGÀY GIÁ
    // đã
    // chọn ở trên (order_date cho dòng fallback). Không dòng nào fallback → dùng lại kịch bản đã
    // tính.
    Map<SaleReportRecord, BigDecimal> lineShip =
        anyFallback
            ? shipWithLabel(lines, ctx, priceDate, labelFee)
            : new HashMap<>(shipByPaymentDate);

    // Scan label (ProActive) thu 1 LẦN cho mỗi PRODUCT (gom product_shortcode + location, bỏ
    // size/color):
    // 2 item cùng product → 1 phí 0.5, không phải mỗi item 0.5; product khác nhau → mỗi product 1
    // phí.
    Map<SaleReportRecord, BigDecimal> lineScan = perLineScan(lines, ctx);
    // Dịch vụ cộng thêm khác đọc từ cột S_ADDITIONAL_SERVICE (Gift Message, Packing Slip,
    // Sticker…): cùng cách thu theo PACKAGE như ProActive → cộng thẳng vào cột scan.
    perLineAdditionalService(lines, ctx)
        .forEach((r, fee) -> lineScan.merge(r, fee, BigDecimal::add));

    // Thuế nhập khẩu theo VÙNG ĐÍCH: đơn ship EU → dùng rate EU; ship US → rate US (WW để sau). Lấy
    // theo variant + calc_type (package/quantity) từ bảng Import Tax; KHÔNG suy theo xưởng.
    Map<SaleReportRecord, BigDecimal> lineImportTax =
        perLineImportTax(lines, importTaxCtx, isShipToEu, isShipToEu || isShipToUs, ctx);

    // Bậc 6: có xét được "gửi giá theo từng item" hay không (cần report còn base ở MỌI dòng) — xem
    // tier6EvidenceUsable. false → giữ luật cũ ở cấp đơn.
    boolean tier6Evidence = tier6EvidenceUsable(lines, calcByLine);

    for (SaleReportRecord r : lines) {
      sellerPaid = sellerPaid.add(nz(r.getSellerPaid()));
      discount = discount.add(ctx.discountOf(r));
      ProductVariant variant = ctx.variantOf(r.getSku(), r.getFfSku(), r.getLocationId());
      // Đã tính sẵn ở pre-pass (theo ngày giá đã chọn: payment_date hoặc order_date khi fallback).
      LineCalc c = calcByLine.get(r);
      BigDecimal scanFee = lineScan.getOrDefault(r, BigDecimal.ZERO);
      BigDecimal shipLine = lineShip.getOrDefault(r, BigDecimal.ZERO);
      // Tax PER-LINE (EU/UK) = rate × (base dòng + ship dòng − discount dòng), làm tròn như report
      // (TAX report tính theo dòng; discount lưu theo dòng ở cột DISCOUNT).
      // Tax dòng = VAT (EU/UK, rate×(base+ship−discount)) + PHỤ PHÍ cố định (Spire/Helia). Tách 2
      // phần để FE hiện 3 cột: VAT tính · Phụ phí · Tổng tax tính.
      BigDecimal taxLine = BigDecimal.ZERO;
      BigDecimal taxSurcharge = BigDecimal.ZERO;
      if (!c.priced) {
        missing = true;
      } else {
        base = base.add(c.baseLine);
        scan = scan.add(scanFee);
        if (c.tierDiffT6T0() != null) {
          tierDiffTotal = tierDiffTotal.add(c.tierDiffT6T0());
          // Cashback THỰC = chỉ những dòng CÓ bằng chứng gửi giá bậc 6 (xem tier6PriceSent). Xưởng
          // gửi giá theo TỪNG ITEM, không phải cả đơn: đơn 3 item có thể 1 item ăn tier0 và 2 item
          // ăn tier6. Không có bằng chứng (report xoá base) → cộng hết như luật cũ.
          if (!tier6Evidence || tier6PriceSent(r, c)) {
            tierDiffApplied = tierDiffApplied.add(c.tierDiffT6T0());
          }
        }
        // Thuế nhập khẩu vào EU (hàng ngoài → EU, từ 1/7) — report GỘP khoản này vào cột TAX.
        taxSurcharge = lineImportTax.getOrDefault(r, BigDecimal.ZERO);
        // CHỈ tính VAT khi report dòng CÓ tax (systemTax != 0). NGOẠI LỆ: dòng REFUND mà report
        // ZERO
        // cả base/ship/tax — không thể dùng systemTax làm cờ vì report xoá hết số, trong khi mình
        // VẪN
        // tự tính base/ship cho dòng đó → thiếu mỗi VAT/IOSS làm đơn lệch đúng bằng tiền thuế. Dòng
        // refund mà report còn số thì giữ nguyên cờ cũ.
        boolean hasReportTax = hasReportTax(r);
        BigDecimal vatLine = BigDecimal.ZERO;
        if (hasReportTax && taxRate != null) {
          if (inWindow) {
            if (isShipToEu) {
              boolean isWorkshopInEu = workshopInEu(r, variant, locationsMap);

              if (isWorkshopInEu) {
                // VAT EU Case
                if (!isSellerVatExempt) {
                  BigDecimal taxBase = c.baseLine.add(shipLine).subtract(ctx.discountOf(r));
                  vatLine = scale2(taxRate.multiply(taxBase));
                }
              } else {
                // IOSS Case
                boolean isIossExempt = r.getIoss() != null && !r.getIoss().isBlank();
                if (!isIossExempt) {
                  BigDecimal taxBase = c.baseLine.add(shipLine).subtract(ctx.discountOf(r));
                  vatLine = scale2(taxRate.multiply(taxBase));
                }
              }
            } else if (isShipToUk) {
              // VAT UK Case
              if (!isSellerVatExempt) {
                BigDecimal taxBase = c.baseLine.add(shipLine).subtract(ctx.discountOf(r));
                vatLine = scale2(taxRate.multiply(taxBase));
              }
            }
          } else if (fromNewTax) {
            if (isShipToEu) {
              boolean isWorkshopInEu = workshopInEu(r, variant, locationsMap);

              if (isWorkshopInEu) {
                // VAT EU Case
                if (!isSellerVatExempt) {
                  BigDecimal taxBase =
                      c.baseLine.add(shipLine).subtract(ctx.discountOf(r)).add(taxSurcharge);
                  vatLine = scale2(taxRate.multiply(taxBase));
                }
              } else {
                // IOSS Case
                boolean isIossExempt = r.getIoss() != null && !r.getIoss().isBlank();
                if (!isIossExempt) {
                  BigDecimal taxBase =
                      c.baseLine.add(shipLine).subtract(ctx.discountOf(r)).add(taxSurcharge);
                  vatLine = scale2(taxRate.multiply(taxBase));
                }
              }
            } else if (isShipToUk) {
              // VAT UK Case: CHỈ tính khi xưởng thuộc UK VÀ đơn ship đến UK. Xưởng ngoài UK ship
              // vào
              // UK → KHÔNG có VAT UK và KHÔNG có nhánh IOSS (khác EU) → vatLine = 0, dòng chỉ còn
              // thuế nhập khẩu nếu có. Chỉ áp từ mốc công thức mới (10/7); nhánh 1/7→10/7 giữ
              // nguyên
              // hành vi cũ (chỉ xét ship đến UK).
              if (!isSellerVatExempt && workshopInUk(r, variant, locationsMap)) {
                BigDecimal taxBase =
                    c.baseLine.add(shipLine).subtract(ctx.discountOf(r)).add(taxSurcharge);
                vatLine = scale2(taxRate.multiply(taxBase));
              }
            }
          } else {
            // Legacy: đơn TRƯỚC 1/7/2026 (hoặc thiếu payment_date) — công thức cũ, không gate
            // EU/IOSS/UK, không cộng thuế nhập khẩu.
            BigDecimal taxBase = c.baseLine.add(shipLine).subtract(ctx.discountOf(r));
            vatLine = scale2(taxRate.multiply(taxBase));
          }
        }
        // SALE TAX MỸ theo BANG — chỉ những xưởng có khai trong UsStateSaleTax (RVPrint: HI/MD/NY,
        // CustomCat: HI) và chỉ khi đơn ship vào đúng bang đó. Nằm ở nhánh riêng vì nó KHÔNG phải
        // VAT: không gate EU/UK/IOSS, không trừ discount, và không phụ thuộc cờ thuế của report
        // (report để trống thuế thì đây chính là chênh lệch cần thấy). Dùng chung bảng suất với giá
        // vốn tự tính để hai luồng không lệch nhau.
        BigDecimal usSaleTax =
            UsStateSaleTax.taxOf(
                workshopTag(r, variant, locationsMap),
                r.getCountry(),
                r.getAddState(),
                c.baseLine,
                shipLine);
        if (usSaleTax != null) {
          vatLine = usSaleTax;
        }
        // Tổng tax dòng = thuế tính (VAT/IOSS/UK/sale tax US) + thuế nhập khẩu (đã tính theo vùng
        // đích + calc ở lineImportTax, gán vào taxSurcharge phía trên). Từ 10/7, import tax EU vừa
        // nằm trong base VAT (đã ×rate) VỪA cộng thêm ở đây (report yêu cầu tính 2 lần).
        taxLine = vatLine.add(taxSurcharge);
        tax = tax.add(taxLine);
      }
      String vid = variant == null ? null : variant.getId();
      LineReconResponse lineResult =
          c.toResponse(
                  r,
                  shipLine,
                  scanFee,
                  taxLine,
                  taxSurcharge,
                  ctx.factoryBatchOf(vid, priceDate.getOrDefault(r, r.getPaymentDate())),
                  ctx.promotionBatchOf(vid, priceDate.getOrDefault(r, r.getPaymentDate())))
              .withDiscount(ctx.discountOf(r));
      // Dòng KHÔNG gửi giá bậc 6 thì không mang chênh T6-T0 (nó ăn giá tier0, không có cashback) —
      // nếu giữ, cột/tổng "Lệch T6-T0" phồng lên theo số dòng chứ không theo số item thật.
      lineResults.add(
          !tier6Evidence || tier6PriceSent(r, c) ? lineResult : lineResult.withoutTierDiffT6T0());
    }

    BigDecimal ship =
        missing
            ? BigDecimal.ZERO
            : lineShip.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);

    // Tổng report cấp order theo từng phần (để đối soát RIÊNG base/ship/tax, không chỉ so tổng).
    // BASE report (BUYER_COST cột V) là giá PER-UNIT → phải ×qty mới so được với base_self (đã
    // ×qty).
    // SHIP/TAX report (cột X/Z) đã là tổng theo dòng → cộng thẳng.
    BigDecimal baseSystem = sumSystemBase(lines);
    BigDecimal shipSystem = sumSystem(lines, SaleReportRecord::getSystemShippingFee);
    BigDecimal taxSystem = sumSystem(lines, SaleReportRecord::getSystemTax);

    // Đơn có state(report)=not processed & buyer_paid toàn đơn = 0: KHÔNG đối soát base/ship — chỉ
    // so
    // seller_paid tổng đơn với amount payment_history (xác định từ REPORT lúc ghi snapshot). note
    // chỉ
    // là nhãn mặc định cho người xem (sửa tay được), KHÔNG dùng làm cờ logic.
    BigDecimal buyerPaidOrder =
        lines.stream().map(r -> nz(r.getBuyerPaid())).reduce(BigDecimal.ZERO, BigDecimal::add);
    boolean notProcessed = isNotProcessed(head.getStatus()) && buyerPaidOrder.signum() == 0;
    // Đơn refund: report có giá trị ở cột refund_amount (state vẫn "accept"). Đối soát GIỐNG đơn
    // not
    // processed — seller-paid-only: chỉ so seller_paid tổng đơn với payment, bỏ đối soát base/ship
    // —
    // chỉ khác nhãn ghi chú ("đơn refund").
    boolean refunded = lines.stream().anyMatch(RevenueReconciliationServiceImpl::hasRefund);
    boolean sellerPaidOnly = notProcessed || refunded;
    // Ưu tiên nhãn not processed (giữ hành vi cũ); đơn refund-only lấy nhãn "đơn refund".
    String note = notProcessed ? NOT_PROCESSED_NOTE : (refunded ? REFUND_NOTE : null);

    String status;
    BigDecimal selfTotal;
    BigDecimal diff;
    BigDecimal buyerPaidSelf;
    BigDecimal taxSelf;
    // Tổng chênh T6→T0 lưu cấp order (chỉ set cho đơn tier6 tính được giá tier0). null = không phải
    // tier6.
    BigDecimal orderTierDiff = null;
    // Đơn seller-paid-only của seller TIER 6 tính được giá: KHÔNG dùng lối tắt "self = seller_paid"
    // nữa mà tính tiền GIỐNG đơn tier 6 thường (self theo giá tier0) để buyer_paid tự tính nhất
    // quán
    // với mọi đơn tier 6 khác — nhiều báo cáo dựa vào cột này. Việc "vì là not processed nên bù
    // chênh
    // T6−T0 rồi mới so 2 tổng còn lại" do tier6Match lo (residual = diff − chênh T6−T0 ≈ 0 → khớp).
    // Cờ sellerPaidOnly + nhãn "state: not processed" vẫn giữ nguyên cho hiển thị/lọc.
    boolean tier6Priced = tier == 6 && tierDiffTotal.signum() != 0 && !missing;
    // CHỈ đơn not-processed mới ăn lối tắt "self = seller_paid". Đơn REFUND đi nhánh thường để HIỆN
    // CHÊNH LỆCH khi import — có lệch thì kế toán mới sửa được tier (import file sửa đối soát bỏ
    // qua
    // đơn đã MATCHED). Refund vẫn giữ cờ sellerPaidOnly (để so tổng, không so thành phần).
    if (missing) {
      // Thiếu giá thì KHÔNG tự tính được — kể cả đơn not-processed. Trước đây nhánh not-processed
      // đứng trước nên đơn không có giá vẫn báo MATCHED với self = seller_paid (số của report), che
      // mất việc mình chưa hề định giá được đơn đó.
      status = "MISSING_PRICE";
      selfTotal = null;
      diff = null;
      buyerPaidSelf = null;
      taxSelf = null;
    } else if (notProcessed && !tier6Priced) {
      // VẪN không đối soát từng phần base/ship/tax với report (giữ nguyên quy tắc seller-paid-only:
      // chỉ so tổng với payment ở applyPaymentHistory), NHƯNG các cột tiền phải là SỐ TỰ TÍNH thật.
      // Trước đây gán self_total = seller_paid và ép tax_self = 0 → "Tổng Buyer Paid (tính)" chính
      // là số report, nên phép so 3 cột (tính / report / thực tế) co lại còn 2 chân và đơn nào cũng
      // khớp — kể cả đơn thiếu hẳn ship hoặc thuế. Thuế VẪN được tính đúng ở cấp dòng, chỉ bị vứt
      // đi
      // lúc gộp lên cấp order.
      status = "MATCHED";
      taxSelf = scale2(tax);
      selfTotal = scale2(base.add(ship).add(tax));
      buyerPaidSelf = scale2(selfTotal.add(scale2(scan)).subtract(scale2(discount)));
      // diff/status ở đây chỉ là giá trị tạm: applyPaymentHistory luôn tính lại cho đơn
      // seller-paid-only (NO_PAYMENT khi chưa có payment, còn lại so 3 cột).
      diff = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    } else {
      // Tổng đối soát doanh thu = base + ship + tax — KHÔNG gồm scan label: thực tế seller KHÔNG bị
      // thu phí scan (đối chiếu chỉ so với seller_paid = buyer_cost + ship + tax). scan vẫn được
      // tính
      // ở scanSelf để hiển thị + cấu thành "buyer paid" (FE = selfTotal + scan). tax = tổng tax
      // dòng.
      taxSelf = scale2(tax);
      selfTotal = scale2(base.add(ship).add(tax));
      // Buyer paid CUỐI CÙNG = base+ship+tax+scan − discount (discount toàn order, theo từng item).
      buyerPaidSelf = scale2(selfTotal.add(scale2(scan)).subtract(scale2(discount)));
      diff = scale2(selfTotal.subtract(scale2(sellerPaid)));
      // Component-wise (§2.1): base/ship/tax mỗi phần phải khớp report THÌ mới xét tổng — tránh TH
      // base lệch +x / ship lệch −x triệt tiêu nhau ở tổng. Đơn REFUND: report ZERO base/ship/tax
      // nên so từng phần luôn lệch → chỉ so TỔNG.
      boolean componentsOk =
          refunded
              || (componentMatched(scale2(base), baseSystem)
                  && componentMatched(scale2(ship), shipSystem)
                  && componentMatched(taxSelf, taxSystem));
      boolean tier6Rule = tier == 6 && tierDiffTotal.signum() != 0;
      if (tier6Rule) {
        // Rule tier6: base/buyer_paid đã tính theo tier0 → diff (cấp order) cũng theo tier0 và HIỆN
        // nguyên ở dòng. Phần chênh đúng bằng Lệch T6→T0 là cashback (khớp); chỉ phần dư mới là
        // lệch
        // thật. Lưu tierDiff cấp order để tổng toàn report trừ ra (xem storedResults).
        // Cashback lấy theo BẰNG CHỨNG TỪNG DÒNG (tierDiffApplied), KHÔNG phải tiềm năng cả đơn
        // (tierDiffTotal = 3.50 × mọi item). Xưởng gửi giá theo item nên đơn TRỘN (vài item tier0,
        // vài item tier6) là bình thường; lấy tiềm năng cả đơn thì đơn trộn luôn nằm giữa 2 điểm
        // khớp → báo lệch oan đúng bằng phần item không gửi giá (ca A36124-CT-5881556: 3 item, 2
        // item gửi giá, diff −7.00 mà tiềm năng −10.50 → note "lệch: 3.50" dù thực tế khớp).
        orderTierDiff = scale2(tierDiffApplied);
        // 2 điểm khớp: diff≈0 (không item nào gửi giá, tier0) khớp thường; diff≈Lệch T6-T0 (bằng
        // đúng cashback của các item ĐÃ gửi giá) khớp cashback. Xem tier6Match.
        String[] r = tier6Match(diff, orderTierDiff);
        status = r[0];
        boolean cashback = TIER6_CASHBACK_NOTE.equals(r[1]);
        // Khớp ở điểm "trả đúng tier0" thì vẫn phải khớp TỪNG THÀNH PHẦN như đơn thường (§2.1):
        // trước đây đơn tier 6 không tra được giá bậc 6 đi nhánh component-wise, giờ mọi đơn tier 6
        // vào đây nên không được lỏng hơn — base lệch +x / ship lệch −x không được triệt tiêu nhau.
        if ("MATCHED".equals(status) && !cashback && !componentsOk) {
          status = "MISMATCH";
          note = appendNoteOnce(note, "lệch thành phần");
        }
        // THÊM nhãn tier6 vào nhãn nghiệp vụ đang có thay vì ghi đè: đơn seller-paid-only tier6 gửi
        // giá phải mang CẢ HAI nhãn ("state: not processed | cashback tier 6"). Đơn thường có note
        // =
        // null nên kết quả y như trước (append vào null = chính nhãn đó).
        note = appendNoteOnce(note, r[1]);
        // CHỈ đơn khớp theo cashback tier6 (thực dùng giá tier6) mới giữ chênh T6-T0. Đơn ăn giá
        // tier0 đã khớp (hoặc lệch) → KHÔNG dùng tier6 → XÓA chênh T6-T0 (cả order lẫn dòng) để
        // không phồng cột/tổng "Lệch T6-T0". Xét theo r[1], KHÔNG theo note (note đã ghép nhãn
        // khác).
        if (!cashback) {
          orderTierDiff = null;
          lineResults =
              lineResults.stream()
                  .map(LineReconResponse::withoutTierDiffT6T0)
                  .collect(Collectors.toList());
        }
      } else {
        status = componentsOk && diff.abs().compareTo(TOLERANCE) <= 0 ? "MATCHED" : "MISMATCH";
      }
    }
    return new OrderReconResponse(
        orderId,
        head.getSellerId(),
        tier,
        head.getPartnerName(),
        head.getPaymentDate(),
        scale2(sellerPaid),
        selfTotal,
        missing ? null : scale2(base),
        missing ? null : scale2(ship),
        missing ? null : scale2(scan),
        taxSelf,
        baseSystem,
        shipSystem,
        taxSystem,
        missing ? null : scale2(discount),
        buyerPaidSelf,
        null,
        diff,
        status,
        note,
        sellerPaidOnly,
        refunded,
        orderTierDiff,
        false, // tính mới → chưa sửa tier tay
        lineResults);
  }

  // ----- Tax tự tính (EU/IOSS) -----

  /**
   * Thuế suất EU/IOSS theo nước của order: chuẩn hoá country → ISO-2 ({@link CountryCodeResolver})
   * rồi tra {@code euTaxRates}. null nếu non-EU / chưa có thuế suất (vd US — report hiện chưa phát
   * sinh thuế) → caller tính tax 0. Tax dòng = {@code rate × (base + ship − discount)} (IOSS Drop,
   * khớp report dropship→EU), làm tròn HALF_UP 2 chữ số như report.
   */
  private BigDecimal euRate(String country, Map<String, BigDecimal> euTaxRates) {
    String iso2 = countryCodeResolver.toIso2(country);
    return iso2 == null ? null : euTaxRates.get(iso2);
  }

  // ----- Tính 1 line (base + print + priority + scan) -----

  /**
   * @param baseSurcharge phụ phí ĐƠN GIÁ cộng vào giá bậc theo luật riêng của seller (thường ZERO)
   *     — xem {@link SellerA27123PriceRule}. Cộng vào {@code basePrice} nên tự nhân theo {@code
   *     qty} và tự vào base thuế, không phải sửa nhánh tax.
   */
  private LineCalc computeLine(
      SaleReportRecord r,
      ProductVariant variant,
      TierCode tierCode,
      PriceCtx ctx,
      LocalDateTime accepted,
      BigDecimal baseSurcharge) {
    int qty = r.getQty() == null ? 1 : r.getQty();
    if (variant == null) {
      return LineCalc.missing("không tìm thấy variant theo SKU");
    }
    // accepted = NGÀY GIÁ hiệu lực (mặc định payment_date; có thể là order_date khi rơi vào nhánh
    // fallback lệch base — xem reconcileOrder). Gate cửa sổ KM + window giá xưởng theo ngày này.
    // Bậc 6 định giá theo TIER0 + phụ phí (xem TIER6_SURCHARGE) nên tra thẳng giá tier0: bảng giá
    // bậc 6 không còn tham gia đối soát.
    TierCode priceTier = tierCode == TierCode.TIER_6 ? TierCode.STARTER : tierCode;
    BigDecimal tierPrice = ctx.tierPrice(variant.getId(), priceTier, accepted);
    if (tierPrice == null) {
      return LineCalc.missing("chưa có giá tier cho variant");
    }
    SideCount sides = sideCount(r.getSide());
    BigDecimal frontBackFee = nz(ctx.sideFee(variant.getId(), SIDE_FEE_TYPE, accepted));
    // Mặt front đầu tiên đã gồm trong giá tier → chỉ tính phí FRONT_BACK từ mặt front/back thứ 2.
    // Mặt "other" (in tay áo…) ăn phí SLEEVE; variant chưa khai SLEEVE → fallback FRONT_BACK để
    // không bỏ sót phí (giữ hành vi cũ cho variant chỉ có 1 loại phí mặt).
    BigDecimal sleeveFee = ctx.sideFee(variant.getId(), SLEEVE_FEE_TYPE, accepted);
    if (sleeveFee == null) {
      sleeveFee = frontBackFee;
    }
    BigDecimal printFee =
        frontBackFee
            .multiply(BigDecimal.valueOf(Math.max(sides.frontBack() - 1, 0)))
            .add(sleeveFee.multiply(BigDecimal.valueOf(sides.other())));
    BigDecimal priority =
        hasAddon(r.getAddons(), "PRIORITY")
            ? addonTotal(ctx, variant.getId(), AddonType.PRIORITY, qty, accepted)
            : BigDecimal.ZERO;
    BigDecimal scan =
        hasAddon(r.getAddons(), "SCAN_LABEL")
            ? addonTotal(ctx, variant.getId(), AddonType.PROACTIVE_TRACKING, qty, accepted)
            : BigDecimal.ZERO;
    // base KHÔNG gồm "Order with Label": phí label của SP US-Label được report tính ở cột SHIPPING,
    // nên cộng vào SHIP (xem reconcileOrder), không vào base → khớp đúng từng thành phần với
    // report.
    // Rule tier6: base tính theo GIÁ TIER0 (Starter) để hiện chênh base so report; chênh T6→T0 =
    // −phụ phí × qty (giá bậc 6 = tier0 + phụ phí nên hiệu luôn là hằng số, không cần bảng giá).
    BigDecimal basePrice = tierPrice.add(nz(baseSurcharge));
    BigDecimal tierDiffT6T0 = null;
    if (tierCode == TierCode.TIER_6) {
      tierDiffT6T0 = TIER6_SURCHARGE.negate().multiply(BigDecimal.valueOf(qty));
    }
    BigDecimal baseLine = basePrice.add(printFee).multiply(BigDecimal.valueOf(qty)).add(priority);
    return new LineCalc(true, basePrice, printFee, priority, scan, baseLine, tierDiffT6T0, null);
  }

  /** addon = first + adding*(qty-1) (ProActive: adding null → 0). */
  private static BigDecimal addonTotal(
      PriceCtx ctx, String variantId, String type, int qty, LocalDateTime accepted) {
    BigDecimal[] pair = ctx.addon(variantId, type, accepted);
    if (pair == null) {
      return BigDecimal.ZERO;
    }
    BigDecimal first = nz(pair[0]);
    BigDecimal adding = nz(pair[1]);
    return first.add(adding.multiply(BigDecimal.valueOf(Math.max(qty - 1, 0))));
  }

  // ----- Ship PER-LINE theo shipping_group: 1 dòng "first" (first+adding*(qty-1)), còn lại
  // adding*qty -----

  /**
   * Ship tính RIÊNG cho TỪNG dòng theo quy trình B1 (TSC - Quy trình đối soát doanh thu.csv) + công
   * thức cột L (Tổng hợp.csv):
   *
   * <p>Mỗi shipping group: Shipping fee = Fee 1st + adding*(n-1). Gom theo SHIPPING GROUP (xem
   * {@link #shipmentKey} — cùng group là 1 shipment kể cả khác package) — mỗi group tính phí first
   * 1 lần ở dòng "first"; các dòng còn lại adding×qty. Dòng first = `first + adding*(qty-1)`.
   *
   * <p>Chọn dòng "first" = dòng mà SHIP REPORT / ĐƠN VỊ ({@code systemShippingFee / qty}) LỚN HƠN
   * adding (phí đơn thứ 2+). Dòng first: report = first + adding×(qty−1) → /qty > adding; dòng
   * thường: report = adding×qty → /qty = adding. Phải chia qty vì ship report là tổng theo
   * quantity. Mục đích: phân bổ ship per-line khớp report (base thuế mỗi dòng đúng → giảm lệch
   * tax). Không xác định được (report ship <= 0 hoặc mọi dòng = adding) → fallback dòng
   * (first−adding) lớn nhất (như cũ).
   *
   * <p>Dòng không tra được giá ship → bỏ qua (0).
   */
  /**
   * Ngày giá của MỌI dòng theo 1 kịch bản: {@code useOrderDate=false} → payment_date; {@code true}
   * → order_date (dòng thiếu order_date thì vẫn payment_date). Dùng dựng 2 kịch bản ship để xét
   * fallback ngày giá (xem reconcileOrder).
   */
  private static Map<SaleReportRecord, LocalDateTime> lineDates(
      List<SaleReportRecord> lines, boolean useOrderDate) {
    Map<SaleReportRecord, LocalDateTime> out = new HashMap<>();
    for (SaleReportRecord r : lines) {
      out.put(r, useOrderDate && r.getOrderDate() != null ? r.getOrderDate() : r.getPaymentDate());
    }
    return out;
  }

  /**
   * Ship per-line ĐÃ cộng phí "Order with Label" — đúng thành phần mà report ghi ở cột shipping,
   * nên so được trực tiếp với {@code system_shipping_fee}.
   */
  private Map<SaleReportRecord, BigDecimal> shipWithLabel(
      List<SaleReportRecord> lines,
      PriceCtx ctx,
      Map<SaleReportRecord, LocalDateTime> priceDateByLine,
      Map<SaleReportRecord, BigDecimal> labelFee) {
    Map<SaleReportRecord, BigDecimal> out = perLineShip(lines, ctx, priceDateByLine);
    labelFee.forEach(
        (r, label) -> {
          if (label.signum() != 0) {
            out.merge(r, label, BigDecimal::add);
          }
        });
    return out;
  }

  private Map<SaleReportRecord, BigDecimal> perLineShip(
      List<SaleReportRecord> lines,
      PriceCtx ctx,
      Map<SaleReportRecord, LocalDateTime> priceDateByLine) {
    Map<SaleReportRecord, BigDecimal> out = new HashMap<>();
    // Khóa gom = shipping group + đơn giao (package, fallback order) — 1 shipment trong 1 group.
    Map<String, List<SaleReportRecord>> shipments =
        lines.stream()
            .collect(Collectors.groupingBy(RevenueReconciliationServiceImpl::shipmentKey));
    for (List<SaleReportRecord> shipment : shipments.values()) {
      // Tra giá ship [first, adding] từng dòng (giữ thứ tự để chọn first ổn định).
      Map<SaleReportRecord, BigDecimal[]> priced = new LinkedHashMap<>();
      for (SaleReportRecord r : shipment) {
        ProductVariant variant = ctx.variantOf(r.getSku(), r.getFfSku(), r.getLocationId());
        if (variant == null) {
          continue;
        }
        ShippingMethod method = methodOf(r.getShippingMethod());
        if (method == null) {
          continue;
        }
        // location của record resolve từ partner_name lúc import — đơn thiếu/không khớp partner sẽ
        // null → tag null → zone WW → mất giá ship. Fallback sang location của VARIANT (tra theo
        // SKU,
        // chính là location đã định giá ship/zone) để vẫn resolve đúng zone.
        String locationId =
            r.getLocationId() != null && !r.getLocationId().isBlank()
                ? r.getLocationId()
                : variant.getLocationId();
        // Ngày giá hiệu lực của dòng (mặc định payment_date; order_date khi rơi vào fallback lệch
        // base) → chọn nguồn giá + giá ship theo đúng ngày đó, đồng bộ với base.
        LocalDateTime pdate = priceDateByLine.getOrDefault(r, r.getPaymentDate());
        String zone =
            ctx.zone(
                zoneResolver,
                locationId,
                r.getCountry(),
                r.getAddState(),
                ctx.sourceOf(variant.getId(), pdate));
        BigDecimal[] pair = ctx.shipping(variant.getId(), method, zone, pdate);
        // Zone nhóm country (vd C_GB) khai báo ở cấp tag (cả price sheet) nhưng giá ship theo TỪNG
        // variant — variant có thể không điền giá cho zone đó → fallback WW (catch-all quốc tế đã
        // có
        // giá). Giữ nguyên US/US_STATE (nội địa) để không đổi luồng đối soát US đang đúng.
        if (pair == null
            && !ShippingZones.US.equals(zone)
            && !ShippingZones.US_STATE.equals(zone)
            && !ShippingZones.WW.equals(zone)) {
          pair = ctx.shipping(variant.getId(), method, ShippingZones.WW, pdate);
        }
        if (pair == null) {
          continue;
        }
        priced.put(r, new BigDecimal[] {nz(pair[0]), nz(pair[1])});
      }
      // Dòng "first": ƯU TIÊN dòng có SHIP REPORT (systemShippingFee) cao nhất → phân bổ ship
      // per-line
      // KHỚP report (base thuế mỗi dòng đúng → giảm lệch tax). Hoà ship report → tie-break bằng
      // (first−adding) lớn nhất. Nếu MỌI dòng report ship <= 0 (thiếu/lỗi file) → fallback cách cũ:
      // dòng (first−adding) lớn nhất (maximize tổng ship).
      // Dòng "first" = dòng mà ship report / ĐƠN VỊ > adding (phí đơn thứ 2 trở đi). Vì:
      //   - dòng first: report ship = first + adding×(qty−1) → /qty = adding + (first−adding)/qty >
      // adding
      //   - dòng thường: report ship = adding×qty → /qty = adding (BẰNG adding → không phải first)
      // Ship report là tổng theo qty nên PHẢI chia qty rồi mới so với adding. Hoà (nhiều dòng >
      // adding)
      // → chọn dòng có phần vượt (perUnit−adding) lớn nhất.
      SaleReportRecord firstLine = null;
      BigDecimal bestExcess = null;
      for (Map.Entry<SaleReportRecord, BigDecimal[]> e : priced.entrySet()) {
        SaleReportRecord rec = e.getKey();
        BigDecimal rawShip = nz(rec.getSystemShippingFee());
        if (rawShip.signum() <= 0) {
          continue;
        }
        int qty = rec.getQty() == null ? 1 : Math.max(rec.getQty(), 1);
        BigDecimal perUnit = rawShip.divide(BigDecimal.valueOf(qty), 6, RoundingMode.HALF_UP);
        BigDecimal adding = e.getValue()[1];
        BigDecimal excess = perUnit.subtract(adding);
        if (excess.signum() <= 0) {
          continue; // perUnit = adding → dòng nhận giá adding, KHÔNG phải first
        }
        if (bestExcess == null || excess.compareTo(bestExcess) > 0) {
          bestExcess = excess;
          firstLine = rec;
        }
      }
      if (firstLine == null) {
        // Không xác định được first từ report (report ship <= 0, hoặc mọi dòng = adding) → cách cũ:
        // dòng (first−adding) lớn nhất (maximize tổng ship).
        BigDecimal bestDelta = null;
        for (Map.Entry<SaleReportRecord, BigDecimal[]> e : priced.entrySet()) {
          BigDecimal delta = e.getValue()[0].subtract(e.getValue()[1]);
          if (bestDelta == null || delta.compareTo(bestDelta) > 0) {
            bestDelta = delta;
            firstLine = e.getKey();
          }
        }
      }
      for (Map.Entry<SaleReportRecord, BigDecimal[]> e : priced.entrySet()) {
        SaleReportRecord r = e.getKey();
        int qty = r.getQty() == null ? 1 : r.getQty();
        BigDecimal first = e.getValue()[0];
        BigDecimal adding = e.getValue()[1];
        BigDecimal ship =
            r.equals(firstLine)
                ? first.add(adding.multiply(BigDecimal.valueOf(Math.max(qty - 1, 0))))
                : adding.multiply(BigDecimal.valueOf(qty));
        out.put(r, ship);
      }
    }
    return out;
  }

  /**
   * Phí "Order with Label" theo TỪNG SHIPMENT (gom theo shipping_group — như {@link
   * #perLineShip}/{@link #shipmentKey}). Cùng shipment → thu 1 lần: dòng "first" (max first−adding)
   * = {@code first + adding*(qty-1)}, dòng còn lại {@code adding*qty}; shipment khác nhau → mỗi
   * shipment 1 phí riêng (kể cả product khác nhau trong cùng shipment vẫn chung 1 phí). Chỉ dòng có
   * addon ORDER_WITH_LABEL.
   */
  private Map<SaleReportRecord, BigDecimal> perLineLabel(
      List<SaleReportRecord> lines, PriceCtx ctx) {
    Map<SaleReportRecord, BigDecimal[]> priced = new LinkedHashMap<>();
    Map<String, List<SaleReportRecord>> byShipment = new LinkedHashMap<>();
    for (SaleReportRecord r : lines) {
      ProductVariant v = ctx.variantOf(r.getSku(), r.getFfSku(), r.getLocationId());
      if (v == null) {
        continue;
      }
      boolean hasLabel = hasAddon(r.getAddons(), "ORDER_WITH_LABEL");
      boolean isOrderWithLabelProduct = ctx.isOrderWithLabel(v.getProductShortcode());
      if (!hasLabel && !isOrderWithLabelProduct) {
        continue;
      }
      BigDecimal[] pair = ctx.addon(v.getId(), AddonType.ORDER_WITH_LABEL, r.getPaymentDate());
      if (pair == null) {
        continue;
      }
      priced.put(r, new BigDecimal[] {nz(pair[0]), nz(pair[1])});
      byShipment.computeIfAbsent(shipmentKey(r), k -> new ArrayList<>()).add(r);
    }
    Map<SaleReportRecord, BigDecimal> out = new HashMap<>();
    for (List<SaleReportRecord> group : byShipment.values()) {
      SaleReportRecord firstLine = null;
      BigDecimal bestDelta = null;
      for (SaleReportRecord r : group) {
        BigDecimal[] p = priced.get(r);
        BigDecimal delta = p[0].subtract(p[1]);
        if (bestDelta == null || delta.compareTo(bestDelta) > 0) {
          bestDelta = delta;
          firstLine = r;
        }
      }
      for (SaleReportRecord r : group) {
        BigDecimal[] p = priced.get(r);
        int qty = r.getQty() == null ? 1 : r.getQty();
        BigDecimal fee =
            r.equals(firstLine)
                ? p[0].add(p[1].multiply(BigDecimal.valueOf(Math.max(qty - 1, 0))))
                : p[1].multiply(BigDecimal.valueOf(qty));
        out.put(r, fee);
      }
    }
    return out;
  }

  /**
   * Phí scan label (ProActive Tracking) thu 1 LẦN cho mỗi SHIPMENT (gom theo shipping_group — như
   * {@link #perLineShip}/{@link #perLineLabel}). Cùng shipment → dòng "first" = {@code first +
   * adding*(qty-1)}, dòng còn lại {@code adding*qty} (ProActive adding=0 → 0). Chỉ dòng có cờ
   * SCAN_LABEL + addon PROACTIVE_TRACKING mới tính; shipment khác nhau → mỗi shipment 1 phí riêng.
   */
  private Map<SaleReportRecord, BigDecimal> perLineScan(
      List<SaleReportRecord> lines, PriceCtx ctx) {
    Map<SaleReportRecord, BigDecimal[]> priced = new LinkedHashMap<>();
    Map<String, List<SaleReportRecord>> byShipment = new LinkedHashMap<>();
    for (SaleReportRecord r : lines) {
      if (!hasAddon(r.getAddons(), "SCAN_LABEL")) {
        continue;
      }
      ProductVariant v = ctx.variantOf(r.getSku(), r.getFfSku(), r.getLocationId());
      if (v == null) {
        continue;
      }
      BigDecimal[] pair = ctx.addon(v.getId(), AddonType.PROACTIVE_TRACKING, r.getPaymentDate());
      if (pair == null) {
        continue;
      }
      priced.put(r, new BigDecimal[] {nz(pair[0]), nz(pair[1])});
      byShipment.computeIfAbsent(shipmentKey(r), k -> new ArrayList<>()).add(r);
    }
    Map<SaleReportRecord, BigDecimal> out = new HashMap<>();
    for (List<SaleReportRecord> group : byShipment.values()) {
      SaleReportRecord firstLine = null;
      BigDecimal bestDelta = null;
      for (SaleReportRecord r : group) {
        BigDecimal[] p = priced.get(r);
        BigDecimal delta = p[0].subtract(p[1]);
        if (bestDelta == null || delta.compareTo(bestDelta) > 0) {
          bestDelta = delta;
          firstLine = r;
        }
      }
      for (SaleReportRecord r : group) {
        BigDecimal[] p = priced.get(r);
        int qty = r.getQty() == null ? 1 : r.getQty();
        BigDecimal fee =
            r.equals(firstLine)
                ? p[0].add(p[1].multiply(BigDecimal.valueOf(Math.max(qty - 1, 0))))
                : p[1].multiply(BigDecimal.valueOf(qty));
        out.put(r, fee);
      }
    }
    return out;
  }

  /**
   * Phí các dịch vụ cộng thêm khác của xưởng (Packing Slip, Gift Message, Sticker 2x2/3x3/3x4,
   * On-demand Insert…) đọc từ cột {@code S_ADDITIONAL_SERVICE} của Sale report — bảng giá khai
   * "Surcharge/Pack" nên thu 1 LẦN cho mỗi shipment, giống ProActive. Tổng được cộng vào cột scan
   * (xem reconcileOrder).
   *
   * <p>Danh sách dịch vụ ĐỘNG theo dữ liệu report + bảng giá; key không có giá ở variant → bỏ qua
   * (log WARN để biết xưởng bật dịch vụ chưa import giá). ProActive KHÔNG đi qua đây: cờ SCAN_LABEL
   * giữ nguyên luật cũ.
   */
  private Map<SaleReportRecord, BigDecimal> perLineAdditionalService(
      List<SaleReportRecord> lines, PriceCtx ctx) {
    Set<String> keys = new LinkedHashSet<>();
    for (SaleReportRecord r : lines) {
      keys.addAll(AdditionalServiceFlags.keysOf(r.getAddons()));
    }
    Map<SaleReportRecord, BigDecimal> out = new HashMap<>();
    for (String key : keys) {
      perShipmentAddon(lines, ctx, key).forEach((r, fee) -> out.merge(r, fee, BigDecimal::add));
    }
    return out;
  }

  /**
   * Một addon thu theo SHIPMENT: gom dòng có cờ {@code addonType} theo {@link #shipmentKey}, dòng
   * "first" = {@code first + adding*(qty-1)}, dòng còn lại {@code adding*qty} (dịch vụ chỉ có 1
   * giá/pack → adding = 0 → dòng còn lại 0).
   */
  private Map<SaleReportRecord, BigDecimal> perShipmentAddon(
      List<SaleReportRecord> lines, PriceCtx ctx, String addonType) {
    Map<SaleReportRecord, BigDecimal[]> priced = new LinkedHashMap<>();
    Map<String, List<SaleReportRecord>> byShipment = new LinkedHashMap<>();
    for (SaleReportRecord r : lines) {
      if (!hasAddon(r.getAddons(), addonType)) {
        continue;
      }
      ProductVariant v = ctx.variantOf(r.getSku(), r.getFfSku(), r.getLocationId());
      if (v == null) {
        continue;
      }
      BigDecimal[] pair = ctx.addon(v.getId(), addonType, r.getPaymentDate());
      if (pair == null) {
        log.warn(
            "Dịch vụ '{}' của đơn {} chưa có giá cho variant {} → không tính vào giá kỳ vọng",
            addonType,
            r.getOrderId(),
            v.getId());
        continue;
      }
      priced.put(r, new BigDecimal[] {nz(pair[0]), nz(pair[1])});
      byShipment.computeIfAbsent(shipmentKey(r), k -> new ArrayList<>()).add(r);
    }
    Map<SaleReportRecord, BigDecimal> out = new HashMap<>();
    for (List<SaleReportRecord> group : byShipment.values()) {
      SaleReportRecord firstLine = group.get(0);
      BigDecimal bestDelta = null;
      for (SaleReportRecord r : group) {
        BigDecimal[] p = priced.get(r);
        BigDecimal delta = p[0].subtract(p[1]);
        if (bestDelta == null || delta.compareTo(bestDelta) > 0) {
          bestDelta = delta;
          firstLine = r;
        }
      }
      for (SaleReportRecord r : group) {
        BigDecimal[] p = priced.get(r);
        int qty = r.getQty() == null ? 1 : r.getQty();
        BigDecimal fee =
            r.equals(firstLine)
                ? p[0].add(p[1].multiply(BigDecimal.valueOf(Math.max(qty - 1, 0))))
                : p[1].multiply(BigDecimal.valueOf(qty));
        out.put(r, fee);
      }
    }
    return out;
  }

  // ----- Tier theo seller + payment_date -----

  private int resolveTier(String sellerId, LocalDateTime paymentDate, PriceCtx ctx) {
    List<SellerTierHistory> rows = ctx.tierHistory.getOrDefault(sellerId, List.of());
    return rows.stream()
        .filter(h -> within(h, paymentDate))
        .max(
            Comparator.comparing(
                SellerTierHistory::getEffectiveFrom,
                Comparator.nullsFirst(Comparator.naturalOrder())))
        .map(SellerTierHistory::getTier)
        .orElse(0);
  }

  private static boolean within(SellerTierHistory h, LocalDateTime pay) {
    if (pay == null) {
      return true;
    }
    // So sánh ở mức NGÀY: D_CREATE/D_EXPIRE là mốc theo NGÀY nghiệp vụ. Nhiều dòng lưu
    // effective_to = "30/6 00:00" (ĐẦU ngày 30) — nếu so cả giờ thì đơn thanh toán trong ngày 30
    // (vd 30/6 14:00) bị coi là QUÁ HẠN → tier rơi về 0. Chuẩn hoá về LocalDate: tier hiệu lực
    // TRỌN NGÀY effective_to (và từ TRỌN NGÀY effective_from). Tháng sau up tier mới (kỳ 1/7…) thì
    // đơn ngày 1/7 sẽ khớp kỳ mới, không đụng kỳ tháng 6.
    LocalDate d = pay.toLocalDate();
    boolean afterFrom =
        h.getEffectiveFrom() == null || !d.isBefore(h.getEffectiveFrom().toLocalDate());
    boolean beforeTo = h.getEffectiveTo() == null || !d.isAfter(h.getEffectiveTo().toLocalDate());
    return afterFrom && beforeTo;
  }

  /**
   * Bậc giá dùng để tính đơn: {@link #tierCodeOf} + luật giá RIÊNG theo seller (nếu có). Cửa sổ
   * luật riêng gate theo NGÀY THANH TOÁN của đơn — cùng mốc mà {@link #resolveTier} dùng để suy
   * tier, nên một đơn chỉ có ĐÚNG MỘT ngày quyết định bậc giá, kể cả dòng rơi vào nhánh fallback
   * {@code order_date}.
   */
  private static TierCode priceTierOf(String sellerId, int tier, LocalDateTime paymentDate) {
    TierCode override = SellerA27123PriceRule.priceTierOrNull(sellerId, tier, paymentDate);
    return override != null ? override : tierCodeOf(tier);
  }

  /**
   * Bậc lưu trong {@code seller_tier_history} → bậc giá. 0..5 = STARTER→DIAMOND, 6 = TIER_6.
   *
   * <p>Bậc LẠ (7+) KHÔNG được clamp về TIER_6 như trước: clamp làm bậc 15 của A27123 ăn giá tier0 +
   * mang chênh T6-T0 rác, trong khi {@link #isTier6Rule} lại đòi đúng {@code tier == 6} nên đơn
   * không được hưởng 2 điểm khớp của luật bậc 6 → lệch hàng loạt mà không có dấu vết. Nay rơi về
   * STARTER (đúng mặc định của {@link #resolveTier} khi seller không có lịch sử tier) kèm log WARN
   * để kế toán rà tay. Bậc 15 của A27123 được xử lý riêng TRƯỚC khi vào đây — xem {@link
   * SellerA27123PriceRule}.
   */
  private static TierCode tierCodeOf(int tier) {
    TierCode[] all = TierCode.values(); // STARTER..DIAMOND (0..5), TIER_6 (6)
    if (tier < 0 || tier >= all.length) {
      log.warn("Bậc seller không có bảng giá: tier={} → tính theo STARTER, cần rà tay", tier);
      return TierCode.STARTER;
    }
    return all[tier];
  }

  // ----- Batch load giá -----

  private PriceCtx loadPrices(List<SaleReportRecord> records) {
    List<String> skus =
        records.stream()
            .flatMap(r -> java.util.stream.Stream.of(r.getFfSku(), r.getSku()))
            .filter(s -> s != null && !s.isBlank())
            .distinct()
            .toList();
    Map<String, ProductVariant> variantBySku = new HashMap<>();
    if (!skus.isEmpty()) {
      variantRepository
          .findBySkuIn(skus)
          .forEach(
              v -> {
                String loc = v.getLocationId() != null ? v.getLocationId() : "";
                variantBySku.put(v.getSku() + "|" + loc, v);
                variantBySku.putIfAbsent(v.getSku(), v);
              });
    }
    List<String> variantIds =
        variantBySku.values().stream().map(ProductVariant::getId).distinct().toList();

    Map<String, Map<TierCode, BigDecimal>> tier = new HashMap<>();
    Map<String, Map<String, BigDecimal>> side = new HashMap<>();
    Map<String, Map<String, BigDecimal[]>> addon = new HashMap<>();
    Map<String, Map<String, BigDecimal[]>> ship = new HashMap<>();
    // batch_id giá hiệu lực mỗi variant (mọi dòng cùng nguồn của 1 variant chia sẻ 1 batch sau
    // soft-delete) → ghi vào snapshot dòng để truy ngược phiên bản giá đã dùng.
    Map<String, UUID> factoryBatch = new HashMap<>();
    Map<String, UUID> promotionBatch = new HashMap<>();
    // Giá XƯỞNG theo CỬA SỔ THỜI GIAN: (variantId → apply_from → FactoryWindow). Đối soát chọn theo
    // payment_date. Bậc TIER_6 bị BỎ khỏi window: bậc 6 định giá bằng tier0 + TIER6_SURCHARGE nên
    // bảng giá bậc 6 không tham gia đối soát. promoWindow: cửa sổ apply KM theo variant (xưởng
    // PROMO_ALWAYS_WORKSHOP_TAG không nạp → KM luôn hiệu lực).
    Map<String, Map<LocalDateTime, FactoryPriceWindow>> factoryWin = new HashMap<>();
    // Giá KM cũng theo ĐỢT (cửa sổ) như giá xưởng: (variantId → apply_from → window). Dòng KM cũ
    // chưa có apply_from (import trước khi bật multi-đợt) gom vào ĐỢT NỀN — xem
    // PriceWindowResolver.
    Map<String, Map<LocalDateTime, FactoryPriceWindow>> promoWin = new HashMap<>();
    Set<String> alwaysPromoVariants = new HashSet<>();
    // Header KM phải nạp TRƯỚC các vòng giá: dòng giá KM cũ chưa có apply_from (khoá đợt) nên phải
    // lấy mốc từ header của chính variant đó, nếu không cửa sổ hết hạn sẽ không chặn được.
    PromoHeaders promoHeaders = loadPromoHeaders(variantIds, variantBySku, alwaysPromoVariants);
    // Precedence KM→xưởng: variant có BẤT KỲ dòng PROMOTION → CHỈ dùng giá PROMOTION cho variant đó
    // (đè TOÀN BỘ); variant không có KM → dùng FACTORY. NGOẠI LỆ: bậc TIER_6 chỉ có nguồn FACTORY
    // (không nằm trong file KM) → luôn giữ FACTORY TIER_6 kể cả variant KM, nếu không tier-6 seller
    // sẽ mất giá base. Lọc ngay khi build map để side/addon/ship + zone nhất quán 1 nguồn (như cũ).
    List<VariantTierPrice> tierRows =
        variantIds.isEmpty() ? List.of() : tierRepository.findByVariantIdIn(variantIds);
    // Nguồn giá HIỆU LỰC mỗi variant: PROMOTION (có KM) > FACTORY (mặc định). MERGED đang BỎ khỏi
    // đối soát (để rà base thiếu trên factory) — xem effectiveSourceByVariant.
    Map<String, PriceSource> effectiveSource = effectiveSourceByVariant(tierRows);
    tierRows.forEach(
        t -> {
          PriceSource source =
              t.getPriceSource() != null ? t.getPriceSource() : PriceSource.FACTORY;
          recordBatch(factoryBatch, promotionBatch, t.getVariantId(), source, t.getBatchId());
          if (source == PriceSource.FACTORY
              && t.getTierCode() != TierCode.TIER_6
              && t.getApplyFrom() != null) {
            factoryWindow(factoryWin, t.getVariantId(), t.getApplyFrom())
                .tier
                .put(t.getTierCode(), t.getPrice());
          }
          boolean keep =
              keepSource(t.getVariantId(), source, effectiveSource)
                  || (t.getTierCode() == TierCode.TIER_6 && source == PriceSource.FACTORY);
          if (source == PriceSource.PROMOTION) {
            promoWindow(promoWin, promoHeaders, t.getVariantId(), t.getApplyFrom(), t.getBatchId())
                .tier
                .put(t.getTierCode(), t.getPrice());
          }
          if (keep) {
            tier.computeIfAbsent(t.getVariantId(), k -> new HashMap<>())
                .put(t.getTierCode(), t.getPrice());
          }
        });
    if (!variantIds.isEmpty()) {
      sideFeeRepository
          .findByVariantIdIn(variantIds)
          .forEach(
              s -> {
                PriceSource source =
                    s.getPriceSource() != null ? s.getPriceSource() : PriceSource.FACTORY;
                recordBatch(factoryBatch, promotionBatch, s.getVariantId(), source, s.getBatchId());
                // Chỉ FRONT_BACK (front/back) & SLEEVE (other) dùng tính phí in; gom theo feeType.
                String feeType = sideFeeKey(s.getFeeType());
                if (feeType == null) {
                  return;
                }
                if (source == PriceSource.FACTORY && s.getApplyFrom() != null) {
                  factoryWindow(factoryWin, s.getVariantId(), s.getApplyFrom())
                      .side
                      .put(feeType, s.getAmount());
                }
                if (source == PriceSource.PROMOTION) {
                  promoWindow(
                          promoWin,
                          promoHeaders,
                          s.getVariantId(),
                          s.getApplyFrom(),
                          s.getBatchId())
                      .side
                      .put(feeType, s.getAmount());
                }
                if (keepSource(s.getVariantId(), source, effectiveSource)) {
                  side.computeIfAbsent(s.getVariantId(), k -> new HashMap<>())
                      .put(feeType, s.getAmount());
                }
              });
      // Addon: FACTORY làm NỀN, PROMOTION ĐÈ theo từng addon_type (như ship). Một số addon (vd
      // PROACTIVE_TRACKING) CHỈ có ở FACTORY — nếu lọc cứng PROMOTION thì variant KM sẽ mất giá
      // addon
      // đó (vd scan), gây tính không nhất quán giữa variant KM và factory. Promo vẫn đè đúng addon
      // nó
      // khai báo; addon promo không có thì dùng FACTORY.
      List<VariantAddonFee> addonRows = addonRepository.findByVariantIdIn(variantIds);
      addonRows.forEach(
          a -> {
            PriceSource source =
                a.getPriceSource() != null ? a.getPriceSource() : PriceSource.FACTORY;
            recordBatch(factoryBatch, promotionBatch, a.getVariantId(), source, a.getBatchId());
          });
      addonRows.stream()
          .filter(
              a ->
                  (a.getPriceSource() != null ? a.getPriceSource() : PriceSource.FACTORY)
                      == PriceSource.FACTORY)
          .forEach(
              a -> {
                putAddon(addon, a);
                if (a.getApplyFrom() != null) {
                  factoryWindow(factoryWin, a.getVariantId(), a.getApplyFrom())
                      .addon
                      .put(
                          a.getAddonType(),
                          new BigDecimal[] {a.getFirstAmount(), a.getAddingAmount()});
                }
              });
      addonRows.stream()
          .filter(
              a ->
                  isEffectiveOverlay(
                      a.getVariantId(),
                      a.getPriceSource() != null ? a.getPriceSource() : PriceSource.FACTORY,
                      effectiveSource))
          .forEach(
              a -> {
                putAddon(addon, a);
                promoWindow(
                        promoWin, promoHeaders, a.getVariantId(), a.getApplyFrom(), a.getBatchId())
                    .addon
                    .put(
                        a.getAddonType(),
                        new BigDecimal[] {a.getFirstAmount(), a.getAddingAmount()});
              });
      // Ship: FACTORY làm NỀN, PROMOTION ĐÈ theo từng (method|zone). KHÁC side/addon/tier (lọc cứng
      // 1
      // nguồn) vì zone catch-all WW thường CHỈ có ở FACTORY — file KM chỉ định nghĩa US/US_STATE.
      // Nếu
      // lọc cứng PROMOTION, variant KM giao quốc tế (rơi WW) sẽ mất giá ship → lệch. Promo vẫn đè
      // đúng
      // các zone nó khai báo; zone promo không có (vd WW) dùng giá FACTORY.
      List<VariantShippingPrice> shipRows = shippingRepository.findByVariantIdIn(variantIds);
      shipRows.forEach(
          sp -> {
            PriceSource source =
                sp.getPriceSource() != null ? sp.getPriceSource() : PriceSource.FACTORY;
            recordBatch(factoryBatch, promotionBatch, sp.getVariantId(), source, sp.getBatchId());
          });
      shipRows.stream()
          .filter(
              sp ->
                  (sp.getPriceSource() != null ? sp.getPriceSource() : PriceSource.FACTORY)
                      == PriceSource.FACTORY)
          .forEach(
              sp -> {
                putShip(ship, sp);
                if (sp.getApplyFrom() != null) {
                  factoryWindow(factoryWin, sp.getVariantId(), sp.getApplyFrom())
                      .ship
                      .put(
                          sp.getMethod().name() + "|" + sp.getZone(),
                          new BigDecimal[] {sp.getFirstAmount(), sp.getAddingAmount()});
                }
              });
      shipRows.stream()
          .filter(
              sp ->
                  isEffectiveOverlay(
                      sp.getVariantId(),
                      sp.getPriceSource() != null ? sp.getPriceSource() : PriceSource.FACTORY,
                      effectiveSource))
          .forEach(
              sp -> {
                putShip(ship, sp);
                promoWindow(
                        promoWin,
                        promoHeaders,
                        sp.getVariantId(),
                        sp.getApplyFrom(),
                        sp.getBatchId())
                    .ship
                    .put(
                        sp.getMethod().name() + "|" + sp.getZone(),
                        new BigDecimal[] {sp.getFirstAmount(), sp.getAddingAmount()});
              });
      // Header giá XƯỞNG: bổ sung biên END (apply_to) + batch_id cho từng window (key apply_from).
      // Map giá theo window đã dựng từ value rows ở trên; header chốt biên trên + batch để
      // snapshot.
      priceSheetRepository
          .findByVariantIdInAndPriceSource(variantIds, PriceSource.FACTORY)
          .forEach(
              s -> {
                if (s.getApplyFrom() == null) {
                  return; // dữ liệu cũ chưa backfill start → bỏ qua (không tạo window null)
                }
                FactoryPriceWindow w =
                    factoryWindow(factoryWin, s.getVariantId(), s.getApplyFrom());
                w.applyTo = s.getApplyTo();
                w.batchId = s.getBatchId();
              });
    }

    // Chốt danh sách window/variant cho resolve theo payment_date.
    Map<String, List<FactoryPriceWindow>> factoryWindows = new HashMap<>();
    factoryWin.forEach((vid, byFrom) -> factoryWindows.put(vid, new ArrayList<>(byFrom.values())));
    // Biên KẾT THÚC của từng đợt KM lấy từ header (dòng giá không lưu apply_to).
    promoHeaders
        .endByVariant()
        .forEach(
            (vid, ends) ->
                ends.forEach(
                    (from, to) ->
                        promoWindow(promoWin, promoHeaders, vid, from, null).applyTo = to));
    Map<String, List<FactoryPriceWindow>> promoWindows = new HashMap<>();
    promoWin.forEach((vid, byFrom) -> promoWindows.put(vid, new ArrayList<>(byFrom.values())));

    List<String> sellerIds =
        records.stream()
            .map(SaleReportRecord::getSellerId)
            .filter(s -> s != null)
            .distinct()
            .toList();
    Map<String, List<SellerTierHistory>> tierHistory =
        sellerIds.isEmpty()
            ? Map.of()
            : tierHistoryRepository.findBySellerIdInAndDeletedFalse(sellerIds).stream()
                .collect(Collectors.groupingBy(SellerTierHistory::getSellerId));

    Map<String, String> categoryByShortcode = new HashMap<>();
    List<String> shortcodes =
        variantBySku.values().stream()
            .map(ProductVariant::getProductShortcode)
            .filter(s -> s != null && !s.isBlank())
            .distinct()
            .toList();
    if (!shortcodes.isEmpty()) {
      productRepository
          .findByShortcodeIn(shortcodes)
          .forEach(p -> categoryByShortcode.put(p.getShortcode(), p.getCategory()));
    }

    return new PriceCtx(
        variantBySku,
        tier,
        side,
        addon,
        ship,
        tierHistory,
        effectiveSource,
        categoryByShortcode,
        factoryBatch,
        promotionBatch,
        factoryWindows,
        promoWindows,
        alwaysPromoVariants);
  }

  /**
   * Lấy/khởi tạo accumulator ĐỢT giá KM theo (variant, apply_from). Dòng KM cũ chưa có {@code
   * apply_from} (import trước khi bật multi-đợt) gom vào ĐỢT NỀN {@link
   * PriceWindowResolver#PROMO_BASE_START} — đợt này không có cận dưới nên đơn cũ bao nhiêu ngày
   * trước vẫn ăn đúng giá KM đang chạy, tức KHÔNG đổi số của các kỳ đã đối soát.
   */
  private static FactoryPriceWindow promoWindow(
      Map<String, Map<LocalDateTime, FactoryPriceWindow>> map,
      PromoHeaders headers,
      String variantId,
      LocalDateTime applyFrom,
      UUID batchId) {
    FactoryPriceWindow w =
        map.computeIfAbsent(variantId, k -> new HashMap<>())
            .computeIfAbsent(
                promoWindowKey(headers, variantId, applyFrom, batchId), FactoryPriceWindow::new);
    if (w.batchId == null && batchId != null) {
      // Batch của ĐỢT (lần đầu thắng, như recordBatch) — để cột "phiên bản giá" chỉ đúng file KM đã
      // dùng cho đơn. Lượt nạp biên kết thúc từ header truyền batchId null nên không ghi đè.
      w.batchId = batchId;
    }
    return w;
  }

  /**
   * Khoá đợt KM của một dòng giá: {@code apply_from} của chính dòng đó (dữ liệu MỚI). Dòng KM cũ
   * chưa có mốc thì tìm về đợt của mình qua {@code (variant, batch_id)} — header và dòng giá của
   * CÙNG một lần import chung batch. Không tra được → đợt nền, không có cận dưới.
   *
   * <p>Phải kèm variantId: MỘT batch import chứa NHIỀU mốc bắt đầu khác nhau (file CTKM cũ khai
   * "Apply from" riêng theo từng dòng — batch cũ đang có 12 mốc / 12.857 header). Khoá theo batch
   * trơn thì mốc của variant sau ghi đè variant trước, dòng giá bị gán sai đợt rồi bị loại sạch.
   */
  private static LocalDateTime promoWindowKey(
      PromoHeaders headers, String variantId, LocalDateTime applyFrom, UUID batchId) {
    if (applyFrom != null) {
      return applyFrom;
    }
    LocalDateTime fromBatch =
        batchId == null ? null : headers.startByBatch().get(batchKey(variantId, batchId));
    return fromBatch != null ? fromBatch : PriceWindowResolver.PROMO_BASE_START;
  }

  /** Khoá tra đợt của dòng giá cũ: mốc bắt đầu là của RIÊNG variant trong lần import đó. */
  private static String batchKey(String variantId, UUID batchId) {
    return variantId + "|" + batchId;
  }

  /**
   * Cửa sổ KM khai ở header, theo variant: {@code [apply_from, apply_to]} (giá trị null = không
   * giới hạn đầu/cuối).
   *
   * <p>Variant của xưởng {@link #PROMO_ALWAYS_WORKSHOP_TAG} KHÔNG nạp cửa sổ mà đánh dấu vào {@code
   * alwaysPromo}: KM của xưởng đó áp cho mọi đơn, bất kể ngày trong file CTKM.
   */
  private PromoHeaders loadPromoHeaders(
      List<String> variantIds, Map<String, ProductVariant> variantBySku, Set<String> alwaysPromo) {
    if (variantIds.isEmpty()) {
      return new PromoHeaders(Map.of(), Map.of());
    }
    Set<String> alwaysPromoLocationIds =
        locationRepository.findAll().stream()
            .filter(l -> PROMO_ALWAYS_WORKSHOP_TAG.equalsIgnoreCase(l.getTag()))
            .map(Location::getId)
            .collect(Collectors.toSet());
    Map<String, String> locationByVariant =
        variantBySku.values().stream()
            .filter(v -> v.getLocationId() != null)
            .collect(
                Collectors.toMap(
                    ProductVariant::getId, ProductVariant::getLocationId, (a, b) -> a));
    PromoHeaders out = new PromoHeaders(new HashMap<>(), new HashMap<>());
    priceSheetRepository
        .findByVariantIdInAndPriceSource(variantIds, PriceSource.PROMOTION)
        .forEach(
            s -> {
              if (alwaysPromoLocationIds.contains(
                  locationByVariant.getOrDefault(s.getVariantId(), s.getLocationId()))) {
                alwaysPromo.add(s.getVariantId());
                return;
              }
              LocalDateTime from =
                  s.getApplyFrom() == null
                      ? PriceWindowResolver.PROMO_BASE_START
                      : s.getApplyFrom();
              out.endByVariant()
                  .computeIfAbsent(s.getVariantId(), k -> new HashMap<>())
                  .put(from, s.getApplyTo());
              if (s.getBatchId() != null) {
                out.startByBatch().put(batchKey(s.getVariantId(), s.getBatchId()), from);
              }
            });
    return out;
  }

  /**
   * Cửa sổ KM khai ở header, MỖI VARIANT NHIỀU ĐỢT.
   *
   * @param endByVariant variantId → (apply_from của đợt → apply_to); {@code apply_from} null của
   *     header cũ chuẩn hoá về {@link PriceWindowResolver#PROMO_BASE_START}
   * @param startByBatch {@code variantId|batch_id} → apply_from của đợt. Dòng GIÁ của đợt cũ không
   *     có {@code apply_from} nên phải tìm về đúng đợt của mình qua batch — cùng một lần import thì
   *     header và dòng giá chung batch_id. Không dùng variantId trơn được (một variant nhiều đợt),
   *     cũng không dùng batch trơn được (một batch nhiều mốc bắt đầu) — xem {@link #batchKey}.
   */
  private record PromoHeaders(
      Map<String, Map<LocalDateTime, LocalDateTime>> endByVariant,
      Map<String, LocalDateTime> startByBatch) {}

  /** Lấy/khởi tạo accumulator window giá xưởng theo (variant, apply_from). */
  private static FactoryPriceWindow factoryWindow(
      Map<String, Map<LocalDateTime, FactoryPriceWindow>> map,
      String variantId,
      LocalDateTime from) {
    return map.computeIfAbsent(variantId, k -> new HashMap<>())
        .computeIfAbsent(from, FactoryPriceWindow::new);
  }

  /** Header giá lưu LocalDateTime; gate KM cũ so ở mức NGÀY → tiện ích chuyển null-safe. */
  private static LocalDate toLocalDate(LocalDateTime dt) {
    return dt == null ? null : dt.toLocalDate();
  }

  /** Lọc payment_date theo NGÀY: cận dưới = đầu ngày {@code from} (null = không giới hạn). */
  private static LocalDateTime dayStart(LocalDate from) {
    return from == null ? null : from.atStartOfDay();
  }

  /**
   * Cận trên LOẠI TRỪ = đầu ngày kế tiếp của {@code to} → bao TRỌN ngày to (null = không giới hạn).
   */
  private static LocalDateTime nextDayStart(LocalDate to) {
    return to == null ? null : to.plusDays(1).atStartOfDay();
  }

  /**
   * Ghi nhận batch_id của 1 nguồn cho variant (lần đầu thắng — mọi dòng cùng nguồn của 1 variant
   * chung 1 batch sau soft-delete). Bỏ qua batch null (giá ghi trước khi có versioning).
   */
  private static void recordBatch(
      Map<String, UUID> factory,
      Map<String, UUID> promotion,
      String variantId,
      PriceSource source,
      UUID batchId) {
    if (batchId == null) {
      return;
    }
    if (source == PriceSource.FACTORY) {
      factory.putIfAbsent(variantId, batchId);
    } else if (source == PriceSource.PROMOTION) {
      promotion.putIfAbsent(variantId, batchId);
    }
  }

  // ----- Helpers -----

  /**
   * Đặt giá ship vào map theo khóa {@code method|zone} (pass sau ghi đè pass trước → promo đè
   * factory).
   */
  private static void putShip(
      Map<String, Map<String, BigDecimal[]>> ship, VariantShippingPrice sp) {
    ship.computeIfAbsent(sp.getVariantId(), k -> new HashMap<>())
        .put(
            sp.getMethod().name() + "|" + sp.getZone(),
            new BigDecimal[] {sp.getFirstAmount(), sp.getAddingAmount()});
  }

  /** Đặt giá addon vào map theo addon_type (pass sau ghi đè pass trước → promo đè factory). */
  private static void putAddon(Map<String, Map<String, BigDecimal[]>> addon, VariantAddonFee a) {
    addon
        .computeIfAbsent(a.getVariantId(), k -> new HashMap<>())
        .put(a.getAddonType(), new BigDecimal[] {a.getFirstAmount(), a.getAddingAmount()});
  }

  /**
   * Giữ dòng giá nếu khớp nguồn hiệu lực của variant (MERGED/PROMOTION/FACTORY — mặc định FACTORY).
   */
  private static boolean keepSource(
      String variantId, PriceSource rowSource, Map<String, PriceSource> effectiveSource) {
    return rowSource == effectiveSource.getOrDefault(variantId, PriceSource.FACTORY);
  }

  /**
   * Nguồn giá hiệu lực mỗi variant (theo dòng tier). Hiện <b>BỎ MERGED khỏi đối soát</b> để rà soát
   * base thiếu trên FACTORY: chỉ PROMOTION (variant có KM) đè FACTORY; MERGED KHÔNG được chọn →
   * variant chỉ có MERGED rơi về FACTORY (mặc định), thiếu factory → MISSING_PRICE (lộ ra để
   * check). Muốn dùng lại MERGED: thêm nhánh gán MERGED ở đây (vd khi variant chỉ có MERGED, hoặc
   * ưu tiên cao nhất).
   */
  private static Map<String, PriceSource> effectiveSourceByVariant(
      List<VariantTierPrice> tierRows) {
    Map<String, PriceSource> out = new HashMap<>();
    for (VariantTierPrice t : tierRows) {
      PriceSource source = t.getPriceSource() != null ? t.getPriceSource() : PriceSource.FACTORY;
      if (source == PriceSource.PROMOTION) {
        out.putIfAbsent(t.getVariantId(), PriceSource.PROMOTION);
      }
    }
    return out;
  }

  /**
   * Dòng giá thuộc nguồn hiệu lực của variant VÀ khác FACTORY (FACTORY đã làm nền) → dùng để đè.
   */
  private static boolean isEffectiveOverlay(
      String variantId, PriceSource rowSource, Map<String, PriceSource> effectiveSource) {
    PriceSource eff = effectiveSource.get(variantId);
    return eff != null && rowSource == eff;
  }

  /** Đếm mặt in tách 2 nhóm: front+back (ăn phí FRONT_BACK) và other (ăn phí SLEEVE). */
  private static SideCount sideCount(String sideJson) {
    int frontBack = 0;
    int other = 0;
    if (sideJson != null) {
      Matcher m = INT_FIELD.matcher(sideJson);
      while (m.find()) {
        int n = Integer.parseInt(m.group(2));
        if ("other".equalsIgnoreCase(m.group(1))) {
          other += n;
        } else {
          frontBack += n;
        }
      }
    }
    return new SideCount(frontBack, other);
  }

  private record SideCount(int frontBack, int other) {}

  /** Chuẩn hoá fee_type về khóa dùng cho phí in (FRONT_BACK/SLEEVE); null = loại khác, bỏ qua. */
  private static String sideFeeKey(String feeType) {
    if (SIDE_FEE_TYPE.equalsIgnoreCase(feeType)) {
      return SIDE_FEE_TYPE;
    }
    if (SLEEVE_FEE_TYPE.equalsIgnoreCase(feeType)) {
      return SLEEVE_FEE_TYPE;
    }
    return null;
  }

  /** State đơn (report) = "not processed" (chuẩn hoá hoa/thường + khoảng trắng thừa). */
  // Cột state(report) "not processed" — dữ liệu thực tế VIẾT SAI ("not proccesed"); chấp nhận cả
  // các
  // biến thể lặp 'c'/'s' (regex proc+es+ed) để không phụ thuộc vào lỗi chính tả của file.
  private static final Pattern NOT_PROCESSED =
      Pattern.compile("not\\s+proc+es+ed", Pattern.CASE_INSENSITIVE);

  private static boolean isNotProcessed(String status) {
    return status != null && NOT_PROCESSED.matcher(status.trim().replaceAll("\\s+", " ")).matches();
  }

  /** Dòng có refund (report điền cột refund_amount khác 0) → đối soát như seller-paid-only. */
  private static boolean hasRefund(SaleReportRecord r) {
    return r.getRefundAmount() != null && r.getRefundAmount().signum() != 0;
  }

  /**
   * Dòng CÓ thuế theo report — cờ bật/tắt DÙNG CHUNG cho VAT/IOSS và THUẾ NHẬP KHẨU.
   *
   * <p>Bình thường suy từ cột TAX của report. NGOẠI LỆ: dòng REFUND / not-processed mà report xoá
   * trắng cả base/ship/tax — không thể dùng systemTax làm cờ vì report không còn số nào, trong khi
   * mình VẪN tự tính base/ship cho dòng đó.
   *
   * <p>Trước đây chỉ VAT có ngoại lệ này còn {@link #perLineImportTax} thì không, nên đơn refund bị
   * report zero có VAT mà THIẾU thuế nhập khẩu (vd 2 đơn not-processed ship EU của xưởng Denali:
   * thiếu đúng 3.50/package). Để chung một hàm để hai khoản không lệch nhau lần nữa.
   */
  private static boolean hasReportTax(SaleReportRecord r) {
    return (hasRefund(r) && reportZeroed(r))
        || (r.getSystemTax() != null && r.getSystemTax().signum() != 0);
  }

  /** Report xoá trắng cả 3 cột tiền (base/ship/tax = 0 hoặc null) — đặc trưng của dòng refund. */
  private static boolean reportZeroed(SaleReportRecord r) {
    return nz(r.getSystemBaseCost()).signum() == 0
        && nz(r.getSystemShippingFee()).signum() == 0
        && nz(r.getSystemTax()).signum() == 0;
  }

  private static boolean hasAddon(String addonsJson, String key) {
    return addonsJson != null && addonsJson.replaceAll("\\s", "").contains("\"" + key + "\":true");
  }

  private static ShippingMethod methodOf(String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    try {
      return ShippingMethod.valueOf(raw.trim().toUpperCase(java.util.Locale.ROOT));
    } catch (IllegalArgumentException e) {
      return null;
    }
  }

  private static BigDecimal nz(BigDecimal v) {
    return v == null ? BigDecimal.ZERO : v;
  }

  private static String nzs(String s) {
    return s == null ? "" : s;
  }

  private static BigDecimal scale2(BigDecimal v) {
    return (v == null ? BigDecimal.ZERO : v).setScale(2, RoundingMode.HALF_UP);
  }

  /** Chuẩn hoá tham số lọc partner: chuỗi rỗng/blank coi như không lọc (null). */
  private static String blankToNull(String s) {
    return s == null || s.isBlank() ? null : s.trim();
  }

  /** Bối cảnh giá đã batch-load cho 1 page order + cache zone resolve theo từng call (instance). */
  private static final class PriceCtx {
    private final Map<String, ProductVariant> variantBySku;
    private final Map<String, Map<TierCode, BigDecimal>> tier;
    private final Map<String, Map<String, BigDecimal>> side;
    private final Map<String, Map<String, BigDecimal[]>> addon;
    private final Map<String, Map<String, BigDecimal[]>> shipping;
    private final Map<String, List<SellerTierHistory>> tierHistory;
    private final Map<String, PriceSource> effectiveSource;
    private final Map<String, String> categoryByShortcode;

    /**
     * variant_id → batch_id của giá XƯỞNG / KHUYẾN MÃI đang hiệu lực (để ghi vào snapshot dòng).
     */
    private final Map<String, UUID> factoryBatch;

    private final Map<String, UUID> promotionBatch;
    // Giá XƯỞNG theo CỬA SỔ THỜI GIAN (fallback khi đơn rơi NGOÀI cửa sổ KM, và là giá nền khi
    // không
    // có KM). tier/side/addon/shipping ở trên là bản "hiệu lực" (KM đè nếu có). factoryWindows:
    // variant_id → danh sách window, resolve theo payment_date (xem resolveFactoryWindow).
    // Bậc TIER_6 không có ở đây (giá bậc 6 = tier0 + TIER6_SURCHARGE). promoWindows: giá KM theo
    // ĐỢT — mỗi
    // lần import CTKM là một đợt, chọn theo payment_date (xem resolvePromoWindow).
    // alwaysPromoVariants: variant của xưởng PROMO_ALWAYS_WORKSHOP_TAG — bỏ qua cửa sổ ngày.
    private final Map<String, List<FactoryPriceWindow>> factoryWindows;
    private final Map<String, List<FactoryPriceWindow>> promoWindows;
    private final Set<String> alwaysPromoVariants;
    private final Map<String, String> zoneCache = new HashMap<>();

    // ÉP TIER cho 1 seller (what-if xem chênh lệch giá theo tier). null = tính tier theo lịch sử
    // như bình thường (mọi luồng cũ: ghi snapshot / đối soát live KHÔNG set 2 field này → hành vi
    // giữ nguyên).
    private String overrideSellerId;
    private Integer overrideTier;

    /** Discount ép theo dòng (lineKey → số tiền). Rỗng = dùng discount gốc của report. */
    private Map<String, BigDecimal> discountOverride = Map.of();

    PriceCtx(
        Map<String, ProductVariant> variantBySku,
        Map<String, Map<TierCode, BigDecimal>> tier,
        Map<String, Map<String, BigDecimal>> side,
        Map<String, Map<String, BigDecimal[]>> addon,
        Map<String, Map<String, BigDecimal[]>> shipping,
        Map<String, List<SellerTierHistory>> tierHistory,
        Map<String, PriceSource> effectiveSource,
        Map<String, String> categoryByShortcode,
        Map<String, UUID> factoryBatch,
        Map<String, UUID> promotionBatch,
        Map<String, List<FactoryPriceWindow>> factoryWindows,
        Map<String, List<FactoryPriceWindow>> promoWindows,
        Set<String> alwaysPromoVariants) {
      this.variantBySku = variantBySku;
      this.tier = tier;
      this.side = side;
      this.addon = addon;
      this.shipping = shipping;
      this.tierHistory = tierHistory;
      this.effectiveSource = effectiveSource;
      this.categoryByShortcode = categoryByShortcode;
      this.factoryBatch = factoryBatch;
      this.promotionBatch = promotionBatch;
      this.factoryWindows = factoryWindows;
      this.promoWindows = promoWindows;
      this.alwaysPromoVariants = alwaysPromoVariants;
    }

    /** Bật chế độ ép tier cho 1 seller (what-if). Chỉ preview chênh lệch giá theo tier dùng. */
    void forceTier(String sellerId, int tier) {
      this.overrideSellerId = sellerId;
      this.overrideTier = tier;
    }

    /**
     * Ép discount theo DÒNG (kế toán sửa tay trên file đơn chưa khớp). Key = {@code lineKey}. Đi
     * qua ctx thay vì sửa {@link SaleReportRecord} vì record là entity đang managed — set thẳng lên
     * nó sẽ bị dirty-check ghi đè discount GỐC của report xuống DB.
     */
    void forceDiscount(Map<String, BigDecimal> byLineKey) {
      this.discountOverride = byLineKey;
    }

    /** Discount áp cho 1 dòng: ưu tiên số kế toán đã sửa, không có thì lấy số gốc của report. */
    BigDecimal discountOf(SaleReportRecord r) {
      BigDecimal forced =
          discountOverride.get(
              lineKey(r.getOrderId(), r.getPackageId(), r.getShippingSeq(), r.getSku()));
      return forced != null ? forced : nz(r.getDiscount());
    }

    /**
     * Tier ép cho {@code sellerId} nếu đang bật chế độ what-if và khớp seller; ngược lại null (→
     * gọi resolveTier theo lịch sử như thường).
     */
    Integer forcedTierFor(String sellerId) {
      return (overrideTier != null && sellerId != null && sellerId.equals(overrideSellerId))
          ? overrideTier
          : null;
    }

    /**
     * Chọn window giá xưởng cho variant theo {@code paymentDate}: window có apply_from LỚN NHẤT mà
     * apply_from &lt;= paymentDate VÀ (apply_to NULL hoặc paymentDate &lt;= apply_to) — bao gồm 2
     * mốc. Không khớp cận dưới (paymentDate trước mọi start, vd đơn cũ trước 1/6) → window
     * apply_from NHỎ NHẤT (bản gốc) để không mất giá. Thiếu paymentDate → cũng dùng bản gốc. Không
     * có window → null.
     */
    FactoryPriceWindow resolveFactoryWindow(String variantId, LocalDateTime paymentDate) {
      return FactoryPriceWindow.resolve(
          variantId == null ? null : factoryWindows.get(variantId), paymentDate);
    }

    /**
     * Có dùng giá KM cho variant này với đơn thanh toán ngày {@code paymentDate} không? KM áp khi
     * variant CÓ giá KM VÀ tìm được ĐỢT KM phủ ngày đó — xem {@link #resolvePromoWindow}.
     */
    boolean usePromo(String variantId, LocalDateTime paymentDate) {
      if (effectiveSource.getOrDefault(variantId, PriceSource.FACTORY) != PriceSource.PROMOTION) {
        return false; // variant không có giá KM → dùng giá xưởng
      }
      return resolvePromoWindow(variantId, paymentDate) != null;
    }

    /**
     * ĐỢT giá KM áp cho {@code paymentDate}, theo 2 bước:
     *
     * <ol>
     *   <li>Chọn đợt có {@code apply_from} LỚN NHẤT mà {@code apply_from <= paymentDate} — đợt mới
     *       CHẶN đợt cũ từ đúng 00h ngày nó bắt đầu.
     *   <li>Đợt đó phải còn hiệu lực: {@code apply_to} null hoặc {@code paymentDate <= apply_to}.
     *       Hết hạn → KHÔNG có KM (về giá xưởng), KHÔNG quay lại đợt cũ hơn — muốn dùng lại giá cũ
     *       thì import thêm một đợt mới.
     * </ol>
     *
     * <p>So ở mức NGÀY, bao gồm cả hai mốc (đơn thanh toán bất kỳ giờ nào trong ngày {@code
     * apply_to} vẫn áp).
     *
     * <p>KHÁC {@link FactoryPriceWindow#resolve}: giá xưởng có nhánh "đơn cũ hơn mọi đợt thì lấy
     * đợt sớm nhất" để không mất giá; KM thì KHÔNG — đơn trước ngày bắt đầu KM phải về giá xưởng.
     * Riêng ĐỢT NỀN ({@link PriceWindowResolver#PROMO_BASE_START}: dữ liệu KM cũ chưa có mốc) coi
     * như không có cận dưới, giữ đúng hành vi trước khi bật multi-đợt.
     *
     * <p>Thiếu {@code paymentDate}: chỉ đợt không giới hạn hai đầu mới áp (như luật cũ "có giới hạn
     * ngày mà thiếu payment_date → dùng giá xưởng").
     *
     * <p>Xưởng {@link #PROMO_ALWAYS_WORKSHOP_TAG}: bỏ qua cửa sổ, luôn lấy đợt MỚI NHẤT.
     */
    FactoryPriceWindow resolvePromoWindow(String variantId, LocalDateTime paymentDate) {
      List<FactoryPriceWindow> windows = variantId == null ? null : promoWindows.get(variantId);
      if (windows == null || windows.isEmpty()) {
        return null;
      }
      if (alwaysPromoVariants.contains(variantId)) {
        return latestWindow(windows);
      }
      Map<LocalDateTime, LocalDateTime> ends = new HashMap<>();
      Map<LocalDateTime, FactoryPriceWindow> byFrom = new HashMap<>();
      for (FactoryPriceWindow w : windows) {
        ends.put(w.applyFrom, w.applyTo);
        byFrom.put(w.applyFrom, w);
      }
      LocalDateTime chosen = PriceWindowResolver.resolvePromoStart(ends, paymentDate);
      return chosen == null ? null : byFrom.get(chosen);
    }

    /** Đợt KM mới nhất — chỉ dùng cho xưởng bỏ qua cửa sổ ngày. */
    private static FactoryPriceWindow latestWindow(List<FactoryPriceWindow> windows) {
      FactoryPriceWindow latest = null;
      for (FactoryPriceWindow w : windows) {
        if (latest == null || w.applyFrom.isAfter(latest.applyFrom)) {
          latest = w;
        }
      }
      return latest;
    }

    UUID factoryBatchOf(String variantId, LocalDateTime paymentDate) {
      if (variantId == null) {
        return null;
      }
      FactoryPriceWindow w = resolveFactoryWindow(variantId, paymentDate);
      if (w != null && w.batchId != null) {
        return w.batchId; // batch của window đã dùng theo payment_date
      }
      return factoryBatch.get(variantId); // fallback: batch xưởng đầu tiên của variant
    }

    /**
     * Batch KM để HIỂN THỊ cột "phiên bản giá": batch của ĐỢT đã dùng theo payment_date — phải
     * giống cách {@link #factoryBatchOf} làm. Đọc map phẳng thì variant nhiều đợt sẽ khoe file của
     * đợt nạp trước (thường là file CTKM cũ) trong khi tiền lại tính theo đợt mới, người đối soát
     * lần theo file đó sẽ không tìm ra con số.
     *
     * <p>KHÔNG đợt nào phủ ngày (KM hết hạn / chưa bắt đầu) → {@code null}: dòng đó ăn giá xưởng,
     * hiện file CTKM là chỉ sai. Khác {@link #factoryBatchOf} ở chỗ đó — giá xưởng luôn có bản nền
     * để lùi về, còn KM không áp thì không có gì để khoe. Trước đây rơi thẳng xuống map phẳng nên
     * mọi variant TỪNG có KM đều đính kèm file CTKM, kể cả đơn tính theo giá xưởng.
     */
    UUID promotionBatchOf(String variantId, LocalDateTime paymentDate) {
      if (variantId == null) {
        return null;
      }
      FactoryPriceWindow w = resolvePromoWindow(variantId, paymentDate);
      if (w == null) {
        return null; // KM không áp cho mốc này (xem usePromo — cùng một phép resolve)
      }
      // Đợt có áp nhưng thiếu batch_id = giá KM ghi trước khi có versioning → map phẳng.
      return w.batchId != null ? w.batchId : promotionBatch.get(variantId);
    }

    boolean isOrderWithLabel(String shortcode) {
      if (shortcode == null) {
        return false;
      }
      String cat = categoryByShortcode.get(shortcode);
      return cat != null && cat.equalsIgnoreCase("Order with Label");
    }

    /**
     * Nguồn giá hiệu lực của variant cho đơn nhận ngày {@code accepted} (gate cửa sổ KM) — resolve
     * zone đúng bộ.
     */
    PriceSource sourceOf(String variantId, LocalDateTime accepted) {
      return usePromo(variantId, accepted)
          ? effectiveSource.getOrDefault(variantId, PriceSource.FACTORY)
          : PriceSource.FACTORY;
    }

    /**
     * Tra variant ƯU TIÊN BURGER_SKU (mã người mua đặt — căn cứ tính doanh thu/giá seller bị tính),
     * fallback FF_SKU khi burger SKU không có trong catalog. Burger SKU ≠ FF SKU (vd US burger
     * fulfill ở EU) → giá khác nhau; đối soát doanh thu phải theo burger SKU để khớp report (B1
     * dùng BG SKU).
     */
    ProductVariant variantOf(String sku, String ffSku, String locationId) {
      String loc = locationId != null ? locationId : "";
      if (sku != null) {
        ProductVariant v = variantBySku.get(sku + "|" + loc);
        if (v != null) {
          return v;
        }
        v = variantBySku.get(sku);
        if (v != null) {
          return v;
        }
      }
      if (ffSku != null) {
        ProductVariant v = variantBySku.get(ffSku + "|" + loc);
        if (v != null) {
          return v;
        }
        v = variantBySku.get(ffSku);
        if (v != null) {
          return v;
        }
      }
      return null;
    }

    /**
     * Giá theo bậc. KHÔNG bao giờ được gọi với {@link TierCode#TIER_6}: bậc 6 định giá bằng tier0 +
     * {@link #TIER6_SURCHARGE} nên bảng giá bậc 6 không tham gia đối soát — xem {@code
     * computeLine}.
     */
    BigDecimal tierPrice(String variantId, TierCode tierCode, LocalDateTime accepted) {
      if (usePromo(variantId, accepted)) {
        // Giá tier lọc CỨNG theo nguồn KM → đọc đúng ĐỢT phủ ngày thanh toán, không lấy map phẳng
        // (map phẳng chỉ giữ được một đợt nên nhiều đợt sẽ đọc trộn).
        FactoryPriceWindow pw = resolvePromoWindow(variantId, accepted);
        Map<TierCode, BigDecimal> m =
            pw != null && !pw.tier.isEmpty() ? pw.tier : tier.get(variantId);
        if (m == null) {
          return null;
        }
        BigDecimal p = m.get(tierCode);
        return p != null ? p : m.get(TierCode.STARTER);
      }
      // GIÁ XƯỞNG theo window. Bậc 6 không có giá riêng thì fallback STARTER của window (giữ đúng
      // hành vi cũ khi tierFactory không có TIER_6).
      FactoryPriceWindow w = resolveFactoryWindow(variantId, accepted);
      if (w == null) {
        Map<TierCode, BigDecimal> m = tier.get(variantId);
        if (m != null) {
          BigDecimal p = m.get(tierCode);
          return p != null ? p : m.get(TierCode.STARTER);
        }
        return null;
      }
      BigDecimal p = w.tier.get(tierCode);
      return p != null ? p : w.tier.get(TierCode.STARTER);
    }

    BigDecimal sideFee(String variantId, String feeType, LocalDateTime accepted) {
      if (usePromo(variantId, accepted)) {
        FactoryPriceWindow pw = resolvePromoWindow(variantId, accepted);
        Map<String, BigDecimal> byType =
            pw != null && !pw.side.isEmpty() ? pw.side : side.get(variantId);
        return byType == null ? null : byType.get(feeType);
      }
      FactoryPriceWindow w = resolveFactoryWindow(variantId, accepted);
      if (w == null) {
        Map<String, BigDecimal> byType = side.get(variantId);
        return byType == null ? null : byType.get(feeType);
      }
      return w.side.get(feeType);
    }

    BigDecimal[] addon(String variantId, String type, LocalDateTime accepted) {
      if (usePromo(variantId, accepted)) {
        // Addon: KM ĐÈ theo từng addon_type, addon KM không khai thì dùng NỀN của giá xưởng (vd
        // PROACTIVE_TRACKING chỉ có ở FACTORY) — giữ đúng luật cũ, chỉ thay "map phẳng" bằng "đợt".
        FactoryPriceWindow pw = resolvePromoWindow(variantId, accepted);
        BigDecimal[] promo = pw == null ? null : pw.addon.get(type);
        if (promo != null) {
          return promo;
        }
        FactoryPriceWindow base = resolveFactoryWindow(variantId, accepted);
        BigDecimal[] fromBase = base == null ? null : base.addon.get(type);
        if (fromBase != null) {
          return fromBase;
        }
        Map<String, BigDecimal[]> m = addon.get(variantId);
        return m == null ? null : m.get(type);
      }
      FactoryPriceWindow w = resolveFactoryWindow(variantId, accepted);
      if (w == null) {
        Map<String, BigDecimal[]> m = addon.get(variantId);
        return m == null ? null : m.get(type);
      }
      return w.addon.get(type);
    }

    BigDecimal[] shipping(
        String variantId, ShippingMethod method, String zone, LocalDateTime accepted) {
      String key = method.name() + "|" + zone;
      if (usePromo(variantId, accepted)) {
        // Ship: KM ĐÈ theo từng (method|zone), zone KM không khai (vd WW catch-all) dùng NỀN của
        // giá
        // xưởng — giữ đúng luật cũ, chỉ thay "map phẳng" bằng "đợt".
        FactoryPriceWindow pw = resolvePromoWindow(variantId, accepted);
        BigDecimal[] promo = pw == null ? null : pw.ship.get(key);
        if (promo != null) {
          return promo;
        }
        FactoryPriceWindow base = resolveFactoryWindow(variantId, accepted);
        BigDecimal[] fromBase = base == null ? null : base.ship.get(key);
        if (fromBase != null) {
          return fromBase;
        }
        Map<String, BigDecimal[]> m = shipping.get(variantId);
        return m == null ? null : m.get(key);
      }
      FactoryPriceWindow w = resolveFactoryWindow(variantId, accepted);
      if (w == null) {
        Map<String, BigDecimal[]> m = shipping.get(variantId);
        return m == null ? null : m.get(key);
      }
      return w.ship.get(key);
    }

    String zone(
        ShippingZoneResolver resolver,
        String locationId,
        String country,
        String state,
        PriceSource source) {
      String key = source + "|" + locationId + "|" + country + "|" + state;
      return zoneCache.computeIfAbsent(
          key, k -> resolver.resolve(locationId, country, state, source));
    }
  }

  /** Kết quả tính 1 line. */
  private record LineCalc(
      boolean priced,
      BigDecimal tierPrice,
      BigDecimal printFee,
      BigDecimal priorityFee,
      BigDecimal scanFee,
      BigDecimal baseLine,
      BigDecimal tierDiffT6T0,
      String note) {

    static LineCalc missing(String note) {
      return new LineCalc(false, null, null, null, null, null, null, note);
    }

    LineReconResponse toResponse(
        SaleReportRecord r,
        BigDecimal shipSelf,
        BigDecimal scanSelf,
        BigDecimal taxSelf,
        BigDecimal taxSurchargeSelf,
        UUID factoryBatchId,
        UUID promotionBatchId) {
      // scanSelf = scan đã dedup theo product (truyền từ ngoài), KHÔNG dùng field scanFee per-line.
      // lineTotal = base + ship + tax (KHÔNG gồm scan) để khớp seller_paid (= buyer_cost + ship +
      // tax); "buyer paid" (FE) = lineTotal + scan.
      BigDecimal lineTotal = priced ? nz(baseLine).add(nz(shipSelf)).add(nz(taxSelf)) : null;
      // Phần phí in của dòng = print/đơn vị × qty (printFee đang per-unit; baseLine đã ×qty).
      int q = r.getQty() == null ? 1 : r.getQty();
      BigDecimal printSelf = priced ? nz(printFee).multiply(BigDecimal.valueOf(q)) : null;
      return new LineReconResponse(
          r.getOrderId(),
          r.getPackageId(),
          r.getShippingSeq(),
          r.getSku(),
          r.getFfSku(),
          r.getQty(),
          tierPrice,
          printFee,
          priorityFee,
          priced ? scanSelf : null,
          priced ? shipSelf : null,
          baseLine,
          printSelf,
          priced ? taxSelf : null,
          lineTotal,
          priced,
          note,
          factoryBatchId,
          promotionBatchId,
          // File/ngày batch chỉ resolve ở luồng ĐÃ LƯU (storedLineResults); luồng tính trực tiếp để
          // null.
          null,
          null,
          null,
          null,
          false,
          scale2(tierDiffT6T0),
          // Luồng tính trực tiếp: chưa qua sửa tay → tất cả false.
          false,
          false,
          false,
          false,
          priced ? scale2(taxSurchargeSelf) : null,
          null,
          false); // discount gắn sau bằng withDiscount (tránh vượt ngưỡng tham số §1.9)
    }
  }

  @Override
  @Transactional(readOnly = true)
  public List<SellerSummaryResponse> storedSellerSummaries(
      UUID jobId, LocalDate from, LocalDate to) {
    // payment_date là LocalDateTime → from = đầu ngày, to = đầu ngày kế tiếp (mốc loại trừ).
    LocalDateTime fromDt = from == null ? null : from.atStartOfDay();
    LocalDateTime toDt = to == null ? null : to.plusDays(1).atStartOfDay();
    Map<String, String> notes =
        sellerNoteRepository.findByJobId(jobId).stream()
            .collect(
                Collectors.toMap(
                    SellerSummaryNote::getSellerId,
                    n -> n.getNote() == null ? "" : n.getNote(),
                    (a, b) -> a));
    // Lệch T6−T0 ở cấp dòng → gom theo seller cùng bộ lọc payment_date, ghép theo seller_id.
    Map<String, BigDecimal> tierDiffs =
        lineResultRepository.findSellerTierDiffT6T0(jobId, fromDt, toDt).stream()
            .filter(p -> p.getSellerId() != null)
            .collect(
                Collectors.toMap(
                    OrderReconciliationLineResultRepository.SellerTierDiffProjection::getSellerId,
                    p -> nz(p.getTierDiffT6T0()),
                    (a, b) -> a));
    // Không nạp giá theo ngày ở báo cáo Seller (tránh thêm 1 query aggregate mỗi lần load). Cột
    // ngày
    // sẽ dùng ở TAB báo cáo theo ngày riêng — gọi findSellerDailySelf khi làm tab đó.
    Map<String, String> sellerEmails =
        recordRepository.findSellerEmailsByJobId(jobId).stream()
            .filter(arr -> arr[0] != null && arr[1] != null)
            .collect(Collectors.toMap(arr -> (String) arr[0], arr -> (String) arr[1], (a, b) -> a));

    List<OrderReconciliationResultRepository.SellerSummaryProjection> list =
        resultRepository.findSellerSummaries(jobId, fromDt, toDt);
    return list.stream()
        .map(
            p ->
                new SellerSummaryResponse(
                    p.getSellerId(),
                    sellerEmails.getOrDefault(p.getSellerId(), ""),
                    scale2(p.getBuyerPaidSelf()),
                    scale2(p.getSellerPaidSystem()),
                    scale2(p.getBuyerPaidActual()),
                    scale2(tierDiffs.getOrDefault(p.getSellerId(), BigDecimal.ZERO)),
                    notes.getOrDefault(p.getSellerId(), ""),
                    Map.of()))
        .toList();
  }

  @Override
  @Transactional
  public void saveSellerNote(UUID jobId, String sellerId, String note) {
    String trimmed = note == null ? null : note.strip();
    SellerSummaryNote entity =
        sellerNoteRepository
            .findByJobIdAndSellerId(jobId, sellerId)
            .orElseGet(() -> SellerSummaryNote.builder().jobId(jobId).sellerId(sellerId).build());
    entity.setNote(trimmed);
    sellerNoteRepository.save(entity);
  }

  @Override
  @Transactional(readOnly = true)
  public PaymentDateRange paymentDateRange(UUID jobId) {
    // Gom từ các payment_date distinct đã có sẵn query (tránh thêm query mới) rồi lấy min/max theo
    // NGÀY. Job chưa có order nào có payment_date → min/max null (caller fallback tên file khác).
    List<LocalDate> days =
        resultRepository.findDistinctPaymentDates(jobId).stream()
            .map(LocalDateTime::toLocalDate)
            .toList();
    LocalDate min = days.stream().min(Comparator.naturalOrder()).orElse(null);
    LocalDate max = days.stream().max(Comparator.naturalOrder()).orElse(null);
    return new PaymentDateRange(min, max);
  }

  @Override
  @Transactional(readOnly = true)
  public byte[] exportSellerSummariesCsv(UUID jobId, LocalDate from, LocalDate to) {
    List<SellerSummaryResponse> list = storedSellerSummaries(jobId, from, to);
    // Không có seller nào khớp (vd lọc ngày không có đơn) → trả RỖNG để FE báo + KHÔNG tải file chỉ
    // có header.
    if (list.isEmpty()) {
      return new byte[0];
    }
    StringWriter sw = new StringWriter();
    sw.write('﻿'); // BOM UTF-8
    CSVFormat fmt =
        CSVFormat.DEFAULT
            .builder()
            .setHeader(
                "Mã seller",
                "Mail seller",
                "Tự tính",
                "CMS",
                "Thực tế",
                "CL Thực tế - Tự tính",
                "CL Tự tính - CMS",
                "Lệch T6 - T0",
                "Ghi chú")
            .build();
    try (CSVPrinter csv = new CSVPrinter(sw, fmt)) {
      BigDecimal totalSelf = BigDecimal.ZERO;
      BigDecimal totalCms = BigDecimal.ZERO;
      BigDecimal totalActual = BigDecimal.ZERO;
      BigDecimal totalTierDiff = BigDecimal.ZERO;

      for (SellerSummaryResponse s : list) {
        totalSelf = totalSelf.add(nz(s.buyerPaidSelf()));
        totalCms = totalCms.add(nz(s.sellerPaidSystem()));
        totalActual = totalActual.add(nz(s.buyerPaidActual()));
        totalTierDiff = totalTierDiff.add(nz(s.tierDiffT6T0()));
      }

      csv.printRecord(
          "TỔNG CỘNG",
          "",
          scale2(totalSelf),
          scale2(totalCms),
          scale2(totalActual),
          scale2(totalActual.subtract(totalSelf)),
          scale2(totalSelf.subtract(totalCms)),
          scale2(totalTierDiff),
          "");

      for (SellerSummaryResponse s : list) {
        BigDecimal self = nz(s.buyerPaidSelf());
        BigDecimal cms = nz(s.sellerPaidSystem());
        BigDecimal actual = nz(s.buyerPaidActual());
        csv.printRecord(
            s.sellerId() == null ? "" : s.sellerId(),
            s.sellerEmail() == null ? "" : s.sellerEmail(),
            scale2(self),
            scale2(cms),
            scale2(actual),
            scale2(actual.subtract(self)),
            scale2(self.subtract(cms)),
            scale2(nz(s.tierDiffT6T0())),
            s.note() == null ? "" : s.note());
      }
    } catch (IOException e) {
      throw new IllegalStateException("Không tạo được CSV báo cáo Seller cho job " + jobId, e);
    }
    return sw.toString().getBytes(StandardCharsets.UTF_8);
  }

  /**
   * refund_date nằm trong [from, to] (theo NGÀY); from/to null = không giới hạn; date null → loại
   * khi có lọc.
   */
  private static boolean refundInRange(LocalDate date, LocalDate from, LocalDate to) {
    if (from == null && to == null) {
      return true;
    }
    if (date == null) {
      return false;
    }
    return (from == null || !date.isBefore(from)) && (to == null || !date.isAfter(to));
  }

  @Override
  @Transactional(readOnly = true)
  public List<FactorySummaryResponse> getFactorySummaries(
      UUID jobId, LocalDate from, LocalDate to) {
    // payment_date là LocalDateTime → from = đầu ngày, to = đầu ngày kế tiếp (mốc loại trừ). Giống
    // báo cáo Seller.
    LocalDateTime fromDt = from == null ? null : from.atStartOfDay();
    LocalDateTime toDt = to == null ? null : to.plusDays(1).atStartOfDay();
    List<OrderReconciliationResultRepository.PartnerRevenueProjection> revenues =
        resultRepository.findPartnerRevenues(jobId, fromDt, toDt);
    List<OrderReconciliationLineResultRepository.PartnerQuantityProjection> quantities =
        lineResultRepository.findPartnerQuantities(jobId, fromDt, toDt);

    // Gộp xưởng theo TAG (dùng chung resolver với Check detail): TSC+TSC TTS→TSC, tag Grand→
    // MadEngine (gom mọi MadEngine Ens/Maradona/...). Nhiều partner thô → cùng 1 sup sẽ tự cộng
    // dồn.
    FactorySupResolver.Resolver sup = factorySupResolver.snapshot();

    Map<String, BigDecimal> revenueMap = new HashMap<>();
    for (OrderReconciliationResultRepository.PartnerRevenueProjection r : revenues) {
      String partner = r.getPartnerName() == null ? "" : sup.resolve(r.getPartnerName());
      BigDecimal rev = r.getTotalRevenue() == null ? BigDecimal.ZERO : r.getTotalRevenue();
      revenueMap.put(partner, revenueMap.getOrDefault(partner, BigDecimal.ZERO).add(rev));
    }

    Map<String, Integer> quantityMap = new HashMap<>();
    for (OrderReconciliationLineResultRepository.PartnerQuantityProjection q : quantities) {
      String partner = q.getPartnerName() == null ? "" : sup.resolve(q.getPartnerName());
      Long qtyVal = q.getTotalQuantity();
      int qty = qtyVal == null ? 0 : qtyVal.intValue();
      quantityMap.put(partner, quantityMap.getOrDefault(partner, 0) + qty);
    }

    // Refund (từ file refund đã import theo job): gom Σ quantity + Σ amount theo sup. Chỉ tính dòng
    // có refund_date THUỘC ĐÚNG TẬP NGÀY report thực có (payment_date của job quy về ngày) — tránh
    // cộng dư refund của ngày report không có đơn — GIAO thêm với khoảng lọc [from, to] người dùng.
    java.util.Set<LocalDate> reportDays = new java.util.HashSet<>();
    for (LocalDateTime pd : resultRepository.findDistinctPaymentDates(jobId)) {
      reportDays.add(pd.toLocalDate());
    }
    Map<String, BigDecimal> refundQtyMap = new HashMap<>();
    Map<String, BigDecimal> refundAmtMap = new HashMap<>();
    for (RefundRecord rf : refundRecordRepository.findByJobId(jobId)) {
      LocalDate rfDate = rf.getRefundDate();
      if (rfDate == null || !reportDays.contains(rfDate) || !refundInRange(rfDate, from, to)) {
        continue;
      }
      String partner = rf.getPartnerName() == null ? "" : sup.resolve(rf.getPartnerName());
      refundQtyMap.merge(partner, nz(rf.getQuantity()), BigDecimal::add);
      refundAmtMap.merge(partner, nz(rf.getAmount()), BigDecimal::add);
    }

    java.util.Set<String> partners = new java.util.HashSet<>();
    partners.addAll(revenueMap.keySet());
    partners.addAll(quantityMap.keySet());
    partners.addAll(refundQtyMap.keySet());

    List<FactorySummaryResponse> summaries = new ArrayList<>();
    for (String partner : partners) {
      BigDecimal rev = revenueMap.getOrDefault(partner, BigDecimal.ZERO);
      Integer qty = quantityMap.getOrDefault(partner, 0);
      BigDecimal refundQty = refundQtyMap.getOrDefault(partner, BigDecimal.ZERO);
      BigDecimal refundAmt = refundAmtMap.getOrDefault(partner, BigDecimal.ZERO);
      summaries.add(
          new FactorySummaryResponse(
              partner.isEmpty() ? null : partner,
              qty,
              scale2(rev),
              scale2(refundQty),
              scale2(refundAmt)));
    }

    summaries.sort(
        Comparator.comparing(
            FactorySummaryResponse::partnerName,
            Comparator.nullsLast(String::compareToIgnoreCase)));
    return summaries;
  }

  @Override
  @Transactional(readOnly = true)
  public List<SellerDailySummaryResponse> storedSellerDailySummaries(
      UUID jobId, LocalDate from, LocalDate to) {
    LocalDateTime fromDt = from == null ? null : from.atStartOfDay();
    LocalDateTime toDt = to == null ? null : to.plusDays(1).atStartOfDay();
    Map<String, String> notes =
        sellerNoteRepository.findByJobId(jobId).stream()
            .collect(
                Collectors.toMap(
                    SellerSummaryNote::getSellerId,
                    n -> n.getNote() == null ? "" : n.getNote(),
                    (a, b) -> a));
    return resultRepository.findSellerDailySummaries(jobId, fromDt, toDt).stream()
        .map(
            p -> {
              String sId = p.getSellerId();
              String note = notes.getOrDefault(sId, "");
              return new SellerDailySummaryResponse(
                  p.getDay(),
                  sId,
                  scale2(p.getBuyerPaidSelf()),
                  scale2(p.getBuyerPaidActual()),
                  scale2(p.getDiff()),
                  note);
            })
        .toList();
  }

  @Override
  @Transactional(readOnly = true)
  public byte[] exportSellerDailySummariesExcel(UUID jobId, LocalDate from, LocalDate to) {
    List<SellerDailySummaryResponse> rows = storedSellerDailySummaries(jobId, from, to);

    try (var wb = new XSSFWorkbook();
        var bos = new java.io.ByteArrayOutputStream()) {
      var sheet = wb.createSheet("Seller theo ngày");

      // ----- Styles -----
      Font headerFont = wb.createFont();
      headerFont.setBold(true);
      headerFont.setFontHeightInPoints((short) 10);

      CellStyle headerStyle = wb.createCellStyle();
      headerStyle.setFont(headerFont);
      headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
      headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
      headerStyle.setBorderBottom(BorderStyle.THIN);
      headerStyle.setBorderRight(BorderStyle.THIN);

      CellStyle totalStyle = wb.createCellStyle();
      totalStyle.setFont(headerFont);
      totalStyle.setFillForegroundColor(IndexedColors.LIGHT_YELLOW.getIndex());
      totalStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
      totalStyle.setBorderBottom(BorderStyle.THIN);
      totalStyle.setBorderRight(BorderStyle.THIN);

      CellStyle totalNumStyle = wb.createCellStyle();
      totalNumStyle.cloneStyleFrom(totalStyle);
      totalNumStyle.setAlignment(HorizontalAlignment.RIGHT);
      totalNumStyle.setDataFormat(wb.createDataFormat().getFormat("#,##0.00"));

      CellStyle numStyle = wb.createCellStyle();
      numStyle.setAlignment(HorizontalAlignment.RIGHT);
      numStyle.setDataFormat(wb.createDataFormat().getFormat("#,##0.00"));
      numStyle.setBorderBottom(BorderStyle.THIN);
      numStyle.setBorderRight(BorderStyle.THIN);

      CellStyle textStyle = wb.createCellStyle();
      textStyle.setBorderBottom(BorderStyle.THIN);
      textStyle.setBorderRight(BorderStyle.THIN);

      Font redFont = wb.createFont();
      redFont.setColor(IndexedColors.RED.getIndex());
      redFont.setBold(true);
      redFont.setFontHeightInPoints((short) 10);
      CellStyle redNumStyle = wb.createCellStyle();
      redNumStyle.cloneStyleFrom(numStyle);
      redNumStyle.setFont(redFont);

      // ----- Header row -----
      int rowIdx = 0;
      var hRow = sheet.createRow(rowIdx++);
      String[] headers = {"Seller", "Ngày", "Tự tính", "Chênh lệch", "Ghi chú"};
      for (int i = 0; i < headers.length; i++) {
        var c = hRow.createCell(i);
        c.setCellValue(headers[i]);
        c.setCellStyle(headerStyle);
      }

      // ----- Total row -----
      BigDecimal totalSelf = BigDecimal.ZERO;
      BigDecimal totalDiff = BigDecimal.ZERO;
      for (var r : rows) {
        totalSelf = totalSelf.add(r.buyerPaidSelf() != null ? r.buyerPaidSelf() : BigDecimal.ZERO);
        totalDiff = totalDiff.add(r.diff() != null ? r.diff() : BigDecimal.ZERO);
      }
      var tRow = sheet.createRow(rowIdx++);
      var tc0 = tRow.createCell(0);
      tc0.setCellValue("TỔNG CỘNG");
      tc0.setCellStyle(totalStyle);
      var tc1 = tRow.createCell(1);
      tc1.setCellValue("Total");
      tc1.setCellStyle(totalStyle);
      var tc2 = tRow.createCell(2);
      tc2.setCellValue(totalSelf.doubleValue());
      tc2.setCellStyle(totalNumStyle);
      var tc3 = tRow.createCell(3);
      tc3.setCellValue(totalDiff.doubleValue());
      tc3.setCellStyle(totalNumStyle);
      var tc4 = tRow.createCell(4);
      tc4.setCellStyle(totalStyle);

      // ----- Data rows grouped by seller -----
      // Gom nhóm theo sellerId để merge ô Seller và Ghi chú.
      List<List<SellerDailySummaryResponse>> groups = new ArrayList<>();
      List<SellerDailySummaryResponse> current = null;
      String prevSeller = null;
      for (var r : rows) {
        String sId = r.sellerId() != null ? r.sellerId() : "";
        if (!sId.equals(prevSeller)) {
          current = new ArrayList<>();
          groups.add(current);
          prevSeller = sId;
        }
        current.add(r);
      }

      DateTimeFormatter dayFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy");

      for (var group : groups) {
        int startRow = rowIdx;
        for (int i = 0; i < group.size(); i++) {
          var r = group.get(i);
          var dRow = sheet.createRow(rowIdx);

          // Seller column
          var cSeller = dRow.createCell(0);
          if (i == 0) {
            cSeller.setCellValue(r.sellerId() != null ? r.sellerId() : "");
          }
          cSeller.setCellStyle(textStyle);

          // Day column
          var cDay = dRow.createCell(1);
          cDay.setCellValue(r.day() != null ? r.day().format(dayFmt) : "");
          cDay.setCellStyle(textStyle);

          // Self column
          var cSelf = dRow.createCell(2);
          if (r.buyerPaidSelf() != null) {
            cSelf.setCellValue(r.buyerPaidSelf().doubleValue());
          }
          cSelf.setCellStyle(numStyle);

          // Diff column
          var cDiff = dRow.createCell(3);
          if (r.diff() != null) {
            cDiff.setCellValue(r.diff().doubleValue());
          }
          boolean isNonZero =
              r.diff() != null && r.diff().abs().compareTo(new BigDecimal("0.005")) >= 0;
          cDiff.setCellStyle(isNonZero ? redNumStyle : numStyle);

          // Note column
          var cNote = dRow.createCell(4);
          if (i == 0) {
            cNote.setCellValue(r.note() != null ? r.note() : "");
          }
          cNote.setCellStyle(textStyle);

          rowIdx++;
        }

        // Merge ô Seller và Ghi chú nếu group > 1 dòng
        if (group.size() > 1) {
          sheet.addMergedRegion(new CellRangeAddress(startRow, rowIdx - 1, 0, 0));
          sheet.addMergedRegion(new CellRangeAddress(startRow, rowIdx - 1, 4, 4));
        }
      }

      // Auto-size
      for (int i = 0; i < 5; i++) {
        sheet.autoSizeColumn(i);
      }

      wb.write(bos);
      return bos.toByteArray();
    } catch (IOException e) {
      throw new UncheckedIOException("Lỗi tạo file Excel báo cáo Seller theo ngày", e);
    }
  }
}

package com.leadsgen.accounting.pricing.supplier.ship;

import com.leadsgen.accounting.pricing.ImportWindow;
import com.leadsgen.accounting.pricing.PriceWindowResolver;
import com.leadsgen.accounting.pricing.supplier.ship.domain.SupplierShipImportJob;
import com.leadsgen.accounting.pricing.supplier.ship.domain.SupplierShipWeightPrice;
import com.leadsgen.accounting.pricing.supplier.ship.dto.ShipImportJobPageResponse;
import com.leadsgen.accounting.pricing.supplier.ship.dto.ShipImportJobResponse;
import com.leadsgen.accounting.pricing.supplier.ship.dto.ShipWeightImportResponse;
import com.leadsgen.accounting.pricing.supplier.ship.dto.ShipWeightRowResponse;
import com.leadsgen.accounting.pricing.supplier.ship.dto.ShipWeightTableResponse;
import com.leadsgen.accounting.pricing.supplier.ship.dto.ShipWeightWorkshopResponse;
import com.leadsgen.accounting.pricing.supplier.ship.parse.ParsedShipWeightRow;
import com.leadsgen.accounting.pricing.supplier.ship.parse.SupplierShipWeightParser;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lưu + đọc giá ship trả sup theo bậc cân.
 *
 * <p>Chạy ĐỒNG BỘ (không job async như bảng giá trả sup): file chỉ vài chục dòng nước × ~11 bậc =
 * vài trăm bản ghi, chờ ngay trong request vẫn nhanh, đổi lại người import thấy lỗi tức thì.
 */
@Service
@RequiredArgsConstructor
public class SupplierShipWeightServiceImpl implements SupplierShipWeightService {

  private static final Logger log = LoggerFactory.getLogger(SupplierShipWeightServiceImpl.class);
  private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

  /** Biên lọc ngày khi người dùng không chọn — đủ rộng để không cắt mất job nào. */
  private static final LocalDate MIN_DATE = LocalDate.of(2000, 1, 1);

  private static final LocalDate MAX_DATE = LocalDate.of(2100, 1, 1);

  private final SupplierShipWeightParser parser;
  private final SupplierShipWeightPriceRepository repository;
  private final SupplierShipImportJobRepository jobRepository;

  @Override
  @Transactional
  public ShipWeightImportResponse importSheet(
      byte[] content, String sourceFile, String workshopKey, ImportWindow window) {
    String workshop = workshopKey == null ? "" : workshopKey.trim();
    if (workshop.isEmpty()) {
      throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Phải chọn xưởng cho bảng giá ship.");
    }
    List<ParsedShipWeightRow> rows;
    try (Reader reader =
        new InputStreamReader(new ByteArrayInputStream(content), StandardCharsets.UTF_8)) {
      rows = parser.parse(reader);
    } catch (java.io.IOException e) {
      throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Không đọc được file giá ship.");
    }

    // Re-import cùng đợt = THAY dữ liệu đợt đó: tắt bản cũ trước khi ghi để không đụng unique
    // (1 bản active / khoá). Đợt khác của xưởng và xưởng khác không bị ảnh hưởng.
    int deactivated = repository.deactivateWindow(workshop, window.applyFrom());
    UUID batchId = UUID.randomUUID();
    List<SupplierShipWeightPrice> toSave = new ArrayList<>();
    // Dòng trùng khoá trong CÙNG file (file Rocky lặp Luxembourg 2 lần): bản SAU thắng, ghi log để
    // người import biết mà sửa file nếu 2 dòng khác giá.
    Map<String, SupplierShipWeightPrice> byKey = new LinkedHashMap<>();
    for (ParsedShipWeightRow row : rows) {
      row.prices()
          .forEach(
              (cap, price) -> {
                String key = row.destCountry() + "|" + row.productGroup() + "|" + cap;
                SupplierShipWeightPrice prev = byKey.get(key);
                if (prev != null && prev.getPrice().compareTo(price) != 0) {
                  log.warn(
                      "Giá ship theo cân trùng khoá {} trong cùng file ({} → {}), lấy giá sau.",
                      key,
                      prev.getPrice(),
                      price);
                }
                byKey.put(key, entity(row, cap, price, workshop, sourceFile, window, batchId));
              });
    }
    toSave.addAll(byKey.values());
    repository.saveAll(toSave);
    jobRepository.save(
        SupplierShipImportJob.builder()
            .id(batchId)
            .workshopKey(workshop)
            .sourceFile(sourceFile)
            .applyFrom(window.applyFrom())
            .applyTo(window.applyTo())
            .countryRows(rows.size())
            .priceRows(toSave.size())
            .replacedRows(deactivated)
            .build());
    log.info(
        "Import giá ship theo cân xưởng {} ({}): {} dòng nước, {} bậc giá, tắt {} bản cũ.",
        workshop,
        sourceFile,
        rows.size(),
        toSave.size(),
        deactivated);
    return new ShipWeightImportResponse(
        batchId,
        workshop,
        sourceFile,
        window.applyFrom(),
        window.applyTo(),
        rows.size(),
        toSave.size(),
        deactivated);
  }

  private static SupplierShipWeightPrice entity(
      ParsedShipWeightRow row,
      Integer cap,
      BigDecimal price,
      String workshop,
      String sourceFile,
      ImportWindow window,
      UUID batchId) {
    return SupplierShipWeightPrice.builder()
        .workshopKey(workshop)
        .destCountry(row.destCountry())
        .countryLabel(emptyToNull(row.countryLabel()))
        .productGroup(row.productGroup())
        .productLabel(emptyToNull(row.productLabel()))
        .weightGMax(cap)
        .price(price)
        .applyFrom(window.applyFrom())
        .applyTo(window.applyTo())
        .sourceFile(sourceFile)
        .batchId(batchId)
        .build();
  }

  @Override
  @Transactional(readOnly = true)
  public List<ShipWeightWorkshopResponse> listWorkshops() {
    List<ShipWeightWorkshopResponse> out = new ArrayList<>();
    for (String workshop : repository.findWorkshopKeys()) {
      Map<LocalDateTime, LocalDateTime> windows = windowsOf(workshop);
      LocalDateTime latest = windows.keySet().stream().max(LocalDateTime::compareTo).orElse(null);
      out.add(new ShipWeightWorkshopResponse(workshop, windows.size(), latest));
    }
    return out;
  }

  @Override
  @Transactional(readOnly = true)
  public ShipWeightTableResponse getTable(String workshopKey, LocalDate date) {
    String workshop = workshopKey == null ? "" : workshopKey.trim();
    if (workshop.isEmpty()) {
      return ShipWeightTableResponse.empty(workshop);
    }
    Map<LocalDateTime, LocalDateTime> windows = windowsOf(workshop);
    if (windows.isEmpty()) {
      return ShipWeightTableResponse.empty(workshop);
    }
    LocalDateTime at = (date == null ? LocalDate.now(VN_ZONE) : date).atStartOfDay();
    LocalDateTime start = PriceWindowResolver.resolveStart(windows, at);
    if (start == null) {
      start = windows.keySet().stream().max(LocalDateTime::compareTo).orElseThrow();
    }
    return table(workshop, start, windows.get(start));
  }

  private ShipWeightTableResponse table(
      String workshop, LocalDateTime applyFrom, LocalDateTime applyTo) {
    List<SupplierShipWeightPrice> prices =
        repository.findByWorkshopKeyAndApplyFrom(workshop, applyFrom);
    // Cột giá = hợp các bậc CÓ MẶT trong đợt (tăng dần) — nước ít bậc hơn thì FE để trống ô.
    TreeSet<Integer> caps = new TreeSet<>();
    Map<String, ShipWeightRowResponse> rows = new LinkedHashMap<>();
    Map<String, Map<String, BigDecimal>> cells = new HashMap<>();
    prices.stream()
        .sorted(
            Comparator.comparing(SupplierShipWeightPrice::getDestCountry)
                .thenComparing(SupplierShipWeightPrice::getProductGroup)
                .thenComparing(SupplierShipWeightPrice::getWeightGMax))
        .forEach(
            p -> {
              caps.add(p.getWeightGMax());
              String key = p.getDestCountry() + "|" + p.getProductGroup();
              Map<String, BigDecimal> byCap =
                  cells.computeIfAbsent(key, k -> new LinkedHashMap<>());
              byCap.put(String.valueOf(p.getWeightGMax()), p.getPrice());
              rows.putIfAbsent(
                  key,
                  new ShipWeightRowResponse(
                      p.getCountryLabel(),
                      p.getDestCountry(),
                      p.getProductLabel(),
                      p.getProductGroup(),
                      byCap));
            });
    return new ShipWeightTableResponse(
        workshop, applyFrom, applyTo, new ArrayList<>(caps), new ArrayList<>(rows.values()));
  }

  @Override
  @Transactional(readOnly = true)
  public ShipImportJobPageResponse history(
      int page, int size, LocalDate from, LocalDate to, String q) {
    Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
    Instant fromInstant = (from == null ? MIN_DATE : from).atStartOfDay(VN_ZONE).toInstant();
    Instant toExclusive =
        (to == null ? MAX_DATE : to).plusDays(1).atStartOfDay(VN_ZONE).toInstant();
    String fileQuery = (q == null || q.isBlank()) ? null : q.trim();
    Page<SupplierShipImportJob> result =
        fileQuery == null
            ? jobRepository.findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                fromInstant, toExclusive, pageable)
            : jobRepository
                .findByCreatedAtGreaterThanEqualAndCreatedAtLessThanAndSourceFileContainingIgnoreCase(
                    fromInstant, toExclusive, fileQuery, pageable);
    return new ShipImportJobPageResponse(
        result.getContent().stream().map(ShipImportJobResponse::from).toList(),
        result.getNumber(),
        result.getSize(),
        result.getTotalElements(),
        result.getTotalPages());
  }

  @Override
  @Transactional
  public ShipImportJobResponse revoke(UUID jobId) {
    SupplierShipImportJob job =
        jobRepository
            .findById(jobId)
            .orElseThrow(
                () ->
                    new BusinessException(
                        ErrorCode.PRICE_IMPORT_JOB_NOT_FOUND,
                        "Không tìm thấy lần import giá ship: " + jobId));
    if (job.getRevokedAt() != null) {
      return ShipImportJobResponse.from(job); // idempotent: đã thu hồi rồi
    }
    // Tắt theo batch nên chỉ đụng đúng lần import này. Nếu đợt đã bị lần import SAU thay thế thì
    // các dòng này vốn đã inactive → tắt 0 dòng, vẫn đánh dấu đã thu hồi cho khớp lịch sử.
    int off = repository.deactivateByBatchId(jobId);
    job.setRevokedAt(Instant.now());
    jobRepository.save(job);
    log.info(
        "Thu hồi import giá ship theo cân {} ({} - {}): tắt {} bậc giá.",
        jobId,
        job.getWorkshopKey(),
        job.getSourceFile(),
        off);
    return ShipImportJobResponse.from(job);
  }

  /** Các đợt của xưởng: apply_from → apply_to (dùng chung thuật toán chọn đợt với giá xưởng). */
  private Map<LocalDateTime, LocalDateTime> windowsOf(String workshop) {
    Map<LocalDateTime, LocalDateTime> windows = new HashMap<>();
    repository.findWindows(workshop).forEach(w -> windows.put(w.getApplyFrom(), w.getApplyTo()));
    return windows;
  }

  private static String emptyToNull(String s) {
    return (s == null || s.isBlank()) ? null : s;
  }
}

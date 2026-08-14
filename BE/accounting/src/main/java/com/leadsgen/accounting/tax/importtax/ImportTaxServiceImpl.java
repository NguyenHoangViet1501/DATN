package com.leadsgen.accounting.tax.importtax;

import com.leadsgen.accounting.location.LocationRepository;
import com.leadsgen.accounting.location.domain.Location;
import com.leadsgen.accounting.pricing.ImportWindow;
import com.leadsgen.accounting.product.ProductRepository;
import com.leadsgen.accounting.product.ProductVariantRepository;
import com.leadsgen.accounting.product.domain.Product;
import com.leadsgen.accounting.product.domain.ProductVariant;
import com.leadsgen.accounting.shared.catalog.ColorSizeRules;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import com.leadsgen.accounting.tax.importtax.calc.ImportTaxWindowPicker;
import com.leadsgen.accounting.tax.importtax.domain.ImportTaxJob;
import com.leadsgen.accounting.tax.importtax.domain.ImportTaxJobDetail;
import com.leadsgen.accounting.tax.importtax.domain.ImportTaxJobStatus;
import com.leadsgen.accounting.tax.importtax.domain.TaxJobDetailType;
import com.leadsgen.accounting.tax.importtax.domain.VariantImportTax;
import com.leadsgen.accounting.tax.importtax.dto.ImportTaxCatalogPageResponse;
import com.leadsgen.accounting.tax.importtax.dto.ImportTaxJobPageResponse;
import com.leadsgen.accounting.tax.importtax.dto.ImportTaxJobResponse;
import com.leadsgen.accounting.tax.importtax.dto.ImportTaxProductGroupResponse;
import com.leadsgen.accounting.tax.importtax.dto.ImportTaxProductRowResponse;
import com.leadsgen.accounting.tax.importtax.dto.ImportTaxSummaryResponse;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Service trien khai logic import va truy van thue nhap khau. */
@Service
@RequiredArgsConstructor
public class ImportTaxServiceImpl implements ImportTaxService {

  private static final Logger log = LoggerFactory.getLogger(ImportTaxServiceImpl.class);
  private static final List<String> SIZE_ORDER =
      List.of("XS", "S", "M", "L", "XL", "2XL", "3XL", "4XL", "5XL");
  private static final int MAX_TEXT = 4000;

  /** Độ dài các cột của {@code import_tax_job_details} — cắt trước khi ghi cho khớp (xem V96). */
  private static final int MAX_CODE = 64;

  private static final int MAX_NAME = 255;

  private static final int MAX_COLOR = 512;

  private static final int MAX_REASON = 500;
  private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
  private static final LocalDate MIN_DATE = LocalDate.of(1970, 1, 1);
  private static final LocalDate MAX_DATE = LocalDate.of(9999, 12, 31);

  private final VariantImportTaxRepository repository;
  private final ProductVariantRepository variantRepository;
  private final LocationRepository locationRepository;
  private final ProductRepository productRepository;
  private final ImportTaxJobRepository jobRepository;
  private final ImportTaxJobDetailRepository jobDetailRepository;

  @Override
  @Transactional(readOnly = true)
  public ImportTaxCatalogPageResponse list(
      int page, int size, String q, String tag, String calcType, LocalDate at) {
    String query = (q == null || q.isBlank()) ? null : q.trim();
    String tagFilter = (tag == null || tag.isBlank()) ? null : tag.trim();
    Pageable pageable = PageRequest.of(page, size);
    String type = (calcType == null) ? "quantity" : calcType.split(",")[0].trim();

    Page<Product> productPage =
        productRepository.findProductsWithTax(query, tagFilter, type, pageable);

    List<Product> products = productPage.getContent();
    List<String> shortcodes = products.stream().map(Product::getShortcode).toList();

    List<Location> tagLocations =
        tagFilter == null ? List.of() : locationRepository.findByTag(tagFilter);
    List<String> tagLocationIds = tagLocations.stream().map(Location::getId).toList();

    List<ProductVariant> allVariants;
    if (shortcodes.isEmpty()) {
      allVariants = List.of();
    } else if (!tagLocationIds.isEmpty()) {
      allVariants =
          variantRepository.findByProductShortcodeInAndLocationIdIn(shortcodes, tagLocationIds);
    } else {
      allVariants = variantRepository.findByProductShortcodeIn(shortcodes);
    }

    List<String> allVariantIds = allVariants.stream().map(ProductVariant::getId).toList();
    List<VariantImportTax> taxes =
        allVariantIds.isEmpty()
            ? List.of()
            : repository.findByVariantIdInAndCalcTypeAndDeletedFalse(allVariantIds, type);
    // 1 variant có thể có nhiều cửa sổ thuế → lấy cửa sổ đang áp tại ngày đang xem.
    Map<String, VariantImportTax> taxByVariantId =
        ImportTaxWindowPicker.pickByVariant(taxes, endOfDay(at));

    List<ProductVariant> variants =
        allVariants.stream().filter(v -> taxByVariantId.containsKey(v.getId())).toList();

    Map<String, String> locNames = loadLocationNames(variants);
    Map<String, List<ProductVariant>> byShortcode =
        variants.stream().collect(Collectors.groupingBy(ProductVariant::getProductShortcode));

    List<ImportTaxProductGroupResponse> items = new ArrayList<>();
    for (Product p : products) {
      List<ProductVariant> prodVariants = byShortcode.getOrDefault(p.getShortcode(), List.of());
      Map<String, List<ProductVariant>> grouped =
          prodVariants.stream()
              .collect(
                  Collectors.groupingBy(
                      v -> v.getSizeName() + "|" + v.getLocationId(),
                      LinkedHashMap::new,
                      Collectors.toList()));

      List<ImportTaxProductRowResponse> rows = new ArrayList<>();
      for (Map.Entry<String, List<ProductVariant>> entry : grouped.entrySet()) {
        List<ProductVariant> groupVariants = entry.getValue();
        ProductVariant rep = groupVariants.get(0);

        VariantImportTax tax = null;
        for (ProductVariant v : groupVariants) {
          tax = taxByVariantId.get(v.getId());
          if (tax != null) {
            break;
          }
        }

        String locationName = locNames.getOrDefault(rep.getLocationId(), rep.getLocationId());
        rows.add(
            new ImportTaxProductRowResponse(
                rep.getSizeName(),
                "All color",
                locationName,
                rep.getLocationId(),
                null,
                tax != null ? tax.getTaxUs() : null,
                tax != null ? tax.getTaxEu() : null,
                tax != null ? tax.getTaxWw() : null,
                tax != null ? tax.getId() : null));
      }

      rows.sort(
          Comparator.comparingInt((ImportTaxProductRowResponse r) -> sizeRank(r.size()))
              .thenComparing(ImportTaxProductRowResponse::locationName));

      // Ngày đang xem không nằm trong cửa sổ nào của product này → bỏ hẳn nhóm, không hiện dòng rỗng.
      if (!rows.isEmpty()) {
        items.add(
            new ImportTaxProductGroupResponse(p.getShortcode(), p.getName(), p.getCategory(), rows));
      }
    }

    return new ImportTaxCatalogPageResponse(
        items, productPage.getTotalElements(), productPage.getTotalPages());
  }

  @Override
  @Transactional(readOnly = true)
  public List<ImportTaxProductRowResponse> listVariants(
      String shortcode, String size, String locationId, String calcType, LocalDate at) {
    String type = (calcType == null) ? "quantity" : calcType.split(",")[0].trim();
    List<ProductVariant> allVariants =
        variantRepository.findByProductShortcodeAndSizeNameAndLocationId(
            shortcode, size, locationId);
    List<String> variantIds = allVariants.stream().map(ProductVariant::getId).toList();
    List<VariantImportTax> taxes =
        variantIds.isEmpty()
            ? List.of()
            : repository.findByVariantIdInAndCalcTypeAndDeletedFalse(variantIds, type);
    Map<String, VariantImportTax> taxByVariantId =
        ImportTaxWindowPicker.pickByVariant(taxes, endOfDay(at));

    List<ProductVariant> variants =
        allVariants.stream().filter(v -> taxByVariantId.containsKey(v.getId())).toList();

    Map<String, String> locNames = loadLocationNames(variants);

    return variants.stream()
        .sorted(
            Comparator.comparing((ProductVariant v) -> nullSafe(v.getColorName()))
                .thenComparing(ProductVariant::getSku))
        .map(
            v -> {
              VariantImportTax tax = taxByVariantId.get(v.getId());
              String locationName = locNames.getOrDefault(v.getLocationId(), v.getLocationId());
              return new ImportTaxProductRowResponse(
                  v.getSizeName(),
                  v.getColorName() == null || v.getColorName().isBlank()
                      ? "All color"
                      : v.getColorName(),
                  locationName,
                  v.getLocationId(),
                  v.getSku(),
                  tax != null ? tax.getTaxUs() : null,
                  tax != null ? tax.getTaxEu() : null,
                  tax != null ? tax.getTaxWw() : null,
                  tax != null ? tax.getId() : null);
            })
        .toList();
  }

  @Override
  @Transactional
  public ImportTaxSummaryResponse importTax(
      byte[] csvBytes,
      String sourceFile,
      String calcType,
      LocalDateTime applyFrom,
      LocalDateTime applyTo) {
    if (applyFrom == null) {
      throw new BusinessException(
          ErrorCode.VALIDATION_ERROR, "Phải chọn thời điểm bắt đầu áp dụng cho bảng thuế nhập khẩu.");
    }
    if (applyTo != null && applyTo.isBefore(applyFrom)) {
      throw new BusinessException(
          ErrorCode.VALIDATION_ERROR, "Thời điểm kết thúc áp dụng phải sau thời điểm bắt đầu.");
    }
    // Cửa sổ chính xác đến GIỜ, chuẩn hoá y như bảng giá xưởng (dùng chung ImportWindow): END chỉ
    // chọn ngày (giờ 00:00) → đẩy về cuối ngày đó để "trong ngày end" vẫn còn hiệu lực. START giữ
    // nguyên: chọn ngày mà không đụng giờ = 00:00 ngày đó.
    ImportWindow window = ImportWindow.of(applyFrom, applyTo);
    LocalDateTime windowFrom = window.applyFrom();
    LocalDateTime windowTo = window.applyTo();
    int totalRows = 0;
    int pricedRows = 0;
    int createdRows = 0;
    int skippedRows = 0;
    int productsNotFound = 0;
    List<String> details = new ArrayList<>();
    // Chi tiet co cau truc (base chua co tren DB / dong bi bo) luu vao job de xem o Lich su import.
    List<ImportTaxJobDetail> jobDetails = new ArrayList<>();
    // Dedupe canh bao "base chua co tren DB" theo shortcode (nhieu dong cung shortcode chi bao 1
    // lan).
    Set<String> notFoundShortcodes = new HashSet<>();
    String type = (calcType == null) ? "quantity" : calcType.split(",")[0].trim();

    ImportTaxJob job =
        jobRepository.save(
            ImportTaxJob.builder()
                .sourceFile(sourceFile)
                .calcType(type)
                .status(ImportTaxJobStatus.RUNNING)
                .applyFrom(windowFrom)
                .applyTo(windowTo)
                .startedAt(Instant.now())
                .build());
    UUID batchId = job.getId();

    try {
      List<CSVRecord> records;
      try (BufferedReader reader =
              new BufferedReader(
                  new InputStreamReader(
                      new ByteArrayInputStream(csvBytes), StandardCharsets.UTF_8));
          CSVParser parser = new CSVParser(reader, CSVFormat.DEFAULT.withNullString(""))) {
        records = parser.getRecords();
      }

      Set<String> csvShortcodes = new HashSet<>();
      // Index màu ĐƯỢC LIỆT KÊ TƯỜNG MINH theo (tag|shortcode|size) — nguồn cho dòng "The rest
      // color" biết phải loại những màu nào ra. Phải quét TRƯỚC vì dòng rest color có thể nằm trên
      // dòng màu cụ thể trong file.
      Map<String, Set<String>> explicitColors = new HashMap<>();
      for (CSVRecord record : records) {
        if (record.size() < 6) {
          continue;
        }
        String shortcode = record.get(4);
        String locationLabel = record.get(5);
        if (shortcode == null
            || shortcode.isBlank()
            || shortcode.equalsIgnoreCase("Shortcode")
            || locationLabel == null
            || locationLabel.isBlank()
            || locationLabel.equalsIgnoreCase("Location")) {
          continue;
        }
        csvShortcodes.add(shortcode.trim());
        indexExplicitColors(explicitColors, locationLabel, shortcode, record.get(2), record.get(3));
      }

      List<Location> allLocations = locationRepository.findAll();
      Map<String, List<Location>> locationsByTag =
          allLocations.stream()
              .filter(l -> l.getTag() != null)
              .collect(Collectors.groupingBy(Location::getTag));

      List<ProductVariant> allVariants =
          csvShortcodes.isEmpty()
              ? List.of()
              : variantRepository.findByProductShortcodeIn(csvShortcodes);
      Map<String, List<ProductVariant>> variantsByShortcode =
          allVariants.stream().collect(Collectors.groupingBy(ProductVariant::getProductShortcode));

      List<String> allVariantIds = allVariants.stream().map(ProductVariant::getId).toList();
      // Chỉ nạp bản ghi CỦA ĐÚNG CỬA SỔ đang import (variant + calc_type + apply_from): re-import
      // cùng ngày thì ghi đè, còn cửa sổ ngày khác của cùng variant giữ nguyên (giống giá xưởng).
      Map<String, VariantImportTax> taxByVariantIdAndType = new HashMap<>();
      if (!allVariantIds.isEmpty()) {
        List<VariantImportTax> existingTaxes =
            repository.findByVariantIdInAndCalcType(allVariantIds, type);
        for (VariantImportTax t : existingTaxes) {
          if (windowFrom.equals(t.getApplyFrom())) {
            taxByVariantIdAndType.put(t.getVariantId(), t);
          }
        }
      }

      List<VariantImportTax> taxesToSave = new ArrayList<>();

      for (CSVRecord record : records) {
        if (record.size() < 6) {
          continue;
        }

        String shortcode = record.get(4);
        String locationLabel = record.get(5);

        if (shortcode == null
            || shortcode.isBlank()
            || shortcode.equalsIgnoreCase("Shortcode")
            || locationLabel == null
            || locationLabel.isBlank()
            || locationLabel.equalsIgnoreCase("Location")) {
          continue;
        }

        totalRows++;

        String product = record.get(1);
        String sizeName = record.get(2);
        String color = record.get(3);
        int rowNumber = (int) record.getRecordNumber();

        // Base (shortcode) chua co product/variant nao tren DB -> khong ap duoc thue, canh bao.
        List<ProductVariant> shortcodeVariants =
            variantsByShortcode.getOrDefault(shortcode.trim(), List.of());
        if (shortcodeVariants.isEmpty()) {
          skippedRows++;
          details.add(
              "Dòng "
                  + rowNumber
                  + ": shortcode '"
                  + shortcode
                  + "' chưa có sản phẩm/variant nào trên hệ thống (cần tạo trước khi nạp thuế).");
          if (notFoundShortcodes.add(shortcode.trim())) {
            productsNotFound++;
            jobDetails.add(
                detail(
                    batchId,
                    TaxJobDetailType.PRODUCT_NOT_FOUND,
                    shortcode.trim(),
                    product,
                    null,
                    color,
                    locationLabel,
                    null,
                    null,
                    rowNumber,
                    "shortcode chưa có product/variant trên DB"));
          }
          continue;
        }

        List<Location> tagLocations = locationsByTag.get(locationLabel.trim());
        if (tagLocations == null || tagLocations.isEmpty()) {
          skippedRows++;
          details.add(
              "Dòng " + rowNumber + ": tag '" + locationLabel + "' không tồn tại trong hệ thống.");
          jobDetails.add(
              detail(
                  batchId,
                  TaxJobDetailType.SKIPPED,
                  shortcode.trim(),
                  product,
                  sizeName,
                  color,
                  locationLabel,
                  null,
                  null,
                  rowNumber,
                  "tag không tồn tại"));
          continue;
        }

        List<String> locationIds = tagLocations.stream().map(Location::getId).toList();

        boolean isAllSize = ColorSizeRules.isAllSize(sizeName);

        List<ProductVariant> candidates = shortcodeVariants;
        if (!isAllSize) {
          // Cột size có thể gộp nhiều size "S,M,L,XL" → tách theo dấu phẩy rồi khớp từng size (cùng
          // luật với import giá, xem ColorSizeRules).
          Set<String> wantSizes =
              ColorSizeRules.splitSizes(sizeName).stream()
                  .map(s -> s.toLowerCase(Locale.ROOT))
                  .collect(Collectors.toSet());
          candidates =
              candidates.stream()
                  .filter(
                      v ->
                          v.getSizeName() != null
                              && wantSizes.contains(
                                  v.getSizeName().trim().toLowerCase(Locale.ROOT)))
                  .toList();
        }
        candidates =
            candidates.stream()
                .filter(v -> v.getLocationId() != null && locationIds.contains(v.getLocationId()))
                .toList();

        List<ProductVariant> matched =
            matchColor(candidates, locationLabel, sizeName, color, explicitColors);

        if (matched.isEmpty()) {
          // Dòng "The rest color" mà mọi màu đều đã được dòng khác liệt kê là chuyện BÌNH THƯỜNG —
          // ghi lý do riêng để không lẫn với ca đáng lo (file ghi màu/size không có trên hệ thống).
          boolean nothingLeftForRestColor =
              ColorSizeRules.isRestColor(color) && !candidates.isEmpty();
          String reason =
              nothingLeftForRestColor
                  ? "không còn màu nào chưa được liệt kê ở dòng khác"
                  : "không tìm thấy variant khớp size/màu";
          skippedRows++;
          details.add(
              "Dòng " + rowNumber + ": " + reason + " (" + shortcode + " - " + sizeName + " - "
                  + color + ").");
          jobDetails.add(
              detail(
                  batchId,
                  TaxJobDetailType.SKIPPED,
                  shortcode.trim(),
                  product,
                  sizeName,
                  color,
                  locationLabel,
                  null,
                  null,
                  rowNumber,
                  reason));
          continue;
        }

        BigDecimal taxUs = null;
        BigDecimal taxEu = null;
        BigDecimal taxWw = parseTax(record.size() > 7 ? record.get(7) : null);

        if ("quantity".equals(type)) {
          taxUs = parseTax(record.size() > 6 ? record.get(6) : null);
        } else if ("package".equals(type)) {
          taxEu = parseTax(record.size() > 6 ? record.get(6) : null);
        }

        for (ProductVariant variant : matched) {
          VariantImportTax tax = taxByVariantIdAndType.get(variant.getId());
          if (tax == null) {
            tax =
                VariantImportTax.builder()
                    .variantId(variant.getId())
                    .calcType(type)
                    .applyFrom(windowFrom)
                    .build();
            createdRows++;
            taxByVariantIdAndType.put(variant.getId(), tax);
          } else {
            pricedRows++;
          }
          tax.setTaxUs(taxUs);
          tax.setTaxEu(taxEu);
          tax.setTaxWw(taxWw);
          tax.setApplyTo(windowTo);
          tax.setDeleted(false);
          tax.setBatchId(batchId);
          taxesToSave.add(tax);
        }
      }

      if (!taxesToSave.isEmpty()) {
        Map<String, VariantImportTax> uniqueMap = new LinkedHashMap<>();
        for (VariantImportTax t : taxesToSave) {
          uniqueMap.put(t.getVariantId(), t);
        }
        repository.saveAll(uniqueMap.values());
      }

      if (!jobDetails.isEmpty()) {
        jobDetailRepository.saveAll(jobDetails);
      }

      job.setStatus(ImportTaxJobStatus.SUCCEEDED);
      job.setRowsTotal(totalRows);
      job.setVariantsPriced(pricedRows);
      job.setVariantsCreated(createdRows);
      job.setProductsNotFound(productsNotFound);
      job.setRowsSkipped(skippedRows);
      job.setSkippedReasons(cap(String.join("\n", details)));
      job.setFinishedAt(Instant.now());
      jobRepository.save(job);

    } catch (BusinessException e) {
      throw e;
    } catch (IOException | IllegalArgumentException e) {
      // Lỗi ĐỌC file (CSV hỏng, thiếu cột…) — đây mới thật sự là "sai định dạng".
      log.error("Không đọc được file thuế nhập khẩu {}: ", sourceFile, e);
      throw new BusinessException(
          ErrorCode.VALIDATION_ERROR, "Định dạng file import không hợp lệ.");
    } catch (RuntimeException e) {
      // Mọi lỗi còn lại là lỗi HỆ THỐNG (ghi DB, hết bộ nhớ…). Trước đây gộp chung vào câu "sai
      // định
      // dạng file" nên người dùng đi sửa header trong khi thật ra cột DB tràn — xem V96.
      log.error("Lỗi hệ thống khi import file thuế nhập khẩu {}: ", sourceFile, e);
      throw new BusinessException(
          ErrorCode.INTERNAL_ERROR,
          "Import thuế thất bại do lỗi hệ thống (không phải định dạng file). Xem log để biết chi"
              + " tiết.");
    }

    return new ImportTaxSummaryResponse(
        job.getId().toString(), totalRows, pricedRows, createdRows, skippedRows, details);
  }

  @Override
  @Transactional(readOnly = true)
  public ImportTaxJobPageResponse listJobs(
      int page, int size, LocalDate from, LocalDate to, String q) {
    Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
    Instant fromInstant = (from == null ? MIN_DATE : from).atStartOfDay(VN_ZONE).toInstant();
    Instant toExclusive =
        (to == null ? MAX_DATE : to).plusDays(1).atStartOfDay(VN_ZONE).toInstant();
    String fileQuery = (q == null || q.isBlank()) ? null : q.trim();
    Page<ImportTaxJob> result =
        fileQuery == null
            ? jobRepository.findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                fromInstant, toExclusive, pageable)
            : jobRepository
                .findByCreatedAtGreaterThanEqualAndCreatedAtLessThanAndSourceFileContainingIgnoreCase(
                    fromInstant, toExclusive, fileQuery, pageable);
    List<ImportTaxJobResponse> items =
        result.getContent().stream().map(ImportTaxJobResponse::from).toList();
    return new ImportTaxJobPageResponse(
        items,
        result.getNumber(),
        result.getSize(),
        result.getTotalElements(),
        result.getTotalPages());
  }

  @Override
  @Transactional(readOnly = true)
  public ImportTaxJobResponse getJob(UUID jobId) {
    ImportTaxJob job =
        jobRepository
            .findById(jobId)
            .orElseThrow(
                () ->
                    new BusinessException(
                        ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy job import thuế: " + jobId));
    return ImportTaxJobResponse.from(job, jobDetailRepository.findByJobIdOrderById(jobId));
  }

  @Override
  @Transactional
  public ImportTaxJobResponse revoke(UUID jobId) {
    ImportTaxJob job =
        jobRepository
            .findById(jobId)
            .orElseThrow(
                () ->
                    new BusinessException(
                        ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy job import thuế: " + jobId));
    if (job.getRevokedAt() != null) {
      return ImportTaxJobResponse.from(job); // idempotent: đã thu hồi rồi
    }
    int n = repository.deactivateByBatchId(jobId);
    job.setRevokedAt(Instant.now());
    jobRepository.save(job);
    log.info("Thu hồi import thuế {} ({}): xoá mềm {} dòng thuế.", jobId, job.getSourceFile(), n);
    return ImportTaxJobResponse.from(job);
  }

  private static ImportTaxJobDetail detail(
      UUID jobId,
      TaxJobDetailType type,
      String shortcode,
      String productName,
      String sizeName,
      String colorName,
      String locationId,
      String sku,
      String variantId,
      Integer rowNumber,
      String reason) {
    // Cắt theo ĐÚNG độ dài cột: đây là dòng NHẬT KÝ, dữ liệu lạ trong file (ô Color là cả danh sách
    // màu, tên sản phẩm quá dài…) không được phép làm vỡ INSERT và rollback cả lần import.
    return ImportTaxJobDetail.builder()
        .jobId(jobId)
        .detailType(type)
        .shortcode(cap(shortcode, MAX_CODE))
        .productName(cap(productName, MAX_NAME))
        .sizeName(cap(sizeName, MAX_CODE))
        .colorName(cap(colorName, MAX_COLOR))
        .locationId(cap(locationId, MAX_CODE))
        .sku(cap(sku, MAX_CODE))
        .variantId(cap(variantId, MAX_CODE))
        .rowNumberInFile(rowNumber)
        .reason(cap(reason, MAX_REASON))
        .build();
  }

  /** Cắt chuỗi cho vừa cột; null giữ null. */
  private static String cap(String s, int max) {
    if (s == null) {
      return null;
    }
    return s.length() <= max ? s : s.substring(0, max);
  }

  private static String cap(String s) {
    if (s == null) {
      return null;
    }
    return s.length() <= MAX_TEXT ? s : s.substring(0, MAX_TEXT);
  }

  @Override
  @Transactional
  public void delete(Long id) {
    VariantImportTax tax =
        repository
            .findById(id)
            .orElseThrow(
                () ->
                    new BusinessException(
                        ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy cấu hình thuế nhập khẩu."));
    tax.setDeleted(true);
    repository.save(tax);
    log.info("Xoá mềm thuế nhập khẩu id={}", id);
  }

  /**
   * Mốc xem bảng thuế: null = HÔM NAY (giờ VN). Lấy CUỐI ngày vì cửa sổ chính xác đến giờ — xem
   * "ngày X" nghĩa là mức đang áp ở cuối ngày X, nếu lấy 00:00 thì cửa sổ bắt đầu giữa ngày sẽ
   * không hiện.
   */
  private static LocalDateTime endOfDay(LocalDate at) {
    return (at == null ? LocalDate.now(VN_ZONE) : at).atTime(LocalTime.MAX);
  }

  private Map<String, String> loadLocationNames(List<ProductVariant> variants) {
    Set<String> ids =
        variants.stream()
            .map(ProductVariant::getLocationId)
            .filter(Objects::nonNull)
            .collect(Collectors.toSet());
    if (ids.isEmpty()) {
      return Map.of();
    }
    Map<String, String> names = new HashMap<>();
    locationRepository.findAllById(ids).forEach(l -> names.put(l.getId(), l.getName()));
    return names;
  }

  private static BigDecimal parseTax(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    String clean = value.replace("$", "").trim();
    if (clean.isEmpty()) {
      return null;
    }
    try {
      return new BigDecimal(clean);
    } catch (NumberFormatException e) {
      return null;
    }
  }

  /**
   * Ghi các màu LIỆT KÊ TƯỜNG MINH của một dòng vào index (bỏ qua dòng "All color"/"The rest
   * color"). Khoá gồm cả TAG vì một file có thể chứa nhiều xưởng, mỗi xưởng liệt kê màu khác nhau.
   */
  private static void indexExplicitColors(
      Map<String, Set<String>> index,
      String locationLabel,
      String shortcode,
      String sizeName,
      String color) {
    List<String> colors = ColorSizeRules.splitColors(color);
    if (colors.isEmpty()) {
      return;
    }
    for (String size : ColorSizeRules.splitSizes(sizeName)) {
      Set<String> bucket =
          index.computeIfAbsent(explicitKey(locationLabel, shortcode, size), k -> new HashSet<>());
      for (String c : colors) {
        String normalized = ColorSizeRules.normalizeColor(c);
        if (!normalized.isEmpty()) {
          bucket.add(normalized);
        }
      }
    }
  }

  private static String explicitKey(String locationLabel, String shortcode, String size) {
    return nullSafe(locationLabel).trim()
        + "|"
        + ColorSizeRules.sizeKey(nullSafe(shortcode).trim(), nullSafe(size).trim());
  }

  /**
   * Chọn variant khớp ô màu của dòng — cùng luật với import giá ({@code VariantResolver}):
   *
   * <ul>
   *   <li>"All color" → mọi variant ứng viên;
   *   <li>"The rest color" → các variant mà màu CHƯA được dòng nào khác của cùng (tag, shortcode,
   *       size) liệt kê;
   *   <li>còn lại → khớp từng màu trong ô (theo token màu của SKU hoặc color_name).
   * </ul>
   */
  private static List<ProductVariant> matchColor(
      List<ProductVariant> candidates,
      String locationLabel,
      String sizeName,
      String color,
      Map<String, Set<String>> explicitColors) {
    if (ColorSizeRules.isAllColor(color)) {
      return candidates;
    }
    if (ColorSizeRules.isRestColor(color)) {
      return candidates.stream()
          .filter(
              v ->
                  !ColorSizeRules.isExplicitColor(
                      v.getColorName(),
                      v.getSku(),
                      explicitColorsOf(explicitColors, locationLabel, v)))
          .toList();
    }
    List<String> wanted = ColorSizeRules.splitColors(color);
    return candidates.stream()
        .filter(
            v ->
                wanted.stream()
                    .anyMatch(c -> ColorSizeRules.colorMatches(c, v.getColorName(), v.getSku())))
        .toList();
  }

  /**
   * Tập màu tường minh áp cho variant này — tra theo size CỦA CHÍNH VARIANT, không theo ô size của
   * dòng: dòng "The rest color" có thể ghi "All size" hoặc gộp nhiều size, mà index thì lưu theo
   * từng size cụ thể.
   */
  private static Set<String> explicitColorsOf(
      Map<String, Set<String>> explicitColors, String locationLabel, ProductVariant variant) {
    return explicitColors.getOrDefault(
        explicitKey(locationLabel, variant.getProductShortcode(), variant.getSizeName()), Set.of());
  }

  private static int sizeRank(String size) {
    if (size == null) {
      return 999;
    }
    int i = SIZE_ORDER.indexOf(size.trim().toUpperCase(Locale.ROOT));
    return i >= 0 ? i : 500;
  }

  private static String nullSafe(String s) {
    return s == null ? "" : s;
  }
}

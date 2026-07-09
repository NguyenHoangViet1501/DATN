package com.leadsgen.accounting.tax.importtax;

import com.leadsgen.accounting.location.LocationRepository;
import com.leadsgen.accounting.location.domain.Location;
import com.leadsgen.accounting.product.ProductRepository;
import com.leadsgen.accounting.product.ProductVariantRepository;
import com.leadsgen.accounting.product.domain.Product;
import com.leadsgen.accounting.product.domain.ProductVariant;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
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
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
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

/**
 * Service trien khai logic import va truy van thue nhap khau.
 */
@Service
@RequiredArgsConstructor
public class ImportTaxServiceImpl implements ImportTaxService {

  private static final Logger log = LoggerFactory.getLogger(ImportTaxServiceImpl.class);
  private static final List<String> SIZE_ORDER =
      List.of("XS", "S", "M", "L", "XL", "2XL", "3XL", "4XL", "5XL");
  private static final int MAX_TEXT = 4000;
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
      int page, int size, String q, String tag, String calcType) {
    String query = (q == null || q.isBlank()) ? null : q.trim();
    String tagFilter = (tag == null || tag.isBlank()) ? null : tag.trim();
    Pageable pageable = PageRequest.of(page, size);
    String type = (calcType == null) ? "quantity" : calcType.split(",")[0].trim();

    Page<Product> productPage = productRepository
        .findProductsWithTax(query, tagFilter, type, pageable);

    List<Product> products = productPage.getContent();
    List<String> shortcodes = products.stream().map(Product::getShortcode).toList();

    List<Location> tagLocations = tagFilter == null ? List.of()
        : locationRepository.findByTag(tagFilter);
    List<String> tagLocationIds = tagLocations.stream().map(Location::getId).toList();

    List<ProductVariant> allVariants;
    if (shortcodes.isEmpty()) {
      allVariants = List.of();
    } else if (!tagLocationIds.isEmpty()) {
      allVariants = variantRepository.findByProductShortcodeInAndLocationIdIn(
          shortcodes, tagLocationIds);
    } else {
      allVariants = variantRepository.findByProductShortcodeIn(shortcodes);
    }

    List<String> allVariantIds = allVariants.stream().map(ProductVariant::getId).toList();
    List<VariantImportTax> taxes = allVariantIds.isEmpty() ? List.of()
        : repository.findByVariantIdInAndCalcTypeAndDeletedFalse(allVariantIds, type);
    Map<String, VariantImportTax> taxByVariantId = taxes.stream()
        .collect(Collectors.toMap(VariantImportTax::getVariantId, Function.identity()));

    List<ProductVariant> variants = allVariants.stream()
        .filter(v -> taxByVariantId.containsKey(v.getId()))
        .toList();

    Map<String, String> locNames = loadLocationNames(variants);
    Map<String, List<ProductVariant>> byShortcode = variants.stream()
        .collect(Collectors.groupingBy(ProductVariant::getProductShortcode));

    List<ImportTaxProductGroupResponse> items = new ArrayList<>();
    for (Product p : products) {
      List<ProductVariant> prodVariants = byShortcode.getOrDefault(p.getShortcode(), List.of());
      Map<String, List<ProductVariant>> grouped = prodVariants.stream()
          .collect(Collectors.groupingBy(
              v -> v.getSizeName() + "|" + v.getLocationId(),
              LinkedHashMap::new,
              Collectors.toList()
          ));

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
        rows.add(new ImportTaxProductRowResponse(
            rep.getSizeName(),
            "All color",
            locationName,
            rep.getLocationId(),
            null,
            tax != null ? tax.getTaxUs() : null,
            tax != null ? tax.getTaxEu() : null,
            tax != null ? tax.getTaxWw() : null,
            tax != null ? tax.getId() : null
        ));
      }

      rows.sort(Comparator.comparingInt((ImportTaxProductRowResponse r) -> sizeRank(r.size()))
          .thenComparing(ImportTaxProductRowResponse::locationName));

      items.add(new ImportTaxProductGroupResponse(
          p.getShortcode(),
          p.getName(),
          p.getCategory(),
          rows
      ));
    }

    return new ImportTaxCatalogPageResponse(
        items,
        productPage.getTotalElements(),
        productPage.getTotalPages()
    );
  }

  @Override
  @Transactional(readOnly = true)
  public List<ImportTaxProductRowResponse> listVariants(
      String shortcode,
      String size,
      String locationId,
      String calcType
  ) {
    String type = (calcType == null) ? "quantity" : calcType.split(",")[0].trim();
    List<ProductVariant> allVariants = variantRepository
        .findByProductShortcodeAndSizeNameAndLocationId(shortcode, size, locationId);
    List<String> variantIds = allVariants.stream().map(ProductVariant::getId).toList();
    List<VariantImportTax> taxes = variantIds.isEmpty() ? List.of()
        : repository.findByVariantIdInAndCalcTypeAndDeletedFalse(variantIds, type);
    Map<String, VariantImportTax> taxByVariantId = taxes.stream()
        .collect(Collectors.toMap(VariantImportTax::getVariantId, Function.identity()));

    List<ProductVariant> variants = allVariants.stream()
        .filter(v -> taxByVariantId.containsKey(v.getId()))
        .toList();

    Map<String, String> locNames = loadLocationNames(variants);

    return variants.stream()
        .sorted(Comparator.comparing((ProductVariant v) -> nullSafe(v.getColorName()))
            .thenComparing(ProductVariant::getSku))
        .map(v -> {
          VariantImportTax tax = taxByVariantId.get(v.getId());
          String locationName = locNames.getOrDefault(v.getLocationId(), v.getLocationId());
          return new ImportTaxProductRowResponse(
              v.getSizeName(),
              v.getColorName() == null || v.getColorName().isBlank()
                  ? "All color" : v.getColorName(),
              locationName,
              v.getLocationId(),
              v.getSku(),
              tax != null ? tax.getTaxUs() : null,
              tax != null ? tax.getTaxEu() : null,
              tax != null ? tax.getTaxWw() : null,
              tax != null ? tax.getId() : null
          );
        })
        .toList();
  }

  @Override
  @Transactional
  public ImportTaxSummaryResponse importTax(byte[] csvBytes, String sourceFile, String calcType) {
    int totalRows = 0;
    int pricedRows = 0;
    int createdRows = 0;
    int skippedRows = 0;
    int productsNotFound = 0;
    List<String> details = new ArrayList<>();
    // Chi tiet co cau truc (base chua co tren DB / dong bi bo) luu vao job de xem o Lich su import.
    List<ImportTaxJobDetail> jobDetails = new ArrayList<>();
    // Dedupe canh bao "base chua co tren DB" theo shortcode (nhieu dong cung shortcode chi bao 1 lan).
    Set<String> notFoundShortcodes = new HashSet<>();
    String type = (calcType == null) ? "quantity" : calcType.split(",")[0].trim();

    ImportTaxJob job = jobRepository.save(
        ImportTaxJob.builder()
            .sourceFile(sourceFile)
            .calcType(type)
            .status(ImportTaxJobStatus.RUNNING)
            .startedAt(Instant.now())
            .build());
    UUID batchId = job.getId();

    try {
      List<CSVRecord> records;
      try (BufferedReader reader = new BufferedReader(
          new InputStreamReader(new ByteArrayInputStream(csvBytes), StandardCharsets.UTF_8));
          CSVParser parser = new CSVParser(reader, CSVFormat.DEFAULT.withNullString(""))) {
        records = parser.getRecords();
      }

      Set<String> csvShortcodes = new HashSet<>();
      for (CSVRecord record : records) {
        if (record.size() < 6) {
          continue;
        }
        String shortcode = record.get(4);
        String locationLabel = record.get(5);
        if (shortcode == null || shortcode.isBlank()
            || shortcode.equalsIgnoreCase("Shortcode")
            || locationLabel == null || locationLabel.isBlank()
            || locationLabel.equalsIgnoreCase("Location")) {
          continue;
        }
        csvShortcodes.add(shortcode.trim());
      }

      List<Location> allLocations = locationRepository.findAll();
      Map<String, List<Location>> locationsByTag = allLocations.stream()
          .filter(l -> l.getTag() != null)
          .collect(Collectors.groupingBy(Location::getTag));

      List<ProductVariant> allVariants = csvShortcodes.isEmpty() ? List.of()
          : variantRepository.findByProductShortcodeIn(csvShortcodes);
      Map<String, List<ProductVariant>> variantsByShortcode = allVariants.stream()
          .collect(Collectors.groupingBy(ProductVariant::getProductShortcode));

      List<String> allVariantIds = allVariants.stream().map(ProductVariant::getId).toList();
      Map<String, VariantImportTax> taxByVariantIdAndType = new HashMap<>();
      if (!allVariantIds.isEmpty()) {
        List<VariantImportTax> existingTaxes = repository
            .findByVariantIdInAndCalcType(allVariantIds, type);
        for (VariantImportTax t : existingTaxes) {
          taxByVariantIdAndType.put(t.getVariantId(), t);
        }
      }

      List<VariantImportTax> taxesToSave = new ArrayList<>();

      for (CSVRecord record : records) {
        if (record.size() < 6) {
          continue;
        }

        String shortcode = record.get(4);
        String locationLabel = record.get(5);

        if (shortcode == null || shortcode.isBlank()
            || shortcode.equalsIgnoreCase("Shortcode")
            || locationLabel == null || locationLabel.isBlank()
            || locationLabel.equalsIgnoreCase("Location")) {
          continue;
        }

        totalRows++;

        String product = record.get(1);
        String sizeName = record.get(2);
        String color = record.get(3);
        int rowNumber = (int) record.getRecordNumber();

        // Base (shortcode) chua co product/variant nao tren DB -> khong ap duoc thue, canh bao.
        List<ProductVariant> shortcodeVariants = variantsByShortcode
            .getOrDefault(shortcode.trim(), List.of());
        if (shortcodeVariants.isEmpty()) {
          skippedRows++;
          details.add("Dòng " + rowNumber + ": shortcode '" + shortcode
              + "' chưa có sản phẩm/variant nào trên hệ thống (cần tạo trước khi nạp thuế).");
          if (notFoundShortcodes.add(shortcode.trim())) {
            productsNotFound++;
            jobDetails.add(detail(batchId, TaxJobDetailType.PRODUCT_NOT_FOUND, shortcode.trim(),
                product, null, color, locationLabel, null, null, rowNumber,
                "shortcode chưa có product/variant trên DB"));
          }
          continue;
        }

        List<Location> tagLocations = locationsByTag.get(locationLabel.trim());
        if (tagLocations == null || tagLocations.isEmpty()) {
          skippedRows++;
          details.add("Dòng " + rowNumber
              + ": tag '" + locationLabel + "' không tồn tại trong hệ thống.");
          jobDetails.add(detail(batchId, TaxJobDetailType.SKIPPED, shortcode.trim(), product,
              sizeName, color, locationLabel, null, null, rowNumber, "tag không tồn tại"));
          continue;
        }

        List<String> locationIds = tagLocations.stream().map(Location::getId).toList();

        boolean isAllSize = sizeName.trim().equalsIgnoreCase("All size")
            || sizeName.trim().equalsIgnoreCase("All sizes");
        boolean isAllColor = color.trim().equalsIgnoreCase("All color")
            || color.trim().equalsIgnoreCase("All colors");

        List<ProductVariant> candidates = shortcodeVariants;
        if (!isAllSize) {
          // Cột size có thể gộp nhiều size "S,M,L,XL" (cùng cách tách như sizeNames() bên
          // import giá) → tách theo dấu phẩy rồi khớp từng size.
          Set<String> wantSizes = Arrays.stream(sizeName.split(","))
              .map(String::trim)
              .filter(s -> !s.isEmpty())
              .map(s -> s.toLowerCase(Locale.ROOT))
              .collect(Collectors.toSet());
          candidates = candidates.stream()
              .filter(v -> v.getSizeName() != null
                  && wantSizes.contains(v.getSizeName().trim().toLowerCase(Locale.ROOT)))
              .toList();
        }
        candidates = candidates.stream()
            .filter(v -> v.getLocationId() != null && locationIds.contains(v.getLocationId()))
            .toList();

        List<ProductVariant> matched;
        if (isAllColor) {
          matched = candidates;
        } else {
          Set<String> wantColors = Arrays.stream(color.split(","))
              .map(String::trim)
              .map(ImportTaxServiceImpl::normalizeColor)
              .filter(s -> !s.isEmpty())
              .collect(Collectors.toSet());

          matched = candidates.stream()
              .filter(v -> {
                String variantColor = ImportTaxServiceImpl.normalizeColor(v.getColorName());
                String skuColor = ImportTaxServiceImpl.skuColorSegment(v.getSku());
                return wantColors.contains(variantColor) || wantColors.contains(skuColor);
              })
              .toList();
        }

        if (matched.isEmpty()) {
          skippedRows++;
          details.add("Dòng " + rowNumber
              + ": không tìm thấy variant nào khớp ("
              + shortcode + " - " + sizeName + " - " + color + ").");
          jobDetails.add(detail(batchId, TaxJobDetailType.SKIPPED, shortcode.trim(), product,
              sizeName, color, locationLabel, null, null, rowNumber,
              "không tìm thấy variant khớp size/màu"));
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
            tax = VariantImportTax.builder()
                .variantId(variant.getId())
                .calcType(type)
                .build();
            createdRows++;
            taxByVariantIdAndType.put(variant.getId(), tax);
          } else {
            pricedRows++;
          }
          tax.setTaxUs(taxUs);
          tax.setTaxEu(taxEu);
          tax.setTaxWw(taxWw);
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
    } catch (Exception e) {
      log.error("Lỗi khi import file thuế nhập khẩu: ", e);
      throw new BusinessException(
          ErrorCode.VALIDATION_ERROR,
          "Định dạng file import không hợp lệ."
      );
    }

    return new ImportTaxSummaryResponse(
        job.getId().toString(),
        totalRows,
        pricedRows,
        createdRows,
        skippedRows,
        details
    );
  }

  @Override
  @Transactional(readOnly = true)
  public ImportTaxJobPageResponse listJobs(int page, int size, LocalDate from, LocalDate to) {
    Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
    Instant fromInstant = (from == null ? MIN_DATE : from).atStartOfDay(VN_ZONE).toInstant();
    Instant toExclusive =
        (to == null ? MAX_DATE : to).plusDays(1).atStartOfDay(VN_ZONE).toInstant();
    Page<ImportTaxJob> result = jobRepository
        .findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(fromInstant, toExclusive, pageable);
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
    ImportTaxJob job = jobRepository.findById(jobId)
        .orElseThrow(() -> new BusinessException(
            ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy job import thuế: " + jobId));
    return ImportTaxJobResponse.from(job, jobDetailRepository.findByJobIdOrderById(jobId));
  }

  @Override
  @Transactional
  public ImportTaxJobResponse revoke(UUID jobId) {
    ImportTaxJob job = jobRepository.findById(jobId)
        .orElseThrow(() -> new BusinessException(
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
    return ImportTaxJobDetail.builder()
        .jobId(jobId)
        .detailType(type)
        .shortcode(shortcode)
        .productName(productName)
        .sizeName(sizeName)
        .colorName(colorName)
        .locationId(locationId)
        .sku(sku)
        .variantId(variantId)
        .rowNumberInFile(rowNumber)
        .reason(reason)
        .build();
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
    VariantImportTax tax = repository.findById(id)
        .orElseThrow(() -> new BusinessException(
            ErrorCode.RESOURCE_NOT_FOUND,
            "Không tìm thấy cấu hình thuế nhập khẩu."
        ));
    tax.setDeleted(true);
    repository.save(tax);
    log.info("Xoá mềm thuế nhập khẩu id={}", id);
  }

  private Map<String, String> loadLocationNames(List<ProductVariant> variants) {
    Set<String> ids = variants.stream()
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

  private static String normalizeColor(String s) {
    if (s == null) {
      return "";
    }
    return s.toLowerCase().replaceAll("[^a-z0-9]", "");
  }

  private static String skuColorSegment(String sku) {
    if (sku == null) {
      return "";
    }
    int first = sku.indexOf('-');
    int last = sku.lastIndexOf('-');
    if (first < 0 || last <= first) {
      return "";
    }
    return normalizeColor(sku.substring(first + 1, last));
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

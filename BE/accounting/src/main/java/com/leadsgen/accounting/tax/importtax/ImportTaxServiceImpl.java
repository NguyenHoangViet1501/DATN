package com.leadsgen.accounting.tax.importtax;

import com.leadsgen.accounting.location.LocationRepository;
import com.leadsgen.accounting.location.domain.Location;
import com.leadsgen.accounting.product.ProductRepository;
import com.leadsgen.accounting.product.ProductVariantRepository;
import com.leadsgen.accounting.product.domain.Product;
import com.leadsgen.accounting.product.domain.ProductVariant;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import com.leadsgen.accounting.tax.importtax.domain.VariantImportTax;
import com.leadsgen.accounting.tax.importtax.dto.ImportTaxCatalogPageResponse;
import com.leadsgen.accounting.tax.importtax.dto.ImportTaxProductGroupResponse;
import com.leadsgen.accounting.tax.importtax.dto.ImportTaxProductRowResponse;
import com.leadsgen.accounting.tax.importtax.dto.ImportTaxSummaryResponse;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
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

  private final VariantImportTaxRepository repository;
  private final ProductVariantRepository variantRepository;
  private final LocationRepository locationRepository;
  private final ProductRepository productRepository;

  @Override
  @Transactional(readOnly = true)
  public ImportTaxCatalogPageResponse list(int page, int size, String q, String tag) {
    String query = (q == null || q.isBlank()) ? null : q.trim();
    String tagFilter = (tag == null || tag.isBlank()) ? null : tag.trim();
    Pageable pageable = PageRequest.of(page, size);

    Page<Product> productPage = productRepository.findProductsWithTax(query, tagFilter, pageable);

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
        : repository.findByVariantIdInAndDeletedFalse(allVariantIds);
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
      String locationId
  ) {
    List<ProductVariant> allVariants = variantRepository
        .findByProductShortcodeAndSizeNameAndLocationId(shortcode, size, locationId);
    List<String> variantIds = allVariants.stream().map(ProductVariant::getId).toList();
    List<VariantImportTax> taxes = variantIds.isEmpty() ? List.of()
        : repository.findByVariantIdInAndDeletedFalse(variantIds);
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
              tax != null ? tax.getTaxWw() : null,
              tax != null ? tax.getId() : null
          );
        })
        .toList();
  }

  @Override
  @Transactional
  public ImportTaxSummaryResponse importTax(byte[] csvBytes) {
    int totalRows = 0;
    int pricedRows = 0;
    int createdRows = 0;
    int skippedRows = 0;
    List<String> details = new ArrayList<>();

    try (BufferedReader reader = new BufferedReader(
        new InputStreamReader(new ByteArrayInputStream(csvBytes), StandardCharsets.UTF_8));
        CSVParser parser = new CSVParser(reader, CSVFormat.DEFAULT.withNullString(""))) {

      for (CSVRecord record : parser) {
        if (record.size() < 6) {
          continue;
        }

        String shortcode = record.get(4);
        String locationLabel = record.get(5);

        // Bo qua dong tieu de va metadata
        if (shortcode == null || shortcode.isBlank()
            || shortcode.equalsIgnoreCase("Shortcode")
            || locationLabel == null || locationLabel.isBlank()
            || locationLabel.equalsIgnoreCase("Location")) {
          continue;
        }

        totalRows++;

        String category = record.get(0);
        String product = record.get(1);
        String sizeName = record.get(2);
        String color = record.get(3);

        List<Location> tagLocations = locationRepository.findByTag(locationLabel);
        if (tagLocations.isEmpty()) {
          skippedRows++;
          details.add("Dòng " + record.getRecordNumber()
              + ": tag '" + locationLabel + "' không tồn tại trong hệ thống.");
          continue;
        }

        List<String> locationIds = tagLocations.stream().map(Location::getId).toList();

        boolean isAllSize = sizeName.trim().equalsIgnoreCase("All size")
            || sizeName.trim().equalsIgnoreCase("All sizes");
        boolean isAllColor = color.trim().equalsIgnoreCase("All color")
            || color.trim().equalsIgnoreCase("All colors");

        List<ProductVariant> candidates;
        if (isAllSize) {
          candidates = variantRepository.findByProductShortcodeAndLocationIdIn(
              shortcode,
              locationIds
          );
        } else {
          candidates = variantRepository.findByProductShortcodeAndSizeNameAndLocationIdIn(
              shortcode,
              sizeName.trim(),
              locationIds
          );
        }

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
          details.add("Dòng " + record.getRecordNumber()
              + ": không tìm thấy variant nào khớp ("
              + shortcode + " - " + sizeName + " - " + color + ").");
          continue;
        }

        BigDecimal taxUs = parseTax(record.size() > 6 ? record.get(6) : null);
        BigDecimal taxWw = parseTax(record.size() > 7 ? record.get(7) : null);

        for (ProductVariant variant : matched) {
          VariantImportTax tax = repository.findByVariantId(variant.getId()).orElse(null);
          if (tax == null) {
            tax = VariantImportTax.builder()
                .variantId(variant.getId())
                .build();
            createdRows++;
          } else {
            pricedRows++;
          }
          tax.setTaxUs(taxUs);
          tax.setTaxWw(taxWw);
          tax.setDeleted(false);
          repository.save(tax);
        }
      }

    } catch (Exception e) {
      log.error("Lỗi khi import file thuế nhập khẩu: ", e);
      throw new BusinessException(
          ErrorCode.VALIDATION_ERROR,
          "Định dạng file import không hợp lệ."
      );
    }

    return new ImportTaxSummaryResponse(
        totalRows,
        pricedRows,
        createdRows,
        skippedRows,
        details
    );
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

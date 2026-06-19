package com.leadsgen.accounting.product;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.*;

import com.leadsgen.accounting.location.LocationRepository;
import com.leadsgen.accounting.category.CategoryRepository;
import com.leadsgen.accounting.location.domain.Location;
import com.leadsgen.accounting.pricing.VariantAddonFeeRepository;
import com.leadsgen.accounting.pricing.VariantPriceSheetRepository;
import com.leadsgen.accounting.pricing.VariantShippingPriceRepository;
import com.leadsgen.accounting.pricing.VariantSideFeeRepository;
import com.leadsgen.accounting.pricing.VariantTierPriceRepository;
import com.leadsgen.accounting.product.domain.ProductVariant;
import com.leadsgen.accounting.product.dto.ProductUpdateSummary;
import com.leadsgen.accounting.product.parse.ParsedProductRow;
import com.leadsgen.accounting.product.parse.ParsedProductSheet;
import com.leadsgen.accounting.product.parse.ProductUpdateParser;
import jakarta.persistence.EntityManager;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;

@ExtendWith(MockitoExtension.class)
class ProductUpdateServiceImplTest {

  @Mock private ProductUpdateParser parser;
  @Mock private ProductVariantRepository variantRepository;
  @Mock private ProductRepository productRepository;
  @Mock private CategoryRepository categoryRepository;
  @Mock private LocationRepository locationRepository;
  @Mock private VariantPriceSheetRepository priceSheetRepository;
  @Mock private VariantTierPriceRepository tierPriceRepository;
  @Mock private VariantSideFeeRepository sideFeeRepository;
  @Mock private VariantAddonFeeRepository addonFeeRepository;
  @Mock private VariantShippingPriceRepository shippingPriceRepository;
  @Mock private EntityManager entityManager;
  @Mock private PlatformTransactionManager transactionManager;

  @InjectMocks private ProductUpdateServiceImpl service;

  @Test
  void importProductUpdate_shouldCleanupStaleVariantsOfSameTagDifferentLocation() {
    UUID jobId = UUID.randomUUID();
    byte[] content = "dummy-csv-content".getBytes();

    // Mock CSV parsing
    ParsedProductRow row = new ParsedProductRow(
        2,
        "newLocId",
        "Snapfox TTS",
        "Snapfox TTS info",
        "Sierra",
        "var-new",
        "Black",
        "M",
        "USMG5000UL",
        "USMG5000UL",
        "prodId",
        "Unisex T-Shirt",
        "catId",
        "Order With Label"
    );
    ParsedProductSheet sheet = new ParsedProductSheet(List.of(row), 0, Collections.emptyList());
    when(parser.parse(content)).thenReturn(sheet);

    // Mock Transaction Template behavior
    TransactionStatus status = mock(TransactionStatus.class);
    when(transactionManager.getTransaction(any())).thenReturn(status);

    // Mock location lookup and tag syncing
    Location newLoc = Location.builder().id("newLocId").name("Snapfox TTS").tag("Sierra").build();
    when(locationRepository.findById("newLocId")).thenReturn(Optional.of(newLoc));

    // For the cleanup logic:
    // Location with tag Sierra in the DB includes "newLocId" and "oldLocId" (240Express TTS)
    Location oldLoc = Location.builder().id("oldLocId").name("240Express TTS").tag("Sierra").build();
    when(locationRepository.findAllById(Collections.singleton("newLocId"))).thenReturn(List.of(newLoc));
    when(locationRepository.findByTagIn(Collections.singleton("Sierra"))).thenReturn(List.of(newLoc, oldLoc));

    // Stale variant to delete: product shortcode matches the imported row, but location is "oldLocId"
    ProductVariant staleVariant = ProductVariant.builder().id("var-old").productShortcode("USMG5000UL").locationId("oldLocId").sku("USMG5000UL").build();
    when(variantRepository.findByProductShortcodeInAndLocationIdIn(
        Collections.singleton("USMG5000UL"), List.of("oldLocId")))
        .thenReturn(List.of(staleVariant));

    // Run import
    service.importProductUpdate(content, "sierra.csv", jobId);

    // Verify deletion of pricing and stale variants
    verify(priceSheetRepository).deleteByVariantIdIn(List.of("var-old"));
    verify(tierPriceRepository).deleteByVariantIdIn(List.of("var-old"));
    verify(sideFeeRepository).deleteByVariantIdIn(List.of("var-old"));
    verify(addonFeeRepository).deleteByVariantIdIn(List.of("var-old"));
    verify(shippingPriceRepository).deleteByVariantIdIn(List.of("var-old"));
    verify(variantRepository).deleteAllInBatch(List.of(staleVariant));
  }
}

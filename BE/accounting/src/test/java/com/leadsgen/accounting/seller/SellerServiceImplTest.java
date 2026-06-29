package com.leadsgen.accounting.seller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.seller.domain.SellerTierHistory;
import com.leadsgen.accounting.seller.dto.SellerImportResultResponse;
import com.leadsgen.accounting.seller.dto.SellerTierRow;
import com.leadsgen.accounting.seller.parse.SellerTierParser;
import com.leadsgen.accounting.seller.parse.SellerTierParser.ParsedSellerSheet;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;

@ExtendWith(MockitoExtension.class)
class SellerServiceImplTest {

  @Mock private SellerTierHistoryRepository repository;
  @Mock private SellerTierParser parser;
  @Mock private PlatformTransactionManager transactionManager;

  @InjectMocks private SellerServiceImpl service;

  @BeforeEach
  void setUp() {
    // Stub transaction manager behavior to allow TransactionTemplate to execute synchronously
    TransactionStatus status = mock(TransactionStatus.class);
    when(transactionManager.getTransaction(any())).thenReturn(status);
  }

  @Test
  void importSellers_insertsNewAndUpdatesExisting() {
    byte[] content = "dummy".getBytes();
    LocalDateTime now = LocalDateTime.of(2026, 6, 24, 15, 30, 0);
    LocalDateTime nowMidnight = now.toLocalDate().atStartOfDay();

    List<SellerTierRow> rows =
        List.of(
            new SellerTierRow("A1", "Name 1", "email1@test.com", 2, nowMidnight, null),
            new SellerTierRow("A2", "Name 2", "email2@test.com", 4, nowMidnight, null),
            // Trùng lặp (cùng ID + date) -> dòng sau đè dòng trước
            new SellerTierRow("A2", "Name 2 Updated", "email2@test.com", 5, nowMidnight, null));

    ParsedSellerSheet sheet = new ParsedSellerSheet(rows, 1);
    when(parser.parse(content)).thenReturn(sheet);

    // Mock existing records in database:
    // A1 has two records with the same date but different times (simulating duplicates from
    // previous bug)
    SellerTierHistory existingA1_1 =
        SellerTierHistory.builder()
            .id(100L)
            .sellerId("A1")
            .sellerName("Old Name")
            .sellerEmail("email1@test.com")
            .tier(1)
            .effectiveFrom(now) // different time
            .build();
    SellerTierHistory existingA1_2 =
        SellerTierHistory.builder()
            .id(101L)
            .sellerId("A1")
            .sellerName("Old Name Duplicate")
            .sellerEmail("email1@test.com")
            .tier(1)
            .effectiveFrom(now.plusHours(2)) // different time
            .build();
    when(repository.findBySellerIdIn(any())).thenReturn(List.of(existingA1_1, existingA1_2));

    SellerImportResultResponse result = service.importSellers(content);

    // Verify statistics (rowsTotal = 3 rows in sheet + 1 skipped in sheet = 4 total)
    // uniqueRows = 2 unique keys -> unique parsed = 2 -> total duplicates skipped = 1 -> skipped =
    // 1 + 1 = 2
    assertThat(result.rowsTotal()).isEqualTo(4);
    assertThat(result.rowsSkipped()).isEqualTo(2);
    assertThat(result.rowsUpdated()).isEqualTo(1); // A1 updated
    assertThat(result.rowsInserted()).isEqualTo(1); // A2 inserted

    // Capture saved entities
    ArgumentCaptor<List<SellerTierHistory>> saveCaptor = ArgumentCaptor.forClass(List.class);
    verify(repository).saveAll(saveCaptor.capture());
    List<SellerTierHistory> saved = saveCaptor.getValue();
    assertThat(saved).hasSize(2);

    // A1 updated
    SellerTierHistory savedA1 =
        saved.stream().filter(e -> "A1".equals(e.getSellerId())).findFirst().orElseThrow();
    assertThat(savedA1.getId()).isEqualTo(100L); // Keep ID
    assertThat(savedA1.getSellerName()).isEqualTo("Name 1");
    assertThat(savedA1.getTier()).isEqualTo(2);
    assertThat(savedA1.getEffectiveFrom()).isEqualTo(nowMidnight); // updated to match CSV

    // A2 inserted
    SellerTierHistory savedA2 =
        saved.stream().filter(e -> "A2".equals(e.getSellerId())).findFirst().orElseThrow();
    assertThat(savedA2.getId()).isNull(); // New record
    assertThat(savedA2.getSellerName()).isEqualTo("Name 2 Updated");
    assertThat(savedA2.getTier()).isEqualTo(5);

    // Verify that the duplicate record existingA1_2 was deleted
    ArgumentCaptor<List<SellerTierHistory>> deleteCaptor = ArgumentCaptor.forClass(List.class);
    verify(repository).deleteAll(deleteCaptor.capture());
    List<SellerTierHistory> deleted = deleteCaptor.getValue();
    assertThat(deleted).hasSize(1);
    assertThat(deleted.get(0).getId()).isEqualTo(101L);

    // Verify reset tiers of other sellers not in CSV is called
    verify(repository).resetTiersForSellersNotIn(List.of("A1", "A2"));
  }
}

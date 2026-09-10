package com.leadsgen.accounting.seller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.seller.domain.SellerTierHistory;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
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
    // Stub transaction manager behavior to allow TransactionTemplate to execute synchronously.
    // lenient(): các test "file rỗng" ném lỗi TRƯỚC khi mở transaction nên không dùng tới stub này
    // — đó là hành vi đúng, không phải stub thừa.
    TransactionStatus status = mock(TransactionStatus.class);
    lenient().when(transactionManager.getTransaction(any())).thenReturn(status);
  }

  /**
   * File không có dòng hợp lệ nào (chọn nhầm file, sai cột) TỪNG bị coi là "không seller nào còn
   * tier" → đóng sạch mọi kỳ tier đang hiệu lực mà vẫn trả HTTP 200. Test này khoá lại: phải báo
   * lỗi và KHÔNG đụng vào dữ liệu.
   */
  @Test
  void importSellers_fileKhongCoDongHopLe_baoLoiVaKhongDungDuLieu() {
    byte[] content = "cot,sai,hoan,toan".getBytes();
    when(parser.parse(content)).thenReturn(new ParsedSellerSheet(List.of(), 3));

    assertThatThrownBy(() -> service.importSellers(content))
        .isInstanceOf(BusinessException.class)
        .extracting(e -> ((BusinessException) e).getErrorCode())
        .isEqualTo(ErrorCode.SELLER_IMPORT_EMPTY);

    verify(repository, never()).saveAll(any());
    verify(repository, never()).closeActiveTiersForSellersNotIn(any(), any(), any());
    verify(repository, never()).resetNewActiveTiersForSellersNotIn(any(), any());
    // Dừng trước cả khi mở transaction — không có cơ hội chạm vào dữ liệu.
    verify(transactionManager, never()).getTransaction(any());
  }

  /** Thông báo phải nói rõ đã đọc được bao nhiêu dòng, để người dùng biết mình chọn nhầm file. */
  @Test
  void importSellers_fileRong_thongBaoNoiRoSoDongDaDoc() {
    byte[] content = "rong".getBytes();
    when(parser.parse(content)).thenReturn(new ParsedSellerSheet(List.of(), 7));

    assertThatThrownBy(() -> service.importSellers(content))
        .hasMessageContaining("bỏ qua 7")
        .hasMessageContaining("Không thay đổi dữ liệu");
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
    verify(repository).closeActiveTiersForSellersNotIn(List.of("A1", "A2"), nowMidnight.minusDays(1).toLocalDate().atStartOfDay(), nowMidnight);
    verify(repository).resetNewActiveTiersForSellersNotIn(List.of("A1", "A2"), nowMidnight);
  }

  @Test
  void importSellers_closesOverlappingOlderPeriod() {
    // Seller A1 đã có kỳ Tier 6 dài (1/1/2025 → 30/6/2026). Import file thêm kỳ Starter tháng 6
    // (1/6/2026, D_CREATE khác → INSERT kỳ mới). 2 kỳ cùng phủ tháng 6 → phải ĐÓNG kỳ cũ: Tier 6
    // effective_to lùi về 31/5/2026 (trọn ngày trước 1/6) để không chồng lấn.
    byte[] content = "dummy".getBytes();
    LocalDateTime juneStart = LocalDateTime.of(2026, 6, 1, 0, 0, 0);

    List<SellerTierRow> rows =
        List.of(
            new SellerTierRow(
                "A1",
                "Phan Le",
                "davidhaidesign@gmail.com",
                0,
                juneStart,
                LocalDateTime.of(2026, 6, 30, 23, 59, 59)));
    when(parser.parse(content)).thenReturn(new ParsedSellerSheet(rows, 0));

    SellerTierHistory oldTier6 =
        SellerTierHistory.builder()
            .id(200L)
            .sellerId("A1")
            .sellerName("Phan Le")
            .sellerEmail("davidhaidesign@gmail.com")
            .tier(6)
            .effectiveFrom(LocalDateTime.of(2025, 1, 1, 0, 0, 0))
            .effectiveTo(LocalDateTime.of(2026, 6, 30, 0, 0, 0))
            .build();
    when(repository.findBySellerIdIn(any())).thenReturn(List.of(oldTier6));

    service.importSellers(content);

    ArgumentCaptor<List<SellerTierHistory>> saveCaptor = ArgumentCaptor.forClass(List.class);
    verify(repository).saveAll(saveCaptor.capture());
    List<SellerTierHistory> saved = saveCaptor.getValue();

    // Kỳ Tier 6 (id 200) bị đóng về 31/5/2026 và được đưa vào danh sách lưu.
    SellerTierHistory savedTier6 =
        saved.stream().filter(e -> Long.valueOf(200L).equals(e.getId())).findFirst().orElseThrow();
    assertThat(savedTier6.getTier()).isEqualTo(6);
    assertThat(savedTier6.getEffectiveTo())
        .isEqualTo(LocalDateTime.of(2026, 5, 31, 0, 0, 0)); // đóng trước 1/6

    // Kỳ Starter tháng 6 (mới insert) giữ nguyên mốc.
    SellerTierHistory savedJune =
        saved.stream().filter(e -> e.getId() == null).findFirst().orElseThrow();
    assertThat(savedJune.getTier()).isEqualTo(0);
    assertThat(savedJune.getEffectiveFrom()).isEqualTo(juneStart);
  }
}

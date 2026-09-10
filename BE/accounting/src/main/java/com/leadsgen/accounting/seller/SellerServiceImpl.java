package com.leadsgen.accounting.seller;

import com.leadsgen.accounting.seller.domain.SellerTierHistory;
import com.leadsgen.accounting.seller.dto.SellerImportResultResponse;
import com.leadsgen.accounting.seller.dto.SellerTierPageResponse;
import com.leadsgen.accounting.seller.dto.SellerTierPreviewResponse;
import com.leadsgen.accounting.seller.dto.SellerTierResponse;
import com.leadsgen.accounting.seller.dto.SellerTierRow;
import com.leadsgen.accounting.seller.parse.SellerTierParser;
import com.leadsgen.accounting.seller.parse.SellerTierParser.ParsedSellerSheet;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** Service implementation for managing seller tiers. */
@Service
@RequiredArgsConstructor
public class SellerServiceImpl implements SellerService {

  private static final int CHUNK_SIZE = 500;

  /** Số dòng tối đa trả về khi xem trước Oracle (payload nhẹ); cập nhật vẫn xử lý đủ toàn bộ. */
  private static final int PREVIEW_CAP = 500;

  private final SellerTierHistoryRepository repository;
  private final SellerTierParser parser;
  private final OracleSellerTierSource oracleSellerTierSource;
  private final PlatformTransactionManager transactionManager;

  @Override
  @Transactional(readOnly = true)
  public SellerTierPageResponse listTiers(int page, int size, String q, Integer tier, String month) {
    String query = (q == null || q.isBlank()) ? null : q.trim();
    // month "yyyy-MM" → [đầu tháng, đầu tháng kế) để lọc kỳ tier GIAO với tháng. null = mọi kỳ.
    java.time.YearMonth ym = parseMonth(month);
    LocalDateTime monthStart = ym == null ? null : ym.atDay(1).atStartOfDay();
    LocalDateTime monthEndExclusive = ym == null ? null : ym.plusMonths(1).atDay(1).atStartOfDay();
    Pageable pageable =
        PageRequest.of(
            page,
            size,
            Sort.by(Sort.Direction.DESC, "tier")
                .and(Sort.by("sellerId"))
                .and(Sort.by(Sort.Direction.DESC, "effectiveFrom")));
    Page<SellerTierHistory> result =
        repository.search(query, tier, monthStart, monthEndExclusive, pageable);
    return new SellerTierPageResponse(
        result.getContent().stream().map(SellerTierResponse::from).toList(),
        result.getNumber(),
        result.getSize(),
        result.getTotalElements(),
        result.getTotalPages());
  }

  @Override
  public SellerImportResultResponse importSellers(byte[] content) {
    return applyParsedSheet(parser.parse(content), false);
  }

  @Override
  @Transactional(readOnly = true)
  public SellerTierPreviewResponse previewOracleTiers() {
    return SellerTierPreviewResponse.from(oracleSellerTierSource.query(), PREVIEW_CAP);
  }

  @Override
  public SellerImportResultResponse importSellersFromOracle() {
    // Query lại Oracle (như luồng CSV: parse ra ParsedSellerSheet) rồi dùng CHUNG logic update.
    return applyParsedSheet(oracleSellerTierSource.query(), true);
  }

  @Override
  @Transactional
  public void softDeleteTier(Long id) {
    SellerTierHistory entity =
        repository
            .findById(id)
            .orElseThrow(() -> new BusinessException(ErrorCode.SELLER_TIER_NOT_FOUND));
    entity.setDeleted(true);
    repository.save(entity);
  }

  /** Logic update chung cho cả nguồn CSV lẫn Oracle: upsert theo (sellerId, effectiveFrom). */
  private SellerImportResultResponse applyParsedSheet(ParsedSellerSheet parsed, boolean isOracle) {
    // Gom nhóm theo (sellerId, effectiveFrom) để tránh trùng khóa tự sinh / trùng trong lô
    Map<String, SellerTierRow> uniqueRows = new LinkedHashMap<>();
    for (SellerTierRow row : parsed.rows()) {
      String key = makeKey(row.sellerId(), row.effectiveFrom());
      uniqueRows.put(key, row);
    }

    List<SellerTierRow> rows = new ArrayList<>(uniqueRows.values());
    int total = parsed.rows().size() + parsed.skipped();

    // KHÔNG có dòng hợp lệ nào ⇒ DỪNG, không đụng vào dữ liệu.
    //
    // Trước đây nhánh này rơi xuống closeAllActiveTiers/resetAllNewActiveTiers, tức "không seller
    // nào còn tier" → đóng sạch mọi kỳ tier đang hiệu lực và vẫn trả HTTP 200. Chọn nhầm file (hoặc
    // Oracle lỗi trả về rỗng) là mất dữ liệu mà không có một cảnh báo nào.
    //
    // Xoá toàn bộ tier là việc quá nghiêm trọng để suy ra từ một file rỗng; nếu thật sự cần thì
    // phải là một thao tác riêng, có xác nhận rõ ràng.
    if (rows.isEmpty()) {
      throw new BusinessException(
          ErrorCode.SELLER_IMPORT_EMPTY,
          isOracle
              ? "Oracle không trả về dòng tier nào. Không thay đổi dữ liệu — kiểm tra lại kết nối"
                  + " hoặc điều kiện truy vấn."
              : "File không có dòng tier hợp lệ nào (đọc được " + total + " dòng, bỏ qua "
                  + parsed.skipped() + "). Không thay đổi dữ liệu — kiểm tra lại đúng file và"
                  + " đúng định dạng cột chưa.");
    }

    int updated = 0;
    int inserted = 0;
    int skipped =
        parsed.skipped() + (parsed.rows().size() - rows.size()); // tính cả trùng lặp trong file

    TransactionTemplate tx = new TransactionTemplate(transactionManager);
    for (int from = 0; from < rows.size(); from += CHUNK_SIZE) {
      List<SellerTierRow> chunk = rows.subList(from, Math.min(from + CHUNK_SIZE, rows.size()));
      int[] res = tx.execute(s -> upsertChunk(chunk));
      if (res != null) {
        updated += res[0];
        inserted += res[1];
      }
    }

    List<String> importedSellerIds = rows.stream().map(SellerTierRow::sellerId).distinct().toList();

    LocalDateTime minEffectiveFrom;
    if (isOracle) {
      minEffectiveFrom = LocalDate.now().withDayOfMonth(1).atStartOfDay();
    } else {
      minEffectiveFrom = rows.stream()
          .map(SellerTierRow::effectiveFrom)
          .filter(java.util.Objects::nonNull)
          .min(LocalDateTime::compareTo)
          .orElse(LocalDate.now().withDayOfMonth(1).atStartOfDay());
    }

    LocalDateTime closeDate = minEffectiveFrom.minusDays(1).toLocalDate().atStartOfDay();

    // importedSellerIds chắc chắn không rỗng (đã chặn ở trên), nên không còn nhánh "đóng tất cả".
    tx.executeWithoutResult(
        status -> {
          repository.closeActiveTiersForSellersNotIn(importedSellerIds, closeDate, minEffectiveFrom);
          repository.resetNewActiveTiersForSellersNotIn(importedSellerIds, minEffectiveFrom);
        });

    return new SellerImportResultResponse(total, skipped, updated, inserted);
  }

  private int[] upsertChunk(List<SellerTierRow> chunk) {
    List<String> sellerIds = chunk.stream().map(SellerTierRow::sellerId).distinct().toList();
    List<SellerTierHistory> existingEntities = repository.findBySellerIdIn(sellerIds);

    Map<String, List<SellerTierHistory>> existingMap = new HashMap<>();
    for (SellerTierHistory h : existingEntities) {
      String key = makeKey(h.getSellerId(), h.getEffectiveFrom());
      existingMap.computeIfAbsent(key, k -> new ArrayList<>()).add(h);
    }

    List<SellerTierHistory> toSave = new ArrayList<>();
    List<SellerTierHistory> toDelete = new ArrayList<>();
    int updated = 0;
    int inserted = 0;

    for (SellerTierRow row : chunk) {
      String key = makeKey(row.sellerId(), row.effectiveFrom());
      List<SellerTierHistory> entities = existingMap.get(key);
      SellerTierHistory entity = null;
      if (entities != null && !entities.isEmpty()) {
        entity = entities.get(0);
        entity.setSellerName(row.sellerName());
        entity.setSellerEmail(row.sellerEmail());
        entity.setTier(row.tier());
        entity.setEffectiveTo(row.effectiveTo());
        entity.setEffectiveFrom(row.effectiveFrom());
        entity.setDeleted(false); // import lại đúng → hồi sinh kỳ tier từng bị xoá mềm
        updated++;
        if (entities.size() > 1) {
          toDelete.addAll(entities.subList(1, entities.size()));
        }
      } else {
        entity =
            SellerTierHistory.builder()
                .sellerId(row.sellerId())
                .sellerName(row.sellerName())
                .sellerEmail(row.sellerEmail())
                .tier(row.tier())
                .effectiveFrom(row.effectiveFrom())
                .effectiveTo(row.effectiveTo())
                .build();
        inserted++;
      }
      toSave.add(entity);
    }
    // Đóng kỳ cũ CHỒNG LẤN trong cùng seller (giữ đa kỳ, chỉ chỉnh effective_to để không 2 kỳ cùng
    // phủ 1 ngày). findBySellerIdIn ở trên đã nạp TRỌN BỘ kỳ của các seller trong chunk nên xét đủ.
    closeOverlappingPeriods(existingEntities, toSave, toDelete);
    if (!toDelete.isEmpty()) {
      repository.deleteAll(toDelete);
    }
    repository.saveAll(toSave);
    return new int[] {updated, inserted};
  }

  /**
   * Chống CHỒNG LẤN kỳ tier trong cùng 1 seller: sắp theo {@code effective_from} tăng dần rồi "đóng"
   * kỳ TRƯỚC (đặt {@code effective_to} = trọn ngày TRƯỚC ngày kỳ SAU bắt đầu) nếu 2 kỳ cùng phủ 1
   * ngày. Kỳ có {@code effective_from} mới hơn THẮNG phần giao — đồng nhất với cách đối soát chọn tier
   * (lấy kỳ effective_from lớn nhất). Xét existing (chưa bị xoá) + kỳ mới insert; so ở mức NGÀY.
   */
  private static void closeOverlappingPeriods(
      List<SellerTierHistory> existing,
      List<SellerTierHistory> toSave,
      List<SellerTierHistory> toDelete) {
    Set<Long> deletedIds = new HashSet<>();
    for (SellerTierHistory h : toDelete) {
      if (h.getId() != null) {
        deletedIds.add(h.getId());
      }
    }
    // Nhận diện theo THAM CHIẾU (không dùng equals theo id — kỳ mới id=null sẽ "bằng nhau").
    Set<SellerTierHistory> inSave = Collections.newSetFromMap(new IdentityHashMap<>());
    inSave.addAll(toSave);
    Map<String, List<SellerTierHistory>> bySeller = new HashMap<>();
    for (SellerTierHistory h : existing) {
      if (h.getId() == null || !deletedIds.contains(h.getId())) {
        bySeller.computeIfAbsent(h.getSellerId(), k -> new ArrayList<>()).add(h);
      }
    }
    for (SellerTierHistory h : toSave) {
      if (h.getId() == null) { // kỳ MỚI insert (existing chưa có)
        bySeller.computeIfAbsent(h.getSellerId(), k -> new ArrayList<>()).add(h);
      }
    }
    for (List<SellerTierHistory> periods : bySeller.values()) {
      if (periods.size() < 2) {
        continue;
      }
      periods.sort(
          Comparator.comparing(
              SellerTierHistory::getEffectiveFrom, Comparator.nullsFirst(Comparator.naturalOrder())));
      for (int i = 0; i + 1 < periods.size(); i++) {
        SellerTierHistory prev = periods.get(i);
        SellerTierHistory next = periods.get(i + 1);
        if (next.getEffectiveFrom() == null) {
          continue; // không có mốc để đóng
        }
        LocalDate nextFrom = next.getEffectiveFrom().toLocalDate();
        boolean overlap =
            prev.getEffectiveTo() == null || !prev.getEffectiveTo().toLocalDate().isBefore(nextFrom);
        if (!overlap) {
          continue;
        }
        LocalDateTime newTo = nextFrom.minusDays(1).atStartOfDay();
        // Không đóng nếu làm kỳ trước RỖNG (kết thúc trước cả lúc bắt đầu, theo ngày).
        if (prev.getEffectiveFrom() != null
            && newTo.toLocalDate().isBefore(prev.getEffectiveFrom().toLocalDate())) {
          continue;
        }
        prev.setEffectiveTo(newTo);
        if (inSave.add(prev)) { // kỳ existing chưa nằm trong toSave → thêm để lưu (1 lần saveAll)
          toSave.add(prev);
        }
      }
    }
  }

  /** Parse "yyyy-MM" → YearMonth; blank/không hợp lệ → null (bỏ lọc tháng). */
  private static java.time.YearMonth parseMonth(String month) {
    if (month == null || month.isBlank()) {
      return null;
    }
    try {
      return java.time.YearMonth.parse(month.trim());
    } catch (java.time.format.DateTimeParseException e) {
      return null;
    }
  }

  private String makeKey(String sellerId, LocalDateTime effectiveFrom) {
    if (effectiveFrom == null) {
      return sellerId + "|null";
    }
    return sellerId + "|" + effectiveFrom.toLocalDate().toString();
  }
}

package com.leadsgen.accounting.seller;

import com.leadsgen.accounting.seller.domain.SellerTierHistory;
import com.leadsgen.accounting.seller.dto.SellerImportResultResponse;
import com.leadsgen.accounting.seller.dto.SellerTierPageResponse;
import com.leadsgen.accounting.seller.dto.SellerTierResponse;
import com.leadsgen.accounting.seller.dto.SellerTierRow;
import com.leadsgen.accounting.seller.parse.SellerTierParser;
import com.leadsgen.accounting.seller.parse.SellerTierParser.ParsedSellerSheet;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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

  private final SellerTierHistoryRepository repository;
  private final SellerTierParser parser;
  private final PlatformTransactionManager transactionManager;

  @Override
  @Transactional(readOnly = true)
  public SellerTierPageResponse listTiers(int page, int size, String q, Integer tier) {
    String query = (q == null || q.isBlank()) ? null : q.trim();
    Pageable pageable =
        PageRequest.of(
            page, size, Sort.by("sellerId").and(Sort.by(Sort.Direction.DESC, "effectiveFrom")));
    Page<SellerTierHistory> result = repository.search(query, tier, pageable);
    return new SellerTierPageResponse(
        result.getContent().stream().map(SellerTierResponse::from).toList(),
        result.getNumber(),
        result.getSize(),
        result.getTotalElements(),
        result.getTotalPages());
  }

  @Override
  public SellerImportResultResponse importSellers(byte[] content) {
    ParsedSellerSheet parsed = parser.parse(content);

    // Gom nhóm theo (sellerId, effectiveFrom) để tránh trùng khóa tự sinh / trùng trong lô
    Map<String, SellerTierRow> uniqueRows = new LinkedHashMap<>();
    for (SellerTierRow row : parsed.rows()) {
      String key = makeKey(row.sellerId(), row.effectiveFrom());
      uniqueRows.put(key, row);
    }

    List<SellerTierRow> rows = new ArrayList<>(uniqueRows.values());
    int total = parsed.rows().size() + parsed.skipped();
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
    tx.executeWithoutResult(
        status -> {
          if (importedSellerIds.isEmpty()) {
            repository.resetAllTiersToZero();
          } else {
            repository.resetTiersForSellersNotIn(importedSellerIds);
          }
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
    if (!toDelete.isEmpty()) {
      repository.deleteAll(toDelete);
    }
    repository.saveAll(toSave);
    return new int[] {updated, inserted};
  }

  private String makeKey(String sellerId, LocalDateTime effectiveFrom) {
    if (effectiveFrom == null) {
      return sellerId + "|null";
    }
    return sellerId + "|" + effectiveFrom.toLocalDate().toString();
  }
}

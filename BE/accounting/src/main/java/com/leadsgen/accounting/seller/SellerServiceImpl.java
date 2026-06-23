package com.leadsgen.accounting.seller;

import com.leadsgen.accounting.seller.domain.SellerTierHistory;
import com.leadsgen.accounting.seller.dto.SellerTierPageResponse;
import com.leadsgen.accounting.seller.dto.SellerTierResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SellerServiceImpl implements SellerService {

  private final SellerTierHistoryRepository repository;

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
}

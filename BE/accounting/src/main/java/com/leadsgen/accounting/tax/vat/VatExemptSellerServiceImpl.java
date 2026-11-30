package com.leadsgen.accounting.tax.vat;

import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import com.leadsgen.accounting.tax.vat.domain.VatExemptSeller;
import com.leadsgen.accounting.tax.vat.dto.CreateVatExemptSellerRequest;
import com.leadsgen.accounting.tax.vat.dto.VatExemptSellerResponse;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class VatExemptSellerServiceImpl implements VatExemptSellerService {

  private static final Logger log = LoggerFactory.getLogger(VatExemptSellerServiceImpl.class);

  /** Trạng thái nghiệp vụ của seller miễn VAT. */
  private static final String STATE_APPROVED = "approved";

  private static final String STATE_DELETED = "deleted";

  private final VatExemptSellerRepository repository;

  @Override
  @Transactional(readOnly = true)
  public List<VatExemptSellerResponse> listApproved() {
    return repository.findByStateOrderByCompanyAsc(STATE_APPROVED).stream()
        .map(VatExemptSellerResponse::from)
        .toList();
  }

  @Override
  @Transactional
  public VatExemptSellerResponse softDelete(String id) {
    VatExemptSeller entity =
        repository
            .findById(id)
            .orElseThrow(() -> new BusinessException(ErrorCode.VAT_EXEMPT_SELLER_NOT_FOUND));
    entity.setState(STATE_DELETED);
    repository.save(entity);
    log.info("Xoá mềm seller miễn VAT id={}", id);
    return VatExemptSellerResponse.from(entity);
  }

  @Override
  @Transactional
  public VatExemptSellerResponse addManual(CreateVatExemptSellerRequest request) {
    String userId = request.userId().trim();
    if (repository.existsByUserIdAndState(userId, STATE_APPROVED)) {
      throw new BusinessException(ErrorCode.VAT_EXEMPT_SELLER_USER_EXISTS);
    }
    VatExemptSeller entity =
        VatExemptSeller.builder()
            .id(UUID.randomUUID().toString())
            .userId(userId)
            .vatNumber(blankToNull(request.vatNumber()))
            .countryCode(blankToNull(request.countryCode()))
            .company(blankToNull(request.company()))
            .valid(true)
            .state(STATE_APPROVED)
            .build();
    repository.save(entity);
    log.info("Thêm seller miễn VAT thủ công userId={}", userId);
    return VatExemptSellerResponse.from(entity);
  }

  private static String blankToNull(String s) {
    if (s == null) {
      return null;
    }
    String trimmed = s.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }
}

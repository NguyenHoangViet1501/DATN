package com.leadsgen.accounting.tax.vat;

import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import com.leadsgen.accounting.tax.vat.domain.VatExemptSeller;
import com.leadsgen.accounting.tax.vat.dto.CreateVatExemptSellerRequest;
import com.leadsgen.accounting.tax.vat.dto.VatExemptPreviewResponse;
import com.leadsgen.accounting.tax.vat.dto.VatExemptSellerResponse;
import com.leadsgen.accounting.tax.vat.dto.VatExemptSellerRow;
import com.leadsgen.accounting.tax.vat.dto.VatExemptSyncResultResponse;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class VatExemptSellerServiceImpl implements VatExemptSellerService {

  private static final Logger log = LoggerFactory.getLogger(VatExemptSellerServiceImpl.class);

  /** Trạng thái nghiệp vụ (khớp cột S_STATE nguồn). */
  private static final String STATE_APPROVED = "approved";

  private static final String STATE_DELETED = "deleted";

  /** Cắt số dòng xem trước để payload nhẹ (master ~vài chục dòng nên hiếm khi chạm). */
  private static final int PREVIEW_CAP = 100;

  private final VatExemptSellerRepository repository;
  private final OracleVatExemptSource oracleVatExemptSource;

  @Override
  @Transactional(readOnly = true)
  public List<VatExemptSellerResponse> listApproved() {
    return repository.findByStateOrderByCompanyAsc(STATE_APPROVED).stream()
        .map(VatExemptSellerResponse::from)
        .toList();
  }

  @Override
  @Transactional(readOnly = true)
  public VatExemptPreviewResponse previewOracleSync() {
    Map<String, VatExemptSellerRow> uniqueRows = uniqueById(oracleVatExemptSource.query());
    Map<String, VatExemptSeller> existing = existingById(uniqueRows.keySet());

    int willInsert = 0;
    int willUpdate = 0;
    for (String id : uniqueRows.keySet()) {
      if (existing.containsKey(id)) {
        willUpdate++;
      } else {
        willInsert++;
      }
    }
    int willDelete = (int) countApprovedNotIn(uniqueRows.keySet());

    List<VatExemptPreviewResponse.Row> rows =
        uniqueRows.values().stream()
            .limit(PREVIEW_CAP)
            .map(VatExemptPreviewResponse.Row::from)
            .toList();
    boolean truncated = uniqueRows.size() > PREVIEW_CAP;
    return new VatExemptPreviewResponse(
        uniqueRows.size(), willInsert, willUpdate, willDelete, truncated, rows);
  }

  @Override
  @Transactional
  public VatExemptSyncResultResponse syncFromOracle() {
    Map<String, VatExemptSellerRow> uniqueRows = uniqueById(oracleVatExemptSource.query());
    Map<String, VatExemptSeller> existing = existingById(uniqueRows.keySet());

    int inserted = 0;
    int updated = 0;
    for (VatExemptSellerRow row : uniqueRows.values()) {
      VatExemptSeller entity = existing.get(row.id());
      if (entity == null) {
        entity = new VatExemptSeller();
        entity.setId(row.id());
        inserted++;
      } else {
        updated++;
      }
      apply(entity, row);
      entity.setState(STATE_APPROVED);
      repository.save(entity);
    }

    // Seller approved cũ không còn trong tập Oracle mới → chuyển 'deleted' (xoá mềm).
    int deleted = 0;
    for (VatExemptSeller old : repository.findByState(STATE_APPROVED)) {
      if (!uniqueRows.containsKey(old.getId())) {
        old.setState(STATE_DELETED);
        repository.save(old);
        deleted++;
      }
    }

    log.info(
        "Đồng bộ seller miễn VAT từ Oracle: total={}, inserted={}, updated={}, deleted={}",
        uniqueRows.size(),
        inserted,
        updated,
        deleted);
    return new VatExemptSyncResultResponse(uniqueRows.size(), inserted, updated, deleted);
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

  /** Gom dòng Oracle theo S_ID (Oracle có thể trả trùng) — dòng sau ghi đè dòng trước. */
  private static Map<String, VatExemptSellerRow> uniqueById(List<VatExemptSellerRow> rows) {
    return rows.stream()
        .collect(
            Collectors.toMap(
                VatExemptSellerRow::id, Function.identity(), (first, second) -> second,
                LinkedHashMap::new));
  }

  private Map<String, VatExemptSeller> existingById(java.util.Collection<String> ids) {
    return repository.findAllById(ids).stream()
        .collect(Collectors.toMap(VatExemptSeller::getId, Function.identity()));
  }

  private long countApprovedNotIn(java.util.Set<String> oracleIds) {
    return repository.findByState(STATE_APPROVED).stream()
        .filter(e -> !oracleIds.contains(e.getId()))
        .count();
  }

  /** Ghi các trường từ dòng Oracle vào entity (không đụng id/version/timestamp/state). */
  private static void apply(VatExemptSeller entity, VatExemptSellerRow row) {
    entity.setUserId(row.userId());
    entity.setVatNumber(row.vatNumber());
    entity.setCountryCode(row.countryCode());
    entity.setCompany(row.company());
    entity.setValid(row.valid());
    entity.setSourceCreated(row.sourceCreated());
    entity.setSourceUpdated(row.sourceUpdated());
  }

  private static String blankToNull(String s) {
    if (s == null) {
      return null;
    }
    String trimmed = s.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }
}

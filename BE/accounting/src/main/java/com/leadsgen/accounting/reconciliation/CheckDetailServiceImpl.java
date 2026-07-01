package com.leadsgen.accounting.reconciliation;

import com.leadsgen.accounting.reconciliation.domain.CheckDetailNote;
import com.leadsgen.accounting.reconciliation.domain.OrderReconciliationResult;
import com.leadsgen.accounting.reconciliation.dto.CheckDetailRow;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dựng báo cáo "Check detail" từ snapshot đối soát theo order ({@link OrderReconciliationResult}).
 * Cột sup gom theo TAG xưởng (dùng chung {@link FactorySupResolver} với báo cáo nhóm xưởng): TSC +
 * TSC TTS → "TSC", tag Grand → "MadEngine". CMS dùng cùng định nghĩa báo cáo Seller
 * (seller_paid_system + scan_self).
 */
@Service
@RequiredArgsConstructor
public class CheckDetailServiceImpl implements CheckDetailService {

  private final OrderReconciliationResultRepository resultRepository;
  private final FactorySupResolver supResolver;
  private final CheckDetailNoteRepository noteRepository;

  @Override
  @Transactional(readOnly = true)
  public List<CheckDetailRow> getCheckDetail(UUID jobId, LocalDate from, LocalDate to) {
    FactorySupResolver.Resolver sup = supResolver.snapshot();
    // Note nhập tay theo order (nếu có) đè lên note đối soát mặc định.
    Map<String, String> notes =
        noteRepository.findByJobId(jobId).stream()
            .collect(
                Collectors.toMap(
                    CheckDetailNote::getOrderId,
                    n -> n.getNote() == null ? "" : n.getNote(),
                    (a, b) -> a));
    return resultRepository.findByJobId(jobId).stream()
        .filter(r -> inRange(r, from, to))
        .sorted(Comparator.comparing(OrderReconciliationResult::getOrderId))
        .map(r -> toRow(r, sup, notes))
        .toList();
  }

  @Override
  @Transactional
  public void saveNote(UUID jobId, String orderId, String note) {
    String trimmed = note == null ? null : note.strip();
    CheckDetailNote entity =
        noteRepository
            .findByJobIdAndOrderId(jobId, orderId)
            .orElseGet(() -> CheckDetailNote.builder().jobId(jobId).orderId(orderId).build());
    entity.setNote(trimmed);
    noteRepository.save(entity);
  }

  @Override
  @Transactional(readOnly = true)
  public byte[] exportXlsx(UUID jobId, LocalDate from, LocalDate to) {
    return CheckDetailXlsxWriter.build(getCheckDetail(jobId, from, to));
  }

  /** Đơn nằm trong khoảng payment_date [from, to] (theo NGÀY); from/to null = không giới hạn. */
  private static boolean inRange(OrderReconciliationResult r, LocalDate from, LocalDate to) {
    if (from == null && to == null) {
      return true;
    }
    if (r.getPaymentDate() == null) {
      return false; // có lọc ngày mà đơn không có payment_date → loại
    }
    LocalDate d = r.getPaymentDate().toLocalDate();
    if (from != null && d.isBefore(from)) {
      return false;
    }
    return to == null || !d.isAfter(to);
  }

  private CheckDetailRow toRow(
      OrderReconciliationResult r, FactorySupResolver.Resolver sup, Map<String, String> notes) {
    BigDecimal self = scale2(r.getBuyerPaidSelf());
    BigDecimal actual = r.getBuyerPaidActual() == null ? null : scale2(r.getBuyerPaidActual());
    BigDecimal scan = scale2(r.getScanSelf());
    BigDecimal cms = scale2(nz(r.getSellerPaidSystem()).add(nz(r.getScanSelf())));
    BigDecimal cl = actual == null ? null : scale2(actual.subtract(self));
    BigDecimal diffSelfCms = scale2(self.subtract(cms));
    // Note đã sửa tay (có trong map, kể cả rỗng) đè; chưa sửa → note đối soát mặc định.
    String note = notes.getOrDefault(r.getOrderId(), r.getNote());
    return new CheckDetailRow(
        r.getOrderId(),
        r.getSellerId(),
        self,
        actual,
        cl,
        self, // tổng paid tự tính đã bao gồm fee (2 cột phí = 0)
        cms,
        diffSelfCms,
        note,
        r.getPaymentDate(),
        sup.resolve(r.getPartnerName()),
        scan,
        scale2(r.getDiscount()),
        scale2(r.getSellerPaidSystem()));
  }

  private static BigDecimal nz(BigDecimal v) {
    return v == null ? BigDecimal.ZERO : v;
  }

  private static BigDecimal scale2(BigDecimal v) {
    return (v == null ? BigDecimal.ZERO : v).setScale(2, RoundingMode.HALF_UP);
  }
}

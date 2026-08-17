package com.leadsgen.accounting.reconciliation;

import com.leadsgen.accounting.reconciliation.domain.CheckDetailNote;
import com.leadsgen.accounting.reconciliation.domain.OrderReconciliationResult;
import com.leadsgen.accounting.reconciliation.dto.CheckDetailFilter;
import com.leadsgen.accounting.reconciliation.dto.CheckDetailPageResponse;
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
 * (seller_paid_system + scan_self) — TRỪ đơn mà report đã gộp sẵn ProActive vào SELLER_PAID, xem
 * {@link #reportSellerPaidIncludesScan}.
 */
@Service
@RequiredArgsConstructor
public class CheckDetailServiceImpl implements CheckDetailService {

  /** Dung sai so tiền (như đối soát) khi nhận diện report đã gộp ProActive chưa. */
  private static final BigDecimal TOLERANCE = new BigDecimal("0.01");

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
  @Transactional(readOnly = true)
  public CheckDetailPageResponse getCheckDetailPaged(
      UUID jobId,
      CheckDetailFilter filter,
      int page,
      int size) {
    List<CheckDetailRow> all = getCheckDetail(jobId, filter.from(), filter.to());

    java.util.function.Predicate<CheckDetailRow> pSearch = r -> {
      if (filter.search() == null || filter.search().strip().isEmpty()) return true;
      String q = filter.search().strip().toLowerCase();
      return r.orderId() != null && r.orderId().toLowerCase().contains(q);
    };

    java.util.Set<String> sellerIdSet = filter.sellerIds() == null || filter.sellerIds().isEmpty() ? null : new java.util.HashSet<>(filter.sellerIds());
    java.util.function.Predicate<CheckDetailRow> pSellerId = r -> 
        sellerIdSet == null || sellerIdSet.contains(r.sellerId() == null ? "" : r.sellerId());

    java.util.Set<String> noteSet = filter.notes() == null || filter.notes().isEmpty() ? null : new java.util.HashSet<>(filter.notes());
    java.util.function.Predicate<CheckDetailRow> pNote = r -> 
        noteSet == null || noteSet.contains(r.note() == null ? "" : r.note());

    java.util.Set<String> supSet = filter.sups() == null || filter.sups().isEmpty() ? null : new java.util.HashSet<>(filter.sups());
    java.util.function.Predicate<CheckDetailRow> pSup = r -> 
        supSet == null || supSet.contains(r.sup() == null ? "" : r.sup());

    java.util.Set<LocalDate> paymentDateSet = filter.paymentDates() == null || filter.paymentDates().isEmpty() ? null : new java.util.HashSet<>(filter.paymentDates());
    java.util.function.Predicate<CheckDetailRow> pPaymentDate = r -> 
        paymentDateSet == null || (r.paymentDate() != null && paymentDateSet.contains(r.paymentDate().toLocalDate()));

    java.util.Set<BigDecimal> buyerPaidSelfSet = normalizeSet(filter.buyerPaidSelfs());
    java.util.function.Predicate<CheckDetailRow> pBuyerPaidSelf = r -> 
        buyerPaidSelfSet == null || buyerPaidSelfSet.contains(scale2(r.buyerPaidSelf()));

    java.util.Set<BigDecimal> buyerPaidActualSet = normalizeSet(filter.buyerPaidActuals());
    java.util.function.Predicate<CheckDetailRow> pBuyerPaidActual = r -> 
        buyerPaidActualSet == null || buyerPaidActualSet.contains(scale2(r.buyerPaidActual()));

    java.util.Set<BigDecimal> clSet = normalizeSet(filter.cls());
    java.util.function.Predicate<CheckDetailRow> pCl = r -> 
        clSet == null || clSet.contains(scale2(r.cl()));

    java.util.Set<BigDecimal> totalSelfWithFeeSet = normalizeSet(filter.totalSelfWithFees());
    java.util.function.Predicate<CheckDetailRow> pTotalSelfWithFee = r -> 
        totalSelfWithFeeSet == null || totalSelfWithFeeSet.contains(scale2(r.totalSelfWithFee()));

    java.util.Set<BigDecimal> buyerPaidCmsSet = normalizeSet(filter.buyerPaidCmss());
    java.util.function.Predicate<CheckDetailRow> pBuyerPaidCms = r -> 
        buyerPaidCmsSet == null || buyerPaidCmsSet.contains(scale2(r.buyerPaidCms()));

    java.util.Set<BigDecimal> diffSelfCmsSet = normalizeSet(filter.diffSelfCmss());
    java.util.function.Predicate<CheckDetailRow> pDiffSelfCms = r -> 
        diffSelfCmsSet == null || diffSelfCmsSet.contains(scale2(r.diffSelfCms()));

    java.util.Set<BigDecimal> scanlabelSet = normalizeSet(filter.scanlabels());
    java.util.function.Predicate<CheckDetailRow> pScanlabel = r -> 
        scanlabelSet == null || scanlabelSet.contains(scale2(r.scanlabel()));

    java.util.Set<BigDecimal> discountSet = normalizeSet(filter.discounts());
    java.util.function.Predicate<CheckDetailRow> pDiscount = r -> 
        discountSet == null || discountSet.contains(scale2(r.discount()));

    java.util.Set<BigDecimal> sellerPaidReportSet = normalizeSet(filter.sellerPaidReports());
    java.util.function.Predicate<CheckDetailRow> pSellerPaidReport = r -> 
        sellerPaidReportSet == null || sellerPaidReportSet.contains(scale2(r.sellerPaidReport()));

    // 1. Trích xuất các tùy chọn lọc độc nhất của từng cột với nguyên tắc lọc chéo loại trừ (Excel-like)
    List<String> allSellerIds = all.stream()
        .filter(pSearch).filter(pNote).filter(pSup).filter(pPaymentDate)
        .filter(pBuyerPaidSelf).filter(pBuyerPaidActual).filter(pCl).filter(pTotalSelfWithFee)
        .filter(pBuyerPaidCms).filter(pDiffSelfCms).filter(pScanlabel).filter(pDiscount).filter(pSellerPaidReport)
        .map(r -> r.sellerId() == null ? "" : r.sellerId())
        .distinct().sorted().toList();

    List<String> allNotes = all.stream()
        .filter(pSearch).filter(pSellerId).filter(pSup).filter(pPaymentDate)
        .filter(pBuyerPaidSelf).filter(pBuyerPaidActual).filter(pCl).filter(pTotalSelfWithFee)
        .filter(pBuyerPaidCms).filter(pDiffSelfCms).filter(pScanlabel).filter(pDiscount).filter(pSellerPaidReport)
        .map(r -> r.note() == null ? "" : r.note())
        .distinct().sorted().toList();

    List<String> allSups = all.stream()
        .filter(pSearch).filter(pSellerId).filter(pNote).filter(pPaymentDate)
        .filter(pBuyerPaidSelf).filter(pBuyerPaidActual).filter(pCl).filter(pTotalSelfWithFee)
        .filter(pBuyerPaidCms).filter(pDiffSelfCms).filter(pScanlabel).filter(pDiscount).filter(pSellerPaidReport)
        .map(r -> r.sup() == null ? "" : r.sup())
        .distinct().sorted().toList();

    List<LocalDate> allPaymentDates = all.stream()
        .filter(pSearch).filter(pSellerId).filter(pNote).filter(pSup)
        .filter(pBuyerPaidSelf).filter(pBuyerPaidActual).filter(pCl).filter(pTotalSelfWithFee)
        .filter(pBuyerPaidCms).filter(pDiffSelfCms).filter(pScanlabel).filter(pDiscount).filter(pSellerPaidReport)
        .map(r -> r.paymentDate() != null ? r.paymentDate().toLocalDate() : null)
        .filter(java.util.Objects::nonNull)
        .distinct().sorted().toList();

    List<BigDecimal> allBuyerPaidSelfs = all.stream()
        .filter(pSearch).filter(pSellerId).filter(pNote).filter(pSup).filter(pPaymentDate)
        .filter(pBuyerPaidActual).filter(pCl).filter(pTotalSelfWithFee)
        .filter(pBuyerPaidCms).filter(pDiffSelfCms).filter(pScanlabel).filter(pDiscount).filter(pSellerPaidReport)
        .map(r -> scale2(r.buyerPaidSelf()))
        .distinct().sorted().toList();

    List<BigDecimal> allBuyerPaidActuals = all.stream()
        .filter(pSearch).filter(pSellerId).filter(pNote).filter(pSup).filter(pPaymentDate)
        .filter(pBuyerPaidSelf).filter(pCl).filter(pTotalSelfWithFee)
        .filter(pBuyerPaidCms).filter(pDiffSelfCms).filter(pScanlabel).filter(pDiscount).filter(pSellerPaidReport)
        .map(r -> scale2(r.buyerPaidActual()))
        .distinct().sorted().toList();

    List<BigDecimal> allCls = all.stream()
        .filter(pSearch).filter(pSellerId).filter(pNote).filter(pSup).filter(pPaymentDate)
        .filter(pBuyerPaidSelf).filter(pBuyerPaidActual).filter(pTotalSelfWithFee)
        .filter(pBuyerPaidCms).filter(pDiffSelfCms).filter(pScanlabel).filter(pDiscount).filter(pSellerPaidReport)
        .map(r -> scale2(r.cl()))
        .distinct().sorted().toList();

    List<BigDecimal> allTotalSelfWithFees = all.stream()
        .filter(pSearch).filter(pSellerId).filter(pNote).filter(pSup).filter(pPaymentDate)
        .filter(pBuyerPaidSelf).filter(pBuyerPaidActual).filter(pCl)
        .filter(pBuyerPaidCms).filter(pDiffSelfCms).filter(pScanlabel).filter(pDiscount).filter(pSellerPaidReport)
        .map(r -> scale2(r.totalSelfWithFee()))
        .distinct().sorted().toList();

    List<BigDecimal> allBuyerPaidCmss = all.stream()
        .filter(pSearch).filter(pSellerId).filter(pNote).filter(pSup).filter(pPaymentDate)
        .filter(pBuyerPaidSelf).filter(pBuyerPaidActual).filter(pCl).filter(pTotalSelfWithFee)
        .filter(pDiffSelfCms).filter(pScanlabel).filter(pDiscount).filter(pSellerPaidReport)
        .map(r -> scale2(r.buyerPaidCms()))
        .distinct().sorted().toList();

    List<BigDecimal> allDiffSelfCmss = all.stream()
        .filter(pSearch).filter(pSellerId).filter(pNote).filter(pSup).filter(pPaymentDate)
        .filter(pBuyerPaidSelf).filter(pBuyerPaidActual).filter(pCl).filter(pTotalSelfWithFee)
        .filter(pBuyerPaidCms).filter(pScanlabel).filter(pDiscount).filter(pSellerPaidReport)
        .map(r -> scale2(r.diffSelfCms()))
        .distinct().sorted().toList();

    List<BigDecimal> allScanlabels = all.stream()
        .filter(pSearch).filter(pSellerId).filter(pNote).filter(pSup).filter(pPaymentDate)
        .filter(pBuyerPaidSelf).filter(pBuyerPaidActual).filter(pCl).filter(pTotalSelfWithFee)
        .filter(pBuyerPaidCms).filter(pDiffSelfCms).filter(pDiscount).filter(pSellerPaidReport)
        .map(r -> scale2(r.scanlabel()))
        .distinct().sorted().toList();

    List<BigDecimal> allDiscounts = all.stream()
        .filter(pSearch).filter(pSellerId).filter(pNote).filter(pSup).filter(pPaymentDate)
        .filter(pBuyerPaidSelf).filter(pBuyerPaidActual).filter(pCl).filter(pTotalSelfWithFee)
        .filter(pBuyerPaidCms).filter(pDiffSelfCms).filter(pScanlabel).filter(pSellerPaidReport)
        .map(r -> scale2(r.discount()))
        .distinct().sorted().toList();

    List<BigDecimal> allSellerPaidReports = all.stream()
        .filter(pSearch).filter(pSellerId).filter(pNote).filter(pSup).filter(pPaymentDate)
        .filter(pBuyerPaidSelf).filter(pBuyerPaidActual).filter(pCl).filter(pTotalSelfWithFee)
        .filter(pBuyerPaidCms).filter(pDiffSelfCms).filter(pScanlabel).filter(pDiscount)
        .map(r -> scale2(r.sellerPaidReport()))
        .distinct().sorted().toList();

    // 2. Lọc danh sách hiển thị cuối cùng theo tất cả các tiêu chí
    List<CheckDetailRow> finalRows = all.stream()
        .filter(pSearch)
        .filter(pSellerId)
        .filter(pNote)
        .filter(pSup)
        .filter(pPaymentDate)
        .filter(pBuyerPaidSelf)
        .filter(pBuyerPaidActual)
        .filter(pCl)
        .filter(pTotalSelfWithFee)
        .filter(pBuyerPaidCms)
        .filter(pDiffSelfCms)
        .filter(pScanlabel)
        .filter(pDiscount)
        .filter(pSellerPaidReport)
        .toList();

    long total = finalRows.size();
    int totalPages = (int) Math.ceil((double) total / size);
    int fromIdx = Math.min(page * size, finalRows.size());
    int toIdx = Math.min(fromIdx + size, finalRows.size());
    List<CheckDetailRow> items = finalRows.subList(fromIdx, toIdx);

    // Grand totals trên danh sách đã lọc cuối cùng
    CheckDetailPageResponse.GrandTotals grandTotals = computeGrandTotals(finalRows);
    return new CheckDetailPageResponse(
        items, page, size, total, totalPages, grandTotals,
        allSellerIds, allNotes, allSups, allPaymentDates,
        allBuyerPaidSelfs, allBuyerPaidActuals, allCls, allTotalSelfWithFees,
        allBuyerPaidCmss, allDiffSelfCmss, allScanlabels, allDiscounts, allSellerPaidReports);
  }

  private static java.util.Set<BigDecimal> normalizeSet(List<BigDecimal> list) {
    if (list == null || list.isEmpty()) return null;
    return list.stream()
        .map(v -> v == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP) : v.setScale(2, RoundingMode.HALF_UP))
        .collect(Collectors.toSet());
  }

  /** Cộng dồn các cột tiền trên toàn bộ danh sách (null → 0). */
  private static CheckDetailPageResponse.GrandTotals computeGrandTotals(List<CheckDetailRow> rows) {
    BigDecimal buyerPaidSelf = BigDecimal.ZERO;
    BigDecimal buyerPaidActual = BigDecimal.ZERO;
    BigDecimal cl = BigDecimal.ZERO;
    BigDecimal totalSelfWithFee = BigDecimal.ZERO;
    BigDecimal buyerPaidCms = BigDecimal.ZERO;
    BigDecimal diffSelfCms = BigDecimal.ZERO;
    BigDecimal scanlabel = BigDecimal.ZERO;
    BigDecimal discount = BigDecimal.ZERO;
    BigDecimal sellerPaidReport = BigDecimal.ZERO;
    for (CheckDetailRow r : rows) {
      buyerPaidSelf = buyerPaidSelf.add(nz(r.buyerPaidSelf()));
      buyerPaidActual = buyerPaidActual.add(nz(r.buyerPaidActual()));
      cl = cl.add(nz(r.cl()));
      totalSelfWithFee = totalSelfWithFee.add(nz(r.totalSelfWithFee()));
      buyerPaidCms = buyerPaidCms.add(nz(r.buyerPaidCms()));
      diffSelfCms = diffSelfCms.add(nz(r.diffSelfCms()));
      scanlabel = scanlabel.add(nz(r.scanlabel()));
      discount = discount.add(nz(r.discount()));
      sellerPaidReport = sellerPaidReport.add(nz(r.sellerPaidReport()));
    }
    return new CheckDetailPageResponse.GrandTotals(
        scale2(buyerPaidSelf),
        scale2(buyerPaidActual),
        scale2(cl),
        scale2(totalSelfWithFee),
        scale2(buyerPaidCms),
        scale2(diffSelfCms),
        scale2(scanlabel),
        scale2(discount),
        scale2(sellerPaidReport));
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
    List<CheckDetailRow> rows = getCheckDetail(jobId, from, to);
    // Không có dòng nào khớp (vd lọc ngày không có đơn) → trả RỖNG để FE báo + KHÔNG tải file chỉ có
    // header.
    if (rows.isEmpty()) {
      return new byte[0];
    }
    return CheckDetailXlsxWriter.build(rows);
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
    // CMS = report SELLER_PAID + ProActive, nhưng CHỈ cộng khi report chưa gộp sẵn khoản này.
    BigDecimal cms =
        reportSellerPaidIncludesScan(r)
            ? scale2(r.getSellerPaidSystem())
            : scale2(nz(r.getSellerPaidSystem()).add(nz(r.getScanSelf())));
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

  /**
   * Report SELLER_PAID của đơn này đã GỘP SẴN phí ProActive chưa? Cùng một file report có đơn gộp
   * sẵn, có đơn chưa (vd A23195-CT-5833296 gộp: report 9.50 = base 7.00 + ship 2.00 + scan 0.50), nên
   * cộng scan vô điều kiện làm cột CMS độn thừa đúng bằng tiền ProActive và sinh chênh lệch ảo ở
   * "Chênh tự tính − CMS".
   *
   * <p>Phân biệt bằng chính số TỰ TÍNH đã khớp report: self = base + ship + tax. Report khớp
   * {@code self + scan} mà KHÔNG khớp {@code self} → report đã gộp scan → CMS = SELLER_PAID. Mọi
   * trường hợp còn lại (kể cả đơn lệch, không kết luận được) GIỮ NGUYÊN CMS = SELLER_PAID + scan.
   *
   * @return false khi chưa có giá (base null) hoặc đơn không có ProActive (scan = 0 → cộng vô hại)
   */
  private static boolean reportSellerPaidIncludesScan(OrderReconciliationResult r) {
    if (r.getBaseSelf() == null || nz(r.getScanSelf()).signum() == 0) {
      return false;
    }
    BigDecimal report = nz(r.getSellerPaidSystem());
    BigDecimal selfNoScan = nz(r.getBaseSelf()).add(nz(r.getShipSelf())).add(nz(r.getTaxSelf()));
    BigDecimal withScan = selfNoScan.add(nz(r.getScanSelf()));
    return report.subtract(withScan).abs().compareTo(TOLERANCE) <= 0
        && report.subtract(selfNoScan).abs().compareTo(TOLERANCE) > 0;
  }

  private static BigDecimal nz(BigDecimal v) {
    return v == null ? BigDecimal.ZERO : v;
  }

  private static BigDecimal scale2(BigDecimal v) {
    return (v == null ? BigDecimal.ZERO : v).setScale(2, RoundingMode.HALF_UP);
  }
}

package com.leadsgen.accounting.salereport;

import com.leadsgen.accounting.salereport.domain.SaleReportRecord;
import com.leadsgen.accounting.salereport.dto.SaleReportLineResponse;
import com.leadsgen.accounting.salereport.dto.SaleReportOrderPageResponse;
import com.leadsgen.accounting.salereport.dto.SaleReportOrderResponse;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gom line-item của 1 lần import thành order (1 order_id = 1 nhóm). Phân trang theo ORDER: lấy page
 * order_id (distinct) → fetch line-item của các order đó → gom + tính tổng để hiển thị.
 */
@Service
@RequiredArgsConstructor
public class SaleReportRecordServiceImpl implements SaleReportRecordService {

  private final SaleReportRecordRepository recordRepository;

  @Override
  @Transactional(readOnly = true)
  public SaleReportOrderPageResponse ordersForJob(
      UUID jobId,
      int page,
      int size,
      String partner,
      String status,
      String orderId,
      String sellerId,
      LocalDate from,
      LocalDate to) {
    Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "orderId"));
    String partnerFilter = blankToNull(partner);
    // payment_date là LocalDateTime → from = đầu ngày, to = đầu ngày kế tiếp (mốc loại trừ, bao
    // trọn ngày to).
    LocalDateTime fromDt = from == null ? null : from.atStartOfDay();
    LocalDateTime toDt = to == null ? null : to.plusDays(1).atStartOfDay();
    Page<String> orderIdsPage =
        recordRepository.findDistinctOrderIdsByImportJobId(
            jobId,
            partnerFilter,
            blankToNull(status),
            blankToNull(orderId),
            blankToNull(sellerId),
            fromDt,
            toDt,
            pageable);
    List<String> orderIds = orderIdsPage.getContent();

    List<SaleReportOrderResponse> items =
        orderIds.isEmpty() ? List.of() : buildOrders(jobId, orderIds);
    return new SaleReportOrderPageResponse(
        items,
        orderIdsPage.getNumber(),
        orderIdsPage.getSize(),
        orderIdsPage.getTotalElements(),
        orderIdsPage.getTotalPages());
  }

  @Override
  @Transactional(readOnly = true)
  public List<String> partnersForJob(UUID jobId) {
    return recordRepository.findDistinctPartnerNames(jobId);
  }

  /** Chuẩn hoá tham số lọc: chuỗi rỗng/blank coi như không lọc (null). */
  private static String blankToNull(String s) {
    return s == null || s.isBlank() ? null : s.trim();
  }

  /** Gom records theo order_id (giữ thứ tự trang) rồi dựng header + tổng cho mỗi order. */
  private List<SaleReportOrderResponse> buildOrders(UUID jobId, List<String> orderIds) {
    List<SaleReportRecord> records =
        recordRepository.findByImportJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
            jobId, orderIds);
    Map<String, List<SaleReportRecord>> byOrder = new LinkedHashMap<>();
    orderIds.forEach(id -> byOrder.put(id, new ArrayList<>()));
    for (SaleReportRecord r : records) {
      byOrder.computeIfAbsent(r.getOrderId(), k -> new ArrayList<>()).add(r);
    }
    List<SaleReportOrderResponse> out = new ArrayList<>(byOrder.size());
    byOrder.forEach((orderId, lines) -> out.add(toOrder(orderId, lines)));
    return out;
  }

  private static SaleReportOrderResponse toOrder(String orderId, List<SaleReportRecord> lines) {
    SaleReportRecord head = lines.get(0);
    int qtyTotal = 0;
    BigDecimal sellerPaid = BigDecimal.ZERO;
    BigDecimal baseCost = BigDecimal.ZERO;
    BigDecimal shipping = BigDecimal.ZERO;
    BigDecimal tax = BigDecimal.ZERO;
    List<SaleReportLineResponse> lineItems = new ArrayList<>(lines.size());
    for (SaleReportRecord r : lines) {
      qtyTotal += r.getQty() == null ? 0 : r.getQty();
      sellerPaid = sellerPaid.add(nz(r.getSellerPaid()));
      baseCost = baseCost.add(nz(r.getSystemBaseCost()));
      shipping = shipping.add(nz(r.getSystemShippingFee()));
      tax = tax.add(nz(r.getSystemTax()));
      lineItems.add(SaleReportLineResponse.from(r));
    }
    return new SaleReportOrderResponse(
        orderId,
        head.getSellerId(),
        head.getSellerEmail(),
        head.getPartnerName(),
        head.getLocationId(),
        head.getStatus(),
        head.getCountry(),
        head.getPaymentDate(),
        lines.size(),
        qtyTotal,
        sellerPaid,
        baseCost,
        shipping,
        tax,
        lineItems);
  }

  private static BigDecimal nz(BigDecimal v) {
    return v == null ? BigDecimal.ZERO : v;
  }
}

package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.CostRecordRepository.InvoiceSourceProjection;
import com.leadsgen.accounting.costreport.domain.CostImportJob;
import com.leadsgen.accounting.costreport.domain.CostImportJobKind;
import com.leadsgen.accounting.costreport.domain.CostRecord;
import com.leadsgen.accounting.costreport.dto.CostInvoiceFillResult;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Điền hoá đơn + số xưởng cho kỳ invoice theo tháng, lấy từ các lần đối soát giá vốn ĐÃ HOÀN THÀNH.
 *
 * <p>Không bọc cả lượt fill trong 1 transaction: kỳ theo tháng cỡ 40k dòng, giữ connection suốt quá
 * trình sẽ hút cạn pool (§1.11/§1.21). Đọc nguồn theo LÔ CẶP, ghi theo lô dòng, rồi gọi đối soát
 * lại ({@code recomputeJob}) trong transaction riêng của nó.
 */
@Service
@RequiredArgsConstructor
public class CostInvoiceFillServiceImpl implements CostInvoiceFillService {

  private static final Logger log = LoggerFactory.getLogger(CostInvoiceFillServiceImpl.class);

  /** Số cặp (order, package) tra nguồn mỗi query — giữ danh sách IN đủ nhỏ để còn dùng index. */
  private static final int PAIR_CHUNK = 500;

  private static final int SAVE_CHUNK = 200;

  /** Trần số cảnh báo trùng hoá đơn trả về FE (tránh response phình to). */
  private static final int MAX_CONFLICTS = 50;

  private final CostImportJobService jobService;
  private final CostRecordRepository recordRepository;
  private final CostReportImportService importService;
  private final PlatformTransactionManager transactionManager;

  /** Cặp khoá nghiệp vụ dùng để khớp kỳ theo tháng với lần đối soát giá vốn. */
  private record OrderPackage(String orderId, String packageId) {

    static OrderPackage of(String orderId, String packageId) {
      return new OrderPackage(orderId == null ? "" : orderId, packageId == null ? "" : packageId);
    }
  }

  @Override
  public CostInvoiceFillResult fillInvoices(UUID jobId) {
    CostImportJob job = jobService.get(jobId);
    if (job.getKind() != CostImportJobKind.MONTHLY_INVOICE || job.getInvoiceMonth() == null) {
      throw new BusinessException(
          ErrorCode.VALIDATION_ERROR, "Chỉ kỳ invoice theo tháng mới fill được hoá đơn.");
    }
    YearMonth month = YearMonth.from(job.getInvoiceMonth());
    // Chỉ các đơn ĐÃ import vào kỳ này mới được fill → vũ trụ là các cặp của chính job.
    Map<OrderPackage, List<CostRecord>> byPair =
        groupByPair(recordRepository.findByImportJobId(jobId));
    List<String> conflicts = new ArrayList<>();
    Map<OrderPackage, InvoiceSourceProjection> sources =
        loadSources(byPair.keySet(), month, conflicts);
    Applied applied = apply(byPair, sources);
    saveInChunks(applied.rows());
    // Có số xưởng rồi thì chênh lệch + trạng thái khớp/lệch phải tính lại (giống áp file xưởng).
    importService.recomputeJob(jobId);
    jobService.markInvoiceFilled(jobId);
    log.info(
        "Fill hoá đơn kỳ {} (tháng {}): khớp {}/{} package, gỡ {} package mất nguồn, {} dòng cập"
            + " nhật, {} cảnh báo trùng hoá đơn",
        jobId,
        month,
        sources.size(),
        byPair.size(),
        applied.clearedPackages(),
        applied.rows().size(),
        conflicts.size());
    return new CostInvoiceFillResult(
        byPair.size(),
        sources.size(),
        byPair.size() - sources.size(),
        applied.clearedPackages(),
        conflicts);
  }

  /**
   * Tra nguồn hoá đơn theo LÔ cặp. Query lọc bằng 2 danh sách order + package của lô nên có thể trả
   * về cặp "lai" (order của cặp này ghép package của cặp khác) — bỏ những cặp không có trong kỳ.
   */
  private Map<OrderPackage, InvoiceSourceProjection> loadSources(
      Set<OrderPackage> pairs, YearMonth month, List<String> conflicts) {
    LocalDateTime from = month.atDay(1).atStartOfDay();
    LocalDateTime to = month.plusMonths(1).atDay(1).atStartOfDay();
    List<OrderPackage> all = new ArrayList<>(pairs);
    Map<OrderPackage, InvoiceSourceProjection> out = new LinkedHashMap<>();
    for (int start = 0; start < all.size(); start += PAIR_CHUNK) {
      List<OrderPackage> chunk = all.subList(start, Math.min(start + PAIR_CHUNK, all.size()));
      List<String> orderIds = chunk.stream().map(OrderPackage::orderId).distinct().toList();
      List<String> packageIds = chunk.stream().map(OrderPackage::packageId).distinct().toList();
      for (InvoiceSourceProjection row :
          recordRepository.findInvoiceSources(orderIds, packageIds, from, to)) {
        OrderPackage key = OrderPackage.of(row.getOrderId(), row.getPackageId());
        if (!pairs.contains(key)) {
          continue; // cặp "lai" của cách lọc 2 danh sách — không phải đơn của kỳ này
        }
        out.put(key, row);
        addConflictIfAny(row, conflicts);
      }
    }
    return out;
  }

  /** Package có nhiều số hoá đơn khác nhau → cảnh báo, vẫn fill số hoá đơn đầu. */
  private static void addConflictIfAny(InvoiceSourceProjection row, List<String> conflicts) {
    long invoices = row.getInvoiceCount() == null ? 0 : row.getInvoiceCount().longValue();
    if (invoices <= 1 || conflicts.size() >= MAX_CONFLICTS) {
      return;
    }
    conflicts.add(
        "%s / %s — có %d số hoá đơn khác nhau ở đối soát giá vốn, đang lấy %s"
            .formatted(row.getOrderId(), row.getPackageId(), invoices, row.getInvoiceNo()));
  }

  /** Các dòng cần lưu sau khi áp nguồn + số PACKAGE bị gỡ số vì không còn nguồn. */
  private record Applied(List<CostRecord> rows, int clearedPackages) {}

  /**
   * Áp nguồn lên các dòng của kỳ. Cặp KHỚP → ghi hoá đơn + số xưởng; cặp KHÔNG còn nguồn hợp lệ →
   * GỠ TRẮNG số của lần fill trước.
   *
   * <p>Gỡ chứ không giữ nguyên: fill lại là "chụp lại hiện trạng". Kỳ đối soát giá vốn bị đưa về
   * CHƯA hoàn thành (hoặc xoá / đổi payment date ra ngoài tháng) thì số cũ không còn nguồn nào
   * chứng minh; giữ lại thì chênh lệch vẫn tính ra và package tiếp tục báo KHỚP dựa trên dữ liệu đã
   * mất hiệu lực — nguy hiểm hơn là để trống và hiện "chưa có thông tin". Cùng nguyên tắc với thu
   * hồi file xưởng (gỡ cả cờ + ghi chú tự động).
   */
  private static Applied apply(
      Map<OrderPackage, List<CostRecord>> byPair,
      Map<OrderPackage, InvoiceSourceProjection> sources) {
    List<CostRecord> changed = new ArrayList<>();
    int cleared = 0;
    for (Map.Entry<OrderPackage, List<CostRecord>> entry : byPair.entrySet()) {
      InvoiceSourceProjection source = sources.get(entry.getKey());
      if (source == null) {
        // Chỉ đụng vào package ĐANG CÓ số (do lần fill trước) — package vốn đã trống thì bỏ qua để
        // không ghi thừa hàng chục nghìn dòng mỗi lượt fill.
        if (entry.getValue().stream().anyMatch(CostInvoiceFillServiceImpl::hasWorkshopValue)) {
          entry.getValue().forEach(CostInvoiceFillServiceImpl::clearWorkshopValues);
          changed.addAll(entry.getValue());
          cleared++;
        }
        continue;
      }
      for (CostRecord record : entry.getValue()) {
        // Số xưởng theo PACKAGE nên gán y nhau cho mọi dòng của package (giống áp file xưởng).
        record.setInvoiceNo(source.getInvoiceNo());
        record.setPartner(source.getPartner());
        record.setBaseCost(source.getBaseCost());
        record.setShippingFee(source.getShippingFee());
        record.setLabelFee(source.getLabelFee());
        record.setTaxCost(source.getTaxCost());
        record.setTotalAmount(source.getTotalAmount());
        record.setRefundTotalAmount(source.getRefundTotalAmount());
        changed.add(record);
      }
    }
    return new Applied(changed, cleared);
  }

  /** Dòng đang mang số của lần fill trước (hoá đơn hoặc bất kỳ cột tiền nào của xưởng). */
  private static boolean hasWorkshopValue(CostRecord r) {
    return r.getInvoiceNo() != null
        || r.getPartner() != null
        || r.getBaseCost() != null
        || r.getShippingFee() != null
        || r.getLabelFee() != null
        || r.getTaxCost() != null
        || r.getTotalAmount() != null
        || r.getRefundTotalAmount() != null;
  }

  /** Gỡ đúng 8 trường mà fill ghi ra; chênh lệch/trạng thái do {@code recomputeJob} tính lại. */
  private static void clearWorkshopValues(CostRecord r) {
    r.setInvoiceNo(null);
    r.setPartner(null);
    r.setBaseCost(null);
    r.setShippingFee(null);
    r.setLabelFee(null);
    r.setTaxCost(null);
    r.setTotalAmount(null);
    r.setRefundTotalAmount(null);
  }

  private void saveInChunks(List<CostRecord> records) {
    TransactionTemplate tx = new TransactionTemplate(transactionManager);
    for (int start = 0; start < records.size(); start += SAVE_CHUNK) {
      List<CostRecord> chunk = records.subList(start, Math.min(start + SAVE_CHUNK, records.size()));
      tx.executeWithoutResult(status -> recordRepository.saveAll(chunk));
    }
  }

  /** Gom dòng của kỳ theo cặp (order, package) — giữ thứ tự để log/kết quả ổn định. */
  private static Map<OrderPackage, List<CostRecord>> groupByPair(List<CostRecord> records) {
    return records.stream()
        .collect(
            Collectors.groupingBy(
                r -> OrderPackage.of(r.getOrderId(), r.getPackageId()),
                LinkedHashMap::new,
                Collectors.toList()));
  }
}

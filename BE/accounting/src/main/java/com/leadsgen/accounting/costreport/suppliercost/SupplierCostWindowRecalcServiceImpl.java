package com.leadsgen.accounting.costreport.suppliercost;

import com.leadsgen.accounting.costreport.calc.SupplierCostLine;
import com.leadsgen.accounting.costreport.calc.SupplierCostLineResult;
import com.leadsgen.accounting.costreport.domain.CostSupplementChangeType;
import com.leadsgen.accounting.costreport.domain.CostSupplementKind;
import com.leadsgen.accounting.costreport.exception.CostReportImportException;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostRecord;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostSupplementDetail;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierReconStatus;
import com.leadsgen.accounting.costreport.suppliercost.dto.SupplierCostPriceWindowResponse;
import com.leadsgen.accounting.costreport.suppliercost.dto.SupplierCostWindowRecalcResponse;
import com.leadsgen.accounting.pricing.supplier.SupplierPriceSheetRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tính lại các package đã chọn theo một đợt bảng giá (xem {@link SupplierCostWindowRecalcService}).
 *
 * <p>Chạy lại ĐÚNG đường tính của lần import: dựng lại {@link SupplierCostLine} từ bản ghi đã lưu
 * ({@link SupplierCostRecordLineMapper}) rồi gọi {@link SupplierCostCalculationService} — chỉ khác
 * một điểm duy nhất là giá trả sup bị ghim ở đợt được chọn. Không tự cộng/trừ số nào ở đây, nếu
 * không kết quả sẽ khác lần đối soát đầu theo cách không ai truy được.
 */
@Service
@RequiredArgsConstructor
public class SupplierCostWindowRecalcServiceImpl implements SupplierCostWindowRecalcService {

  private static final Logger log =
      LoggerFactory.getLogger(SupplierCostWindowRecalcServiceImpl.class);

  private final SupplierCostRecordRepository recordRepository;
  private final SupplierCostContextLoader contextLoader;
  private final SupplierCostCalculationService calculationService;
  private final SupplierPriceSheetRepository priceSheetRepository;
  private final SupplierCostJobService jobService;
  private final SupplierCostSupplementRecorder supplementRecorder;

  /** Nhãn đợt giá trong lịch sử — kế toán nhận ra "bảng giá 01/06/2026" ngay ở tên. */
  private static final DateTimeFormatter WINDOW_LABEL = DateTimeFormatter.ofPattern("dd/MM/yyyy");

  @Override
  @Transactional(readOnly = true)
  public List<SupplierCostPriceWindowResponse> windowsOf(UUID jobId, List<String> packageIds) {
    List<SupplierCostRecord> records = load(jobId, packageIds);
    Set<String> locationIds = new LinkedHashSet<>();
    for (SupplierCostRecord record : records) {
      if (record.getLocationId() != null) {
        locationIds.add(record.getLocationId());
      }
    }
    if (locationIds.isEmpty()) {
      throw new CostReportImportException(
          "Các package đã chọn chưa xác định được xưởng nên không có bảng giá để chọn.");
    }
    return priceSheetRepository.findWindowsByLocationIds(locationIds).stream()
        .map(
            w ->
                new SupplierCostPriceWindowResponse(
                    w.getApplyFrom(), w.getApplyTo(), w.getSourceFile(), w.getRowCount()))
        .toList();
  }

  @Override
  @Transactional
  public SupplierCostWindowRecalcResponse recalcWithWindow(
      UUID jobId, List<String> packageIds, LocalDateTime applyFrom) {
    if (applyFrom == null) {
      throw new CostReportImportException("Chưa chọn bảng giá để đối soát lại.");
    }
    List<SupplierCostRecord> records = load(jobId, packageIds);

    // Context nạp theo đúng tập SKU của các dòng được chọn, giá GHIM ở đợt đã chọn.
    SupplierCostContext ctx = contextLoader.load(skusOf(records), applyFrom);

    // Số TỰ TÍNH trước khi đổi bảng giá — nguồn cho cặp số cũ/mới của lịch sử.
    Map<String, SelfAmounts> beforeByLineKey = new LinkedHashMap<>();
    for (SupplierCostRecord record : records) {
      beforeByLineKey.put(SupplierCostRecordLineMapper.lineKey(record), SelfAmounts.of(record));
    }

    int guessed = 0;
    Map<String, SupplierCostRecord> recordByLineKey = new LinkedHashMap<>();
    Map<String, List<SupplierCostLine>> linesByOrder = new LinkedHashMap<>();
    for (SupplierCostRecord record : records) {
      if (SupplierCostRecordLineMapper.guessedTaxFlags(record)) {
        guessed++;
      }
      SupplierCostLine line = SupplierCostRecordLineMapper.toLine(record, ctx);
      recordByLineKey.put(line.lineKey(), record);
      linesByOrder.computeIfAbsent(record.getOrderId(), k -> new ArrayList<>()).add(line);
    }

    // Tính theo TỪNG ĐƠN: ship/label gom theo shipment nên phải đủ dòng của đơn — vì thế bước
    // load() lấy CẢ package chứ không chỉ dòng người dùng tích.
    int stillMissing = 0;
    for (Map.Entry<String, List<SupplierCostLine>> entry : linesByOrder.entrySet()) {
      SupplierCostRecord head = recordByLineKey.get(entry.getValue().get(0).lineKey());
      SupplierCostCalculationService.Order order =
          new SupplierCostCalculationService.Order(
              entry.getKey(), head.getSellerId(), head.getCountry(), entry.getValue());
      for (SupplierCostLineResult result : calculationService.compute(order, ctx)) {
        SupplierCostRecord record = recordByLineKey.get(result.lineKey());
        if (record == null) {
          continue;
        }
        SupplierCostRecordFactory.applyResult(record, result);
        if (!result.priced()) {
          stillMissing++;
        }
      }
    }
    recordRepository.saveAll(records);
    // Tổng + chênh lệch + trạng thái tính theo PACKAGE và thống kê của job → dựng lại cả job.
    jobService.recomputeJob(jobId);

    Set<String> touched = new LinkedHashSet<>();
    int matched = 0;
    List<SupplierCostRecord> after =
        recordRepository.findByImportJobIdAndPackageIdIn(jobId, packageIdsOf(records));
    for (SupplierCostRecord record : after) {
      if (touched.add(record.getPackageId())
          && record.getReconStatus() == SupplierReconStatus.MATCHED) {
        matched++;
      }
    }
    // Lịch sử: 1 dòng cho mỗi LINE-ITEM đổi số. Dòng không đổi số không ghi (áp lại đúng đợt giá
    // mà đơn vốn đang dùng thì lịch sử không nên phình thêm bản ghi rỗng).
    supplementRecorder.record(
        jobId,
        CostSupplementKind.PRICE_WINDOW,
        "Bảng giá " + applyFrom.format(WINDOW_LABEL),
        changedDetails(after, beforeByLineKey));
    log.info(
        "Đối soát lại job {} theo bảng giá {}: {} package, {} dòng, {} thiếu giá, {} đoán cờ thuế.",
        jobId,
        applyFrom,
        touched.size(),
        records.size(),
        stillMissing,
        guessed);
    return new SupplierCostWindowRecalcResponse(
        touched.size(), records.size(), stillMissing, matched, guessed);
  }

  /**
   * Dòng của các package đã chọn, đã kiểm tra CÙNG MỘT XƯỞNG.
   *
   * <p>Lấy trọn dòng của package (không cắt theo dòng người dùng tích) vì ship/label tính theo
   * shipment: thiếu dòng thì phí ship sẽ bị chia lại sai.
   */
  private List<SupplierCostRecord> load(UUID jobId, List<String> packageIds) {
    if (packageIds == null || packageIds.isEmpty()) {
      throw new CostReportImportException("Chưa chọn package nào để đối soát lại.");
    }
    List<SupplierCostRecord> records =
        recordRepository.findByImportJobIdAndPackageIdIn(jobId, packageIds);
    if (records.isEmpty()) {
      throw new CostReportImportException("Không tìm thấy package đã chọn trong lần đối soát này.");
    }
    Set<String> workshops = new LinkedHashSet<>();
    for (SupplierCostRecord record : records) {
      workshops.add(workshopOf(record));
    }
    if (workshops.size() > 1) {
      throw new CostReportImportException(
          "Các package đã chọn thuộc nhiều xưởng ("
              + String.join(", ", workshops)
              + "). Bảng giá là của từng xưởng nên chỉ đối soát lại trong cùng một xưởng.");
    }
    return records;
  }

  /** Số tự tính của 1 dòng — chỉ 5 cột mà bảng đối soát dùng để so với số xưởng. */
  private record SelfAmounts(
      BigDecimal base, BigDecimal ship, BigDecimal label, BigDecimal tax, BigDecimal total) {

    static SelfAmounts of(SupplierCostRecord r) {
      return new SelfAmounts(
          r.getSelfBase(), r.getSelfShip(), r.getSelfLabel(), r.getSelfTax(), r.getSelfTotal());
    }

    boolean sameAs(SelfAmounts other) {
      return eq(base, other.base)
          && eq(ship, other.ship)
          && eq(label, other.label)
          && eq(tax, other.tax)
          && eq(total, other.total);
    }

    private static boolean eq(BigDecimal a, BigDecimal b) {
      if (a == null || b == null) {
        return a == null && b == null;
      }
      return a.compareTo(b) == 0;
    }
  }

  /**
   * Các dòng ĐỔI SỐ sau khi tính lại, ở dạng dòng lịch sử. Cặp số cũ/mới ở đây là số TỰ TÍNH
   * (self_*), khác batch WORKSHOP nơi cặp số đó là số xưởng — xem {@link
   * CostSupplementKind#PRICE_WINDOW}.
   */
  private static List<SupplierCostSupplementDetail> changedDetails(
      List<SupplierCostRecord> after, Map<String, SelfAmounts> beforeByLineKey) {
    List<SupplierCostSupplementDetail> details = new ArrayList<>();
    for (SupplierCostRecord record : after) {
      SelfAmounts before = beforeByLineKey.get(SupplierCostRecordLineMapper.lineKey(record));
      if (before == null) {
        continue; // dòng không thuộc lượt tính lại này
      }
      SelfAmounts now = SelfAmounts.of(record);
      if (before.sameAs(now)) {
        continue;
      }
      details.add(
          SupplierCostSupplementDetail.builder()
              .orderId(nz(record.getOrderId()))
              .packageId(nz(record.getPackageId()))
              .shippingSeq(nz(record.getShippingSeq()))
              .burgerSku(nz(record.getSku()))
              .supSku(nz(record.getFfSku()))
              .changeType(CostSupplementChangeType.UPDATED)
              .oldBase(before.base())
              .newBase(now.base())
              .oldShip(before.ship())
              .newShip(now.ship())
              .oldLabel(before.label())
              .newLabel(now.label())
              .oldTax(before.tax())
              .newTax(now.tax())
              .oldTotal(before.total())
              .newTotal(now.total())
              .reconStatusAfter(record.getReconStatus())
              .build());
    }
    return details;
  }

  private static String nz(String s) {
    return s == null ? "" : s;
  }

  /**
   * Danh tính XƯỞNG của 1 dòng để so "cùng xưởng": ưu tiên {@code partner} (tên xưởng ĐÃ GOM nhóm)
   * rồi mới tới tag.
   *
   * <p>KHÔNG so theo tag đơn thuần: tag {@code China} gom 5 xưởng khác nhau (Champy, EffiPrint,
   * Xufa, Tayna, TianLong) mà mỗi xưởng một bảng giá — so theo tag thì tích lẫn 2 xưởng đó vẫn qua
   * được. Ngược lại, nhiều location của CÙNG một xưởng (Snapfox + Snapfox TTS, TSC + TSC TTS) đã
   * được resolver gom về một tên nên vẫn tích chung được như thường.
   */
  private static String workshopOf(SupplierCostRecord record) {
    String partner = record.getPartner();
    if (partner != null && !partner.isBlank()) {
      return partner.trim();
    }
    String tag = record.getWorkshopTag();
    return tag == null || tag.isBlank() ? "(chưa xác định)" : tag.trim();
  }

  private static List<String> packageIdsOf(List<SupplierCostRecord> records) {
    return records.stream().map(SupplierCostRecord::getPackageId).distinct().toList();
  }

  private static List<String> skusOf(List<SupplierCostRecord> records) {
    Set<String> out = new LinkedHashSet<>();
    for (SupplierCostRecord record : records) {
      addIfPresent(out, record.getSku());
      addIfPresent(out, record.getFfSku());
    }
    return List.copyOf(out);
  }

  private static void addIfPresent(Set<String> target, String value) {
    if (value != null && !value.isBlank()) {
      target.add(value);
    }
  }
}

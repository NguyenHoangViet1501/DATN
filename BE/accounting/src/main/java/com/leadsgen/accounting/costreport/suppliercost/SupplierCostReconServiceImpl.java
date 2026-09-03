package com.leadsgen.accounting.costreport.suppliercost;

import com.leadsgen.accounting.costreport.calc.SupplierCostLine;
import com.leadsgen.accounting.costreport.calc.SupplierCostLineResult;
import com.leadsgen.accounting.costreport.domain.CostSupplementChangeType;
import com.leadsgen.accounting.costreport.domain.CostSupplementKind;
import com.leadsgen.accounting.costreport.dto.WorkshopApplyResult;
import com.leadsgen.accounting.costreport.exception.CostReportImportException;
import com.leadsgen.accounting.costreport.parse.ParsedWorkshopRow;
import com.leadsgen.accounting.costreport.parse.ParsedWorkshopSheet;
import com.leadsgen.accounting.costreport.parse.WorkshopCostParser;
import com.leadsgen.accounting.costreport.suppliercost.SupplierCostPackageRecalculator.Summary;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostAutoNote;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostRecord;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostSupplementDetail;
import com.leadsgen.accounting.salereport.parse.ParsedSaleRow;
import com.leadsgen.accounting.salereport.parse.ParsedSaleSheet;
import com.leadsgen.accounting.salereport.parse.SaleReportParser;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Điều phối 1 lần đối soát giá vốn tự tính: parse ngoài transaction, tính theo ĐƠN, ghi theo LÔ
 * (§1.11/§1.21). Công thức nằm ở {@code costreport/calc}, tra cứu dữ liệu ở {@link
 * SupplierCostContextLoader} — service này chỉ ghép.
 */
@Service
@RequiredArgsConstructor
public class SupplierCostReconServiceImpl implements SupplierCostReconService {

  private static final Logger log = LoggerFactory.getLogger(SupplierCostReconServiceImpl.class);
  private static final int CHUNK_SIZE = 200;

  private final SaleReportParser saleReportParser;
  private final WorkshopCostParser workshopParser;
  private final SupplierCostContextLoader contextLoader;
  private final SupplierCostCalculationService calculationService;
  private final SupplierCostRecordRepository recordRepository;
  private final PlatformTransactionManager transactionManager;
  private final SupplierCostSupplementRecorder supplementRecorder;

  @Override
  public ImportResult importSaleReport(byte[] content, String sourceFile, UUID jobId) {
    ParsedSaleSheet sheet = saleReportParser.parse(content);
    if (sheet.rows().isEmpty()) {
      throw new CostReportImportException("File Sale report không có dòng hợp lệ.");
    }
    SupplierCostContext ctx = contextLoader.load(skusOf(sheet.rows()));
    Map<String, SupplierCostLine> lineByKey = new LinkedHashMap<>();
    SupplierCostLineMapper.map(sheet.rows(), ctx).forEach(l -> lineByKey.put(l.lineKey(), l));
    Map<String, SupplierCostLineResult> resultByLine = computeAll(sheet.rows(), lineByKey, ctx);

    TransactionTemplate tx = new TransactionTemplate(transactionManager);
    // Chạy lại 1 job = làm lại từ đầu: xoá dòng cũ rồi ghi mới (job là đơn vị chạy, có lịch sử
    // riêng).
    tx.executeWithoutResult(status -> recordRepository.deleteByImportJobId(jobId));
    List<ParsedSaleRow> rows = sheet.rows();
    for (int from = 0; from < rows.size(); from += CHUNK_SIZE) {
      List<ParsedSaleRow> chunk = rows.subList(from, Math.min(from + CHUNK_SIZE, rows.size()));
      tx.executeWithoutResult(
          status -> persistChunk(chunk, lineByKey, resultByLine, ctx, jobId, sourceFile));
    }
    Summary summary = tx.execute(status -> recomputePackages(jobId));
    log.info(
        "Đối soát giá vốn {} (job {}): {} dòng, {} package, {} dòng thiếu giá.",
        sourceFile,
        jobId,
        rows.size(),
        summary == null ? 0 : summary.packagesTotal(),
        summary == null ? 0 : summary.linesMissingPrice());
    return new ImportResult(summary, rows.size(), sheet.skipped());
  }

  @Override
  @Transactional
  public WorkshopApplyResult applyWorkshopFile(
      UUID jobId, byte[] content, String sourceFile, boolean recordHistory) {
    ParsedWorkshopSheet sheet = workshopParser.parse(content);
    List<SupplierCostRecord> records =
        new ArrayList<>(recordRepository.findByImportJobIdOrderByPackageIdAscIdAsc(jobId));
    if (records.isEmpty()) {
      throw new CostReportImportException("Lần đối soát này chưa có dữ liệu Sale report.");
    }
    // Chụp số xưởng TRƯỚC khi áp, mỗi package 1 bản (số lặp trên mọi dòng của package) — nguồn để
    // ghi cặp cũ/mới vào lịch sử và để thu hồi trả về đúng như trước.
    Map<String, WorkshopSnapshot> before = recordHistory ? snapshotWorkshop(records) : Map.of();
    int matched = 0;
    for (SupplierCostRecord record : records) {
      ParsedWorkshopRow row = sheet.byPackage().get(record.getPackageId());
      if (row == null) {
        continue;
      }
      applyWorkshopRow(record, row);
      matched++;
    }
    // Package CHỈ có ở file xưởng (report không có đơn này) → tạo dòng giữ chỗ để kế toán THẤY số
    // xưởng, thay vì im lặng bỏ qua. Tab Tổng hợp invoice cộng theo package của bảng này nên bỏ qua
    // là hoá đơn bị thiếu tiền.
    List<SupplierCostRecord> workshopOnly = workshopOnlyRecords(jobId, sheet, records);
    records.addAll(workshopOnly);
    matched += workshopOnly.size();
    SupplierCostPackageRecalculator.recompute(records);
    recordRepository.saveAll(records);
    if (recordHistory) {
      supplementRecorder.record(
          jobId, CostSupplementKind.WORKSHOP, sourceFile, workshopChanges(before, records));
    }
    List<String> conflicts =
        sheet.conflictInvoices().entrySet().stream()
            .map(e -> e.getKey() + ": " + String.join(", ", e.getValue()))
            .toList();
    log.info(
        "Áp file xưởng {} vào job {}: {}/{} dòng khớp package ({} package chỉ có ở file xưởng).",
        sourceFile,
        jobId,
        matched,
        records.size(),
        workshopOnly.size());
    return new WorkshopApplyResult(records.size(), matched, records.size() - matched, conflicts);
  }

  /**
   * Dòng GIỮ CHỖ cho package chỉ có ở file xưởng: mỗi package 1 dòng, phần report để trống (order
   * id / SKU rỗng — đó chính là dấu hiệu nhận biết ở {@code
   * SupplierCostPackageRecalculator#isReportLine}), phần số xưởng lấy nguyên từ file.
   *
   * <p>{@code qty = 0} vì không biết package đó có mấy sản phẩm; để mặc định 1 thì tab Tổng hợp
   * invoice cộng số lượng ra sai. {@code priced = false} không làm package thành "thiếu giá":
   * recalculator loại nhóm này ra trước khi đếm.
   */
  private static List<SupplierCostRecord> workshopOnlyRecords(
      UUID jobId, ParsedWorkshopSheet sheet, List<SupplierCostRecord> existing) {
    Set<String> known =
        existing.stream().map(SupplierCostRecord::getPackageId).collect(Collectors.toSet());
    List<SupplierCostRecord> out = new ArrayList<>();
    sheet
        .byPackage()
        .forEach(
            (packageId, row) -> {
              if (known.contains(packageId)) {
                return;
              }
              SupplierCostRecord record = new SupplierCostRecord();
              record.setImportJobId(jobId);
              record.setOrderId("");
              record.setPackageId(packageId);
              record.setShippingSeq("");
              record.setSku("");
              record.setQty(0);
              applyWorkshopRow(record, row);
              out.add(record);
            });
    return out;
  }

  /**
   * Số xưởng theo package — lặp trên mọi dòng của package, giống luồng giá vốn cũ. Đọc CẢ 2 sheet
   * của file xưởng: sheet invoice cho số phải trả, sheet refund cho {@code paid_and_refunded} +
   * tiền hoàn, và ghi nhãn refund vào ghi chú (chỉ đè nhãn hệ thống, không đụng ghi chú kế toán).
   */
  private static void applyWorkshopRow(SupplierCostRecord record, ParsedWorkshopRow row) {
    // Partner KHÔNG lấy từ file xưởng nữa — suy từ SKU lúc dựng dòng (SupplierCostRecordFactory).
    record.setBaseCost(row.baseCost());
    record.setShippingFee(row.shippingFee());
    record.setLabelFee(row.labelFee());
    record.setTaxCost(row.taxCost());
    record.setTotalAmount(row.totalAmount());
    record.setInvoiceNo(row.invoiceNo());
    record.setPaidAndRefunded(row.paidAndRefunded());
    record.setRefundTotalAmount(row.refundTotalAmount());
    String label =
        SupplierCostAutoNote.labelFor(row.paidAndRefunded(), row.refundTotalAmount() != null);
    if (label != null && SupplierCostAutoNote.isAuto(record.getNote())) {
      record.setNote(label);
    }
  }

  @Override
  public int appendSaleReport(byte[] content, String sourceFile, UUID jobId) {
    ParsedSaleSheet sheet = saleReportParser.parse(content);
    if (sheet.rows().isEmpty()) {
      throw new CostReportImportException("File Sale report không có dòng hợp lệ.");
    }
    // Chỉ giữ line-item CHƯA có trong lần đối soát này — bổ sung report là thêm ĐƠN/SKU mới, số
    // tiền vẫn do mình tự tính (không lấy số nào từ report).
    Set<String> existingKeys =
        recordRepository.findByImportJobIdOrderByPackageIdAscIdAsc(jobId).stream()
            .map(SupplierCostReconServiceImpl::recordKey)
            .collect(Collectors.toSet());
    List<ParsedSaleRow> fresh =
        sheet.rows().stream()
            .filter(r -> !existingKeys.contains(SupplierCostLineMapper.lineKey(r)))
            .toList();
    if (fresh.isEmpty()) {
      log.info("Bổ sung report {} vào job {}: không có dòng mới.", sourceFile, jobId);
      return 0;
    }

    SupplierCostContext ctx = contextLoader.load(skusOf(fresh));
    Map<String, SupplierCostLine> lineByKey = new LinkedHashMap<>();
    SupplierCostLineMapper.map(fresh, ctx).forEach(l -> lineByKey.put(l.lineKey(), l));
    Map<String, SupplierCostLineResult> resultByLine = computeAll(fresh, lineByKey, ctx);

    TransactionTemplate tx = new TransactionTemplate(transactionManager);
    for (int from = 0; from < fresh.size(); from += CHUNK_SIZE) {
      List<ParsedSaleRow> chunk = fresh.subList(from, Math.min(from + CHUNK_SIZE, fresh.size()));
      tx.executeWithoutResult(
          status -> persistChunk(chunk, lineByKey, resultByLine, ctx, jobId, sourceFile));
    }
    // Dòng mới có thể thuộc package đã có số xưởng → phải tính lại tổng + chênh lệch cả job.
    tx.executeWithoutResult(status -> recomputePackages(jobId));
    // Bổ sung report chỉ THÊM line-item, không bao giờ sửa số của dòng cũ (tiền luôn tự tính từ
    // bảng giá) → mọi dòng lịch sử đều là ADDED, không có cặp số cũ/mới. Thu hồi = xoá đúng những
    // dòng này.
    supplementRecorder.record(
        jobId, CostSupplementKind.REPORT, sourceFile, addedReportDetails(fresh));
    log.info("Bổ sung report {} vào job {}: thêm {} dòng mới.", sourceFile, jobId, fresh.size());
    return fresh.size();
  }

  /** Khoá line-item của bản ghi đã lưu — cùng dạng với {@code SupplierCostLineMapper.lineKey}. */
  private static String recordKey(SupplierCostRecord record) {
    return record.getOrderId()
        + "|"
        + record.getPackageId()
        + "|"
        + record.getShippingSeq()
        + "|"
        + record.getSku();
  }

  // ----- tính -----

  /** Tính theo TỪNG ĐƠN (ship/label gom theo shipment nên phải đủ dòng của đơn). */
  private Map<String, SupplierCostLineResult> computeAll(
      List<ParsedSaleRow> rows, Map<String, SupplierCostLine> lineByKey, SupplierCostContext ctx) {
    List<SupplierCostLine> lines = List.copyOf(lineByKey.values());
    Map<String, ParsedSaleRow> rowByKey = new LinkedHashMap<>();
    rows.forEach(r -> rowByKey.put(SupplierCostLineMapper.lineKey(r), r));

    Map<String, List<SupplierCostLine>> byOrder = new LinkedHashMap<>();
    lines.forEach(l -> byOrder.computeIfAbsent(l.orderId(), k -> new ArrayList<>()).add(l));

    Map<String, SupplierCostLineResult> out = new LinkedHashMap<>();
    byOrder.forEach(
        (orderId, orderLines) -> {
          ParsedSaleRow head = rowByKey.get(orderLines.get(0).lineKey());
          SupplierCostCalculationService.Order order =
              new SupplierCostCalculationService.Order(
                  orderId,
                  head == null ? null : head.sellerId(),
                  head == null ? null : head.country(),
                  orderLines);
          calculationService
              .compute(order, ctx)
              .forEach(result -> out.put(result.lineKey(), result));
        });
    return out;
  }

  // ----- ghi -----

  private void persistChunk(
      List<ParsedSaleRow> chunk,
      Map<String, SupplierCostLine> lineByKey,
      Map<String, SupplierCostLineResult> resultByLine,
      SupplierCostContext ctx,
      UUID jobId,
      String sourceFile) {
    List<SupplierCostRecord> records = new ArrayList<>(chunk.size());
    for (ParsedSaleRow row : chunk) {
      String key = SupplierCostLineMapper.lineKey(row);
      records.add(
          SupplierCostRecordFactory.of(
              row, lineByKey.get(key), resultByLine.get(key), ctx, jobId, sourceFile));
    }
    recordRepository.saveAll(records);
  }

  /** Đọc lại toàn bộ dòng của job rồi tính phần theo package (cần đủ dòng của từng package). */
  private Summary recomputePackages(UUID jobId) {
    List<SupplierCostRecord> records =
        new ArrayList<>(recordRepository.findByImportJobIdOrderByPackageIdAscIdAsc(jobId));
    // Report bổ sung có thể mang về đúng package trước đó chỉ có ở file xưởng → gỡ dòng giữ chỗ
    // (số xưởng đã được chuyển sang dòng report) để bảng không hiện package hai lần.
    List<SupplierCostRecord> obsolete = SupplierCostPackageRecalculator.pruneWorkshopOnly(records);
    Summary summary = SupplierCostPackageRecalculator.recompute(records);
    recordRepository.saveAll(records);
    if (!obsolete.isEmpty()) {
      recordRepository.deleteAll(obsolete);
      log.info("Gỡ {} dòng giữ chỗ của file xưởng vì report đã có package đó.", obsolete.size());
    }
    return summary;
  }

  private static List<String> skusOf(List<ParsedSaleRow> rows) {
    return rows.stream()
        .flatMap(r -> Stream.of(r.sku(), r.ffSku()))
        .filter(s -> s != null && !s.isBlank())
        .distinct()
        .toList();
  }

  /** Số xưởng của 1 package TRƯỚC khi áp file mới — nguồn cho cặp cũ/mới của lịch sử. */
  private record WorkshopSnapshot(
      BigDecimal base,
      BigDecimal ship,
      BigDecimal label,
      BigDecimal tax,
      BigDecimal total,
      String invoiceNo,
      boolean hasWorkshop) {

    /** Package chưa từng tồn tại trong lần đối soát này → mọi cột trống. */
    static WorkshopSnapshot empty() {
      return new WorkshopSnapshot(null, null, null, null, null, null, false);
    }
  }

  /** Chụp số xưởng hiện tại, mỗi package 1 bản (số lặp trên mọi dòng nên lấy dòng đầu là đủ). */
  private static Map<String, WorkshopSnapshot> snapshotWorkshop(List<SupplierCostRecord> records) {
    Map<String, WorkshopSnapshot> out = new LinkedHashMap<>();
    for (SupplierCostRecord r : records) {
      out.computeIfAbsent(
          r.getPackageId(),
          key ->
              new WorkshopSnapshot(
                  r.getBaseCost(),
                  r.getShippingFee(),
                  r.getLabelFee(),
                  r.getTaxCost(),
                  r.getTotalAmount(),
                  r.getInvoiceNo(),
                  hasWorkshopValue(r)));
    }
    return out;
  }

  /**
   * Các package THỰC SỰ đổi số xưởng sau khi áp file — chỉ những package này mới vào lịch sử. Áp
   * lại đúng file cũ thì danh sách rỗng và recorder không ghi batch nào.
   *
   * <p>{@code ADDED} = package trước đó CHƯA có số xưởng nào (thu hồi sẽ gỡ sạch), {@code UPDATED}
   * = đã có và bị đè số khác.
   */
  private static List<SupplierCostSupplementDetail> workshopChanges(
      Map<String, WorkshopSnapshot> before, List<SupplierCostRecord> records) {
    Map<String, SupplierCostRecord> headByPackage = new LinkedHashMap<>();
    for (SupplierCostRecord r : records) {
      headByPackage.putIfAbsent(r.getPackageId(), r);
    }
    List<SupplierCostSupplementDetail> out = new ArrayList<>();
    for (Map.Entry<String, SupplierCostRecord> entry : headByPackage.entrySet()) {
      // Package MỚI xuất hiện (dòng giữ chỗ vừa tạo cho package chỉ có ở file xưởng) → chưa có
      // snapshot cũ, coi như trước đó trống rỗng để vẫn ghi lịch sử ADDED. Không ghi thì thu hồi
      // batch này sẽ bỏ sót đúng những dòng do nó sinh ra.
      WorkshopSnapshot old = before.getOrDefault(entry.getKey(), WorkshopSnapshot.empty());
      SupplierCostRecord now = entry.getValue();
      if (!workshopChanged(old, now)) {
        continue;
      }
      out.add(
          SupplierCostSupplementDetail.builder()
              .orderId(now.getOrderId())
              .packageId(now.getPackageId())
              .changeType(
                  old.hasWorkshop()
                      ? CostSupplementChangeType.UPDATED
                      : CostSupplementChangeType.ADDED)
              .oldBase(old.base())
              .newBase(now.getBaseCost())
              .oldShip(old.ship())
              .newShip(now.getShippingFee())
              .oldLabel(old.label())
              .newLabel(now.getLabelFee())
              .oldTax(old.tax())
              .newTax(now.getTaxCost())
              .oldTotal(old.total())
              .newTotal(now.getTotalAmount())
              .oldInvoiceNo(old.invoiceNo())
              .newInvoiceNo(now.getInvoiceNo())
              .reconStatusAfter(now.getReconStatus())
              .build());
    }
    return out;
  }

  private static boolean workshopChanged(WorkshopSnapshot old, SupplierCostRecord now) {
    return moneyChanged(old.base(), now.getBaseCost())
        || moneyChanged(old.ship(), now.getShippingFee())
        || moneyChanged(old.label(), now.getLabelFee())
        || moneyChanged(old.tax(), now.getTaxCost())
        || moneyChanged(old.total(), now.getTotalAmount())
        || textChanged(old.invoiceNo(), now.getInvoiceNo());
  }

  /** Dòng đã mang số của file xưởng (bất kỳ cột nào xưởng ghi ra)? */
  private static boolean hasWorkshopValue(SupplierCostRecord r) {
    return r.getBaseCost() != null
        || r.getShippingFee() != null
        || r.getLabelFee() != null
        || r.getTaxCost() != null
        || r.getTotalAmount() != null
        || r.getInvoiceNo() != null;
  }

  /**
   * Hai số tiền có KHÁC nhau không — null-safe, so ở ĐÚNG độ chính xác DB lưu được ({@code
   * DECIMAL(18,4)}). So ở độ chính xác nguyên bản thì áp LẠI ĐÚNG FILE CŨ vẫn ra "đổi số" (DB đã
   * làm tròn khi ghi), mà lịch sử lại hiện số cũ = số mới — người xem không hiểu gì.
   */
  private static boolean moneyChanged(BigDecimal a, BigDecimal b) {
    if (a == null || b == null) {
      return a != b;
    }
    return a.setScale(4, RoundingMode.HALF_UP).compareTo(b.setScale(4, RoundingMode.HALF_UP)) != 0;
  }

  /** null → chuỗi rỗng (cột khoá của lịch sử là NOT NULL DEFAULT ''). */
  private static String nz(String s) {
    return s == null ? "" : s;
  }

  /** null và rỗng coi như một (file để trống ↔ không có cột). */
  private static boolean textChanged(String a, String b) {
    return !(a == null ? "" : a).equals(b == null ? "" : b);
  }

  /** Dòng lịch sử cho các line-item vừa được bổ sung — khoá đủ để thu hồi tìm lại và xoá. */
  private static List<SupplierCostSupplementDetail> addedReportDetails(List<ParsedSaleRow> fresh) {
    List<SupplierCostSupplementDetail> out = new ArrayList<>(fresh.size());
    for (ParsedSaleRow row : fresh) {
      out.add(
          SupplierCostSupplementDetail.builder()
              .orderId(nz(row.orderId()))
              .packageId(nz(row.packageId()))
              .burgerSku(nz(row.sku()))
              .supSku(nz(row.ffSku()))
              .shippingSeq(nz(row.shippingSeq()))
              .changeType(CostSupplementChangeType.ADDED)
              .build());
    }
    return out;
  }
}

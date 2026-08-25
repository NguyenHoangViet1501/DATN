package com.leadsgen.accounting.costreport.suppliercost;

import com.leadsgen.accounting.costreport.calc.SupplierCostLine;
import com.leadsgen.accounting.costreport.calc.SupplierCostLineResult;
import com.leadsgen.accounting.costreport.dto.WorkshopApplyResult;
import com.leadsgen.accounting.costreport.exception.CostReportImportException;
import com.leadsgen.accounting.costreport.parse.ParsedWorkshopRow;
import com.leadsgen.accounting.costreport.parse.ParsedWorkshopSheet;
import com.leadsgen.accounting.costreport.parse.WorkshopCostParser;
import com.leadsgen.accounting.costreport.suppliercost.SupplierCostPackageRecalculator.Summary;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostAutoNote;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostRecord;
import com.leadsgen.accounting.salereport.parse.ParsedSaleRow;
import com.leadsgen.accounting.salereport.parse.ParsedSaleSheet;
import com.leadsgen.accounting.salereport.parse.SaleReportParser;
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
  public WorkshopApplyResult applyWorkshopFile(UUID jobId, byte[] content, String sourceFile) {
    ParsedWorkshopSheet sheet = workshopParser.parse(content);
    List<SupplierCostRecord> records =
        recordRepository.findByImportJobIdOrderByPackageIdAscIdAsc(jobId);
    if (records.isEmpty()) {
      throw new CostReportImportException("Lần đối soát này chưa có dữ liệu Sale report.");
    }
    int matched = 0;
    for (SupplierCostRecord record : records) {
      ParsedWorkshopRow row = sheet.byPackage().get(record.getPackageId());
      if (row == null) {
        continue;
      }
      applyWorkshopRow(record, row);
      matched++;
    }
    SupplierCostPackageRecalculator.recompute(records);
    recordRepository.saveAll(records);
    List<String> conflicts =
        sheet.conflictInvoices().entrySet().stream()
            .map(e -> e.getKey() + ": " + String.join(", ", e.getValue()))
            .toList();
    log.info(
        "Áp file xưởng {} vào job {}: {}/{} dòng khớp package.",
        sourceFile,
        jobId,
        matched,
        records.size());
    return new WorkshopApplyResult(records.size(), matched, records.size() - matched, conflicts);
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
        recordRepository.findByImportJobIdOrderByPackageIdAscIdAsc(jobId);
    Summary summary = SupplierCostPackageRecalculator.recompute(records);
    recordRepository.saveAll(records);
    return summary;
  }

  private static List<String> skusOf(List<ParsedSaleRow> rows) {
    return rows.stream()
        .flatMap(r -> Stream.of(r.sku(), r.ffSku()))
        .filter(s -> s != null && !s.isBlank())
        .distinct()
        .toList();
  }
}

package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.domain.CostRecord;
import com.leadsgen.accounting.costreport.domain.ReconStatus;
import com.leadsgen.accounting.costreport.dto.CostImportSummary;
import com.leadsgen.accounting.costreport.dto.WorkshopApplyResult;
import com.leadsgen.accounting.costreport.parse.CostReportParser;
import com.leadsgen.accounting.costreport.parse.ParsedCostRow;
import com.leadsgen.accounting.costreport.parse.ParsedCostSheet;
import com.leadsgen.accounting.costreport.parse.ParsedWorkshopRow;
import com.leadsgen.accounting.costreport.parse.ParsedWorkshopSheet;
import com.leadsgen.accounting.costreport.parse.WorkshopCostParser;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Parse file giá vốn ngoài transaction, rồi upsert theo LÔ ({@link #CHUNK_SIZE} dòng = 1
 * transaction, §1.11/§1.21) để không giữ connection lâu. Upsert theo khóa (import_job_id, order_id,
 * package_id, burger_sku, sup_sku) → re-import idempotent trong cùng job.
 */
@Service
@RequiredArgsConstructor
public class CostReportImportServiceImpl implements CostReportImportService {

  private static final Logger log = LoggerFactory.getLogger(CostReportImportServiceImpl.class);
  private static final int CHUNK_SIZE = 200;

  private final CostReportParser parser;
  private final WorkshopCostParser workshopParser;
  private final CostRecordRepository recordRepository;
  private final EntityManager entityManager;
  private final PlatformTransactionManager transactionManager;

  @Override
  public CostImportSummary importCostReport(byte[] content, String sourceFile, UUID jobId) {
    ParsedCostSheet sheet = parser.parse(content);
    List<ParsedCostRow> rows = sheet.rows();
    log.info("Bắt đầu import {} dòng giá vốn (file {}, job {})", rows.size(), sourceFile, jobId);

    int[] imported = {0};
    long startedAt = System.currentTimeMillis();
    TransactionTemplate tx = new TransactionTemplate(transactionManager);
    for (int from = 0; from < rows.size(); from += CHUNK_SIZE) {
      List<ParsedCostRow> chunk = rows.subList(from, Math.min(from + CHUNK_SIZE, rows.size()));
      tx.executeWithoutResult(status -> imported[0] += processChunk(chunk, sourceFile, jobId));
    }
    log.info(
        "Hoàn tất import giá vốn: {} dòng upsert, {} dòng bỏ qua ({} ms)",
        imported[0],
        sheet.skipped(),
        System.currentTimeMillis() - startedAt);
    return new CostImportSummary(
        sourceFile,
        rows.size() + sheet.skipped(),
        imported[0],
        sheet.skipped(),
        sheet.skipReasons());
  }

  /** flush+clear mỗi dòng để giữ persistence context nhỏ (O(n)). */
  private int processChunk(List<ParsedCostRow> chunk, String sourceFile, UUID jobId) {
    int count = 0;
    for (ParsedCostRow row : chunk) {
      upsert(row, sourceFile, jobId);
      entityManager.flush();
      entityManager.clear();
      count++;
    }
    return count;
  }

  private void upsert(ParsedCostRow row, String sourceFile, UUID jobId) {
    CostRecord record =
        recordRepository
            .findByImportJobIdAndOrderIdAndPackageIdAndBurgerSkuAndSupSku(
                jobId, row.orderId(), row.packageId(), row.burgerSku(), row.supSku())
            .orElseGet(CostRecord::new);
    record.setOrderId(row.orderId());
    record.setPackageId(row.packageId());
    record.setBurgerSku(row.burgerSku());
    record.setSupSku(row.supSku());
    record.setSupCost(row.supCost());
    record.setSupShippingFee(row.supShippingFee());
    record.setPaymentDate(row.paymentDate());
    // Tổng CMS chỉ phụ thuộc số report → tính ngay khi import. null nếu thiếu cả hai (FE hiện "—").
    record.setTotalCms(sumOrNull(row.supCost(), row.supShippingFee()));
    // Re-import không đụng số xưởng → suy lại trạng thái từ chênh lệch hiện có (NO_INFO nếu chưa áp).
    record.setReconStatus(
        ReconStatus.of(record.getBaseDiff(), record.getShipDiff(), record.getTotalDiff()));
    record.setImportJobId(jobId);
    record.setSourceFile(sourceFile);
    recordRepository.save(record);
  }

  @Override
  @Transactional
  public WorkshopApplyResult applyWorkshopCosts(UUID jobId, byte[] workshopContent) {
    ParsedWorkshopSheet sheet = workshopParser.parse(workshopContent);
    Map<String, ParsedWorkshopRow> byPackage = sheet.byPackage();
    Map<String, List<String>> conflictInvoices = sheet.conflictInvoices();
    List<CostRecord> records = recordRepository.findByImportJobId(jobId);
    int matched = 0;
    // Cảnh báo PackageID đã đối soát với invoice khác — dedup theo (order, package) để không lặp
    // dòng.
    Set<String> seenConflictKey = new LinkedHashSet<>();
    List<String> conflicts = new ArrayList<>();
    for (CostRecord record : records) {
      ParsedWorkshopRow ws = byPackage.get(record.getPackageId());
      if (ws == null) {
        continue; // package này không có trong file xưởng → giữ nguyên
      }
      // Vẫn áp giá theo invoice ĐẦU (dòng "đã đối soát"); chỉ cảnh báo nếu package có invoice khác.
      record.setPartner(ws.partner());
      record.setBaseCost(ws.baseCost());
      record.setShippingFee(ws.shippingFee());
      record.setTotalAmount(ws.totalAmount());
      record.setInvoiceNo(ws.invoiceNo());
      // Chênh lệch = số CMS (report) − số xưởng. null khi thiếu để FE hiện "—".
      record.setBaseDiff(diffOrNull(record.getSupCost(), ws.baseCost()));
      record.setShipDiff(diffOrNull(record.getSupShippingFee(), ws.shippingFee()));
      // Chênh lệch tổng = tổng CMS − total amount (xưởng). null khi thiếu để FE hiện "—".
      record.setTotalDiff(diffOrNull(record.getTotalCms(), ws.totalAmount()));
      // Đã có số xưởng → khớp/lệch theo 3 chênh lệch.
      record.setReconStatus(
          ReconStatus.of(record.getBaseDiff(), record.getShipDiff(), record.getTotalDiff()));
      matched++;

      List<String> invoices = conflictInvoices.get(record.getPackageId());
      if (invoices != null
          && seenConflictKey.add(record.getOrderId() + "|" + record.getPackageId())) {
        conflicts.add(
            "%s / %s — PackageID đã đối soát với invoice khác: %s"
                .formatted(
                    record.getOrderId(), record.getPackageId(), String.join(", ", invoices)));
      }
    }
    if (matched > 0) {
      recordRepository.saveAll(records);
    }
    int total = records.size();
    log.info(
        "Bổ sung dữ liệu xưởng cho job {}: khớp {}/{} dòng (không khớp {}, cảnh báo trùng invoice {})",
        jobId,
        matched,
        total,
        total - matched,
        conflicts.size());
    return new WorkshopApplyResult(total, matched, total - matched, conflicts);
  }

  /** Chênh lệch CMS − xưởng; null nếu cả hai đều thiếu (để FE hiện "_"). */
  private static BigDecimal diffOrNull(BigDecimal cms, BigDecimal workshop) {
    if (cms == null && workshop == null) {
      return null;
    }
    return nz(cms).subtract(nz(workshop));
  }

  /** Tổng a + b; null nếu cả hai đều thiếu (để FE hiện "—"). */
  private static BigDecimal sumOrNull(BigDecimal a, BigDecimal b) {
    if (a == null && b == null) {
      return null;
    }
    return nz(a).add(nz(b));
  }

  private static BigDecimal nz(BigDecimal v) {
    return v == null ? BigDecimal.ZERO : v;
  }
}

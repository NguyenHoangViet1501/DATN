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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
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
    // Sau khi upsert hết: tính TỔNG CMS theo PACKAGE (cần đủ item của package) — chưa có số xưởng nên
    // chênh lệch/trạng thái = NO_INFO cho tới khi áp file xưởng.
    tx.executeWithoutResult(status -> recomputePackages(recordRepository.findByImportJobId(jobId)));
    log.info(
        "Hoàn tất import giá vốn: {} dòng upsert, {} dòng lỗi bỏ qua, {} dòng KHÔNG tính phí ship"
            + " ({} ms)",
        imported[0],
        sheet.skipped(),
        sheet.shipExcluded(),
        System.currentTimeMillis() - startedAt);
    return new CostImportSummary(
        sourceFile,
        rows.size() + sheet.skipped(),
        imported[0],
        sheet.skipped(),
        sheet.shipExcluded(),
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
    String shippingSeq = row.shippingSeq() == null ? "" : row.shippingSeq();
    CostRecord record =
        recordRepository
            .findByImportJobIdAndOrderIdAndPackageIdAndBurgerSkuAndSupSkuAndShippingSeq(
                jobId, row.orderId(), row.packageId(), row.burgerSku(), row.supSku(), shippingSeq)
            .orElseGet(CostRecord::new);
    record.setOrderId(row.orderId());
    record.setPackageId(row.packageId());
    record.setBurgerSku(row.burgerSku());
    record.setSupSku(row.supSku());
    record.setCountry(row.country());
    record.setShippingMethod(row.shippingMethod());
    record.setShippingSeq(shippingSeq);
    record.setSupCost(row.supCost());
    record.setSupShippingFee(row.supShippingFee());
    record.setSupLabelCost(row.supLabelCost());
    record.setSupTaxCost(row.supTaxCost());
    record.setShippingPaidBy(row.shippingPaidBy());
    record.setCountShippingFee(row.countShippingFee());
    record.setPaymentDate(row.paymentDate());
    record.setImportJobId(jobId);
    record.setSourceFile(sourceFile);
    // Tổng CMS theo package + chênh lệch/trạng thái tính ở recomputePackages (cần đủ item của package).
    recordRepository.save(record);
  }

  /**
   * Tính lại các trường THEO PACKAGE cho toàn bộ dòng của 1 job: tổng CMS (base/ship/tổng) = Σ theo
   * package; chênh lệch = tổng CMS package − số xưởng package (đã gán ở {@link #applyWorkshopCosts},
   * giống nhau mọi dòng của package); trạng thái suy từ 3 chênh lệch. Giá trị package lặp trên mọi
   * dòng của package (FE hiển thị 1 lần ở dòng đầu). Chưa áp xưởng → chênh lệch null, trạng thái
   * NO_INFO.
   */
  private void recomputePackages(List<CostRecord> records) {
    Map<String, List<CostRecord>> byPackage =
        records.stream()
            .collect(Collectors.groupingBy(CostRecord::getPackageId, LinkedHashMap::new,
                Collectors.toList()));
    for (List<CostRecord> group : byPackage.values()) {
      // Phí ship CHỈ đối soát khi partner trả ship. Package "không tính ship" → bỏ ship ở CẢ hai
      // phía: số CMS của report VÀ số ship của file xưởng (kể cả khi template có giá ship).
      boolean countShip = countShipForPackage(group);
      BigDecimal pkgBase = sumField(group, CostRecord::getSupCost);
      BigDecimal pkgShip = countShip ? sumField(group, CostRecord::getSupShippingFee) : null;
      BigDecimal pkgLabel = sumField(group, CostRecord::getSupLabelCost);
      BigDecimal pkgTax = sumField(group, CostRecord::getSupTaxCost);
      // Tổng CMS package = base + ship + label + tax (gồm 2 cột mới). null nếu MỌI phần đều null.
      BigDecimal pkgTotal = sumAll(pkgBase, pkgShip, pkgLabel, pkgTax);
      CostRecord rep = group.get(0);
      boolean hasWorkshop =
          rep.getBaseCost() != null
              || rep.getShippingFee() != null
              || rep.getLabelFee() != null
              || rep.getTaxCost() != null
              || rep.getTotalAmount() != null;
      BigDecimal baseDiff = hasWorkshop ? diffOrNull(pkgBase, rep.getBaseCost()) : null;
      // Không tính ship → KHÔNG có chênh lệch ship (null = FE hiện "—", ReconStatus bỏ qua), thay vì
      // 0 (0 sẽ bị hiểu là "đã đối soát và khớp").
      BigDecimal shipDiff =
          hasWorkshop && countShip ? diffOrNull(pkgShip, rep.getShippingFee()) : null;
      BigDecimal labelDiff = hasWorkshop ? diffOrNull(pkgLabel, rep.getLabelFee()) : null;
      BigDecimal taxDiff = hasWorkshop ? diffOrNull(pkgTax, rep.getTaxCost()) : null;
      // Tổng xưởng lấy từ total_amount (đã cộng dồn package); chênh lệch tổng = tổng CMS − tổng xưởng.
      // Không tính ship → TRỪ phần ship khỏi tổng xưởng, vì total_amount của template đã gồm ship.
      BigDecimal workshopTotal = workshopTotalForRecon(rep, countShip);
      BigDecimal totalDiff = hasWorkshop ? diffOrNull(pkgTotal, workshopTotal) : null;
      ReconStatus status = ReconStatus.of(baseDiff, shipDiff, labelDiff, taxDiff, totalDiff);
      for (CostRecord r : group) {
        r.setPkgBaseCms(pkgBase);
        r.setPkgShipCms(pkgShip);
        r.setPkgLabelCms(pkgLabel);
        r.setPkgTaxCms(pkgTax);
        r.setTotalCms(pkgTotal);
        r.setBaseDiff(baseDiff);
        r.setShipDiff(shipDiff);
        r.setLabelDiff(labelDiff);
        r.setTaxDiff(taxDiff);
        r.setTotalDiff(totalDiff);
        r.setReconStatus(status);
      }
    }
    recordRepository.saveAll(records);
  }

  /**
   * Package có đối soát phí ship hay không. Phí ship là số THEO PACKAGE (file xưởng ghi 1 giá trị cho
   * cả package) nên phải quyết ở mức package, không phải mức dòng.
   *
   * <p>Quy ước: chỉ bỏ ship khi MỌI dòng của package đều không tính ship. Package TRỘN (vừa có dòng
   * partner trả ship vừa có dòng bên khác trả) → vẫn đối soát ship và ghi WARN, vì bỏ ship của cả
   * package khi chỉ một phần không thuộc partner sẽ làm hụt số đối soát. Chưa gặp trường hợp trộn
   * trong dữ liệu mẫu; log để phát hiện nếu có thật.
   */
  private static boolean countShipForPackage(List<CostRecord> group) {
    long counted = group.stream().filter(CostRecord::isCountShippingFee).count();
    if (counted != 0 && counted != group.size()) {
      log.warn(
          "Package {} có {}/{} dòng tính phí ship (trộn nhiều bên trả ship) — vẫn đối soát ship,"
              + " cần kiểm tra lại dữ liệu report.",
          group.get(0).getPackageId(),
          counted,
          group.size());
    }
    return counted > 0;
  }

  /**
   * Tổng xưởng dùng để đối soát: lấy {@code total_amount} của template; nếu package KHÔNG đối soát
   * ship thì trừ phần {@code shipping_fee} ra để hai phía cùng không có ship. Giữ nguyên
   * {@code shipping_fee} trong DB (không xoá dữ liệu đã import), chỉ loại khỏi phép tính.
   */
  private static BigDecimal workshopTotalForRecon(CostRecord rep, boolean countShip) {
    BigDecimal total = rep.getTotalAmount();
    if (countShip || total == null || rep.getShippingFee() == null) {
      return total;
    }
    return total.subtract(rep.getShippingFee());
  }

  /** Σ 1 trường số của nhóm; null nếu mọi dòng đều null (để FE hiện "—"). */
  private static BigDecimal sumField(
      List<CostRecord> group, Function<CostRecord, BigDecimal> field) {
    BigDecimal sum = null;
    for (CostRecord r : group) {
      BigDecimal v = field.apply(r);
      if (v != null) {
        sum = sum == null ? v : sum.add(v);
      }
    }
    return sum;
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
      // Số xưởng theo PACKAGE — gán cho MỌI dòng của package (chênh lệch tính theo package ở
      // recomputePackages). Vẫn áp giá theo invoice ĐẦU; chỉ cảnh báo nếu package có invoice khác.
      record.setPartner(ws.partner());
      record.setBaseCost(ws.baseCost());
      record.setShippingFee(ws.shippingFee());
      record.setLabelFee(ws.labelFee());
      record.setTaxCost(ws.taxCost());
      record.setTotalAmount(ws.totalAmount());
      record.setInvoiceNo(ws.invoiceNo());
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
    // Tính lại tổng CMS + chênh lệch + trạng thái THEO PACKAGE (so tổng CMS package vs số xưởng
    // package), rồi lưu toàn bộ.
    recomputePackages(records);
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

  /** Tổng nhiều số; null nếu TẤT CẢ đều thiếu (để FE hiện "—"). */
  private static BigDecimal sumAll(BigDecimal... values) {
    BigDecimal sum = null;
    for (BigDecimal v : values) {
      if (v != null) {
        sum = sum == null ? v : sum.add(v);
      }
    }
    return sum;
  }

  private static BigDecimal nz(BigDecimal v) {
    return v == null ? BigDecimal.ZERO : v;
  }
}

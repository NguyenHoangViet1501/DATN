package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.domain.CostRecord;
import com.leadsgen.accounting.costreport.domain.CostSupplementChangeType;
import com.leadsgen.accounting.costreport.domain.CostSupplementDetail;
import com.leadsgen.accounting.costreport.domain.CostSupplementKind;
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
import java.util.Objects;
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
  private final CostSupplementRecorder supplementRecorder;
  private final EntityManager entityManager;
  private final PlatformTransactionManager transactionManager;

  @Override
  public CostImportSummary importCostReport(byte[] content, String sourceFile, UUID jobId) {
    // Lần import ĐẦU của kỳ → KHÔNG ghi lịch sử bổ sung (xem thẳng bảng đối soát là biết).
    return doImportReport(content, sourceFile, jobId, false);
  }

  @Override
  public CostImportSummary appendCostReport(byte[] content, String sourceFile, UUID jobId) {
    return doImportReport(content, sourceFile, jobId, true);
  }

  /**
   * Parse + upsert file report vào job. {@code trackHistory} = ghi lịch sử bổ sung (chỉ những dòng
   * ĐỔI GIÁ hoặc mới thêm) để xem lại và thu hồi được.
   */
  private CostImportSummary doImportReport(
      byte[] content, String sourceFile, UUID jobId, boolean trackHistory) {
    ParsedCostSheet sheet = parser.parse(content);
    List<ParsedCostRow> rows = sheet.rows();
    log.info("Bắt đầu import {} dòng giá vốn (file {}, job {})", rows.size(), sourceFile, jobId);

    int[] imported = {0};
    List<CostSupplementDetail> changes = new ArrayList<>();
    long startedAt = System.currentTimeMillis();
    TransactionTemplate tx = new TransactionTemplate(transactionManager);
    for (int from = 0; from < rows.size(); from += CHUNK_SIZE) {
      List<ParsedCostRow> chunk = rows.subList(from, Math.min(from + CHUNK_SIZE, rows.size()));
      tx.executeWithoutResult(
          status -> imported[0] += processChunk(chunk, sourceFile, jobId, changes, trackHistory));
    }
    // Sau khi upsert hết: tính TỔNG CMS theo PACKAGE (cần đủ item của package) — chưa có số xưởng nên
    // chênh lệch/trạng thái = NO_INFO cho tới khi áp file xưởng.
    tx.executeWithoutResult(
        status -> {
          Map<String, ReconStatus> statusByPackage =
              recomputePackages(recordRepository.findByImportJobId(jobId));
          if (trackHistory) {
            fillStatusAfter(changes, statusByPackage);
            supplementRecorder.record(jobId, CostSupplementKind.REPORT, sourceFile, changes);
          }
        });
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
  private int processChunk(
      List<ParsedCostRow> chunk,
      String sourceFile,
      UUID jobId,
      List<CostSupplementDetail> changes,
      boolean trackHistory) {
    int count = 0;
    for (ParsedCostRow row : chunk) {
      CostSupplementDetail change = upsert(row, sourceFile, jobId, trackHistory);
      if (change != null) {
        changes.add(change);
      }
      entityManager.flush();
      entityManager.clear();
      count++;
    }
    return count;
  }

  /** Trả bản ghi lịch sử nếu dòng ĐỔI GIÁ / mới thêm và đang theo dõi; ngược lại null. */
  private CostSupplementDetail upsert(
      ParsedCostRow row, String sourceFile, UUID jobId, boolean trackHistory) {
    String shippingSeq = row.shippingSeq() == null ? "" : row.shippingSeq();
    CostRecord record =
        recordRepository
            .findByImportJobIdAndOrderIdAndPackageIdAndBurgerSkuAndSupSkuAndShippingSeq(
                jobId, row.orderId(), row.packageId(), row.burgerSku(), row.supSku(), shippingSeq)
            .orElseGet(CostRecord::new);
    // Chụp giá CŨ trước khi ghi đè — sau dòng này record đã mang giá mới.
    CostSupplementDetail change = trackHistory ? reportChange(record, row, shippingSeq) : null;
    record.setOrderId(row.orderId());
    record.setPackageId(row.packageId());
    record.setBurgerSku(row.burgerSku());
    record.setSupSku(row.supSku());
    // 5 cột chỉ hiển thị/xuất file, không vào phép tính đối soát.
    record.setQuantity(row.quantity());
    record.setSide(row.side());
    record.setFront(row.front());
    record.setBack(row.back());
    record.setOtherSides(row.otherSides());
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
    return change;
  }

  /**
   * Tính lại các trường THEO PACKAGE cho toàn bộ dòng của 1 job: tổng CMS (base/ship/tổng) = Σ theo
   * package; chênh lệch = tổng CMS package − số xưởng package (đã gán ở {@link #applyWorkshopCosts},
   * giống nhau mọi dòng của package); trạng thái suy từ 3 chênh lệch. Giá trị package lặp trên mọi
   * dòng của package (FE hiển thị 1 lần ở dòng đầu). Chưa áp xưởng → chênh lệch null, trạng thái
   * NO_INFO.
   *
   * <p>Hai luật riêng về phạm vi đối soát:
   *
   * <ul>
   *   <li>{@code Shipping Paid By} không phải PARTNER → bỏ phí ship BÊN CMS, nhưng số ship bên
   *       xưởng vẫn đối soát (xem {@link #countShipForPackage});
   *   <li>file xưởng chỉ ghi {@code total_amount} → chỉ đối soát cột tổng (xem {@link
   *       #workshopTotalOnly});
   *   <li>package CHỈ có ở file xưởng (report không có) → giữ số xưởng, bỏ trống phần CMS + chênh
   *       lệch, trạng thái NO_INFO (xem {@link #clearCmsSide}).
   * </ul>
   */
  private Map<String, ReconStatus> recomputePackages(List<CostRecord> records) {
    Map<String, ReconStatus> statusByPackage = new LinkedHashMap<>();
    Map<String, List<CostRecord>> byPackage =
        records.stream()
            .collect(Collectors.groupingBy(CostRecord::getPackageId, LinkedHashMap::new,
                Collectors.toList()));
    // Dòng chỉ-có-ở-file-xưởng đã thừa vì report bổ sung sau đó đã có package này → xoá, tránh nhân
    // đôi package trên bảng.
    List<CostRecord> obsolete = new ArrayList<>();
    // Gom dòng còn sống từ CÁC NHÓM (không sửa list của caller) để lưu 1 lần ở cuối.
    List<CostRecord> alive = new ArrayList<>();
    for (List<CostRecord> group : byPackage.values()) {
      if (!dropObsoleteWorkshopOnlyRows(group, obsolete)) {
        // Package CHỈ có ở file xưởng: không có số CMS nào để so → để trống toàn bộ phần CMS và
        // chênh lệch, trạng thái NO_INFO. Số xưởng giữ nguyên như lúc import để kế toán còn thấy.
        clearCmsSide(group);
        alive.addAll(group);
        statusByPackage.put(group.get(0).getPackageId(), ReconStatus.NO_INFO);
        continue;
      }
      // Không phải PARTNER trả ship → KHÔNG lấy phí ship BÊN CMS. Nhưng số bên XƯỞNG thì vẫn lấy
      // nguyên (xem shipDiff bên dưới): cột "ai trả ship" do hệ thống mình fill, còn tiền là xưởng
      // báo về — mình fill sai thì phải lộ ra ở chênh lệch, không được lấy cột của mình đi xoá số
      // của xưởng.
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
      // File xưởng chỉ ghi TỔNG cho package này → không có gì để so từng cột, chỉ đối soát ở cột
      // tổng (xem workshopTotalOnly). Số CMS từng cột VẪN hiển thị, chỉ bỏ 4 cột chênh lệch.
      boolean columnRecon = hasWorkshop && !workshopTotalOnly(rep);
      BigDecimal baseDiff = columnRecon ? diffOrNull(pkgBase, rep.getBaseCost()) : null;
      // Chênh lệch ship LUÔN tính theo số của xưởng, kể cả package không phải PARTNER trả ship: lúc
      // đó bên CMS = 0 (pkgShip null) nên chênh lệch = −(ship của xưởng). Xưởng báo tiền ship cho
      // đơn mình cho là không phải trả ship → phải hiện thành lệch để kiểm tra, chứ không bỏ qua.
      // Xưởng KHÔNG báo ship (cả hai bên đều trống) → null, FE hiện "—".
      BigDecimal shipDiff = columnRecon ? diffOrNull(pkgShip, rep.getShippingFee()) : null;
      BigDecimal labelDiff = columnRecon ? diffOrNull(pkgLabel, rep.getLabelFee()) : null;
      BigDecimal taxDiff = columnRecon ? diffOrNull(pkgTax, rep.getTaxCost()) : null;
      // Tổng xưởng lấy NGUYÊN total_amount của template (đã gồm ship, đã cộng dồn package); chênh
      // lệch tổng = tổng CMS − tổng xưởng. Nhờ giữ nguyên nên vẫn đúng đẳng thức
      // tổng = base + ship + label + tax ở CẢ hai phía và ở cả 5 cột chênh lệch.
      BigDecimal totalDiff = hasWorkshop ? diffOrNull(pkgTotal, rep.getTotalAmount()) : null;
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
      alive.addAll(group);
      statusByPackage.put(rep.getPackageId(), status);
    }
    if (!obsolete.isEmpty()) {
      recordRepository.deleteAll(obsolete);
    }
    recordRepository.saveAll(alive);
    return statusByPackage;
  }

  /** Điền trạng thái đối soát SAU update cho các bản ghi lịch sử (chỉ biết được sau recompute). */
  private static void fillStatusAfter(
      List<CostSupplementDetail> changes, Map<String, ReconStatus> statusByPackage) {
    for (CostSupplementDetail change : changes) {
      change.setReconStatusAfter(statusByPackage.get(change.getPackageId()));
    }
  }

  /**
   * Bản ghi lịch sử cho 1 dòng report: chỉ tạo khi dòng MỚI hoặc có đổi 1 trong 4 cột giá CMS /
   * "Ship trả bởi". Các cột khác (country, payment date, quantity…) đổi thì KHÔNG ghi — lịch sử này
   * để soi giá và để thu hồi giá.
   */
  private static CostSupplementDetail reportChange(
      CostRecord before, ParsedCostRow row, String shippingSeq) {
    boolean isNew = before.getId() == null;
    boolean priceChanged =
        CostSupplementRecorder.changed(before.getSupCost(), row.supCost())
            || CostSupplementRecorder.changed(before.getSupShippingFee(), row.supShippingFee())
            || CostSupplementRecorder.changed(before.getSupLabelCost(), row.supLabelCost())
            || CostSupplementRecorder.changed(before.getSupTaxCost(), row.supTaxCost())
            || CostSupplementRecorder.changed(before.getShippingPaidBy(), row.shippingPaidBy());
    if (!isNew && !priceChanged) {
      return null;
    }
    return CostSupplementDetail.builder()
        .orderId(row.orderId())
        .packageId(row.packageId())
        .burgerSku(row.burgerSku())
        .supSku(row.supSku())
        .shippingSeq(shippingSeq)
        .changeType(
            isNew ? CostSupplementChangeType.ADDED : CostSupplementChangeType.UPDATED)
        .oldBase(before.getSupCost())
        .newBase(row.supCost())
        .oldShip(before.getSupShippingFee())
        .newShip(row.supShippingFee())
        .oldLabel(before.getSupLabelCost())
        .newLabel(row.supLabelCost())
        .oldTax(before.getSupTaxCost())
        .newTax(row.supTaxCost())
        .oldShippingPaidBy(before.getShippingPaidBy())
        .newShippingPaidBy(row.shippingPaidBy())
        .build();
  }

  /**
   * Dọn dòng chỉ-có-ở-file-xưởng của 1 package khi package ĐÃ có dòng thật từ report (report được
   * bổ sung sau khi áp file xưởng). Trả về {@code true} nếu package còn dòng report để đối soát,
   * {@code false} nếu package CHỈ có ở file xưởng.
   */
  private static boolean dropObsoleteWorkshopOnlyRows(
      List<CostRecord> group, List<CostRecord> obsolete) {
    if (group.stream().noneMatch(CostReportImportServiceImpl::isReportLine)) {
      return false;
    }
    List<CostRecord> stale =
        group.stream().filter(r -> !isReportLine(r)).filter(r -> r.getId() != null).toList();
    obsolete.addAll(stale);
    group.removeIf(r -> !isReportLine(r));
    return true;
  }

  /**
   * Package chỉ có ở file xưởng: xoá sạch phần CMS + chênh lệch, trạng thái NO_INFO. Không có dòng
   * report nào nên mọi phép so đều vô nghĩa — để trống cho FE hiện "—" thay vì báo lệch giả bằng
   * chính số của xưởng.
   */
  private static void clearCmsSide(List<CostRecord> group) {
    for (CostRecord r : group) {
      r.setPkgBaseCms(null);
      r.setPkgShipCms(null);
      r.setPkgLabelCms(null);
      r.setPkgTaxCms(null);
      r.setTotalCms(null);
      r.setBaseDiff(null);
      r.setShipDiff(null);
      r.setLabelDiff(null);
      r.setTaxDiff(null);
      r.setTotalDiff(null);
      r.setReconStatus(ReconStatus.NO_INFO);
    }
  }

  /**
   * File xưởng CHỈ ghi tổng cho package: có {@code total_amount} nhưng 4 cột chi tiết
   * base/ship/label/tax đều trống.
   *
   * <p>Khi đó không có số xưởng nào để so theo từng cột, nên chỉ đối soát ở cột TỔNG: tổng CMS
   * (base + ship + label + tax, ship có lấy hay không vẫn theo luật {@code Shipping Paid By}) so
   * với {@code total_amount}. Bốn cột chênh lệch để trống — nếu vẫn tính thì mỗi cột sẽ ra
   * "CMS − 0 = CMS", báo lệch giả trong khi tổng vẫn khớp.
   */
  private static boolean workshopTotalOnly(CostRecord rep) {
    return rep.getTotalAmount() != null
        && rep.getBaseCost() == null
        && rep.getShippingFee() == null
        && rep.getLabelFee() == null
        && rep.getTaxCost() == null;
  }

  /**
   * Package có lấy phí ship BÊN CMS vào đối soát hay không (số bên xưởng thì luôn lấy). Phí ship là
   * số THEO PACKAGE (file xưởng ghi 1 giá trị cho cả package) nên phải quyết ở mức package, không
   * phải mức dòng.
   *
   * <p>Quy ước: chỉ bỏ ship CMS khi MỌI dòng của package đều không tính ship. Package TRỘN (vừa có
   * dòng partner trả ship vừa có dòng bên khác trả) → vẫn lấy ship CMS và ghi WARN, vì bỏ ship của
   * cả package khi chỉ một phần không thuộc partner sẽ làm hụt số đối soát. Chưa gặp trường hợp
   * trộn trong dữ liệu mẫu; log để phát hiện nếu có thật.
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
  public WorkshopApplyResult applyWorkshopCosts(
      UUID jobId, byte[] workshopContent, String sourceFile) {
    // File xưởng nộp cùng lúc tạo kỳ → KHÔNG ghi lịch sử bổ sung.
    return doApplyWorkshop(jobId, workshopContent, sourceFile, false);
  }

  @Override
  @Transactional
  public WorkshopApplyResult supplementWorkshopCosts(
      UUID jobId, byte[] workshopContent, String sourceFile) {
    return doApplyWorkshop(jobId, workshopContent, sourceFile, true);
  }

  private WorkshopApplyResult doApplyWorkshop(
      UUID jobId, byte[] workshopContent, String sourceFile, boolean trackHistory) {
    ParsedWorkshopSheet sheet = workshopParser.parse(workshopContent);
    Map<String, ParsedWorkshopRow> byPackage = sheet.byPackage();
    Map<String, List<String>> conflictInvoices = sheet.conflictInvoices();
    List<CostRecord> records = new ArrayList<>(recordRepository.findByImportJobId(jobId));
    int matched = 0;
    // Cảnh báo PackageID đã đối soát với invoice khác — dedup theo (order, package) để không lặp
    // dòng.
    Set<String> seenConflictKey = new LinkedHashSet<>();
    List<String> conflicts = new ArrayList<>();
    // Số xưởng lặp y nhau trên mọi dòng của package → lịch sử chỉ ghi 1 bản ghi cho mỗi package.
    Map<String, CostSupplementDetail> changesByPackage = new LinkedHashMap<>();
    for (CostRecord record : records) {
      ParsedWorkshopRow ws = byPackage.get(record.getPackageId());
      if (ws == null) {
        continue; // package này không có trong file xưởng → giữ nguyên
      }
      if (trackHistory) {
        // Chụp giá CŨ trước khi ghi đè; package nhiều dòng thì dòng đầu đã đủ.
        changesByPackage.computeIfAbsent(
            record.getPackageId(), pkg -> workshopChange(record, ws, false));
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
    // Package CHỈ có trong file xưởng (report không có) → vẫn tạo dòng để kế toán nhìn thấy số
    // xưởng, thay vì im lặng bỏ qua. Phần CMS để trống, trạng thái NO_INFO (xem recomputePackages).
    List<CostRecord> workshopOnly = workshopOnlyRecords(jobId, byPackage, records);
    records.addAll(workshopOnly);
    matched += workshopOnly.size();
    if (trackHistory) {
      for (CostRecord added : workshopOnly) {
        changesByPackage.put(
            added.getPackageId(),
            workshopChange(added, byPackage.get(added.getPackageId()), true));
      }
    }
    // Tính lại tổng CMS + chênh lệch + trạng thái THEO PACKAGE (so tổng CMS package vs số xưởng
    // package), rồi lưu toàn bộ.
    Map<String, ReconStatus> statusByPackage = recomputePackages(records);
    if (trackHistory) {
      List<CostSupplementDetail> changes =
          changesByPackage.values().stream().filter(Objects::nonNull).collect(Collectors.toList());
      fillStatusAfter(changes, statusByPackage);
      supplementRecorder.record(jobId, CostSupplementKind.WORKSHOP, sourceFile, changes);
    }
    int total = records.size();
    log.info(
        "Bổ sung dữ liệu xưởng cho job {}: khớp {}/{} dòng ({} package chỉ có ở file xưởng, không"
            + " khớp {}, cảnh báo trùng invoice {})",
        jobId,
        matched,
        total,
        workshopOnly.size(),
        total - matched,
        conflicts.size());
    return new WorkshopApplyResult(total, matched, total - matched, conflicts);
  }

  /**
   * Bản ghi lịch sử cho 1 PACKAGE của file xưởng: chỉ tạo khi package MỚI hoặc có đổi 1 trong 5 cột
   * giá. Partner / Invoice no. không hiển thị ở lịch sử nhưng vẫn lưu để thu hồi trả lại đúng.
   */
  private static CostSupplementDetail workshopChange(
      CostRecord before, ParsedWorkshopRow ws, boolean isNew) {
    if (ws == null) {
      return null;
    }
    boolean priceChanged =
        CostSupplementRecorder.changed(before.getBaseCost(), ws.baseCost())
            || CostSupplementRecorder.changed(before.getShippingFee(), ws.shippingFee())
            || CostSupplementRecorder.changed(before.getLabelFee(), ws.labelFee())
            || CostSupplementRecorder.changed(before.getTaxCost(), ws.taxCost())
            || CostSupplementRecorder.changed(before.getTotalAmount(), ws.totalAmount());
    if (!isNew && !priceChanged) {
      return null;
    }
    return CostSupplementDetail.builder()
        .packageId(before.getPackageId())
        .changeType(isNew ? CostSupplementChangeType.ADDED : CostSupplementChangeType.UPDATED)
        .oldBase(isNew ? null : before.getBaseCost())
        .newBase(ws.baseCost())
        .oldShip(isNew ? null : before.getShippingFee())
        .newShip(ws.shippingFee())
        .oldLabel(isNew ? null : before.getLabelFee())
        .newLabel(ws.labelFee())
        .oldTax(isNew ? null : before.getTaxCost())
        .newTax(ws.taxCost())
        .oldTotal(isNew ? null : before.getTotalAmount())
        .newTotal(ws.totalAmount())
        .oldPartner(isNew ? null : before.getPartner())
        .newPartner(ws.partner())
        .oldInvoiceNo(isNew ? null : before.getInvoiceNo())
        .newInvoiceNo(ws.invoiceNo())
        .build();
  }

  @Override
  @Transactional
  public void recomputeJob(UUID jobId) {
    recomputePackages(new ArrayList<>(recordRepository.findByImportJobId(jobId)));
  }

  /**
   * Dòng "chỉ có ở file xưởng": package có trong template nhưng KHÔNG có line-item nào từ Sale
   * report. Trước đây bị bỏ qua nên kế toán không thấy phần thừa của xưởng; giờ tạo 1 dòng giữ
   * nguyên số xưởng như lúc import, phần CMS để trống.
   *
   * <p>Nhận diện qua {@code orderId}/{@code burgerSku} RỖNG — parser report bỏ mọi dòng thiếu 2
   * khóa này nên dòng thật luôn có, không nhầm được. Package đã có dòng (kể cả dòng chỉ-có-ở-xưởng
   * tạo từ lần áp trước) thì bỏ qua, vòng lặp bên trên đã cập nhật rồi.
   */
  private static List<CostRecord> workshopOnlyRecords(
      UUID jobId, Map<String, ParsedWorkshopRow> byPackage, List<CostRecord> existing) {
    Set<String> known =
        existing.stream().map(CostRecord::getPackageId).collect(Collectors.toCollection(
            LinkedHashSet::new));
    List<CostRecord> out = new ArrayList<>();
    byPackage.forEach(
        (packageId, ws) -> {
          if (known.contains(packageId)) {
            return;
          }
          CostRecord r = new CostRecord();
          r.setImportJobId(jobId);
          r.setOrderId("");
          r.setPackageId(packageId);
          r.setBurgerSku("");
          r.setSupSku("");
          r.setShippingSeq("");
          r.setPartner(ws.partner());
          r.setBaseCost(ws.baseCost());
          r.setShippingFee(ws.shippingFee());
          r.setLabelFee(ws.labelFee());
          r.setTaxCost(ws.taxCost());
          r.setTotalAmount(ws.totalAmount());
          r.setInvoiceNo(ws.invoiceNo());
          out.add(r);
        });
    return out;
  }

  /** Dòng đến từ Sale report (có khóa order + BG SKU); ngược lại là dòng chỉ-có-ở-file-xưởng. */
  private static boolean isReportLine(CostRecord r) {
    return !(r.getOrderId() == null || r.getOrderId().isBlank())
        || !(r.getBurgerSku() == null || r.getBurgerSku().isBlank());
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

package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.domain.CostAutoNote;
import com.leadsgen.accounting.costreport.domain.CostRecord;
import com.leadsgen.accounting.costreport.domain.CostRecordNote;
import com.leadsgen.accounting.costreport.domain.CostSupplementChangeType;
import com.leadsgen.accounting.costreport.domain.CostSupplementDetail;
import com.leadsgen.accounting.costreport.domain.CostSupplementKind;
import com.leadsgen.accounting.costreport.domain.ReconStatus;
import com.leadsgen.accounting.costreport.dto.CostImportSummary;
import com.leadsgen.accounting.costreport.dto.WorkshopApplyResult;
import com.leadsgen.accounting.costreport.exception.CostReportImportException;
import com.leadsgen.accounting.costreport.parse.CostReportParser;
import com.leadsgen.accounting.costreport.parse.ParsedCostRow;
import com.leadsgen.accounting.costreport.parse.ParsedCostSheet;
import com.leadsgen.accounting.costreport.parse.ParsedWorkshopRow;
import com.leadsgen.accounting.costreport.parse.ParsedWorkshopSheet;
import com.leadsgen.accounting.costreport.parse.WorkshopCostParser;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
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
  private final CostRecordNoteRepository noteRepository;
  private final CostSupplementRecorder supplementRecorder;
  private final EntityManager entityManager;
  private final PlatformTransactionManager transactionManager;

  @Override
  public CostImportSummary importCostReport(byte[] content, String sourceFile, UUID jobId) {
    return importCostReport(content, sourceFile, jobId, null);
  }

  @Override
  public CostImportSummary importCostReport(
      byte[] content, String sourceFile, UUID jobId, YearMonth month) {
    // Lần import ĐẦU của kỳ → KHÔNG ghi lịch sử bổ sung (xem thẳng bảng đối soát là biết).
    return doImportReport(content, sourceFile, jobId, false, month);
  }

  @Override
  public CostImportSummary appendCostReport(byte[] content, String sourceFile, UUID jobId) {
    return appendCostReport(content, sourceFile, jobId, null);
  }

  @Override
  public CostImportSummary appendCostReport(
      byte[] content, String sourceFile, UUID jobId, YearMonth month) {
    return doImportReport(content, sourceFile, jobId, true, month);
  }

  /**
   * Parse + upsert file report vào job. {@code trackHistory} = ghi lịch sử bổ sung (chỉ những dòng
   * ĐỔI GIÁ hoặc mới thêm) để xem lại và thu hồi được. {@code month} khác null (luồng invoice theo
   * tháng) → CHỈ giữ dòng có {@code accepted_date} trong tháng đó.
   */
  private CostImportSummary doImportReport(
      byte[] content, String sourceFile, UUID jobId, boolean trackHistory, YearMonth month) {
    ParsedCostSheet sheet = parser.parse(content);
    List<ParsedCostRow> parsed = sheet.rows();
    List<ParsedCostRow> rows = month == null ? parsed : inMonth(parsed, month);
    int outOfMonth = parsed.size() - rows.size();
    if (month != null) {
      log.info(
          "Import invoice theo tháng {}: giữ {}/{} dòng (loại {} dòng vì D_ACCEPTED ngoài tháng)",
          month,
          rows.size(),
          parsed.size(),
          outOfMonth);
    }
    if (rows.isEmpty()) {
      // Chỉ xảy ra ở luồng theo tháng (parser đã ném lỗi khi file không có dòng hợp lệ nào). Báo rõ
      // để kế toán biết là chọn sai tháng / sai file, thay vì tạo ra một kỳ rỗng.
      throw new CostReportImportException(
          "File không có đơn nào có ngày duyệt (D_ACCEPTED) trong tháng %s.".formatted(month));
    }
    log.info("Bắt đầu import {} dòng giá vốn (file {}, job {})", rows.size(), sourceFile, jobId);

    int[] imported = {0};
    List<CostSupplementDetail> changes = new ArrayList<>();
    // Phải tính trên TOÀN BỘ file trước khi chia lô: số thứ tự xuất hiện cần thấy hết các dòng
    // trùng khoá nghiệp vụ, chia lô rồi mới đếm thì mỗi lô đếm lại từ đầu.
    Map<ParsedCostRow, Integer> lineNumbers = lineNumbers(rows);
    List<ParsedCostRow> upsertOrder = byLineNumber(rows, lineNumbers);
    long startedAt = System.currentTimeMillis();
    TransactionTemplate tx = new TransactionTemplate(transactionManager);
    for (int from = 0; from < upsertOrder.size(); from += CHUNK_SIZE) {
      List<ParsedCostRow> chunk =
          upsertOrder.subList(from, Math.min(from + CHUNK_SIZE, upsertOrder.size()));
      tx.executeWithoutResult(
          status ->
              imported[0] +=
                  processChunk(chunk, sourceFile, jobId, changes, trackHistory, lineNumbers));
    }
    // Sau khi upsert hết: tính TỔNG CMS theo PACKAGE (cần đủ item của package) — chưa có số xưởng
    // nên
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
        outOfMonth,
        sheet.skipReasons());
  }

  /**
   * Chỉ giữ dòng có ngày DUYỆT ĐƠN ({@code D_ACCEPTED}) thuộc {@code month} — luật lọc của luồng
   * import invoice theo tháng (kế toán chốt hoá đơn theo ngày duyệt, không theo ngày khách đặt).
   * Dòng KHÔNG có ngày duyệt cũng bị loại: không chứng minh được nó thuộc tháng nào thì không được
   * tính vào hoá đơn của tháng.
   */
  private static List<ParsedCostRow> inMonth(List<ParsedCostRow> rows, YearMonth month) {
    return rows.stream()
        .filter(r -> r.acceptedDate() != null && YearMonth.from(r.acceptedDate()).equals(month))
        .toList();
  }

  /**
   * Thứ tự UPSERT: các dòng xếp theo SỐ THỨ TỰ trong nhóm khoá nghiệp vụ tăng dần (xem {@link
   * #lineNumbers}), thay vì thứ tự dòng trong file.
   *
   * <p>Bắt buộc phải theo thứ tự này, nếu không nhóm có 2 kiện sẽ MẤT 1 dòng. Ví dụ nhóm (order,
   * package, BG SKU, Sup SKU) có 2 dòng ship 1.02 (số thứ tự 2, xếp theo giá) và 1.01 (số thứ tự
   * 1), mà file lại để dòng 1.02 lên trước:
   *
   * <ol>
   *   <li>dòng 1.02 — số thứ tự 2, DB chưa có dòng nào của nhóm → tạo dòng mới;
   *   <li>dòng 1.01 — số thứ tự 1, DB đang có 1 dòng → lấy {@code siblings.get(0)} tức chính dòng
   *       vừa tạo → GHI ĐÈ lên nó. Kết quả: 2 dòng của file chỉ còn 1 dòng trong DB.
   * </ol>
   *
   * <p>Xử lý theo số thứ tự tăng dần thì dòng thứ n luôn thấy đúng n−1 dòng anh em đã lưu, nên
   * không bao giờ giành chỗ của nhau. Sắp xếp ỔN ĐỊNH nên các dòng cùng số thứ tự (khác nhóm) vẫn
   * giữ thứ tự file, chỉ ảnh hưởng cách chia lô chứ không đổi dữ liệu.
   */
  private static List<ParsedCostRow> byLineNumber(
      List<ParsedCostRow> rows, Map<ParsedCostRow, Integer> lineNumbers) {
    List<ParsedCostRow> ordered = new ArrayList<>(rows);
    ordered.sort(Comparator.comparingInt(r -> lineNumbers.getOrDefault(r, 1)));
    return ordered;
  }

  /** flush+clear mỗi dòng để giữ persistence context nhỏ (O(n)). */
  private int processChunk(
      List<ParsedCostRow> chunk,
      String sourceFile,
      UUID jobId,
      List<CostSupplementDetail> changes,
      boolean trackHistory,
      Map<ParsedCostRow, Integer> lineNumbers) {
    int count = 0;
    for (ParsedCostRow row : chunk) {
      CostSupplementDetail change =
          upsert(row, sourceFile, jobId, trackHistory, lineNumbers.getOrDefault(row, 1));
      if (change != null) {
        changes.add(change);
      }
      entityManager.flush();
      entityManager.clear();
      count++;
    }
    return count;
  }

  /**
   * Ghi 1 dòng report vào job; trả bản ghi lịch sử nếu dòng ĐỔI GIÁ / mới thêm và đang theo dõi.
   *
   * <p>Nhận diện dòng đã có KHÔNG dựa vào {@code shipping_seq} của file: giá trị đó do {@code
   * ROW_NUMBER()} sinh ra, các dòng cùng phí ship hoà nhau nên mỗi lần export Oracle xếp một kiểu.
   * Khớp theo nó thì cùng một line-item bị coi là dòng mới → NHÂN ĐÔI dòng, tổng package sai. Đối
   * soát giá vốn cũng không dùng tới giá trị này (chỉ cộng tổng theo package).
   *
   * <p>Thay bằng SỐ THỨ TỰ XUẤT HIỆN trong nhóm {@code (order, package, burger_sku, sup_sku)}: cả
   * hai phía cùng xếp theo các cột GIÁ ({@link #BY_AMOUNTS}) rồi ghép theo vị trí. Nhóm có 2 kiện
   * thật vẫn giữ đủ 2 dòng, và số dòng trong DB luôn bằng số dòng trong file.
   */
  private CostSupplementDetail upsert(
      ParsedCostRow row, String sourceFile, UUID jobId, boolean trackHistory, int lineNumber) {
    List<CostRecord> siblings =
        new ArrayList<>(
            recordRepository.findByImportJobIdAndOrderIdAndPackageIdAndBurgerSkuAndSupSku(
                jobId, row.orderId(), row.packageId(), row.burgerSku(), row.supSku()));
    siblings.sort(BY_AMOUNTS);
    CostRecord record =
        siblings.size() >= lineNumber ? siblings.get(lineNumber - 1) : new CostRecord();
    // shipping_seq nằm trong UNIQUE KEY của bảng. Dòng ĐÃ CÓ thì GIỮ NGUYÊN giá trị cũ: file mới
    // hay xáo seq giữa các dòng cùng nhóm, ghi đè sẽ đụng khoá với dòng anh em đang giữ đúng số đó
    // (lỗi "Duplicate entry ... uk_cost_record_lineitem"). Cột này chỉ để hiển thị, không tham gia
    // đối soát, nên giữ số cũ không ảnh hưởng kết quả.
    String shippingSeq =
        record.getId() == null
            ? freeShippingSeq(siblings, row.shippingSeq())
            : record.getShippingSeq();
    // Chụp giá CŨ trước khi ghi đè — sau dòng này record đã mang giá mới.
    CostSupplementDetail change = trackHistory ? reportChange(record, row, shippingSeq) : null;
    record.setOrderId(row.orderId());
    record.setPackageId(row.packageId());
    record.setBurgerSku(row.burgerSku());
    record.setSupSku(row.supSku());
    // Trạng thái đơn của report + 5 cột số đếm: chỉ hiển thị/xuất file, không vào phép tính đối
    // soát.
    record.setState(row.state());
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
    record.setOrderDate(row.orderDate());
    record.setAcceptedDate(row.acceptedDate());
    record.setImportJobId(jobId);
    record.setSourceFile(sourceFile);
    // Tổng CMS theo package + chênh lệch/trạng thái tính ở recomputePackages (cần đủ item của
    // package).
    recordRepository.save(record);
    return change;
  }

  /**
   * Số {@code shipping_seq} chưa dòng nào trong nhóm dùng, cho dòng TẠO MỚI. Ưu tiên đúng số trong
   * file; số đó đã có dòng khác giữ thì lấy số nguyên nhỏ nhất còn trống — chỉ cần khác nhau trong
   * nhóm để không vi phạm UNIQUE KEY.
   */
  private static String freeShippingSeq(List<CostRecord> siblings, String fromFile) {
    Set<String> used =
        siblings.stream()
            .map(CostRecord::getShippingSeq)
            .map(v -> v == null ? "" : v)
            .collect(Collectors.toSet());
    String preferred = fromFile == null ? "" : fromFile;
    if (!used.contains(preferred)) {
      return preferred;
    }
    for (int i = 1; i <= siblings.size() + 1; i++) {
      String candidate = String.valueOf(i);
      if (!used.contains(candidate)) {
        return candidate;
      }
    }
    return String.valueOf(siblings.size() + 1);
  }

  /**
   * Số thứ tự xuất hiện (1..n) của từng dòng trong nhóm {@code (order, package, burger_sku,
   * sup_sku)}. Xếp theo các cột GIÁ chứ không theo thứ tự dòng trong file, để 2 lần export cùng dữ
   * liệu ra cùng một số thứ tự dù file đảo dòng.
   */
  private static Map<ParsedCostRow, Integer> lineNumbers(List<ParsedCostRow> rows) {
    Map<String, List<ParsedCostRow>> byBusinessKey = new LinkedHashMap<>();
    for (ParsedCostRow row : rows) {
      byBusinessKey.computeIfAbsent(businessKey(row), k -> new ArrayList<>()).add(row);
    }
    Map<ParsedCostRow, Integer> out = new IdentityHashMap<>();
    for (List<ParsedCostRow> group : byBusinessKey.values()) {
      List<ParsedCostRow> sorted = new ArrayList<>(group);
      sorted.sort(ROW_BY_AMOUNTS);
      for (int i = 0; i < sorted.size(); i++) {
        out.put(sorted.get(i), i + 1);
      }
    }
    return out;
  }

  private static String businessKey(ParsedCostRow row) {
    return row.orderId() + "|" + row.packageId() + "|" + row.burgerSku() + "|" + row.supSku();
  }

  /** Xếp theo 4 cột giá + số lượng — hai phía (file và DB) phải dùng CÙNG thứ tự để ghép đúng. */
  private static final Comparator<CostRecord> BY_AMOUNTS =
      Comparator.comparing((CostRecord r) -> nz(r.getSupCost()))
          .thenComparing(r -> nz(r.getSupShippingFee()))
          .thenComparing(r -> nz(r.getSupLabelCost()))
          .thenComparing(r -> nz(r.getSupTaxCost()))
          .thenComparing(r -> r.getQuantity() == null ? 0 : r.getQuantity());

  /** Bản dành cho dòng vừa parse từ file — cùng tiêu chí với {@link #BY_AMOUNTS}. */
  private static final Comparator<ParsedCostRow> ROW_BY_AMOUNTS =
      Comparator.comparing((ParsedCostRow r) -> nz(r.supCost()))
          .thenComparing(r -> nz(r.supShippingFee()))
          .thenComparing(r -> nz(r.supLabelCost()))
          .thenComparing(r -> nz(r.supTaxCost()))
          .thenComparing(r -> r.quantity() == null ? 0 : r.quantity());

  /**
   * Tính lại các trường THEO PACKAGE cho toàn bộ dòng của 1 job: tổng CMS (base/ship/tổng) = Σ theo
   * package; chênh lệch = tổng CMS package − số xưởng package (đã gán ở {@link
   * #applyWorkshopCosts}, giống nhau mọi dòng của package); trạng thái suy từ 3 chênh lệch. Giá trị
   * package lặp trên mọi dòng của package (FE hiển thị 1 lần ở dòng đầu). Chưa áp xưởng → chênh
   * lệch null, trạng thái NO_INFO.
   *
   * <p>Hai luật riêng về phạm vi đối soát:
   *
   * <ul>
   *   <li>{@code Shipping Paid By} không phải PARTNER → bỏ phí ship BÊN CMS, nhưng số ship bên
   *       xưởng vẫn đối soát (xem {@link #countShipForPackage});
   *   <li>file xưởng chỉ ghi {@code total_amount} → chỉ đối soát cột tổng (xem {@link
   *       #workshopTotalOnly});
   *   <li>package CHỈ có ở file xưởng (report không có) → giữ số xưởng, bỏ trống phần CMS + chênh
   *       lệch, trạng thái NO_INFO (xem {@link #clearCmsSide});
   *   <li>package có ở CẢ sheet invoice VÀ sheet refund ({@code paid_and_refunded}) → đã trả rồi
   *       được hoàn, KHÔNG đối soát: 5 chênh lệch = 0, trạng thái MATCHED.
   * </ul>
   */
  private Map<String, ReconStatus> recomputePackages(List<CostRecord> records) {
    Map<String, ReconStatus> statusByPackage = new LinkedHashMap<>();
    Map<String, List<CostRecord>> byPackage =
        records.stream()
            .collect(
                Collectors.groupingBy(
                    CostRecord::getPackageId, LinkedHashMap::new, Collectors.toList()));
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
      // Package ĐÃ TRẢ RỒI ĐƯỢC HOÀN (có ở cả sheet invoice và sheet refund): tiền đã về nên không
      // còn gì để soi → 5 chênh lệch = 0 (không phải null: null nghĩa là "chưa có thông tin") và
      // trạng thái KHỚP. Số CMS + số xưởng vẫn hiển thị nguyên để kế toán đối chiếu.
      if (rep.isPaidAndRefunded()) {
        baseDiff = BigDecimal.ZERO;
        shipDiff = BigDecimal.ZERO;
        labelDiff = BigDecimal.ZERO;
        taxDiff = BigDecimal.ZERO;
        totalDiff = BigDecimal.ZERO;
        status = ReconStatus.MATCHED;
      }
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
        .changeType(isNew ? CostSupplementChangeType.ADDED : CostSupplementChangeType.UPDATED)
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
   * bổ sung SAU khi áp file xưởng). Trả về {@code true} nếu package còn dòng report để đối soát,
   * {@code false} nếu package CHỈ có ở file xưởng.
   *
   * <p>Số xưởng lúc này đang nằm trên dòng placeholder, còn dòng report thì chưa có. Phải CHUYỂN
   * sang dòng report trước khi xoá, nếu không package mất sạch số xưởng → trạng thái quay về
   * NO_INFO dù đã áp file xưởng rồi. Note "refund" cũng phải đổi khoá theo (xem {@link
   * #moveNoteToReportRows}) vì note gắn theo (order, package) mà placeholder có order rỗng.
   */
  private boolean dropObsoleteWorkshopOnlyRows(List<CostRecord> group, List<CostRecord> obsolete) {
    if (group.stream().noneMatch(CostReportImportServiceImpl::isReportLine)) {
      return false;
    }
    List<CostRecord> placeholders = group.stream().filter(r -> !isReportLine(r)).toList();
    if (!placeholders.isEmpty()) {
      CostRecord workshop = placeholders.get(0);
      carryWorkshopValues(workshop, group);
      moveNoteToReportRows(workshop, group);
      placeholders.stream().filter(r -> r.getId() != null).forEach(obsolete::add);
      group.removeIf(r -> !isReportLine(r));
    }
    return true;
  }

  /** Chép số xưởng từ dòng placeholder sang MỌI dòng report của package (số xưởng theo package). */
  private static void carryWorkshopValues(CostRecord from, List<CostRecord> group) {
    for (CostRecord r : group) {
      if (!isReportLine(r)) {
        continue;
      }
      r.setPartner(from.getPartner());
      r.setBaseCost(from.getBaseCost());
      r.setShippingFee(from.getShippingFee());
      r.setLabelFee(from.getLabelFee());
      r.setTaxCost(from.getTaxCost());
      r.setTotalAmount(from.getTotalAmount());
      r.setInvoiceNo(from.getInvoiceNo());
      r.setPaidAndRefunded(from.isPaidAndRefunded());
      r.setRefundTotalAmount(from.getRefundTotalAmount());
    }
  }

  /**
   * Chuyển note của dòng placeholder (khoá order RỖNG) sang các order THẬT của package. Note
   * "refund" ghi lúc áp file xưởng gắn với order rỗng; report về sau mang order thật nên khoá không
   * còn khớp → note biến mất khỏi bảng. Note đã có sẵn ở order thật thì giữ nguyên, không đè.
   */
  private void moveNoteToReportRows(CostRecord placeholder, List<CostRecord> group) {
    UUID jobId = placeholder.getImportJobId();
    if (jobId == null) {
      return;
    }
    String pkg = placeholder.getPackageId();
    CostRecordNote source =
        noteRepository.findByJobIdAndOrderIdAndPackageId(jobId, "", pkg).orElse(null);
    if (source == null || source.getNote() == null || source.getNote().isBlank()) {
      return;
    }
    Set<String> orderIds =
        group.stream()
            .filter(CostReportImportServiceImpl::isReportLine)
            .map(CostRecord::getOrderId)
            .collect(Collectors.toCollection(LinkedHashSet::new));
    for (String orderId : orderIds) {
      CostRecordNote target =
          noteRepository
              .findByJobIdAndOrderIdAndPackageId(jobId, orderId, pkg)
              .orElseGet(
                  () ->
                      CostRecordNote.builder()
                          .jobId(jobId)
                          .orderId(orderId)
                          .packageId(pkg)
                          .build());
      if (target.getNote() == null || target.getNote().isBlank()) {
        target.setNote(source.getNote());
        noteRepository.save(target);
      }
    }
    noteRepository.delete(source);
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
   * với {@code total_amount}. Bốn cột chênh lệch để trống — nếu vẫn tính thì mỗi cột sẽ ra "CMS − 0
   * = CMS", báo lệch giả trong khi tổng vẫn khớp.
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
    Set<String> processedRefundKeys = new java.util.HashSet<>();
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
      record.setPaidAndRefunded(ws.paidAndRefunded());
      record.setRefundTotalAmount(ws.refundTotalAmount());
      matched++;

      if (ws.isRefund()) {
        saveRefundNote(
            jobId,
            record.getOrderId(),
            record.getPackageId(),
            ws.paidAndRefunded(),
            processedRefundKeys);
      }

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
            added.getPackageId(), workshopChange(added, byPackage.get(added.getPackageId()), true));
      }
    }
    for (CostRecord added : workshopOnly) {
      ParsedWorkshopRow ws = byPackage.get(added.getPackageId());
      if (ws != null && ws.isRefund()) {
        saveRefundNote(
            jobId,
            added.getOrderId(),
            added.getPackageId(),
            ws.paidAndRefunded(),
            processedRefundKeys);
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
        existing.stream()
            .map(CostRecord::getPackageId)
            .collect(Collectors.toCollection(LinkedHashSet::new));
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
          r.setPaidAndRefunded(ws.paidAndRefunded());
          r.setRefundTotalAmount(ws.refundTotalAmount());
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

  /**
   * Tự động lưu ghi chú cho đơn đọc từ sheet Refund: {@link CostAutoNote#PAID_AND_REFUNDED} nếu
   * package cũng có ở sheet invoice (đã trả rồi được hoàn), ngược lại {@link CostAutoNote#REFUND}.
   *
   * <p>Ghi chú kế toán tự nhập thì GIỮ NGUYÊN, trừ khi nó chưa nói gì về refund. Riêng ghi chú do
   * chính hệ thống ghi ({@code refund}) thì được NÂNG lên "đã trả và refund" khi file xưởng lần này
   * cho biết package có cả hai bên.
   */
  private void saveRefundNote(
      UUID jobId,
      String orderId,
      String packageId,
      boolean paidAndRefunded,
      Set<String> processedKeys) {
    String ord = orderId == null ? "" : orderId.trim();
    String pkg = packageId == null ? "" : packageId.trim();
    String key = ord + "|" + pkg;
    if (!processedKeys.add(key)) {
      return;
    }
    String wanted = paidAndRefunded ? CostAutoNote.PAID_AND_REFUNDED : CostAutoNote.REFUND;
    CostRecordNote noteEntity =
        noteRepository
            .findByJobIdAndOrderIdAndPackageId(jobId, ord, pkg)
            .orElseGet(
                () -> CostRecordNote.builder().jobId(jobId).orderId(ord).packageId(pkg).build());
    String current = noteEntity.getNote();
    boolean blank = current == null || current.isBlank();
    if (blank
        || CostAutoNote.isAuto(current)
        || !current.toLowerCase(Locale.ROOT).contains(CostAutoNote.REFUND)) {
      noteEntity.setNote(wanted);
      noteRepository.save(noteEntity);
    }
  }
}
